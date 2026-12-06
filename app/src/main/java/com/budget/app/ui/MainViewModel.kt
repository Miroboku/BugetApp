package com.budget.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.budget.app.BudgetApp
import com.budget.app.data.BudgetEntity
import com.budget.app.data.CategoryEntity
import com.budget.app.data.MonthlyIncomeEntity
import com.budget.app.data.RawLogEntity
import com.budget.app.data.SavingEntity
import com.budget.app.data.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class CategoryUi(
    val id: Long,
    val name: String,
    val limitKopecks: Long,
    val spentKopecks: Long,
    val isSavings: Boolean
) {
    val leftKopecks: Long get() = limitKopecks - spentKopecks
    val progress: Float
        get() = if (limitKopecks > 0) (spentKopecks.toFloat() / limitKopecks).coerceIn(0f, 1f) else 0f
    val overLimit: Boolean get() = !isSavings && limitKopecks > 0 && spentKopecks > limitKopecks
    val nearLimit: Boolean get() = !isSavings && limitKopecks > 0 && spentKopecks >= limitKopecks * 0.8
}

data class HomeState(
    val incomeKopecks: Long = 0,
    val allocatedLimitsKopecks: Long = 0,
    val autoSaveRemainder: Boolean = false,
    val manualSavedKopecks: Long = 0,
    val autoRemainderKopecks: Long = 0,
    val totalSavedKopecks: Long = 0,
    val currentSavings: List<SavingEntity> = emptyList(),
    val categories: List<CategoryUi> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val uncategorized: List<TransactionEntity> = emptyList(),
    // загальний бюджет мінус витрати
    val heroLeftKopecks: Long = 0,
    val heroSpentKopecks: Long = 0,
    val heroTotalKopecks: Long = 0
) {
    val heroProgress: Float
        get() = if (heroTotalKopecks > 0) (heroSpentKopecks.toFloat() / heroTotalKopecks).coerceIn(0f, 1f) else 0f
}

data class CategoryStatUi(
    val category: CategoryUi?,
    val colorIndex: Int,
    val spentKopecks: Long,
    val limitKopecks: Long,
    val txCount: Int,
    val share: Float
)

data class MonthStatUi(
    val yearMonth: YearMonth,
    val incomeKopecks: Long,
    val spentKopecks: Long,
    val txCount: Int,
    val manualSavedKopecks: Long,
    val autoRemainderKopecks: Long,
    val totalSavedKopecks: Long,
    val categories: List<CategoryStatUi>,
    val savings: List<SavingEntity>
)

data class StatsState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val currentMonth: YearMonth = YearMonth.now(),
    val autoSaveRemainder: Boolean = false,
    val selected: MonthStatUi? = null,
    val chartMonths: List<MonthStatUi> = emptyList(),
    val historyMonths: List<MonthStatUi> = emptyList()
)

