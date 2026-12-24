package dev.flare.speedtest.ui.test

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.width
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.Grade
import dev.flare.speedtest.domain.Measurement
import dev.flare.speedtest.domain.NetworkType
import dev.flare.speedtest.domain.Quality
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.ui.components.StageButton
import dev.flare.speedtest.ui.components.SystemBars
import dev.flare.speedtest.ui.components.formatMillis
import dev.flare.speedtest.ui.components.formatSpeed
import dev.flare.speedtest.ui.components.label
import dev.flare.speedtest.ui.theme.BigStyle
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.NumberStyle
import dev.flare.speedtest.ui.theme.Paint
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class Metric(val label: Int, val icon: ImageVector) {
    DOWNLOAD(R.string.metric_download, Icons.Rounded.ArrowDownward),
    UPLOAD(R.string.metric_upload, Icons.Rounded.ArrowUpward),
    PING(R.string.metric_ping, Icons.Rounded.SwapVert),
}

class ResultAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

private fun Grade.title() = when (this) {
    Grade.EXCELLENT -> R.string.grade_excellent
    Grade.GOOD -> R.string.grade_good
    Grade.FAIR -> R.string.grade_fair
    Grade.POOR -> R.string.grade_poor
}

private fun Grade.body() = when (this) {
    Grade.EXCELLENT -> R.string.grade_body_excellent
    Grade.GOOD -> R.string.grade_body_good
    Grade.FAIR -> R.string.grade_body_fair
    Grade.POOR -> R.string.grade_body_poor
}

/** Extra card height below the screen, so the springs can overshoot without opening a gap. */
private val Overshoot = 56.dp
private val ActionHeight = 64.dp

/**
 * A finished test: the verdict on top and one card per metric below. Tapping a card pops it up to
 * the full screen, where it has room for the details; the other cards drop out of the way.
 */
