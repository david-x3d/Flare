package dev.flare.speedtest.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Springs up into place when it first appears; a higher [order] follows a moment later. */
fun Modifier.bounceIn(order: Int = 0): Modifier = composed {
    var done by rememberSaveable { mutableStateOf(false) }
    val away = remember { Animatable(if (done) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(55L * order)
        away.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 260f))
        done = true
    }
    graphicsLayer {
        translationY = away.value * 72.dp.toPx()
        alpha = (1f - away.value * 1.2f).coerceIn(0f, 1f)
    }
}
