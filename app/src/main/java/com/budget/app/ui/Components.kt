@file:OptIn(ExperimentalLayoutApi::class)

package com.budget.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.budget.app.data.SavingEntity
import com.budget.app.data.TransactionEntity
import com.budget.app.domain.formatMoney
import com.budget.app.domain.parseKopecks
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Кольори картки категорії: фон, текст, акцент для значка. */
data class CatColors(val container: Color, val content: Color, val accent: Color, val onAccent: Color)

@Composable
fun catColors(c: CategoryUi?, index: Int): CatColors {
    val cs = MaterialTheme.colorScheme
    if (c == null) return CatColors(cs.errorContainer, cs.onErrorContainer, cs.error, cs.onError)
    if (c.isSavings) return CatColors(cs.surfaceContainerHighest, cs.onSurface, cs.primary, cs.onPrimary)
    return when (index % 3) {
        0 -> CatColors(cs.secondaryContainer, cs.onSecondaryContainer, cs.secondary, cs.onSecondary)
        1 -> CatColors(cs.tertiaryContainer, cs.onTertiaryContainer, cs.tertiary, cs.onTertiary)
        else -> CatColors(cs.primaryContainer, cs.onPrimaryContainer, cs.primary, cs.onPrimary)
    }
}

fun categoryIconByName(rawName: String?): ImageVector {
    val name = rawName?.trim()?.lowercase().orEmpty()
    return when {
        name.isEmpty() -> Icons.Outlined.Info
        name.contains("відкласт") || name.contains("saving") -> Icons.Outlined.Savings
        name.contains("проїзд") || name.contains("transport") -> Icons.Outlined.DirectionsBus
        name.contains("їжа") || name.contains("food") -> Icons.Outlined.ShoppingCart
        name.contains("кредит") || name.contains("loan") -> Icons.Outlined.CreditCard
        name.contains("відпочин") || name.contains("leisure") -> Icons.Outlined.Weekend
        name.contains("покуп") || name.contains("shopping") -> Icons.Outlined.ShoppingBag
        name.contains("кафе") || name.contains("cafe") -> Icons.Outlined.LocalCafe
        name.contains("здоров") || name.contains("health") -> Icons.Outlined.MedicalServices
        name.contains("одяг") || name.contains("cloth") -> Icons.Outlined.Checkroom
        name.contains("комунал") || name.contains("utilit") -> Icons.AutoMirrored.Outlined.ReceiptLong
        else -> Icons.Outlined.Category
    }
}

fun categoryIcon(c: CategoryUi?): ImageVector = when {
    c == null -> Icons.Outlined.Info
    c.isSavings -> Icons.Outlined.Savings
    else -> categoryIconByName(c.name)
}

@Composable
fun IconBadge(icon: ImageVector, container: Color, content: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.55f))
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

fun formatMonthYear(ym: YearMonth, locale: Locale): String =
    ym.atDay(1)
        .format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        .replaceFirstChar { it.uppercase(locale) }

fun formatShortMonth(ym: YearMonth, locale: Locale): String =
    ym.atDay(1)
        .format(DateTimeFormatter.ofPattern("LLL", locale))
        .replaceFirstChar { it.uppercase(locale) }
        .trimEnd('.')

fun formatWhen(ts: Long, s: AppStrings): String {
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(ts).atZone(zone)
    val today = LocalDate.now(zone)
    val time = dt.format(timeFormat)
    return when (dt.toLocalDate()) {
        today -> s.todayAt(time)
        today.minusDays(1) -> s.yesterdayAt(time)
        else -> dt.format(DateTimeFormatter.ofPattern("d MMM, HH:mm", s.locale))
    }
}

fun hasNotificationAccess(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

@Composable
fun rememberNotificationAccess(): State<Boolean> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(hasNotificationAccess(context)) }
    LifecycleResumeEffect(Unit) {
        state.value = hasNotificationAccess(context)
        onPauseOrDispose { }
    }
    return state
}

