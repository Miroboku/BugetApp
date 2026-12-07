package com.budget.app.domain

import com.budget.app.data.BudgetDao
import com.budget.app.data.RuleEntity

class Categorizer(private val dao: BudgetDao) {

    // Стартовий словник: ключове слово мерчанта -> назва категорії
    private val defaults: Map<String, String> = mapOf(
        // Проїзд / транспорт / пальне
        "метро" to "Проїзд", "метрополітен" to "Проїзд", "metro-kyiv" to "Проїзд",
        "metro kyiv" to "Проїзд", "kyiv metro" to "Проїзд", "київпастранс" to "Проїзд",
        "kyivpastrans" to "Проїзд", "київ цифровий" to "Проїзд", "kyiv digital" to "Проїзд",
        "easyway" to "Проїзд", "uklon" to "Проїзд", "bolt" to "Проїзд", "uber" to "Проїзд",
        "hopa" to "Проїзд", "хопа" to "Проїзд", "укрзалізниця" to "Проїзд", "uz.gov" to "Проїзд",
        "маршрутк" to "Проїзд", "транспорт" to "Проїзд", "okko" to "Проїзд", "окко" to "Проїзд",
        "wog" to "Проїзд", "soccar" to "Проїзд", "socar" to "Проїзд", "укрнафта" to "Проїзд",
        // Їжа / супермаркети / доставка
        "сільпо" to "Їжа", "silpo" to "Їжа", "атб" to "Їжа", "atb" to "Їжа",
        "novus" to "Їжа", "новус" to "Їжа", "фора" to "Їжа", "fora" to "Їжа",
        "varus" to "Їжа", "варус" to "Їжа", "ашан" to "Їжа", "auchan" to "Їжа",
        "метро кеш" to "Їжа", "велика кишеня" to "Їжа", "велмарт" to "Їжа",
        "рукавичка" to "Їжа", "близенько" to "Їжа", "таврія" to "Їжа", "копійка" to "Їжа",
        "галя балувана" to "Їжа", "м'ясомаркет" to "Їжа", "glovo" to "Їжа", "глово" to "Їжа",
        "bolt food" to "Їжа", "mcdonald" to "Їжа", "макдональдз" to "Їжа", "kfc" to "Їжа",
        "пузата хата" to "Їжа", "супермаркет" to "Їжа", "продукти" to "Їжа", "маркет" to "Їжа",
        // Кредити / розстрочка
        "кредит" to "Кредити", "погашення" to "Кредити", "оплата частинами" to "Кредити",
        "покупка частинами" to "Кредити", "розстрочка" to "Кредити",
        // Відпочинок / підписки
        "кіно" to "Відпочинок", "cinema" to "Відпочинок", "multiplex" to "Відпочинок",
        "планета кіно" to "Відпочинок", "steam" to "Відпочинок", "playstation" to "Відпочинок",
        "netflix" to "Відпочинок", "spotify" to "Відпочинок", "youtube" to "Відпочинок",
        "megogo" to "Відпочинок", "apple.com/bill" to "Відпочинок", "google play" to "Відпочинок",
        "patreon" to "Відпочинок", "chatgpt" to "Відпочинок", "openai" to "Відпочинок",
        "telegram" to "Відпочинок", "боулінг" to "Відпочинок", "театр" to "Відпочинок",
        // Кафе (якщо категорію додано)
        "кав'ярня" to "Кафе", "кафе" to "Кафе", "coffee" to "Кафе", "aroma kava" to "Кафе",
        "lviv croissants" to "Кафе", "круасан" to "Кафе",
        // Покупки
        "rozetka" to "Покупки", "розетка" to "Покупки", "prom" to "Покупки",
        "епіцентр" to "Покупки", "epicentr" to "Покупки", "comfy" to "Покупки",
        "фокстрот" to "Покупки", "foxtrot" to "Покупки", "алло" to "Покупки", "allo" to "Покупки",
        "ябко" to "Покупки", "цитрус" to "Покупки", "citrus" to "Покупки",
        "eva" to "Покупки", "єва" to "Покупки", "prostor" to "Покупки", "аврора" to "Покупки",
        "avrora" to "Покупки", "jysk" to "Покупки", "sinsay" to "Покупки",
        "нова пошта" to "Покупки", "nova poshta" to "Покупки", "olx" to "Покупки",
        // Аптеки / здоров'я (якщо категорію додано)
        "аптека" to "Здоровʼя", "apteka" to "Здоровʼя", "анц" to "Здоровʼя", "подорожник" to "Здоровʼя",
        // Комуналка та зв'язок (якщо категорію додано)
        "комунал" to "Комуналка", "yasno" to "Комуналка", "київводоканал" to "Комуналка",
        "нафтогаз" to "Комуналка", "дтек" to "Комуналка", "київстар" to "Комуналка",
        "kyivstar" to "Комуналка", "vodafone" to "Комуналка", "водафон" to "Комуналка",
        "lifecell" to "Комуналка", "лайфселл" to "Комуналка", "поповнення мобільного" to "Комуналка"
    )

    /** Повертає id категорії або null, якщо мерчант невідомий. */
    suspend fun categorize(merchant: String): Long? {
        val m = merchant.lowercase()

        // 1. правила, яким ви навчили застосунок (найдовший збіг виграє)
        val learned = dao.rules()
            .filter { m.contains(it.keyword) }
            .maxByOrNull { it.keyword.length }
        if (learned != null) return learned.categoryId

        // 2. стартовий словник
        val name = defaults.entries
            .filter { m.contains(it.key) }
            .maxByOrNull { it.key.length }
            ?.value ?: return null
        return dao.categoriesOnce().firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
    }

    /** Запам'ятати вибір і одразу застосувати його до схожих витрат без категорії. */
    suspend fun learn(merchant: String, categoryId: Long) {
        val keyword = merchant.lowercase().trim()
        if (keyword.isBlank() || keyword == "невідомо") return
        dao.insertRule(RuleEntity(keyword = keyword, categoryId = categoryId))
        dao.uncategorizedOnce()
            .filter { it.merchant.lowercase().contains(keyword) }
            .forEach { dao.setTransactionCategory(it.id, categoryId) }
    }
}
