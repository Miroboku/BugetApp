@file:OptIn(ExperimentalMaterial3Api::class)

package com.budget.app.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budget.app.data.AppLanguage
import com.budget.app.data.RawLogEntity
import com.budget.app.data.ThemeMode
import com.budget.app.data.ThemeSettings
import com.budget.app.domain.formatMoney
import com.budget.app.notifications.NotificationParser
import com.budget.app.ui.theme.Seed
import com.budget.app.ui.theme.Seeds
import com.budget.app.ui.theme.isDarkNow
import com.budget.app.ui.theme.schemeFromHue

@Composable
fun SettingsScreen(
    theme: ThemeSettings,
    onTheme: ((ThemeSettings) -> ThemeSettings) -> Unit,
    incomeKopecks: Long,
    onIncome: (Long) -> Unit,
    autoSaveRemainder: Boolean,
    onAutoSaveRemainder: (Boolean) -> Unit,
    rawLog: List<RawLogEntity>,
    onClearRaw: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val dark = isDarkNow(theme)
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var editIncome by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(Modifier.padding(start = 8.dp, top = 16.dp)) {
                Text(
                    s.settingsSubtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant
                )
                Text(s.settingsTitle, style = MaterialTheme.typography.headlineLarge)
            }
        }

        item { AccessCard() }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
            ) {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.monthlyBudgetLabel, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Text(
                            formatMoney(incomeKopecks),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium)
                        )
                    }
                    TextButton(onClick = { editIncome = true }) { Text(s.change) }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
            ) {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.autoSaveSettingsTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            s.autoSaveSettingsDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSaveRemainder,
                        onCheckedChange = onAutoSaveRemainder
                    )
                }
            }
        }

        item { Preview() }

        item { SectionTitle(s.languageSection) }
        item {
            val languages = listOf(AppLanguage.UK to s.langUkrainian, AppLanguage.EN to s.langEnglish)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                languages.forEachIndexed { i, (lang, label) ->
                    SegmentedButton(
                        selected = theme.language == lang,
                        onClick = { onTheme { it.copy(language = lang) } },
                        shape = SegmentedButtonDefaults.itemShape(i, languages.size)
                    ) { Text(label) }
                }
            }
        }

        item { SectionTitle(s.accentColorSection) }
        items(Seeds.withIndex().toList().chunked(4)) { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { (index, seed) ->
                    SeedSwatch(
                        seed = seed,
                        label = s.seedNames.getOrElse(index) { seed.label },
                        selected = index == theme.seed && !(theme.dynamic && dynamicAvailable),
                        dark = dark,
                        enabled = !(theme.dynamic && dynamicAvailable),
                        modifier = Modifier.weight(1f)
                    ) { onTheme { it.copy(seed = index) } }
                }
            }
        }

        item { SectionTitle(s.themeSection) }
        item {
            val modes = listOf(
                ThemeMode.SYSTEM to s.themeSystem,
                ThemeMode.LIGHT to s.themeLight,
                ThemeMode.DARK to s.themeDark
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = theme.mode == mode,
                        onClick = { onTheme { it.copy(mode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size)
                    ) { Text(label) }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)
            ) {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.wallpaperColorsTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (dynamicAvailable) s.wallpaperColorsAvailable else s.wallpaperColorsUnavailable,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = theme.dynamic && dynamicAvailable,
                        onCheckedChange = { v -> onTheme { it.copy(dynamic = v) } },
                        enabled = dynamicAvailable
                    )
                }
            }
        }

        item {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle(s.rawLogTitle)
                    if (rawLog.isNotEmpty()) TextButton(onClick = onClearRaw) { Text(s.clear) }
                }
                Text(
                    s.rawLogHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }

        if (rawLog.isEmpty()) {
            item {
                Text(
                    s.rawLogEmpty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
        items(rawLog, key = { it.id }) { entry -> RawLogItem(entry) }
    }

    if (editIncome) {
        AmountDialog(
            title = s.totalBudgetDialogTitle,
            subtitle = s.totalBudgetDialogSubtitle,
            initialKopecks = incomeKopecks,
            presetsKopecks = listOf(15_000_00L, 20_000_00L, 24_000_00L, 30_000_00L, 40_000_00L),
            allowZero = true,
            onDismiss = { editIncome = false }
        ) {
            onIncome(it)
            editIncome = false
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun AccessCard() {
    val s = LocalStrings.current
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val granted by rememberNotificationAccess()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (granted) cs.secondaryContainer else cs.errorContainer,
            contentColor = if (granted) cs.onSecondaryContainer else cs.onErrorContainer
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (granted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        if (granted) s.autoReadEnabled else s.autoReadNeedAccess,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (granted) s.listeningBanks else s.enableInList,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Button(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text(if (granted) s.change else s.open) }
            }
            Text(s.batteryHint, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Preview() {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cs.primary, contentColor = cs.onPrimary)
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(s.totalBudget, style = MaterialTheme.typography.labelMedium)
                    Text(
                        "24 000 ₴",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Medium)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniCard(
                    localizedCategoryName("Кредити", s.language),
                    "4 500 ₴",
                    cs.secondaryContainer,
                    cs.onSecondaryContainer,
                    Modifier.weight(1f)
                )
                MiniCard(
                    localizedCategoryName("Проїзд", s.language),
                    "1 200 ₴",
                    cs.tertiaryContainer,
                    cs.onTertiaryContainer,
                    Modifier.weight(1f)
                )
                MiniCard(
                    localizedCategoryName("Їжа", s.language),
                    "3 388 ₴",
                    cs.primaryContainer,
                    cs.onPrimaryContainer,
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MiniCard(
    title: String,
    amount: String,
    container: Color,
    content: Color,
    modifier: Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(amount, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
        }
    }
}

@Composable
private fun SeedSwatch(
    seed: Seed,
    label: String,
    selected: Boolean,
    dark: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val scheme = remember(seed, dark) { schemeFromHue(seed.hue, dark) }
    val shape = RoundedCornerShape(20.dp)
    val ring = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .height(64.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .then(if (selected) Modifier.border(3.dp, ring, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().background(scheme.primary))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.weight(1f).fillMaxWidth().background(scheme.secondaryContainer))
                Box(Modifier.weight(1f).fillMaxWidth().background(scheme.tertiaryContainer))
            }
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RawLogItem(entry: RawLogEntity) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val source = NotificationParser.SOURCES[entry.pkg] ?: entry.pkg
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "$source · ${formatWhen(entry.timestamp, s)} · " +
                    if (entry.parsed) s.parsedExpense else s.skipped,
                style = MaterialTheme.typography.labelMedium,
                color = if (entry.parsed) cs.primary else cs.onSurfaceVariant
            )
            SelectionContainer {
                Text(
                    listOf(entry.title, entry.text).filter { it.isNotBlank() }.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
