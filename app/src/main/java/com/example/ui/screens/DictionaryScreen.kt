package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AudioPlaybackState
import com.example.data.model.WordCard
import com.example.ui.components.NeuralSpeakerButton
import com.example.ui.components.WordExampleContextCard
import com.example.ui.theme.InfoLight
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.MainViewModel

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
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("add_new_word_inline_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nova", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        OutlinedTextField(
            value = localSearchQuery,
            onValueChange = { localSearchQuery = it },
            placeholder = { Text("Pesquisar palavra ou tradução...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Buscar") },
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
                .testTag("dictionary_search_input"),
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        if (categoryList.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryFilter == "Todas",
                        onClick = { viewModel.updateDictionaryCategory("Todas") },
                        label = { Text("Todas (${stats.first})") }
                    )
                }
                items(categoryList) { category ->
                    FilterChip(
                        selected = selectedCategoryFilter == category,
                        onClick = { viewModel.updateDictionaryCategory(category) },
                        label = { Text(category) }
                    )
                }
            }
        }

        if (exampleErrorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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
            }
        }

        if (filteredCards.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (localSearchQuery.isNotEmpty()) "Nenhuma palavra encontrada para '$localSearchQuery'"
                               else "Nenhuma palavra cadastrada neste idioma",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 70.dp)
            ) {
                items(filteredCards, key = { it.id }) { card ->
                    DictionaryCardItem(
                        card = card,
                        playbackState = audioPlaybackState,
                        isGeneratingExample = generatingExampleCardId == card.id,
                        onSpeak = {
                            viewModel.speakText("dict_${card.id}", card.word, card.origin)
                        },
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

    if (showAddDialog) {
        WordFormDialog(
            title = "Cadastrar Palavra",
            confirmLabel = "Adicionar",
            initialWord = "",
            initialTranslation = "",
            initialPronunciation = "",
            initialCategory = "Geral",
            initialOrigin = selectedLanguage,
            initialContext = "",
            onDismiss = { showAddDialog = false },
            onConfirm = { w, t, p, c, o, ctx ->
                viewModel.insertManualWord(w, t, p, c, o, ctx)
                showAddDialog = false
            }
        )
    }

    editingCard?.let { cardToEdit ->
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
