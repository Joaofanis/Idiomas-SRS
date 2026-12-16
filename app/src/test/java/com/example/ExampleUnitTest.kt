package com.example

import com.example.data.api.GeminiManager
import com.example.data.audio.VoiceAudioManager
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.example.data.repository.GitHubSyncManager
import com.example.data.repository.WordBackupHelper
import com.example.data.security.SecureKeyStoreManager
import com.example.data.srs.SrsEngine
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    // ==========================================
    // TESTES DO MOTOR SRS (SM-2 PURO)
    // ==========================================

    private fun createTestCard(
        id: Int = 1,
        word: String = "Apple",
        translation: String = "Maçã",
        repetitions: Int = 0,
        intervalDays: Int = 0,
        easinessFactor: Float = 2.5f
    ): WordCard {
        return WordCard(
            id = id,
            word = word,
            translation = translation,
            pronunciation = "É-pou",
            category = "Alimentos",
            origin = "Inglês",
            culturalContext = "Fruta comum.",
            isUserAdded = false,
            difficulty = 1,
            easinessFactor = easinessFactor,
            intervalDays = intervalDays,
            repetitions = repetitions
        )
    }

    private fun createTestLog(
        wordCardId: Int = 1,
        isCorrect: Boolean = true,
        ratingValue: Int = 4,
        timestamp: Long = System.currentTimeMillis()
    ): ReviewLog {
        return ReviewLog(
            wordCardId = wordCardId,
            word = "Apple",
            translation = "Maçã",
            timestamp = timestamp,
            isCorrect = isCorrect,
            ratingValue = ratingValue,
            responseTyped = "Maçã",
            reviewType = "RECOGNITION"
        )
    }

    @Test
    fun srsEngine_intervalProgressionOnSuccess() {
        val baseTime = 1_700_000_000_000L

        // Repetição 0 (Primeiro acerto) -> Intervalo 1 dia
        val card0 = createTestCard(id = 1, repetitions = 0, intervalDays = 0, easinessFactor = 2.5f)
        val result0 = SrsEngine.calculateSm2(card0, rating = 4, currentTime = baseTime)
        assertEquals(1, result0.repetitions)
        assertEquals(1, result0.intervalDays)
        assertTrue(result0.easinessFactor >= 2.5f)
        assertEquals(baseTime + 1 * 86_400_000L, result0.nextReviewTimestamp)

        // Repetição 1 (Segundo acerto) -> Intervalo 3 dias
        val card1 = card0.copy(repetitions = 1, intervalDays = 1, easinessFactor = 2.5f)
        val result1 = SrsEngine.calculateSm2(card1, rating = 4, currentTime = baseTime)
        assertEquals(2, result1.repetitions)
        assertEquals(3, result1.intervalDays)
        assertEquals(baseTime + 3 * 86_400_000L, result1.nextReviewTimestamp)

        // Repetição 2 (Terceiro acerto) -> Intervalo 3 * 2.5 = 7.5 -> 8 dias
        val card2 = card0.copy(repetitions = 2, intervalDays = 3, easinessFactor = 2.5f)
        val result2 = SrsEngine.calculateSm2(card2, rating = 4, currentTime = baseTime)
        assertEquals(3, result2.repetitions)
        assertEquals(8, result2.intervalDays)
    }

    @Test
    fun srsEngine_easinessFactorFloorAt1Point3() {
        val card = createTestCard(id = 2, repetitions = 1, intervalDays = 3, easinessFactor = 1.35f)
        
        // Rating 0 penaliza o EF (-0.2 no erro), respeitando piso seguro 1.3f
        val resultError = SrsEngine.calculateSm2(card, rating = 0)
        assertEquals(1.3f, resultError.easinessFactor, 0.001f)

        // Mesmo com rating 3 repetidas vezes em EF baixo, não fura o piso 1.3f
        val resultLowSuccess = SrsEngine.calculateSm2(card.copy(easinessFactor = 1.3f), rating = 3)
        assertEquals(1.3f, resultLowSuccess.easinessFactor, 0.001f)
    }

    @Test
    fun srsEngine_errorResetsRepetitionsAndInterval() {
        val baseTime = 1_700_000_000_000L
        val strongCard = createTestCard(id = 3, repetitions = 6, intervalDays = 25, easinessFactor = 2.6f)

        // Ao errar (rating < 3), reseta para repetições = 0 e agendamento imediato (intervalo = 0)
        val lapsed = SrsEngine.calculateSm2(strongCard, rating = 1, currentTime = baseTime)
        assertEquals(0, lapsed.repetitions)
        assertEquals(0, lapsed.intervalDays)
        assertTrue(lapsed.nextReviewTimestamp <= baseTime)
        assertEquals(2.4f, lapsed.easinessFactor, 0.001f)
    }

    @Test
    fun srsEngine_streakCalculation() {
        val calendar = Calendar.getInstance()
        val nowMs = calendar.timeInMillis

        // 1. Sem revisões -> streak 0
        assertEquals(0, SrsEngine.calculateStreak(emptyList(), nowMs).currentStreakDays)

        // 2. Revisão realizada hoje -> streak 1
        val logToday = createTestLog(wordCardId = 1, timestamp = nowMs)
        assertEquals(1, SrsEngine.calculateStreak(listOf(logToday), nowMs).currentStreakDays)

        // 3. Revisões consecutivas (hoje e ontem) -> streak 2
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        val logYesterday = createTestLog(wordCardId = 2, timestamp = calendar.timeInMillis)
        assertEquals(2, SrsEngine.calculateStreak(listOf(logToday, logYesterday), nowMs).currentStreakDays)

        // 4. Múltiplas revisões no mesmo dia não inflacionam a ofensiva
        val logToday2 = createTestLog(wordCardId = 3, timestamp = nowMs + 1000)
        assertEquals(2, SrsEngine.calculateStreak(listOf(logToday, logToday2, logYesterday), nowMs).currentStreakDays)

        // 5. Salto de 2 dias (gap) -> reinicia a contagem
        calendar.add(Calendar.DAY_OF_YEAR, -2) // 3 dias atrás
        val logOld = createTestLog(wordCardId = 4, timestamp = calendar.timeInMillis)
        assertEquals(2, SrsEngine.calculateStreak(listOf(logToday, logYesterday, logOld), nowMs).currentStreakDays)
    }

    @Test
    fun srsEngine_retentionCalculation() {
        val logs = listOf(
            createTestLog(wordCardId = 1, isCorrect = true),
            createTestLog(wordCardId = 2, isCorrect = true),
            createTestLog(wordCardId = 3, isCorrect = false),
            createTestLog(wordCardId = 4, isCorrect = true)
        )
        // 3 acertos em 4 revisões -> 75%
        val retention = SrsEngine.calculateRetention(logs)
        assertEquals(75f, retention, 0.01f)

        // Lista vazia retorna 0%
        assertEquals(0f, SrsEngine.calculateRetention(emptyList()), 0.01f)
    }

    // ==========================================
    // TESTES DE CRIPTOGRAFIA (KEYSTORE VAULT)
    // ==========================================

    @Test
    fun secureKeyStoreManager_encryptionRoundtrip() {
        val originalKey = "sk-or-v1-testkey123456789-openrouter-free"
        val encrypted = SecureKeyStoreManager.encrypt(originalKey)
        assertNotNull(encrypted)
        assertNotEquals(originalKey, encrypted)

        val decrypted = SecureKeyStoreManager.decrypt(encrypted)
        assertEquals(originalKey, decrypted)
    }

    // ==========================================
    // TESTES DE SEGURANÇA E BACKUP DO GITHUB SYNC
    // ==========================================

    @Test
    fun backupJsonRoundtrip_preservesSrsAndExampleSentence() {
        val cards = listOf(
            WordCard(
                id = 42,
                word = "Resilient",
                translation = "Resiliente",
                pronunciation = "Ri-zí-li-ent",
                category = "Qualidades",
                origin = "Inglês",
                culturalContext = "Capacidade de adaptação.",
                isUserAdded = true,
                difficulty = 2,
                easinessFactor = 2.6f,
                intervalDays = 6,
                repetitions = 3,
                nextReviewTimestamp = 1765000000000L,
                exampleSentence = "She remained resilient during the challenge.",
                exampleTranslation = "Ela permaneceu resiliente durante o desafio."
            )
        )

        val json = WordBackupHelper.serializeFullBackupToJson(cards)
        val restored = WordBackupHelper.parseBackupFromJson(json)

        assertEquals(1, restored.size)
        assertEquals(0, restored[0].id)
        assertEquals("Resilient", restored[0].word)
        assertEquals(3, restored[0].repetitions)
        assertEquals(6, restored[0].intervalDays)
        assertEquals("She remained resilient during the challenge.", restored[0].exampleSentence)
        assertEquals("Ela permaneceu resiliente durante o desafio.", restored[0].exampleTranslation)
    }

    @Test
    fun githubSync_securityHostAndSchemeValidation() {
        // Rejeita conexões sem HTTPS
        val insecureResult = GitHubSyncManager.validateGitHubUrl("http://github.com/user/repo/file.json")
        assertTrue(insecureResult.isFailure)
        assertTrue(insecureResult.exceptionOrNull()?.message?.contains("HTTPS") == true)

        // Rejeita domínios externos não-GitHub (prevenção de SSRF / exfiltração)
        val externalResult = GitHubSyncManager.validateGitHubUrl("https://malicious-external-site.com/payload.json")
        assertTrue(externalResult.isFailure)
        assertTrue(externalResult.exceptionOrNull()?.message?.contains("não autorizado") == true)

        // Aceita URLs válidas no formato do GitHub
        val validGitHubUrl = GitHubSyncManager.validateGitHubUrl("https://raw.githubusercontent.com/joaofanis/Idiomas-SRS/main/updates.json")
        assertTrue(validGitHubUrl.isSuccess)

        val parsed = GitHubSyncManager.parseGitHubSource("https://github.com/joaofanis/Idiomas-SRS.git", "main")
        assertNotNull(parsed)
        assertEquals("joaofanis", parsed!!.owner)
        assertEquals("Idiomas-SRS", parsed.repo)
        assertEquals("main", parsed.branch)
    }

    @Test
    fun githubSync_parsesRepoSlugUrlAndCatalogJson() {
        val fromSlug = GitHubSyncManager.parseGitHubSource("joaofanis/Idiomas-SRS", "main")
        assertNotNull(fromSlug)
        assertEquals("joaofanis", fromSlug!!.owner)
        assertEquals("Idiomas-SRS", fromSlug.repo)
        assertEquals("main", fromSlug.branch)

        val catalogJson = """
            {
                "catalogVersion": 2,
                "words": [
                    {
                        "word": "Insight",
                        "translation": "Percepção",
                        "origin": "Inglês",
                        "category": "Trabalho",
                        "exampleSentence": "That was a helpful insight.",
                        "exampleTranslation": "Essa foi uma percepção útil."
                    }
                ]
            }
        """.trimIndent()
        val entries = GitHubSyncManager.parseVocabularyEntries(catalogJson)
        assertEquals(1, entries.size)
        assertEquals("Insight", entries[0].word)
        assertEquals("Percepção", entries[0].translation)
        assertEquals(false, entries[0].isUserAdded)

        val apkUrl = GitHubSyncManager.resolveApkDownloadUrl(
            apkUrlOrPath = "releases/Idiomas-SRS-v1.0.apk",
            owner = "joaofanis",
            repo = "Idiomas-SRS",
            branch = "main"
        )
        assertEquals("https://github.com/joaofanis/Idiomas-SRS/raw/main/releases/Idiomas-SRS-v1.0.apk", apkUrl)
    }

    @Test
    fun githubSync_sanitizesWhitespaceAndSchemelessUrls() {
        val withSpaceAfterSlash = GitHubSyncManager.parseGitHubSource("Joaofanis/ Idiomas-SRS", "main")
        assertNotNull(withSpaceAfterSlash)
        assertEquals("Joaofanis", withSpaceAfterSlash!!.owner)
        assertEquals("Idiomas-SRS", withSpaceAfterSlash.repo)

        val withSpacesAround = GitHubSyncManager.parseGitHubSource("  Joaofanis / Idiomas-SRS  ", " main ")
        assertNotNull(withSpacesAround)
        assertEquals("Joaofanis", withSpacesAround!!.owner)
        assertEquals("Idiomas-SRS", withSpacesAround.repo)
        assertEquals("main", withSpacesAround.branch)

        val schemelessUrl = GitHubSyncManager.parseGitHubSource("github.com/Joaofanis/Idiomas-SRS", "main")
        assertNotNull(schemelessUrl)
        assertEquals("Joaofanis", schemelessUrl!!.owner)
        assertEquals("Idiomas-SRS", schemelessUrl.repo)
    }

    @Test
    fun openRouter_keySanitizationErrorParsingAndThinkCleaning() {
        val dirtyKey = "  \"Bearer sk-or-v1-\u200Babc123\ndef\"  "
        assertEquals("sk-or-v1-abc123def", SecureKeyStoreManager.sanitizeApiKey(dirtyKey))

        val errorJson = """{"error":{"message":"No endpoints found matching your data policy","code":404}}"""
        assertEquals(
            "No endpoints found matching your data policy",
            GeminiManager.parseOpenRouterErrorBody(errorJson)
        )

        val rawModelOutput = """
            <think>
            Let me think {ignored braces inside thinking}.
            </think>
            ```json
            {"sentence":"Hello world","translation":"Olá mundo"}
            ```
        """.trimIndent()
        assertEquals(
            """{"sentence":"Hello world","translation":"Olá mundo"}""",
            GeminiManager.cleanMarkdownJson(rawModelOutput)
        )
    }

    @Test
    fun openRouter_keyMaskingFormatValidationAndHttpErrors() {
        assertEquals(
            "sk-or-v1-••••••abcd",
            SecureKeyStoreManager.maskApiKey("sk-or-v1-1234567890abcd")
        )
        assertEquals("", SecureKeyStoreManager.maskApiKey(""))

        assertNull(GeminiManager.validateKeyFormat("sk-or-v1-validprefix12345"))
        val geminiErr = GeminiManager.validateKeyFormat("AIzaSyFakeGeminiKey123")
        assertNotNull(geminiErr)
        assertTrue(geminiErr!!.contains("sk-or-v1-"))
        assertTrue(geminiErr.contains("AIza"))

        val randomErr = GeminiManager.validateKeyFormat("qualquer-texto")
        assertNotNull(randomErr)
        assertTrue(randomErr!!.contains("sk-or-v1-"))

        assertEquals(
            "Chave inválida ou expirada. Gere uma nova em openrouter.ai/keys.",
            GeminiManager.mapKeyValidationHttpError(401)
        )
        assertEquals(
            "Falta liberar os modelos gratuitos em openrouter.ai/settings/privacy.",
            GeminiManager.mapKeyValidationHttpError(403)
        )
        assertEquals(
            "Limite do plano gratuito atingido. Aguarde e tente de novo.",
            GeminiManager.mapKeyValidationHttpError(429)
        )
        assertEquals(
            listOf(
                "nvidia/nemotron-3.5-lightning:free",
                "~z-ai/glm-latest:free"
            ),
            GeminiManager.AUTHORIZED_TEXT_FREE_MODELS
        )
    }

    @Test
    fun voiceAudio_wavHeaderAndSttResponseParsing() {
        val header = VoiceAudioManager.buildWavHeader(pcmDataSize = 32000)
        assertEquals(44, header.size)
        assertEquals("RIFF", String(header.copyOfRange(0, 4)))
        assertEquals("WAVE", String(header.copyOfRange(8, 12)))
        assertEquals("fmt ", String(header.copyOfRange(12, 16)))
        assertEquals("data", String(header.copyOfRange(36, 40)))

        val standardJson = """{"text":"Hello teacher, how are you?"}"""
        assertEquals(
            "Hello teacher, how are you?",
            GeminiManager.parseTranscriptionResponse(standardJson).getOrNull()
        )

        val altTranscriptJson = """{"transcript":"Good morning"}"""
        assertEquals(
            "Good morning",
            GeminiManager.parseTranscriptionResponse(altTranscriptJson).getOrNull()
        )

        val errorJson = """{"error":{"code":400,"message":"Invalid audio format"}}"""
        val errResult = GeminiManager.parseTranscriptionResponse(errorJson)
        assertTrue(errResult.isFailure)
        assertTrue(errResult.exceptionOrNull()?.message?.contains("Invalid audio format") == true)

        val emptyJson = """{"text":"   "}"""
        assertTrue(GeminiManager.parseTranscriptionResponse(emptyJson).isFailure)
    }
}
