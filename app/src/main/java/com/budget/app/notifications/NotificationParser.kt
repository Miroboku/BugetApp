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
 * Розбирає пуші про витрати під усі типові життєві сценарії в Україні:
 * 1. Оплата в терміналі / NFC (monobank, Privat24, Google Wallet, ПУМБ, Sense, А-Банк, Ощад, Укрсиб, izi, Райф, НоваПей)
 * 2. Інтернет-оплати та автосписання підписок (у гривні й у валюті з гривневим еквівалентом)
 * 3. Перекази з картки на картку / за IBAN / за реквізитами (з комісією або без)
 * 4. Зняття готівки в банкоматах та на касі
 * 5. Оплата комуналки, мобільного, інтернету, штрафів, податків
 * 6. Списання за «Оплатою частинами», «Покупкою частинами», «Миттєвою розстрочкою» та кредитами
 * 7. Витрати з додатковим нарахуванням кешбеку або бонусів в одному пуші (кешбек НЕ блокує розпізнавання витрати!)
 */
object NotificationParser {

    const val PKG_MONO = "com.ftband.mono"
    const val PKG_PRIVAT = "ua.privatbank.ap24"
    const val PKG_WALLET = "com.google.android.apps.walletnfcrel"
    const val PKG_GPAY_LEGACY = "com.google.android.apps.nbu.paisa.user"
    const val PKG_GMS = "com.google.android.gms" // інколи Google Pay шле NFC-чеки через Google Play Services
    const val PKG_PUMB = "com.fuib.android.spot.online"
    const val PKG_SENSE = "ua.alfabank.mobile.android"
    const val PKG_ABANK = "com.abank.app24"
    const val PKG_OSCHAD = "ua.oschadbank.online"
    const val PKG_UKRSIB = "com.ukrsibbank.client.android"
    const val PKG_IZI = "ua.izibank.app"
    const val PKG_RAIF = "ua.aval.my"
    const val PKG_NOVAPAY = "ua.novapay.app"

    const val SOURCE_MONO = "monobank"
    const val SOURCE_PRIVAT = "privat24"
    const val SOURCE_WALLET = "google_wallet"
    const val SOURCE_PUMB = "pumb"
    const val SOURCE_SENSE = "sense"
    const val SOURCE_ABANK = "abank"
    const val SOURCE_OSCHAD = "oschad"
    const val SOURCE_UKRSIB = "ukrsib"
    const val SOURCE_IZI = "izibank"
    const val SOURCE_RAIF = "raiffeisen"
    const val SOURCE_NOVAPAY = "novapay"

    /** Які застосунки слухаємо. */
    val SOURCES: Map<String, String> = mapOf(
        PKG_MONO to SOURCE_MONO,
        PKG_PRIVAT to SOURCE_PRIVAT,
        PKG_WALLET to SOURCE_WALLET,
        PKG_GPAY_LEGACY to SOURCE_WALLET,
        PKG_GMS to SOURCE_WALLET,
        PKG_PUMB to SOURCE_PUMB,
        PKG_SENSE to SOURCE_SENSE,
        PKG_ABANK to SOURCE_ABANK,
        PKG_OSCHAD to SOURCE_OSCHAD,
        PKG_UKRSIB to SOURCE_UKRSIB,
        PKG_IZI to SOURCE_IZI,
        PKG_RAIF to SOURCE_RAIF,
        PKG_NOVAPAY to SOURCE_NOVAPAY
    )

    // Усі Unicode-пробіли (звичайний, NBSP \u00A0, вузький NBSP \u202F, тонкий \u2009, апостроф)
    private const val SPACE_CLASS = """[\s\u00A0\u202F\u2007\u2009']"""

    // Варіанти позначення гривні в пушах: ₴, грн, грн., UAH, ГРН
    private const val UAH_UNIT = """(?:₴|грн\.?|UAH)"""

