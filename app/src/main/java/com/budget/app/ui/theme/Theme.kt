package com.budget.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.budget.app.data.ThemeMode
import com.budget.app.data.ThemeSettings

@Composable
fun BudgetTheme(settings: ThemeSettings, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = if (settings.dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        schemeFromHue(Seeds[settings.seed.coerceIn(0, Seeds.lastIndex)].hue, dark)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/** true, якщо застосунок зараз у темній темі (для кольору іконок статус-бару). */
@Composable
fun isDarkNow(settings: ThemeSettings): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (settings.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}
