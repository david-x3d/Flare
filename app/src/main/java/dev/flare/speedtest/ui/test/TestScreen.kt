package dev.flare.speedtest.ui.test

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.SpeedTestRecord
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPhase
import dev.flare.speedtest.ui.components.NetworkChip
import dev.flare.speedtest.ui.components.formatBytes
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.MetricColors
import dev.flare.speedtest.ui.theme.NumberStyle

private enum class Stage { READY, RUNNING, RESULT }

private val ScreenPadding = 16.dp
private val PaneMaxWidth = 560.dp

/** Three stages, one at a time: the start button, the running test, the result. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestScreen(
    state: TestUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onDismissError: () -> Unit,
    twoPane: Boolean,
    modifier: Modifier = Modifier,
    lastRecord: SpeedTestRecord? = null,
    onOpenRecord: (SpeedTestRecord) -> Unit = {},
) {
    // A running test must not be interrupted by the screen timing out.
    val view = LocalView.current
    DisposableEffect(state.isRunning, state.keepScreenOn) {
        view.keepScreenOn = state.isRunning && state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    PhaseHaptics(state)

    val stage = when {
        state.isRunning -> Stage.RUNNING
        state.result != null -> Stage.RESULT
        else -> Stage.READY
    }
    BackHandler(enabled = stage == Stage.RESULT, onBack = onReset)
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painterResource(R.drawable.flare_logo), contentDescription = null, modifier = Modifier.size(32.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLargeEmphasized)
                }
            },
            actions = { NetworkChip(state.networkType, Modifier.padding(end = 12.dp)) },
        )
        AnimatedContent(
            targetState = stage,
            transitionSpec = { (fadeIn(effects) + scaleIn(spatial, initialScale = 0.92f)) togetherWith fadeOut(effects) },
            label = "stage",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { shown ->
            when (shown) {
                Stage.READY -> Ready(state, twoPane, onStart, onDismissError, lastRecord, onOpenRecord)
                Stage.RUNNING -> Running(state, twoPane, onStop)
                Stage.RESULT -> Result(state, twoPane, onStart)
            }
        }
    }
}

// -------------------------------------------------------------------- ready

@Composable
private fun Ready(
    state: TestUiState,
    twoPane: Boolean,
    onStart: () -> Unit,
    onDismissError: () -> Unit,
    lastRecord: SpeedTestRecord?,
    onOpenRecord: (SpeedTestRecord) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroSize = minOf(maxWidth * 0.78f, maxHeight * 0.52f, if (twoPane) 380.dp else 320.dp).coerceAtLeast(180.dp)
        // Fills the screen, but scrolls when large fonts or an error need more room.
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            ErrorSection(state, onStart, onDismissError)
            Spacer(Modifier.height(8.dp))
            StartHero(onStart, heroSize)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 16.dp)) {
                Text(stringResource(R.string.ready_title), style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
                Text(
                    stringResource(R.string.ready_hint, state.plan.maxSeconds, formatBytes(state.plan.maxBytes)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (lastRecord != null) LastResult(lastRecord, state.unit, { onOpenRecord(lastRecord) }, Modifier.widthIn(max = PaneMaxWidth)) else Spacer(Modifier)
        }
    }
}

@Composable
private fun LastResult(record: SpeedTestRecord, unit: SpeedUnit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = Flare.palette
    val m = record.measurement
    val ago = DateUtils.getRelativeTimeSpanString(record.timestampMillis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
    Surface(onClick, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.last_test, ago), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                LastValue(DownloadIcon, palette.download, formatSpeed(unit.fromMbps(m.downloadMbps)), unit.label(), Modifier.weight(1f))
                LastValue(UploadIcon, palette.upload, formatSpeed(unit.fromMbps(m.uploadMbps)), unit.label(), Modifier.weight(1f))
                LastValue(PingIcon, palette.latency, formatMillis(m.pingMs), stringResource(R.string.unit_ms), Modifier.weight(0.8f))
            }
        }
    }
}

@Composable
private fun LastValue(icon: ImageVector, metric: MetricColors, value: String, unit: String, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = metric.accent, modifier = Modifier.size(20.dp))
        Column {
            Text(value, style = MaterialTheme.typography.titleLarge.merge(NumberStyle), maxLines = 1)
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// -------------------------------------------------------------------- running

@Composable
private fun Running(state: TestUiState, twoPane: Boolean, onStop: () -> Unit) {
    val stop: @Composable () -> Unit = {
        FilledTonalButton(
            onClick = onStop,
            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
        ) {
            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.test_stop), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
        }
    }
    val chart: @Composable () -> Unit = {
        val show = state.downloadSeries.size > 1 || state.uploadSeries.size > 1
        AnimatedVisibility(show, enter = fadeIn() + expandVertically()) {
            ThroughputCard(state.downloadSeries, state.uploadSeries, state.unit)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = maxHeight
        val width = maxWidth
        if (twoPane) {
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SpeedGauge(state, minOf(width / 2 - 48.dp, available * 0.8f, 440.dp)) }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PhaseTiles(state)
                    chart()
                    stop()
                }
            }
        } else {
            val gauge = minOf(width - 32.dp, available * 0.5f, 360.dp).coerceAtLeast(200.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = PaneMaxWidth).padding(horizontal = ScreenPadding, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SpeedGauge(state, gauge)
                    PhaseTiles(state)
                    chart()
                }
                // Always in reach, whatever the content above does.
                Box(Modifier.padding(vertical = 12.dp)) { stop() }
            }
        }
    }
}

// -------------------------------------------------------------------- result

@Composable
private fun Result(state: TestUiState, twoPane: Boolean, onAgain: () -> Unit) {
    // Keep the numbers while this stage animates out.
    var kept by remember { mutableStateOf(state.result) }
    if (state.result != null) kept = state.result
    val result = kept ?: return
    val onShare = rememberShare(result, state.unit)

    if (twoPane) {
        Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { ResultHeadline(result, state.unit) }
                ResultActions(onAgain, onShare)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                ResultDetails(result, state.networkType, state.unit)
            }
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = PaneMaxWidth).padding(horizontal = ScreenPadding).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ResultHeadline(result, state.unit)
                ResultDetails(result, state.networkType, state.unit)
            }
            ResultActions(onAgain, onShare, Modifier.widthIn(max = PaneMaxWidth).padding(horizontal = ScreenPadding))
        }
    }
}

@Composable
private fun ResultActions(onAgain: () -> Unit, onShare: () -> Unit, modifier: Modifier = Modifier) {
    val height = ButtonDefaults.MediumContainerHeight
    Row(modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onAgain,
            shapes = ButtonDefaults.shapesFor(height),
            contentPadding = ButtonDefaults.contentPaddingFor(height),
            modifier = Modifier.weight(1.5f).height(height),
        ) { ActionLabel(Icons.Rounded.Refresh, stringResource(R.string.test_again)) }
        FilledTonalButton(
            onClick = onShare,
            shapes = ButtonDefaults.shapesFor(height),
            contentPadding = ButtonDefaults.contentPaddingFor(height),
            modifier = Modifier.weight(1f).height(height),
        ) { ActionLabel(Icons.Rounded.Share, stringResource(R.string.action_share)) }
    }
}

@Composable
private fun ActionLabel(icon: ImageVector, text: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
}

// -------------------------------------------------------------------- shared

@Composable
private fun ColumnScope.ErrorSection(state: TestUiState, onRetry: () -> Unit, onDismiss: () -> Unit) {
    // Keep the last error around while the card animates out.
    val lastError = remember { mutableStateOf(state.error) }
    if (state.error != null) lastError.value = state.error
    AnimatedVisibility(
        visible = state.error != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        lastError.value?.let { ErrorCard(it, onRetry = onRetry, onDismiss = onDismiss, Modifier.widthIn(max = PaneMaxWidth)) }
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
