package com.budget.app.notifications

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

data class ParsedTx(
    val amountKopecks: Long,
    val merchant: String,
    val source: String
)

/**
 * Розбирає текст пушів банків (monobank, Privat24) та Google Wallet.
 * У Налаштуваннях є журнал сирих сповіщень, за яким шаблони легко підлаштувати.
 */
object NotificationParser {

    const val PKG_MONO = "com.ftband.mono"
    const val PKG_PRIVAT = "ua.privatbank.ap24"
    const val PKG_WALLET = "com.google.android.apps.walletnfcrel"

    const val SOURCE_MONO = "monobank"
    const val SOURCE_PRIVAT = "privat24"
    const val SOURCE_WALLET = "google_wallet"

    /** Які застосунки слухаємо. Щоб додати інший, допишіть пакет сюди. */
    val SOURCES: Map<String, String> = mapOf(
        PKG_MONO to SOURCE_MONO,
        PKG_PRIVAT to SOURCE_PRIVAT,
        PKG_WALLET to SOURCE_WALLET
    )

    // Сума після або перед валютою: 30.00₴, 30,00 UAH, 1 250,50 грн, -86.40 ₴, ₴30.00
    private val amountRegex = Regex(
        """(?iu)([+\-−–]?)\s*(?:(?:₴|грн\.?|UAH)\s*(\d{1,3}(?:[\s\u00A0]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)|(\d{1,3}(?:[\s\u00A0]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:₴|грн\.?|UAH))"""
    )

    // Суми, перед якими стоїть одне з цих слів, не є сумою операції
    private val skipBefore = listOf(
        "залишок", "баланс", "доступно", "кешбек", "кешбэк", "бонус", "ліміт",
        "balance", "available", "cashback", "limit"
    )

    private val incomeHints = listOf(
        "поповнення", "зарахування", "зараховано", "надходження", "отримано",
        "повернення", "переказ від", "відсотки", "нараховано", "виведено кешбек",
        "refund", "received", "deposit", "top-up", "top up"
    )

    private val ignoreHints = listOf(
        "відхилено", "скасовано", "скасування", "відміна", "відмінено",
        "недостатньо коштів", "помилка", "не вдалося", "підтвердіть",
        "підтвердження", "код підтвердження", "кредитний ліміт", "ліміт збільшено",
        "declined", "canceled", "cancelled", "failed", "insufficient", "verification"
    )

    private val expenseHints = listOf(
        "списання", "оплата", "покупка", "знято", "витрата", "платіж", "зняття",
        "переказ на", "переказ з", "with ", "за допомогою"
    )

    private val skipLinePrefixes = listOf(
        "залишок", "баланс", "доступно", "кешбек", "кешбэк", "бонус",
        "картка", "карти", "з картки", "balance", "cashback", "card"
    )

    private val noise = Regex(
        "(?iu)списання|оплата|покупка|знято|витрата|платіж|зняття|картка|карти|картою|з картки|" +
            "\\*+\\s*\\d{4}|[•·]{2,}\\s*\\d{4}|залишок.*|баланс.*|доступно.*|кешбек.*|кешбэк.*"
    )

    fun parse(pkg: String, title: String, text: String): ParsedTx? {
        val source = SOURCES[pkg] ?: return null
        val full = "$title\n$text"
        val lower = full.lowercase(Locale.ROOT)

        // Надходження, повернення, відхилені та службові пуші не рахуємо витратою
        if (incomeHints.any { lower.contains(it) } || ignoreHints.any { lower.contains(it) }) {
            return null
        }

        val matches = amountRegex.findAll(full).toList()
        val match = matches.firstOrNull { m ->
            val end = m.range.first.coerceAtMost(lower.length)
            val start = (end - 24).coerceAtLeast(0)
            val context = lower.substring(start, end)
            skipBefore.none { context.contains(it) }
        } ?: return null

        val sign = match.groupValues[1]
        val rawNumber = match.groupValues[2].ifEmpty { match.groupValues[3] }
        val amount = toKopecks(rawNumber) ?: return null
        if (amount <= 0) return null

        if (sign == "+") return null

        val hasMinus = sign.isNotEmpty()
        val amountInTitle = match.range.first < title.length
        val hasExpenseHint = expenseHints.any { lower.contains(it) }

        val isExpense = when (pkg) {
            // monobank надсилає оплату як «🚕 30.00₴» / «Київське метро» (без знака «-» і слова «оплата»)
            PKG_MONO -> hasMinus || hasExpenseHint || amountInTitle
            // Google Wallet: «GERC *METRO-KYIV» / «30,00 UAH with monobank ••9351»
            PKG_WALLET -> title.isNotBlank() && (hasExpenseHint || text.contains("••") || text.contains("**"))
            // Privat24: «-», слова оплати/списання або сума в заголовку
            else -> hasMinus || hasExpenseHint || amountInTitle
        }
        if (!isExpense) return null

        val merchant = if (pkg == PKG_WALLET) {
            extractWalletMerchant(title, text, matches)
        } else {
            extractBankMerchant(title, text, matches)
        }
        return ParsedTx(amount, merchant, source)
    }

    private fun toKopecks(raw: String): Long? {
        val clean = raw.replace(Regex("[\\s\\u00A0]"), "").replace(',', '.')
        return clean.toBigDecimalOrNull()
            ?.multiply(BigDecimal(100))
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()
    }

    private fun extractWalletMerchant(title: String, text: String, matches: List<MatchResult>): String {
        var t = title
        matches.forEach { t = t.replace(it.value, " ") }
        val fromTitle = clean(t)
        if (fromTitle.isNotBlank()) return fromTitle
        return extractBankMerchant(title, text, matches)
    }

    // Мерчант = текст без рядків залишку/кешбеку, сум і службових слів; якщо порожньо — заголовок
    private fun extractBankMerchant(title: String, text: String, matches: List<MatchResult>): String {
        val filteredLines = text.lines()
            .map { it.trim() }
            .filter { line ->
                val l = line.lowercase(Locale.ROOT)
                line.isNotBlank() && skipLinePrefixes.none { l.startsWith(it) }
            }
            .joinToString(" ")

        var body = filteredLines
        matches.forEach { body = body.replace(it.value, " ") }
        val fromBody = clean(noise.replace(body, " "))
        if (fromBody.isNotBlank()) return fromBody

        var fallbackTitle = title
        matches.forEach { fallbackTitle = fallbackTitle.replace(it.value, " ") }
        val fromTitle = clean(noise.replace(fallbackTitle, " "))
        return fromTitle.ifBlank { "Невідомо" }
    }

    private fun clean(s: String): String =
        s.replace(Regex("\\s+"), " ").trim(' ', ',', '.', ':', ';', '-', '–', '—', '•', '·')
}
