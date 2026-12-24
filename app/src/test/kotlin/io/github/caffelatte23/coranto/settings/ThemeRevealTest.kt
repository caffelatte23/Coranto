package io.github.caffelatte23.coranto.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeRevealTest {
    private var scale = 1f
    private val compose =
        createAndroidComposeRule<ComponentActivity>(
            ComposeUiTestConfig(
                effectContext =
                    object : MotionDurationScale {
                        override val scaleFactor get() = scale
                    },
            ),
        )

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ComponentActivityRule()).around(compose)

    private var theme by mutableStateOf(ThemeName.Std)
    private lateinit var reveal: RevealState

    @androidx.compose.runtime.Composable
    private fun Content() {
        CorantoTheme(theme) {
            reveal = rememberRevealState()
            ThemeReveal(reveal) { Box(Modifier.fillMaxSize().background(CorantoTheme.colors.bg)) }
        }
    }

    private fun show() {
        compose.setContent { Content() }
        compose.waitForIdle()
    }

    private fun select(name: ThemeName) = compose.runOnIdle { reveal.reveal { theme = name } }

    private fun midway(name: ThemeName) {
        compose.mainClock.autoAdvance = false
        select(name)
        compose.mainClock.advanceTimeBy(200)
        assertTrue(reveal.covering)
    }

    @Test
    fun copyIsDroppedAfterTheCircleOpens() {
        show()
        midway(ThemeName.Vivid)

        compose.mainClock.advanceTimeBy(400)

        assertFalse(reveal.covering)
    }

    @Test
    fun withoutAnimationItSwitchesAtOnce() {
        scale = 0f
        show()
        compose.mainClock.autoAdvance = false

        select(ThemeName.Vivid)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        assertFalse(reveal.covering)
    }

    @Test
    fun goingBackMidwayDropsTheCopy() {
        show()
        midway(ThemeName.Vivid)

        compose.runOnIdle { reveal.clear() }

        assertFalse(reveal.covering)
    }

    @Test
    fun choosingAgainMidwayLeavesNoCopy() {
        show()
        midway(ThemeName.Vivid)

        select(ThemeName.Dark)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertFalse(reveal.covering)
    }

    @Test
    fun recreatingMidwayLeavesNoCopy() {
        val tester = StateRestorationTester(compose)
        tester.setContent { Content() }
        midway(ThemeName.Vivid)

        compose.mainClock.autoAdvance = true
        tester.emulateSavedInstanceStateRestore()

        assertFalse(reveal.covering)
    }
}
