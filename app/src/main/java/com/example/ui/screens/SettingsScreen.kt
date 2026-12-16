package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.SrsHelpDialog
import com.example.ui.viewmodel.MainViewModel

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

        item(key = "openrouter_key_config") {
            val hasUserOpenRouterKey by viewModel.hasUserOpenRouterKey.collectAsStateWithLifecycle()
            val hasBuildConfigOpenRouterKey by viewModel.hasBuildConfigOpenRouterKey.collectAsStateWithLifecycle()
            val savedOpenRouterKey by viewModel.savedOpenRouterKey.collectAsStateWithLifecycle()
            val isTestingApiKey by viewModel.isTestingApiKey.collectAsStateWithLifecycle()
            val apiKeyTestResultMessage by viewModel.apiKeyTestResultMessage.collectAsStateWithLifecycle()
            val apiKeyTestIsSuccess by viewModel.apiKeyTestIsSuccess.collectAsStateWithLifecycle()
            val hasAnyKey = hasUserOpenRouterKey || hasBuildConfigOpenRouterKey

            Card(
                modifier = Modifier.fillMaxWidth().testTag("settings_openrouter_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        apiKeyTestIsSuccess == false -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        hasAnyKey -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    when {
                        apiKeyTestIsSuccess == true -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        apiKeyTestIsSuccess == false -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        hasAnyKey -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)
                    }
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
                                text = "Chave OpenRouter (IA)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when {
                                    hasUserOpenRouterKey ->
                                        "Chave pessoal: ${com.example.data.security.SecureKeyStoreManager.maskApiKey(savedOpenRouterKey)}"
                                    hasBuildConfigOpenRouterKey ->
                                        "Usando apenas chave embutida (sem chave pessoal salva)"
                                    else ->
                                        "Nenhuma chave configurada neste aparelho"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasAnyKey) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.tertiary
                            )
                            if (hasUserOpenRouterKey && hasBuildConfigOpenRouterKey) {
                                Text(
                                    text = "Chave embutida na compilação também disponível como reserva.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val (badgeLabel, badgeBg, badgeFg, badgeIcon) = when {
                            isTestingApiKey -> Quadruple(
                                "Testando",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                Icons.Default.Sync
                            )
                            apiKeyTestIsSuccess == true -> Quadruple(
                                "Ativa",
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.onPrimary,
                                Icons.Default.CheckCircle
                            )
                            apiKeyTestIsSuccess == false -> Quadruple(
                                "Erro",
                                MaterialTheme.colorScheme.error,
                                MaterialTheme.colorScheme.onError,
                                Icons.Default.ErrorOutline
                            )
                            hasUserOpenRouterKey -> Quadruple(
                                "Salva",
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.onPrimary,
                                Icons.Default.VerifiedUser
                            )
                            hasBuildConfigOpenRouterKey -> Quadruple(
                                "Embutida",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                Icons.Default.Key
                            )
                            else -> Quadruple(
                                "Sem chave",
                                MaterialTheme.colorScheme.tertiaryContainer,
                                MaterialTheme.colorScheme.onTertiaryContainer,
                                Icons.Default.WarningAmber
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeBg,
                            modifier = Modifier.testTag("openrouter_key_status_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = badgeLabel,
                                    tint = badgeFg,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = badgeLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeFg
                                )
                            }
                        }
                    }

                    Text(
                        text = "Modelos gratuitos usados: nvidia/nemotron-3.5-lightning:free, ~z-ai/glm-latest:free, fish-audio/s3-pro:free e fish-audio/transcribe-2-pro:free.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isTestingApiKey) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Testando chave no OpenRouter...",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (!apiKeyTestResultMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when (apiKeyTestIsSuccess) {
                                true -> MaterialTheme.colorScheme.secondaryContainer
                                false -> MaterialTheme.colorScheme.errorContainer
                                null -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                when (apiKeyTestIsSuccess) {
                                    true -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    false -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                    null -> MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("openrouter_key_test_result"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when (apiKeyTestIsSuccess) {
                                        true -> Icons.Default.CheckCircle
                                        false -> Icons.Default.ErrorOutline
                                        null -> Icons.Default.Info
                                    },
                                    contentDescription = null,
                                    tint = when (apiKeyTestIsSuccess) {
                                        true -> MaterialTheme.colorScheme.primary
                                        false -> MaterialTheme.colorScheme.error
                                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = apiKeyTestResultMessage.orEmpty(),
                                    modifier = Modifier.weight(1f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when (apiKeyTestIsSuccess) {
                                        true -> MaterialTheme.colorScheme.onSecondaryContainer
                                        false -> MaterialTheme.colorScheme.onErrorContainer
                                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.openApiKeyDialog() },
                            enabled = !isTestingApiKey,
                            modifier = Modifier.weight(1f).testTag("open_api_key_dialog_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = if (hasUserOpenRouterKey) "Alterar chave" else "Configurar chave",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.testConfiguredOpenRouterKey() },
                            enabled = !isTestingApiKey && hasAnyKey,
                            modifier = Modifier.weight(1f).testTag("test_openrouter_key_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Testar chave",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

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

        item(key = "voice_engine_config") {
            val speechEngine by viewModel.speechRecognitionEngine.collectAsStateWithLifecycle()

            Card(
                modifier = Modifier.fillMaxWidth().testTag("settings_voice_engine_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Reconhecimento de Voz",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reconhecimento de Voz (STT)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (speechEngine == "NATIVE")
                                    "Modo Nativo do Android ativo (100% gratuito, sem créditos)"
                                else
                                    "Modo Automático (OpenRouter com fallback nativo inteligente)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = "Escolha como o microfone deve transcrever sua pronúncia e fala nos exercícios:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.setSpeechRecognitionEngine("AUTO") }
                                .testTag("engine_auto_chip"),
                            color = if (speechEngine == "AUTO") MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.5.dp,
                                if (speechEngine == "AUTO") MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RadioButton(
                                        selected = speechEngine == "AUTO",
                                        onClick = { viewModel.setSpeechRecognitionEngine("AUTO") },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Automático",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "OpenRouter com fallback nativo se der 402 ou sem saldo",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.setSpeechRecognitionEngine("NATIVE") }
                                .testTag("engine_native_chip"),
                            color = if (speechEngine == "NATIVE") MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.5.dp,
                                if (speechEngine == "NATIVE") MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RadioButton(
                                        selected = speechEngine == "NATIVE",
                                        onClick = { viewModel.setSpeechRecognitionEngine("NATIVE") },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Nativo Android",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "100% Gratuito no aparelho. Sem chave, sem créditos e sem erro 402",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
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
            val syncIsSuccess by viewModel.githubSyncIsSuccess.collectAsStateWithLifecycle()
            val lastSyncText by viewModel.lastGitHubSyncTimeText.collectAsStateWithLifecycle()
            val apkUpdate by viewModel.availableApkUpdate.collectAsStateWithLifecycle()
            val settingsContext = LocalContext.current

            var repoInput by remember(savedRepo) { mutableStateOf(savedRepo) }
            var branchInput by remember(savedBranch) { mutableStateOf(savedBranch) }

            val githubCardColor by animateColorAsState(
                targetValue = when {
                    syncIsSuccess == true -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    syncIsSuccess == false -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.30f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                animationSpec = tween(350),
                label = "settings_github_card_color"
            )
            val githubCardBorder by animateColorAsState(
                targetValue = when {
                    syncIsSuccess == true -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    syncIsSuccess == false -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                animationSpec = tween(350),
                label = "settings_github_card_border"
            )

            Card(
                modifier = Modifier.fillMaxWidth().testTag("settings_github_sync_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = githubCardColor),
                border = BorderStroke(if (syncIsSuccess != null) 1.5.dp else 1.dp, githubCardBorder)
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
                            imageVector = when {
                                syncIsSuccess == true -> Icons.Default.CheckCircle
                                syncIsSuccess == false -> Icons.Default.ErrorOutline
                                else -> Icons.Default.CloudSync
                            },
                            contentDescription = "Atualização via GitHub",
                            tint = if (syncIsSuccess == false) MaterialTheme.colorScheme.error
                                   else MaterialTheme.colorScheme.primary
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
                        if (isSyncing || syncIsSuccess != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = when {
                                    isSyncing -> MaterialTheme.colorScheme.primaryContainer
                                    syncIsSuccess == true -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.testTag("settings_github_sync_badge")
                            ) {
                                Text(
                                    text = when {
                                        isSyncing -> "Sincronizando"
                                        syncIsSuccess == true -> "Atualizado"
                                        else -> "Erro"
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isSyncing -> MaterialTheme.colorScheme.onPrimaryContainer
                                        syncIsSuccess == true -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onError
                                    }
                                )
                            }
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

                    AnimatedVisibility(
                        visible = !syncStatus.isNullOrBlank(),
                        enter = expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (syncIsSuccess == false) MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(
                                1.dp,
                                if (syncIsSuccess == false) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("github_sync_status_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (syncIsSuccess == false) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (syncIsSuccess == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = syncStatus ?: "",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (syncIsSuccess == false) MaterialTheme.colorScheme.onErrorContainer
                                            else MaterialTheme.colorScheme.onSecondaryContainer,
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

        item(key = "backup_safety_tip") {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("backup_safety_tip_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Proteção de Dados",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Como atualizar o app sem perder seus dados:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "• Ao baixar uma nova versão (.apk), instale DIRETAMENTE por cima da versão existente (NUNCA desinstale o app).\n• O Android preserva o banco de dados interno intacto.\n• O app agora realiza backup automático completo de todas as cartas e revisões no armazenamento seguro.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            lineHeight = 16.sp
                        )
                    }
                }
            }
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
                        icon = Icons.Default.Restore,
                        title = "Restaurar Backup Automático Local",
                        subtitle = "Recuperar histórico salvo na memória protegida do aparelho",
                        onClick = { viewModel.restoreUserWordsBackup() }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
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
    icon: ImageVector,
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
    isTesting: Boolean = false,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var keyInput by remember { mutableStateOf("") }
    var showKeyText by remember { mutableStateOf(false) }
    val maskedCurrentKey = remember(currentKey) {
        com.example.data.security.SecureKeyStoreManager.maskApiKey(currentKey)
    }

    Dialog(onDismissRequest = { if (!isTesting) onDismiss() }) {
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
                    text = "O app usa apenas modelos gratuitos (:free). Cole sua chave do OpenRouter (ex: sk-or-v1-...) para testar e salvar criptografada neste dispositivo.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (maskedCurrentKey.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = "Chave atual salva: $maskedCurrentKey",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("masked_saved_key_text"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = {
                        keyInput = it
                        if (!errorMessage.isNullOrBlank()) {
                            onClearError()
                        }
                    },
                    enabled = !isTesting,
                    label = { Text("Nova chave OpenRouter") },
                    placeholder = { Text("sk-or-v1-...") },
                    visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKeyText = !showKeyText }) {
                            Icon(
                                imageVector = if (showKeyText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKeyText) "Ocultar chave" else "Mostrar chave"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("openrouter_key_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                if (isTesting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Testando chave...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = errorMessage,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("openrouter_key_dialog_error"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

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
                            enabled = !isTesting,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Remover")
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isTesting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = { onSave(keyInput) },
                        enabled = !isTesting && keyInput.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("save_openrouter_key_btn")
                    ) {
                        Text("Salvar")
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