private fun editableAmount(kopecks: Long): String = when {
    kopecks <= 0L -> ""
    kopecks % 100L == 0L -> (kopecks / 100L).toString()
    else -> String.format(Locale.US, "%.2f", kopecks / 100.0)
}

/**
 * Лаконічне вікно Material You для задання загального бюджету або ліміту категорії.
 */
@Composable
fun AmountDialog(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Outlined.AccountBalanceWallet,
    initialKopecks: Long = 0,
    presetsKopecks: List<Long> = listOf(1_000_00L, 2_000_00L, 5_000_00L, 10_000_00L),
    hintText: String? = null,
    allowZero: Boolean = true,
    onDeleteCategory: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var text by remember { mutableStateOf(editableAmount(initialKopecks)) }
    val value = parseKopecks(text)
    val canConfirm = value != null && (allowZero || value > 0)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconBadge(icon, cs.primaryContainer, cs.onPrimaryContainer, size = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLowest
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("0", style = MaterialTheme.typography.headlineMedium) },
                        suffix = {
                            Text(
                                "₴",
                                style = MaterialTheme.typography.headlineSmall,
                                color = cs.primary
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetsKopecks.forEach { preset ->
                        FilterChip(
                            selected = value == preset,
                            onClick = { text = editableAmount(preset) },
                            label = { Text(formatMoney(preset)) },
                            shape = RoundedCornerShape(100)
                        )
                    }
                    if (allowZero && initialKopecks > 0) {
                        FilterChip(
                            selected = value == 0L,
                            onClick = { text = "0" },
                            label = { Text(s.resetLimit) },
                            shape = RoundedCornerShape(100)
                        )
                    }
                }

                if (hintText != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.secondaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            hintText,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onDeleteCategory != null) {
                        TextButton(onClick = onDeleteCategory) {
                            Text(s.delete, color = cs.error)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { value?.let(onConfirm) },
                        enabled = canConfirm,
                        shape = RoundedCornerShape(100)
                    ) { Text(s.save) }
                }
            }
        }
    }
}

/**
 * Вікно додавання нової категорії з готовими варіантами (Відпочинок, Покупки та ін.).
 */
