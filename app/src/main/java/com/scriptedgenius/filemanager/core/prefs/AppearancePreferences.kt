package com.scriptedgenius.filemanager.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class LayoutMode(val label: String, val description: String) {
    DASHBOARD("Dashboard", "Samsung My Files & Google Files hybrid cards"),
    CLASSIC_EXPLORER("Classic Explorer", "Desktop-style aligned columns (Name, Size, Type, Date)"),
    DUAL_PANE("Dual Pane", "Two independent browsers with quick transfer arrows")
}

enum class AppColorTheme(val label: String, val description: String) {
    ORIGAMI_SLATE("Origami Slate", "Deep slate-indigo with sapphire, teal & burnished gold"),
    DYNAMIC("Dynamic", "Material You colors from your wallpaper (Android 12+)"),
    OLED_BLACK("OLED Black", "Pure #000000 background with high-contrast text"),
    EDITORIAL_DARK("Editorial Dark", "Warm charcoal #181715 with subtle amber accents"),
    PAPER_LIGHT("Paper Light", "Crisp #FAFAFA / #FFFFFF paper with slate ink")
}

enum class DisplayDensity(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact"),
    ULTRA_DENSE("Ultra Dense")
}

data class AppearanceState(
    val layoutMode: LayoutMode = LayoutMode.DASHBOARD,
    val colorTheme: AppColorTheme = AppColorTheme.ORIGAMI_SLATE,
    val displayDensity: DisplayDensity = DisplayDensity.COMFORTABLE,
    val isLeftHanded: Boolean = false
)

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_appearance")

class AppearancePreferences(private val context: Context) {

    private object Keys {
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val DISPLAY_DENSITY = stringPreferencesKey("display_density")
        val IS_LEFT_HANDED = booleanPreferencesKey("is_left_handed")
    }

    val appearanceFlow: Flow<AppearanceState> = context.appearanceDataStore.data
        .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }
        .map { prefs ->
            AppearanceState(
                layoutMode = prefs[Keys.LAYOUT_MODE]?.let {
                    runCatching { LayoutMode.valueOf(it) }.getOrNull()
                } ?: LayoutMode.DASHBOARD,
                colorTheme = prefs[Keys.COLOR_THEME]?.let {
                    runCatching { AppColorTheme.valueOf(it) }.getOrNull()
                } ?: AppColorTheme.ORIGAMI_SLATE,
                displayDensity = prefs[Keys.DISPLAY_DENSITY]?.let {
                    runCatching { DisplayDensity.valueOf(it) }.getOrNull()
                } ?: DisplayDensity.COMFORTABLE,
                isLeftHanded = prefs[Keys.IS_LEFT_HANDED] ?: false
            )
        }

    suspend fun setLayoutMode(mode: LayoutMode) {
        context.appearanceDataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun setColorTheme(theme: AppColorTheme) {
        context.appearanceDataStore.edit { it[Keys.COLOR_THEME] = theme.name }
    }

    suspend fun setDisplayDensity(density: DisplayDensity) {
        context.appearanceDataStore.edit { it[Keys.DISPLAY_DENSITY] = density.name }
    }

    suspend fun setLeftHanded(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.IS_LEFT_HANDED] = enabled }
    }
}
