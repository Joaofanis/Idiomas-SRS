package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeneratedDialogue
import com.example.data.api.GeminiEvaluationResponse
import com.example.data.api.GeminiGeneratedWord
import com.example.data.api.GeminiManager
import com.example.data.audio.AudioPlaybackState
import com.example.data.audio.VoiceAudioManager
import com.example.data.model.ReviewLog
import com.example.data.model.WordCard
import com.example.data.model.LanguageProgress
import com.example.data.model.WordBankProgress
import com.example.data.repository.WordRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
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

data class CardWithChoices(
    val card: WordCard,
    val choices: List<String>
)

class MainViewModel(
    application: Application,
    private val repository: WordRepository
) : AndroidViewModel(application) {

    // --- Configurações do Usuário ---
    private val prefs = application.getSharedPreferences("yvyra_prefs", android.content.Context.MODE_PRIVATE)
    private val voiceAudioManager = VoiceAudioManager(application.applicationContext, viewModelScope)

    val audioPlaybackState: StateFlow<AudioPlaybackState> = voiceAudioManager.playbackState
    val lastAudioSourceIsNeural: StateFlow<Boolean?> = voiceAudioManager.lastAudioSourceIsNeural
    
    val appVersion = "2.5.0-voice.pro"

    private val _userName = MutableStateFlow(prefs.getString("user_name", "Viajante") ?: "Viajante")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _timeShiftDays = MutableStateFlow(prefs.getInt("time_shift_days", 0))
    val timeShiftDays: StateFlow<Int> = _timeShiftDays.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("Inglês")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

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
        _timeShiftDays
    ) { cards, days ->
        val currentTime = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        val defaultLanguages = listOf("Inglês", "Espanhol", "Italiano")
        
        defaultLanguages.map { lang ->
            val langCards = cards.filter { it.origin.equals(lang, ignoreCase = true) }
            val total = langCards.size
            val learnedCards = langCards.filter { it.repetitions > 0 }
            val learnedCount = learnedCards.size
            val pending = langCards.count { it.repetitions > 0 && it.nextReviewTimestamp <= currentTime }
            
            val avgEf = if (learnedCount > 0) learnedCards.map { it.easinessFactor }.average().toFloat() else 0f
            val hardCount = learnedCards.count { it.easinessFactor < 2.0f }

            LanguageProgress(
                language = lang,
                totalCount = total,
                learnedCount = learnedCount,
                pendingCount = pending,
                retentionAverage = avgEf,
                highDifficultyCount = hardCount
            )
        }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val srsUpcomingForecast: StateFlow<List<Pair<String, Int>>> = combine(
        cardsByLanguage,
        _timeShiftDays
    ) { cards, days ->
        val dayMillis = TimeUnit.DAYS.toMillis(1)
        val now = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        
        val sdf = SimpleDateFormat("dd/MM", Locale.getDefault())
        
        (0..6).map { d ->
            val start = now + d * dayMillis
            val end = start + dayMillis
            val label = if (d == 0) "Hoje" else sdf.format(Date(start))
            val count = cards.count { it.repetitions > 0 && it.nextReviewTimestamp in start until end }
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

    val reviewQueue: StateFlow<List<WordCard>> = combine(
        cardsByLanguage,
        _timeShiftDays,
        _studyCategoryFilter,
        _studyDifficultyFilter
    ) { cards, days, category, difficulty ->
        val currentTime = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())
        val filtered = cards.filter { card ->
            val matchesCat = category == null || card.category.equals(category, ignoreCase = true)
            val matchesDiff = difficulty == null || card.difficulty == difficulty
            matchesCat && matchesDiff
        }
        val dueCards = filtered.filter { card ->
            card.repetitions > 0 && card.nextReviewTimestamp <= currentTime
        }
        val newCards = filtered.filter { card ->
            card.repetitions == 0
        }.sortedBy { it.id }.take(10)
        (dueCards + newCards).distinctBy { it.id }.sortedBy { it.nextReviewTimestamp }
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
                _creativeWritingFeedback.value = "Erro ao avaliar escrita criativa: ${err.localizedMessage ?: "Verifique sua conexão ou cota de IA (OpenRouter)."}"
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
        _culturalExplanation.value = null
        _selectedQuizOption.value = null
        _cardPronunciationResult.value = null
        _voiceErrorMessage.value = null
        _stableReviewQueue.value = reviewQueue.value
    }

    fun nextCard() {
        cancelVoiceCapture()
        stopAudioPlayback()
        _selectedQuizOption.value = null
        _isCardFlipped.value = false
        _userAnswerText.value = ""
        _evaluationResult.value = null
        _localValidationResult.value = null
        _culturalExplanation.value = null
        _cardPronunciationResult.value = null
        _voiceErrorMessage.value = null

        if (_currentCardIndex.value < _stableReviewQueue.value.size - 1) {
            _currentCardIndex.value += 1
        } else {
            _currentCardIndex.value = 0
            _stableReviewQueue.value = reviewQueue.value
        }
    }

    fun flipCard() {
        _isCardFlipped.value = !_isCardFlipped.value
    }

    fun updateUserAnswer(answer: String) {
        _userAnswerText.value = answer
    }

    fun selectQuizOption(option: String, activeCard: WordCard) {
        if (_selectedQuizOption.value != null) return
        _selectedQuizOption.value = option
        val isCorrect = option.trim().lowercase() == activeCard.translation.trim().lowercase()
        
        viewModelScope.launch {
            repository.submitReview(
                card = activeCard,
                rating = if (isCorrect) 5 else 0,
                responseTyped = option,
                reviewType = "RECOGNITION",
                currentTime = currentQueryTimestamp.value
            )
            _isCardFlipped.value = true
        }
    }

    fun submitRecognitionRating(card: WordCard, rating: Int) {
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

        val cleanTyped = normalizeString(typed)
        val cleanCorrect = normalizeString(card.translation.trim())

        val isMatch = cleanTyped.equals(cleanCorrect, ignoreCase = true)
        _localValidationResult.value = isMatch

        if (isMatch) {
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

        _isCheckingAnswer.value = true
        _evaluationResult.value = null

        viewModelScope.launch {
            val result = GeminiManager.evaluateAnswer(card.word, card.translation, typed)
            _isCheckingAnswer.value = false
            
            result.onSuccess { parsedResponse ->
                _evaluationResult.value = parsedResponse
                repository.submitReview(
                    card = card,
                    rating = parsedResponse.score,
                    responseTyped = typed,
                    reviewType = "WRITING",
                    currentTime = currentQueryTimestamp.value
                )
            }.onFailure { exception ->
                _evaluationResult.value = GeminiEvaluationResponse(
                    isCorrect = false,
                    score = 0,
                    feedback = "Erro na avaliação IA: ${exception.localizedMessage}. Classifique manualmente.",
                    correctTranslation = card.translation
                )
            }
        }
    }

    fun manuallySubmitAnswerClassified(card: WordCard, rating: Int) {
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
              .onFailure { err -> _culturalExplanation.value = "Erro: ${err.message}" }
        }
    }

    fun dismissExplanation() {
        _culturalExplanation.value = null
    }

    fun translateWordsFromAi(userWords: String, origin: String) {
        if (userWords.trim().isEmpty()) {
            _aiGenerationMessage.value = "Erro: Por favor, digite pelo menos uma palavra em Português."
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
                        _aiGenerationMessage.value = "A IA não conseguiu estruturar os termos. Verifique os termos e tente novamente."
                    } else {
                        _aiGeneratedWords.value = list
                        _aiGenerationMessage.value = "IA Processada! Encontramos ${list.size} cartões. Salve-os abaixo."
                    }
                }.onFailure { err ->
                    val errorMsg = when {
                        err.message?.contains("API_KEY_NOT_CONFIGURED") == true -> 
                            "Chave de API não configurada. Adicione sua OPENROUTER_API_KEY no painel de segredos."
                        err.message?.contains("Timeout") == true -> 
                            "A IA demorou muito para responder. Tente novamente em instantes."
                        else -> "Falha na IA: ${err.localizedMessage ?: "Erro de conexão"}. Tente novamente."
                    }
                    _aiGenerationMessage.value = errorMsg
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

    fun startVoiceCapture(target: VoiceCaptureTarget) {
        if (_isRecording.value || _isTranscribingAudio.value) return
        stopAudioPlayback()
        _voiceErrorMessage.value = null
        if (target == VoiceCaptureTarget.CARD_PRONUNCIATION) {
            _cardPronunciationResult.value = null
        } else if (target == VoiceCaptureTarget.SEGMENT_PRONUNCIATION) {
            _segmentPronunciationResult.value = null
        }

        val started = voiceAudioManager.startRecording()
        if (!started) {
            _voiceErrorMessage.value = "Não foi possível iniciar o microfone. Verifique a permissão."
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
        val target = _activeRecordingTarget.value
        _isRecording.value = false
        _activeRecordingTarget.value = null

        val recordedFile = voiceAudioManager.stopRecording()
        if (recordedFile == null) {
            _voiceErrorMessage.value = "Áudio muito curto ou vazio. Segure ou fale por pelo menos 1 segundo."
            return
        }

        val transcriptionLanguage = if (target == VoiceCaptureTarget.WRITING_ANSWER) "Português" else language
        _isTranscribingAudio.value = true
        _transcribingTarget.value = target

        viewModelScope.launch {
            try {
                val result = GeminiManager.transcribeAudioWithFishAudio(recordedFile, transcriptionLanguage)
                _isTranscribingAudio.value = false
                _transcribingTarget.value = null

                result.onSuccess { spoken ->
                    when (target) {
                        VoiceCaptureTarget.WRITING_ANSWER,
                        VoiceCaptureTarget.LISTENING_DICTATION -> {
                            _userAnswerText.value = spoken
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
                    _voiceErrorMessage.value = when {
                        err.message?.contains("OPENROUTER_API_KEY_NOT_CONFIGURED") == true ->
                            "Configure a OPENROUTER_API_KEY no painel de segredos para usar a transcrição por voz."
                        else -> "Falha ao transcrever voz: ${err.localizedMessage ?: "Verifique sua conexão."}"
                    }
                }
            } finally {
                _isTranscribingAudio.value = false
                _transcribingTarget.value = null
                try {
                    recordedFile.delete()
                } catch (_: Exception) {}
            }
        }
    }

    fun cancelVoiceCapture() {
        recordingTimerJob?.cancel()
        _isRecording.value = false
        _activeRecordingTarget.value = null
        _recordingSeconds.value = 0
        voiceAudioManager.cancelRecording()
    }

    fun clearVoiceError() {
        _voiceErrorMessage.value = null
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

        viewModelScope.launch {
            repository.submitReview(
                card = card,
                rating = if (isMatch) 5 else 1,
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
                _voiceErrorMessage.value = "Erro ao responder conversa: ${err.localizedMessage ?: "Tente novamente."}"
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
                    .onFailure { err -> _voiceErrorMessage.value = "Erro ao gerar diálogo: ${err.localizedMessage}" }
            } else {
                _readingText.value = null
                val result = GeminiManager.generateReadingText(known, lang)
                _isLoadingReading.value = false
                result.onSuccess { text -> _readingText.value = text }
                    .onFailure { err -> _readingText.value = "Erro: ${err.localizedMessage}" }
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
              .onFailure { err -> _readingTextTranslation.value = "Erro: ${err.localizedMessage}" }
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
              .onFailure { err -> _readingSegmentExplanation.value = "Erro: ${err.localizedMessage}" }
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

    /**
     * Importa o vocabulário básico de Inglês se ainda não estiver presente.
     * Agora usa queries diretas para evitar hangs ou NullPointer durante boots pesados.
     */
    fun injectMissingEnglishWords() {
        val currentVersion = 10
        val savedVersion = prefs.getInt("english_vocab_version", 0)
        
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (savedVersion < currentVersion) {
                    val repositoryCards = repository.getAllWordCardsSync()
                    val currentWords = repositoryCards.map { it.word.lowercase().trim() }.toSet()
                    
                    val defaultWords = com.example.data.database.EnglishVocabData.getInitialEnglishWords()
                    val toAdd = defaultWords.filter { !currentWords.contains(it.word.lowercase().trim()) }
                    
                    if (toAdd.isNotEmpty()) {
                        repository.insertWordCards(toAdd)
                    }
                    prefs.edit().putInt("english_vocab_version", currentVersion).apply()
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Erro ao injetar palavras: ${e.message}")
            }
        }
    }

    private fun checkAndTriggerAutoGeneration(queueSize: Int) {
        // Desativado: o baralho e treino agora são estritamente guiados pelas palavras que o usuário insere
        return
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
        // Coletores reativos iniciados após todas as propriedades estarem prontas
        viewModelScope.launch(Dispatchers.Default) {
            try {
                reviewQueue.collect { queue ->
                    checkAndTriggerAutoGeneration(queue.size)
                    if (_stableReviewQueue.value.isEmpty()) {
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
        }
    }

    fun triggerLocalBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentCards = repository.getAllWordCardsSync()
                val userAddedWords = currentCards.filter { it.isUserAdded }
                com.example.data.repository.WordBackupHelper.saveBackup(userAddedWords)
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Erro ao realizar backup de palavras: ${e.message}")
            }
        }
    }

    fun autoRestoreUserWordsBackup() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val backupWords = com.example.data.repository.WordBackupHelper.restoreBackup()
                if (backupWords.isNotEmpty()) {
                    val currentCards = repository.getAllWordCardsSync()
                    val existingWordKeys = currentCards.map { "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}" }.toSet()
                    
                    val toAdd = backupWords.filter { 
                        val key = "${it.word.lowercase().trim()}||${it.origin.lowercase().trim()}"
                        !existingWordKeys.contains(key)
                    }
                    
                    if (toAdd.isNotEmpty()) {
                        repository.insertWordCards(toAdd)
                        android.util.Log.d("MainViewModel", "${toAdd.size} palavras do usuário auto-restauradas do arquivo de backup.")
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