@Composable
fun ResultStage(
    measurement: Measurement,
    networkType: NetworkType,
    unit: SpeedUnit,
    onClose: () -> Unit,
    primary: ResultAction,
    secondary: ResultAction,
    modifier: Modifier = Modifier,
    /** Shown above the verdict, for example the date of a saved test. */
    overline: String? = null,
    closeIcon: ImageVector = Icons.Rounded.Close,
    initiallyOpen: String? = null,
) {
    val palette = Flare.palette
    val headerBack = if (palette.dark) palette.stage(palette.download).back else palette.download.ink
    val headerFront = palette.download.fill
    val paints = listOf(palette.download, palette.upload, palette.ping)

    var openName by rememberSaveable { mutableStateOf(initiallyOpen) }
    val open = Metric.entries.firstOrNull { it.name == openName }
    // The card on top keeps its place there while it closes.
    var front by remember { mutableStateOf(open) }
    if (open != null) front = open

    // One bouncy value per card: 0 = in the stack, 1 = full screen.
    val pops = Metric.entries.map {
        animateFloatAsState(if (it == open) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 240f), label = "pop")
    }
    val back = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = open != null) { events ->
        try {
            events.collect { back.snapTo(it.progress) }
            openName = null
            back.animateTo(0f)
        } catch (e: CancellationException) {
            scope.launch { back.animateTo(0f) }
            throw e
        }
    }
    fun pop(metric: Metric) = pops[metric.ordinal].value - 0.2f * back.value * if (metric == open) 1f else 0f
    fun popped() = pops.maxOf { it.value }.coerceIn(0f, 1f)

    // The cards arrive from below, one after the other.
    val entrances = remember { Metric.entries.map { Animatable(if (initiallyOpen == null) 1f else 0f) } }
    LaunchedEffect(Unit) {
        entrances.forEachIndexed { i, entrance ->
            launch {
                delay(90L * i)
                entrance.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 190f))
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(headerBack)) {
        val width = maxWidth
        val height = maxHeight
        val wide = width > height
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val left = insets.calculateStartPadding(direction)
        val right = insets.calculateEndPadding(direction)
        val density = LocalDensity.current
        var headerHeight by remember { mutableStateOf(0.dp) }
        val barHeight = ActionHeight + 24.dp + insets.calculateBottomPadding()
        val space = (height - headerHeight - barHeight).coerceAtLeast(0.dp)

        val places = Metric.entries.map { metric ->
            if (wide) {
                val cardWidth = (width - left - right - 32.dp - 20.dp) / 3
                val x = left + 16.dp + (cardWidth + 10.dp) * metric.ordinal
                DpRect(DpOffset(x, headerHeight), DpSize(cardWidth, space))
            } else {
                // Each card reaches down to the bottom; the next one lies on top of it.
                DpRect(DpOffset(0.dp, headerHeight + space / 3 * metric.ordinal), DpSize(width, height + Overshoot))
            }
        }
        val visibleHeight = if (wide) space else space / 3

        SystemBars(
            behindStatusBar = open?.let { paints[it.ordinal].fill } ?: headerBack,
            behindNavigationBar = open?.let { paints[it.ordinal].fill } ?: if (wide) headerBack else palette.ping.fill,
        )

        ResultHeader(
            measurement, overline ?: networkType.label(), headerFront, headerBack, closeIcon, onClose, compact = height < 480.dp || height < 680.dp && density.fontScale > 1.15f,
            Modifier
                .onSizeChanged { with(density) { headerHeight = it.height.toDp() } }
                .graphicsLayer { alpha = 1f - popped() },
        )

        if (headerHeight > 0.dp) Metric.entries.forEach { metric ->
            val index = metric.ordinal
            val place = places[index]
            Box(
                Modifier.layout { measurable, constraints ->
                    val f = pop(metric)
                    val x = lerp(place.left, 0.dp, f)
                    var y = lerp(place.top, 0.dp, f) + (height - place.top) * entrances[index].value
                    // Cards further down the stack fall out of view while another one is open.
                    val before = pops.take(index).maxOfOrNull { it.value } ?: 0f
                    if (!wide) y += (height - place.top) * before
                    val w = lerp(place.width, width, f).coerceAtLeast(0.dp)
                    val h = lerp(place.height, height + Overshoot, f).coerceAtLeast(0.dp)
                    val placeable = measurable.measure(Constraints.fixed(w.roundToPx(), h.roundToPx()))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(x.roundToPx(), y.roundToPx(), zIndex = if (wide && metric == front) 1f else 0f)
                    }
                },
            ) {
                ResultCard(
                    metric, measurement, networkType, unit, paints[index],
                    fraction = remember(metric) { derivedStateOf { pop(metric) } },
                    open = metric == open,
                    onToggle = { openName = if (open == null) metric.name else null },
                    sizes = CardSizes(DpSize(place.width, visibleHeight), DpSize(width, height), insets.calculateTopPadding(), insets.calculateBottomPadding(), left, right, wide),
                )
            }
        }

        val barColors = if (wide) Paint(headerFront, headerBack) else Paint(palette.ping.ink, palette.ping.fill)
        ResultActions(
            primary, secondary, barColors, enabled = open == null,
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { translationY = size.height * (popped() + entrances.last().value.coerceAtLeast(0f)) }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
        )
    }
}

