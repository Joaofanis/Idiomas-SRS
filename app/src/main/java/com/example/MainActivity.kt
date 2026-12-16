package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.database.AppDatabase
import com.example.data.model.LanguageProgress
import com.example.data.repository.WordRepository
import com.example.ui.viewmodel.VoiceCaptureTarget
import com.example.ui.components.GitHubApkUpdateBanner
import com.example.ui.components.GitHubUpdateSuccessEffectBanner
import com.example.ui.components.VoiceErrorInlineCard
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.MainViewModelFactory
import com.example.ui.viewmodel.StreakStats

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(applicationContext, lifecycleScope)
        val repository = WordRepository(database.wordCardDao())
        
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
    val isTestingApiKey by viewModel.isTestingApiKey.collectAsStateWithLifecycle()
    val apiKeyDialogError by viewModel.apiKeyDialogError.collectAsStateWithLifecycle()
    val apiKeyFeedbackBanner by viewModel.apiKeyFeedbackBanner.collectAsStateWithLifecycle()
    val githubUpdateSuccessEvent by viewModel.githubUpdateSuccessEvent.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsStateWithLifecycle()
    val availableApkUpdate by viewModel.availableApkUpdate.collectAsStateWithLifecycle()
    val voiceErrorMessage by viewModel.voiceErrorMessage.collectAsStateWithLifecycle()
    val hasOpenRouterKey by viewModel.hasOpenRouterKey.collectAsStateWithLifecycle()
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

            GitHubUpdateSuccessEffectBanner(
                event = githubUpdateSuccessEvent,
                onDismiss = { viewModel.dismissGitHubUpdateSuccessEvent() }
            )

            AnimatedVisibility(
                visible = apiKeyFeedbackBanner != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                apiKeyFeedbackBanner?.let { (isSuccess, msg) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("global_api_key_feedback_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSuccess) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isSuccess) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        ),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = if (isSuccess) "Chave válida" else "Aviso sobre chave",
                                tint = if (isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = msg,
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSuccess) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onErrorContainer
                            )
                            IconButton(onClick = { viewModel.dismissApiKeyFeedbackBanner() }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Fechar aviso",
                                    tint = if (isSuccess) MaterialTheme.colorScheme.onSecondaryContainer
                                           else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = voiceErrorMessage != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                voiceErrorMessage?.let { errMsg ->
                    VoiceErrorInlineCard(
                        error = errMsg,
                        hasOpenRouterKey = hasOpenRouterKey,
                        onConfigureKeyClick = { viewModel.openApiKeyDialog() },
                        onUseNativeSpeechClick = {
                            viewModel.startNativeVoiceRecognition(
                                target = viewModel.lastVoiceTarget.value ?: VoiceCaptureTarget.CARD_PRONUNCIATION,
                                language = selectedLanguage
                            )
                        },
                        onDismiss = { viewModel.clearVoiceError() },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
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
            isTesting = isTestingApiKey,
            errorMessage = apiKeyDialogError,
            onClearError = { viewModel.clearApiKeyDialogError() },
            onSave = { viewModel.saveOpenRouterApiKey(it) },
            onClear = { viewModel.clearOpenRouterApiKey() },
            onDismiss = { viewModel.dismissApiKeyDialog() }
        )
    }
}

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
