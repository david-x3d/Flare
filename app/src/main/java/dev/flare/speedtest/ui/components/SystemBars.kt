package dev.flare.speedtest.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Screens are filled with strong colours, so each one says what lies behind the system bar icons. */
@Composable
fun SystemBars(behindStatusBar: Color, behindNavigationBar: Color) {
    val view = LocalView.current
    val darkTop = behindStatusBar.luminance() > 0.3f
    val darkBottom = behindNavigationBar.luminance() > 0.3f
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkTop
            isAppearanceLightNavigationBars = darkBottom
        }
    }
}
