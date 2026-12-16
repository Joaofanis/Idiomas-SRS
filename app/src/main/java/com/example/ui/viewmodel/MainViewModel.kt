package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeneratedDialogue
import com.example.data.api.GeminiEvaluationResponse
import com.example.data.api.GeminiGeneratedWord
import com.example.data.api.GeminiManager
import com.example.data.api.OpenRouterHttpException
import com.example.data.audio.AudioPlaybackState
import com.example.data.audio.NativeSpeechRecognizer
import com.example.data.audio.SoundEffectsManager
import com.example.data.audio.VoiceAudioManager
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.example.BuildConfig
import com.example.data.model.LanguageProgress
import com.example.data.model.WordBankProgress
import com.example.data.repository.GitHubAppUpdateInfo
import com.example.data.repository.GitHubSyncManager
import com.example.data.repository.WordBackupHelper
import com.example.data.repository.WordRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class VoiceCaptureTarget {
    CARD_PRONUNCIATION,
    WRITING_ANSWER,
    LISTENING_DICTATION,
    SEGMENT_PRONUNCIATION,
    VOICE_CONVERSATION
}

enum class ReadingFormat {
    TEXT,
    DIALOGUE
}

enum class StudyFocusMode(val label: String) {
    ALL("Padrão"),
    HARD("Difíceis"),
    DUE("Atrasadas")
}

data class StreakStats(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val studiedTodayCount: Int = 0,
    val dailyGoalTarget: Int = 10,
    val goalCompletedToday: Boolean = false,
    val currentLevel: Int = 1,
    val xpInCurrentLevel: Int = 0,
    val xpPerLevel: Int = 10
)

data class PronunciationResult(
    val targetText: String,
    val spokenText: String,
    val similarityPercent: Int,
    val isPassed: Boolean,
    val feedback: String
)

data class VoiceConversationTurn(
    val isUser: Boolean,
    val text: String,
    val translation: String? = null,
    val correction: String? = null
)

data class GitHubUpdateVisualEvent(
    val id: Long,
    val title: String,
    val detail: String,
    val addedWords: Int,
    val updatedWords: Int,
    val hasApkUpdate: Boolean = false
)

data class CardWithChoices(
    val card: WordCard,
    val choices: List<String>
)

data class SessionCompletionSummary(
    val language: String,
    val totalAnswered: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val accuracyPercent: Int,
    val learnedTotal: Int,
    val totalWordsInDeck: Int,
    val retentionPercent: Int
)