@Composable
fun AddCategoryDialog(
    existingCategories: List<CategoryUi>,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val existingNames = remember(existingCategories, s.language) {
        existingCategories.flatMap { c ->
            listOf(
                c.name.trim().lowercase(),
                localizedCategoryName(c.name, s.language).trim().lowercase()
            )
        }.toSet()
    }
    val availablePresets = remember(s.categoryPresets, existingNames) {
        s.categoryPresets.filter { it.lowercase() !in existingNames }
    }

    var name by remember { mutableStateOf("") }
    var limitText by remember { mutableStateOf("") }
    val limitValue = if (limitText.isBlank()) 0L else parseKopecks(limitText)
    val trimmed = name.trim()
    val validName = trimmed.isNotEmpty() && trimmed.lowercase() !in existingNames
    val valid = validName && limitValue != null

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconBadge(
                        categoryIconByName(name.ifBlank { null }),
                        cs.secondaryContainer,
                        cs.onSecondaryContainer,
                        size = 44.dp
                    )
                    Column(Modifier.weight(1f)) {
                        Text(s.addCategoryTitle, style = MaterialTheme.typography.titleLarge)
                        Text(
                            s.addCategorySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                if (availablePresets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            s.presetCategoriesLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availablePresets.forEach { preset ->
                                FilterChip(
                                    selected = name.equals(preset, ignoreCase = true),
                                    onClick = { name = preset },
                                    leadingIcon = {
                                        Icon(
                                            categoryIconByName(preset),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    label = { Text(preset) },
                                    shape = RoundedCornerShape(100)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.categoryNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text(s.categoryLimitOptionalLabel) },
                    suffix = { Text("₴", color = cs.primary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1_000_00L, 2_000_00L, 3_000_00L, 5_000_00L).forEach { preset ->
                        SuggestionChip(
                            onClick = { limitText = editableAmount(preset) },
                            label = { Text(formatMoney(preset)) },
                            shape = RoundedCornerShape(100)
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { if (valid && limitValue != null) onConfirm(trimmed, limitValue) },
                        enabled = valid,
                        shape = RoundedCornerShape(100)
                    ) { Text(s.createCategory) }
                }
            }
        }
    }
}

@Composable
fun AddExpenseDialog(
    categories: List<CategoryUi>,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, Long?) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var amount by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf(categories.firstOrNull()?.id) }
    val value = parseKopecks(amount)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.newExpenseTitle, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(s.amountLabel) },
                    suffix = { Text("₴", color = cs.primary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text(s.whatForLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { c ->
                        FilterChip(
                            selected = categoryId == c.id,
                            onClick = { categoryId = c.id },
                            label = { Text(localizedCategoryName(c.name, s.language)) },
                            shape = RoundedCornerShape(100)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { value?.let { onConfirm(it, merchant.ifBlank { s.manualExpenseFallback }, categoryId) } },
                        enabled = value != null && value > 0,
                        shape = RoundedCornerShape(100)
                    ) { Text(s.add) }
                }
            }
        }
    }
}

@Composable
fun TransactionDialog(
    tx: TransactionEntity,
    categories: List<CategoryUi>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(tx.merchant, style = MaterialTheme.typography.titleLarge)
                Text(
                    "−${formatMoney(tx.amountKopecks)} · ${formatWhen(tx.timestamp, s)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                Text(s.categoryLearnHint, style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { c ->
                        FilterChip(
                            selected = tx.categoryId == c.id,
                            onClick = { onPick(c.id) },
                            label = { Text(localizedCategoryName(c.name, s.language)) },
                            shape = RoundedCornerShape(100)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDelete) { Text(s.delete, color = cs.error) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = onDismiss, shape = RoundedCornerShape(100)) { Text(s.close) }
                }
            }
        }
    }
}

@Composable
fun SavingsDialog(
    title: String,
    manualSavedKopecks: Long,
    autoRemainderKopecks: Long,
    autoSaveRemainder: Boolean,
    entries: List<SavingEntity>,
    onToggleAutoSave: (Boolean) -> Unit,
    onAddSaving: (Long, String) -> Unit,
    onDeleteSaving: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val value = parseKopecks(amount)
    val cs = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconBadge(Icons.Outlined.Savings, cs.primaryContainer, cs.onPrimaryContainer, size = 42.dp)
                    Text(title, style = MaterialTheme.typography.titleLarge)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            s.savingsTotal(formatMoney(manualSavedKopecks + autoRemainderKopecks)),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            if (autoSaveRemainder) {
                                s.savingsBreakdownAuto(
                                    formatMoney(manualSavedKopecks),
                                    formatMoney(autoRemainderKopecks)
                                )
                            } else {
                                s.savingsBreakdownManual(formatMoney(manualSavedKopecks))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(s.autoSaveRemainderTitle, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            s.autoSaveRemainderShort,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoSaveRemainder, onCheckedChange = onToggleAutoSave)
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(s.enterAmountLabel) },
                    suffix = { Text("₴", color = cs.primary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(s.noteOptionalLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        value?.let {
                            onAddSaving(it, note)
                            amount = ""
                            note = ""
                        }
                    },
                    enabled = value != null && value > 0,
                    shape = RoundedCornerShape(100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.addToSavingsBtn)
                }

                if (entries.isNotEmpty()) {
                    Text(
                        s.savingsEntriesTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        entries.forEach { entry ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        entry.note.ifBlank { s.manualEntryDefault },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        formatWhen(entry.timestamp, s),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "+${formatMoney(entry.amountKopecks)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.primary
                                )
                                IconButton(
                                    onClick = { onDeleteSaving(entry.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = s.delete,
                                        modifier = Modifier.size(18.dp),
                                        tint = cs.error
                                    )
                                }
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
            }
        }
    }
}
