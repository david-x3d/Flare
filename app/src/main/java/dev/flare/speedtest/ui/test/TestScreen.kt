package dev.flare.speedtest.ui.test

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.TestPhase

private enum class Step { READY, RUNNING, RESULT }

/** Three full-screen steps, one at a time: start, the running test, the result. */
@Composable
fun TestScreen(
    state: TestUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onDismissError: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A running test must not be interrupted by the screen timing out.
    val view = LocalView.current
    DisposableEffect(state.isRunning, state.keepScreenOn) {
        view.keepScreenOn = state.isRunning && state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    PhaseHaptics(state)

    val step = when {
        state.isRunning -> Step.RUNNING
        state.result != null -> Step.RESULT
        else -> Step.READY
    }
    BackHandler(enabled = step == Step.RESULT, onBack = onReset)
    BackHandler(enabled = step == Step.READY && state.error != null, onBack = onDismissError)
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = step,
        transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
        label = "step",
        modifier = modifier.fillMaxSize(),
    ) { shown ->
        when (shown) {
            Step.READY -> ReadyStage(state, onStart, onHistory, onSettings)
            Step.RUNNING -> RunningStage(state, onStop)
            Step.RESULT -> {
                // Keep the numbers while this step animates out.
                var kept by remember { mutableStateOf(state.result) }
                if (state.result != null) kept = state.result
                kept?.let { result ->
                    val share = rememberShare(result, state.unit)
                    ResultStage(
                        measurement = result,
                        networkType = state.networkType,
                        unit = state.unit,
                        onClose = onReset,
                        primary = ResultAction(stringResource(R.string.test_again), Icons.Rounded.Refresh, onStart),
                        secondary = ResultAction(stringResource(R.string.action_share), Icons.Rounded.Share, share),
                    )
                }
            }
        }
    }
}

/** A soft tick when a phase starts, a confirmation at the end, a reject buzz on failure. */
@Composable
private fun PhaseHaptics(state: TestUiState) {
    val haptics = LocalHapticFeedback.current
    var previous by remember { mutableStateOf(state.phase) }
    var hadError by remember { mutableStateOf(state.error != null) }
    LaunchedEffect(state.phase, state.error != null) {
        if (state.haptics) {
            when {
                state.error != null && !hadError -> haptics.performHapticFeedback(HapticFeedbackType.Reject)
                state.phase != previous && state.phase == TestPhase.DONE -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                state.phase != previous && state.isRunning -> haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
        previous = state.phase
        hadError = state.error != null
    }
}
