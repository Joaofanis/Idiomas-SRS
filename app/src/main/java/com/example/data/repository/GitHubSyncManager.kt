package com.example.data.repository

import com.example.data.api.RetrofitClient
import com.example.data.model.WordCard
import com.squareup.moshi.JsonClass
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubAppManifest(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val apkUrl: String = "releases/Idiomas-SRS-v1.0.apk",
    val releaseNotes: String = "",
    val vocabularyPath: String = "github_sync/vocabulary_updates.json"
)

@JsonClass(generateAdapter = true)
data class GitHubWordEntry(
    val word: String = "",
    val translation: String = "",
    val origin: String = "Inglês",
    val category: String = "Geral",
    val pronunciation: String = "",
    val culturalContext: String = "",
    val exampleSentence: String = "",
    val exampleTranslation: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubVocabularyCatalog(
    val catalogVersion: Int = 1,
    val notes: String = "",
    val words: List<GitHubWordEntry> = emptyList()
)

data class GitHubSourceConfig(
    val owner: String = "",
    val repo: String = "",
    val branch: String = "main",
    val directJsonUrl: String? = null
) {
    val slug: String
        get() = if (owner.isNotBlank() && repo.isNotBlank()) "$owner/$repo" else directJsonUrl.orEmpty()
}

data class GitHubAppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String
)

data class GitHubSyncReport(
    val addedWords: Int,
    val updatedWords: Int,
    val preservedProgressWords: Int,
    val effectiveBranch: String,
    val manifestChecked: Boolean,
    val availableAppUpdate: GitHubAppUpdateInfo?
)

object GitHubSyncManager {

    private const val DEFAULT_VOCAB_PATH = "github_sync/vocabulary_updates.json"
    private const val DEFAULT_MANIFEST_PATH = "github_sync/app_manifest.json"
    private const val DEFAULT_APK_PATH = "releases/Idiomas-SRS-v1.0.apk"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun parseGitHubSource(rawInput: String, branchInput: String = "main"): GitHubSourceConfig? {
        val trimmed = rawInput.trim().removeSuffix("/")
        if (trimmed.isBlank()) return null
        val cleanBranch = branchInput.trim().replace(Regex("\\s+"), "").ifBlank { "main" }

        // Direct JSON URL (raw.githubusercontent.com or any direct .json link)
        if (trimmed.startsWith("http", ignoreCase = true) && trimmed.endsWith(".json", ignoreCase = true)) {
            val normalizedUrl = trimmed.replace(" ", "")
            val normalizedDirect = if (normalizedUrl.contains("github.com/") && normalizedUrl.contains("/blob/")) {
                normalizedUrl
                    .replace("https://github.com/", "https://raw.githubusercontent.com/")
                    .replace("http://github.com/", "https://raw.githubusercontent.com/")
                    .replace("/blob/", "/")
            } else {
                normalizedUrl
            }
            return GitHubSourceConfig(
                branch = cleanBranch,
                directJsonUrl = normalizedDirect
            )
        }

        // Full or schemeless GitHub repository URL: (https://)?(www.)?github.com/owner/repo(/tree/branch)?
        val withoutProtocol = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        if (withoutProtocol.startsWith("github.com/", ignoreCase = true)) {
            val parts = withoutProtocol
                .substringAfter("/")
                .split("/")
                .map { it.trim().replace(Regex("\\s+"), "") }
                .filter { it.isNotBlank() }
            if (parts.size >= 2) {
                val owner = parts[0]
                val repo = parts[1].removeSuffix(".git")
                val extractedBranch = if (parts.size >= 4 && parts[2] == "tree") parts[3] else cleanBranch
                if (owner.isNotBlank() && repo.isNotBlank()) {
                    return GitHubSourceConfig(owner = owner, repo = repo, branch = extractedBranch)
                }
            }
            return null
        }

        if (trimmed.startsWith("http", ignoreCase = true)) {
            return null
        }

        // Shorthand: owner/repo (tolerando espaços acidentais como "Joaofanis/ Idiomas-SRS")
        val cleanSlug = trimmed.removeSuffix(".git")
        val parts = cleanSlug
            .split("/")
            .map { it.trim().replace(Regex("\\s+"), "") }
            .filter { it.isNotBlank() }
        if (parts.size == 2) {
            return GitHubSourceConfig(owner = parts[0], repo = parts[1], branch = cleanBranch)
        }
        return null
    }

