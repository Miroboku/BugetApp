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
 * Розбирає сповіщення про оплати з українських банків і Google Wallet.
 * Підтримує різні формати:
 * - monobank: «🚕 30.00₴» / «Київське метро», іноземну валюту «$12.99 (540.20 ₴)», перекази, оплату частинами;
 * - Privat24: «30.00 грн» у заголовку або тексті, «Списання / Оплата / Зняття / Переказ», скорочений і розгорнутий вигляд;
 * - ПУМБ, Sense Bank, А-Банк, Ощадбанк, Укрсиббанк, izibank;
 * - Google Wallet (UA та EN інтерфейс): «GERC *METRO-KYIV» / «30,00 UAH with monobank ••9351» або «30,00 ₴ за допомогою…».
 */
object NotificationParser {

    const val PKG_MONO = "com.ftband.mono"
    const val PKG_PRIVAT = "ua.privatbank.ap24"
    const val PKG_WALLET = "com.google.android.apps.walletnfcrel"
    const val PKG_GPAY_LEGACY = "com.google.android.apps.nbu.paisa.user"
    const val PKG_PUMB = "com.fuib.android.spot.online"
    const val PKG_SENSE = "ua.alfabank.mobile.android"
    const val PKG_ABANK = "com.abank.app24"
    const val PKG_OSCHAD = "ua.oschadbank.online"
    const val PKG_UKRSIB = "com.ukrsibbank.client.android"
    const val PKG_IZI = "ua.izibank.app"

    const val SOURCE_MONO = "monobank"
    const val SOURCE_PRIVAT = "privat24"
    const val SOURCE_WALLET = "google_wallet"
    const val SOURCE_PUMB = "pumb"
    const val SOURCE_SENSE = "sense"
    const val SOURCE_ABANK = "abank"
    const val SOURCE_OSCHAD = "oschad"
    const val SOURCE_UKRSIB = "ukrsib"
    const val SOURCE_IZI = "izibank"

    /** Які застосунки слухаємо. */
    val SOURCES: Map<String, String> = mapOf(
        PKG_MONO to SOURCE_MONO,
        PKG_PRIVAT to SOURCE_PRIVAT,
        PKG_WALLET to SOURCE_WALLET,
        PKG_GPAY_LEGACY to SOURCE_WALLET,
        PKG_PUMB to SOURCE_PUMB,
        PKG_SENSE to SOURCE_SENSE,
        PKG_ABANK to SOURCE_ABANK,
        PKG_OSCHAD to SOURCE_OSCHAD,
        PKG_UKRSIB to SOURCE_UKRSIB,
        PKG_IZI to SOURCE_IZI
    )

    // Сума у гривнях після або перед валютою:
    // 30.00₴, 30,00 UAH, 1 250,50 грн, -86.40 ₴, ₴30.00, (540.20 ₴)
    private val uahAmountRegex = Regex(
        """(?iu)([+\-−–]?)\s*(?:(?:₴|грн\.?|UAH)\s*(\d{1,3}(?:[\s\u00A0']\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)|(\d{1,3}(?:[\s\u00A0']\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:₴|грн\.?|UAH))"""
    )

    // Іноземні суми (наприклад "$12.99", "10.00 EUR", "€5,00"), які треба прибирати з назви мерчанта
    private val foreignAmountRegex = Regex(
        """(?iu)[+\-−–]?\s*(?:(?:\$|€|£|USD|EUR|PLN|GBP)\s*\d+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?\s*(?:\$|€|£|USD|EUR|PLN|GBP))"""
    )

    // Суми, перед якими стоїть одне з цих слів (на тому ж рядку), не є сумою самої витрати
    private val skipBefore = listOf(
        "залишок", "баланс", "доступно", "кешбек", "кешбэк", "бонус", "ліміт",
        "комісія", "комісії", "курс", "заборгованість", "борг",
        "balance", "available", "cashback", "limit", "fee", "rate"
    )

    // Надходження та поповнення (не рахуємо витратою)
    private val incomeHints = listOf(
        "поповнення", "зарахування", "зараховано", "надходження", "отримано",
        "повернення", "переказ від", "відсотки на залишок", "нараховано відсотки",
        "нараховано кешбек", "виведено кешбек", "виплата кешбеку", "скасування покупки",
        "refund", "received", "deposit", "top-up", "top up", "incoming", "credited"
    )

    // Внутрішні перекази на власну Банку / конверт / депозит (щоб не списувалося як витрата двічі з відкладеннями)
    private val internalSavingsHints = listOf(
        "поповнення банки", "переказ на банку", "округлення залишку", "зняття з банки",
        "відкриття депозиту", "поповнення депозиту"
    )

