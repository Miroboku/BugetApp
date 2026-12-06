package com.budget.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** 1234550 -> «12 345,50 ₴» (копійки показуємо, лише якщо вони є). */
fun formatMoney(kopecks: Long): String {
    val value = kopecks / 100.0
    val pattern = if (kopecks % 100L != 0L) "%,.2f" else "%,.0f"
    return String.format(Locale("uk", "UA"), pattern, value) + " ₴"
}

/** «24 000», «3,5», «86.40» -> копійки; null, якщо це не число. */
fun parseKopecks(input: String): Long? {
    val clean = input.replace(Regex("[\\s\\u00A0]"), "").replace(',', '.')
    val value = clean.toBigDecimalOrNull() ?: return null
    if (value.signum() < 0) return null
    return value.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
}
