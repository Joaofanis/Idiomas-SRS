package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.api.GeneratedDialogue
import com.example.data.audio.AudioPlaybackState
import com.example.ui.theme.FailRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.PronunciationResult
import com.example.ui.viewmodel.VoiceCaptureTarget
import com.example.ui.viewmodel.VoiceConversationTurn

@Composable
fun rememberMicPermissionRunner(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onPermissionGranted() else onPermissionDenied()
    }
    return remember(context, launcher, onPermissionGranted, onPermissionDenied) {
        {
            val status = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            if (status == PackageManager.PERMISSION_GRANTED) {
                onPermissionGranted()
            } else {
                launcher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}

@Composable
fun NeuralSpeakerButton(
    audioKey: String,
    playbackState: AudioPlaybackState,
    onSpeak: () -> Unit,
    onStop: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.primary,
    contentDescription: String = "Ouvir voz neural",
    modifier: Modifier = Modifier
) {
    val isLoading = playbackState is AudioPlaybackState.Loading && playbackState.key == audioKey
    val isPlaying = playbackState is AudioPlaybackState.Playing && playbackState.key == audioKey

    IconButton(
        onClick = {
            if (isPlaying || isLoading) onStop() else onSpeak()
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("speaker_btn_$audioKey")
    ) {
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = tint
            )
            isPlaying -> Icon(
                imageVector = Icons.Default.StopCircle,
                contentDescription = "Parar áudio",
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            else -> Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun MicCaptureButton(
    target: VoiceCaptureTarget,
    activeTarget: VoiceCaptureTarget?,
    isRecording: Boolean,
    recordingSeconds: Int,
    isTranscribing: Boolean,
    idleLabel: String,
    onStartCapture: () -> Unit,
    onStopCapture: () -> Unit,
    onPermissionDenied: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    transcribingTarget: VoiceCaptureTarget? = null
) {
    val isThisRecording = isRecording && activeTarget == target
    val isThisTranscribing = isTranscribing && (transcribingTarget == null || transcribingTarget == target)
    val isOtherBusy = (isRecording && activeTarget != target) || isTranscribing

    val requestMicAndStart = rememberMicPermissionRunner(
        onPermissionGranted = onStartCapture,
        onPermissionDenied = onPermissionDenied
    )

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_scale"
    )

    if (compact) {
        FilledTonalIconButton(
            onClick = {
                if (isThisRecording) onStopCapture() else requestMicAndStart()
            },
            enabled = !isOtherBusy,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (isThisRecording) FailRed else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (isThisRecording) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = modifier
                .size(48.dp)
                .scale(if (isThisRecording) pulseScale else 1f)
                .testTag("mic_compact_${target.name.lowercase()}")
        ) {
            when {
                isThisTranscribing -> CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                isThisRecording -> Icon(Icons.Default.Stop, contentDescription = "Parar gravação")
                else -> Icon(Icons.Default.Mic, contentDescription = idleLabel)
            }
        }
    } else {
        Button(
            onClick = {
                if (isThisRecording) onStopCapture() else requestMicAndStart()
            },
            enabled = !isOtherBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isThisRecording) FailRed else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (isThisRecording) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = modifier
                .height(48.dp)
                .scale(if (isThisRecording) pulseScale else 1f)
                .testTag("mic_btn_${target.name.lowercase()}")
        ) {
            if (isThisTranscribing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Transcrevendo...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            } else if (isThisRecording) {
                Icon(Icons.Default.Stop, contentDescription = "Parar gravação", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Parar e Avaliar (${recordingSeconds}s)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            } else {
                Icon(Icons.Default.Mic, contentDescription = idleLabel, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(idleLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun VoiceErrorInlineCard(
    error: String,
    hasOpenRouterKey: Boolean,
    onConfigureKeyClick: (() -> Unit)? = null,
    onUseNativeSpeechClick: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_inline_error_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Aviso de voz",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar aviso",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (onUseNativeSpeechClick != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onUseNativeSpeechClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp).testTag("use_native_speech_btn")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Falar com Voz Nativa do Android (Custo Zero)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            if (!hasOpenRouterKey && onConfigureKeyClick != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onConfigureKeyClick()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("voice_inline_config_key_btn")
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Configurar Chave OpenRouter", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun VoiceSuccessInlinePill(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_inline_success_pill"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = "Voz reconhecida",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun PronunciationFeedbackCard(
    result: PronunciationResult,
    onRetry: () -> Unit,
    onRegisterSrs: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = if (result.isPassed) SuccessGreen else FailRed
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pronunciation_feedback_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.09f)),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = if (result.isPassed) Icons.Default.CheckCircle else Icons.Default.GraphicEq,
                        contentDescription = "Resultado de pronúncia",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (result.isPassed) "Boa Pronúncia!" else "Continue Praticando",
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        fontSize = 14.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .background(accentColor, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${result.similarityPercent}%",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }

            Text(
                text = "IA transcreveu: \"${result.spokenText}\"",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = result.feedback,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pronunciation_retry_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Repetir", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (onRegisterSrs != null) {
                    Button(
                        onClick = onRegisterSrs,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pronunciation_save_srs_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                    ) {
                        Text("Registrar SRS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DialogueReadingCard(
    dialogue: GeneratedDialogue,
    playbackState: AudioPlaybackState,
    activeTurnIndex: Int?,
    selectedSegment: String?,
    onPlayFull: () -> Unit,
    onStopFull: () -> Unit,
    onPlayTurn: (Int, String, String) -> Unit,
    onSelectTurn: (String) -> Unit
) {
    val isPlayingSequence = activeTurnIndex != null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dialogue_reading_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dialogue.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = dialogue.scenario,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                FilledTonalButton(
                    onClick = { if (isPlayingSequence) onStopFull() else onPlayFull() },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("play_full_dialogue_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (isPlayingSequence) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = "Ouvir diálogo completo",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPlayingSequence) "Parar" else "Ouvir Tudo",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            var showTranslations by remember(dialogue) { mutableStateOf(false) }

            dialogue.turns.forEachIndexed { index, turn ->
                val isVoiceA = turn.voiceRole.equals("voice_a", ignoreCase = true)
                val isHighlighted = activeTurnIndex == index || selectedSegment == turn.text
                val bubbleBg = when {
                    isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    isVoiceA -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                }

                Surface(
                    onClick = { onSelectTurn(turn.text) },
                    shape = RoundedCornerShape(16.dp),
                    color = bubbleBg,
                    border = if (isHighlighted) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialogue_turn_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = turn.speaker,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = turn.text,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            AnimatedVisibility(visible = showTranslations) {
                                Text(
                                    text = turn.translation,
                                    fontSize = 12.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }

                        NeuralSpeakerButton(
                            audioKey = "dialogue_turn_$index",
                            playbackState = playbackState,
                            onSpeak = { onPlayTurn(index, turn.text, turn.voiceRole) },
                            onStop = onStopFull,
                            contentDescription = "Ouvir fala de ${turn.speaker}"
                        )
                    }
                }
            }

            TextButton(
                onClick = { showTranslations = !showTranslations },
                modifier = Modifier
                    .align(Alignment.End)
                    .height(48.dp)
                    .testTag("toggle_dialogue_translation_btn")
            ) {
                Icon(
                    imageVector = if (showTranslations) Icons.Default.VisibilityOff else Icons.Default.Translate,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (showTranslations) "Ocultar Traduções" else "Mostrar Traduções",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun VoiceConversationPanel(
    selectedLanguage: String,
    messages: List<VoiceConversationTurn>,
    playbackState: AudioPlaybackState,
    activeRecordingTarget: VoiceCaptureTarget?,
    isRecording: Boolean,
    recordingSeconds: Int,
    isTranscribing: Boolean,
    isProcessingReply: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSpeakTutorReply: (String, String) -> Unit,
    onStopPlayback: () -> Unit,
    onClearConversation: () -> Unit,
    onPermissionDenied: () -> Unit,
    transcribingTarget: VoiceCaptureTarget? = null,
    voiceError: String? = null,
    lastVoiceTarget: VoiceCaptureTarget? = null,
    hasOpenRouterKey: Boolean = true,
    onConfigureKeyClick: (() -> Unit)? = null,
    onUseNativeSpeechClick: (() -> Unit)? = null,
    onDismissVoiceError: () -> Unit = {}
) {
    var isExpanded by remember { mutableStateOf(false) }
    val showConversationError = voiceError != null &&
        (lastVoiceTarget == null || lastVoiceTarget == VoiceCaptureTarget.VOICE_CONVERSATION)
    val isConversationRecording = isRecording && activeRecordingTarget == VoiceCaptureTarget.VOICE_CONVERSATION
    val isConversationTranscribing = isTranscribing &&
        (transcribingTarget == null || transcribingTarget == VoiceCaptureTarget.VOICE_CONVERSATION)

    LaunchedEffect(isConversationRecording, isConversationTranscribing, isProcessingReply, showConversationError) {
        if (isConversationRecording || isConversationTranscribing || isProcessingReply || showConversationError) {
            isExpanded = true
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_conversation_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "Conversa por Voz",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Conversa por Voz com Tutor IA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Fale em $selectedLanguage, receba correção e resposta falada",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }

                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_voice_conversation_btn")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Recolher conversa" else "Expandir conversa"
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (messages.isEmpty()) {
                        Text(
                            text = "Toque no botão abaixo e diga uma frase ou comente o texto em $selectedLanguage. A IA transcreve sua voz, corrige por escrito e responde falando.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            textAlign = TextAlign.Start
                        )
                    } else {
                        messages.forEachIndexed { idx, turn ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (turn.isUser) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (turn.isUser) "Você falou" else "Tutor IA",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (!turn.isUser) {
                                            NeuralSpeakerButton(
                                                audioKey = "conv_${idx + 1}",
                                                playbackState = playbackState,
                                                onSpeak = { onSpeakTutorReply("conv_${idx + 1}", turn.text) },
                                                onStop = onStopPlayback,
                                                contentDescription = "Ouvir resposta do tutor"
                                            )
                                        }
                                    }

                                    if (!turn.correction.isNullOrBlank()) {
                                        Text(
                                            text = "Dica: ${turn.correction}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Text(
                                        text = turn.text,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    if (!turn.translation.isNullOrBlank()) {
                                        Text(
                                            text = turn.translation,
                                            fontSize = 12.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isConversationTranscribing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Escutando e transcrevendo sua fala...", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    } else if (isProcessingReply) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Tutor preparando resposta...", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    if (showConversationError && voiceError != null) {
                        VoiceErrorInlineCard(
                            error = voiceError,
                            hasOpenRouterKey = hasOpenRouterKey,
                            onConfigureKeyClick = onConfigureKeyClick,
                            onUseNativeSpeechClick = onUseNativeSpeechClick,
                            onDismiss = onDismissVoiceError
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MicCaptureButton(
                            target = VoiceCaptureTarget.VOICE_CONVERSATION,
                            activeTarget = activeRecordingTarget,
                            isRecording = isRecording,
                            recordingSeconds = recordingSeconds,
                            isTranscribing = isTranscribing,
                            idleLabel = "Falar em $selectedLanguage",
                            onStartCapture = onStartRecording,
                            onStopCapture = onStopRecording,
                            onPermissionDenied = onPermissionDenied,
                            transcribingTarget = transcribingTarget,
                            modifier = Modifier.weight(1f)
                        )
                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearConversation,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_voice_conversation_btn")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Limpar conversa")
                            }
                        }
                    }
                }
            }
        }
    }
}