    // Відхилені операції, 3DS-коди, інформаційні та рекламні пуші
    private val ignoreHints = listOf(
        "відхилено", "відмова", "скасовано", "скасування", "відміна", "відмінено",
        "недостатньо коштів", "перевищено ліміт", "ліміт на інтернет", "інтернет-ліміт",
        "помилка", "не вдалося", "неуспішн", "заблоковано",
        "підтвердіть", "підтвердження", "код підтвердження", "одноразовий код", "пароль", "3ds", "3-d secure",
        "кредитний ліміт", "ліміт збільшено", "ліміт змінено", "обов'язковий платіж", "мінімальний платіж",
        "виписка", "курс валют", "акція", "пропозиція", "оберіть категорії кешбеку", "кешбек на цей місяць",
        "запит на оплату", "рахунок на оплату", "очікує підтвердження",
        "declined", "canceled", "cancelled", "failed", "insufficient", "verification code",
        "confirm payment", "credit limit", "statement"
    )

    // Явні маркери витрати (якщо сума не в заголовку і без мінуса)
    private val expenseHints = listOf(
        "списання", "списано", "оплата", "оплачено", "покупка", "купівля",
        "знято", "зняття", "витрата", "платіж", "переказ", "відправлено",
        "оплата частинами", "миттєва розстрочка", "автосписання", "підписка",
        "with ", "paid ", "payment", "purchase", "за допомогою", "карткою", "з картки"
    )

    // Рядки з додатковою інформацією, які не є назвою магазину/мерчанта
    private val skipLinePrefixes = listOf(
        "залишок", "баланс", "доступно", "власні кошти", "кредитні кошти",
        "кешбек", "кешбэк", "бонус", "комісія", "курс",
        "картка", "карти", "з картки", "рахунок",
        "balance", "available", "cashback", "card", "fee", "rate"
    )

    // Назви самих застосунків у заголовках, які не потрібно підставляти як мерчанта
    private val genericTitles = setOf(
        "monobank", "mono", "privat24", "приват24", "приватбанк",
        "google wallet", "гаманець", "google pay", "gpay",
        "пумб", "pumb", "sense", "sense bank", "sense superapp",
        "а-банк", "abank", "абанк24", "ощад", "ощад 24/7", "oschad",
        "ukrsib", "ukrsib online", "izibank", "izi"
    )

    private val noise = Regex(
        "(?iu)списання|списано|оплата|оплачено|покупка|купівля|знято|зняття|витрата|платіж|" +
            "успішн[аоий]|операція|транзакція|" +
            "(?:за допомогою|with)\\s+[^\\n,;]+|" +
            "картк(?:а|и|ою)|з картки|рахунок|" +
            "\\*+\\s*\\d{4}|[•·.]{2,}\\s*\\d{4}|\\d{4}\\*+\\d{4}|" +
            "(?:залишок|баланс|доступно|кешбек|кешбэк|бонус|комісія|курс)\\s*:?.*"
    )

    // Службові префікси еквайрингу у Google Wallet / банківських виписках (GERC *METRO-KYIV, LIQPAY*...)
    private val acquirerPrefix = Regex(
        """(?iu)^(?:(?:gerc|liqpay|wayforpay|wfp|portmone|ipay|fondy|plata|mono|tranzzo|easypay|paypong|upc|tas)\s*[*×·•\-]\s*|fop\s+|фоп\s+)"""
    )

    // Емодзі та декоративні символи на початку заголовків monobank («🚕 30.00₴», «🛒 Сільпо»)
    private val leadingSymbols = Regex("""^[^\p{L}\p{N}]+""")