@Composable
private fun ResultHeader(
    measurement: Measurement,
    overline: String,
    ink: Color,
    back: Color,
    closeIcon: ImageVector,
    onClose: () -> Unit,
    compact: Boolean,
    modifier: Modifier,
) {
    val grade = remember(measurement) { Quality.grade(Quality.score(measurement)) }
    val shade = androidx.compose.ui.graphics.lerp(back, ink, 0.14f)
    Column(
        modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)).padding(start = 22.dp, end = 16.dp, top = 8.dp, bottom = if (compact) 10.dp else 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(overline, style = MaterialTheme.typography.titleSmall, color = ink)
                if (compact) Text(stringResource(grade.title()), style = BigStyle.copy(fontSize = 28.dp.asText()), color = ink, modifier = Modifier.semantics { heading() })
            }
            StageButton(closeIcon, stringResource(R.string.action_close), shade, ink, onClick = onClose)
        }
        if (!compact) {
            Text(
                stringResource(grade.title()),
                style = BigStyle.copy(fontSize = 40.dp.asText(), lineHeight = 42.dp.asText()),
                color = ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(grade.body()), style = MaterialTheme.typography.titleSmall, color = ink, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private class CardSizes(
    val closed: DpSize,
    val open: DpSize,
    val top: Dp,
    val bottom: Dp,
    val left: Dp,
    val right: Dp,
    val wide: Boolean,
)

@Composable
private fun ResultCard(
    metric: Metric,
    measurement: Measurement,
    networkType: NetworkType,
    unit: SpeedUnit,
    paint: Paint,
    fraction: State<Float>,
    open: Boolean,
    onToggle: () -> Unit,
    sizes: CardSizes,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed && !open) 0.94f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    val corner = lerp(44.dp, 0.dp, fraction.value.coerceIn(0f, 1f))
    val showDetails by remember(fraction) { derivedStateOf { fraction.value > 0.02f } }
    val openLabel = stringResource(R.string.cd_show_details)

    Surface(
        onClick = onToggle,
        enabled = !open,
        modifier = Modifier.fillMaxSize().scale(press).semantics { if (!open) onClick(openLabel) { onToggle(); true } },
        shape = if (sizes.wide) RoundedCornerShape(corner) else RoundedCornerShape(topStart = corner, topEnd = corner),
        color = paint.fill,
        contentColor = paint.ink,
        interactionSource = source,
    ) {
        Box(Modifier.fillMaxSize()) {
            CardFace(metric, measurement, unit, paint, fraction, open, onToggle, sizes, showDetails, networkType)
        }
    }
}

@Composable
private fun BoxScope.CardFace(
    metric: Metric,
    measurement: Measurement,
    unit: SpeedUnit,
    paint: Paint,
    fraction: State<Float>,
    open: Boolean,
    onToggle: () -> Unit,
    sizes: CardSizes,
    showDetails: Boolean,
    networkType: NetworkType,
) {
    val value = when (metric) {
        Metric.DOWNLOAD -> formatSpeed(unit.fromMbps(measurement.downloadMbps))
        Metric.UPLOAD -> formatSpeed(unit.fromMbps(measurement.uploadMbps))
        Metric.PING -> formatMillis(measurement.pingMs)
    }
    val unitText = if (metric == Metric.PING) stringResource(R.string.unit_ms) else unit.label()

    // The number is set once, at its full-screen size, and only scaled, so it never re-wraps on the way.
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val spread = remember(value, unitText, density) {
        val reference = with(density) { 100.dp.toSp() }
        val digits = measurer.measure(value, NumberStyle.copy(fontSize = reference), softWrap = false).size.width
        val label = measurer.measure(unitText, BigStyle.copy(fontSize = reference * UNIT_SCALE), softWrap = false).size.width
        with(density) { (digits + label).toDp() / 100.dp } + UNIT_GAP
    }
    val openWidth = (if (sizes.wide) sizes.open.width * 0.42f else sizes.open.width) - 44.dp
    val bigText = minOf(openWidth / spread, sizes.open.height * 0.3f, 190.dp)
    val smallText = minOf(bigText, (sizes.closed.width - 44.dp) / spread, (sizes.closed.height - 58.dp) * 0.94f, 150.dp).coerceAtLeast(20.dp)
    val labelTop = sizes.top + 8.dp
    val openNumberTop = labelTop + 52.dp
    // Side by side the numbers stand on a common line at the bottom of their cards.
    val closedNumberTop = if (sizes.wide) (sizes.closed.height - smallText * 1.12f - 18.dp).coerceAtLeast(52.dp) else 52.dp

    fun f() = fraction.value.coerceIn(0f, 1.2f)
    val pad = if (sizes.wide) lerp(0.dp, sizes.left, fraction.value.coerceIn(0f, 1f)) else 0.dp

    Row(
        Modifier
            .offset { IntOffset(pad.roundToPx(), lerp(14.dp, labelTop, f()).roundToPx()) }
            .fillMaxWidth()
            .padding(start = 22.dp, end = 16.dp + lerp(0.dp, sizes.right + pad, fraction.value.coerceIn(0f, 1f)))
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(metric.icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Text(stringResource(metric.label), style = MaterialTheme.typography.titleLarge, maxLines = 1, modifier = Modifier.weight(1f))
        Toggle(open, paint, fraction, onToggle)
    }

    Row(
        Modifier
            .offset { IntOffset((22.dp + pad).roundToPx(), lerp(closedNumberTop, openNumberTop, f()).roundToPx()) }
            .graphicsLayer {
                val scale = lerp(smallText, bigText, f()) / bigText
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .layout { measurable, constraints ->
                // Laid out unconstrained: the scaled result fits, the full-size text would not yet.
                val placeable = measurable.measure(Constraints())
                layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) { placeable.place(0, 0) }
            },
    ) {
        Text(
            value,
            style = NumberStyle.copy(fontSize = bigText.asText(), lineHeight = bigText.asText(), letterSpacing = (bigText * TRACKING).asText()),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            unitText,
            style = BigStyle.copy(fontSize = (bigText * UNIT_SCALE).asText()),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = bigText * UNIT_GAP).alignByBaseline(),
        )
    }

    if (showDetails) {
        val top = if (sizes.wide) labelTop + 48.dp else openNumberTop + bigText * 1.02f
        val start = if (sizes.wide) sizes.open.width * 0.46f else 0.dp
        Column(
            Modifier
                .padding(top = top, start = start)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp + sizes.right, top = 12.dp, bottom = sizes.bottom + 20.dp + Overshoot)
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ResultDetails(metric, measurement, networkType, unit, paint, fraction)
        }
    }
}

