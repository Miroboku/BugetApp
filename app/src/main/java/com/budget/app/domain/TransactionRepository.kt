package com.budget.app.domain

import com.budget.app.data.BudgetDao
import com.budget.app.data.RawLogEntity
import com.budget.app.data.TransactionEntity
import com.budget.app.notifications.NotificationParser

class TransactionRepository(private val dao: BudgetDao) {

    private val categorizer = Categorizer(dao)

    /** Викликається службою сповіщень для кожного пуша банку. */
    suspend fun handleNotification(
        pkg: String,
        title: String,
        text: String,
        dedupKey: String,
        timestamp: Long
    ) {
        val parsed = NotificationParser.parse(pkg, title, text)

        // Повторне сповіщення (оновлення того самого пуша) вже оброблене
        val inserted = dao.insertRaw(
            RawLogEntity(
                timestamp = timestamp,
                pkg = pkg,
                title = title,
                text = text,
                parsed = parsed != null,
                dedupKey = dedupKey
            )
        )
        if (inserted == -1L || parsed == null) return

        val rawText = "$title | $text"
        val windowMs = 60_000L
        val nearby = dao.recentTransactionsByAmount(
            amountKopecks = parsed.amountKopecks,
            fromMs = timestamp - windowMs,
            toMs = timestamp + windowMs
        )

        // Якщо Google Wallet і банк (monobank / Privat24) надіслали пуш про ту саму оплату,
        // не дублюємо її та надаємо перевагу чистішій назві мерчанта з банку.
        if (parsed.source == NotificationParser.SOURCE_WALLET) {
            val hasBankMatch = nearby.any {
                it.source != NotificationParser.SOURCE_WALLET && it.source != "manual"
            }
            if (hasBankMatch) return
        } else {
            val walletTx = nearby.firstOrNull { it.source == NotificationParser.SOURCE_WALLET }
            if (walletTx != null) {
                val categoryId = categorizer.categorize(parsed.merchant) ?: walletTx.categoryId
                dao.upgradeTransaction(
                    id = walletTx.id,
                    merchant = parsed.merchant,
                    source = parsed.source,
                    rawText = rawText,
                    categoryId = categoryId
                )
                return
            }
        }

        dao.insertTransaction(
            TransactionEntity(
                amountKopecks = parsed.amountKopecks,
                merchant = parsed.merchant,
                categoryId = categorizer.categorize(parsed.merchant),
                timestamp = timestamp,
                source = parsed.source,
                rawText = rawText,
                dedupKey = dedupKey
            )
        )
    }

    suspend fun addManual(
        amountKopecks: Long,
        merchant: String,
        categoryId: Long?,
        nowMs: Long = System.currentTimeMillis()
    ) {
        dao.insertTransaction(
            TransactionEntity(
                amountKopecks = amountKopecks,
                merchant = merchant,
                categoryId = categoryId,
                timestamp = nowMs,
                source = "manual",
                rawText = "",
                dedupKey = "manual|$nowMs|$amountKopecks"
            )
        )
    }

    suspend fun assignCategory(tx: TransactionEntity, categoryId: Long) {
        dao.setTransactionCategory(tx.id, categoryId)
        categorizer.learn(tx.merchant, categoryId)
    }

    suspend fun delete(tx: TransactionEntity) = dao.deleteTransaction(tx.id)
}
