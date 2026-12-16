package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReadingFormat
import com.example.ui.viewmodel.VoiceCaptureTarget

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
    val lastVoiceTarget by viewModel.lastVoiceTarget.collectAsStateWithLifecycle()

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

                        ReadingContent(
                            text = readingText ?: "",
                            selectedSegment = selectedSegment,
                            onSegmentClick = { viewModel.explainSegment(it) }
                        )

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
                            onPermissionDenied = {
                                viewModel.reportVoicePermissionDenied(VoiceCaptureTarget.SEGMENT_PRONUNCIATION)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (voiceError != null && lastVoiceTarget == VoiceCaptureTarget.SEGMENT_PRONUNCIATION) {
                            VoiceErrorInlineCard(
                                error = voiceError!!,
                                hasOpenRouterKey = hasOpenRouterKey,
                                onConfigureKeyClick = { viewModel.openApiKeyDialog() },
                                onUseNativeSpeechClick = {
                                    viewModel.startNativeVoiceRecognition(
                                        target = VoiceCaptureTarget.SEGMENT_PRONUNCIATION,
                                        language = selectedLanguage,
                                        expectedText = selectedSegment
                                    )
                                },
                                onDismiss = { viewModel.clearVoiceError() }
                            )
                        }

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
                onPermissionDenied = {
                    viewModel.reportVoicePermissionDenied(VoiceCaptureTarget.VOICE_CONVERSATION)
                },
                transcribingTarget = transcribingTarget,
                voiceError = voiceError,
                lastVoiceTarget = lastVoiceTarget,
                hasOpenRouterKey = hasOpenRouterKey,
                onConfigureKeyClick = { viewModel.openApiKeyDialog() },
                onUseNativeSpeechClick = {
                    viewModel.startNativeVoiceRecognition(
                        target = VoiceCaptureTarget.VOICE_CONVERSATION,
                        language = selectedLanguage
                    )
                },
                onDismissVoiceError = { viewModel.clearVoiceError() }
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