    // Число суми: «1 250,50», «24 000», «30.00», «85»
    private const val NUM_PATTERN = """(?:\d{1,3}(?:$SPACE_CLASS+\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)"""

    // Сума у гривнях після або перед валютою:
    // 30.00₴, 30,00 UAH, 1 250,50 грн, -86.40 ₴, −300 грн, ₴30.00, UAH 150.00
    private val uahAmountRegex = Regex(
        """(?iu)([+\-−–—]?)\s*(?:$UAH_UNIT\s*($NUM_PATTERN)|($NUM_PATTERN)\s*$UAH_UNIT)"""
    )

    // Іноземні суми ("$12.99", "10.00 EUR", "€5,00", "45.00 PLN") — для очищення назви мерчанта
    private val foreignAmountRegex = Regex(
        """(?iu)[+\-−–—]?\s*(?:(?:\$|€|£|zł|USD|EUR|PLN|GBP|CHF|CZK)\s*$NUM_PATTERN|$NUM_PATTERN\s*(?:\$|€|£|zł|USD|EUR|PLN|GBP|CHF|CZK))"""
    )

    // Слова перед сумою на ТОМУ Ж фрагменті, які означають, що ця сума — не сама покупка, а залишок/кешбек/ліміт
    private val skipBefore = listOf(
        "залишок", "баланс", "доступно", "на рахунку", "власні кошти", "кредитні кошти",
        "кешбек", "кешбэк", "бонус", "нараховано", "ліміт",
        "комісія", "комісії", "курс", "заборгованість", "борг",
        "balance", "available", "cashback", "limit", "fee", "rate"
    )

    // --- ПОДІЇ НАДХОДЖЕННЯ КОШТІВ (ігноруємо як витрату) ---
    // ВАЖЛИВО: «поповнення мобільного» або «нараховано кешбек 4.92 ₴» у пуші про покупку НЕ є поповненням картки!
    // Примітка: у Java/Android Regex використовуємо (?iuU) (UNICODE_CHARACTER_CLASS), щоб \b і \s працювали з кирилицею.
    private val pureIncomeRegex = Regex(
        "(?iuU)(?:" +
            "поповнення\\s+(?:картк|рахунк|баланс|від\\b)|" +
            "^\\s*поповнення\\b(?!\\s*(?:мобільн|телефон|київстар|kyivstar|vodafone|водафон|lifecell|лайф|інтернет|банки|депозит))|" +
            "\\bзарахування\\b|\\bзараховано\\b|\\bнадходження\\b|" +
            "\\bотримано\\s+(?:переказ|кошти|платіж|\\d)|" +
            "\\bпереказ\\s+від\\b|\\bвід\\s*:\\s*|" +
            "\\bповернення\\s+(?:коштів|покупки|оплати|товару|:)|^\\s*повернення\\b|" +
            "\\bскасування\\s+(?:покупки|оплати|операції)|" +
            "\\bвідсотки\\s+на\\s+залишок|\\bвиплата\\s+кешбеку|\\bвиведено\\s+кешбек|" +
            "\\bзарплата\\b|\\bстипендія\\b|\\bпенсія\\b|\\bсоцвиплат|" +
            "\\brefund\\b|\\breceived\\s+from\\b|\\bdeposit\\s+from\\b|\\btop[- ]?up\\s+from\\b|\\bcredited\\b" +
            ")"
    )

    // Внутрішні перекази на власну Банку / Конверт / Скарбничку / Депозит (це заощадження, а не витрата)
    private val internalSavingsHints = listOf(
        "поповнення банки", "переказ на банку", "округлення залишку", "зняття з банки",
        "поповнення конверта", "скарбничк", "відкриття депозиту", "поповнення депозиту"
    )

