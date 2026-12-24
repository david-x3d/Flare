package dev.flare.speedtest.ui.navigation

import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.SpeedTestRecord
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.ui.AppViewModelProvider
import dev.flare.speedtest.ui.history.HistoryScreen
import dev.flare.speedtest.ui.history.HistoryViewModel
import dev.flare.speedtest.ui.settings.SettingsScreen
import dev.flare.speedtest.ui.settings.SettingsViewModel
import dev.flare.speedtest.ui.test.ResultAction
import dev.flare.speedtest.ui.test.ResultStage
import dev.flare.speedtest.ui.test.TestScreen
import dev.flare.speedtest.ui.test.TestViewModel
import dev.flare.speedtest.ui.test.rememberShare
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

const val ACTION_START_TEST = "dev.flare.speedtest.action.START_TEST"
const val ACTION_HISTORY = "dev.flare.speedtest.action.HISTORY"

private object Route {
    const val TEST = "test"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val RECORD = "record/{id}"
    fun record(id: Long) = "record/$id"
}

/** The test is the app; history and settings are pages on top of it. */
@Composable
fun FlareAppRoot(settings: AppSettings, launchAction: String? = null, onLaunchActionHandled: () -> Unit = {}) {
    val navController = rememberNavController()
    // Activity-scoped, so a running test survives a look at the history.
    val testViewModel: TestViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val historyViewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val testState by testViewModel.uiState.collectAsStateWithLifecycle()
    val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.history_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    fun delete(record: SpeedTestRecord) {
        historyViewModel.delete(record.id)
        scope.launch {
            snackbarHost.currentSnackbarData?.dismiss()
            val result = snackbarHost.showSnackbar(deletedMessage, actionLabel = undoLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) historyViewModel.restore(record)
        }
    }
    fun startTest() {
        navController.popBackStack(Route.TEST, inclusive = false)
        testViewModel.start()
    }

    LaunchedEffect(launchAction) {
        when (launchAction) {
            ACTION_START_TEST -> startTest()
            ACTION_HISTORY -> navController.open(Route.HISTORY)
            else -> return@LaunchedEffect
        }
        onLaunchActionHandled()
    }

    // No bounce here: a page that overshoots would uncover the one behind it at the edge.
    val slide = spring<IntOffset>(dampingRatio = 1f, stiffness = 380f)
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val zoom = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Route.TEST,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { slideInHorizontally(slide) { it } },
            exitTransition = { scaleOut(zoom, targetScale = 0.92f) + fadeOut(fade, targetAlpha = 0.4f) },
            popEnterTransition = { scaleIn(zoom, initialScale = 0.92f) + fadeIn(fade, initialAlpha = 0.4f) },
            popExitTransition = { slideOutHorizontally(slide) { it } },
        ) {
            composable(Route.TEST) {
                TestScreen(
                    state = testState,
                    onStart = testViewModel::start,
                    onStop = testViewModel::stop,
                    onReset = testViewModel::reset,
                    onDismissError = testViewModel::dismissError,
                    onHistory = { navController.open(Route.HISTORY) },
                    onSettings = { navController.open(Route.SETTINGS) },
                )
            }
            composable(Route.HISTORY) {
                HistoryScreen(
                    state = historyState,
                    onBack = { navController.popBackStack() },
                    onOpen = { navController.open(Route.record(it.id)) },
                    onDelete = ::delete,
                    onClear = historyViewModel::clear,
                    onRunTest = ::startTest,
                )
            }
            composable(Route.RECORD, listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id")
                // Deleting it here leaves the page visible until it has slid away.
                var record by remember { mutableStateOf<SpeedTestRecord?>(null) }
                historyState.records.firstOrNull { it.id == id }?.let { record = it }
                record?.let { shown ->
                    RecordPage(shown, historyState.unit, onBack = { navController.popBackStack() }, onDelete = { navController.popBackStack(); delete(shown) })
                }
            }
            composable(Route.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onUnit = settingsViewModel::setUnit,
                    onSaveMobileData = settingsViewModel::setSaveMobileData,
                    onTheme = settingsViewModel::setThemeMode,
                    onColorTheme = settingsViewModel::setColorTheme,
                    onKeepScreenOn = settingsViewModel::setKeepScreenOn,
                    onSaveHistory = settingsViewModel::setSaveHistory,
                    onHaptics = settingsViewModel::setHaptics,
                )
            }
        }
        SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

/** A saved test looks exactly like a fresh one. */
@Composable
private fun RecordPage(record: SpeedTestRecord, unit: SpeedUnit, onBack: () -> Unit, onDelete: () -> Unit) {
    val date = remember(record) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(record.timestampMillis)) }
    ResultStage(
        measurement = record.measurement,
        networkType = record.networkType,
        unit = unit,
        onClose = onBack,
        primary = ResultAction(stringResource(R.string.action_share), Icons.Rounded.Share, rememberShare(record.measurement, unit)),
        secondary = ResultAction(stringResource(R.string.action_delete), Icons.Rounded.Delete, onDelete),
        overline = date,
        closeIcon = Icons.AutoMirrored.Rounded.ArrowBack,
    )
}

private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }
