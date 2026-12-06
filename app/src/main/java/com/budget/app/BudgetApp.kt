package com.budget.app

import android.app.Application
import androidx.room.Room
import com.budget.app.data.AppDatabase
import com.budget.app.data.BudgetEntity
import com.budget.app.data.CategoryEntity
import com.budget.app.data.ThemeStore
import com.budget.app.domain.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BudgetApp : Application() {

    lateinit var db: AppDatabase
        private set
    lateinit var repository: TransactionRepository
        private set
    lateinit var themeStore: ThemeStore
        private set

    override fun onCreate() {
        super.onCreate()
        db = Room.databaseBuilder(this, AppDatabase::class.java, "budget.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
        repository = TransactionRepository(db.dao())
        themeStore = ThemeStore(this)

        CoroutineScope(Dispatchers.IO).launch { seedIfEmpty() }
    }

    private suspend fun seedIfEmpty() {
        val dao = db.dao()
        if (dao.categoriesOnce().isNotEmpty()) return

        dao.setBudget(BudgetEntity(incomeKopecks = 2_400_000))   // 24 000 грн
        dao.upsertCategory(CategoryEntity(name = "Кредити", limitKopecks = 0))
        dao.upsertCategory(CategoryEntity(name = "Проїзд", limitKopecks = 0))
        dao.upsertCategory(CategoryEntity(name = "Їжа", limitKopecks = 400_000))  // 4 000 грн
        dao.upsertCategory(CategoryEntity(name = "Відкласти", limitKopecks = 0, isSavings = true))
    }
}