    fun parseVocabularyEntries(jsonText: String): List<WordCard> {
        val trimmed = jsonText.trim()
        if (trimmed.isBlank()) return emptyList()

        // Format 1: { "catalogVersion": 1, "words": [ ... ] }
        if (trimmed.startsWith("{")) {
            val catalogAdapter = RetrofitClient.manualMoshi.adapter(GitHubVocabularyCatalog::class.java)
            val catalog = runCatching { catalogAdapter.fromJson(trimmed) }.getOrNull()
            if (catalog != null && catalog.words.isNotEmpty()) {
                return catalog.words
                    .filter { it.word.isNotBlank() && it.translation.isNotBlank() }
                    .map { entry ->
                        WordCard(
                            id = 0,
                            word = entry.word.trim(),
                            translation = entry.translation.trim(),
                            origin = entry.origin.ifBlank { "Inglês" }.trim(),
                            category = entry.category.ifBlank { "Geral" }.trim(),
                            pronunciation = entry.pronunciation.trim(),
                            culturalContext = entry.culturalContext.trim(),
                            exampleSentence = entry.exampleSentence.trim(),
                            exampleTranslation = entry.exampleTranslation.trim(),
                            isUserAdded = false
                        )
                    }
            }
        }

        // Format 2: Plain array [ WordCard, ... ] (compatible with exported backup JSON!)
        return WordBackupHelper.parseBackupFromJson(trimmed).map { it.copy(id = 0, isUserAdded = false) }
    }

    fun parseManifest(jsonText: String): GitHubAppManifest? {
        val trimmed = jsonText.trim()
        if (!trimmed.startsWith("{")) return null
        val adapter = RetrofitClient.manualMoshi.adapter(GitHubAppManifest::class.java)
        return runCatching { adapter.fromJson(trimmed) }.getOrNull()
    }

