package dev.flare.speedtest

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.flare.speedtest.ui.AppViewModelProvider
import dev.flare.speedtest.ui.navigation.FlareAppRoot
import dev.flare.speedtest.ui.settings.SettingsViewModel
import dev.flare.speedtest.ui.theme.FlareTheme

class MainActivity : ComponentActivity() {

    private var launchAction by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        launchAction = intent.action
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The app draws its own colour behind the buttons, no grey veil needed.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        if (savedInstanceState == null) launchAction = intent?.action
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
            val stored by settingsViewModel.settings.collectAsStateWithLifecycle()
            val settings = stored ?: return@setContent

            FlareTheme(themeMode = settings.themeMode, colorTheme = settings.colorTheme) {
                FlareAppRoot(
                    settings = settings,
                    launchAction = launchAction,
                    onLaunchActionHandled = { launchAction = null },
                )
            }
        }
    }
}
