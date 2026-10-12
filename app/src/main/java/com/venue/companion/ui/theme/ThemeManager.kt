package com.venue.companion.ui.theme

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "venue_companion_theme_prefs")

data class ThemeState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val seedColorHex: String = DEFAULT_SEED_COLOR_HEX,
    val useDynamicColor: Boolean = false,
    val isAuroraAnimated: Boolean = true,
    val isWatermarkEnabled: Boolean = false,
    val watermarkText: String = "我爱图书馆"
)

val LocalThemeState = compositionLocalOf { ThemeState() }
val LocalThemeManager = compositionLocalOf<ThemeManager> { error("ThemeManager not provided") }

class ThemeManager(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _themeState = MutableStateFlow(ThemeState())
    val themeState: StateFlow<ThemeState> = _themeState.asStateFlow()

    init {
        scope.launch {
            context.themeDataStore.data.collectLatest { prefs ->
                val modeStr = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
                val mode = try {
                    ThemeMode.valueOf(modeStr)
                } catch (_: Exception) {
                    ThemeMode.SYSTEM
                }
                val seed = prefs[KEY_SEED_COLOR_HEX] ?: DEFAULT_SEED_COLOR_HEX
                val dynamic = prefs[KEY_USE_DYNAMIC_COLOR] ?: false
                val aurora = prefs[KEY_AURORA_ANIMATED] ?: true
                val watermarkEnabled = prefs[KEY_WATERMARK_ENABLED] ?: false
                val watermarkText = prefs[KEY_WATERMARK_TEXT] ?: "我爱图书馆"

                _themeState.value = ThemeState(
                    themeMode = mode,
                    seedColorHex = seed,
                    useDynamicColor = dynamic,
                    isAuroraAnimated = aurora,
                    isWatermarkEnabled = watermarkEnabled,
                    watermarkText = watermarkText
                )
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_THEME_MODE] = mode.name
            }
        }
    }

    fun setSeedColor(hex: String) {
        val clean = if (hex.startsWith("#")) hex.uppercase() else "#${hex.uppercase()}"
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_SEED_COLOR_HEX] = clean
                prefs[KEY_USE_DYNAMIC_COLOR] = false
            }
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_USE_DYNAMIC_COLOR] = enabled
            }
        }
    }

    fun setAuroraAnimated(enabled: Boolean) {
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_AURORA_ANIMATED] = enabled
            }
        }
    }

    fun setWatermarkEnabled(enabled: Boolean) {
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_WATERMARK_ENABLED] = enabled
            }
        }
    }

    fun setWatermarkText(text: String) {
        val safeText = text.trim().take(30).ifBlank { "我爱图书馆" }
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_WATERMARK_TEXT] = safeText
            }
        }
    }

    fun resetToDefault() {
        scope.launch {
            context.themeDataStore.edit { prefs ->
                prefs[KEY_THEME_MODE] = ThemeMode.SYSTEM.name
                prefs[KEY_SEED_COLOR_HEX] = DEFAULT_SEED_COLOR_HEX
                prefs[KEY_USE_DYNAMIC_COLOR] = false
                prefs[KEY_AURORA_ANIMATED] = true
                prefs[KEY_WATERMARK_ENABLED] = false
                prefs[KEY_WATERMARK_TEXT] = "我爱图书馆"
            }
        }
    }

    companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SEED_COLOR_HEX = stringPreferencesKey("seed_color_hex")
        val KEY_USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val KEY_AURORA_ANIMATED = booleanPreferencesKey("aurora_animated")
        val KEY_WATERMARK_ENABLED = booleanPreferencesKey("watermark_enabled")
        val KEY_WATERMARK_TEXT = stringPreferencesKey("watermark_text")

        @Volatile
        private var instance: ThemeManager? = null

        fun getInstance(context: Context): ThemeManager {
            return instance ?: synchronized(this) {
                instance ?: ThemeManager(context.applicationContext).also { instance = it }
            }
        }
    }
}