package com.budget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.budget.app.domain.formatMoney
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    stats: StatsState,
    onSelectMonth: (YearMonth) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onAddSaving: (Long, String, YearMonth) -> Unit,
    onDeleteSaving: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val selected = stats.selected
    var showSavingsDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(Modifier.padding(start = 8.dp, top = 16.dp)) {
                Text(
                    s.statsSubtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant
                )
                Text(s.statsTitle, style = MaterialTheme.typography.headlineLarge)
            }
        }

        item {
            MonthSelectorCard(
                selectedMonth = stats.selectedMonth,
                currentMonth = stats.currentMonth,
                onSelect = onSelectMonth
            )
        }

        if (selected != null) {
            item {
                SummaryCardsRow(
                    month = selected,
                    autoSaveRemainder = stats.autoSaveRemainder,
                    onSavingsClick = { showSavingsDialog = true }
                )
            }
        }

        if (stats.chartMonths.isNotEmpty()) {
            item {
                SixMonthChartCard(
                    months = stats.chartMonths,
                    selectedMonth = stats.selectedMonth,
                    onSelectMonth = onSelectMonth
                )
            }
        }

        if (selected != null) {
            item {
                CategoryBreakdownCard(month = selected)
            }
        }

        if (stats.historyMonths.isNotEmpty()) {
            item {
                Text(
                    s.byMonthsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
            items(stats.historyMonths, key = { it.yearMonth.toString() }) { m ->
                MonthHistoryRow(
                    month = m,
                    selected = m.yearMonth == stats.selectedMonth,
                    onClick = { onSelectMonth(m.yearMonth) }
                )
            }
        }
    }

    if (showSavingsDialog && selected != null) {
        SavingsDialog(
            title = "${s.savedCardTitle} · ${formatMonthYear(selected.yearMonth, s.locale)}",
            manualSavedKopecks = selected.manualSavedKopecks,
            autoRemainderKopecks = selected.autoRemainderKopecks,
            autoSaveRemainder = stats.autoSaveRemainder,
            entries = selected.savings,
            onToggleAutoSave = onToggleAutoSave,
            onAddSaving = { amount, note -> onAddSaving(amount, note, selected.yearMonth) },
            onDeleteSaving = onDeleteSaving,
            onDismiss = { showSavingsDialog = false }
        )
    }
}

@Composable
private fun MonthSelectorCard(
    selectedMonth: YearMonth,
    currentMonth: YearMonth,
    onSelect: (YearMonth) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onSelect(selectedMonth.minusMonths(1)) }) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = s.prevMonthDesc)
            }
            Text(
                formatMonthYear(selectedMonth, s.locale),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium)
            )
            IconButton(
                onClick = { onSelect(selectedMonth.plusMonths(1)) },
                enabled = selectedMonth < currentMonth
            ) {
                Icon(Icons.Outlined.ChevronRight, contentDescription = s.nextMonthDesc)
            }
        }
    }
}

@Composable
private fun SummaryCardsRow(
    month: MonthStatUi,
    autoSaveRemainder: Boolean,
    onSavingsClick: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.weight(1f).height(140.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = cs.secondaryContainer,
                contentColor = cs.onSecondaryContainer
            )
        ) {
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                IconBadge(Icons.Outlined.Payments, cs.secondary, cs.onSecondary)
                Column {
                    Text(s.spentCardTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        formatMoney(month.spentKopecks),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        s.txAndIncome(month.txCount, formatMoney(month.incomeKopecks)),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Card(
            onClick = onSavingsClick,
            modifier = Modifier.weight(1f).height(140.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer
            )
        ) {
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                IconBadge(Icons.Outlined.Savings, cs.primary, cs.onPrimary)
                Column {
                    Text(s.savedCardTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        formatMoney(month.totalSavedKopecks),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val caption = when {
                        autoSaveRemainder && month.manualSavedKopecks > 0 && month.autoRemainderKopecks > 0 ->
                            s.savedManualPlusRemainder
                        autoSaveRemainder && month.autoRemainderKopecks > 0 ->
                            s.autoRemainderShort
                        month.manualSavedKopecks > 0 ->
                            s.savedManual
                        else ->
                            s.tapToSave
                    }
                    Text(
                        caption,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SixMonthChartCard(
    months: List<MonthStatUi>,
    selectedMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val maxVal = months.maxOf { maxOf(it.spentKopecks, it.totalSavedKopecks) }.coerceAtLeast(1L)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.sixMonthTrend, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot(s.chartSpentLegend, cs.secondary)
                    LegendDot(s.chartSavedLegend, cs.primary)
                }
            }

            Row(
                Modifier.fillMaxWidth().height(132.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                months.forEach { m ->
                    val isSelected = m.yearMonth == selectedMonth
                    val spentFrac = (m.spentKopecks.toFloat() / maxVal).coerceIn(0f, 1f)
                    val savedFrac = (m.totalSavedKopecks.toFloat() / maxVal).coerceIn(0f, 1f)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) cs.surfaceContainerHighest else cs.surfaceContainer
                            )
                            .clickable { onSelectMonth(m.yearMonth) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Row(
                            Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                Modifier
                                    .width(12.dp)
                                    .fillMaxHeight(if (m.spentKopecks > 0) spentFrac.coerceAtLeast(0.06f) else 0.03f)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        if (m.spentKopecks > 0) cs.secondary
                                        else cs.outlineVariant.copy(alpha = 0.4f)
                                    )
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                Modifier
                                    .width(12.dp)
                                    .fillMaxHeight(if (m.totalSavedKopecks > 0) savedFrac.coerceAtLeast(0.06f) else 0.03f)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        if (m.totalSavedKopecks > 0) cs.primary
                                        else cs.outlineVariant.copy(alpha = 0.4f)
                                    )
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            formatShortMonth(m.yearMonth, s.locale),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) cs.primary else cs.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CategoryBreakdownCard(month: MonthStatUi) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                s.spendingByCategory(formatMonthYear(month.yearMonth, s.locale)),
                style = MaterialTheme.typography.titleMedium
            )

            if (month.categories.isEmpty()) {
                Text(
                    s.noExpensesInMonth,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    month.categories.forEach { stat ->
                        val col = catColors(stat.category, stat.colorIndex)
                        if (stat.share > 0f) {
                            Box(
                                Modifier
                                    .weight(stat.share.coerceAtLeast(0.02f))
                                    .fillMaxHeight()
                                    .background(col.accent)
                            )
                        }
                    }
                }

                month.categories.forEach { stat ->
                    val col = catColors(stat.category, stat.colorIndex)
                    val name = stat.category?.let { localizedCategoryName(it.name, s.language) } ?: s.filterNone
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(categoryIcon(stat.category), col.container, col.content, size = 36.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = buildString {
                                    append(s.opsCount(stat.txCount))
                                    if (stat.limitKopecks > 0) {
                                        append(s.limitInline(formatMoney(stat.limitKopecks)))
                                    }
                                }
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatMoney(stat.spentKopecks),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                                )
                                Text(
                                    "${(stat.share * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { stat.share },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = col.accent,
                            trackColor = cs.surfaceContainerHighest
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthHistoryRow(
    month: MonthStatUi,
    selected: Boolean,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) cs.surfaceContainerHigh else cs.surfaceContainer,
        border = if (selected) BorderStroke(1.5.dp, cs.primary) else null
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    formatMonthYear(month.yearMonth, s.locale),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    s.opsCountTotal(month.txCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "−${formatMoney(month.spentKopecks)}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    s.savedInline(formatMoney(month.totalSavedKopecks)),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.primary
                )
            }
        }
    }
}