    // Відхилені операції, 3DS-підтвердження (коли списання ще НЕ відбулося), реклама та інфо-пуші
    private val ignoreHints = listOf(
        "відхилено", "відмова", "відмовлено", "не проведено",
        "недостатньо коштів", "перевищено ліміт", "ліміт на інтернет", "інтернет-ліміт", "підвищте ліміт",
        "помилка оплати", "не вдалося списати", "неуспішн", "заблоковано",
        "підтвердіть", "підтвердження оплати", "код підтвердження", "одноразовий код", "нікому не повідомляйте",
        "пароль підтвердження", "3ds", "3-d secure",
        "кредитний ліміт змінено", "кредитний ліміт збільшено", "доступний ліміт розстрочки",
        "нагадування про платіж", "обов'язковий платіж до", "мінімальний платіж до",
        "виписка за", "курс валют", "оберіть категорії кешбеку", "кешбек на цей місяць",
        "запит на оплату", "виставлено рахунок", "очікує підтвердження",
        "declined", "payment failed", "insufficient funds", "verification code",
        "confirm payment", "do not share this code"
    )

    // Явні ознаки списання під різні події:
    // POS/NFC, інтернет, P2P переказ, IBAN, готівка, комуналка, мобільний, підписка, частинами, кредит, комісія
    private val expenseHints = listOf(
        "списання", "списано", "оплата", "оплачено", "покупка", "купівля", "розрахунок",
        "знято", "зняття", "готівк", "банкомат", "atm",
        "витрата", "платіж", "комунал", "поповнення мобільного", "поповнення телефону",
        "переказ на", "переказ з", "переказ за", "переказ коштів", "відправлено", "одержувач", "отримувач",
        "оплата частинами", "покупка частинами", "миттєва розстрочка", "платіж за кредитом", "погашення кредиту",
        "автосписання", "автоплатіж", "регулярний платіж", "підписка",
        "with ", "paid ", "payment", "purchase", "withdrawal", "sent to",
        "за допомогою", "карткою", "з картки", "з рахунку"
    )

    // Рядки з додатковою інформацією, які не є назвою магазину/мерчанта
    private val skipLinePrefixes = listOf(
        "залишок", "баланс", "доступно", "на рахунку", "власні кошти", "кредитні кошти",
        "кешбек", "кешбэк", "нараховано кешбек", "бонус", "комісія", "курс",
        "картка", "карти", "з картки", "рахунок",
        "balance", "available", "cashback", "card", "fee", "rate"
    )

    // Назви самих застосунків у заголовках, які не потрібно підставляти як мерчанта
    private val genericTitles = setOf(
        "monobank", "mono", "privat24", "приват24", "приватбанк",
        "google wallet", "гаманець", "google pay", "gpay", "google play services",
        "пумб", "pumb", "пумб online", "sense", "sense bank", "sense superapp",
        "а-банк", "abank", "абанк24", "ощад", "ощад 24/7", "oschad", "ощадбанк",
        "ukrsib", "ukrsib online", "izibank", "izi", "raiffeisen", "райффайзен", "myraif",
        "novapay", "новапей", "операція за карткою", "транзакція"
    )

    private val noise = Regex(
        "(?iuU)\\b(?:списання|списано|оплачено|розрахунок|знято|зняття|витрата)\\b|" +
            "\\b(?:оплата|покупка|купівля)\\b(?!\\s+частинами)|" +
            "\\bплатіж\\b(?!\\s+(?:\\d|за\\b))|" +
            "\\b(?:успішн[аоийі]|операція|транзакція)\\b|" +
            "(?:за допомогою|with)\\s+[^\\n,;]+|" +
            "\\b(?:картк(?:а|и|ою|у)|з\\s+картки|з\\s+рахунку|рахунок)\\b|" +
            "UA\\d{2}[0-9A-Z]{15,27}|" +
            "\\d{4}[\\s*•·]+\\d{4}|\\*+\\s*\\d{4}|[•·.]{2,}\\s*\\d{4}|" +
            "(?:залишок|баланс|доступно|на\\s+рахунку|кешбек|кешбэк|нараховано\\s+кешбек[^,\\n]*|бонус|комісія|курс|власні\\s+кошти|кредитні\\s+кошти)\\s*:?.*"
    )

