package com.budget.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM categories ORDER BY id")
    fun categories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun categoriesOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(c: CategoryEntity): Long

    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategoryFromTransactions(categoryId: Long)

    @Query("DELETE FROM rules WHERE categoryId = :categoryId")
    suspend fun deleteRulesForCategory(categoryId: Long)

    @Query("DELETE FROM categories WHERE id = :categoryId AND isSavings = 0")
    suspend fun deleteCategoryRow(categoryId: Long)

    @Transaction
    suspend fun deleteCategory(categoryId: Long) {
        clearCategoryFromTransactions(categoryId)
        deleteRulesForCategory(categoryId)
        deleteCategoryRow(categoryId)
    }

    @Query("SELECT * FROM budget WHERE id = 1")
    fun budget(): Flow<BudgetEntity?>

    @Query("SELECT * FROM budget WHERE id = 1")
    suspend fun budgetOnce(): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setBudget(b: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(t: TransactionEntity): Long

    @Query(
        "SELECT * FROM transactions WHERE amountKopecks = :amountKopecks " +
            "AND timestamp BETWEEN :fromMs AND :toMs ORDER BY timestamp ASC"
    )
    suspend fun recentTransactionsByAmount(
        amountKopecks: Long,
        fromMs: Long,
        toMs: Long
    ): List<TransactionEntity>

    @Query(
        "UPDATE transactions SET merchant = :merchant, source = :source, " +
            "rawText = :rawText, categoryId = :categoryId WHERE id = :id"
    )
    suspend fun upgradeTransaction(
        id: Long,
        merchant: String,
        source: String,
        rawText: String,
        categoryId: Long?
    )

    @Query("SELECT * FROM transactions WHERE timestamp >= :from ORDER BY timestamp DESC")
    fun transactionsSince(from: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun allTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE categoryId IS NULL")
    suspend fun uncategorizedOnce(): List<TransactionEntity>

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id")
    suspend fun setTransactionCategory(id: Long, categoryId: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Long)

    @Query(
        "SELECT categoryId AS categoryId, SUM(amountKopecks) AS spentKopecks FROM transactions " +
            "WHERE timestamp >= :from AND categoryId IS NOT NULL GROUP BY categoryId"
    )
    fun spentByCategory(from: Long): Flow<List<CategorySpent>>

    @Query("SELECT * FROM savings ORDER BY timestamp DESC")
    fun allSavings(): Flow<List<SavingEntity>>

    @Insert
    suspend fun insertSaving(s: SavingEntity): Long

    @Query("DELETE FROM savings WHERE id = :id")
    suspend fun deleteSaving(id: Long)

    @Query("SELECT * FROM monthly_income")
    fun monthlyIncomes(): Flow<List<MonthlyIncomeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthlyIncome(m: MonthlyIncomeEntity)

    @Query("SELECT * FROM rules")
    suspend fun rules(): List<RuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(r: RuleEntity)

    // -1, якщо такий запис уже є (повторне сповіщення)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRaw(r: RawLogEntity): Long

    @Query("SELECT * FROM raw_log ORDER BY timestamp DESC LIMIT 40")
    fun recentRaw(): Flow<List<RawLogEntity>>

    @Query("DELETE FROM raw_log")
    suspend fun clearRaw()
}

@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        RuleEntity::class,
        BudgetEntity::class,
        SavingEntity::class,
        MonthlyIncomeEntity::class,
        RawLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): BudgetDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE budget ADD COLUMN autoSaveRemainder INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS savings (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "amountKopecks INTEGER NOT NULL, " +
                        "note TEXT NOT NULL, " +
                        "timestamp INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS monthly_income (" +
                        "yearMonth TEXT PRIMARY KEY NOT NULL, " +
                        "incomeKopecks INTEGER NOT NULL)"
                )
            }
        }
    }
}