    fun resolveApkDownloadUrl(
        apkUrlOrPath: String,
        owner: String,
        repo: String,
        branch: String
    ): String {
        val clean = apkUrlOrPath.trim().ifBlank { DEFAULT_APK_PATH }
        if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            return clean
        }
        val cleanPath = clean.removePrefix("/")
        return "https://github.com/$owner/$repo/raw/$branch/$cleanPath"
    }

    private const val MAX_RESPONSE_BYTES = 5L * 1024L * 1024L // 5 MB
    private val ALLOWED_HOSTS = setOf("github.com", "raw.githubusercontent.com", "api.github.com")

    fun validateGitHubUrl(url: String): Result<Unit> {
        val uri = try { java.net.URI(url) } catch (e: Exception) { return Result.failure(e) }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return Result.failure(SecurityException("Apenas conexões seguras HTTPS são permitidas para sincronização."))
        }
        val host = uri.host?.lowercase().orEmpty()
        val isAllowedHost = ALLOWED_HOSTS.any { host == it || host.endsWith(".$it") }
        if (!isAllowedHost) {
            return Result.failure(SecurityException("Host não autorizado para sincronização ($host). Permitido apenas domínios oficiais do GitHub."))
        }
        return Result.success(Unit)
    }

    private fun fetchUrlString(url: String, headers: Map<String, String> = emptyMap()): Result<String> {
        return try {
            val validation = validateGitHubUrl(url)
            if (validation.isFailure) {
                return Result.failure(validation.exceptionOrNull()!!)
            }

            val builder = Request.Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "Idiomas-SRS-Android")

            headers.forEach { (k, v) -> builder.header(k, v) }

            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    Result.failure(IllegalStateException("HTTP ${response.code}"))
                } else {
                    val contentLength = response.body?.contentLength() ?: 0L
                    if (contentLength > MAX_RESPONSE_BYTES) {
                        return Result.failure(IllegalStateException("O arquivo de atualização excede o limite seguro de 5 MB."))
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.toByteArray(Charsets.UTF_8).size > MAX_RESPONSE_BYTES) {
                        return Result.failure(IllegalStateException("O arquivo de atualização excede o limite seguro de 5 MB."))
                    }
                    Result.success(body)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchRepoFile(owner: String, repo: String, branch: String, path: String): Result<String> {
        val cleanPath = path.removePrefix("/")
        // 1. GitHub Contents API with raw media type reflects commits immediately (no 5m CDN cache)
        val apiUrl = "https://api.github.com/repos/$owner/$repo/contents/$cleanPath?ref=$branch"
        val apiResult = fetchUrlString(
            apiUrl,
            mapOf("Accept" to "application/vnd.github.raw+json")
        )
        if (apiResult.isSuccess) return apiResult

        // 2. Fallback to raw.githubusercontent.com with cache-buster timestamp
        val rawUrl = "https://raw.githubusercontent.com/$owner/$repo/$branch/$cleanPath?t=${System.currentTimeMillis()}"
        return fetchUrlString(rawUrl)
    }

    suspend fun syncWithGitHub(
        sourceInput: String,
        branchInput: String,
        currentVersionCode: Int,
        repository: WordRepository
    ): Result<GitHubSyncReport> {
        val config = parseGitHubSource(sourceInput, branchInput)
            ?: return Result.failure(
                IllegalArgumentException("Informe um repositório válido (ex: usuario/Idiomas-SRS ou URL do GitHub).")
            )

        // Direct JSON file mode
        if (!config.directJsonUrl.isNullOrBlank()) {
            val jsonRes = fetchUrlString(config.directJsonUrl)
            val jsonText = jsonRes.getOrElse { err ->
                return Result.failure(IllegalStateException("Não foi possível baixar o arquivo JSON (${err.message})."))
            }
            val remoteCards = parseVocabularyEntries(jsonText)
            if (remoteCards.isEmpty()) {
                return Result.failure(IllegalStateException("O arquivo JSON foi lido, mas não contém palavras válidas."))
            }
            val (added, updated, preserved) = mergeRemoteWordsPreservingProgress(remoteCards, repository)
            return Result.success(
                GitHubSyncReport(
                    addedWords = added,
                    updatedWords = updated,
                    preservedProgressWords = preserved,
                    effectiveBranch = config.branch,
                    manifestChecked = false,
                    availableAppUpdate = null
                )
            )
        }

        // Repository mode: try configured branch, fallback to master if main fails with 404
        var effectiveBranch = config.branch
        var manifestResult = fetchRepoFile(config.owner, config.repo, effectiveBranch, DEFAULT_MANIFEST_PATH)
        if (manifestResult.isFailure && effectiveBranch == "main") {
            val masterManifest = fetchRepoFile(config.owner, config.repo, "master", DEFAULT_MANIFEST_PATH)
            if (masterManifest.isSuccess) {
                effectiveBranch = "master"
                manifestResult = masterManifest
            }
        }

        val manifest = manifestResult.getOrNull()?.let { parseManifest(it) }
        val vocabPath = manifest?.vocabularyPath
            ?.split("/")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.joinToString("/")
            ?.ifBlank { DEFAULT_VOCAB_PATH }
            ?: DEFAULT_VOCAB_PATH

        var vocabResult = fetchRepoFile(config.owner, config.repo, effectiveBranch, vocabPath)
        if (vocabResult.isFailure && effectiveBranch == "main" && manifest == null) {
            val masterVocab = fetchRepoFile(config.owner, config.repo, "master", vocabPath)
            if (masterVocab.isSuccess) {
                effectiveBranch = "master"
                vocabResult = masterVocab
            }
        }

        if (manifest == null && vocabResult.isFailure) {
            val errMsg = vocabResult.exceptionOrNull()?.message ?: "erro de rede"
            return Result.failure(
                IllegalStateException(
                    "Não foi possível acessar '${config.owner}/${config.repo}' (branch '$effectiveBranch'): $errMsg. Verifique se o repositório é público e contém '$vocabPath'."
                )
            )
        }

        var added = 0
        var updated = 0
        var preserved = 0

        vocabResult.getOrNull()?.let { vocabJson ->
            val remoteCards = parseVocabularyEntries(vocabJson)
            if (remoteCards.isNotEmpty()) {
                val mergeStats = mergeRemoteWordsPreservingProgress(remoteCards, repository)
                added = mergeStats.first
                updated = mergeStats.second
                preserved = mergeStats.third
            }
        }

        val updateInfo = if (manifest != null && manifest.latestVersionCode > currentVersionCode) {
            GitHubAppUpdateInfo(
                versionCode = manifest.latestVersionCode,
                versionName = manifest.latestVersionName,
                releaseNotes = manifest.releaseNotes.ifBlank {
                    "Nova versão disponível no GitHub. Instale por cima para atualizar o app sem perder seu progresso."
                },
                apkDownloadUrl = resolveApkDownloadUrl(
                    apkUrlOrPath = manifest.apkUrl,
                    owner = config.owner,
                    repo = config.repo,
                    branch = effectiveBranch
                )
            )
        } else {
            null
        }

        return Result.success(
            GitHubSyncReport(
                addedWords = added,
                updatedWords = updated,
                preservedProgressWords = preserved,
                effectiveBranch = effectiveBranch,
                manifestChecked = manifest != null,
                availableAppUpdate = updateInfo
            )
        )
    }

    internal suspend fun mergeRemoteWordsPreservingProgress(
        remoteCards: List<WordCard>,
        repository: WordRepository
    ): Triple<Int, Int, Int> {
        val existing = repository.getAllWordCardsSync()
        val existingMap = existing.associateBy {
            "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}"
        }

        val toInsert = mutableListOf<WordCard>()
        var updatedCount = 0
        var preservedCount = 0

        remoteCards.forEach { remote ->
            val key = "${remote.word.lowercase().trim()}||${remote.origin.lowercase().trim()}"
            val current = existingMap[key]
            if (current == null) {
                toInsert.add(
                    remote.copy(
                        id = 0,
                        repetitions = 0,
                        intervalDays = 0,
                        easinessFactor = 2.5f,
                        nextReviewTimestamp = System.currentTimeMillis(),
                        isUserAdded = false
                    )
                )
            } else {
                if (current.repetitions > 0 || current.isUserAdded) {
                    preservedCount++
                }
                val merged = if (current.isUserAdded) {
                    // Never overwrite user's custom word/translation; only enrich blank metadata
                    current.copy(
                        pronunciation = current.pronunciation.ifBlank { remote.pronunciation },
                        culturalContext = current.culturalContext.ifBlank { remote.culturalContext },
                        exampleSentence = current.exampleSentence.ifBlank { remote.exampleSentence },
                        exampleTranslation = current.exampleTranslation.ifBlank { remote.exampleTranslation }
                    )
                } else {
                    current.copy(
                        translation = remote.translation.ifBlank { current.translation },
                        category = remote.category.ifBlank { current.category },
                        pronunciation = remote.pronunciation.ifBlank { current.pronunciation },
                        culturalContext = remote.culturalContext.ifBlank { current.culturalContext },
                        exampleSentence = remote.exampleSentence.ifBlank { current.exampleSentence },
                        exampleTranslation = remote.exampleTranslation.ifBlank { current.exampleTranslation }
                    )
                }

                if (merged != current) {
                    repository.updateWordCard(merged)
                    updatedCount++
                }
            }
        }

        if (toInsert.isNotEmpty()) {
            repository.insertWordCards(toInsert)
        }

        return Triple(toInsert.size, updatedCount, preservedCount)
    }
}
