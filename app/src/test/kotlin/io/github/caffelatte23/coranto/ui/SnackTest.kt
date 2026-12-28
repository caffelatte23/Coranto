package io.github.caffelatte23.coranto.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SnackTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val snack = SnackState()

    private fun show() = compose.setContent { CorantoTheme(ThemeName.Light) { SnackHost(snack) } }

    @Test
    fun disappearsAfter3600Millis() {
        compose.mainClock.autoAdvance = false
        show()
        compose.runOnUiThread { snack.show("知らせ") }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(3_500)
        compose.onNodeWithText("知らせ").assertExists()

        compose.mainClock.advanceTimeBy(200)

        compose.onNodeWithText("知らせ").assertDoesNotExist()
        compose.onNodeWithText("元に戻す").assertDoesNotExist()
    }

    @Test
    fun undoRunsOnce() {
        var runs = 0
        show()
        snack.show("知らせ") { runs++ }

        compose.onNodeWithText("元に戻す").performClick()

        compose.onNodeWithText("知らせ").assertDoesNotExist()
        assertEquals(1, runs)
    }
}
