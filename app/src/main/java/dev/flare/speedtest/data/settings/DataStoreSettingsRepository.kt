package dev.flare.speedtest.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.ColorTheme
import dev.flare.speedtest.domain.SettingsRepository
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.data.map { prefs ->
        val defaults = AppSettings()
        AppSettings(
            keepScreenOn = prefs[KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            saveHistory = prefs[SAVE_HISTORY] ?: defaults.saveHistory,
            saveMobileData = prefs[SAVE_MOBILE_DATA] ?: defaults.saveMobileData,
            unit = prefs[UNIT].toEnum(defaults.unit),
            themeMode = prefs[THEME].toEnum(defaults.themeMode),
            // Flare 2 only knew a switch for the wallpaper colours.
            colorTheme = prefs[COLOR_THEME].toEnum(if (prefs[LEGACY_DYNAMIC_COLOR] == true) ColorTheme.WALLPAPER else defaults.colorTheme),
            haptics = prefs[HAPTICS] ?: defaults.haptics,
        )
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) = write { it[KEEP_SCREEN_ON] = enabled }
    override suspend fun setSaveHistory(enabled: Boolean) = write { it[SAVE_HISTORY] = enabled }
    override suspend fun setSaveMobileData(enabled: Boolean) = write { it[SAVE_MOBILE_DATA] = enabled }
    override suspend fun setUnit(unit: SpeedUnit) = write { it[UNIT] = unit.name }
    override suspend fun setThemeMode(mode: ThemeMode) = write { it[THEME] = mode.name }
    override suspend fun setColorTheme(theme: ColorTheme) = write { it[COLOR_THEME] = theme.name }
    override suspend fun setHaptics(enabled: Boolean) = write { it[HAPTICS] = enabled }

    private suspend fun write(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private companion object {
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val SAVE_MOBILE_DATA = booleanPreferencesKey("save_mobile_data")
        val UNIT = stringPreferencesKey("unit")
        val THEME = stringPreferencesKey("theme_mode")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val LEGACY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val HAPTICS = booleanPreferencesKey("haptics")
    }
}
