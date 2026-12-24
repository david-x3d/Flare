package dev.flare.speedtest.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.ColorTheme
import dev.flare.speedtest.domain.SettingsRepository
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    /** Null until the stored settings have been read, so the app never flashes in the wrong theme. */
    val settings: StateFlow<AppSettings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setKeepScreenOn(enabled: Boolean) = launch { repository.setKeepScreenOn(enabled) }
    fun setSaveHistory(enabled: Boolean) = launch { repository.setSaveHistory(enabled) }
    fun setSaveMobileData(enabled: Boolean) = launch { repository.setSaveMobileData(enabled) }
    fun setUnit(unit: SpeedUnit) = launch { repository.setUnit(unit) }
    fun setThemeMode(mode: ThemeMode) = launch { repository.setThemeMode(mode) }
    fun setColorTheme(theme: ColorTheme) = launch { repository.setColorTheme(theme) }
    fun setHaptics(enabled: Boolean) = launch { repository.setHaptics(enabled) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
