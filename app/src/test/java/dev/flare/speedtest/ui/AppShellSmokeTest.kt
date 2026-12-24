package dev.flare.speedtest.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.ui.navigation.FlareAppRoot
import dev.flare.speedtest.ui.theme.FlareTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Boots the real navigation shell with the real ViewModels and walks through its pages. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AppShellSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
            .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent { FlareTheme { FlareAppRoot(AppSettings()) } }
        settle()
    }

    private fun settle() = compose.mainClock.advanceTimeBy(2_000)

    @Test
    fun pagesOpenOnTopOfTheTestAndCloseAgain() {
        show()
        compose.onNodeWithContentDescription("Start speed test").assertIsDisplayed()

        compose.onNodeWithContentDescription("History").performClick()
        settle()
        // The history comes from the real database, on its own thread.
        var tries = 0
        while (compose.onAllNodesWithText("No tests yet").fetchSemanticsNodes().isEmpty() && tries++ < 100) {
            Thread.sleep(50)
            settle()
        }
        compose.onNodeWithText("No tests yet").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        settle()

        compose.onNodeWithContentDescription("Settings").performClick()
        settle()
        compose.onNodeWithText("Ocean").performClick()
        capture("shell_settings")
        compose.onNodeWithContentDescription("Back").performClick()
        settle()
        compose.onNodeWithContentDescription("Start speed test").assertIsDisplayed()
    }
}
