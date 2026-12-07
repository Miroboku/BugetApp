package com.budget.app.domain

import com.budget.app.data.BudgetDao
import com.budget.app.data.RuleEntity

class Categorizer(private val dao: BudgetDao) {

    // Стартовий словник: ключове слово мерчанта -> назва категорії
    private val defaults: Map<String, String> = mapOf(
        "метро" to "Проїзд", "метрополітен" to "Проїзд", "metro-kyiv" to "Проїзд",
        "metro kyiv" to "Проїзд", "kyiv metro" to "Проїзд", "київ цифровий" to "Проїзд",
        "kyiv digital" to "Проїзд", "easyway" to "Проїзд", "uklon" to "Проїзд",
        "bolt" to "Проїзд", "hopa" to "Проїзд", "хопа" to "Проїзд",
        "укрзалізниця" to "Проїзд", "маршрутк" to "Проїзд", "транспорт" to "Проїзд",
        "сільпо" to "Їжа", "silpo" to "Їжа", "атб" to "Їжа", "novus" to "Їжа",
        "фора" to "Їжа", "varus" to "Їжа", "ашан" to "Їжа", "glovo" to "Їжа",
        "глово" to "Їжа", "супермаркет" to "Їжа", "продукти" to "Їжа",
        "кредит" to "Кредити", "погашення" to "Кредити",
        "кіно" to "Відпочинок", "cinema" to "Відпочинок", "multiplex" to "Відпочинок",
        "steam" to "Відпочинок", "playstation" to "Відпочинок", "netflix" to "Відпочинок",
        "spotify" to "Відпочинок", "боулінг" to "Відпочинок", "театр" to "Відпочинок",
        "rozetka" to "Покупки", "розетка" to "Покупки", "prom" to "Покупки",
        "епіцентр" to "Покупки", "epicentr" to "Покупки", "comfy" to "Покупки",
        "алло" to "Покупки", "allo" to "Покупки", "eva" to "Покупки", "єва" to "Покупки"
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
