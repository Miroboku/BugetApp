package com.budget.app.domain

import com.budget.app.data.BudgetDao
import com.budget.app.data.RawLogEntity
import com.budget.app.data.TransactionEntity
import com.budget.app.notifications.NotificationParser

class TransactionRepository(private val dao: BudgetDao) {

    private val categorizer = Categorizer(dao)

    /** Викликається службою сповіщень для кожного пуша банку або Google Wallet. */
    suspend fun handleNotification(
        pkg: String,
        title: String,
        text: String,
        dedupKey: String,
        notificationSlotKey: String = dedupKey,
        timestamp: Long
    ) {
        val parsed = NotificationParser.parse(pkg, title, text)

        // Записуємо в журнал усі різні варіанти пушів для прозорості та діагностики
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
        val windowMs = 90_000L
        val nearby = dao.recentTransactionsByAmount(
            amountKopecks = parsed.amountKopecks,
            fromMs = timestamp - windowMs,
            toMs = timestamp + windowMs
        )

        // 1. Захист від оновлення того самого пуша тим самим банком
        // (напр. спочатку згорнутий «Київське метро…», за секунду розгорнутий з кешбеком і балансом).
        val sameSourceMatch = nearby.firstOrNull { existing ->
            existing.source == parsed.source && (
                existing.dedupKey.startsWith("$notificationSlotKey|") ||
                    areSameMerchantUpdate(existing.merchant, parsed.merchant)
                )
        }
        if (sameSourceMatch != null) {
            // Якщо в оновленому пуші назва мерчанта повніша (без обрізання), оновлюємо її без дубля
            if (parsed.merchant.length > sameSourceMatch.merchant.length &&
                sameSourceMatch.merchant != parsed.merchant
            ) {
                val categoryId = categorizer.categorize(parsed.merchant) ?: sameSourceMatch.categoryId
                dao.upgradeTransaction(
                    id = sameSourceMatch.id,
                    merchant = parsed.merchant,
                    source = parsed.source,
                    rawText = rawText,
                    categoryId = categoryId
                )
            }
            return
        }

        // 2. Якщо Google Wallet і банк (monobank / Privat24 тощо) надіслали пуш про ту саму оплату,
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
                dedupKey = "$notificationSlotKey|$dedupKey"
            )
        )
    }

    private fun areSameMerchantUpdate(a: String, b: String): Boolean {
        val na = a.lowercase().trim()
        val nb = b.lowercase().trim()
        if (na == nb) return true
        if (na.length >= 4 && nb.startsWith(na)) return true
        if (nb.length >= 4 && na.startsWith(nb)) return true
        return false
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
