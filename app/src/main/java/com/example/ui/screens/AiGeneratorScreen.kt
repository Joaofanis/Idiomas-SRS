package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.FailRed
import com.example.ui.viewmodel.MainViewModel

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