private data class CombinedUiState(
    val home: HomeState = HomeState(),
    val stats: StatsState = StatsState()
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val budgetApp = app as BudgetApp
    private val dao = budgetApp.db.dao()
    private val repo = budgetApp.repository
    val themeStore = budgetApp.themeStore

    private val selectedMonth = MutableStateFlow(YearMonth.now())

    private val budgetDataFlow = combine(dao.budget(), dao.monthlyIncomes()) { budget, incomes ->
        budget to incomes
    }

    private val recordsFlow = combine(dao.allTransactions(), dao.allSavings()) { txs, savings ->
        txs to savings
    }

    private val combinedFlow: StateFlow<CombinedUiState> = combine(
        budgetDataFlow,
        dao.categories(),
        recordsFlow,
        selectedMonth
    ) { (budget, monthlyIncomes), cats, (allTxs, allSavings), selYm ->
        val zone = ZoneId.systemDefault()
        val currentYm = YearMonth.now(zone)

        val baseIncome = budget?.incomeKopecks ?: 0L
        val autoSave = budget?.autoSaveRemainder ?: false
        val incomeByYm = monthlyIncomes.associate { it.yearMonth to it.incomeKopecks }

        fun ymOf(ts: Long): YearMonth {
            val dt = Instant.ofEpochMilli(ts).atZone(zone)
            return YearMonth.of(dt.year, dt.month)
        }

        val txsByMonth = allTxs.groupBy { ymOf(it.timestamp) }
        val savingsByMonth = allSavings.groupBy { ymOf(it.timestamp) }

        val sortedCats = cats.sortedBy { it.isSavings }
        val nonSavingsCats = sortedCats.filter { !it.isSavings }
        val catIndexById = sortedCats.withIndex().associate { it.value.id to it.index }

        fun buildMonthStat(ym: YearMonth): MonthStatUi {
            val mTxs = txsByMonth[ym].orEmpty()
            val mSavings = savingsByMonth[ym].orEmpty()
            val mIncome = incomeByYm[ym.toString()] ?: baseIncome
            val mSpent = mTxs.sumOf { it.amountKopecks }
            val mManual = mSavings.sumOf { it.amountKopecks }

            val spentByCat = mTxs.filter { it.categoryId != null }
                .groupBy { it.categoryId!! }
            val uncatTxs = mTxs.filter { it.categoryId == null }
            val uncatSpent = uncatTxs.sumOf { it.amountKopecks }

            val mAutoRemainder = if (!autoSave) {
                0L
            } else if (ym == currentYm) {
                val committed = nonSavingsCats.sumOf { c ->
                    val cSpent = spentByCat[c.id]?.sumOf { it.amountKopecks } ?: 0L
                    maxOf(c.limitKopecks, cSpent)
                } + uncatSpent
                (mIncome - committed - mManual).coerceAtLeast(0L)
            } else {
                (mIncome - mSpent - mManual).coerceAtLeast(0L)
            }

            val catStats = buildList {
                nonSavingsCats.forEach { c ->
                    val list = spentByCat[c.id].orEmpty()
                    val cSpent = list.sumOf { it.amountKopecks }
                    if (cSpent > 0L) {
                        add(
                            CategoryStatUi(
                                category = CategoryUi(c.id, c.name, c.limitKopecks, cSpent, false),
                                colorIndex = catIndexById[c.id] ?: 0,
                                spentKopecks = cSpent,
                                limitKopecks = c.limitKopecks,
                                txCount = list.size,
                                share = if (mSpent > 0L) cSpent.toFloat() / mSpent else 0f
                            )
                        )
                    }
                }
                if (uncatSpent > 0L) {
                    add(
                        CategoryStatUi(
                            category = null,
                            colorIndex = 0,
                            spentKopecks = uncatSpent,
                            limitKopecks = 0L,
                            txCount = uncatTxs.size,
                            share = if (mSpent > 0L) uncatSpent.toFloat() / mSpent else 0f
                        )
                    )
                }
            }.sortedByDescending { it.spentKopecks }

            return MonthStatUi(
                yearMonth = ym,
                incomeKopecks = mIncome,
                spentKopecks = mSpent,
                txCount = mTxs.size,
                manualSavedKopecks = mManual,
                autoRemainderKopecks = mAutoRemainder,
                totalSavedKopecks = mManual + mAutoRemainder,
                categories = catStats,
                savings = mSavings
            )
        }

        // --- HomeState для поточного місяця ---
        val currentTxs = txsByMonth[currentYm].orEmpty()
        val currentSavings = savingsByMonth[currentYm].orEmpty()
        val currentIncome = incomeByYm[currentYm.toString()] ?: baseIncome
        val spentMap = currentTxs.filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amountKopecks } }
        val uncategorizedSpent = currentTxs.filter { it.categoryId == null }.sumOf { it.amountKopecks }
        val limitsSum = nonSavingsCats.sumOf { it.limitKopecks }
        val manualSaved = currentSavings.sumOf { it.amountKopecks }
        val committedForSpending = nonSavingsCats.sumOf { c ->
            maxOf(c.limitKopecks, spentMap[c.id] ?: 0L)
        } + uncategorizedSpent
        val autoRemainder = if (autoSave) {
            (currentIncome - committedForSpending - manualSaved).coerceAtLeast(0L)
        } else {
            0L
        }
        val totalSaved = manualSaved + autoRemainder

        val uiCategories = sortedCats.map { c ->
            if (c.isSavings) {
                CategoryUi(c.id, c.name, totalSaved, 0L, true)
            } else {
                CategoryUi(c.id, c.name, c.limitKopecks, spentMap[c.id] ?: 0L, false)
            }
        }

        val spentAll = currentTxs.sumOf { it.amountKopecks }

        val homeState = HomeState(
            incomeKopecks = currentIncome,
            allocatedLimitsKopecks = limitsSum,
            autoSaveRemainder = autoSave,
            manualSavedKopecks = manualSaved,
            autoRemainderKopecks = autoRemainder,
            totalSavedKopecks = totalSaved,
            currentSavings = currentSavings,
            categories = uiCategories,
            transactions = currentTxs,
            uncategorized = currentTxs.filter { it.categoryId == null },
            heroLeftKopecks = currentIncome - spentAll,
            heroSpentKopecks = spentAll,
            heroTotalKopecks = currentIncome
        )

        // --- StatsState ---
        val effectiveSelected = if (selYm > currentYm) currentYm else selYm
        val windowEnd = if (effectiveSelected < currentYm.minusMonths(5)) {
            effectiveSelected.plusMonths(5).let { if (it > currentYm) currentYm else it }
        } else {
            currentYm
        }
        val chartMonths = (5L downTo 0L).map { buildMonthStat(windowEnd.minusMonths(it)) }

        val activeMonthKeys = (txsByMonth.keys + savingsByMonth.keys + setOf(currentYm))
            .filter { it <= currentYm }
            .distinct()
            .sortedDescending()
        val historyMonths = activeMonthKeys.map { buildMonthStat(it) }

        val selectedStat = chartMonths.firstOrNull { it.yearMonth == effectiveSelected }
            ?: historyMonths.firstOrNull { it.yearMonth == effectiveSelected }
            ?: buildMonthStat(effectiveSelected)

        CombinedUiState(
            home = homeState,
            stats = StatsState(
                selectedMonth = effectiveSelected,
                currentMonth = currentYm,
                autoSaveRemainder = autoSave,
                selected = selectedStat,
                chartMonths = chartMonths,
                historyMonths = historyMonths
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CombinedUiState())

    val state: StateFlow<HomeState> = combinedFlow.combine(MutableStateFlow(Unit)) { c, _ -> c.home }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    val statsState: StateFlow<StatsState> = combinedFlow.combine(MutableStateFlow(Unit)) { c, _ -> c.stats }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsState())

    val rawLog: StateFlow<List<RawLogEntity>> = dao.recentRaw()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setIncome(kopecks: Long) = viewModelScope.launch {
        val current = dao.budgetOnce()
        dao.setBudget(BudgetEntity(incomeKopecks = kopecks, autoSaveRemainder = current?.autoSaveRemainder ?: false))
        dao.upsertMonthlyIncome(MonthlyIncomeEntity(YearMonth.now().toString(), kopecks))
    }

    fun setAutoSaveRemainder(enabled: Boolean) = viewModelScope.launch {
        val current = dao.budgetOnce() ?: BudgetEntity(incomeKopecks = 0L, autoSaveRemainder = enabled)
        dao.setBudget(current.copy(autoSaveRemainder = enabled))
    }

    fun addSaving(
        amountKopecks: Long,
        note: String,
        yearMonth: YearMonth = YearMonth.now()
    ) = viewModelScope.launch {
        val zone = ZoneId.systemDefault()
        val nowYm = YearMonth.now(zone)
        val ts = if (yearMonth == nowYm) {
            System.currentTimeMillis()
        } else {
            yearMonth.atEndOfMonth().atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
        dao.insertSaving(
            SavingEntity(
                amountKopecks = amountKopecks,
                note = note.trim(),
                timestamp = ts
            )
        )
    }

    fun deleteSaving(id: Long) = viewModelScope.launch {
        dao.deleteSaving(id)
    }

    fun selectStatsMonth(yearMonth: YearMonth) {
        val current = YearMonth.now()
        selectedMonth.value = if (yearMonth > current) current else yearMonth
    }

    fun setLimit(c: CategoryUi, kopecks: Long) = viewModelScope.launch {
        dao.upsertCategory(CategoryEntity(c.id, c.name, kopecks, c.isSavings))
    }

    fun addCategory(name: String, limitKopecks: Long) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@launch
        val existing = dao.categoriesOnce()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) }) return@launch
        dao.upsertCategory(CategoryEntity(name = trimmed, limitKopecks = limitKopecks, isSavings = false))
    }

    fun deleteCategory(categoryId: Long) = viewModelScope.launch {
        dao.deleteCategory(categoryId)
    }

    fun assign(tx: TransactionEntity, categoryId: Long) = viewModelScope.launch {
        repo.assignCategory(tx, categoryId)
    }

    fun delete(tx: TransactionEntity) = viewModelScope.launch { repo.delete(tx) }

    fun addManual(amountKopecks: Long, merchant: String, categoryId: Long?) = viewModelScope.launch {
        repo.addManual(amountKopecks, merchant, categoryId)
    }

    fun clearRaw() = viewModelScope.launch { dao.clearRaw() }
}
