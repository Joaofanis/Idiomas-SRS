package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LanguageProgress
import com.example.ui.components.DailyGoalStreakCard
import com.example.ui.components.GitHubQuickSyncCard
import com.example.ui.theme.InfoLight
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.StudyFocusMode
import com.example.ui.viewmodel.WordAccuracyItem
import kotlin.math.roundToInt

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
    val githubSyncIsSuccess by viewModel.githubSyncIsSuccess.collectAsStateWithLifecycle()
    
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
                syncIsSuccess = githubSyncIsSuccess,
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

        item {
            val progressList by viewModel.languageProgressList.collectAsStateWithLifecycle()
            LanguageProgressDashboard(progressList = progressList)
        }

        item {
            WordBanksDashboard(viewModel = viewModel, onNavigateToTab = onNavigateToTab)
        }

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
    icon: ImageVector,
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
            
            val maxCount = progressList.maxOfOrNull { maxOf(it.totalCount, it.learnedCount, it.pendingCount) }?.coerceAtLeast(5) ?: 10
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(vertical = 10.dp)
            ) {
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
                                .clickable { selectedLanguageName = if (isSelected) null else item.language }
                                .padding(horizontal = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val learnedHeightFraction = (item.learnedCount.toFloat() / maxCount).coerceIn(0.04f, 1f)
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .fillMaxHeight(learnedHeightFraction)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val pendingHeightFraction = (item.pendingCount.toFloat() / maxCount).coerceIn(0.04f, 1f)
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .fillMaxHeight(pendingHeightFraction)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = item.language,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Aprendidas", fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.width(16.dp))
                Box(modifier = Modifier.size(10.dp).background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(2.dp)))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Revisões Pendentes", fontSize = 11.sp, color = Color.Gray)
            }
            
            val activeItem = progressList.find { it.language == selectedLanguageName }
            if (activeItem != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Métricas Detalhadas (${activeItem.language})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Box(
                                modifier = Modifier
                                    .background(SuccessGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Retenção: ${activeItem.retentionAverage.roundToInt()}%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            TooltipIndicator("Total", "${activeItem.totalCount}", Color.DarkGray)
                            TooltipIndicator("Aprendidas", "${activeItem.learnedCount}", MaterialTheme.colorScheme.primary)
                            TooltipIndicator("Pendentes", "${activeItem.pendingCount}", MaterialTheme.colorScheme.tertiary)
                            TooltipIndicator("Difíceis", "${activeItem.highDifficultyCount}", MaterialTheme.colorScheme.error)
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
        Triple("Espanhol", "🇪🇸", Color(0xFFE53935)),
        Triple("Italiano", "🇮🇹", Color(0xFF43A047))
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
