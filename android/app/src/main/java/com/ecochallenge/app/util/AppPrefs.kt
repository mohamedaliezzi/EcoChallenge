package com.ecochallenge.app.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.ecochallenge.app.BuildConfig

/** Préférences non sensibles : thème, environnement serveur et état d'interface. */
class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("eco_app_prefs", Context.MODE_PRIVATE)

    var darkTheme: Boolean
        get() = prefs.getBoolean(KEY_DARK_THEME, true)
        set(value) {
            prefs.edit().putBoolean(KEY_DARK_THEME, value).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (value) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

    /** URL configurable pour téléphone physique / production ; l'émulateur utilise 10.0.2.2 en Debug. */
    var apiBaseUrlOverride: String
        get() = prefs.getString(KEY_API_BASE_URL, "").orEmpty()
        set(value) {
            val normalized = value.trim().ifBlank { "" }.let { if (it.isEmpty() || it.endsWith("/")) it else "$it/" }
            prefs.edit().putString(KEY_API_BASE_URL, normalized).apply()
        }

    fun effectiveApiBaseUrl(): String = apiBaseUrlOverride.ifBlank { BuildConfig.API_BASE_URL }

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) { prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply() }

    var lastTab: String
        get() = prefs.getString(KEY_LAST_TAB, "nav_home") ?: "nav_home"
        set(value) { prefs.edit().putString(KEY_LAST_TAB, value).apply() }

    companion object {
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_LAST_TAB = "last_tab"
    }
}
