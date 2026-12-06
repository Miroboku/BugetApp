package com.budget.app.data

import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AppLanguage { UK, EN }

data class ThemeSettings(
    val seed: Int = 0,                       // індекс у списку Seeds
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dynamic: Boolean = false,            // кольори зі шпалер (Android 12+)
    val language: AppLanguage = AppLanguage.UK
)

class ThemeStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("theme", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ThemeSettings> = _settings.asStateFlow()

    private fun detectDeviceThemeMode(): ThemeMode {
        val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (nightMask == Configuration.UI_MODE_NIGHT_YES) ThemeMode.DARK else ThemeMode.LIGHT
    }

    private fun detectDeviceLanguage(): AppLanguage {
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        return if (locale.language.equals("uk", ignoreCase = true)) AppLanguage.UK else AppLanguage.EN
    }

    private fun load(): ThemeSettings {
        val mode = if (prefs.contains("mode")) {
            runCatching { ThemeMode.valueOf(prefs.getString("mode", "SYSTEM")!!) }
                .getOrElse { detectDeviceThemeMode() }
        } else {
            detectDeviceThemeMode()
        }
        val language = if (prefs.contains("language")) {
            runCatching { AppLanguage.valueOf(prefs.getString("language", "UK")!!) }
                .getOrElse { detectDeviceLanguage() }
        } else {
            detectDeviceLanguage()
        }
        return ThemeSettings(
            seed = prefs.getInt("seed", 0),
            mode = mode,
            dynamic = prefs.getBoolean("dynamic", false),
            language = language
        )
    }

    fun update(change: (ThemeSettings) -> ThemeSettings) {
        val next = change(_settings.value)
        _settings.value = next
        prefs.edit()
            .putInt("seed", next.seed)
            .putString("mode", next.mode.name)
            .putBoolean("dynamic", next.dynamic)
            .putString("language", next.language.name)
            .apply()
    }
}