    fun parse(pkg: String, title: String, text: String): ParsedTx? {
        val source = SOURCES[pkg] ?: return null
        val normTitle = title.trim()
        val normText = text.trim()
        if (normTitle.isEmpty() && normText.isEmpty()) return null

        val full = "$normTitle\n$normText"
        val lower = full.lowercase(Locale.ROOT)

        // 1. Відсіюємо надходження, скасування, відмови, коди підтвердження та внутрішні Банки
        if (incomeHints.any { lower.contains(it) } ||
            ignoreHints.any { lower.contains(it) } ||
            internalSavingsHints.any { lower.contains(it) }
        ) {
            return null
        }

        // 2. Шукаємо всі суми у гривнях, пропускаючи залишок / баланс / кешбек / комісію / ліміт
        val allUahMatches = uahAmountRegex.findAll(full).toList()
        val match = allUahMatches.firstOrNull { m ->
            val end = m.range.first.coerceAtMost(lower.length)
            // Беремо контекст лише з поточного рядка перед сумою, щоб слово «Залишок» з іншого рядка не заважало
            val lineStart = lower.lastIndexOf('\n', (end - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
            val windowStart = maxOf(lineStart, end - 30)
            val beforeOnLine = lower.substring(windowStart, end)

            // Також перевіряємо, чи весь цей рядок не починається зі слова «Залишок / Кешбек / Баланс»
            val fullLinePrefix = lower.substring(lineStart, end).trimStart()
            skipBefore.none { beforeOnLine.contains(it) || fullLinePrefix.startsWith(it) }
        } ?: return null

        val sign = match.groupValues[1]
        if (sign == "+") return null

        // Перевіряємо, чи немає явного «+» безпосередньо перед дужкою або валютою, напр. «+$10 (+415.00 ₴)»
        val charBefore = full.getOrNull(match.range.first - 1)
        if (charBefore == '+') return null

        val rawNumber = match.groupValues[2].ifEmpty { match.groupValues[3] }
        val amount = toKopecks(rawNumber) ?: return null
        if (amount <= 0) return null

        val hasMinus = sign.isNotEmpty()
        val amountInTitle = match.range.first < normTitle.length
        val hasExpenseHint = expenseHints.any { lower.contains(it) }
        val hasCardMask = full.contains("••") || full.contains("**") || Regex("""\*\d{4}""").containsMatchIn(full)
        val hasBalanceContext = lower.contains("залишок") || lower.contains("баланс") ||
            lower.contains("доступно") || lower.contains("balance")

        val isWalletPkg = pkg == PKG_WALLET || pkg == PKG_GPAY_LEGACY

        // 3. Визначаємо, чи це дійсно витрата, враховуючи всі варіанти пушів без слова «оплата» і без «-»
        val isExpense = when {
            isWalletPkg ->
                hasMinus || hasExpenseHint || hasCardMask || (normTitle.isNotBlank() && !amountInTitle)
            else ->
                // У банках (monobank, Privat24, ПУМБ, Sense, А-Банк та ін.) пуш про покупку може бути:
                // а) зі знаком «-»: «-150.00 грн»
                // б) зі словами «оплата/списання/покупка/переказ...»
                // в) сума в заголовку + магазин у тексті: «🚕 30.00₴» / «Київське метро»
                // г) магазин у заголовку + сума першим рядком у тексті: «Сільпо» / «245.80 ₴\nЗалишок: ...»
                // д) сума + згадка маски картки або залишку після операції
                hasMinus ||
                    hasExpenseHint ||
                    (amountInTitle && normText.isNotBlank()) ||
                    (!amountInTitle && isMerchantTitle(normTitle) && normText.isNotBlank()) ||
                    hasCardMask ||
                    hasBalanceContext
        }
        if (!isExpense) return null

        val merchant = if (isWalletPkg) {
            extractWalletMerchant(normTitle, normText, allUahMatches)
        } else {
            extractBankMerchant(normTitle, normText, allUahMatches)
        }
        return ParsedTx(amount, merchant, source)
    }

    private fun isMerchantTitle(title: String): Boolean {
        val cleaned = clean(leadingSymbols.replace(title, ""))
        if (cleaned.isBlank()) return false
        return cleaned.lowercase(Locale.ROOT) !in genericTitles
    }

    private fun toKopecks(raw: String): Long? {
        val clean = raw.replace(Regex("[\\s\\u00A0']"), "").replace(',', '.')
        return clean.toBigDecimalOrNull()
            ?.multiply(BigDecimal(100))
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()
    }

    private fun extractWalletMerchant(title: String, text: String, matches: List<MatchResult>): String {
        var t = title
        matches.forEach { t = t.replace(it.value, " ") }
        t = foreignAmountRegex.replace(t, " ")
        val fromTitle = cleanMerchant(t)
        if (fromTitle.isNotBlank() && fromTitle.lowercase(Locale.ROOT) !in genericTitles) {
            return fromTitle
        }
        return extractBankMerchant(title, text, matches)
    }

    // Витягує чисту назву магазину/отримувача з тексту або заголовка пуша
    private fun extractBankMerchant(title: String, text: String, matches: List<MatchResult>): String {
        val candidateLines = text.lines()
            .map { it.trim() }
            .filter { line ->
                val l = line.lowercase(Locale.ROOT)
                line.isNotBlank() && skipLinePrefixes.none { l.startsWith(it) }
            }

        for (line in candidateLines) {
            val cleanedLine = stripAmountsAndNoise(line, matches)
            if (cleanedLine.isNotBlank() && cleanedLine.lowercase(Locale.ROOT) !in genericTitles) {
                return cleanedLine
            }
        }

        val cleanedTitle = stripAmountsAndNoise(title, matches)
        if (cleanedTitle.isNotBlank() && cleanedTitle.lowercase(Locale.ROOT) !in genericTitles) {
            return cleanedTitle
        }

        return "Оплата"
    }

    private fun stripAmountsAndNoise(input: String, matches: List<MatchResult>): String {
        var s = input
        matches.forEach { s = s.replace(it.value, " ") }
        s = uahAmountRegex.replace(s, " ")
        s = foreignAmountRegex.replace(s, " ")
        s = noise.replace(s, " ")
        // Порожні дужки після видалення еквіваленту суми, напр. «Spotify ( )»
        s = s.replace(Regex("""\(\s*\)"""), " ")
        return cleanMerchant(s)
    }

    private fun cleanMerchant(raw: String): String {
        var s = leadingSymbols.replace(raw.trim(), "")
        // Прибираємо багатокрапку в кінці скорочених пушів («Київське метро…» -> «Київське метро»)
        s = s.replace("…", " ").replace("...", " ")
        val withoutAcquirer = acquirerPrefix.replace(s, "").trim()
        if (withoutAcquirer.length >= 2) {
            s = withoutAcquirer
        }
        return clean(s)
    }

    private fun clean(s: String): String =
        s.replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', ':', ';', '-', '–', '—', '•', '·', '*', '/', '\\', '(', ')', '«', '»', '"')
}