    // Службові префікси еквайрингу у Google Wallet / банківських виписках (GERC *METRO-KYIV, LIQPAY*, WOG*...)
    private val acquirerPrefix = Regex(
        """(?iuU)^(?:(?:gerc|liqpay|wayforpay|wfp|portmone|ipay|fondy|plata|mono|tranzzo|easypay|paypong|upc|tas|hutko|platon)\s*[*×·•\-/]\s*|fop\s+|фоп\s+|тов\s+|пп\s+)"""
    )

    // Коди міст/країн у кінці POS-термінальних назв («AROMA KAVA KYIV UA» -> «AROMA KAVA»)
    private val posLocationSuffix = Regex("""(?iuU)(?:\s+(?:KYIV|KIEV|LVIV|ODESA|ODESSA|DNIPRO|KHARKIV|VINNYTSIA|POLTAVA|ZAPORIZHZHIA))?\s+(?:UA|UKR)\s*$""")

    // Емодзі та декоративні символи на початку заголовків monobank («🚕 30.00₴», «🛒 Сільпо»)
    private val leadingSymbols = Regex("""^[^\p{L}\p{N}+]+""")

    fun parse(pkg: String, title: String, text: String): ParsedTx? {
        val source = SOURCES[pkg] ?: return null
        val normTitle = sanitizeSpaces(title).trim()
        val normText = sanitizeSpaces(text).trim()
        if (normTitle.isEmpty() && normText.isEmpty()) return null

        // Для пакету Google Play Services приймаємо ЛИШЕ NFC-чеки оплати Google Pay/Wallet, а не інші системні пуші GMS
        if (pkg == PKG_GMS && !looksLikeWalletReceipt(normTitle, normText)) return null

        val full = "$normTitle\n$normText"
        val lower = full.lowercase(Locale.ROOT)

        // 1. Перевіряємо відмови, 3DS-коди та внутрішні Банки/Конверти
        if (ignoreHints.any { lower.contains(it) } || internalSavingsHints.any { lower.contains(it) }) {
            return null
        }

        // Якщо немає явного маркера списання зі знаком «-», відсіюємо поповнення/зарахування/повернення
        val hasExplicitExpensePhrase = lower.contains("списання") || lower.contains("списано") ||
            lower.contains("оплата ") || lower.contains("покупка ") || lower.contains("переказ на ") ||
            lower.contains("поповнення мобільного") || lower.contains("поповнення телефону")
        if (!hasExplicitExpensePhrase && pureIncomeRegex.containsMatchIn(full)) {
            return null
        }

        // 2. Знаходимо суму операції у гривнях, пропускаючи суми залишку, кешбеку, комісії та ліміту
        val allUahMatches = uahAmountRegex.findAll(full).toList()
        val match = allUahMatches.firstOrNull { m -> !isNonExpenseAmountContext(full, lower, m) }
            ?: return null

        val sign = match.groupValues[1]
        if (sign == "+") return null

        // Перевіряємо, чи немає «+» перед відкриваючою дужкою або пробілом перед сумою: «+$10 (+415.00 ₴)» / «+ 500 ₴»
        val idxBefore = (match.range.first - 1).coerceAtLeast(0)
        val prefixChars = full.substring((match.range.first - 3).coerceAtLeast(0), match.range.first)
        if (full.getOrNull(idxBefore) == '+' || prefixChars.contains('+')) return null

        // Перевіряємо, чи заголовок сам по собі не починається з «+» (напр. «💰 +500.00₴»)
        val strippedTitle = leadingSymbols.replace(normTitle, "")
        if (strippedTitle.startsWith("+")) return null

        val rawNumber = match.groupValues[2].ifEmpty { match.groupValues[3] }
        val amount = toKopecks(rawNumber) ?: return null
        if (amount <= 0) return null

        val hasMinus = sign.isNotEmpty()
        val amountInTitle = match.range.first < normTitle.length
        val hasExpenseHint = expenseHints.any { lower.contains(it) }
        val hasCardMask = full.contains("••") || full.contains("**") ||
            Regex("""(?:\*|\bкартк\S*\s+)\d{4}""", RegexOption.IGNORE_CASE).containsMatchIn(full)
        val hasBalanceContext = lower.contains("залишок") || lower.contains("баланс") ||
            lower.contains("доступно") || lower.contains("balance") || lower.contains("кешбек")

        val isWalletPkg = pkg == PKG_WALLET || pkg == PKG_GPAY_LEGACY || pkg == PKG_GMS

        // 3. Визначаємо, чи це витрата під усі можливі формати пушів:
        // - POS / NFC без слова «оплата» і без мінуса («🚕 30.00₴» / «Київське метро»)
        // - Мерчант у заголовку, сума в тексті («🛒 АТБ» / «189.00 ₴»)
        // - Списання з «-», зі словами «оплата/списання/зняття/переказ/платіж/частинами/підписка»
        // - Однорядковий чек банку із залишком або маскою картки («150.00 грн Сільпо Картка *1234»)
        val isExpense = when {
            isWalletPkg ->
                hasMinus || hasExpenseHint || hasCardMask || (normTitle.isNotBlank() && !amountInTitle)
            else ->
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

    /**
     * Перевіряє, чи знайдена сума належить до поля «Залишок / Баланс / Кешбек / Комісія / Ліміт»,
     * працюючи коректно навіть коли весь пуш записаний В ОДИН РЯДОК через крапки або крапку з комою:
     * напр. «Оплата 150.00 грн. Сільпо. Кешбек 3.00 грн. Залишок 5 000.00 грн».
     */
    private fun isNonExpenseAmountContext(full: String, lower: String, m: MatchResult): Boolean {
        val end = m.range.first.coerceAtMost(lower.length)
        // Межа поточного речення/сегмента: перенос рядка, крапка з пробілом, крапка з комою, вертикальна риска або «•»
        var clauseStart = 0
        for (i in (end - 1) downTo 0) {
            val ch = full[i]
            if (ch == '\n' || ch == ';' || ch == '|' || ch == '•') {
                clauseStart = i + 1
                break
            }
            if (ch == '.' && (i + 1 >= full.length || full[i + 1].isWhitespace())) {
                clauseStart = i + 1
                break
            }
        }
        val clauseBefore = lower.substring(clauseStart, end).trimStart()
        val nearWindow = lower.substring(maxOf(clauseStart, end - 32), end)
        return skipBefore.any { word ->
            nearWindow.contains(word) || clauseBefore.startsWith(word)
        }
    }

    private fun looksLikeWalletReceipt(title: String, text: String): Boolean {
        val lowerText = text.lowercase(Locale.ROOT)
        return title.isNotBlank() &&
            uahAmountRegex.containsMatchIn(text) &&
            (text.contains("••") || lowerText.contains("with ") || lowerText.contains("за допомогою"))
    }

    private fun sanitizeSpaces(s: String): String =
        s.replace('\u00A0', ' ')
            .replace('\u202F', ' ')
            .replace('\u2009', ' ')
            .replace('\u2007', ' ')

    private fun isMerchantTitle(title: String): Boolean {
        val cleaned = clean(leadingSymbols.replace(title, ""))
        if (cleaned.isBlank()) return false
        return cleaned.lowercase(Locale.ROOT) !in genericTitles
    }

    private fun toKopecks(raw: String): Long? {
        val clean = raw.replace(Regex(SPACE_CLASS), "").replace(',', '.')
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

    // Витягує чисту назву магазину / послуги / отримувача з тексту або заголовка пуша
    private fun extractBankMerchant(title: String, text: String, matches: List<MatchResult>): String {
        // Розбиваємо як за переносами рядків, так і за « • » / « | », якщо банк склеїв пуш в один рядок
        val rawSegments = text.lines()
            .flatMap { line -> line.split(" | ", " • ") }
            .map { it.trim() }
            .filter { seg ->
                val l = seg.lowercase(Locale.ROOT)
                seg.isNotBlank() && skipLinePrefixes.none { l.startsWith(it) }
            }

        for (seg in rawSegments) {
            val cleanedSeg = stripAmountsAndNoise(seg, matches)
            if (cleanedSeg.isNotBlank() && cleanedSeg.lowercase(Locale.ROOT) !in genericTitles) {
                return mapSpecialEventLabel(cleanedSeg, "$title\n$text")
            }
        }

        val cleanedTitle = stripAmountsAndNoise(title, matches)
        if (cleanedTitle.isNotBlank() && cleanedTitle.lowercase(Locale.ROOT) !in genericTitles) {
            return mapSpecialEventLabel(cleanedTitle, "$title\n$text")
        }

        return fallbackEventName("$title\n$text")
    }

    private fun mapSpecialEventLabel(candidate: String, full: String): String {
        val lower = full.lowercase(Locale.ROOT)
        // Якщо після очищення лишилось надто загальне слово типу «Готівка» або «Банкомат» — робимо читабельним
        if (candidate.length <= 2) return fallbackEventName(full)
        if ((lower.contains("зняття готівки") || lower.contains("банкомат")) &&
            candidate.lowercase(Locale.ROOT) in setOf("готівки", "готівка", "банкомат", "в банкоматі")
        ) {
            return "Зняття готівки"
        }
        return candidate
    }

    private fun fallbackEventName(full: String): String {
        val lower = full.lowercase(Locale.ROOT)
        return when {
            lower.contains("зняття") || lower.contains("готівк") || lower.contains("банкомат") || lower.contains("atm") ->
                "Зняття готівки"
            lower.contains("оплата частинами") || lower.contains("покупка частинами") || lower.contains("розстрочк") ->
                "Оплата частинами"
            lower.contains("поповнення мобільного") || lower.contains("поповнення телефону") ->
                "Поповнення мобільного"
            lower.contains("комунал") ->
                "Комунальні послуги"
            lower.contains("переказ") ->
                "Переказ з картки"
            else ->
                "Оплата"
        }
    }

    private fun stripAmountsAndNoise(input: String, matches: List<MatchResult>): String {
        var s = input
        matches.forEach { s = s.replace(it.value, " ") }
        s = uahAmountRegex.replace(s, " ")
        s = foreignAmountRegex.replace(s, " ")
        s = noise.replace(s, " ")
        s = s.replace(Regex("""\(\s*\)"""), " ")
        return cleanMerchant(s)
    }

    private fun cleanMerchant(raw: String): String {
        var s = leadingSymbols.replace(raw.trim(), "")
        s = s.replace("…", " ").replace("...", " ")
        val withoutAcquirer = acquirerPrefix.replace(s, "").trim()
        if (withoutAcquirer.length >= 2) {
            s = withoutAcquirer
        }
        val withoutCountry = posLocationSuffix.replace(s, "").trim()
        if (withoutCountry.length >= 3) {
            s = withoutCountry
        }
        return clean(s)
    }

    private fun clean(s: String): String {
        val trimmed = s.replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', ':', ';', '-', '–', '—', '•', '·', '*', '/', '\\', '«', '»', '"')
        // Прибираємо зовнішні дужки лише якщо одна з них залишилась непарною на краю рядка
        val openCount = trimmed.count { it == '(' }
        val closeCount = trimmed.count { it == ')' }
        return if (openCount != closeCount) {
            trimmed.trim('(', ')', ' ')
        } else {
            trimmed
        }
    }
}
