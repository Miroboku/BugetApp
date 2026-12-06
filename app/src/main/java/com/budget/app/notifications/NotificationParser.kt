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
 * Розбирає текст пуша банку. Формати monobank і Privat24 можуть змінюватись,
 * тому шаблони стартові: у Налаштуваннях є журнал сирих сповіщень,
 * за ним парсер легко підлаштувати.
 */
object NotificationParser {

    const val PKG_MONO = "com.ftband.mono"
    const val PKG_PRIVAT = "ua.privatbank.ap24"

    /** Які застосунки слухаємо. Щоб додати інший, допишіть пакет сюди. */
    val SOURCES: Map<String, String> = mapOf(
        PKG_MONO to "monobank",
        PKG_PRIVAT to "privat24"
    )

    // [знак] сума [₴|грн|UAH]; сума: 1 250,50 / 3 / 86.40
    private val amountRegex = Regex(
        """([+\-−–]?)\s*(\d{1,3}(?:[\s ]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:₴|грн|UAH)""",
        RegexOption.IGNORE_CASE
    )

    // Суми, перед якими стоїть одне з цих слів, не є сумою операції
    private val skipBefore = listOf("залишок", "баланс", "доступно", "кешбек", "кешбэк", "бонус", "ліміт")

    private val incomeHints = listOf(
        "поповнення", "зарахування", "зараховано", "надходження", "отримано", "повернення", "переказ від"
    )
    private val expenseHints = listOf(
        "списання", "оплата", "покупка", "знято", "витрата", "платіж", "зняття", "переказ на"
    )

    private val noise = Regex(
        "(?i)списання|оплата|покупка|знято|витрата|платіж|зняття|картка|карти|картою|\\*+\\d{4}|залишок.*|баланс.*|доступно.*"
    )

    fun parse(pkg: String, title: String, text: String): ParsedTx? {
        val source = SOURCES[pkg] ?: return null
        val full = "$title\n$text"
        val lower = full.lowercase(Locale.ROOT)

        val matches = amountRegex.findAll(full).toList()
        val match = matches.firstOrNull { m ->
            val end = m.range.first.coerceAtMost(lower.length)
            val start = (end - 20).coerceAtLeast(0)
            val context = lower.substring(start, end)
            skipBefore.none { context.contains(it) }
        } ?: return null

        val sign = match.groupValues[1]
        val amount = toKopecks(match.groupValues[2]) ?: return null
        if (amount <= 0) return null

        // Надходження не рахуємо витратою
        if (sign == "+" || incomeHints.any { lower.contains(it) }) return null

        // Витрата: або мінус перед сумою, або слова «списання/оплата/покупка…»
        val hasMinus = sign.isNotEmpty()
        if (!hasMinus && expenseHints.none { lower.contains(it) }) return null

        return ParsedTx(amount, extractMerchant(title, text, matches), source)
    }

    private fun toKopecks(raw: String): Long? {
        val clean = raw.replace(Regex("[\\s\\u00A0]"), "").replace(',', '.')
        return clean.toBigDecimalOrNull()
            ?.multiply(BigDecimal(100))
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()
    }

    // Мерчант = текст без сум і службових слів; якщо порожньо, беремо заголовок
    private fun extractMerchant(title: String, text: String, matches: List<MatchResult>): String {
        var body = text
        matches.forEach { body = body.replace(it.value, " ") }
        val fromBody = clean(noise.replace(body, " "))
        if (fromBody.isNotBlank()) return fromBody
        val fromTitle = clean(noise.replace(title, " "))
        return fromTitle.ifBlank { "Невідомо" }
    }

    private fun clean(s: String): String =
        s.replace(Regex("\\s+"), " ").trim(' ', ',', '.', ':', ';', '-', '–', '—', '•')
}
