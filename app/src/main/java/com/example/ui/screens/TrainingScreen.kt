package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LanguageProgress
import com.example.data.model.WordCard
import com.example.ui.components.*
import com.example.ui.theme.FailRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionCompletionSummary
import com.example.ui.viewmodel.StudyFocusMode
import com.example.ui.viewmodel.VoiceCaptureTarget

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
    val lastVoiceTarget by viewModel.lastVoiceTarget.collectAsStateWithLifecycle()
    val voiceFeedbackSuccess by viewModel.voiceFeedbackSuccess.collectAsStateWithLifecycle()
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
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        val cardState = currentQuizState
        if (cardState == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        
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
                                        fontStyle = FontStyle.Italic,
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

                // --- PRÁTICA DE PRONÚNCIA NO CARTÃO ---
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
                                viewModel.reportVoicePermissionDenied(VoiceCaptureTarget.CARD_PRONUNCIATION)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (voiceError != null && lastVoiceTarget == VoiceCaptureTarget.CARD_PRONUNCIATION) {
                            VoiceErrorInlineCard(
                                error = voiceError!!,
                                hasOpenRouterKey = hasOpenRouterKey,
                                onConfigureKeyClick = { viewModel.openApiKeyDialog() },
                                onUseNativeSpeechClick = {
                                    viewModel.startNativeVoiceRecognition(
                                        target = VoiceCaptureTarget.CARD_PRONUNCIATION,
                                        language = selectedLanguage,
                                        expectedText = currentCard.word
                                    )
                                },
                                onDismiss = { viewModel.clearVoiceError() }
                            )
                        }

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

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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
                                            onPermissionDenied = {
                                                viewModel.reportVoicePermissionDenied(VoiceCaptureTarget.WRITING_ANSWER)
                                            },
                                            compact = true
                                        )
                                    }
                                }

                                if (voiceFeedbackSuccess?.first == VoiceCaptureTarget.WRITING_ANSWER) {
                                    VoiceSuccessInlinePill(message = voiceFeedbackSuccess!!.second)
                                }
                                if (voiceError != null && lastVoiceTarget == VoiceCaptureTarget.WRITING_ANSWER) {
                                    VoiceErrorInlineCard(
                                        error = voiceError!!,
                                        hasOpenRouterKey = hasOpenRouterKey,
                                        onConfigureKeyClick = { viewModel.openApiKeyDialog() },
                                        onUseNativeSpeechClick = {
                                            viewModel.startNativeVoiceRecognition(
                                                target = VoiceCaptureTarget.WRITING_ANSWER,
                                                language = selectedLanguage,
                                                expectedText = currentCard.word
                                            )
                                        },
                                        onDismiss = { viewModel.clearVoiceError() }
                                    )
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

                                if (localCorrect != null) {
                                    if (localCorrect == true) {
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
                                                    onPermissionDenied = {
                                                        viewModel.reportVoicePermissionDenied(VoiceCaptureTarget.LISTENING_DICTATION)
                                                    },
                                                    compact = true
                                                )
                                            }
                                        }

                                        if (voiceFeedbackSuccess?.first == VoiceCaptureTarget.LISTENING_DICTATION) {
                                            VoiceSuccessInlinePill(message = voiceFeedbackSuccess!!.second)
                                        }
                                        if (voiceError != null && lastVoiceTarget == VoiceCaptureTarget.LISTENING_DICTATION) {
                                            VoiceErrorInlineCard(
                                                error = voiceError!!,
                                                hasOpenRouterKey = hasOpenRouterKey,
                                                onConfigureKeyClick = { viewModel.openApiKeyDialog() },
                                                onUseNativeSpeechClick = {
                                                    viewModel.startNativeVoiceRecognition(
                                                        target = VoiceCaptureTarget.LISTENING_DICTATION,
                                                        language = selectedLanguage,
                                                        expectedText = currentCard.word
                                                    )
                                                },
                                                onDismiss = { viewModel.clearVoiceError() }
                                            )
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
        }
    }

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
