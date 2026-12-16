package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.WordCard
import com.example.ui.viewmodel.MainViewModel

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