class MainViewModel(
    application: Application,
    private val repository: WordRepository
) : AndroidViewModel(application) {

    // --- Configurações do Usuário ---
    private val prefs = application.getSharedPreferences("yvyra_prefs", android.content.Context.MODE_PRIVATE)
    private val voiceAudioManager = VoiceAudioManager(application.applicationContext, viewModelScope)
    private val nativeSpeechRecognizer = NativeSpeechRecognizer(application.applicationContext)
    private val soundEffectsManager = SoundEffectsManager(prefs.getBoolean("sound_effects_enabled", true))

    val audioPlaybackState: StateFlow<AudioPlaybackState> = voiceAudioManager.playbackState
    val lastAudioSourceIsNeural: StateFlow<Boolean?> = voiceAudioManager.lastAudioSourceIsNeural

    // Mecanismo de Reconhecimento de Voz: "AUTO" (OpenRouter com fallback nativo) ou "NATIVE" (Nativo do Android direto, custo zero)
    private val _speechRecognitionEngine = MutableStateFlow(
        prefs.getString("speech_recognition_engine", "AUTO") ?: "AUTO"
    )
    val speechRecognitionEngine: StateFlow<String> = _speechRecognitionEngine.asStateFlow()

    private val _isNativeListening = MutableStateFlow(false)
    val isNativeListening: StateFlow<Boolean> = _isNativeListening.asStateFlow()
    
    val appVersion = "${BuildConfig.VERSION_NAME}-github.sync"

    private val _userName = MutableStateFlow(prefs.getString("user_name", "Viajante") ?: "Viajante")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _timeShiftDays = MutableStateFlow(prefs.getInt("time_shift_days", 0))
    val timeShiftDays: StateFlow<Int> = _timeShiftDays.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("Inglês")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _soundEffectsEnabled = MutableStateFlow(prefs.getBoolean("sound_effects_enabled", true))
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    private val _dailyGoalTarget = MutableStateFlow(prefs.getInt("daily_goal_target", 10).coerceIn(5, 50))
    val dailyGoalTarget: StateFlow<Int> = _dailyGoalTarget.asStateFlow()

    private val _studyFocusMode = MutableStateFlow(StudyFocusMode.ALL)
    val studyFocusMode: StateFlow<StudyFocusMode> = _studyFocusMode.asStateFlow()

    private val _milestoneBannerMessage = MutableStateFlow<String?>(null)
    val milestoneBannerMessage: StateFlow<String?> = _milestoneBannerMessage.asStateFlow()

    private val _generatingExampleCardId = MutableStateFlow<Int?>(null)
    val generatingExampleCardId: StateFlow<Int?> = _generatingExampleCardId.asStateFlow()

    private val _exampleErrorMessage = MutableStateFlow<String?>(null)
    val exampleErrorMessage: StateFlow<String?> = _exampleErrorMessage.asStateFlow()

    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    // --- Sincronização Direta com GitHub (Sem Reinstalar e Sem Perder Progresso) ---
    private val _githubRepoSource = MutableStateFlow(prefs.getString("github_repo_source", "").orEmpty())
    val githubRepoSource: StateFlow<String> = _githubRepoSource.asStateFlow()

    private val _githubBranch = MutableStateFlow(prefs.getString("github_branch", "main").orEmpty().ifBlank { "main" })
    val githubBranch: StateFlow<String> = _githubBranch.asStateFlow()

    private val _autoSyncGitHubOnStart = MutableStateFlow(prefs.getBoolean("github_auto_sync", false))
    val autoSyncGitHubOnStart: StateFlow<Boolean> = _autoSyncGitHubOnStart.asStateFlow()

    private val _isSyncingGitHub = MutableStateFlow(false)
    val isSyncingGitHub: StateFlow<Boolean> = _isSyncingGitHub.asStateFlow()

    private val _githubSyncStatus = MutableStateFlow<String?>(null)
    val githubSyncStatus: StateFlow<String?> = _githubSyncStatus.asStateFlow()

    private val _githubSyncIsSuccess = MutableStateFlow<Boolean?>(null)
    val githubSyncIsSuccess: StateFlow<Boolean?> = _githubSyncIsSuccess.asStateFlow()

    private val _githubUpdateSuccessEvent = MutableStateFlow<GitHubUpdateVisualEvent?>(null)
    val githubUpdateSuccessEvent: StateFlow<GitHubUpdateVisualEvent?> = _githubUpdateSuccessEvent.asStateFlow()

    private var githubSuccessBannerJob: Job? = null

    private val _lastGitHubSyncTimeText = MutableStateFlow(prefs.getString("last_github_sync_text", null))
    val lastGitHubSyncTimeText: StateFlow<String?> = _lastGitHubSyncTimeText.asStateFlow()

    private val _availableApkUpdate = MutableStateFlow<GitHubAppUpdateInfo?>(null)
    val availableApkUpdate: StateFlow<GitHubAppUpdateInfo?> = _availableApkUpdate.asStateFlow()

    // --- Chave OpenRouter Configurável no App (modelos gratuitos) ---
    private val _hasOpenRouterKey = MutableStateFlow(false)
    val hasOpenRouterKey: StateFlow<Boolean> = _hasOpenRouterKey.asStateFlow()

    private val _hasUserOpenRouterKey = MutableStateFlow(false)
    val hasUserOpenRouterKey: StateFlow<Boolean> = _hasUserOpenRouterKey.asStateFlow()

    private val _hasBuildConfigOpenRouterKey = MutableStateFlow(false)
    val hasBuildConfigOpenRouterKey: StateFlow<Boolean> = _hasBuildConfigOpenRouterKey.asStateFlow()

    private val _savedOpenRouterKey = MutableStateFlow("")
    val savedOpenRouterKey: StateFlow<String> = _savedOpenRouterKey.asStateFlow()

    private val _showApiKeyDialog = MutableStateFlow(false)
    val showApiKeyDialog: StateFlow<Boolean> = _showApiKeyDialog.asStateFlow()

    private val _isTestingApiKey = MutableStateFlow(false)
    val isTestingApiKey: StateFlow<Boolean> = _isTestingApiKey.asStateFlow()

    private val _apiKeyDialogError = MutableStateFlow<String?>(null)
    val apiKeyDialogError: StateFlow<String?> = _apiKeyDialogError.asStateFlow()

    private val _apiKeyTestResultMessage = MutableStateFlow<String?>(null)
    val apiKeyTestResultMessage: StateFlow<String?> = _apiKeyTestResultMessage.asStateFlow()

    private val _apiKeyTestIsSuccess = MutableStateFlow<Boolean?>(null)
    val apiKeyTestIsSuccess: StateFlow<Boolean?> = _apiKeyTestIsSuccess.asStateFlow()

    // Banner global temporário para feedback visual imediato em qualquer aba
    private val _apiKeyFeedbackBanner = MutableStateFlow<Pair<Boolean, String>?>(null)
    val apiKeyFeedbackBanner: StateFlow<Pair<Boolean, String>?> = _apiKeyFeedbackBanner.asStateFlow()

    private var apiKeyBannerDismissJob: Job? = null

    // --- Módulo de Escrita Criativa ---
    private val _creativeWritingWord = MutableStateFlow<WordCard?>(null)
    val creativeWritingWord: StateFlow<WordCard?> = _creativeWritingWord.asStateFlow()

    private val _creativeWritingSentence = MutableStateFlow("")
    val creativeWritingSentence: StateFlow<String> = _creativeWritingSentence.asStateFlow()

    private val _isEvaluatingCreativeWriting = MutableStateFlow(false)
    val isEvaluatingCreativeWriting: StateFlow<Boolean> = _isEvaluatingCreativeWriting.asStateFlow()

    private val _creativeWritingFeedback = MutableStateFlow<String?>(null)
    val creativeWritingFeedback: StateFlow<String?> = _creativeWritingFeedback.asStateFlow()

    // --- Estados da UI de Treinamento/Sessão ---
    private val _stableReviewQueue = MutableStateFlow<List<WordCard>>(emptyList())
    val stableReviewQueue: StateFlow<List<WordCard>> = _stableReviewQueue.asStateFlow()

    private val _currentCardIndex = MutableStateFlow(0)
    val currentCardIndex: StateFlow<Int> = _currentCardIndex.asStateFlow()

    private val _isCardFlipped = MutableStateFlow(false)
    val isCardFlipped: StateFlow<Boolean> = _isCardFlipped.asStateFlow()

    private val _userAnswerText = MutableStateFlow("")
    val userAnswerText: StateFlow<String> = _userAnswerText.asStateFlow()

    private val _preferredReviewType = MutableStateFlow("RECOGNITION")
    val preferredReviewType: StateFlow<String> = _preferredReviewType.asStateFlow()

    private val _selectedQuizOption = MutableStateFlow<String?>(null)
    val selectedQuizOption: StateFlow<String?> = _selectedQuizOption.asStateFlow()

    // --- Filtros de Estudo Avançados por Banco de Palavras (Dashboard) ---
    private val _studyCategoryFilter = MutableStateFlow<String?>(null)
    val studyCategoryFilter: StateFlow<String?> = _studyCategoryFilter.asStateFlow()

    private val _studyDifficultyFilter = MutableStateFlow<Int?>(null)
    val studyDifficultyFilter: StateFlow<Int?> = _studyDifficultyFilter.asStateFlow()

    // --- Autosustentabilidade: Geração automática de palavras ---
    private var lastAutoGenerationTime = 0L
    private val isAutoGenerating = MutableStateFlow(false)

    // --- Estados da validação de digitação (Escrita) ---
    private val _isCheckingAnswer = MutableStateFlow(false)
    val isCheckingAnswer: StateFlow<Boolean> = _isCheckingAnswer.asStateFlow()

    private val _evaluationResult = MutableStateFlow<GeminiEvaluationResponse?>(null)
    val evaluationResult: StateFlow<GeminiEvaluationResponse?> = _evaluationResult.asStateFlow()

    private val _localValidationResult = MutableStateFlow<Boolean?>(null)
    val localValidationResult: StateFlow<Boolean?> = _localValidationResult.asStateFlow()

    private val _writingAiStatusMessage = MutableStateFlow<String?>(null)
    val writingAiStatusMessage: StateFlow<String?> = _writingAiStatusMessage.asStateFlow()

    // --- Resumo de Conclusão da Sequência do Desafio ---
    private val _sessionCorrectCount = MutableStateFlow(0)
    private val _sessionWrongCount = MutableStateFlow(0)
    private val _sessionCompletionSummary = MutableStateFlow<SessionCompletionSummary?>(null)
    val sessionCompletionSummary: StateFlow<SessionCompletionSummary?> = _sessionCompletionSummary.asStateFlow()

    // --- Estado do chat cultural rápido ---
    private val _culturalExplanation = MutableStateFlow<String?>(null)
    val culturalExplanation: StateFlow<String?> = _culturalExplanation.asStateFlow()

    private val _isLoadingExplanation = MutableStateFlow(false)
    val isLoadingExplanation: StateFlow<Boolean> = _isLoadingExplanation.asStateFlow()

    // --- Geração por IA ---
    private val _aiGeneratedWords = MutableStateFlow<List<GeminiGeneratedWord>>(emptyList())
    val aiGeneratedWords: StateFlow<List<GeminiGeneratedWord>> = _aiGeneratedWords.asStateFlow()

    private val _isGeneratingAiWords = MutableStateFlow(false)
    val isGeneratingAiWords: StateFlow<Boolean> = _isGeneratingAiWords.asStateFlow()

    private val _aiGenerationMessage = MutableStateFlow<String?>(null)
    val aiGenerationMessage: StateFlow<String?> = _aiGenerationMessage.asStateFlow()

    // --- Estados do Dicionário (Pesquisa e Filtro) ---
    private val _dictionarySearchQuery = MutableStateFlow("")
    val dictionarySearchQuery: StateFlow<String> = _dictionarySearchQuery.asStateFlow()

    private val _dictionaryCategoryFilter = MutableStateFlow("Todas")
    val dictionaryCategoryFilter: StateFlow<String> = _dictionaryCategoryFilter.asStateFlow()

    fun updateDictionarySearch(query: String) {
        _dictionarySearchQuery.value = query
    }

    fun updateDictionaryCategory(category: String) {
        _dictionaryCategoryFilter.value = category
    }

    // --- Fluxos de dados reativos do Room ---
    val allWordCards: StateFlow<List<WordCard>> = repository.allWordCards
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReviewLogs: StateFlow<List<ReviewLog>> = repository.allReviewLogs
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Fluxos Combinados e Derivados ---
    
    val cardsByLanguage: StateFlow<List<WordCard>> = combine(
        allWordCards,
        _selectedLanguage
    ) { cards, lang ->
        cards.filter { it.origin.equals(lang, ignoreCase = true) }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val languageProgressList: StateFlow<List<LanguageProgress>> = combine(
        allWordCards,
        allReviewLogs,
        _timeShiftDays
    ) { cards, logs, days ->
        val now = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        val endOfTodayCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val endOfToday = endOfTodayCal.timeInMillis

        val logsByCardId = logs.groupBy { it.wordCardId }
        val defaultLanguages = listOf("Inglês", "Espanhol", "Italiano")

        defaultLanguages.map { lang ->
            val langCards = cards.filter { it.origin.equals(lang, ignoreCase = true) }
            val total = langCards.size
            val learnedCards = langCards.filter { it.repetitions > 0 }
            val learnedCount = learnedCards.size

            val langCardIds = langCards.map { it.id }.toSet()
            val langLogs = logs.filter { it.wordCardId in langCardIds }

            val failedCardIds = langCards.mapNotNull { card ->
                val latestLog = logsByCardId[card.id]?.maxByOrNull { it.timestamp }
                if (latestLog != null && !latestLog.isCorrect) card.id else null
            }.toSet()

            val pending = langCards.count { card ->
                (card.repetitions > 0 && card.nextReviewTimestamp <= endOfToday) ||
                (card.repetitions == 0 && card.id in failedCardIds)
            }

            val retentionPercent = when {
                langLogs.isNotEmpty() -> {
                    val correctLogs = langLogs.count { it.isCorrect }
                    (correctLogs.toFloat() / langLogs.size.toFloat()) * 100f
                }
                learnedCount > 0 -> 100f
                else -> 0f
            }

            val hardCount = langCards.count { card ->
                card.easinessFactor < 2.45f || card.id in failedCardIds
            }

            LanguageProgress(
                language = lang,
                totalCount = total,
                learnedCount = learnedCount,
                pendingCount = pending,
                retentionAverage = retentionPercent,
                highDifficultyCount = hardCount
            )
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val srsUpcomingForecast: StateFlow<List<Pair<String, Int>>> = combine(
        cardsByLanguage,
        allReviewLogs,
        _timeShiftDays
    ) { cards, logs, days ->
        val dayMillis = TimeUnit.DAYS.toMillis(1)
        val now = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        val baseCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = baseCal.timeInMillis
        val logsByCardId = logs.groupBy { it.wordCardId }
        val failedCardIds = cards.mapNotNull { card ->
            val latestLog = logsByCardId[card.id]?.maxByOrNull { it.timestamp }
            if (latestLog != null && !latestLog.isCorrect) card.id else null
        }.toSet()

        val sdf = SimpleDateFormat("dd/MM", Locale.getDefault())

        (0..6).map { d ->
            val start = todayStart + d * dayMillis
            val end = start + dayMillis
            val label = if (d == 0) "Hoje" else sdf.format(Date(start))
            val count = if (d == 0) {
                cards.count { card ->
                    (card.repetitions > 0 && card.nextReviewTimestamp < end) ||
                    (card.repetitions == 0 && card.id in failedCardIds)
                }
            } else {
                cards.count { card ->
                    card.repetitions > 0 && card.nextReviewTimestamp in start until end
                }
            }
            label to count
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wordBanksProgress: StateFlow<Map<String, List<WordBankProgress>>> = allWordCards.map { cards ->
        val languages = listOf("Inglês", "Espanhol", "Italiano")
        languages.associateWith { lang ->
            val langCards = cards.filter { it.origin.equals(lang, ignoreCase = true) }
            if (langCards.isEmpty()) return@associateWith emptyList<WordBankProgress>()

            val list = mutableListOf<WordBankProgress>()

            // Group by Categories
            val categories = langCards.map { it.category }.distinct().filter { it.isNotBlank() }.sorted()
            categories.forEach { cat ->
                val catCards = langCards.filter { it.category.equals(cat, ignoreCase = true) }
                val total = catCards.size
                val learned = catCards.count { it.repetitions > 0 }
                val progress = if (total > 0) (learned * 100) / total else 0
                val emoji = when (cat.lowercase().trim()) {
                    "saudações", "cumprimentos" -> "👋"
                    "animais" -> "🐾"
                    "alimentos", "comida", "comidas" -> "🍕"
                    "ações", "verbos" -> "🎬"
                    "cultura" -> "🏛️"
                    "pessoas", "família" -> "👥"
                    "sentimentos", "emoções" -> "❤️"
                    "viagem", "lugares" -> "✈️"
                    "natureza" -> "🌿"
                    "objetos" -> "📦"
                    "básico", "geral" -> "📚"
                    else -> "📖"
                }
                list.add(
                    WordBankProgress(
                        name = cat,
                        type = "category",
                        categoryName = cat,
                        difficultyLevel = null,
                        language = lang,
                        totalCount = total,
                        learnedCount = learned,
                        progressPercent = progress,
                        iconEmoji = emoji
                    )
                )
            }

            // Group by Difficulty Tiers
            val difficulties = listOf(
                1 to ("Nível Inicial" to "🌱"),
                2 to ("Nível Intermediário" to "🌟"),
                3 to ("Nível Avançado" to "🏆")
            )
            difficulties.forEach { (level, info) ->
                val (title, emoji) = info
                val levelCards = langCards.filter { it.difficulty == level }
                val total = levelCards.size
                if (total > 0) {
                    val learned = levelCards.count { it.repetitions > 0 }
                    val progress = (learned * 100) / total
                    list.add(
                        WordBankProgress(
                            name = title,
                            type = "difficulty",
                            categoryName = null,
                            difficultyLevel = level,
                            language = lang,
                            totalCount = total,
                            learnedCount = learned,
                            progressPercent = progress,
                            iconEmoji = emoji
                        )
                    )
                }
            }

            list
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val filteredDictionaryCards: StateFlow<List<WordCard>> = combine(
        cardsByLanguage,
        _dictionarySearchQuery,
        _dictionaryCategoryFilter
    ) { cards, query, category ->
        if (query.isEmpty() && category == "Todas") {
            cards
        } else {
            cards.filter {
                val matchesCategory = category == "Todas" || it.category == category
                val matchesSearch = if (query.isNotEmpty()) {
                    it.word.contains(query, ignoreCase = true) ||
                    it.translation.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
                } else true
                matchesCategory && matchesSearch
            }
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentQueryTimestamp: StateFlow<Long> = _timeShiftDays
        .map { days ->
            System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), System.currentTimeMillis())

    val dictionaryStats: StateFlow<Pair<Int, Int>> = cardsByLanguage
        .map { cards ->
            val total = cards.size
            val learned = cards.count { it.repetitions > 0 }
            total to learned
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0 to 0)

    val availableCategoriesByLanguage: StateFlow<List<String>> = cardsByLanguage
        .map { cards ->
            listOf("Todas") + cards.map { it.category }.distinct().filter { it.isNotBlank() }.sorted()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Todas"))

    val streakStats: StateFlow<StreakStats> = combine(
        allReviewLogs,
        _timeShiftDays,
        _dailyGoalTarget
    ) { logs, shiftDays, goalTarget ->
        val simNow = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(shiftDays.toLong())
        com.example.data.srs.SrsEngine.calculateStreak(logs, simNow, goalTarget)
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StreakStats())

    val focusModeCounts: StateFlow<Pair<Int, Int>> = combine(
        cardsByLanguage,
        allReviewLogs,
        _timeShiftDays
    ) { cards, logs, days ->
        val now = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        val endOfToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val logsByCard = logs.groupBy { it.wordCardId }
        val failedIds = cards.mapNotNull { c ->
            val latest = logsByCard[c.id]?.maxByOrNull { it.timestamp }
            if (latest != null && !latest.isCorrect) c.id else null
        }.toSet()

        val hardCount = cards.count { it.easinessFactor < 2.45f || it.id in failedIds }
        val dueCount = cards.count {
            (it.repetitions > 0 && it.nextReviewTimestamp <= endOfToday) ||
            (it.repetitions == 0 && it.id in failedIds)
        }
        hardCount to dueCount
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0 to 0)

    val reviewQueue: StateFlow<List<WordCard>> = combine(
        cardsByLanguage,
        allReviewLogs,
        _timeShiftDays,
        _studyCategoryFilter,
        _studyDifficultyFilter,
        _studyFocusMode
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val cards = arr[0] as List<WordCard>
        @Suppress("UNCHECKED_CAST")
        val logs = arr[1] as List<ReviewLog>
        val days = arr[2] as Int
        val category = arr[3] as String?
        val difficulty = arr[4] as Int?
        val focusMode = arr[5] as StudyFocusMode

        val currentTime = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        val endOfToday = Calendar.getInstance().apply {
            timeInMillis = currentTime
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val filtered = cards.filter { card ->
            val matchesCat = category == null || card.category.equals(category, ignoreCase = true)
            val matchesDiff = difficulty == null || card.difficulty == difficulty
            matchesCat && matchesDiff
        }

        val logsByCard = logs.groupBy { it.wordCardId }
        val failedIds = filtered.mapNotNull { c ->
            val latest = logsByCard[c.id]?.maxByOrNull { it.timestamp }
            if (latest != null && !latest.isCorrect) c.id else null
        }.toSet()

        when (focusMode) {
            StudyFocusMode.HARD -> {
                filtered
                    .filter { it.easinessFactor < 2.45f || it.id in failedIds }
                    .sortedWith(compareBy<WordCard> { it.easinessFactor }.thenBy { it.nextReviewTimestamp })
                    .take(20)
            }
            StudyFocusMode.DUE -> {
                filtered
                    .filter {
                        (it.repetitions > 0 && it.nextReviewTimestamp <= endOfToday) ||
                        (it.repetitions == 0 && it.id in failedIds)
                    }
                    .sortedBy { it.nextReviewTimestamp }
                    .take(20)
            }
            StudyFocusMode.ALL -> {
                val dueCards = filtered.filter { card ->
                    (card.repetitions > 0 && card.nextReviewTimestamp <= currentTime) ||
                    (card.repetitions == 0 && card.id in failedIds)
                }
                val newCards = filtered.filter { card ->
                    card.repetitions == 0 && card.id !in failedIds
                }.sortedBy { it.id }.take(10)
                (dueCards + newCards).distinctBy { it.id }.sortedBy { it.nextReviewTimestamp }
            }
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTranslations: StateFlow<List<String>> = allWordCards.map { cards ->
        cards.map { it.translation.trim() }.distinct()
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeCardWithChoices: StateFlow<CardWithChoices?> = combine(
        _currentCardIndex,
        stableReviewQueue,
        allTranslations
    ) { index, queue, translations ->
        if (queue.isEmpty() || index >= queue.size) {
            null
        } else {
            val activeCard = queue[index]
            val random = Random(activeCard.id.toLong())
            val correctOpt = activeCard.translation.trim()
            
            val availableIncorrect = translations
                .filter { it.trim().lowercase() != correctOpt.lowercase() }
                .distinctBy { it.trim().lowercase() }

            val incorrectOpts = availableIncorrect.shuffled(random).take(3).toMutableList()
            
            val fallbackOpts = listOf("Olá", "Obrigado", "Bom dia", "Livro", "Amigo", "Café", "Família", "Amor", "Céu", "Mar")
                .map { it.trim() }
                .filter { it.lowercase() != correctOpt.lowercase() && !incorrectOpts.any { i -> i.lowercase() == it.lowercase() } }

            var fallbackIdx = 0
            while (incorrectOpts.size < 3 && fallbackIdx < fallbackOpts.size) {
                val nextFallback = fallbackOpts[fallbackIdx++]
                if (!incorrectOpts.any { i -> i.lowercase() == nextFallback.lowercase() }) {
                    incorrectOpts.add(nextFallback)
                }
            }
            
            while (incorrectOpts.size < 3) {
         if (incorrectOpts.size < 3) incorrectOpts.add("Opção Extra ${incorrectOpts.size + 1}")
            }
            
            val generated = (incorrectOpts + correctOpt).distinctBy { it.lowercase() }.shuffled(random)
            CardWithChoices(activeCard, generated)
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Performance Hub ---

    val studySummary: StateFlow<StudySummaryData> = combine(allReviewLogs, currentQueryTimestamp) { logs, now ->
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = now
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val todayStart = calendar.timeInMillis

        val todayLogs = logs.filter { it.timestamp >= todayStart }
        val correctToday = todayLogs.count { it.isCorrect }
        val accuracy = if (todayLogs.isNotEmpty()) (correctToday * 100) / todayLogs.size else 0

        StudySummaryData(
            todayReviewsCount = todayLogs.size,
            todayCorrectCount = correctToday,
            todayAccuracyPercent = accuracy,
            totalLifetimeReviews = logs.size,
            totalLifetimeCorrect = logs.count { it.isCorrect }
        )
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudySummaryData())

    val weeklyStats: StateFlow<List<Pair<String, Int>>> = allReviewLogs.map { logs ->
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())
        val last7Days = (0..6).map { i ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -i)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            
            val dayStart = cal.timeInMillis
            val dayEnd = dayStart + TimeUnit.DAYS.toMillis(1)
            
            val dayLabel = sdf.format(cal.time)
            val dayCount = logs.count { it.timestamp in dayStart until dayEnd }
            dayLabel to dayCount
        }.reversed()
        last7Days
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wordAccuracyList: StateFlow<List<WordAccuracyItem>> = combine(allWordCards, allReviewLogs) { cards, logs ->
        if (cards.isEmpty()) return@combine emptyList<WordAccuracyItem>()
        
        val logsByCardId = logs.groupBy { it.wordCardId }
        cards.mapNotNull { card ->
            val cardLogs = logsByCardId[card.id]
            if (cardLogs == null || cardLogs.isEmpty()) return@mapNotNull null
            
            val correct = cardLogs.count { it.isCorrect }
            val total = cardLogs.size
            val accuracy = (correct * 100) / total
            
            WordAccuracyItem(
                wordId = card.id,
                word = card.word,
                translation = card.translation,
                origin = card.origin,
                totalReviews = total,
                correctReviews = correct,
                accuracyPercent = accuracy
            )
        }
         .sortedBy { it.accuracyPercent }
         .take(15)
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Modo Leitura & Diálogos Multi-Voz ---
    private val _readingFormat = MutableStateFlow(ReadingFormat.TEXT)
    val readingFormat: StateFlow<ReadingFormat> = _readingFormat.asStateFlow()

    private val _readingText = MutableStateFlow<String?>(null)
    val readingText: StateFlow<String?> = _readingText.asStateFlow()

    private val _readingDialogue = MutableStateFlow<GeneratedDialogue?>(null)
    val readingDialogue: StateFlow<GeneratedDialogue?> = _readingDialogue.asStateFlow()

    private val _activeDialogueTurnIndex = MutableStateFlow<Int?>(null)
    val activeDialogueTurnIndex: StateFlow<Int?> = _activeDialogueTurnIndex.asStateFlow()

    private var dialogueSequenceJob: Job? = null

    private val _readingTextTranslation = MutableStateFlow<String?>(null)
    val readingTextTranslation: StateFlow<String?> = _readingTextTranslation.asStateFlow()

    private val _isTranslatingReading = MutableStateFlow(false)
    val isTranslatingReading: StateFlow<Boolean> = _isTranslatingReading.asStateFlow()

    private val _isLoadingReading = MutableStateFlow(false)
    val isLoadingReading: StateFlow<Boolean> = _isLoadingReading.asStateFlow()

    private val _readingSegmentExplanation = MutableStateFlow<String?>(null)
    val readingSegmentExplanation: StateFlow<String?> = _readingSegmentExplanation.asStateFlow()

    private val _isLoadingSegment = MutableStateFlow(false)
    val isLoadingSegment: StateFlow<Boolean> = _isLoadingSegment.asStateFlow()

    private val _selectedSegment = MutableStateFlow<String?>(null)
    val selectedSegment: StateFlow<String?> = _selectedSegment.asStateFlow()

    // --- Gravação de Voz, Pronúncia e Conversação (Fish Audio Transcribe 2 Pro) ---
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _activeRecordingTarget = MutableStateFlow<VoiceCaptureTarget?>(null)
    val activeRecordingTarget: StateFlow<VoiceCaptureTarget?> = _activeRecordingTarget.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _isTranscribingAudio = MutableStateFlow(false)
    val isTranscribingAudio: StateFlow<Boolean> = _isTranscribingAudio.asStateFlow()

    private val _transcribingTarget = MutableStateFlow<VoiceCaptureTarget?>(null)
    val transcribingTarget: StateFlow<VoiceCaptureTarget?> = _transcribingTarget.asStateFlow()

    private val _voiceErrorMessage = MutableStateFlow<String?>(null)
    val voiceErrorMessage: StateFlow<String?> = _voiceErrorMessage.asStateFlow()

    private val _lastVoiceTarget = MutableStateFlow<VoiceCaptureTarget?>(null)
    val lastVoiceTarget: StateFlow<VoiceCaptureTarget?> = _lastVoiceTarget.asStateFlow()

    private val _voiceFeedbackSuccess = MutableStateFlow<Pair<VoiceCaptureTarget, String>?>(null)
    val voiceFeedbackSuccess: StateFlow<Pair<VoiceCaptureTarget, String>?> = _voiceFeedbackSuccess.asStateFlow()

    private val _cardPronunciationResult = MutableStateFlow<PronunciationResult?>(null)
    val cardPronunciationResult: StateFlow<PronunciationResult?> = _cardPronunciationResult.asStateFlow()

    private val _segmentPronunciationResult = MutableStateFlow<PronunciationResult?>(null)
    val segmentPronunciationResult: StateFlow<PronunciationResult?> = _segmentPronunciationResult.asStateFlow()

    private val _voiceConversationMessages = MutableStateFlow<List<VoiceConversationTurn>>(emptyList())
    val voiceConversationMessages: StateFlow<List<VoiceConversationTurn>> = _voiceConversationMessages.asStateFlow()

    private val _isProcessingConversation = MutableStateFlow(false)
    val isProcessingConversation: StateFlow<Boolean> = _isProcessingConversation.asStateFlow()

    private var recordingTimerJob: Job? = null

    // --- Métodos de Ação ---

    fun updateUserName(newName: String) {
        _userName.value = newName
        prefs.edit().putString("user_name", newName).apply()
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        _soundEffectsEnabled.value = enabled
        soundEffectsManager.isEnabled = enabled
        prefs.edit().putBoolean("sound_effects_enabled", enabled).apply()
        if (enabled) {
            soundEffectsManager.play(SoundEffectsManager.SoundCue.SUCCESS)
        }
    }

    fun playTestSoundEffect() {
        soundEffectsManager.play(SoundEffectsManager.SoundCue.LEVEL_UP)
    }

    fun setDailyGoalTarget(target: Int) {
        val clamped = target.coerceIn(5, 50)
        _dailyGoalTarget.value = clamped
        prefs.edit().putInt("daily_goal_target", clamped).apply()
    }

    fun setStudyFocusMode(mode: StudyFocusMode) {
        _studyFocusMode.value = mode
        resetSessionState()
    }

    fun dismissMilestoneBanner() {
        _milestoneBannerMessage.value = null
    }

    fun advanceTimeByDays(days: Int) {
        val currentDays = _timeShiftDays.value
        val newDays = currentDays + days
        _timeShiftDays.value = newDays
        prefs.edit().putInt("time_shift_days", newDays).apply()
        resetSessionState()
    }

    fun resetTimeShift() {
        _timeShiftDays.value = 0
        prefs.edit().putInt("time_shift_days", 0).apply()
        resetSessionState()
    }

    fun resetAllSrs() {
        viewModelScope.launch {
            repository.resetAllSrsForInstantReview()
            resetSessionState()
        }
    }

    fun openApiKeyDialog() {
        _apiKeyDialogError.value = null
        _showApiKeyDialog.value = true
    }

    fun dismissApiKeyDialog() {
        if (_isTestingApiKey.value) return
        _apiKeyDialogError.value = null
        _showApiKeyDialog.value = false
    }

    fun clearApiKeyDialogError() {
        _apiKeyDialogError.value = null
    }

    private fun refreshOpenRouterKeyState() {
        _hasUserOpenRouterKey.value = GeminiManager.hasUserRuntimeOpenRouterKey()
        _hasBuildConfigOpenRouterKey.value = GeminiManager.hasBuildConfigOpenRouterKey()
        _hasOpenRouterKey.value = GeminiManager.hasOpenRouterKey()
    }

    fun dismissApiKeyFeedbackBanner() {
        apiKeyBannerDismissJob?.cancel()
        _apiKeyFeedbackBanner.value = null
    }

    private fun showGlobalApiKeyBanner(isSuccess: Boolean, message: String, autoDismissMs: Long = 6000L) {
        apiKeyBannerDismissJob?.cancel()
        _apiKeyFeedbackBanner.value = isSuccess to message
        if (autoDismissMs > 0L) {
            apiKeyBannerDismissJob = viewModelScope.launch {
                delay(autoDismissMs)
                _apiKeyFeedbackBanner.value = null
            }
        }
    }

    fun saveOpenRouterApiKey(key: String) {
        if (_isTestingApiKey.value) return
        val clean = com.example.data.security.SecureKeyStoreManager.sanitizeApiKey(key)
        val formatError = GeminiManager.validateKeyFormat(clean)
        if (formatError != null) {
            _apiKeyDialogError.value = formatError
            return
        }

        viewModelScope.launch {
            _isTestingApiKey.value = true
            _apiKeyDialogError.value = null
            val testResult = GeminiManager.testOpenRouterKey(clean)
            _isTestingApiKey.value = false

            testResult.fold(
                onSuccess = {
                    val saved = com.example.data.security.SecureKeyStoreManager.saveOpenRouterApiKey(getApplication(), clean)
                    if (!saved) {
                        _apiKeyDialogError.value = "Não foi possível salvar a chave neste aparelho."
                        return@fold
                    }
                    GeminiManager.setRuntimeOpenRouterKey(clean)
                    _savedOpenRouterKey.value = clean
                    refreshOpenRouterKeyState()
                    val successMsg = "Chave validada e salva com segurança neste aparelho (${com.example.data.security.SecureKeyStoreManager.maskApiKey(clean)})."
                    _apiKeyDialogError.value = null
                    _apiKeyTestIsSuccess.value = true
                    _apiKeyTestResultMessage.value = successMsg
                    _showApiKeyDialog.value = false
                    _writingAiStatusMessage.value = null
                    showGlobalApiKeyBanner(isSuccess = true, message = successMsg)
                },
                onFailure = { err ->
                    val msg = (err as? OpenRouterHttpException)?.detail
                        ?: err.message
                        ?: "Sem conexão para testar a chave."
                    _apiKeyDialogError.value = msg
                }
            )
        }
    }

    fun clearOpenRouterApiKey() {
        com.example.data.security.SecureKeyStoreManager.clearOpenRouterApiKey(getApplication())
        GeminiManager.setRuntimeOpenRouterKey("")
        _savedOpenRouterKey.value = ""
        refreshOpenRouterKeyState()
        _apiKeyDialogError.value = null
        _apiKeyTestIsSuccess.value = null
        val clearMsg = if (_hasBuildConfigOpenRouterKey.value) {
            "Chave pessoal removida deste aparelho. O app continua com a chave embutida na compilação."
        } else {
            "Chave pessoal removida deste aparelho."
        }
        _apiKeyTestResultMessage.value = clearMsg
        showGlobalApiKeyBanner(isSuccess = false, message = clearMsg, autoDismissMs = 5000L)
    }

    fun testConfiguredOpenRouterKey() {
        if (_isTestingApiKey.value) return
        val activeKey = _savedOpenRouterKey.value.ifBlank { GeminiManager.getBuildConfigOpenRouterKey() }
        if (activeKey.isBlank()) {
            val noKeyMsg = "Nenhuma chave configurada para testar."
            _apiKeyTestIsSuccess.value = false
            _apiKeyTestResultMessage.value = noKeyMsg
            showGlobalApiKeyBanner(isSuccess = false, message = noKeyMsg)
            return
        }

        viewModelScope.launch {
            _isTestingApiKey.value = true
            _apiKeyTestResultMessage.value = null
            _apiKeyTestIsSuccess.value = null
            val testResult = GeminiManager.testOpenRouterKey(activeKey)
            _isTestingApiKey.value = false

            testResult.fold(
                onSuccess = { okMsg ->
                    _apiKeyTestIsSuccess.value = true
                    _apiKeyTestResultMessage.value = okMsg
                    showGlobalApiKeyBanner(isSuccess = true, message = okMsg)
                },
                onFailure = { err ->
                    val msg = (err as? OpenRouterHttpException)?.detail
                        ?: err.message
                        ?: "Sem conexão para testar a chave."
                    _apiKeyTestIsSuccess.value = false
                    _apiKeyTestResultMessage.value = msg
                    showGlobalApiKeyBanner(isSuccess = false, message = msg)
                }
            )
        }
    }

    fun setSelectedLanguage(lang: String) {
        _selectedLanguage.value = lang
        resetSessionState()
        selectCreativeWritingWord(null)
    }

    fun setStudyCategoryFilter(category: String?) {
        _studyCategoryFilter.value = category
        _studyDifficultyFilter.value = null // Clear difficulty if switching to category
        resetSessionState()
    }

    fun setStudyDifficultyFilter(difficulty: Int?) {
        _studyDifficultyFilter.value = difficulty
        _studyCategoryFilter.value = null // Clear category if switching to difficulty
        resetSessionState()
    }

    fun clearStudyFilters() {
        _studyCategoryFilter.value = null
        _studyDifficultyFilter.value = null
        _studyFocusMode.value = StudyFocusMode.ALL
        resetSessionState()
    }

    fun selectCreativeWritingWord(card: WordCard?) {
        _creativeWritingWord.value = card
        _creativeWritingSentence.value = ""
        _creativeWritingFeedback.value = null
    }

    fun updateCreativeWritingSentence(text: String) {
        _creativeWritingSentence.value = text
    }

    fun submitCreativeWriting() {
        val card = _creativeWritingWord.value ?: return
        val sentence = _creativeWritingSentence.value.trim()
        if (sentence.isEmpty()) return

        if (!GeminiManager.isApiKeyConfigured()) {
            val cleanSentence = normalizeString(sentence)
            val cleanTarget = normalizeString(card.word)
            val usesWord = cleanTarget.isNotEmpty() && cleanSentence.contains(cleanTarget)
            val wordCount = sentence.split(Regex("\\s+")).filter { it.isNotBlank() }.size
            _creativeWritingFeedback.value = buildString {
                if (usesWord && wordCount >= 3) {
                    append("Ótima prática! A palavra-alvo '${card.word}' (${card.translation}) foi usada em uma frase com $wordCount palavras.\n\n")
                } else if (!usesWord) {
                    append("Dica local: tente incluir explicitamente o termo '${card.word}' na sua frase.\n\n")
                } else {
                    append("Tente expandir um pouco mais sua frase usando '${card.word}' com mais contexto.\n\n")
                }
                append("Para receber correção gramatical completa do tutor IA, configure sua chave gratuita do OpenRouter nas Configurações.")
            }
            return
        }

        _isEvaluatingCreativeWriting.value = true
        _creativeWritingFeedback.value = null

        viewModelScope.launch {
            val result = GeminiManager.evaluateCreativeWriting(
                word = card.word,
                translation = card.translation,
                userSentence = sentence
            )
            _isEvaluatingCreativeWriting.value = false
            result.onSuccess { feedback ->
                _creativeWritingFeedback.value = feedback
            }.onFailure { err ->
                _creativeWritingFeedback.value = friendlyAiErrorMessage(
                    err,
                    fallback = "Não foi possível obter o feedback detalhado agora. Verifique sua conexão ou chave gratuita do OpenRouter."
                )
            }
        }
    }

    fun setPreferredReviewType(type: String) {
        _preferredReviewType.value = type
        resetSessionState()
    }

    fun resetSessionState() {
        cancelVoiceCapture()
        stopAudioPlayback()
        _currentCardIndex.value = 0
        _isCardFlipped.value = false
        _userAnswerText.value = ""
        _evaluationResult.value = null
        _localValidationResult.value = null
        _writingAiStatusMessage.value = null
        _culturalExplanation.value = null
        _selectedQuizOption.value = null
        _cardPronunciationResult.value = null
        _voiceErrorMessage.value = null
        _voiceFeedbackSuccess.value = null
        _lastVoiceTarget.value = null
        _sessionCorrectCount.value = 0
        _sessionWrongCount.value = 0
        _sessionCompletionSummary.value = null
        _stableReviewQueue.value = reviewQueue.value
    }

    fun startNextChallengeSequence() {
        resetSessionState()
    }

    fun dismissSessionCompletion() {
        resetSessionState()
    }

    fun nextCard() {
        cancelVoiceCapture()
        stopAudioPlayback()
        _selectedQuizOption.value = null
        _isCardFlipped.value = false
        _userAnswerText.value = ""
        _evaluationResult.value = null
        _localValidationResult.value = null
        _writingAiStatusMessage.value = null
        _culturalExplanation.value = null
        _cardPronunciationResult.value = null
        _voiceErrorMessage.value = null
        _voiceFeedbackSuccess.value = null
        _lastVoiceTarget.value = null

        val queue = _stableReviewQueue.value
        if (queue.isNotEmpty() && _currentCardIndex.value < queue.size - 1) {
            _currentCardIndex.value += 1
        } else if (queue.isNotEmpty()) {
            val totalAnswered = (_sessionCorrectCount.value + _sessionWrongCount.value).coerceAtLeast(queue.size)
            val correct = _sessionCorrectCount.value
            val wrong = _sessionWrongCount.value
            val accuracy = if (totalAnswered > 0) ((correct * 100f) / totalAnswered).toInt().coerceIn(0, 100) else 0
            val lang = _selectedLanguage.value
            val langStats = languageProgressList.value.find { it.language.equals(lang, ignoreCase = true) }
            soundEffectsManager.play(SoundEffectsManager.SoundCue.CHALLENGE_COMPLETE)
            _sessionCompletionSummary.value = SessionCompletionSummary(
                language = lang,
                totalAnswered = totalAnswered,
                correctCount = correct,
                wrongCount = wrong,
                accuracyPercent = accuracy,
                learnedTotal = langStats?.learnedCount ?: 0,
                totalWordsInDeck = langStats?.totalCount ?: 0,
                retentionPercent = (langStats?.retentionAverage ?: accuracy.toFloat()).toInt().coerceIn(0, 100)
            )
        } else {
            _currentCardIndex.value = 0
            _stableReviewQueue.value = reviewQueue.value
        }
    }

    fun flipCard() {
        _isCardFlipped.value = !_isCardFlipped.value
        soundEffectsManager.play(SoundEffectsManager.SoundCue.FLIP)
    }

    fun updateUserAnswer(answer: String) {
        _userAnswerText.value = answer
    }

    private fun recordSessionOutcome(rating: Int) {
        val currentSummary = studySummary.value
        val currentStreak = streakStats.value
        val isCorrect = rating >= 3
        if (isCorrect) {
            _sessionCorrectCount.value += 1
        } else {
            _sessionWrongCount.value += 1
        }

        val hitDailyGoalNow = currentStreak.studiedTodayCount + 1 == currentStreak.dailyGoalTarget
        val leveledUpNow = isCorrect && (currentSummary.totalLifetimeCorrect + 1) % currentStreak.xpPerLevel == 0

        when {
            hitDailyGoalNow -> {
                soundEffectsManager.play(SoundEffectsManager.SoundCue.LEVEL_UP)
                _milestoneBannerMessage.value = "Meta diária de ${currentStreak.dailyGoalTarget} revisões atingida!"
            }
            leveledUpNow -> {
                val newLevel = ((currentSummary.totalLifetimeCorrect + 1) / currentStreak.xpPerLevel) + 1
                soundEffectsManager.play(SoundEffectsManager.SoundCue.LEVEL_UP)
                _milestoneBannerMessage.value = "Nível $newLevel alcançado! Continue assim."
            }
            isCorrect -> {
                soundEffectsManager.play(SoundEffectsManager.SoundCue.SUCCESS)
            }
            else -> {
                soundEffectsManager.play(SoundEffectsManager.SoundCue.ERROR)
            }
        }
    }

    fun selectQuizOption(option: String, activeCard: WordCard) {
        if (_selectedQuizOption.value != null) return
        _selectedQuizOption.value = option
        val isCorrect = option.trim().lowercase() == activeCard.translation.trim().lowercase()
        val rating = if (isCorrect) 5 else 0
        recordSessionOutcome(rating)

        viewModelScope.launch {
            repository.submitReview(
                card = activeCard,
                rating = rating,
                responseTyped = option,
                reviewType = "RECOGNITION",
                currentTime = currentQueryTimestamp.value
            )
            _isCardFlipped.value = true
        }
    }

    fun submitRecognitionRating(card: WordCard, rating: Int) {
        recordSessionOutcome(rating)
        viewModelScope.launch {
            repository.submitReview(
                card = card,
                rating = rating,
                responseTyped = null,
                reviewType = "RECOGNITION",
                currentTime = currentQueryTimestamp.value
            )
            nextCard()
        }
    }

    fun checkWritingAnswerLocal(card: WordCard) {
        val typed = _userAnswerText.value.trim()
        if (typed.isEmpty()) return

        _writingAiStatusMessage.value = null
        val cleanTyped = normalizeString(typed)
        val cleanCorrect = normalizeString(card.translation.trim())

        val isMatch = cleanTyped.equals(cleanCorrect, ignoreCase = true)
        _localValidationResult.value = isMatch

        if (isMatch) {
            recordSessionOutcome(5)
            viewModelScope.launch {
                repository.submitReview(
                    card = card,
                    rating = 5,
                    responseTyped = typed,
                    reviewType = "WRITING",
                    currentTime = currentQueryTimestamp.value
                )
            }
        }
    }

    fun requestEvaluationFromGemini(card: WordCard) {
        val typed = _userAnswerText.value.trim()
        if (typed.isEmpty()) return

        _writingAiStatusMessage.value = null

        if (!GeminiManager.isApiKeyConfigured()) {
            val cleanTyped = normalizeString(typed)
            val cleanExpected = normalizeString(card.translation)
            val dist = levenshteinDistance(cleanTyped, cleanExpected)
            val maxLen = max(cleanTyped.length, cleanExpected.length).coerceAtLeast(1)
            val similarity = (((maxLen - dist).toFloat() / maxLen.toFloat()) * 100f).toInt().coerceIn(0, 100)

            if (similarity >= 75) {
                val response = GeminiEvaluationResponse(
                    isCorrect = true,
                    score = 4,
                    feedback = "Grafia bastante próxima aceita localmente ($similarity% de similaridade com '${card.translation}').",
                    correctTranslation = card.translation
                )
                _evaluationResult.value = response
                recordSessionOutcome(4)
                viewModelScope.launch {
                    repository.submitReview(
                        card = card,
                        rating = 4,
                        responseTyped = typed,
                        reviewType = "WRITING",
                        currentTime = currentQueryTimestamp.value
                    )
                }
            } else {
                _writingAiStatusMessage.value = "Avaliação por IA requer chave gratuita do OpenRouter. Use os botões abaixo para classificar ou configure a chave."
            }
            return
        }

        _isCheckingAnswer.value = true
        _evaluationResult.value = null

        viewModelScope.launch {
            val result = GeminiManager.evaluateAnswer(card.word, card.translation, typed)
            _isCheckingAnswer.value = false

            result.onSuccess { parsedResponse ->
                _evaluationResult.value = parsedResponse
                recordSessionOutcome(parsedResponse.score)
                repository.submitReview(
                    card = card,
                    rating = parsedResponse.score,
                    responseTyped = typed,
                    reviewType = "WRITING",
                    currentTime = currentQueryTimestamp.value
                )
            }.onFailure { exception ->
                _writingAiStatusMessage.value = friendlyAiErrorMessage(
                    exception,
                    fallback = "Não foi possível consultar a IA agora. Classifique manualmente abaixo."
                )
            }
        }
    }

    fun manuallySubmitAnswerClassified(card: WordCard, rating: Int) {
        recordSessionOutcome(rating)
        viewModelScope.launch {
            repository.submitReview(
                card = card,
                rating = rating,
                responseTyped = _userAnswerText.value.ifEmpty { null },
                reviewType = "WRITING",
                currentTime = currentQueryTimestamp.value
            )
            nextCard()
        }
    }

    fun resetCardSrs(card: WordCard) {
        viewModelScope.launch {
            repository.submitReview(
                card = card,
                rating = 0,
                responseTyped = null,
                reviewType = "MANUAL_RESET",
                currentTime = currentQueryTimestamp.value
            )
        }
    }

    fun loadCulturalExplanation(card: WordCard) {
        _isLoadingExplanation.value = true
        _culturalExplanation.value = null
        viewModelScope.launch {
            val result = GeminiManager.explainCulture(card.word, card.translation, card.culturalContext)
            _isLoadingExplanation.value = false
            result.onSuccess { text -> _culturalExplanation.value = text }
              .onFailure { err ->
                  _culturalExplanation.value = friendlyAiErrorMessage(
                      err,
                      fallback = "Não foi possível carregar a explicação cultural agora."
                  )
              }
        }
    }

    fun dismissExplanation() {
        _culturalExplanation.value = null
    }

    fun translateWordsFromAi(userWords: String, origin: String) {
        if (userWords.trim().isEmpty()) {
            _aiGenerationMessage.value = "Por favor, digite pelo menos uma palavra em Português ou no idioma escolhido."
            return
        }
        _isGeneratingAiWords.value = true
        _aiGenerationMessage.value = null
        _aiGeneratedWords.value = emptyList()

        viewModelScope.launch {
            try {
                val result = GeminiManager.translateAndGenerateWords(userWords, origin)
                _isGeneratingAiWords.value = false
                result.onSuccess { list ->
                    if (list.isEmpty()) {
                        _aiGenerationMessage.value = "A IA não conseguiu estruturar os termos. Verifique as palavras e tente novamente."
                    } else {
                        _aiGeneratedWords.value = list
                        _aiGenerationMessage.value = "Geramos ${list.size} cartões! Revise e salve abaixo."
                    }
                }.onFailure { err ->
                    _aiGenerationMessage.value = friendlyAiErrorMessage(
                        err,
                        fallback = "Não foi possível gerar os cartões agora. Verifique sua conexão ou chave OpenRouter."
                    )
                    android.util.Log.e("MainViewModel", "Erro geração IA", err)
                }
            } catch (e: Exception) {
                _isGeneratingAiWords.value = false
                _aiGenerationMessage.value = "Erro inesperado: ${e.localizedMessage}"
            }
        }
    }

    fun saveGeneratedWordToDatabase(word: GeminiGeneratedWord) {
        viewModelScope.launch {
            val card = WordCard(
                word = word.word,
                translation = word.translation,
                pronunciation = word.pronunciation,
                category = word.category,
                origin = word.origin,
                culturalContext = word.culturalContext,
                isUserAdded = true,
                difficulty = (1..3).random()
            )
            repository.insertWordCard(card)
            _aiGeneratedWords.value = _aiGeneratedWords.value.filter { it.word != word.word }
            triggerLocalBackup()
        }
    }

    fun saveAllGeneratedWordsToDatabase(words: List<GeminiGeneratedWord>) {
        if (words.isEmpty()) return
        viewModelScope.launch {
            val cards = words.map { word ->
                WordCard(
                    word = word.word,
                    translation = word.translation,
                    pronunciation = word.pronunciation,
                    category = word.category,
                    origin = word.origin,
                    culturalContext = word.culturalContext,
                    isUserAdded = true,
                    difficulty = (1..3).random()
                )
            }
            repository.insertWordCards(cards)
            // Remove as palavras salvas da lista de forma atômica
            val savedWordsSet = words.map { it.word }.toSet()
            _aiGeneratedWords.value = _aiGeneratedWords.value.filter { it.word !in savedWordsSet }
            _aiGenerationMessage.value = "Todas as ${words.size} palavras foram salvas com sucesso!"
            triggerLocalBackup()
        }
    }

    fun rejectGeneratedWord(word: GeminiGeneratedWord) {
        _aiGeneratedWords.value = _aiGeneratedWords.value.filter { it.word != word.word }
    }

    fun insertManualWord(word: String, trans: String, pron: String, cat: String, origin: String, context: String, difficulty: Int = 1) {
        viewModelScope.launch {
            val card = WordCard(
                word = word.trim(),
                translation = trans.trim(),
                pronunciation = pron.trim().ifEmpty { "Não fornecida" },
                category = cat.trim().ifEmpty { "Geral" },
                origin = origin.trim().ifEmpty { _selectedLanguage.value },
                culturalContext = context.trim().ifEmpty { "Cadastrado manualmente." },
                isUserAdded = true,
                difficulty = difficulty
            )
            repository.insertWordCard(card)
            triggerLocalBackup()
        }
    }

    fun updateWordCard(
        card: WordCard,
        word: String,
        translation: String,
        pronunciation: String,
        category: String,
        origin: String,
        culturalContext: String
    ) {
        val cleanWord = word.trim()
        val cleanTranslation = translation.trim()
        if (cleanWord.isEmpty() || cleanTranslation.isEmpty()) return

        val updated = card.copy(
            word = cleanWord,
            translation = cleanTranslation,
            pronunciation = pronunciation.trim().ifEmpty { "Não fornecida" },
            category = category.trim().ifEmpty { "Geral" },
            origin = origin.trim().ifEmpty { card.origin },
            culturalContext = culturalContext.trim().ifEmpty { card.culturalContext }
        )

        viewModelScope.launch {
            repository.updateWordCard(updated)
            _stableReviewQueue.value = _stableReviewQueue.value.map {
                if (it.id == updated.id) updated else it
            }
            if (_creativeWritingWord.value?.id == updated.id) {
                _creativeWritingWord.value = updated
            }
            triggerLocalBackup()
        }
    }

    // --- Voz Neural, Gravação, Pronúncia e Diálogos ---

    fun speakText(
        key: String,
        text: String,
        language: String = _selectedLanguage.value,
        voiceRole: String? = null,
        speed: Float = 1.0f
    ) {
        stopDialoguePlayback()
        voiceAudioManager.speak(
            key = key,
            text = text,
            language = language,
            voiceRole = voiceRole,
            speed = speed
        )
    }

    fun stopAudioPlayback() {
        stopDialoguePlayback()
        voiceAudioManager.stopPlayback()
    }

    fun setSpeechRecognitionEngine(engine: String) {
        val safe = if (engine == "NATIVE") "NATIVE" else "AUTO"
        _speechRecognitionEngine.value = safe
        prefs.edit().putString("speech_recognition_engine", safe).apply()
    }

    fun startNativeVoiceRecognition(
        target: VoiceCaptureTarget,
        language: String = _selectedLanguage.value,
        expectedText: String? = null
    ) {
        if (_isRecording.value || _isTranscribingAudio.value) return
        stopAudioPlayback()
        _voiceErrorMessage.value = null
        _voiceFeedbackSuccess.value = null
        _lastVoiceTarget.value = target
        _activeRecordingTarget.value = target
        _isRecording.value = true
        _isNativeListening.value = true
        _recordingSeconds.value = 0

        val transcriptionLanguage = if (target == VoiceCaptureTarget.WRITING_ANSWER) "Português" else language

        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            while (_isRecording.value) {
                delay(1000)
                if (_isRecording.value) {
                    _recordingSeconds.value += 1
                }
            }
        }

        nativeSpeechRecognizer.startListening(
            language = transcriptionLanguage,
            onReady = {
                _isRecording.value = true
                _isNativeListening.value = true
            },
            onPartialResult = { partial ->
                if (target == VoiceCaptureTarget.WRITING_ANSWER || target == VoiceCaptureTarget.LISTENING_DICTATION) {
                    _userAnswerText.value = partial
                }
            },
            onSuccess = { spoken ->
                recordingTimerJob?.cancel()
                _isRecording.value = false
                _isNativeListening.value = false
                _activeRecordingTarget.value = null
                _recordingSeconds.value = 0
                _voiceErrorMessage.value = null

                when (target) {
                    VoiceCaptureTarget.WRITING_ANSWER,
                    VoiceCaptureTarget.LISTENING_DICTATION -> {
                        _userAnswerText.value = spoken
                        _voiceFeedbackSuccess.value = target to "Ouvido (Voz Nativa): \"$spoken\""
                    }
                    VoiceCaptureTarget.CARD_PRONUNCIATION -> {
                        val expected = expectedText.orEmpty()
                        _cardPronunciationResult.value = buildPronunciationEvaluation(expected, spoken)
                    }
                    VoiceCaptureTarget.SEGMENT_PRONUNCIATION -> {
                        val expected = expectedText.orEmpty()
                        _segmentPronunciationResult.value = buildPronunciationEvaluation(expected, spoken)
                    }
                    VoiceCaptureTarget.VOICE_CONVERSATION -> {
                        handleSpokenConversationTurn(spoken, language)
                    }
                }
            },
            onError = { errMsg ->
                recordingTimerJob?.cancel()
                _isRecording.value = false
                _isNativeListening.value = false
                _activeRecordingTarget.value = null
                _recordingSeconds.value = 0
                _voiceErrorMessage.value = errMsg
            }
        )
    }

    fun startVoiceCapture(
        target: VoiceCaptureTarget,
        expectedText: String? = null,
        language: String = _selectedLanguage.value
    ) {
        if (_isRecording.value || _isTranscribingAudio.value) return
        stopAudioPlayback()
        _voiceErrorMessage.value = null
        _voiceFeedbackSuccess.value = null
        _lastVoiceTarget.value = target
        if (target == VoiceCaptureTarget.CARD_PRONUNCIATION) {
            _cardPronunciationResult.value = null
        } else if (target == VoiceCaptureTarget.SEGMENT_PRONUNCIATION) {
            _segmentPronunciationResult.value = null
        }

        if (_speechRecognitionEngine.value == "NATIVE") {
            startNativeVoiceRecognition(target, language, expectedText)
            return
        }

        val started = voiceAudioManager.startRecording()
        if (!started) {
            // Se gravação direta falhar, tenta reconhecimento nativo do Android
            startNativeVoiceRecognition(target, language, expectedText)
            return
        }

        _activeRecordingTarget.value = target
        _isRecording.value = true
        _recordingSeconds.value = 0

        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            while (_isRecording.value) {
                delay(1000)
                if (_isRecording.value) {
                    _recordingSeconds.value += 1
                    if (_recordingSeconds.value >= 25) {
                        // Limite automático de segurança de 25s
                        cancelVoiceCapture()
                        _lastVoiceTarget.value = target
                        _voiceErrorMessage.value = "Gravação encerrada no limite de 25 segundos. Tente falar trechos mais curtos."
                    }
                }
            }
        }
    }

    fun stopVoiceCaptureAndProcess(
        expectedText: String? = null,
        language: String = _selectedLanguage.value
    ) {
        if (!_isRecording.value) return
        recordingTimerJob?.cancel()

        if (_isNativeListening.value) {
            nativeSpeechRecognizer.stopListening()
            return
        }

        val target = _activeRecordingTarget.value
        _lastVoiceTarget.value = target
        _isRecording.value = false
        _activeRecordingTarget.value = null
        _recordingSeconds.value = 0

        val transcriptionLanguage = if (target == VoiceCaptureTarget.WRITING_ANSWER) "Português" else language
        _isTranscribingAudio.value = true
        _transcribingTarget.value = target

        viewModelScope.launch {
            var recordedFile: java.io.File? = null
            try {
                val stopResult = voiceAudioManager.stopRecordingResult()
                recordedFile = stopResult.file
                if (recordedFile == null) {
                    _voiceErrorMessage.value = stopResult.errorMessage
                        ?: "Áudio muito curto ou vazio. Segure ou fale por pelo menos 1 segundo."
                    return@launch
                }

                val result = GeminiManager.transcribeAudioWithFishAudio(recordedFile, transcriptionLanguage)
                _isTranscribingAudio.value = false
                _transcribingTarget.value = null

                result.onSuccess { spoken ->
                    _voiceErrorMessage.value = null
                    when (target) {
                        VoiceCaptureTarget.WRITING_ANSWER,
                        VoiceCaptureTarget.LISTENING_DICTATION -> {
                            _userAnswerText.value = spoken
                            _voiceFeedbackSuccess.value = target to "Ouvido: \"$spoken\""
                        }
                        VoiceCaptureTarget.CARD_PRONUNCIATION -> {
                            val expected = expectedText.orEmpty()
                            _cardPronunciationResult.value = buildPronunciationEvaluation(expected, spoken)
                        }
                        VoiceCaptureTarget.SEGMENT_PRONUNCIATION -> {
                            val expected = expectedText.orEmpty()
                            _segmentPronunciationResult.value = buildPronunciationEvaluation(expected, spoken)
                        }
                        VoiceCaptureTarget.VOICE_CONVERSATION -> {
                            handleSpokenConversationTurn(spoken, language)
                        }
                        null -> {}
                    }
                }.onFailure { err ->
                    val errMsg = err.message.orEmpty()
                    if (errMsg.contains("402") || errMsg.contains("401") || errMsg.contains("403") || errMsg.contains("429") || errMsg.contains("404")) {
                        setSpeechRecognitionEngine("NATIVE")
                        _voiceErrorMessage.value = "OpenRouter indisponível (HTTP 402 / sem créditos). O app ativou automaticamente o Reconhecimento Nativo do Android (100% gratuito). Toque no microfone para falar agora!"
                    } else {
                        _voiceErrorMessage.value = friendlyAiErrorMessage(
                            err,
                            fallback = "Não foi possível transcrever o áudio. Verifique sua conexão e tente novamente."
                        )
                    }
                }
            } finally {
                _isTranscribingAudio.value = false
                _transcribingTarget.value = null
                try {
                    recordedFile?.delete()
                } catch (_: Exception) {}
            }
        }
    }

    fun reportVoicePermissionDenied(target: VoiceCaptureTarget) {
        cancelVoiceCapture()
        _lastVoiceTarget.value = target
        _voiceErrorMessage.value = "Permissão de microfone negada. Libere o microfone nas configurações do Android para falar."
    }

    fun cancelVoiceCapture() {
        recordingTimerJob?.cancel()
        _isRecording.value = false
        _isNativeListening.value = false
        _activeRecordingTarget.value = null
        _recordingSeconds.value = 0
        voiceAudioManager.cancelRecording()
        nativeSpeechRecognizer.cancelListening()
    }

    fun clearVoiceError() {
        _voiceErrorMessage.value = null
        _voiceFeedbackSuccess.value = null
    }

    fun clearPronunciationResult() {
        _cardPronunciationResult.value = null
        _segmentPronunciationResult.value = null
    }

    fun submitPronunciationReview(card: WordCard, similarityPercent: Int) {
        val rating = when {
            similarityPercent >= 90 -> 5
            similarityPercent >= 75 -> 4
            similarityPercent >= 60 -> 3
            else -> 1
        }
        recordSessionOutcome(rating)
        viewModelScope.launch {
            repository.submitReview(
                card = card,
                rating = rating,
                responseTyped = _cardPronunciationResult.value?.spokenText,
                reviewType = "SPEAKING",
                currentTime = currentQueryTimestamp.value
            )
            nextCard()
        }
    }

    fun checkListeningDictation(card: WordCard) {
        val typed = _userAnswerText.value.trim()
        if (typed.isEmpty()) return

        val cleanTyped = normalizeString(typed)
        val cleanExpected = normalizeString(card.word)
        val isMatch = cleanTyped.equals(cleanExpected, ignoreCase = true)
        _localValidationResult.value = isMatch
        _isCardFlipped.value = true

        val rating = if (isMatch) 5 else 1
        recordSessionOutcome(rating)
        viewModelScope.launch {
            repository.submitReview(
                card = card,
                rating = rating,
                responseTyped = typed,
                reviewType = "LISTENING",
                currentTime = currentQueryTimestamp.value
            )
        }
    }

    private fun handleSpokenConversationTurn(spokenText: String, language: String) {
        val currentHistory = _voiceConversationMessages.value
        val updatedWithUser = currentHistory + VoiceConversationTurn(isUser = true, text = spokenText)
        _voiceConversationMessages.value = updatedWithUser
        _isProcessingConversation.value = true

        val contextText = when {
            _readingFormat.value == ReadingFormat.DIALOGUE && _readingDialogue.value != null -> {
                _readingDialogue.value?.turns?.joinToString(" | ") { "${it.speaker}: ${it.text}" } ?: ""
            }
            else -> _readingText.value ?: "Conversa livre do dia a dia em $language"
        }
        val historySummary = currentHistory.takeLast(4).joinToString("\n") {
            if (it.isUser) "Estudante: ${it.text}" else "Tutor: ${it.text}"
        }.ifBlank { "Início da conversa" }

        viewModelScope.launch {
            val replyRes = GeminiManager.continueVoiceConversation(
                contextText = contextText.take(800),
                language = language,
                historySummary = historySummary,
                userSpokenText = spokenText
            )
            _isProcessingConversation.value = false
            replyRes.onSuccess { reply ->
                val tutorTurn = VoiceConversationTurn(
                    isUser = false,
                    text = reply.tutorReply,
                    translation = reply.tutorTranslation,
                    correction = reply.correction
                )
                _voiceConversationMessages.value = _voiceConversationMessages.value + tutorTurn
                speakText(
                    key = "conv_${_voiceConversationMessages.value.size}",
                    text = reply.tutorReply,
                    language = language,
                    voiceRole = "voice_b"
                )
            }.onFailure { err ->
                _voiceErrorMessage.value = friendlyAiErrorMessage(
                    err,
                    fallback = "Não foi possível responder a conversa agora. Tente novamente."
                )
            }
        }
    }

    fun clearVoiceConversation() {
        _voiceConversationMessages.value = emptyList()
    }

    fun setReadingFormat(format: ReadingFormat) {
        if (_readingFormat.value != format) {
            stopDialoguePlayback()
            _readingFormat.value = format
            _selectedSegment.value = null
            _readingSegmentExplanation.value = null
            _segmentPronunciationResult.value = null
        }
    }

    fun generateReadingContent() {
        val lang = _selectedLanguage.value
        val known = allWordCards.value
            .filter { it.origin.equals(lang, ignoreCase = true) && it.repetitions > 0 }
            .map { it.word }
            .distinct()

        stopDialoguePlayback()
        _isLoadingReading.value = true
        _readingTextTranslation.value = null
        _isTranslatingReading.value = false
        _readingSegmentExplanation.value = null
        _selectedSegment.value = null
        _segmentPronunciationResult.value = null

        viewModelScope.launch {
            if (_readingFormat.value == ReadingFormat.DIALOGUE) {
                _readingDialogue.value = null
                val result = GeminiManager.generateReadingDialogue(known, lang)
                _isLoadingReading.value = false
                result.onSuccess { dialogue -> _readingDialogue.value = dialogue }
                    .onFailure { err ->
                        _voiceErrorMessage.value = friendlyAiErrorMessage(
                            err,
                            fallback = "Não foi possível gerar o diálogo agora."
                        )
                    }
            } else {
                _readingText.value = null
                val result = GeminiManager.generateReadingText(known, lang)
                _isLoadingReading.value = false
                result.onSuccess { text -> _readingText.value = text }
                    .onFailure { err ->
                        _voiceErrorMessage.value = friendlyAiErrorMessage(
                            err,
                            fallback = "Não foi possível gerar o texto agora."
                        )
                    }
            }
        }
    }

    fun playFullDialogue() {
        val dialogue = _readingDialogue.value ?: return
        val lang = _selectedLanguage.value
        stopDialoguePlayback()
        dialogueSequenceJob = viewModelScope.launch {
            dialogue.turns.forEachIndexed { index, turn ->
                _activeDialogueTurnIndex.value = index
                voiceAudioManager.speakAndAwait(
                    key = "dialogue_turn_$index",
                    text = turn.text,
                    language = lang,
                    voiceRole = turn.voiceRole
                )
                delay(250)
            }
            _activeDialogueTurnIndex.value = null
        }
    }

    fun stopDialoguePlayback() {
        dialogueSequenceJob?.cancel()
        dialogueSequenceJob = null
        _activeDialogueTurnIndex.value = null
    }

    fun translateFullReadingText() {
        val textToTranslate = _readingText.value ?: return
        val lang = _selectedLanguage.value
        _isTranslatingReading.value = true
        _readingTextTranslation.value = null

        viewModelScope.launch {
            val result = GeminiManager.translateText(textToTranslate, lang)
            _isTranslatingReading.value = false
            result.onSuccess { translated -> _readingTextTranslation.value = translated }
              .onFailure { err ->
                  _readingTextTranslation.value = friendlyAiErrorMessage(
                      err,
                      fallback = "Não foi possível traduzir o texto agora."
                  )
              }
        }
    }

    fun hideReadingTranslation() {
        _readingTextTranslation.value = null
    }

    fun explainSegment(segment: String) {
        if (segment.isBlank()) return
        val lang = _selectedLanguage.value
        _selectedSegment.value = segment
        _segmentPronunciationResult.value = null
        _isLoadingSegment.value = true
        _readingSegmentExplanation.value = null

        viewModelScope.launch {
            val result = GeminiManager.explainTextSegment(segment, lang)
            _isLoadingSegment.value = false
            result.onSuccess { explanation -> _readingSegmentExplanation.value = explanation }
              .onFailure { err ->
                  _readingSegmentExplanation.value = friendlyAiErrorMessage(
                      err,
                      fallback = "Não foi possível analisar este trecho agora."
                  )
              }
        }
    }

    fun clearSegmentSelection() {
        _selectedSegment.value = null
        _readingSegmentExplanation.value = null
        _segmentPronunciationResult.value = null
    }

    private fun buildPronunciationEvaluation(expected: String, spoken: String): PronunciationResult {
        val cleanExpected = normalizeString(expected)
        val cleanSpoken = normalizeString(spoken)
        if (cleanExpected.isEmpty()) {
            return PronunciationResult(expected, spoken, 0, false, "Não há texto de referência para comparar.")
        }
        val dist = levenshteinDistance(cleanExpected, cleanSpoken)
        val maxLen = max(cleanExpected.length, cleanSpoken.length).coerceAtLeast(1)
        val percent = (((maxLen - dist).toFloat() / maxLen.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val passed = percent >= 70
        val feedback = when {
            percent >= 92 -> "Pronúncia excelente! A IA reconheceu perfeitamente."
            percent >= 75 -> "Muito bom! Fala clara e compreensível."
            percent >= 55 -> "Quase lá! Tente articular mais devagar cada sílaba."
            else -> "A IA ouviu '$spoken'. Ouça o áudio neural novamente e repita."
        }
        return PronunciationResult(
            targetText = expected,
            spokenText = spoken,
            similarityPercent = percent,
            isPassed = passed,
            feedback = feedback
        )
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }

    fun deleteWordCard(card: WordCard) {
        viewModelScope.launch {
            repository.deleteWordCard(card)
            resetSessionState()
            triggerLocalBackup()
        }
    }

    fun clearAllUserData() {
        viewModelScope.launch {
            repository.clearAllData()
            resetSessionState()
        }
    }

    // --- Auxiliares Privados ---

    fun injectMissingEnglishWords() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.seedInitialVocabulary(getApplication())
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Erro ao semear vocabulário: ${e.message}")
            }
        }
    }

    private fun checkAndTriggerAutoGeneration(queueSize: Int) {
        // Desativado: o baralho e treino agora são estritamente guiados pelas palavras que o usuário insere
        return
    }

    private fun friendlyAiErrorMessage(err: Throwable, fallback: String): String {
        val msg = err.message.orEmpty()
        val lower = msg.lowercase()
        return when {
            msg.contains("API_KEY_NOT_CONFIGURED") || msg.contains("OPENROUTER_API_KEY_NOT_CONFIGURED") ->
                "Chave gratuita do OpenRouter não configurada neste app. Toque em 'Configurar Chave IA' ou acesse Progresso > Configurações."
            msg.contains("401") || lower.contains("user not found") || lower.contains("invalid auth") ->
                "Chave OpenRouter inválida, expirada ou incorreta (HTTP 401). Verifique a chave em Progresso > Configurações."
            msg.contains("402") ->
                "OpenRouter recusou a chamada por restrição de créditos/conta (HTTP 402). Verifique sua conta no OpenRouter."
            lower.contains("data policy") || lower.contains("free model publication") || lower.contains("privacy") || msg.contains("403") ->
                "Ative a permissão de modelos gratuitos em openrouter.ai/settings/privacy ('Enable free endpoints') para usar sua chave :free. (${msg.take(120)})"
            msg.contains("429") || lower.contains("rate limit") ->
                "Limite momentâneo do modelo gratuito atingido (HTTP 429). Aguarde alguns instantes e tente novamente."
            msg.contains("404") ->
                "Modelo gratuito indisponível no OpenRouter neste momento (HTTP 404). Detalhe: ${msg.take(140)}"
            err is java.net.SocketTimeoutException || lower.contains("timeout") ->
                "A IA demorou muito para responder (tempo limite). Tente novamente em instantes."
            err is java.net.UnknownHostException || err is java.net.ConnectException ->
                "Sem conexão com a internet ou falha ao conectar ao OpenRouter. Verifique sua rede."
            msg.contains("OpenRouter HTTP", ignoreCase = true) ->
                "Erro no OpenRouter: ${msg.take(160)}"
            else -> if (msg.isNotBlank()) "$fallback (${msg.take(100)})" else fallback
        }
    }

    private fun normalizeString(input: String): String {
        return input.lowercase().trim()
            .replace("[áàâãä]".toRegex(), "a")
            .replace("[éèêë]".toRegex(), "e")
            .replace("[íìîï]".toRegex(), "i")
            .replace("[óòôõö]".toRegex(), "o")
            .replace("[úùûü]".toRegex(), "u")
            .replace("ç".toRegex(), "c")
            .replace("[.,?\\-!¡¿;:\"']".toRegex(), "")
            .trim()
    }

    init {
        val vaultStatus = com.example.data.security.SecureKeyStoreManager.readOpenRouterKeyStatus(application)
        if (vaultStatus.key.isNotEmpty()) {
            GeminiManager.setRuntimeOpenRouterKey(vaultStatus.key)
        } else {
            GeminiManager.setRuntimeOpenRouterKey("")
        }
        _savedOpenRouterKey.value = vaultStatus.key
        refreshOpenRouterKeyState()
        if (vaultStatus.decryptionFailed) {
            val decryptWarning =
                "A chave salva anteriormente não pôde ser decifrada neste aparelho. Informe sua chave novamente."
            _apiKeyTestIsSuccess.value = false
            _apiKeyTestResultMessage.value = decryptWarning
            _apiKeyFeedbackBanner.value = false to decryptWarning
        }

        // Coletores reativos iniciados após todas as propriedades estarem prontas
        viewModelScope.launch(Dispatchers.Default) {
            try {
                reviewQueue.collect { queue ->
                    checkAndTriggerAutoGeneration(queue.size)
                    if (_stableReviewQueue.value.isEmpty() && _sessionCompletionSummary.value == null) {
                        _stableReviewQueue.value = queue
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Erro no coletor de reviewQueue: ${e.message}")
            }
        }
        
        // Dispara injeção leve após o boot inicial para não bloquear UI thread
        viewModelScope.launch {
            kotlinx.coroutines.delay(1500)
            injectMissingEnglishWords()
            autoRestoreUserWordsBackup()
            if (_autoSyncGitHubOnStart.value && _githubRepoSource.value.isNotBlank()) {
                syncFromGitHub(silentIfUnconfigured = true)
            }
        }
    }

    fun generateExampleSentence(card: WordCard) {
        if (_generatingExampleCardId.value != null) return
        _exampleErrorMessage.value = null
        _generatingExampleCardId.value = card.id

        viewModelScope.launch {
            val result = GeminiManager.generateExampleSentence(
                word = card.word,
                translation = card.translation,
                language = card.origin
            )
            _generatingExampleCardId.value = null
            result.onSuccess { ex ->
                val updated = card.copy(
                    exampleSentence = ex.sentence,
                    exampleTranslation = ex.translation
                )
                repository.updateWordCard(updated)
                _stableReviewQueue.value = _stableReviewQueue.value.map {
                    if (it.id == updated.id) updated else it
                }
                if (_creativeWritingWord.value?.id == updated.id) {
                    _creativeWritingWord.value = updated
                }
                triggerLocalBackup()
            }.onFailure { err ->
                _exampleErrorMessage.value = friendlyAiErrorMessage(
                    err,
                    fallback = "Não foi possível gerar a frase de exemplo agora. Tente novamente."
                )
            }
        }
    }

    fun clearExampleError() {
        _exampleErrorMessage.value = null
    }

    fun clearBackupStatus() {
        _backupStatusMessage.value = null
    }

    fun exportVocabularyBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val allCards = repository.getAllWordCardsSync()
                val allLogs = repository.getAllReviewLogsSync()
                val streak = streakStats.value.currentStreakDays
                val json = WordBackupHelper.serializeFullBackupToJson(
                    cards = allCards,
                    logs = allLogs,
                    streakDays = streak,
                    userName = _userName.value,
                    dailyGoalTarget = _dailyGoalTarget.value,
                    soundEffectsEnabled = _soundEffectsEnabled.value
                )
                val outStream = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Não foi possível abrir o destino selecionado.")
                outStream.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                }
                _backupStatusMessage.value = "Backup completo exportado com sucesso (${allCards.size} palavras e ${allLogs.size} revisões salvas)."
            } catch (e: Exception) {
                _backupStatusMessage.value = "Erro ao exportar backup: ${e.message ?: "falha na gravação"}"
            }
        }
    }

    fun importVocabularyBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inStream = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Não foi possível ler o arquivo selecionado.")
                val json = inStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val backupData = WordBackupHelper.parseFullBackupFromJson(json)
                if (backupData == null || backupData.words.isEmpty()) {
                    _backupStatusMessage.value = "O arquivo selecionado não contém palavras válidas para importar."
                    return@launch
                }

                val existing = repository.getAllWordCardsSync()
                val existingMap = existing.associateBy {
                    "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}"
                }

                val newToInsert = mutableListOf<WordCard>()
                var updatedCount = 0

                backupData.words.forEach { card ->
                    val key = "${card.word.lowercase().trim()}||${card.origin.lowercase().trim()}"
                    val current = existingMap[key]
                    if (current == null) {
                        newToInsert.add(card)
                    } else {
                        val merged = current.copy(
                            repetitions = max(current.repetitions, card.repetitions),
                            intervalDays = max(current.intervalDays, card.intervalDays),
                            easinessFactor = if (card.repetitions > current.repetitions) card.easinessFactor else current.easinessFactor,
                            nextReviewTimestamp = if (card.repetitions > current.repetitions) card.nextReviewTimestamp else current.nextReviewTimestamp,
                            exampleSentence = current.exampleSentence.ifBlank { card.exampleSentence },
                            exampleTranslation = current.exampleTranslation.ifBlank { card.exampleTranslation },
                            isUserAdded = current.isUserAdded || card.isUserAdded
                        )
                        if (merged != current) {
                            repository.updateWordCard(merged)
                            updatedCount++
                        }
                    }
                }

                if (newToInsert.isNotEmpty()) {
                    repository.insertWordCards(newToInsert)
                }
                if (backupData.reviewLogs.isNotEmpty()) {
                    repository.insertReviewLogs(backupData.reviewLogs)
                }
                triggerLocalBackup()
                _backupStatusMessage.value = "Importação concluída: ${newToInsert.size} novas, $updatedCount atualizadas e ${backupData.reviewLogs.size} logs restaurados."
            } catch (e: Exception) {
                _backupStatusMessage.value = "Arquivo de backup inválido ou ilegível."
            }
        }
    }

    fun restoreUserWordsBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val backupData = WordBackupHelper.restoreAutoBackup(getApplication())
                if (backupData == null || backupData.words.isEmpty()) {
                    _backupStatusMessage.value = "Nenhum backup automático local encontrado para restaurar."
                    return@launch
                }
                repository.insertWordCards(backupData.words)
                if (backupData.reviewLogs.isNotEmpty()) {
                    repository.insertReviewLogs(backupData.reviewLogs)
                }
                _backupStatusMessage.value = "Backup local restaurado com sucesso (${backupData.words.size} palavras e ${backupData.reviewLogs.size} revisões)."
            } catch (e: Exception) {
                _backupStatusMessage.value = "Erro ao restaurar backup local: ${e.message}"
            }
        }
    }

    fun saveGitHubConfig(repoSource: String, branch: String) {
        val parsed = GitHubSyncManager.parseGitHubSource(repoSource, branch)
        val cleanSource = parsed?.slug ?: repoSource.trim()
        val cleanBranch = (parsed?.branch ?: branch).trim().replace(Regex("\\s+"), "").ifBlank { "main" }
        _githubRepoSource.value = cleanSource
        _githubBranch.value = cleanBranch
        prefs.edit()
            .putString("github_repo_source", cleanSource)
            .putString("github_branch", cleanBranch)
            .apply()
    }

    fun setAutoSyncGitHubOnStart(enabled: Boolean) {
        _autoSyncGitHubOnStart.value = enabled
        prefs.edit().putBoolean("github_auto_sync", enabled).apply()
    }

    fun clearGitHubSyncStatus() {
        _githubSyncStatus.value = null
        _githubSyncIsSuccess.value = null
    }

    fun dismissGitHubUpdateSuccessEvent() {
        githubSuccessBannerJob?.cancel()
        _githubUpdateSuccessEvent.value = null
    }

    private fun triggerGitHubSuccessEffect(event: GitHubUpdateVisualEvent, autoDismissMs: Long = 6500L) {
        githubSuccessBannerJob?.cancel()
        _githubUpdateSuccessEvent.value = event
        if (autoDismissMs > 0L) {
            githubSuccessBannerJob = viewModelScope.launch {
                delay(autoDismissMs)
                _githubUpdateSuccessEvent.value = null
            }
        }
    }

    fun dismissApkUpdateBanner() {
        _availableApkUpdate.value = null
    }

    fun syncFromGitHub(
        repoOverride: String? = null,
        branchOverride: String? = null,
        silentIfUnconfigured: Boolean = false
    ) {
        if (_isSyncingGitHub.value) return
        val source = (repoOverride ?: _githubRepoSource.value).trim()
        val branch = (branchOverride ?: _githubBranch.value).trim().ifBlank { "main" }

        if (repoOverride != null || branchOverride != null) {
            saveGitHubConfig(source, branch)
        }

        if (source.isBlank()) {
            if (!silentIfUnconfigured) {
                _githubSyncIsSuccess.value = false
                _githubSyncStatus.value = "Configure seu repositório do GitHub (ex: usuario/Idiomas-SRS) antes de atualizar."
            }
            return
        }

        _isSyncingGitHub.value = true
        if (!silentIfUnconfigured) {
            _githubSyncStatus.value = null
            _githubSyncIsSuccess.value = null
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = GitHubSyncManager.syncWithGitHub(
                sourceInput = source,
                branchInput = branch,
                currentVersionCode = BuildConfig.VERSION_CODE,
                repository = repository
            )
            _isSyncingGitHub.value = false

            result.onSuccess { report ->
                if (report.effectiveBranch != branch) {
                    _githubBranch.value = report.effectiveBranch
                    prefs.edit().putString("github_branch", report.effectiveBranch).apply()
                }
                _availableApkUpdate.value = report.availableAppUpdate

                val nowFormatted = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                _lastGitHubSyncTimeText.value = nowFormatted
                prefs.edit().putString("last_github_sync_text", nowFormatted).apply()

                val summaryMsg = buildString {
                    when {
                        report.addedWords > 0 && report.updatedWords > 0 ->
                            append("Atualizado do GitHub! +${report.addedWords} palavras novas e ${report.updatedWords} atualizadas.")
                        report.addedWords > 0 ->
                            append("Atualizado do GitHub! +${report.addedWords} palavras novas adicionadas.")
                        report.updatedWords > 0 ->
                            append("Atualizado do GitHub! ${report.updatedWords} palavras enriquecidas.")
                        else ->
                            append("Tudo em dia com o GitHub (branch '${report.effectiveBranch}').")
                    }
                    append(" Progresso SRS e ofensiva 100% preservados.")
                    if (report.availableAppUpdate != null) {
                        append(" Nova versão do APK (${report.availableAppUpdate.versionName}) disponível!")
                    }
                }
                _githubSyncIsSuccess.value = true
                _githubSyncStatus.value = summaryMsg

                if (!silentIfUnconfigured || report.addedWords > 0 || report.updatedWords > 0 || report.availableAppUpdate != null) {
                    val eventTitle = when {
                        report.addedWords > 0 || report.updatedWords > 0 -> "Atualização aplicada com sucesso!"
                        report.availableAppUpdate != null -> "Atualização verificada com sucesso!"
                        else -> "Sincronização concluída com sucesso!"
                    }
                    triggerGitHubSuccessEffect(
                        GitHubUpdateVisualEvent(
                            id = System.currentTimeMillis(),
                            title = eventTitle,
                            detail = summaryMsg,
                            addedWords = report.addedWords,
                            updatedWords = report.updatedWords,
                            hasApkUpdate = report.availableAppUpdate != null
                        )
                    )
                }

                if (report.addedWords > 0 || report.updatedWords > 0) {
                    soundEffectsManager.play(SoundEffectsManager.SoundCue.SUCCESS)
                    triggerLocalBackup()
                } else if (report.availableAppUpdate != null) {
                    soundEffectsManager.play(SoundEffectsManager.SoundCue.LEVEL_UP)
                }
            }.onFailure { err ->
                if (!silentIfUnconfigured) {
                    _githubSyncIsSuccess.value = false
                    _githubSyncStatus.value = err.message ?: "Erro ao conectar ao GitHub. Verifique sua internet e o repositório."
                }
            }
        }
    }

    fun triggerLocalBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentCards = repository.getAllWordCardsSync()
                val currentLogs = repository.getAllReviewLogsSync()
                val streak = streakStats.value.currentStreakDays
                WordBackupHelper.saveAutoBackup(
                    context = getApplication(),
                    allCards = currentCards,
                    allLogs = currentLogs,
                    streakDays = streak,
                    userName = _userName.value,
                    dailyGoalTarget = _dailyGoalTarget.value,
                    soundEffectsEnabled = _soundEffectsEnabled.value
                )
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Erro ao realizar backup de palavras: ${e.message}")
            }
        }
    }

    fun autoRestoreUserWordsBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentCards = repository.getAllWordCardsSync()
                val currentLearned = currentCards.count { it.repetitions > 0 }
                val currentLogs = repository.getAllReviewLogsSync()

                val backupData = WordBackupHelper.restoreAutoBackup(getApplication())
                if (backupData != null && backupData.words.isNotEmpty()) {
                    if (currentLearned == 0 && currentLogs.isEmpty()) {
                        repository.insertWordCards(backupData.words)
                        if (backupData.reviewLogs.isNotEmpty()) {
                            repository.insertReviewLogs(backupData.reviewLogs)
                        }
                        _backupStatusMessage.value = "Progresso anterior recuperado automaticamente (${backupData.words.size} palavras e ${backupData.reviewLogs.size} revisões salvas)."
                        android.util.Log.d("MainViewModel", "Auto-backup restaurado: ${backupData.words.size} palavras e ${backupData.reviewLogs.size} revisões.")
                    } else {
                        val existingKeys = currentCards.map { "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}" }.toSet()
                        val toAdd = backupData.words.filter {
                            val key = "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}"
                            !existingKeys.contains(key)
                        }
                        if (toAdd.isNotEmpty()) {
                            repository.insertWordCards(toAdd)
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Erro ao restaurar backup automático: ${e.message}")
            }
        }
    }

    override fun onCleared() {
        recordingTimerJob?.cancel()
        dialogueSequenceJob?.cancel()
        voiceAudioManager.release()
        nativeSpeechRecognizer.cancelListening()
        soundEffectsManager.release()
        super.onCleared()
    }
}

data class StudySummaryData(
    val todayReviewsCount: Int = 0,
    val todayCorrectCount: Int = 0,
    val todayAccuracyPercent: Int = 0,
    val totalLifetimeReviews: Int = 0,
    val totalLifetimeCorrect: Int = 0
)

data class WordAccuracyItem(
    val wordId: Int,
    val word: String,
    val translation: String,
    val origin: String,
    val totalReviews: Int,
    val correctReviews: Int,
    val accuracyPercent: Int
)

class MainViewModelFactory(
    private val application: Application,
    private val repository: WordRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Classe ViewModel desconhecida")
    }
}
