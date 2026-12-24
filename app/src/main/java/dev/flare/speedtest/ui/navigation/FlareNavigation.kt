package dev.flare.speedtest.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.SpeedTestRecord
import dev.flare.speedtest.ui.AppViewModelProvider
import dev.flare.speedtest.ui.history.HistoryScreen
import dev.flare.speedtest.ui.history.HistoryViewModel
import dev.flare.speedtest.ui.history.RecordSheet
import dev.flare.speedtest.ui.settings.SettingsScreen
import dev.flare.speedtest.ui.settings.SettingsViewModel
import dev.flare.speedtest.ui.test.TestScreen
import dev.flare.speedtest.ui.test.TestViewModel
import kotlinx.coroutines.launch

const val ACTION_START_TEST = "dev.flare.speedtest.action.START_TEST"
const val ACTION_HISTORY = "dev.flare.speedtest.action.HISTORY"

enum class Destination(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    TEST("test", R.string.nav_test, Icons.Rounded.Bolt),
    HISTORY("history", R.string.nav_history, Icons.Rounded.History),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings),
}

/** Phones get a navigation bar, wider windows (tablets, foldables) a navigation rail. */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun FlareAppRoot(
    settings: AppSettings,
    windowSizeClass: WindowSizeClass,
    launchAction: String? = null,
    onLaunchActionHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = Destination.entries.firstOrNull { it.route == backStackEntry?.destination?.route } ?: Destination.TEST

    val compact = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact
    val twoPane = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded

    // Activity-scoped, so a running test survives switching tabs.
    val testViewModel: TestViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val historyViewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val testState by testViewModel.uiState.collectAsStateWithLifecycle()
    val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()

    var openRecord by remember { mutableStateOf<SpeedTestRecord?>(null) }
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.history_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    fun delete(record: SpeedTestRecord) {
        historyViewModel.delete(record.id)
        openRecord = null
        scope.launch {
            snackbarHost.currentSnackbarData?.dismiss()
            val result = snackbarHost.showSnackbar(deletedMessage, actionLabel = undoLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) historyViewModel.restore(record)
        }
    }

    LaunchedEffect(launchAction) {
        when (launchAction) {
            ACTION_START_TEST -> {
                navController.navigateTopLevel(Destination.TEST)
                testViewModel.start()
            }
            ACTION_HISTORY -> navController.navigateTopLevel(Destination.HISTORY)
            else -> return@LaunchedEffect
        }
        onLaunchActionHandled()
    }

    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Row(Modifier.fillMaxSize()) {
        if (!compact) FlareRail(current, navController::navigateTopLevel)
        Scaffold(
            modifier = Modifier.weight(1f),
            bottomBar = { if (compact) FlareBar(current, navController::navigateTopLevel) },
            snackbarHost = { SnackbarHost(snackbarHost) },
            // The screens' own app bars take care of the status bar.
            contentWindowInsets = WindowInsets.navigationBars,
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Destination.TEST.route,
                modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
                enterTransition = { fadeIn(effects) + scaleIn(spatial, initialScale = 0.94f) },
                exitTransition = { fadeOut(effects) },
            ) {
                composable(Destination.TEST.route) {
                    TestScreen(
                        state = testState,
                        onStart = testViewModel::start,
                        onStop = testViewModel::stop,
                        onReset = testViewModel::reset,
                        onDismissError = testViewModel::dismissError,
                        twoPane = twoPane,
                        lastRecord = historyState.records.firstOrNull(),
                        onOpenRecord = { openRecord = it },
                    )
                }
                composable(Destination.HISTORY.route) {
                    HistoryScreen(
                        state = historyState,
                        onDelete = ::delete,
                        onClear = historyViewModel::clear,
                        twoPane = twoPane,
                        onOpen = { openRecord = it },
                        onRunTest = {
                            navController.navigateTopLevel(Destination.TEST)
                            testViewModel.start()
                        },
                    )
                }
                composable(Destination.SETTINGS.route) {
                    SettingsScreen(
                        settings = settings,
                        onUnit = settingsViewModel::setUnit,
                        onSaveMobileData = settingsViewModel::setSaveMobileData,
                        onTheme = settingsViewModel::setThemeMode,
                        onDynamicColor = settingsViewModel::setDynamicColor,
                        onKeepScreenOn = settingsViewModel::setKeepScreenOn,
                        onSaveHistory = settingsViewModel::setSaveHistory,
                        onHaptics = settingsViewModel::setHaptics,
                    )
                }
            }
        }
    }

    openRecord?.let { record ->
        RecordSheet(record = record, unit = historyState.unit, onDismiss = { openRecord = null }, onDelete = ::delete)
    }
}

private fun NavHostController.navigateTopLevel(destination: Destination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun FlareBar(current: Destination, onSelect: (Destination) -> Unit) {
    ShortNavigationBar {
        Destination.entries.forEach { destination ->
            ShortNavigationBarItem(
                selected = destination == current,
                onClick = { if (destination != current) onSelect(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.label)) },
            )
        }
    }
}

@Composable
private fun FlareRail(current: Destination, onSelect: (Destination) -> Unit) {
    WideNavigationRail(
        header = {
            Image(
                painterResource(R.drawable.flare_logo),
                contentDescription = null,
                modifier = Modifier.padding(start = 28.dp).size(40.dp),
            )
        },
    ) {
        Destination.entries.forEach { destination ->
            WideNavigationRailItem(
                selected = destination == current,
                onClick = { if (destination != current) onSelect(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.label)) },
                railExpanded = false,
            )
        }
    }
}
