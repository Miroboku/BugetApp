package com.budget.app

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.budget.app.data.TransactionEntity
import com.budget.app.ui.AddExpenseDialog
import com.budget.app.ui.ExpensesScreen
import com.budget.app.ui.HomeScreen
import com.budget.app.ui.LocalStrings
import com.budget.app.ui.MainViewModel
import com.budget.app.ui.SettingsScreen
import com.budget.app.ui.StatsScreen
import com.budget.app.ui.TransactionDialog
import com.budget.app.ui.stringsFor
import com.budget.app.ui.theme.BudgetTheme
import com.budget.app.ui.theme.isDarkNow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val theme by vm.themeStore.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalStrings provides stringsFor(theme.language)) {
                BudgetTheme(theme) {
                    SystemBarsEffect(dark = isDarkNow(theme))
                    BudgetRoot(vm)
                }
            }
        }
    }
}

/** Іконки статус-бару світлі або темні залежно від теми застосунку (а не лише системи). */
@Composable
private fun SystemBarsEffect(dark: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
}

@Composable
private fun BudgetRoot(vm: MainViewModel) {
    val s = LocalStrings.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var selectedTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val state by vm.state.collectAsStateWithLifecycle()
    val stats by vm.statsState.collectAsStateWithLifecycle()
    val rawLog by vm.rawLog.collectAsStateWithLifecycle()
    val theme by vm.themeStore.settings.collectAsStateWithLifecycle()
    val pickable = state.categories.filter { !it.isSavings }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    label = { Text(s.navHome) }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Outlined.Payments, contentDescription = null) },
                    label = { Text(s.navExpenses) }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                    label = { Text(s.navStats) }
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                    label = { Text(s.navSettings) }
                )
            }
        },
        floatingActionButton = {
            if (tab == 0 || tab == 1) {
                FloatingActionButton(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) { Icon(Icons.Outlined.Add, contentDescription = s.addExpenseManualDesc) }
            }
        }
    ) { inner ->
        when (tab) {
            0 -> HomeScreen(
                state = state,
                onSetBudget = { vm.setIncome(it) },
                onSetLimit = { c, k -> vm.setLimit(c, k) },
                onAddCategory = { name, limit -> vm.addCategory(name, limit) },
                onDeleteCategory = { vm.deleteCategory(it) },
                onAssign = { tx, id -> vm.assign(tx, id) },
                onToggleAutoSave = { vm.setAutoSaveRemainder(it) },
                onAddSaving = { amount, note -> vm.addSaving(amount, note) },
                onDeleteSaving = { vm.deleteSaving(it) },
                modifier = Modifier.padding(inner)
            )
            1 -> ExpensesScreen(
                state = state,
                onTransactionClick = { selectedTx = it },
                modifier = Modifier.padding(inner)
            )
            2 -> StatsScreen(
                stats = stats,
                onSelectMonth = { vm.selectStatsMonth(it) },
                onToggleAutoSave = { vm.setAutoSaveRemainder(it) },
                onAddSaving = { amount, note, ym -> vm.addSaving(amount, note, ym) },
                onDeleteSaving = { vm.deleteSaving(it) },
                modifier = Modifier.padding(inner)
            )
            else -> SettingsScreen(
                theme = theme,
                onTheme = { change -> vm.themeStore.update(change) },
                incomeKopecks = state.incomeKopecks,
                onIncome = { vm.setIncome(it) },
                autoSaveRemainder = state.autoSaveRemainder,
                onAutoSaveRemainder = { vm.setAutoSaveRemainder(it) },
                rawLog = rawLog,
                onClearRaw = { vm.clearRaw() },
                modifier = Modifier.padding(inner)
            )
        }
    }

    if (showAdd) {
        AddExpenseDialog(
            categories = pickable,
            onDismiss = { showAdd = false }
        ) { amount, merchant, categoryId ->
            vm.addManual(amount, merchant, categoryId)
            showAdd = false
        }
    }

    selectedTx?.let { tx ->
        // беремо свіжу версію запису, бо вибір категорії змінює його в базі
        val current = state.transactions.firstOrNull { it.id == tx.id } ?: tx
        TransactionDialog(
            tx = current,
            categories = pickable,
            onDismiss = { selectedTx = null },
            onPick = { id -> vm.assign(current, id) },
            onDelete = {
                vm.delete(current)
                selectedTx = null
            }
        )
    }
}
