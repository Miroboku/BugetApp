package com.budget.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

data class Seed(val label: String, val hue: Double)

/** Акцентні кольори на вибір (відтінок у градусах кола HSL). */
val Seeds = listOf(
    Seed("Синій", 222.0),
    Seed("Бірюзовий", 178.0),
    Seed("Зелений", 125.0),
    Seed("Жовтий", 52.0),
    Seed("Помаранчевий", 24.0),
    Seed("Червоний", 4.0),
    Seed("Рожевий", 335.0),
    Seed("Фіолетовий", 268.0)
)

private fun lin(c255: Int): Double {
    val c = c255 / 255.0
    return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
}

private fun lightness(r: Int, g: Int, b: Int): Double {
    val y = 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    return if (y > 0.008856) 116.0 * Math.cbrt(y) - 16.0 else 903.3 * y
}

private fun hslToRgb(h: Double, s: Double, l: Double): IntArray {
    val hh = ((h % 360.0) + 360.0) % 360.0
    val a = s * minOf(l, 1.0 - l)
    fun channel(n: Int): Int {
        val k = (n + hh / 30.0) % 12.0
        val v = l - a * maxOf(-1.0, minOf(k - 3.0, 9.0 - k, 1.0))
        return (v * 255.0).coerceIn(0.0, 255.0).roundToInt()
    }
    return intArrayOf(channel(0), channel(8), channel(4))
}

/** Колір заданої відтінку/насиченості та «тону» t (0 = чорний, 100 = білий), як у Material You. */
private fun tone(hue: Double, sat: Double, t: Double): Color {
    if (t >= 100.0) return Color.White
    if (t <= 0.0) return Color.Black
    var lo = 0.0
    var hi = 1.0
    repeat(20) {
        val mid = (lo + hi) / 2
        val c = hslToRgb(hue, sat, mid)
        if (lightness(c[0], c[1], c[2]) < t) lo = mid else hi = mid
    }
    val c = hslToRgb(hue, sat, (lo + hi) / 2)
    return Color(c[0], c[1], c[2])
}

/**
 * Схема кольорів у стилі Material You від одного відтінку:
 * основний, вторинний і третинний акценти плюс нейтральні поверхні.
 * Це наближення, а не офіційний алгоритм Google; на Android 12+ можна ввімкнути справжні кольори зі шпалер.
 */
fun schemeFromHue(hue: Double, dark: Boolean): ColorScheme {
    fun p(t: Double) = tone(hue, 0.60, t)
    fun s(t: Double) = tone(hue + 12, 0.24, t)
    fun t3(t: Double) = tone(hue + 62, 0.42, t)
    fun n(t: Double) = tone(hue, 0.45, t)
    fun v(t: Double) = tone(hue, 0.30, t)

    return if (dark) darkColorScheme(
        primary = p(80.0), onPrimary = p(20.0),
        primaryContainer = p(30.0), onPrimaryContainer = p(90.0),
        inversePrimary = p(40.0),
        secondary = s(80.0), onSecondary = s(20.0),
        secondaryContainer = s(30.0), onSecondaryContainer = s(90.0),
        tertiary = t3(80.0), onTertiary = t3(20.0),
        tertiaryContainer = t3(30.0), onTertiaryContainer = t3(90.0),
        background = n(6.0), onBackground = n(90.0),
        surface = n(6.0), onSurface = n(90.0),
        surfaceVariant = v(30.0), onSurfaceVariant = v(80.0),
        surfaceTint = p(80.0),
        inverseSurface = n(90.0), inverseOnSurface = n(20.0),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        outline = v(60.0), outlineVariant = v(30.0),
        surfaceDim = n(6.0), surfaceBright = n(24.0),
        surfaceContainerLowest = n(4.0), surfaceContainerLow = n(10.0),
        surfaceContainer = n(12.0), surfaceContainerHigh = n(17.0),
        surfaceContainerHighest = n(22.0)
    ) else lightColorScheme(
        primary = p(40.0), onPrimary = Color.White,
        primaryContainer = p(90.0), onPrimaryContainer = p(10.0),
        inversePrimary = p(80.0),
        secondary = s(40.0), onSecondary = Color.White,
        secondaryContainer = s(90.0), onSecondaryContainer = s(10.0),
        tertiary = t3(40.0), onTertiary = Color.White,
        tertiaryContainer = t3(90.0), onTertiaryContainer = t3(10.0),
        background = n(98.0), onBackground = n(10.0),
        surface = n(98.0), onSurface = n(10.0),
        surfaceVariant = v(90.0), onSurfaceVariant = v(30.0),
        surfaceTint = p(40.0),
        inverseSurface = n(20.0), inverseOnSurface = n(95.0),
        error = Color(0xFFBA1A1A), onError = Color.White,
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
        outline = v(50.0), outlineVariant = v(80.0),
        surfaceDim = n(87.0), surfaceBright = n(98.0),
        surfaceContainerLowest = Color.White, surfaceContainerLow = n(96.0),
        surfaceContainer = n(94.0), surfaceContainerHigh = n(92.0),
        surfaceContainerHighest = n(90.0)
    )
}
