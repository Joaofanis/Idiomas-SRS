package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.api.GeminiGeneratedWord
import com.example.data.api.GeminiManager
import com.example.data.audio.AudioPlaybackState
import com.example.data.database.AppDatabase
import com.example.data.model.WordCard
import com.example.data.model.LanguageProgress
import com.example.data.model.WordBankProgress
import com.example.data.repository.WordRepository
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.History
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.MainViewModelFactory
import com.example.ui.viewmodel.CardWithChoices
import com.example.ui.viewmodel.ReadingFormat
import com.example.ui.viewmodel.SessionCompletionSummary
import com.example.ui.viewmodel.StreakStats
import com.example.ui.viewmodel.StudyFocusMode
import com.example.ui.viewmodel.WordAccuracyItem
import com.example.ui.viewmodel.StudySummaryData
import com.example.ui.viewmodel.VoiceCaptureTarget
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Date
import java.io.Serializable
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inicializa o banco de dados Room e o Repositório de forma síncrona/lazy na Activity principal
        val database = AppDatabase.getDatabase(applicationContext, lifecycleScope)
        val repository = WordRepository(database.wordCardDao())
        
        // Criação de ViewModel usando nossa ViewModel Factory nativa
        val viewModel: MainViewModel by viewModels {
            MainViewModelFactory(application, repository)
        }

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                                )
                            )
                        )
                ) {
                    MainAppScreen(
                        viewModel = viewModel,
                        onSpeakText = { text, origin ->
                            viewModel.speakText("global_${text.hashCode()}", text, origin)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    viewModel: MainViewModel,
    onSpeakText: (String, String) -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0: Estudar, 1: Dicionário, 2: Escrita, 3: Leitura, 4: Gerar, 5: Progresso

    val reviewQueue by viewModel.stableReviewQueue.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val languageProgressList by viewModel.languageProgressList.collectAsStateWithLifecycle()
    val showApiKeyDialog by viewModel.showApiKeyDialog.collectAsStateWithLifecycle()
    val savedOpenRouterKey by viewModel.savedOpenRouterKey.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsStateWithLifecycle()
    val availableApkUpdate by viewModel.availableApkUpdate.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val navItems = remember {
        listOf(
            Triple(0, "Estudar", Icons.Default.School),
            Triple(1, "Dicionário", Icons.Default.Book),
            Triple(2, "Escrita", Icons.Default.BorderColor),
            Triple(3, "Leitura", Icons.Default.MenuBook),
            Triple(4, "Gerar", Icons.Default.AutoAwesome),
            Triple(5, "Progresso", Icons.Default.BarChart)
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("system_navigation_bar"),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 16.dp,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    navItems.forEach { (tabIndex, label, icon) ->
                        val isSelected = activeTab == tabIndex
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { activeTab = tabIndex }
                                .padding(vertical = 4.dp)
                                .testTag("nav_tab_$tabIndex"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary
                                           else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            YvyraHeader(
                selectedLanguage = selectedLanguage,
                onLanguageSelected = { viewModel.setSelectedLanguage(it) },
                languageProgressList = languageProgressList,
                userName = userName,
                streakStats = streakStats,
                soundEffectsEnabled = soundEffectsEnabled,
                onToggleSound = { viewModel.setSoundEffectsEnabled(!soundEffectsEnabled) },
                onStreakClick = { activeTab = 5 }
            )

            AnimatedVisibility(visible = availableApkUpdate != null) {
                availableApkUpdate?.let { updateInfo ->
                    GitHubApkUpdateBanner(
                        updateInfo = updateInfo,
                        onDownloadClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo.apkDownloadUrl))
                                context.startActivity(intent)
                            }
                        },
                        onDismiss = { viewModel.dismissApkUpdateBanner() }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                when (activeTab) {
                    0 -> TrainingTab(
                        viewModel = viewModel,
                        reviewQueue = reviewQueue,
                        onSpeakWord = onSpeakText,
                        onNavigateToTab = { activeTab = it }
                    )
                    1 -> DictionaryTab(
                        viewModel = viewModel,
                        selectedLanguage = selectedLanguage,
                        onSpeakWord = onSpeakText
                    )
                    2 -> CreativeWritingTab(viewModel = viewModel)
                    3 -> ReadingTab(viewModel = viewModel, onSpeakText = onSpeakText)
                    4 -> AiGeneratorTab(viewModel = viewModel)
                    5 -> PerformanceTab(viewModel = viewModel, onNavigateToTab = { activeTab = it })
                }
            }
        }
    }

    if (showApiKeyDialog) {
        OpenRouterKeyDialog(
            currentKey = savedOpenRouterKey,
            onSave = { viewModel.saveOpenRouterApiKey(it) },
            onClear = { viewModel.clearOpenRouterApiKey() },
            onDismiss = { viewModel.dismissApiKeyDialog() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YvyraHeader(
    selectedLanguage: String,
    onLanguageSelected: (String) -> Unit,
    languageProgressList: List<LanguageProgress>,
    userName: String,
    streakStats: StreakStats,
    soundEffectsEnabled: Boolean,
    onToggleSound: () -> Unit,
    onStreakClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val initials = remember(userName) {
        val parts = userName.split(" ")
        if (parts.size >= 2) {
            "${parts[0].take(1)}${parts[1].take(1)}".uppercase()
        } else if (parts.isNotEmpty()) {
            parts[0].take(2).uppercase()
        } else {
            "JD"
        }
    }

    val currentFlag = when (selectedLanguage) {
        "Inglês" -> "🇬🇧"
        "Espanhol" -> "🇪🇸"
        "Italiano" -> "🇮🇹"
        else -> "🌐"
    }
    val currentStats = languageProgressList.find { it.language.equals(selectedLanguage, ignoreCase = true) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "APRENDIZADO MULTI-IDIOMAS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))

                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { menuExpanded = true }
                            .padding(vertical = 2.dp, horizontal = 2.dp)
                            .testTag("header_language_selector")
                    ) {
                        Text(text = currentFlag, fontSize = 20.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = selectedLanguage,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Serif
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (currentStats != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${currentStats.learnedCount}/${currentStats.totalCount}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "Selecionar Idioma",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        listOf("Inglês", "Espanhol", "Italiano").forEach { lang ->
                            val flag = when (lang) {
                                "Inglês" -> "🇬🇧"
                                "Espanhol" -> "🇪🇸"
                                "Italiano" -> "🇮🇹"
                                else -> "🌐"
                            }
                            val stats = languageProgressList.find { it.language.equals(lang, ignoreCase = true) }
                            val isSelected = selectedLanguage.equals(lang, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(flag, fontSize = 18.sp)
                                        Column {
                                            Text(
                                                text = lang,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (stats != null) {
                                                Text(
                                                    text = "${stats.learnedCount}/${stats.totalCount} aprendidas • ${stats.pendingCount} p/ hoje",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    onLanguageSelected(lang)
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (streakStats.goalCompletedToday) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onStreakClick() }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("header_streak_pill")
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Ofensiva diária",
                        tint = if (streakStats.currentStreakDays > 0) MaterialTheme.colorScheme.tertiary
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${streakStats.currentStreakDays}d",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .testTag("header_sound_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (soundEffectsEnabled) Icons.AutoMirrored.Filled.VolumeUp
                                      else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = if (soundEffectsEnabled) "Silenciar efeitos sonoros" else "Ativar efeitos sonoros",
                        tint = if (soundEffectsEnabled) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

// ==========================================
// ABA 0: TREINAR (FLASHCARDS FLASH)
// ==========================================
@Composable
fun TrainingTab(
    viewModel: MainViewModel,
    reviewQueue: List<WordCard>,
    onSpeakWord: (String, String) -> Unit,
    onNavigateToTab: (Int) -> Unit = {}
) {
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val languageProgressList by viewModel.languageProgressList.collectAsStateWithLifecycle()
    val srsForecast by viewModel.srsUpcomingForecast.collectAsStateWithLifecycle()
    
    val currentProgress = languageProgressList.find { it.language == selectedLanguage }

    val currentIndex by viewModel.currentCardIndex.collectAsStateWithLifecycle()
    val isFlipped by viewModel.isCardFlipped.collectAsStateWithLifecycle()
    val answerText by viewModel.userAnswerText.collectAsStateWithLifecycle()
    val reviewType by viewModel.preferredReviewType.collectAsStateWithLifecycle()
    val isChecking by viewModel.isCheckingAnswer.collectAsStateWithLifecycle()
    
    val currentQuizState by viewModel.activeCardWithChoices.collectAsStateWithLifecycle()
    
    val selectedQuizOption by viewModel.selectedQuizOption.collectAsStateWithLifecycle()
    
    val localCorrect by viewModel.localValidationResult.collectAsStateWithLifecycle()
    val iaResult by viewModel.evaluationResult.collectAsStateWithLifecycle()
    val writingAiStatusMessage by viewModel.writingAiStatusMessage.collectAsStateWithLifecycle()
    val sessionCompletionSummary by viewModel.sessionCompletionSummary.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()
    val explanation by viewModel.culturalExplanation.collectAsStateWithLifecycle()
    val isLoadingExplanation by viewModel.isLoadingExplanation.collectAsStateWithLifecycle()

    val activeCategory by viewModel.studyCategoryFilter.collectAsStateWithLifecycle()
    val activeDifficulty by viewModel.studyDifficultyFilter.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val studyFocusMode by viewModel.studyFocusMode.collectAsStateWithLifecycle()
    val focusModeCounts by viewModel.focusModeCounts.collectAsStateWithLifecycle()
    val milestoneBannerMessage by viewModel.milestoneBannerMessage.collectAsStateWithLifecycle()
    val generatingExampleCardId by viewModel.generatingExampleCardId.collectAsStateWithLifecycle()
    val exampleErrorMessage by viewModel.exampleErrorMessage.collectAsStateWithLifecycle()

    val audioPlaybackState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val activeRecordingTarget by viewModel.activeRecordingTarget.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
    val isTranscribing by viewModel.isTranscribingAudio.collectAsStateWithLifecycle()
    val transcribingTarget by viewModel.transcribingTarget.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceErrorMessage.collectAsStateWithLifecycle()
    val cardPronunciationResult by viewModel.cardPronunciationResult.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current

    if (sessionCompletionSummary != null) {
        val summary = sessionCompletionSummary!!
        ChallengeCompletedSection(
            summary = summary,
            currentProgress = currentProgress,
            srsForecast = srsForecast,
            onStartNext = { viewModel.startNextChallengeSequence() },
            onViewProgress = {
                viewModel.dismissSessionCompletion()
                onNavigateToTab(5)
            }
        )
    } else if (reviewQueue.isEmpty()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (activeCategory != null || activeDifficulty != null) {
                item {
                    val diffLabel = when (activeDifficulty) {
                        1 -> "Iniciante"
                        2 -> "Intermediário"
                        3 -> "Avançado"
                        else -> "Desconhecido"
                    }
                    val currentFilterText = activeCategory ?: "Nível $diffLabel"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterAlt,
                                    contentDescription = "Filtro Ativo",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Foco ativo: $currentFilterText",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { viewModel.clearStudyFilters() },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Limpar Filtro", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item(key = "empty_streak_goal") {
                DailyGoalStreakCard(streakStats = streakStats, compact = true)
            }
            item(key = "empty_deck_dashboard") {
                DeckPerformanceDashboard(
                    languageProgress = currentProgress,
                    forecast = srsForecast,
                    onSelectFocusMode = { viewModel.setStudyFocusMode(it) }
                )
            }
            item(key = "empty_focus_bar") {
                FocusModeFilterBar(
                    activeFocus = studyFocusMode,
                    hardCount = focusModeCounts.first,
                    dueCount = focusModeCounts.second,
                    onSelectFocus = { viewModel.setStudyFocusMode(it) }
                )
            }
            item {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.School,
                        contentDescription = "Nenhuma revisão",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            item {
                val emptyTitle = when (studyFocusMode) {
                    StudyFocusMode.HARD -> "Nenhuma palavra difícil!"
                    StudyFocusMode.DUE -> "Nenhuma revisão atrasada!"
                    StudyFocusMode.ALL -> "A Memória está Firme!"
                }
                val emptyBody = when (studyFocusMode) {
                    StudyFocusMode.HARD -> "Você não tem palavras com baixa facilidade ou erro recente em $selectedLanguage."
                    StudyFocusMode.DUE -> "Todas as revisões programadas para hoje em $selectedLanguage foram concluídas."
                    StudyFocusMode.ALL -> "Sua floresta da mente está verde. No momento, nenhum termo está programado para revisão em $selectedLanguage."
                }
                Text(
                    text = emptyTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = emptyBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (studyFocusMode != StudyFocusMode.ALL) {
                    Button(
                        onClick = { viewModel.setStudyFocusMode(StudyFocusMode.ALL) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Voltar para Fila Padrão", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedButton(
                    onClick = { onNavigateToTab(2) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.BorderColor, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Praticar na Aba Escrita", fontWeight = FontWeight.Bold)
                }
            }

            item(key = "footer") {
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    } else if (currentQuizState == null) {
        // Estado de Transição: Fila não vazia mas estado atômico carregando
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        // Captura o estado atual para evitar Race Condition durante recomposição
        val cardState = currentQuizState
        if (cardState == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        
        val activeCard = cardState.card
        val safeIndex = if (currentIndex >= reviewQueue.size) 0 else currentIndex
        
        val haptic = LocalHapticFeedback.current

        AnimatedContent(
            targetState = cardState,
            transitionSpec = {
                (fadeIn(animationSpec = tween(300, delayMillis = 90)) + scaleIn(initialScale = 0.92f, animationSpec = tween(300, delayMillis = 90)))
                    .togetherWith(fadeOut(animationSpec = tween(300)))
            },
            label = "card_transition"
        ) { state ->
        val currentCard = state.card
        val currentQuizOptions = state.choices
        
        val currentReviewType = if (reviewType == "MIXED") {
            if (currentCard.repetitions > 0) "WRITING" else "RECOGNITION"
        } else {
            reviewType
        }
        
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (milestoneBannerMessage != null) {
                item(key = "milestone_banner") {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("milestone_banner"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = milestoneBannerMessage ?: "",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            IconButton(
                                onClick = { viewModel.dismissMilestoneBanner() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar celebração", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }

            if (activeCategory != null || activeDifficulty != null) {
                item(key = "active_filter_focused_badge") {
                    val diffLabel = when (activeDifficulty) {
                        1 -> "Iniciante"
                        2 -> "Intermediário"
                        3 -> "Avançado"
                        else -> "Desconhecido"
                    }
                    val currentFilterText = activeCategory ?: "Nível $diffLabel"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterAlt,
                                    contentDescription = "Filtro Ativo",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Foco ativo: $currentFilterText",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { viewModel.clearStudyFilters() },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Limpar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item(key = "daily_goal_streak_top") {
                DailyGoalStreakCard(streakStats = streakStats, compact = true)
            }

            item(key = "deck_performance_dashboard") {
                DeckPerformanceDashboard(
                    languageProgress = currentProgress,
                    forecast = srsForecast,
                    onSelectFocusMode = { viewModel.setStudyFocusMode(it) }
                )
            }

            item(key = "study_focus_bar") {
                FocusModeFilterBar(
                    activeFocus = studyFocusMode,
                    hardCount = focusModeCounts.first,
                    dueCount = focusModeCounts.second,
                    onSelectFocus = { viewModel.setStudyFocusMode(it) }
                )
            }
            // Indicador de Progresso e Modos de Treino
            item(key = "progress_indicator") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Exercício corrente",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                            ProgressBarLabel(current = safeIndex + 1, total = reviewQueue.size)
                        }

                        // Alternador de Categoria de Treino (inclui Escuta Ativa)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(2.dp)
                        ) {
                            val modes = listOf(
                                Triple("RECOGNITION", "Escolher", "quiz_mode"),
                                Triple("MIXED", "Misto", "mixed_mode"),
                                Triple("WRITING", "Escrever", "writing_mode"),
                                Triple("FLASHCARD", "Cartão", "flashcard_mode"),
                                Triple("LISTENING", "Ouvir", "listening_mode")
                            )
                            modes.forEach { (typeStr, label, tag) ->
                                val isSelected = reviewType == typeStr
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { viewModel.setPreferredReviewType(typeStr) }
                                        .padding(vertical = 7.dp)
                                        .testTag(tag),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (voiceError != null) {
                item(key = "voice_error_banner") {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("voice_error_banner"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = voiceError ?: "",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.clearVoiceError() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Fechar aviso", tint = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                            if (!hasOpenRouterKey) {
                                TextButton(
                                    onClick = {
                                        viewModel.clearVoiceError()
                                        viewModel.openApiKeyDialog()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("voice_error_config_key_btn")
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Configurar Chave OpenRouter", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

        // --- FLASHCARD PRINCIPAL ---
        item {
            val isListeningBlind = currentReviewType == "LISTENING" && !isFlipped && selectedQuizOption == null && localCorrect == null

            LaunchedEffect(currentCard.id, currentReviewType) {
                if (currentReviewType == "LISTENING" && !isFlipped && selectedQuizOption == null && localCorrect == null) {
                    viewModel.speakText("card_${currentCard.id}", currentCard.word, currentCard.origin)
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clickable(enabled = currentReviewType != "RECOGNITION" || selectedQuizOption != null) { 
                        viewModel.flipCard() 
                    }
                    .testTag("flashcard_wrapper"),
                colors = CardDefaults.cardColors(
                    containerColor = if (isFlipped) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.dp, if (isFlipped) MaterialTheme.colorScheme.outline else Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isFlipped && isListeningBlind) {
                        // FRENTE EM MODO COMPREENSÃO AUDITIVA: Oculta o texto escrito e destaca o áudio neural
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "ESCUTA ATIVA • ${currentCard.origin.uppercase()}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    letterSpacing = 1.2.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Ouça o áudio neural e identifique o termo",
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.speakText("card_${currentCard.id}", currentCard.word, currentCard.origin, speed = 1.0f)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.height(52.dp).testTag("listening_play_normal_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Ouvir normal")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ouvir", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.speakText("card_slow_${currentCard.id}", currentCard.word, currentCard.origin, speed = 0.75f)
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.height(52.dp).testTag("listening_play_slow_btn")
                                ) {
                                    Icon(Icons.Default.SlowMotionVideo, contentDescription = "Ouvir devagar", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("0.75x", fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "Toque no cartão se quiser revelar o termo escrito",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    } else if (!isFlipped) {
                        // FRENTE DO FLASHCARD
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = currentCard.origin.uppercase(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        letterSpacing = 1.5.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                NeuralSpeakerButton(
                                    audioKey = "card_${currentCard.id}",
                                    playbackState = audioPlaybackState,
                                    onSpeak = { viewModel.speakText("card_${currentCard.id}", currentCard.word, currentCard.origin) },
                                    onStop = { viewModel.stopAudioPlayback() },
                                    tint = Color.White,
                                    contentDescription = "Ouvir pronúncia neural"
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Como se diz...",
                                fontSize = 16.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = currentCard.word,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                fontFamily = FontFamily.Serif,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Pronúncia: ${currentCard.pronunciation}",
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "Toque para virar o cartão e ver a resposta",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.6f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        // REVERSO DO FLASHCARD: Exibe a tradução oficial e o contexto cultural
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = currentCard.category,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NeuralSpeakerButton(
                                        audioKey = "card_back_${currentCard.id}",
                                        playbackState = audioPlaybackState,
                                        onSpeak = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.speakText("card_back_${currentCard.id}", currentCard.word, currentCard.origin)
                                        },
                                        onStop = { viewModel.stopAudioPlayback() },
                                        tint = MaterialTheme.colorScheme.primary,
                                        contentDescription = "Ouvir pronúncia neural"
                                    )
                                    // Botão que chama explicação detalhada de IA
                                    TextButton(
                                        onClick = { viewModel.loadCulturalExplanation(currentCard) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, "Explicação IA", modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Explicação Profunda IA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = currentCard.word,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                fontFamily = FontFamily.Serif
                            )
                            Text(
                                text = currentCard.translation,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                fontFamily = FontFamily.Serif
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = currentCard.culturalContext,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "Originária da língua ${currentCard.origin}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }

        // --- PRÁTICA DE PRONÚNCIA NO CARTÃO (Fish Audio Transcribe 2 Pro) ---
        item(key = "card_pronunciation_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MicCaptureButton(
                    target = VoiceCaptureTarget.CARD_PRONUNCIATION,
                    activeTarget = activeRecordingTarget,
                    isRecording = isRecording,
                    recordingSeconds = recordingSeconds,
                    isTranscribing = isTranscribing,
                    transcribingTarget = transcribingTarget,
                    idleLabel = "Treinar Pronúncia (${currentCard.origin})",
                    onStartCapture = { viewModel.startVoiceCapture(VoiceCaptureTarget.CARD_PRONUNCIATION) },
                    onStopCapture = {
                        viewModel.stopVoiceCaptureAndProcess(
                            expectedText = currentCard.word,
                            language = currentCard.origin
                        )
                    },
                    onPermissionDenied = {
                        viewModel.cancelVoiceCapture()
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                val pronResult = cardPronunciationResult
                if (pronResult != null) {
                    PronunciationFeedbackCard(
                        result = pronResult,
                        onRetry = {
                            viewModel.clearPronunciationResult()
                            viewModel.startVoiceCapture(VoiceCaptureTarget.CARD_PRONUNCIATION)
                        },
                        onRegisterSrs = {
                            viewModel.submitPronunciationReview(currentCard, pronResult.similarityPercent)
                        }
                    )
                }
            }
        }

        if (isFlipped || selectedQuizOption != null || localCorrect != null || iaResult != null) {
            item(key = "training_example_context") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WordExampleContextCard(
                        card = currentCard,
                        isGenerating = generatingExampleCardId == currentCard.id,
                        playbackState = audioPlaybackState,
                        audioKey = "ex_study_${currentCard.id}",
                        onGenerateExample = { viewModel.generateExampleSentence(currentCard) },
                        onSpeakExample = {
                            viewModel.speakText("ex_study_${currentCard.id}", currentCard.exampleSentence, currentCard.origin)
                        },
                        onStopAudio = { viewModel.stopAudioPlayback() }
                    )
                    if (exampleErrorMessage != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = exampleErrorMessage ?: "",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { viewModel.clearExampleError() }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Fechar aviso", modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (!hasOpenRouterKey) {
                                    TextButton(
                                        onClick = {
                                            viewModel.clearExampleError()
                                            viewModel.openApiKeyDialog()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Configurar Chave OpenRouter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- SEÇÃO INTERATIVA DE EXERCÍCIO COM BASE NO MODO ---
        item {
            if (currentReviewType == "RECOGNITION") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (selectedQuizOption == null) "Selecione a tradução correta abaixo:" else "Resultado do Teste:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )

                    // Renderiza as 4 opções de resposta
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        currentQuizOptions.forEach { option ->
                            val isSelected = selectedQuizOption == option
                            val isCorrectAnswer = option.trim().lowercase() == currentCard.translation.trim().lowercase()
                            
                            // Cores dos botões conforme o estado pós-resposta
                            val containerColor = when {
                                selectedQuizOption == null -> MaterialTheme.colorScheme.surfaceVariant
                                isSelected && isCorrectAnswer -> SuccessGreen.copy(alpha = 0.2f)
                                isSelected && !isCorrectAnswer -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                isCorrectAnswer -> SuccessGreen.copy(alpha = 0.2f) // Mostra a correta se errou
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            }

                            val contentColor = when {
                                selectedQuizOption == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                isSelected && isCorrectAnswer -> SuccessGreen
                                isSelected && !isCorrectAnswer -> MaterialTheme.colorScheme.error
                                isCorrectAnswer -> SuccessGreen
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }

                            val borderStroke = when {
                                selectedQuizOption == null -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                isSelected && isCorrectAnswer -> BorderStroke(2.dp, SuccessGreen)
                                isSelected && !isCorrectAnswer -> BorderStroke(2.dp, MaterialTheme.colorScheme.error)
                                isCorrectAnswer -> BorderStroke(2.dp, SuccessGreen)
                                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            }

                            Card(
                                onClick = {
                                    if (selectedQuizOption == null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.selectQuizOption(option, currentCard)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("quiz_option_${option.replace(" ", "_")}"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                ),
                                border = borderStroke,
                                elevation = CardDefaults.cardElevation(defaultElevation = if (selectedQuizOption == null) 1.dp else 0.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = option,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    // Ícones indicativos de acerto/erro
                                    if (selectedQuizOption != null) {
                                        if (isCorrectAnswer) {
                                            Icon(Icons.Default.CheckCircle, "Correto", tint = SuccessGreen)
                                        } else if (isSelected) {
                                            Icon(Icons.Default.Close, "Incorreto", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Se já respondeu, fornece feedback textual e o botão Avançar
                    if (selectedQuizOption != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        val userIsCorrect = selectedQuizOption?.trim()?.lowercase() == currentCard.translation.trim().lowercase()
                        val feedbackBg = if (userIsCorrect) SuccessGreen.copy(alpha = 0.1f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                        val feedbackText = if (userIsCorrect) "Excelente! Resposta correta" else "Não foi dessa vez! Estude o termo abaixo."
                        val feedbackTextColor = if (userIsCorrect) SuccessGreen else MaterialTheme.colorScheme.error

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = feedbackBg)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (userIsCorrect) Icons.Default.CheckCircle else Icons.Default.Close,
                                    contentDescription = "Resultado",
                                    tint = feedbackTextColor,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = feedbackText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = feedbackTextColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { viewModel.nextCard() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("quiz_next_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Text(
                                text = "AVANÇAR",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            } else if (currentReviewType == "WRITING") {
                // Modo Escrever (Médio-Difícil): Digitar resposta campo de texto
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Traduza essa palavra ao português",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextField(
                                value = answerText,
                                onValueChange = { viewModel.updateUserAnswer(it) },
                                placeholder = { Text("Ex: Árvore, Criança...") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("writing_input"),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
                                singleLine = true,
                                enabled = localCorrect == null
                            )
                            if (localCorrect == null) {
                                MicCaptureButton(
                                    target = VoiceCaptureTarget.WRITING_ANSWER,
                                    activeTarget = activeRecordingTarget,
                                    isRecording = isRecording,
                                    recordingSeconds = recordingSeconds,
                                    isTranscribing = isTranscribing,
                                    transcribingTarget = transcribingTarget,
                                    idleLabel = "Falar resposta em Português",
                                    onStartCapture = { viewModel.startVoiceCapture(VoiceCaptureTarget.WRITING_ANSWER) },
                                    onStopCapture = {
                                        viewModel.stopVoiceCaptureAndProcess(
                                            expectedText = currentCard.translation,
                                            language = "Português"
                                        )
                                    },
                                    onPermissionDenied = { viewModel.cancelVoiceCapture() },
                                    compact = true
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (localCorrect == null) {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        focusManager.clearFocus()
                                        viewModel.checkWritingAnswerLocal(currentCard)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("verify_written_button"),
                                    enabled = answerText.trim().isNotEmpty(),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Validar Escrita", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }

                            // Botão Auxiliar de virar cartão manual se as coisas travarem ou quiser burlar
                            if (!isFlipped && localCorrect == null) {
                                OutlinedButton(
                                    onClick = { viewModel.flipCard() },
                                    modifier = Modifier.height(52.dp),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Revelar")
                                }
                            }
                        }

                        // --- FEEDBACKS DE VALIDAÇÃO ---
                        if (localCorrect != null) {
                            if (localCorrect == true) {
                                // Acerto local exato!
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SuccessGreen.copy(alpha = 0.12f))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "✔ ACERTO PERFEITO!",
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Sua resposta exata coincide com o dicionário oficial. Parabéns! Frequência incrementada.",
                                        fontSize = 12.sp,
                                        color = SuccessGreen
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { viewModel.nextCard() },
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text("Avançar", fontWeight = FontWeight.Bold)
                                        Icon(Icons.Default.ArrowForward, "Next")
                                    }
                                }
                            } else {
                                // Erro de correspondência exata local
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(FailRed.copy(alpha = 0.1f))
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Divergência ou Erro local",
                                                color = FailRed,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "A tradução cadastrada é '${currentCard.translation}'. Você escreveu '$answerText'.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                            )
                                        }
                                    }

                                    // Oferece validação inteligente / similaridade para sinônimos
                                    if (iaResult == null) {
                                        Button(
                                            onClick = { viewModel.requestEvaluationFromGemini(currentCard) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ),
                                            enabled = !isChecking
                                        ) {
                                            if (isChecking) {
                                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                                            } else {
                                                Icon(Icons.Default.AutoAwesome, "IA")
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    if (hasOpenRouterKey) "Utilizar IA para avaliar sinônimo"
                                                    else "Avaliar similaridade / sinônimo",
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    if (writingAiStatusMessage != null && iaResult == null) {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = writingAiStatusMessage ?: "",
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (!hasOpenRouterKey) {
                                                    TextButton(
                                                        onClick = { viewModel.openApiKeyDialog() },
                                                        contentPadding = PaddingValues(0.dp)
                                                    ) {
                                                        Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Configurar Chave OpenRouter Gratuita", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Exibe resposta da avaliação se houver (sem exibir "IA: Resposta Incorreta" ao errar)
                                    if (iaResult != null) {
                                        val isAccepted = iaResult?.isCorrect == true
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isAccepted) SuccessGreen.copy(alpha = 0.1f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                )
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = if (isAccepted) "Resposta Aceita! (Nota SRS: ${iaResult?.score}/5)"
                                                       else "Tradução esperada: ${currentCard.translation}",
                                                fontWeight = FontWeight.Bold,
                                                color = if (isAccepted) SuccessGreen else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 13.sp
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = iaResult?.feedback ?: "",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Button(
                                                onClick = { viewModel.nextCard() },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isAccepted) SuccessGreen else MaterialTheme.colorScheme.primary
                                                ),
                                                modifier = Modifier.align(Alignment.End)
                                            ) {
                                                Text("Próximo", fontWeight = FontWeight.Bold)
                                                Icon(Icons.Default.ArrowForward, "Próximo")
                                            }
                                        }
                                    }

                                    // Permite avaliação manual do próprio aluno
                                    if (iaResult == null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { viewModel.manuallySubmitAnswerClassified(currentCard, rating = 0) },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = FailRed)
                                            ) {
                                                Text("Errei mesmo", fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.manuallySubmitAnswerClassified(currentCard, rating = 4) },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SuccessGreen)
                                            ) {
                                                Text("Aceitar como acerto", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (currentReviewType == "FLASHCARD") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("flashcard_srs_rating_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                         modifier = Modifier.padding(18.dp),
                         verticalArrangement = Arrangement.spacedBy(14.dp),
                         horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!isFlipped) {
                            Text(
                                 text = "Mentalize a tradução e clique para revelar",
                                 style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                 color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                 onClick = { 
                                     haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                     viewModel.flipCard() 
                                 },
                                 modifier = Modifier
                                     .fillMaxWidth()
                                     .height(52.dp)
                                     .testTag("reveal_flashcard_button"),
                                 shape = RoundedCornerShape(16.dp),
                                 colors = ButtonDefaults.buttonColors(
                                     containerColor = MaterialTheme.colorScheme.primary,
                                     contentColor = Color.White
                                 )
                            ) {
                                 Icon(Icons.Default.Visibility, "Revelar")
                                 Spacer(modifier = Modifier.width(8.dp))
                                 Text("REVELAR TRADUÇÃO", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        } else {
                            Text(
                                 text = "Avalie sua lembrança para recalcular o SRS:",
                                 style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                 color = MaterialTheme.colorScheme.primary,
                                 textAlign = TextAlign.Center
                            )
                            
                            // Grid ou lista de botões de classificação do SuperMemo-2 (0 a 5)
                            val ratingOptions = listOf(
                                 Triple(0, "Esqueci Completamente", MaterialTheme.colorScheme.error),
                                 Triple(1, "Errei parcialmente", MaterialTheme.colorScheme.error.copy(alpha = 0.8f)),
                                 Triple(2, "Quase lembrei (lapsus)", MaterialTheme.colorScheme.tertiary),
                                 Triple(3, "Lembrei com esforço", SuccessGreen.copy(alpha = 0.7f)),
                                 Triple(4, "Lembrei bem", SuccessGreen.copy(alpha = 0.9f)),
                                 Triple(5, "Resposta Imediata", SuccessGreen)
                            )
                            
                            Column(
                                 modifier = Modifier.fillMaxWidth(),
                                 verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                 ratingOptions.forEach { (rating, label, color) ->
                                     Button(
                                         onClick = {
                                             haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                             viewModel.manuallySubmitAnswerClassified(currentCard, rating)
                                         },
                                         modifier = Modifier
                                             .fillMaxWidth()
                                             .height(48.dp)
                                             .testTag("srs_rating_button_$rating"),
                                         shape = RoundedCornerShape(14.dp),
                                         colors = ButtonDefaults.buttonColors(
                                             containerColor = color.copy(alpha = 0.08f),
                                             contentColor = color
                                         ),
                                         border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
                                     ) {
                                         Row(
                                             modifier = Modifier.fillMaxWidth(),
                                             horizontalArrangement = Arrangement.SpaceBetween,
                                             verticalAlignment = Alignment.CenterVertically
                                         ) {
                                             Row(
                                                 verticalAlignment = Alignment.CenterVertically,
                                                 horizontalArrangement = Arrangement.spacedBy(10.dp)
                                             ) {
                                                 Box(
                                                     modifier = Modifier
                                                         .size(24.dp)
                                                         .background(color, CircleShape),
                                                     contentAlignment = Alignment.Center
                                                 ) {
                                                     Text(
                                                         text = rating.toString(),
                                                         color = Color.White,
                                                         fontSize = 12.sp,
                                                         fontWeight = FontWeight.Black
                                                     )
                                                 }
                                                 Text(
                                                     text = label,
                                                     fontSize = 13.sp,
                                                     fontWeight = FontWeight.Bold
                                                 )
                                             }
                                             Icon(
                                                 imageVector = if (rating >= 3) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                                 contentDescription = null,
                                                 tint = color,
                                                 modifier = Modifier.size(16.dp)
                                             )
                                         }
                                     }
                                 }
                            }
                        }
                    }
                }
            } else if (currentReviewType == "LISTENING") {
                var useDictation by remember(currentCard.id) { mutableStateOf(false) }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(3.dp)
                    ) {
                        listOf(false to "Escolher Significado", true to "Ditado (Escrever/Falar)").forEach { (isDict, title) ->
                            val selected = useDictation == isDict
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { useDictation = isDict }
                                    .padding(vertical = 8.dp)
                                    .testTag(if (isDict) "listening_dictation_tab" else "listening_choices_tab"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!useDictation) {
                        currentQuizOptions.forEach { option ->
                            val isSelected = selectedQuizOption == option
                            val isCorrectAnswer = option.trim().lowercase() == currentCard.translation.trim().lowercase()

                            val containerColor = when {
                                selectedQuizOption == null -> MaterialTheme.colorScheme.surfaceVariant
                                isSelected && isCorrectAnswer -> SuccessGreen.copy(alpha = 0.2f)
                                isSelected && !isCorrectAnswer -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                isCorrectAnswer -> SuccessGreen.copy(alpha = 0.2f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            }
                            val contentColor = when {
                                selectedQuizOption == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                isSelected && isCorrectAnswer -> SuccessGreen
                                isSelected && !isCorrectAnswer -> MaterialTheme.colorScheme.error
                                isCorrectAnswer -> SuccessGreen
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }

                            Card(
                                onClick = {
                                    if (selectedQuizOption == null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.selectQuizOption(option, currentCard)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("listening_option_${option.replace(" ", "_")}"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = option, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    if (selectedQuizOption != null && isCorrectAnswer) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Correto", tint = SuccessGreen)
                                    }
                                }
                            }
                        }

                        if (selectedQuizOption != null) {
                            Button(
                                onClick = { viewModel.nextCard() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("listening_next_button"),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("AVANÇAR", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Escreva ou dite a palavra ouvida em ${currentCard.origin}:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextField(
                                        value = answerText,
                                        onValueChange = { viewModel.updateUserAnswer(it) },
                                        placeholder = { Text("Digite o termo ouvido...") },
                                        modifier = Modifier.weight(1f).testTag("listening_dictation_input"),
                                        singleLine = true,
                                        enabled = localCorrect == null
                                    )
                                    if (localCorrect == null) {
                                        MicCaptureButton(
                                            target = VoiceCaptureTarget.LISTENING_DICTATION,
                                            activeTarget = activeRecordingTarget,
                                            isRecording = isRecording,
                                            recordingSeconds = recordingSeconds,
                                            isTranscribing = isTranscribing,
                                            transcribingTarget = transcribingTarget,
                                            idleLabel = "Ditar termo em ${currentCard.origin}",
                                            onStartCapture = { viewModel.startVoiceCapture(VoiceCaptureTarget.LISTENING_DICTATION) },
                                            onStopCapture = {
                                                viewModel.stopVoiceCaptureAndProcess(
                                                    expectedText = currentCard.word,
                                                    language = currentCard.origin
                                                )
                                            },
                                            onPermissionDenied = { viewModel.cancelVoiceCapture() },
                                            compact = true
                                        )
                                    }
                                }

                                if (localCorrect == null) {
                                    Button(
                                        onClick = {
                                            focusManager.clearFocus()
                                            viewModel.checkListeningDictation(currentCard)
                                        },
                                        enabled = answerText.trim().isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("listening_check_btn"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("Conferir Ditado", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    val isHit = localCorrect == true
                                    Text(
                                        text = if (isHit) "✔ Perfeito! Termo: ${currentCard.word} (${currentCard.translation})"
                                               else "Termo esperado: ${currentCard.word} (${currentCard.translation})",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isHit) SuccessGreen else FailRed,
                                        fontSize = 13.sp
                                    )
                                    Button(
                                        onClick = { viewModel.nextCard() },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("Avançar", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(60.dp))
        }
    }
    } // Fim AnimatedContent
    } // Fim else

    // --- DIALOG DA EXPLICAÇÃO DE IA COMPLETA ---
    if (isLoadingExplanation || explanation != null) {
        Dialog(onDismissRequest = { viewModel.dismissExplanation() }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Expansão Cultural IA",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { viewModel.dismissExplanation() }) {
                            Icon(Icons.Default.Close, "Dismiss")
                        }
                    }

                    if (isLoadingExplanation) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Indagando o Ancião das Palavras...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                        ) {
                            item {
                                Text(
                                    text = explanation ?: "",
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.dismissExplanation() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Compreendido", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressBarLabel(current: Int, total: Int) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$current de $total palavras agendadas",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (total > 0) (current.toFloat() / total) else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
        )
    }
}


// ==========================================
// ABA 1: DICIONÁRIO COMPLETO
// ==========================================
@Composable
fun DictionaryTab(
    viewModel: MainViewModel,
    selectedLanguage: String,
    onSpeakWord: (String, String) -> Unit
) {
    val searchQueryFlow by viewModel.dictionarySearchQuery.collectAsStateWithLifecycle()
    val filteredCards by viewModel.filteredDictionaryCards.collectAsStateWithLifecycle()
    val categoryList by viewModel.availableCategoriesByLanguage.collectAsStateWithLifecycle()
    val selectedCategoryFilter by viewModel.dictionaryCategoryFilter.collectAsStateWithLifecycle()
    val stats by viewModel.dictionaryStats.collectAsStateWithLifecycle()
    val audioPlaybackState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val generatingExampleCardId by viewModel.generatingExampleCardId.collectAsStateWithLifecycle()
    val exampleErrorMessage by viewModel.exampleErrorMessage.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()

    var localSearchQuery by remember { mutableStateOf(searchQueryFlow) }

    LaunchedEffect(searchQueryFlow) {
        if (localSearchQuery != searchQueryFlow) {
            localSearchQuery = searchQueryFlow
        }
    }

    LaunchedEffect(localSearchQuery) {
        if (localSearchQuery != searchQueryFlow) {
            kotlinx.coroutines.delay(300)
            viewModel.updateDictionarySearch(localSearchQuery)
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<WordCard?>(null) }

    val learnedPct = if (stats.first > 0) ((stats.second.toFloat() / stats.first) * 100).toInt() else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cabeçalho compacto com resumo + botão "+ Nova" sem FAB sobrepondo os cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dicionário ($selectedLanguage)",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${stats.second}/${stats.first} aprendidas ($learnedPct%)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• ${filteredCards.size} exibidas",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("add_card_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar palavra", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nova", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        if (exampleErrorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = exampleErrorMessage ?: "",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearExampleError() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar aviso", modifier = Modifier.size(16.dp))
                        }
                    }
                    if (!hasOpenRouterKey) {
                        TextButton(
                            onClick = {
                                viewModel.clearExampleError()
                                viewModel.openApiKeyDialog()
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Configurar Chave OpenRouter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Barra de pesquisa compacta
        OutlinedTextField(
            value = localSearchQuery,
            onValueChange = { localSearchQuery = it },
            placeholder = { Text("Pesquisar palavra ou tradução...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, "Pesquisar") },
            trailingIcon = {
                if (localSearchQuery.isNotEmpty()) {
                    IconButton(onClick = {
                        localSearchQuery = ""
                        viewModel.updateDictionarySearch("")
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpar busca")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_bar_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        )

        // Filtros de Categoria (Chip Row)
        if (categoryList.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(categoryList, key = { it }) { cat ->
                    val isSelected = selectedCategoryFilter == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.updateDictionaryCategory(cat) },
                        label = { Text(cat, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    )
                }
            }
        }

        if (filteredCards.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (localSearchQuery.isNotEmpty()) "Nenhuma palavra encontrada para '$localSearchQuery'."
                           else "Nenhuma palavra salva em $selectedLanguage. Toque em '+ Nova' ou use a aba Gerar!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filteredCards, key = { it.id }) { card ->
                    DictionaryCardItem(
                        card = card,
                        playbackState = audioPlaybackState,
                        isGeneratingExample = generatingExampleCardId == card.id,
                        onSpeak = { viewModel.speakText("dict_${card.id}", card.word, card.origin) },
                        onStopAudio = { viewModel.stopAudioPlayback() },
                        onGenerateExample = { viewModel.generateExampleSentence(card) },
                        onSpeakExample = {
                            viewModel.speakText("ex_dict_${card.id}", card.exampleSentence, card.origin)
                        },
                        onEdit = { editingCard = card },
                        onDelete = { viewModel.deleteWordCard(card) },
                        onResetSrs = { viewModel.resetCardSrs(card) }
                    )
                }
            }
        }
    }

    // DIALOG PARA CADASTRO DE PALAVRA MANUAL
    if (showAddDialog) {
        WordFormDialog(
            title = "Novo Termo Manual",
            confirmLabel = "Cadastrar",
            initialWord = "",
            initialTranslation = "",
            initialPronunciation = "",
            initialCategory = "",
            initialOrigin = selectedLanguage,
            initialContext = "",
            onDismiss = { showAddDialog = false },
            onConfirm = { w, t, p, c, o, ctx ->
                viewModel.insertManualWord(w, t, p, c, o, ctx)
                showAddDialog = false
            }
        )
    }

    // DIALOG PARA EDIÇÃO DE PALAVRA CADASTRADA (MANUAL OU IA)
    val cardToEdit = editingCard
    if (cardToEdit != null) {
        WordFormDialog(
            title = "Editar Palavra",
            confirmLabel = "Salvar Alterações",
            initialWord = cardToEdit.word,
            initialTranslation = cardToEdit.translation,
            initialPronunciation = cardToEdit.pronunciation,
            initialCategory = cardToEdit.category,
            initialOrigin = cardToEdit.origin,
            initialContext = cardToEdit.culturalContext,
            onDismiss = { editingCard = null },
            onConfirm = { w, t, p, c, o, ctx ->
                viewModel.updateWordCard(cardToEdit, w, t, p, c, o, ctx)
                editingCard = null
            }
        )
    }
}

@Composable
fun WordFormDialog(
    title: String,
    confirmLabel: String,
    initialWord: String,
    initialTranslation: String,
    initialPronunciation: String,
    initialCategory: String,
    initialOrigin: String,
    initialContext: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String, String) -> Unit
) {
    var word by remember(initialWord) { mutableStateOf(initialWord) }
    var trans by remember(initialTranslation) { mutableStateOf(initialTranslation) }
    var pron by remember(initialPronunciation) { mutableStateOf(initialPronunciation) }
    var cat by remember(initialCategory) { mutableStateOf(initialCategory) }
    var origin by remember(initialOrigin) { mutableStateOf(initialOrigin) }
    var info by remember(initialContext) { mutableStateOf(initialContext) }
    var originDropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item {
                    OutlinedTextField(
                        value = word,
                        onValueChange = { word = it },
                        label = { Text("Palavra/Expressão") },
                        modifier = Modifier.fillMaxWidth().testTag("word_form_word"),
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = trans,
                        onValueChange = { trans = it },
                        label = { Text("Tradução em Português") },
                        modifier = Modifier.fillMaxWidth().testTag("word_form_translation"),
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pron,
                            onValueChange = { pron = it },
                            label = { Text("Pronúncia") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = cat,
                            onValueChange = { cat = it },
                            label = { Text("Categoria") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { originDropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Idioma: $origin")
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Escolher idioma")
                            }
                        }
                        DropdownMenu(
                            expanded = originDropdownExpanded,
                            onDismissRequest = { originDropdownExpanded = false }
                        ) {
                            listOf("Inglês", "Espanhol", "Italiano").forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text(lang) },
                                    onClick = {
                                        origin = lang
                                        originDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = info,
                        onValueChange = { info = it },
                        label = { Text("Contexto Cultural") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancelar")
                        }
                        Button(
                            onClick = {
                                if (word.isNotBlank() && trans.isNotBlank()) {
                                    onConfirm(word, trans, pron, cat, origin, info)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("word_form_submit"),
                            enabled = word.isNotBlank() && trans.isNotBlank()
                        ) {
                            Text(confirmLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DictionaryCardItem(
    card: WordCard,
    playbackState: AudioPlaybackState,
    isGeneratingExample: Boolean,
    onSpeak: () -> Unit,
    onStopAudio: () -> Unit,
    onGenerateExample: () -> Unit,
    onSpeakExample: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onResetSrs: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    val strengthText = when {
        card.repetitions == 0 -> "Novo"
        card.repetitions < 3 -> "Fixando"
        card.repetitions <= 5 -> "Forte"
        else -> "Memorizado!"
    }
    val strengthColor = when {
        card.repetitions == 0 -> MaterialTheme.colorScheme.tertiary
        card.repetitions < 3 -> InfoLight
        else -> SuccessGreen
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeuralSpeakerButton(
                        audioKey = "dict_${card.id}",
                        playbackState = playbackState,
                        onSpeak = onSpeak,
                        onStop = onStopAudio,
                        contentDescription = "Ouvir ${card.word}"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = card.word,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = FontFamily.Serif,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = card.translation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(strengthColor.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = strengthText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = strengthColor
                        )
                    }

                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(40.dp).testTag("edit_word_btn_${card.id}")
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Editar palavra",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp).testTag("delete_word_btn_${card.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Excluir cartão",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    Row {
                        Text("Pronúncia: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(card.pronunciation, fontSize = 12.sp)
                    }
                    Row {
                        Text("Idioma: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(card.origin, fontSize = 12.sp)
                    }
                    Row {
                        Text("Categoria: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(card.category, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Contexto Cultural:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = card.culturalContext,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 4.dp))

                    WordExampleContextCard(
                        card = card,
                        isGenerating = isGeneratingExample,
                        playbackState = playbackState,
                        audioKey = "ex_dict_${card.id}",
                        onGenerateExample = onGenerateExample,
                        onSpeakExample = onSpeakExample,
                        onStopAudio = onStopAudio
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Fator Facilidade: ${String.format("%.2f", card.easinessFactor)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Repetições: ${card.repetitions} • Intervalo: ${card.intervalDays}d", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        TextButton(
                            onClick = onResetSrs,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Marcar como difícil", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


// ==========================================
// ABA 2: GERAR COM IA (IA GENERATOR)
// ==========================================
@Composable
fun AiGeneratorTab(viewModel: MainViewModel) {
    val aiWords by viewModel.aiGeneratedWords.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingAiWords.collectAsStateWithLifecycle()
    val message by viewModel.aiGenerationMessage.collectAsStateWithLifecycle()
    val currentSelectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()

    var userWordsInput by remember { mutableStateOf("") }
    var selectedEtnia by remember(currentSelectedLanguage) { mutableStateOf(currentSelectedLanguage) }
    val etnias = listOf("Inglês", "Espanhol", "Italiano")
    var etniaDropdownExpanded by remember { mutableStateOf(false) }

    val wordCount = remember(userWordsInput) {
        userWordsInput.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .size
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)
    ) {
        if (!hasOpenRouterKey) {
            item(key = "ai_key_banner_generator") {
                OpenRouterMissingKeyBanner(onConfigureClick = { viewModel.openApiKeyDialog() })
            }
        }

        item {
            Text(
                text = "Importador Inteligente em Massa (IA)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
            Text(
                text = "Insira várias palavras separadas por vírgula. Você pode enviar termos em Português ou diretamente no idioma que está estudando (Inglês, Espanhol, Italiano). A IA detecta o idioma original, traduz automaticamente, gera a pronúncia correta e adiciona um rico contexto cultural no seu SRS!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // --- PAINEL DE CONTROLE DE BUSCA ---
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Entrada de Texto - Palavras em Qualquer Idioma
                    Column {
                        Text(
                            text = "Insira as Palavras (Separadas por vírgula)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = userWordsInput,
                            onValueChange = { userWordsInput = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_words_input"),
                            placeholder = { Text("Ex: viagem, trip, perrito, grazie, computador") },
                            shape = RoundedCornerShape(12.dp),
                            singleLine = false,
                            minLines = 2,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Exemplos rápidos:", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            val samples = listOf(
                                "viagem, dog, grazie, manzana",
                                "sky, mar, treno, estrella"
                            )
                            samples.forEach { sample ->
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .clickable { userWordsInput = sample }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(sample, fontSize = 9.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (wordCount == 0) 
                                "Mescle termos em português ou estrangeiros; a IA resolverá." 
                            else 
                                "Identificamos $wordCount palavras para enriquecer via IA.",
                            fontSize = 11.sp,
                            color = if (wordCount == 0) Color.Gray else MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    // Seletor de Idioma de Destino
                    Column {
                        Text(
                            text = "Idioma de Destino para Estudo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box {
                            OutlinedButton(
                                onClick = { etniaDropdownExpanded = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(selectedEtnia)
                                    Icon(Icons.Default.ArrowDropDown, "Selecionar Idioma")
                                }
                            }
                            DropdownMenu(
                                expanded = etniaDropdownExpanded,
                                onDismissRequest = { etniaDropdownExpanded = false }
                            ) {
                                etnias.forEach { etnia ->
                                    DropdownMenuItem(
                                        text = { Text(etnia) },
                                        onClick = {
                                            selectedEtnia = etnia
                                            etniaDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Botão de Disparo
                    Button(
                        onClick = {
                            viewModel.translateWordsFromAi(userWordsInput, selectedEtnia)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("ai_generate_button"),
                        enabled = !isGenerating && userWordsInput.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Traduzindo e criando sabedoria com IA...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoAwesome, "Iniciar Geração")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Traduzir e Criar Cartões", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // --- SISTEMA DE ACESSO E PERSISTÊNCIA INTEGRAL EXTRA ---
        item {
            var backupStateMessage by remember { mutableStateOf("") }
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = "Backup",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Armazenamento Local Extra (Imune à Limpeza)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Automatizado",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "Para sua facilidade no simulador da AI Studio, suas palavras de vocabulário personalizadas salvas também são gravadas de forma redundante em um arquivo de backup imune a reinstalações! Ao reiniciar ou recompilar o app, suas palavras são restauradas instantaneamente.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        lineHeight = 16.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.triggerLocalBackup()
                                backupStateMessage = "Backup salvo com sucesso no arquivo local!"
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salvar Backup", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                viewModel.autoRestoreUserWordsBackup()
                                backupStateMessage = "Restauração de backup realizada!"
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restaurar Backup", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (backupStateMessage.isNotEmpty()) {
                        Text(
                            text = backupStateMessage,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                }
            }
        }

            val generationMessage = message
            if (generationMessage != null) {
                val isSuccessMsg = generationMessage.startsWith("Geramos") || generationMessage.startsWith("Todas")
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSuccessMsg) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                             else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = generationMessage,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSuccessMsg) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onTertiaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!hasOpenRouterKey && !isSuccessMsg) {
                                TextButton(onClick = { viewModel.openApiKeyDialog() }) {
                                    Text("Configurar Chave OpenRouter Gratuita", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (aiWords.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Palavras Geradas pela IA",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        
                        TextButton(
                            onClick = { 
                                viewModel.saveAllGeneratedWordsToDatabase(aiWords)
                            }
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salvar Todas", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                itemsIndexed(aiWords, key = { index, word -> "ai_${index}_${word.word}_${word.translation}" }) { _, generatedWord ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = generatedWord.word,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontFamily = FontFamily.Serif
                                )
                                Text(
                                    text = "Tradução: ${generatedWord.translation}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Pronúncia: ${generatedWord.pronunciation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }

                            Row {
                                IconButton(
                                    onClick = { viewModel.rejectGeneratedWord(generatedWord) }
                                ) {
                                    Icon(Icons.Default.Close, "Rejeitar", tint = FailRed)
                                }
                                IconButton(
                                    onClick = { viewModel.saveGeneratedWordToDatabase(generatedWord) },
                                    modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                                ) {
                                    Icon(Icons.Default.Check, "Salvar no Banco", tint = Color.White)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = generatedWord.culturalContext,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}


// ==========================================
// ABA 3: RELATÓRIOS E DESEMPENHO (PERFORMANCE)
// ==========================================
@Composable
fun PerformanceTab(viewModel: MainViewModel, onNavigateToTab: (Int) -> Unit) {
    val summary by viewModel.studySummary.collectAsStateWithLifecycle()
    val weeklyData by viewModel.weeklyStats.collectAsStateWithLifecycle()
    val topMistakes by viewModel.wordAccuracyList.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val githubRepoSource by viewModel.githubRepoSource.collectAsStateWithLifecycle()
    val lastGitHubSyncTimeText by viewModel.lastGitHubSyncTimeText.collectAsStateWithLifecycle()
    val isSyncingGitHub by viewModel.isSyncingGitHub.collectAsStateWithLifecycle()
    val githubSyncStatus by viewModel.githubSyncStatus.collectAsStateWithLifecycle()
    
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        Dialog(onDismissRequest = { showSettings = false }) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.86f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Configurações", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { showSettings = false }) { Icon(Icons.Default.Close, "Fechar configurações") }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsTab(viewModel = viewModel)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 90.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Seu Desempenho",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Acompanhe sua evolução e foco.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).testTag("open_settings_btn")
                ) {
                    Icon(Icons.Default.Settings, "Configurações", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            DailyGoalStreakCard(streakStats = streakStats, compact = false)
        }

        item(key = "github_quick_sync_section") {
            GitHubQuickSyncCard(
                repoSource = githubRepoSource,
                lastSyncText = lastGitHubSyncTimeText,
                isSyncing = isSyncingGitHub,
                syncStatus = githubSyncStatus,
                onSyncNow = { viewModel.syncFromGitHub() },
                onOpenSettings = { showSettings = true },
                onDismissStatus = { viewModel.clearGitHubSyncStatus() }
            )
        }

        // Grelha de Métricas 2x2
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Revisões Hoje",
                        value = summary.todayReviewsCount.toString(),
                        icon = Icons.Default.DoneAll,
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Precisão",
                        value = "${summary.todayAccuracyPercent}%",
                        icon = Icons.Default.Percent,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Total Acertos",
                        value = summary.totalLifetimeCorrect.toString(),
                        icon = Icons.Default.MilitaryTech,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Total Geral",
                        value = summary.totalLifetimeReviews.toString(),
                        icon = Icons.Default.StackedBarChart,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        // Gráfico Semanal (Canvas)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Atividade nos últimos 7 dias",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    WeeklyActivityChart(data = weeklyData)
                }
            }
        }

        // Painel de progresso por idioma (Recharts SRS)
        item {
            val progressList by viewModel.languageProgressList.collectAsStateWithLifecycle()
            LanguageProgressDashboard(progressList = progressList)
        }

        // Painel de Bancos de Palavras Temáticos por Idioma
        item {
            WordBanksDashboard(viewModel = viewModel, onNavigateToTab = onNavigateToTab)
        }

        // Lista de Atenção (Palavras com menor taxa)
        item {
            Text(
                text = "Palavras que Merecem Atenção",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (topMistakes.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("Continue seus treinos para gerar estatísticas!", color = Color.Gray, fontSize = 13.sp)
                }
            }
        } else {
            items(topMistakes, key = { "mistake_${it.wordId}" }) { item ->
                WordPerformanceItem(item)
            }
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            Text(text = title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
}

@Composable
fun WeeklyActivityChart(data: List<Pair<String, Int>>) {
    val maxVal = (data.maxByOrNull { it.second }?.second ?: 10).coerceAtLeast(1)
    val height = 140.dp
    
    Row(
        modifier = Modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        data.forEach { (day, count) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .fillMaxHeight(count.toFloat() / maxVal)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(
                            if (count == maxVal && count > 0) MaterialTheme.colorScheme.primary 
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = day.take(1).uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }
    }
}

@Composable
fun LanguageProgressDashboard(progressList: List<LanguageProgress>) {
    var selectedLanguageName by remember { mutableStateOf<String?>("Inglês") }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("language_progress_dashboard_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Painel de Idiomas (Recharts SRS)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Toque em um idioma para ver detalhes técnicos",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
                
                Icon(
                    imageVector = Icons.Default.StackedBarChart,
                    contentDescription = "Gráfico de Barras",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // X-Axis and Y-Axis Grid simulation
            val maxCount = progressList.maxOfOrNull { maxOf(it.totalCount, it.learnedCount, it.pendingCount) }?.coerceAtLeast(5) ?: 10
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(vertical = 10.dp)
            ) {
                // CartesianGrid reference lines
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(1f, 0.75f, 0.5f, 0.25f, 0f).forEach { fraction ->
                        Box(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                thickness = 1.dp
                            )
                            Text(
                                text = (maxCount * fraction).toInt().toString(),
                                fontSize = 9.sp,
                                color = Color.Gray,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 4.dp, bottom = 2.dp)
                            )
                        }
                    }
                }
                
                // Grouped Bars Row
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.Bottom
                ) {
                    progressList.forEach { item ->
                        val isSelected = selectedLanguageName == item.language
                        
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null
                                ) {
                                    selectedLanguageName = if (isSelected) null else item.language
                                }
                                .padding(horizontal = 4.dp)
                        ) {
                            // Grouped Bars Container
                            Row(
                                modifier = Modifier
                                    .height(140.dp)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) 
                                        else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Aprendidas Bar (Green)
                                val learnedFraction = item.learnedCount.toFloat() / maxCount
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(learnedFraction.coerceIn(0.01f, 1f))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary 
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        )
                                        .testTag("bar_learned_${item.language.lowercase()}")
                                )
                                
                                // Pendentes Bar (Coral/Red/Tertiary variant)
                                val pendingFraction = item.pendingCount.toFloat() / maxCount
                                val coralColor = Color(0xFFE06666) // Soft Red Coral
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(pendingFraction.coerceIn(0.01f, 1f))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            if (isSelected) coralColor
                                            else coralColor.copy(alpha = 0.6f)
                                        )
                                        .testTag("bar_pending_${item.language.lowercase()}")
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            // X-Axis label
                            Text(
                                text = item.language,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Leyenda (Legend)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Palavras Aprendidas", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.width(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFFE06666), CircleShape))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Revisões Pendentes", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            
            // Recharts Tooltip Simulation Block
            AnimatedVisibility(
                visible = selectedLanguageName != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
                modifier = Modifier.padding(top = 16.dp)
            ) {
                val selectedData = progressList.find { it.language == selectedLanguageName }
                if (selectedData != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Estatísticas de ${selectedData.language}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 13.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val progressPercent = if (selectedData.totalCount > 0) {
                                    (selectedData.learnedCount.toFloat() / selectedData.totalCount * 100).toInt()
                                } else 0
                                Text(
                                    text = "$progressPercent% Aprendido",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TooltipIndicator(
                                    label = "Cadastradas",
                                    value = selectedData.totalCount.toString(),
                                    color = Color.Gray
                                )
                                TooltipIndicator(
                                    label = "Aprendidas",
                                    value = selectedData.learnedCount.toString(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TooltipIndicator(
                                    label = "Pendentes (SRS)",
                                    value = selectedData.pendingCount.toString(),
                                    color = Color(0xFFE06666)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordBanksDashboard(
    viewModel: MainViewModel,
    onNavigateToTab: (Int) -> Unit
) {
    val wordBanksMap by viewModel.wordBanksProgress.collectAsStateWithLifecycle()
    val activeStudyCategory by viewModel.studyCategoryFilter.collectAsStateWithLifecycle()
    val activeStudyDifficulty by viewModel.studyDifficultyFilter.collectAsStateWithLifecycle()
    val appSelectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    var currentViewLanguage by remember(appSelectedLanguage) { mutableStateOf(appSelectedLanguage) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("word_banks_dashboard_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "📚 Bancos de Vocabulário SRS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Selecione um banco temático ou por nível para focar seus estudos.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Inglês", "Espanhol", "Italiano").forEach { lang ->
                    val isSelected = currentViewLanguage.equals(lang, ignoreCase = true)
                    val flag = when (lang) {
                        "Inglês" -> "🇬🇧"
                        "Espanhol" -> "🇪🇸"
                        "Italiano" -> "🇮🇹"
                        else -> "🏳️"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer 
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) 
                                        else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { currentViewLanguage = lang }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(flag, fontSize = 14.sp)
                            Text(
                                text = lang,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer 
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val banks = wordBanksMap[currentViewLanguage] ?: emptyList()
            if (banks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum banco de palavras disponível para $currentViewLanguage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    banks.forEach { bank ->
                        val isFocusingThisCategory = bank.type == "category" && activeStudyCategory.equals(bank.categoryName, ignoreCase = true)
                        val isFocusingThisDifficulty = bank.type == "difficulty" && activeStudyDifficulty == bank.difficultyLevel
                        val isFocusing = isFocusingThisCategory || isFocusingThisDifficulty
                        val isLanguageMatch = appSelectedLanguage.equals(currentViewLanguage, ignoreCase = true)
                        val isActuallyFocusing = isFocusing && isLanguageMatch

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActuallyFocusing) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                                                 else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isActuallyFocusing) MaterialTheme.colorScheme.primary 
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(
                                            if (isActuallyFocusing) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else MaterialTheme.colorScheme.surface,
                                            CircleShape
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (isActuallyFocusing) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                                    else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(bank.iconEmoji, fontSize = 20.sp)
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bank.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${bank.learnedCount}/${bank.totalCount} aprendidas",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    LinearProgressIndicator(
                                        progress = { bank.progressPercent.toFloat() / 100f },
                                        color = if (isActuallyFocusing) MaterialTheme.colorScheme.primary 
                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val typeLabel = if (bank.type == "category") "Banco Temático" else "Nível de Estudo"
                                        Text(
                                            text = typeLabel,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                        
                                        if (bank.progressPercent > 0) {
                                            Text(
                                                text = "${bank.progressPercent}%",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (isActuallyFocusing) {
                                        OutlinedIconButton(
                                            onClick = { viewModel.clearStudyFilters() },
                                            modifier = Modifier.size(36.dp),
                                            colors = IconButtonDefaults.outlinedIconButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Limpar Filtro",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = "Focado",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    } else {
                                        FilledTonalIconButton(
                                            onClick = {
                                                viewModel.setSelectedLanguage(currentViewLanguage)
                                                if (bank.type == "category") {
                                                    viewModel.setStudyCategoryFilter(bank.categoryName)
                                                } else {
                                                    viewModel.setStudyDifficultyFilter(bank.difficultyLevel)
                                                }
                                                onNavigateToTab(0)
                                            },
                                            modifier = Modifier.size(36.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                                contentColor = MaterialTheme.colorScheme.primary
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Estudar Banco",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = "Estudar",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageDeckSelector(
    selectedLanguage: String,
    onLanguageSelected: (String) -> Unit,
    progressList: List<LanguageProgress> = emptyList()
) {
    val languages = listOf(
        Triple("Inglês", "🇬🇧", MaterialTheme.colorScheme.primary),
        Triple("Espanhol", "🇪🇸", Color(0xFFE53935)), // Red for Spain
        Triple("Italiano", "🇮🇹", Color(0xFF43A047)) // Green for Italy
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "📚 Seus Decks de Idioma",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val scope = this
            val isSmallScreen = scope.maxWidth < 360.dp
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isSmallScreen) 8.dp else 12.dp)
            ) {
                languages.forEach { (lang, flag, color) ->
                    val isSelected = selectedLanguage.equals(lang, ignoreCase = true)
                    val stats = progressList.find { it.language.equals(lang, ignoreCase = true) }
                    
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isSmallScreen) 80.dp else 90.dp)
                            .clickable { onLanguageSelected(lang) }
                            .testTag("deck_selector_$lang"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) color else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(if (isSmallScreen) 4.dp else 8.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box {
                                Text(text = flag, fontSize = if (isSmallScreen) 20.sp else 24.sp)
                                if (stats != null && stats.pendingCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 10.dp, y = (-2).dp)
                                            .background(MaterialTheme.colorScheme.error, CircleShape)
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stats.pendingCount.toString(),
                                            color = Color.White,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lang,
                                style = (if (isSmallScreen) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isSelected) color else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (stats != null) {
                                Text(
                                    text = "${stats.learnedCount}/${stats.totalCount}",
                                    fontSize = 8.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeckPerformanceDashboard(
    languageProgress: LanguageProgress?,
    forecast: List<Pair<String, Int>>,
    onSelectFocusMode: (StudyFocusMode) -> Unit = {}
) {
    if (languageProgress == null) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Performance do Deck (${languageProgress.language})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(Icons.Default.Psychology, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DashboardStatItem(
                    label = "Retenção",
                    value = "${languageProgress.retentionAverage.roundToInt()}%",
                    icon = Icons.Default.ShowChart,
                    color = SuccessGreen,
                    onClick = { onSelectFocusMode(StudyFocusMode.ALL) }
                )
                DashboardStatItem(
                    label = "Difíceis",
                    value = languageProgress.highDifficultyCount.toString(),
                    icon = Icons.Default.History,
                    color = MaterialTheme.colorScheme.tertiary,
                    onClick = { onSelectFocusMode(StudyFocusMode.HARD) }
                )
                DashboardStatItem(
                    label = "Para Hoje",
                    value = languageProgress.pendingCount.toString(),
                    icon = Icons.Default.Schedule,
                    color = InfoLight,
                    onClick = { onSelectFocusMode(StudyFocusMode.DUE) }
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Cronograma de Revisões (Próximos dias)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                forecast.forEach { (label, count) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (count > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = count.toString(), 
                                fontWeight = FontWeight.Bold, 
                                fontSize = 11.sp,
                                color = if (count > 0) MaterialTheme.colorScheme.primary else Color.Gray
                            )
                        }
                        Text(text = label, fontSize = 7.sp, color = Color.Gray, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardStatItem(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black), color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
    }
}

@Composable
fun LanguageDeckSelector(
    selectedLanguage: String,
    onLanguageSelected: (String) -> Unit
) {
    // Mantido por compatibilidade se necessário, mas o principal agora recebe progressList
    LanguageDeckSelector(selectedLanguage, onLanguageSelected, emptyList())
}

@Composable
fun TooltipIndicator(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontWeight = FontWeight.Black, fontSize = 16.sp, color = color)
        Text(text = label, fontSize = 10.sp, color = Color.Gray)
    }
}

@Composable
fun WordPerformanceItem(item: WordAccuracyItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.word, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("${item.translation} (${item.origin})", color = Color.Gray, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${item.accuracyPercent}%",
                    color = if (item.accuracyPercent < 50) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
                Text("${item.correctReviews}/${item.totalReviews} acertos", fontSize = 9.sp, color = Color.Gray)
            }
        }
    }
}

// ==========================================
// ABA 4: MODO LEITURA (GUIDED READING)
// ==========================================
@Composable
fun ReadingTab(
    viewModel: MainViewModel,
    onSpeakText: (String, String) -> Unit
) {
    val readingFormat by viewModel.readingFormat.collectAsStateWithLifecycle()
    val readingText by viewModel.readingText.collectAsStateWithLifecycle()
    val readingDialogue by viewModel.readingDialogue.collectAsStateWithLifecycle()
    val activeDialogueTurnIndex by viewModel.activeDialogueTurnIndex.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingReading.collectAsStateWithLifecycle()
    val explanation by viewModel.readingSegmentExplanation.collectAsStateWithLifecycle()
    val isLoadingSegment by viewModel.isLoadingSegment.collectAsStateWithLifecycle()
    val selectedSegment by viewModel.selectedSegment.collectAsStateWithLifecycle()
    val translation by viewModel.readingTextTranslation.collectAsStateWithLifecycle()
    val isTranslating by viewModel.isTranslatingReading.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()

    val audioPlaybackState by viewModel.audioPlaybackState.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val activeRecordingTarget by viewModel.activeRecordingTarget.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
    val isTranscribing by viewModel.isTranscribingAudio.collectAsStateWithLifecycle()
    val transcribingTarget by viewModel.transcribingTarget.collectAsStateWithLifecycle()
    val segmentPronunciationResult by viewModel.segmentPronunciationResult.collectAsStateWithLifecycle()
    val voiceConversationMessages by viewModel.voiceConversationMessages.collectAsStateWithLifecycle()
    val isProcessingConversation by viewModel.isProcessingConversation.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceErrorMessage.collectAsStateWithLifecycle()

    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 80.dp)
    ) {
        if (!hasOpenRouterKey) {
            item(key = "reading_key_banner") {
                OpenRouterMissingKeyBanner(onConfigureClick = { viewModel.openApiKeyDialog() })
            }
        }
        item(key = "reading_header") {
            Column {
                Text(
                    text = "Modo Leitura, Diálogos & Fala",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = "Ouça textos e diálogos com múltiplas vozes neurais, avalie sua pronúncia e converse em $selectedLanguage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        item(key = "reading_format_selector") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(4.dp)
            ) {
                listOf(
                    ReadingFormat.TEXT to "Texto Guiado",
                    ReadingFormat.DIALOGUE to "Diálogo (2 Vozes)"
                ).forEach { (fmt, label) ->
                    val isSelected = readingFormat == fmt
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { viewModel.setReadingFormat(fmt) }
                            .padding(vertical = 10.dp)
                            .testTag("reading_format_${fmt.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "generate_reading_btn") {
            Button(
                onClick = { viewModel.generateReadingContent() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_reading_btn"),
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        if (readingFormat == ReadingFormat.DIALOGUE) "Criando diálogo..." else "O Ancião está escrevendo...",
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val btnText = when {
                        readingFormat == ReadingFormat.DIALOGUE && readingDialogue == null -> "Gerar Diálogo em Dupla"
                        readingFormat == ReadingFormat.DIALOGUE -> "Gerar Outro Diálogo"
                        readingText == null -> "Gerar Texto de Prática"
                        else -> "Gerar Outro Texto"
                    }
                    Text(btnText, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (voiceError != null) {
            item(key = "reading_voice_error") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = voiceError ?: "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.clearVoiceError() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar erro")
                            }
                        }
                        if (!hasOpenRouterKey) {
                            TextButton(
                                onClick = {
                                    viewModel.clearVoiceError()
                                    viewModel.openApiKeyDialog()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("reading_voice_error_config_key_btn")
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Configurar Chave OpenRouter", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        item(key = "reading_content_area") {
            if (readingFormat == ReadingFormat.DIALOGUE) {
                val dialogue = readingDialogue
                if (dialogue != null) {
                    DialogueReadingCard(
                        dialogue = dialogue,
                        playbackState = audioPlaybackState,
                        activeTurnIndex = activeDialogueTurnIndex,
                        selectedSegment = selectedSegment,
                        onPlayFull = { viewModel.playFullDialogue() },
                        onStopFull = { viewModel.stopAudioPlayback() },
                        onPlayTurn = { idx, text, role ->
                            viewModel.speakText("dialogue_turn_$idx", text, selectedLanguage, voiceRole = role)
                        },
                        onSelectTurn = { turnText -> viewModel.explainSegment(turnText) }
                    )
                }
            } else if (readingText != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Texto Personalizado",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Ações de ouvir (Voz Neural) e traduzir
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NeuralSpeakerButton(
                                    audioKey = "reading_full_text",
                                    playbackState = audioPlaybackState,
                                    onSpeak = { viewModel.speakText("reading_full_text", readingText ?: "", selectedLanguage) },
                                    onStop = { viewModel.stopAudioPlayback() },
                                    contentDescription = "Ouvir texto com voz neural"
                                )

                                IconButton(
                                    onClick = {
                                        if (translation == null) {
                                            viewModel.translateFullReadingText()
                                        } else {
                                            viewModel.hideReadingTranslation()
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    if (isTranslating) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            if (translation == null) Icons.Default.Translate else Icons.Default.VisibilityOff,
                                            "Traduzir texto",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

                        // Renderização interativa do texto
                        ReadingContent(
                            text = readingText ?: "",
                            selectedSegment = selectedSegment,
                            onSegmentClick = { viewModel.explainSegment(it) }
                        )

                        // Exibição da tradução se disponível
                        AnimatedVisibility(visible = translation != null) {
                            Column(
                                modifier = Modifier
                                    .padding(top = 16.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
                                    .padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Translate, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Text(
                                        "Tradução:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = translation ?: "",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontStyle = FontStyle.Italic,
                                        lineHeight = 20.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        val hasContent = if (readingFormat == ReadingFormat.DIALOGUE) readingDialogue != null else readingText != null
        item(key = "reading_empty_state") {
            if (!hasContent && !isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (readingFormat == ReadingFormat.DIALOGUE) Icons.Default.Forum else Icons.Default.AutoStories,
                            null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            if (readingFormat == ReadingFormat.DIALOGUE) {
                                "Toque no botão acima para criar um diálogo\ncom 2 vozes usando seu vocabulário!"
                            } else {
                                "Toque no botão acima para a IA criar um texto\nusando as palavras que você já aprendeu!"
                            },
                            textAlign = TextAlign.Center,
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        if (selectedSegment != null) {
            item(key = "selected_segment_analysis") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("reading_segment_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Análise & Pronúncia do Trecho",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NeuralSpeakerButton(
                                    audioKey = "segment_${selectedSegment.hashCode()}",
                                    playbackState = audioPlaybackState,
                                    onSpeak = {
                                        viewModel.speakText("segment_${selectedSegment.hashCode()}", selectedSegment ?: "", selectedLanguage)
                                    },
                                    onStop = { viewModel.stopAudioPlayback() },
                                    tint = MaterialTheme.colorScheme.primary,
                                    contentDescription = "Ouvir trecho"
                                )
                                IconButton(
                                    onClick = { viewModel.clearSegmentSelection() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, "Fechar trecho", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }

                        Text(
                            text = "\"$selectedSegment\"",
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )

                        MicCaptureButton(
                            target = VoiceCaptureTarget.SEGMENT_PRONUNCIATION,
                            activeTarget = activeRecordingTarget,
                            isRecording = isRecording,
                            recordingSeconds = recordingSeconds,
                            isTranscribing = isTranscribing,
                            transcribingTarget = transcribingTarget,
                            idleLabel = "Praticar Pronúncia deste Trecho",
                            onStartCapture = { viewModel.startVoiceCapture(VoiceCaptureTarget.SEGMENT_PRONUNCIATION) },
                            onStopCapture = {
                                viewModel.stopVoiceCaptureAndProcess(
                                    expectedText = selectedSegment,
                                    language = selectedLanguage
                                )
                            },
                            onPermissionDenied = { viewModel.cancelVoiceCapture() },
                            modifier = Modifier.fillMaxWidth()
                        )

                        val segResult = segmentPronunciationResult
                        if (segResult != null) {
                            PronunciationFeedbackCard(
                                result = segResult,
                                onRetry = {
                                    viewModel.clearPronunciationResult()
                                    viewModel.startVoiceCapture(VoiceCaptureTarget.SEGMENT_PRONUNCIATION)
                                }
                            )
                        }

                        if (isLoadingSegment) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(2.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (explanation != null) {
                            Text(
                                text = explanation ?: "",
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Painel de Conversação por Voz integrado na aba Leitura
        item(key = "voice_conversation_panel") {
            VoiceConversationPanel(
                selectedLanguage = selectedLanguage,
                messages = voiceConversationMessages,
                playbackState = audioPlaybackState,
                activeRecordingTarget = activeRecordingTarget,
                isRecording = isRecording,
                recordingSeconds = recordingSeconds,
                isTranscribing = isTranscribing,
                isProcessingReply = isProcessingConversation,
                onStartRecording = { viewModel.startVoiceCapture(VoiceCaptureTarget.VOICE_CONVERSATION) },
                onStopRecording = { viewModel.stopVoiceCaptureAndProcess(language = selectedLanguage) },
                onSpeakTutorReply = { key, txt -> viewModel.speakText(key, txt, selectedLanguage, voiceRole = "voice_b") },
                onStopPlayback = { viewModel.stopAudioPlayback() },
                onClearConversation = { viewModel.clearVoiceConversation() },
                onPermissionDenied = { viewModel.cancelVoiceCapture() },
                transcribingTarget = transcribingTarget
            )
        }
    }
}

@Composable
fun ReadingContent(
    text: String,
    selectedSegment: String?,
    onSegmentClick: (String) -> Unit
) {
    // Divide o texto em fragmentos clicáveis (incluindo pontuação)
    val segments = remember(text) {
        val punct = listOf('.', '?', '!')
        val result = mutableListOf<String>()
        var current = StringBuilder()
        
        for (char in text) {
            current.append(char)
            if (char in punct) {
                result.add(current.toString().trim())
                current = StringBuilder()
            }
        }
        if (current.isNotEmpty()) {
            result.add(current.toString().trim())
        }
        result.filter { it.isNotEmpty() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { segment ->
            val isSelected = selectedSegment == segment
            Surface(
                onClick = { onSegmentClick(segment) },
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Text(
                    text = segment,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        lineHeight = 24.sp,
                        fontFamily = FontFamily.Serif
                    ),
                    modifier = Modifier.padding(6.dp)
                )
            }
        }
    }
}

@Composable
fun SettingsTab(viewModel: MainViewModel) {
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsStateWithLifecycle()
    val dailyGoalTarget by viewModel.dailyGoalTarget.collectAsStateWithLifecycle()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val appVersion = viewModel.appVersion
    
    var nameInput by remember { mutableStateOf(userName) }
    var isEditingName by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportVocabularyBackupToUri(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importVocabularyBackupFromUri(uri)
        }
    }

    if (showHelpDialog) {
        SrsHelpDialog(onDismiss = { showHelpDialog = false })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Perfil / Header
        item(key = "header_profile") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userName.take(1).uppercase(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(
                            text = "Olá, $userName!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Continue sua jornada linguística",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }

        // Configuração de Nome
        item(key = "name_config") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Configuração do Perfil",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    if (isEditingName) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Seu Nome") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            trailingIcon = {
                                IconButton(onClick = {
                                    viewModel.updateUserName(nameInput)
                                    isEditingName = false
                                }) {
                                    Icon(Icons.Default.Check, "Salvar nome")
                                }
                            }
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isEditingName = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Nome de Usuário", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(userName, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            }
                            Icon(Icons.Default.Edit, "Editar nome", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Efeitos Sonoros e Meta Diária
        item(key = "sound_and_goal_config") {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("settings_sound_goal_card"),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Som e Meta Diária",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Efeitos Sonoros Musicais", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                "Tons suaves ao virar card, acertar, errar e bater metas",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = soundEffectsEnabled,
                            onCheckedChange = { viewModel.setSoundEffectsEnabled(it) },
                            modifier = Modifier.testTag("settings_sound_switch")
                        )
                    }

                    if (soundEffectsEnabled) {
                        OutlinedButton(
                            onClick = { viewModel.playTestSoundEffect() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("test_sound_btn")
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testar Efeito Sonoro", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Meta Diária de Revisões: $dailyGoalTarget/dia", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5, 10, 15, 20, 30).forEach { goal ->
                                val isSelected = dailyGoalTarget == goal
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.setDailyGoalTarget(goal) }
                                        .testTag("daily_goal_chip_$goal"),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = goal.toString(),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "openrouter_key_config") {
            val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()
            Card(
                modifier = Modifier.fillMaxWidth().testTag("settings_openrouter_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (hasOpenRouterKey) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                     else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = "Chave OpenRouter",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chave OpenRouter (IA Gratuita)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (hasOpenRouterKey) "Status: Configurada (modelos :free ativos)"
                                       else "Status: Não configurada neste aparelho",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasOpenRouterKey) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    Text(
                        text = "Modelos gratuitos usados: xiaomi/mimo-v2-flash:free, tngtech/deepseek-r1t2-chimera:free, fish-audio/s3-pro:free e fish-audio/transcribe-2-pro:free.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { viewModel.openApiKeyDialog() },
                        modifier = Modifier.fillMaxWidth().testTag("open_api_key_dialog_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (hasOpenRouterKey) "Alterar ou Remover Chave" else "Configurar Chave OpenRouter",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item(key = "github_sync_config") {
            val savedRepo by viewModel.githubRepoSource.collectAsStateWithLifecycle()
            val savedBranch by viewModel.githubBranch.collectAsStateWithLifecycle()
            val autoSync by viewModel.autoSyncGitHubOnStart.collectAsStateWithLifecycle()
            val isSyncing by viewModel.isSyncingGitHub.collectAsStateWithLifecycle()
            val syncStatus by viewModel.githubSyncStatus.collectAsStateWithLifecycle()
            val lastSyncText by viewModel.lastGitHubSyncTimeText.collectAsStateWithLifecycle()
            val apkUpdate by viewModel.availableApkUpdate.collectAsStateWithLifecycle()
            val settingsContext = LocalContext.current

            var repoInput by remember(savedRepo) { mutableStateOf(savedRepo) }
            var branchInput by remember(savedBranch) { mutableStateOf(savedBranch) }

            Card(
                modifier = Modifier.fillMaxWidth().testTag("settings_github_sync_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Atualização via GitHub",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Atualização Direta do GitHub",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (!lastSyncText.isNullOrBlank()) "Última sincronização: $lastSyncText"
                                       else "Atualize palavras e arquivos sem reinstalar e sem perder progresso",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("Repositório ou URL do GitHub") },
                        placeholder = { Text("usuario/Idiomas-SRS ou https://github.com/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("github_repo_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = branchInput,
                        onValueChange = { branchInput = it },
                        label = { Text("Branch") },
                        placeholder = { Text("main") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("github_branch_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Verificar ao abrir o app", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "Busca novidades automaticamente em segundo plano ao iniciar",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoSync,
                            onCheckedChange = { viewModel.setAutoSyncGitHubOnStart(it) },
                            modifier = Modifier.testTag("github_auto_sync_switch")
                        )
                    }

                    if (!syncStatus.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("github_sync_status_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = syncStatus ?: "",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearGitHubSyncStatus() },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar status", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.syncFromGitHub(repoOverride = repoInput, branchOverride = branchInput) },
                        enabled = !isSyncing && repoInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("github_sync_now_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sincronizando com GitHub...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Salvar e Atualizar do GitHub", fontWeight = FontWeight.Bold)
                        }
                    }

                    apkUpdate?.let { update ->
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    settingsContext.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(update.apkDownloadUrl))
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("github_settings_download_apk_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Baixar Novo APK (v${update.versionName})", fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "• Conteúdo (palavras/exemplos em github_sync/vocabulary_updates.json): atualiza direto no app sem reinstalar.\n• Código do app: ao atualizar o APK (releases/Idiomas-SRS-v1.0.apk) e github_sync/app_manifest.json, instale por cima sem desinstalar para manter 100% do seu progresso.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "label_system") {
            Text(
                text = "Backup e Sistema",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        if (backupStatusMessage != null) {
            item(key = "backup_status_banner") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("backup_status_banner"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = backupStatusMessage ?: "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearBackupStatus() }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar aviso de backup")
                        }
                    }
                }
            }
        }

        item(key = "settings_rows_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column {
                    SettingsRow(
                        icon = Icons.Default.UploadFile,
                        title = "Exportar Backup (.json)",
                        subtitle = "Salvar palavras, exemplos e progresso SRS em arquivo",
                        onClick = { exportBackupLauncher.launch("idiomas_srs_backup.json") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    SettingsRow(
                        icon = Icons.Default.RestorePage,
                        title = "Importar Backup (.json)",
                        subtitle = "Restaurar vocabulário e progresso de outro aparelho",
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    SettingsRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Guia do SRS e Ajuda",
                        subtitle = "Como funcionam revisões, ofensiva e IA gratuita",
                        onClick = { showHelpDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    SettingsRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Importar Palavras Padrão",
                        subtitle = "Completar vocabulário base de Inglês",
                        onClick = { viewModel.injectMissingEnglishWords() }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                    SettingsRow(
                        icon = Icons.Default.Info,
                        title = "Versão do App",
                        subtitle = appVersion,
                        onClick = { showHelpDialog = true }
                    )
                }
            }
        }

        item(key = "srs_time_machine") {
            val timeShift by viewModel.timeShiftDays.collectAsStateWithLifecycle()
            Card(
                modifier = Modifier.fillMaxWidth().testTag("time_machine_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Update,
                            contentDescription = "Tempo Simulador",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Simulador de Avanço de Tempo (SRS)",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Simule a passagem do tempo para forçar que palavras agendadas para revisão fiquem prontas para o treino imediato.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    if (timeShift > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Tempo Avançado: +$timeShift dia(s)",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.advanceTimeByDays(1) },
                            modifier = Modifier.weight(1f).testTag("advance_1_day_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text("+1 Dia", fontSize = 12.sp)
                        }
                        Button(
                            onClick = { viewModel.advanceTimeByDays(3) },
                            modifier = Modifier.weight(1f).testTag("advance_3_days_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text("+3 Dias", fontSize = 12.sp)
                        }
                        Button(
                            onClick = { viewModel.advanceTimeByDays(7) },
                            modifier = Modifier.weight(1f).testTag("advance_7_days_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text("+7 Dias", fontSize = 12.sp)
                        }
                    }
                    
                    if (timeShift > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.resetTimeShift() },
                            modifier = Modifier.fillMaxWidth().testTag("reset_time_machine_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Restaurar Tempo Real", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item(key = "srs_reset_progress") {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("reset_srs_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Limpar Progresso",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Limpar Dados e Reiniciar SRS",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Apaga o histórico de todas as revisões manuais e redefine o agendamento de todos os cartões de palavras para novos (para recomeçar os estudos do zero).",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                    )
                    
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { viewModel.resetAllSrs() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("reset_all_srs_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Zerar Fatores e Agendamento", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item(key = "footer_settings") {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Idiomas SRS • Repetição Espaçada & IA Gratuita",
                textAlign = TextAlign.Center,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, fontSize = 13.sp, color = Color.Gray)
        }
    }
}

// ==========================================
// ABA 2: ESCRITA CRIATIVA (SEPARADA E FILTRADA POR IDIOMA)
// ==========================================
@Composable
fun CreativeWritingTab(viewModel: MainViewModel) {
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val cardsByLanguage by viewModel.cardsByLanguage.collectAsStateWithLifecycle()
    val activeWord by viewModel.creativeWritingWord.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()
    var filterQuery by remember(selectedLanguage) { mutableStateOf("") }

    LaunchedEffect(selectedLanguage, activeWord?.id) {
        if (activeWord != null && !activeWord!!.origin.equals(selectedLanguage, ignoreCase = true)) {
            viewModel.selectCreativeWritingWord(null)
        }
    }

    val filteredWords = remember(cardsByLanguage, filterQuery) {
        if (filterQuery.isBlank()) cardsByLanguage
        else cardsByLanguage.filter {
            it.word.contains(filterQuery, ignoreCase = true) ||
            it.translation.contains(filterQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 80.dp)
    ) {
        if (!hasOpenRouterKey) {
            item(key = "writing_key_banner") {
                OpenRouterMissingKeyBanner(onConfigureClick = { viewModel.openApiKeyDialog() })
            }
        }

        item(key = "writing_tab_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Escrita Criativa ($selectedLanguage)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Monte frases reais usando apenas palavras de $selectedLanguage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                    )
                }
                if (cardsByLanguage.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { viewModel.selectCreativeWritingWord(cardsByLanguage.random()) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("creative_random_word_btn")
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Sortear palavra", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sortear", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (cardsByLanguage.isNotEmpty()) {
            item(key = "writing_word_search") {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Filtrar palavra em $selectedLanguage...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Filtrar") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        item(key = "creative_writing_module") {
            CreativeWritingModule(
                viewModel = viewModel,
                targetWordCard = null,
                allCards = filteredWords
            )
        }
    }
}

@Composable
fun ChallengeCompletedSection(
    summary: SessionCompletionSummary,
    currentProgress: LanguageProgress?,
    srsForecast: List<Pair<String, Int>>,
    onStartNext: () -> Unit,
    onViewProgress: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 80.dp)
    ) {
        item(key = "challenge_completed_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("challenge_completed_card"),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MilitaryTech,
                            contentDescription = "Sequência concluída",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Text(
                        text = "Sequência Concluída!",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Você completou ${summary.totalAnswered} cartões em ${summary.language}. Suas estatísticas foram atualizadas!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${summary.correctCount}", fontWeight = FontWeight.Black, fontSize = 22.sp, color = SuccessGreen)
                            Text("Acertos", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${summary.wrongCount}", fontWeight = FontWeight.Black, fontSize = 22.sp, color = FailRed)
                            Text("Revisar", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${summary.accuracyPercent}%", fontWeight = FontWeight.Black, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
                            Text("Precisão", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Button(
                        onClick = onStartNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_next_sequence_btn"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Iniciar Próxima Sequência", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onViewProgress,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver Progresso Completo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item(key = "completed_updated_dashboard") {
            DeckPerformanceDashboard(
                languageProgress = currentProgress,
                forecast = srsForecast
            )
        }
    }
}

@Composable
fun OpenRouterMissingKeyBanner(onConfigureClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.VpnKey,
                contentDescription = "Chave IA",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ative os recursos de IA gratuita",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = "Cole sua chave gratuita do OpenRouter para gerar textos, traduções e voz neural.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }
            TextButton(onClick = onConfigureClick) {
                Text("Configurar", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun OpenRouterKeyDialog(
    currentKey: String,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var keyInput by remember(currentKey) { mutableStateOf(currentKey) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Configurar OpenRouter (IA Gratuita)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "O app usa apenas modelos gratuitos (:free). Cole sua chave do OpenRouter (ex: sk-or-v1-...) para salvar localmente neste dispositivo.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Chave OpenRouter") },
                    placeholder = { Text("sk-or-v1-...") },
                    modifier = Modifier.fillMaxWidth().testTag("openrouter_key_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentKey.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onClear()
                                onDismiss()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Remover")
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = { onSave(keyInput) },
                        enabled = keyInput.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("save_openrouter_key_btn")
                    ) {
                        Text("Salvar")
                    }
                }
            }
        }
    }
}

// ==========================================
// MÓDULO DE ESCRITA CRIATIVA (REDAÇÃO IA)
// ==========================================
@Composable
fun CreativeWritingModule(
    viewModel: MainViewModel,
    targetWordCard: WordCard? = null,
    allCards: List<WordCard> = emptyList()
) {
    val activeWord by viewModel.creativeWritingWord.collectAsStateWithLifecycle()
    val sentence by viewModel.creativeWritingSentence.collectAsStateWithLifecycle()
    val isEvaluating by viewModel.isEvaluatingCreativeWriting.collectAsStateWithLifecycle()
    val feedback by viewModel.creativeWritingFeedback.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()

    LaunchedEffect(targetWordCard) {
        if (targetWordCard != null) {
            viewModel.selectCreativeWritingWord(targetWordCard)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.BorderColor, "Escrita Criativa", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Módulo de Escrita Criativa",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Escreva uma frase usando a palavra de estudo para receber feedbacks inteligentes.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )

            if (targetWordCard == null && activeWord == null) {
                if (allCards.isNotEmpty()) {
                    Text("Escolha uma palavra para praticar:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(allCards, key = { it.id }) { card ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable { viewModel.selectCreativeWritingWord(card) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "${card.word} (${card.translation})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Nenhuma palavra encontrada neste filtro/idioma.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val currentWord = activeWord ?: targetWordCard
                if (currentWord != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Palavra Alvo (${currentWord.origin}): ${currentWord.word}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tradução: ${currentWord.translation}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (targetWordCard == null) {
                            IconButton(onClick = { viewModel.selectCreativeWritingWord(null) }) {
                                Icon(Icons.Default.Close, "Trocar palavra", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    TextField(
                        value = sentence,
                        onValueChange = { viewModel.updateCreativeWritingSentence(it) },
                        placeholder = { Text("Escreva uma frase com '${currentWord.word}'...") },
                        modifier = Modifier.fillMaxWidth().testTag("creative_writing_input"),
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { viewModel.submitCreativeWriting() },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_creative_writing_button"),
                        enabled = sentence.isNotBlank() && !isEvaluating,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isEvaluating) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Icon(Icons.Default.Check, "Submeter")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (hasOpenRouterKey) "Pedir Feedback para IA" else "Verificar Frase",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (feedback != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, "IA Feedback", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = if (hasOpenRouterKey) "Feedback do Tutor IA:" else "Análise da Frase:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = feedback ?: "",
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!hasOpenRouterKey) {
                                    TextButton(
                                        onClick = { viewModel.openApiKeyDialog() },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Configurar Chave OpenRouter Gratuita", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Selecione um termo para treinar a redação.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
