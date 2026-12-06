package com.budget.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val limitKopecks: Long,          // місячний ліміт у копійках
    val isSavings: Boolean = false   // «Відкласти»
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["dedupKey"], unique = true)]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountKopecks: Long,         // додатне число = витрата
    val merchant: String,
    val categoryId: Long?,           // null = без категорії
    val timestamp: Long,
    val source: String,              // monobank / privat24 / manual
    val rawText: String,
    val dedupKey: String
)

@Entity(
    tableName = "rules",
    indices = [Index(value = ["keyword"], unique = true)]
)
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,             // у нижньому регістрі
    val categoryId: Long
)

@Entity(tableName = "budget")
data class BudgetEntity(
    @PrimaryKey val id: Int = 1,
    val incomeKopecks: Long,         // 24 000 грн = 2 400 000
    @ColumnInfo(defaultValue = "0")
    val autoSaveRemainder: Boolean = false
)

@Entity(tableName = "savings")
data class SavingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountKopecks: Long,
    val note: String = "",
    val timestamp: Long
)

@Entity(tableName = "monthly_income")
data class MonthlyIncomeEntity(
    @PrimaryKey val yearMonth: String, // "YYYY-MM"
    val incomeKopecks: Long
)

// Сирі тексти всіх сповіщень від банків: потрібні, щоб підлаштувати парсер
@Entity(
    tableName = "raw_log",
    indices = [Index(value = ["dedupKey"], unique = true)]
)
data class RawLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val pkg: String,
    val title: String,
    val text: String,
    val parsed: Boolean,
    val dedupKey: String
)

data class CategorySpent(
    val categoryId: Long,
    val spentKopecks: Long
)
