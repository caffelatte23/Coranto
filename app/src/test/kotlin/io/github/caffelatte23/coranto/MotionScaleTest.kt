package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.caffelatte23.coranto.home.PullRefresh
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SOON = 3

/** 端末でアニメーションの倍率を0にしたときと同じ条件で動かす */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class MotionScaleTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose =
        createAndroidComposeRule<ComponentActivity>(
            ComposeUiTestConfig(
                effectContext =
                    object : MotionDurationScale {
                        override val scaleFactor = 0f
                    },
            ),
        )

    @Test
    fun refreshRowDoesNotWaitForAnimation() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CorantoTheme(ThemeName.Light) { PullRefresh(true, {}) { row -> row() } }
        }
        repeat(SOON) { compose.mainClock.advanceTimeByFrame() }

        compose.onNodeWithText("新しい記事を取りに行っています").assertIsDisplayed()
    }
}
