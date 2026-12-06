package com.budget.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.budget.app.data.TransactionEntity
import com.budget.app.domain.formatMoney
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: HomeState,
    onSetBudget: (Long) -> Unit,
    onSetLimit: (CategoryUi, Long) -> Unit,
    onAddCategory: (String, Long) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onAssign: (TransactionEntity, Long) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onAddSaving: (Long, String) -> Unit,
    onDeleteSaving: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    var editBudget by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryUi?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showSavings by remember { mutableStateOf(false) }
    val pickable = state.categories.filter { !it.isSavings }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Header() }
        item { HeroCard(state = state, onClick = { editBudget = true }) }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(s.categoriesSection, style = MaterialTheme.typography.titleMedium)
                    if (state.allocatedLimitsKopecks > 0) {
                        Text(
                            "· ${s.allocatedTotal(formatMoney(state.allocatedLimitsKopecks))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FilledTonalButton(
                    onClick = { showAddCategory = true },
                    shape = RoundedCornerShape(100),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(s.addCategoryBtn, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        items(state.categories.withIndex().toList().chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (index, c) ->
                    CategoryCard(
                        c = c,
                        index = index,
                        state = state,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (c.isSavings) showSavings = true else editing = c
                        }
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (state.uncategorized.isNotEmpty()) {
            item {
                Text(
                    s.uncategorizedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(state.uncategorized.take(5), key = { it.id }) { tx ->
                UncategorizedCard(tx, pickable) { categoryId -> onAssign(tx, categoryId) }
            }
        }
    }

    if (editBudget) {
        AmountDialog(
            title = s.totalBudgetDialogTitle,
            subtitle = s.totalBudgetDialogSubtitle,
            initialKopecks = state.incomeKopecks,
            presetsKopecks = listOf(15_000_00L, 20_000_00L, 24_000_00L, 30_000_00L, 40_000_00L),
            allowZero = true,
            onDismiss = { editBudget = false }
        ) {
            onSetBudget(it)
            editBudget = false
        }
    }

    editing?.let { c ->
        val displayName = localizedCategoryName(c.name, s.language)
        val freeFromBudget = (state.incomeKopecks - state.allocatedLimitsKopecks + c.limitKopecks).coerceAtLeast(0L)
        AmountDialog(
            title = s.categoryLimitDialogTitle(displayName),
            subtitle = s.categoryLimitDialogSubtitle,
            icon = categoryIcon(c),
            initialKopecks = c.limitKopecks,
            presetsKopecks = listOf(500_00L, 1_000_00L, 2_000_00L, 3_000_00L, 5_000_00L, 10_000_00L),
            hintText = if (state.incomeKopecks > 0) s.unallocatedHint(formatMoney(freeFromBudget)) else null,
            allowZero = true,
            onDeleteCategory = {
                onDeleteCategory(c.id)
                editing = null
            },
            onDismiss = { editing = null }
        ) {
            onSetLimit(c, it)
            editing = null
        }
    }

    if (showAddCategory) {
        AddCategoryDialog(
            existingCategories = state.categories,
            onDismiss = { showAddCategory = false }
        ) { name, limit ->
            onAddCategory(name, limit)
            showAddCategory = false
        }
    }

    if (showSavings) {
        SavingsDialog(
            title = s.savingsTitle,
            manualSavedKopecks = state.manualSavedKopecks,
            autoRemainderKopecks = state.autoRemainderKopecks,
            autoSaveRemainder = state.autoSaveRemainder,
            entries = state.currentSavings,
            onToggleAutoSave = onToggleAutoSave,
            onAddSaving = onAddSaving,
            onDeleteSaving = onDeleteSaving,
            onDismiss = { showSavings = false }
        )
    }
}

@Composable
private fun Header() {
    val s = LocalStrings.current
    val context = LocalContext.current
    val access by rememberNotificationAccess()
    val month = remember(s.locale) { formatMonthYear(YearMonth.now(), s.locale) }
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                month,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(s.appTitle, style = MaterialTheme.typography.headlineLarge)
        }
        val cs = MaterialTheme.colorScheme
        Surface(
            onClick = {
                if (!access) {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            shape = RoundedCornerShape(100),
            color = if (access) cs.secondaryContainer else cs.errorContainer,
            contentColor = if (access) cs.onSecondaryContainer else cs.onErrorContainer
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    if (access) s.autoTrackingOn else s.autoTrackingOff,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun HeroCard(state: HomeState, onClick: () -> Unit) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = cs.primary, contentColor = cs.onPrimary)
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.totalBudget, style = MaterialTheme.typography.labelLarge)
                Surface(
                    shape = RoundedCornerShape(100),
                    color = cs.onPrimary.copy(alpha = 0.16f),
                    contentColor = cs.onPrimary
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(s.tapToEdit, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                formatMoney(state.heroLeftKopecks),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                s.spentPrefix(formatMoney(state.heroSpentKopecks)),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onPrimary.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { state.heroProgress },
                modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
                color = cs.onPrimary,
                trackColor = cs.onPrimary.copy(alpha = 0.28f)
            )
        }
    }
}

@Composable
private fun CategoryCard(
    c: CategoryUi,
    index: Int,
    state: HomeState,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    val col = catColors(c, index)

    val amount: String
    val caption: String
    when {
        c.isSavings -> {
            amount = formatMoney(c.limitKopecks)
            caption = when {
                state.autoSaveRemainder && state.manualSavedKopecks > 0 && state.autoRemainderKopecks > 0 ->
                    s.savedManualPlusRemainder
                state.autoSaveRemainder && state.autoRemainderKopecks > 0 ->
                    s.savedAutoRemainder
                state.manualSavedKopecks > 0 ->
                    s.savedManual
                else ->
                    s.tapToSave
            }
        }
        c.limitKopecks > 0 -> {
            amount = formatMoney(c.leftKopecks)
            caption = if (c.overLimit) s.overLimit else s.leftOf(formatMoney(c.limitKopecks))
        }
        else -> {
            amount = formatMoney(c.spentKopecks)
            caption = s.noLimitTap
        }
    }

    Card(
        onClick = onClick,
        modifier = modifier.height(148.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = col.container, contentColor = col.content)
    ) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(categoryIcon(c), col.accent, col.onAccent)
                if (!c.isSavings && c.limitKopecks > 0) {
                    Text(
                        "${(c.progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Column {
                Text(localizedCategoryName(c.name, s.language), style = MaterialTheme.typography.titleSmall)
                Text(
                    amount,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(caption, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!c.isSavings && c.limitKopecks > 0) {
                LinearProgressIndicator(
                    progress = { c.progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = col.content,
                    trackColor = col.content.copy(alpha = 0.18f)
                )
            } else {
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun UncategorizedCard(
    tx: TransactionEntity,
    categories: List<CategoryUi>,
    onPick: (Long) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
        border = BorderStroke(1.dp, cs.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(Icons.Outlined.Info, cs.errorContainer, cs.onErrorContainer)
                Column(Modifier.weight(1f)) {
                    Text(
                        tx.merchant,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${tx.source} · ${s.chooseCategoryHint}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
                Text("−${formatMoney(tx.amountKopecks)}", style = MaterialTheme.typography.titleMedium)
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { c ->
                    AssistChip(
                        onClick = { onPick(c.id) },
                        label = { Text(localizedCategoryName(c.name, s.language)) }
                    )
                }
            }
        }
    }
}
