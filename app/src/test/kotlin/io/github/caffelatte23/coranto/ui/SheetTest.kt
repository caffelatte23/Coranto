package io.github.caffelatte23.coranto.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.theme.colorsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

private const val STATUS = 80
private const val BAR = 130
private const val KEYBOARD = 900

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class SheetTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val theme = mutableStateOf(ThemeName.Light)

    private fun window() = checkNotNull(ShadowDialog.getLatestDialog().window)

    private fun show(height: Int) =
        compose.setContent {
            CorantoTheme(theme.value) {
                Sheet({}) {
                    Box(Modifier.fillMaxWidth().height(height.dp))
                    BasicText("下の項目")
                }
            }
        }

    private fun insets(keyboard: Int = 0) {
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, STATUS, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, BAR))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
                .build()
        compose.waitForIdle()
        compose.runOnUiThread { window().decorView.dispatchApplyWindowInsets(checkNotNull(insets.toWindowInsets())) }
        compose.waitForIdle()
    }

    private fun image() = compose.onNode(isDialog()).captureToImage().toPixelMap()

    private fun textBottom() =
        compose
            .onNodeWithText("下の項目")
            .fetchSemanticsNode()
            .boundsInRoot.bottom

    @Test
    fun reachesTheBottomAndKeepsContentAboveTheBarAndKeyboard() {
        show(height = 100)
        insets()

        val bg = colorsOf(ThemeName.Light).bg
        var image = image()
        assertEquals(bg, image[0, image.height - 1])
        assertTrue(textBottom() <= image.height - BAR)

        insets(keyboard = KEYBOARD)
        image = image()
        assertEquals(bg, image[0, image.height - 1])
        assertTrue(textBottom() <= image.height - KEYBOARD)
    }

    @Test
    fun tallContentStaysBelowTheStatusBar() {
        show(height = 2_000)
        insets()

        val sheet = compose.onNode(hasScrollAction()).fetchSemanticsNode()
        assertTrue(sheet.boundsInRoot.top >= STATUS)
    }

    @Test
    fun barIconsFollowTheTheme() {
        show(height = 100)
        compose.waitForIdle()

        fun light() =
            WindowCompat.getInsetsController(window(), window().decorView).let {
                it.isAppearanceLightNavigationBars to it.isAppearanceLightStatusBars
            }
        assertEquals(true to true, light())

        theme.value = ThemeName.Dark
        compose.waitForIdle()
        assertEquals(false to false, light())
    }
}