private const val UNIT_SCALE = 0.23f
private const val UNIT_GAP = 0.08f
private const val TRACKING = -0.03f

/** A plus that turns into the cross that closes the card. */
@Composable
private fun Toggle(open: Boolean, paint: Paint, fraction: State<Float>, onToggle: () -> Unit) {
    val icon: @Composable () -> Unit = {
        Icon(
            Icons.Rounded.Add,
            contentDescription = if (open) stringResource(R.string.cd_hide_details) else null,
            modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = 135f * fraction.value },
        )
    }
    val container = paint.ink.copy(alpha = 0.12f)
    if (open) {
        FilledIconButton(onToggle, shapes = IconButtonDefaults.shapes(), colors = IconButtonDefaults.filledIconButtonColors(container, paint.ink), modifier = Modifier.size(44.dp), content = icon)
    } else {
        // The whole card is the button; this only hints at it.
        Box(Modifier.size(44.dp).background(container, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) { icon() }
    }
}

@Composable
private fun ResultActions(primary: ResultAction, secondary: ResultAction, colors: Paint, enabled: Boolean, modifier: Modifier) {
    Row(modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val shapes = ButtonDefaults.shapesFor(ActionHeight)
        Button(
            onClick = primary.onClick,
            shapes = shapes,
            colors = ButtonDefaults.buttonColors(colors.fill, colors.ink, colors.fill, colors.ink),
            enabled = enabled,
            modifier = Modifier.weight(1f).height(ActionHeight),
        ) {
            Icon(primary.icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(primary.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
        }
        FilledIconButton(
            onClick = secondary.onClick,
            shapes = IconButtonDefaults.shapes(shape = RoundedCornerShape(24.dp), pressedShape = RoundedCornerShape(14.dp)),
            colors = IconButtonDefaults.filledIconButtonColors(colors.fill, colors.ink, colors.fill, colors.ink),
            enabled = enabled,
            modifier = Modifier.size(ActionHeight),
        ) { Icon(secondary.icon, contentDescription = secondary.label, modifier = Modifier.size(26.dp)) }
    }
}
