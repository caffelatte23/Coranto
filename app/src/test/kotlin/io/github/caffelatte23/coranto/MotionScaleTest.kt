package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.home.PullRefresh
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SOON = 3
private const val LATER = 1_000L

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

    @get:Rule(order = 2)
    val onboarded = OnboardedRule()

    @Test
    fun refreshRowDoesNotWaitForAnimation() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CorantoTheme(ThemeName.Light) { PullRefresh(true, {}) { row -> row() } }
        }
        repeat(SOON) { compose.mainClock.advanceTimeByFrame() }

        compose.onNodeWithText("新しい記事を取りに行っています").assertIsDisplayed()
    }

    private fun waitFor(text: String) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private fun open() {
        onboarded.finishOnboarding()
        val app = RuntimeEnvironment.getApplication() as CorantoApplication
        val now = System.currentTimeMillis()
        val article =
            Article(urlKey = "1", url = "https://example.com/1", title = "記事", publishedAt = now, fetchedAt = now)
        runBlocking {
            app.container.db
                .articleDao()
                .insert(article)
        }
        compose.setContent { CorantoApp() }
        waitFor("記事")
    }

    /** 操作して、数フレームだけ進める */
    private fun SemanticsNodeInteraction.act(action: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>) {
        compose.mainClock.autoAdvance = false
        performSemanticsAction(action)
        repeat(SOON) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
    }

    /** もう最後の位置にあって、時間がたっても動かない */
    private fun assertSettled(node: SemanticsNodeInteraction) {
        val before = node.getUnclippedBoundsInRoot()
        compose.mainClock.advanceTimeBy(LATER)
        assertEquals(before, node.getUnclippedBoundsInRoot())
    }

    @Test
    fun screenSwitchesAtOnce() {
        open()

        compose.onNodeWithText("届いた記事を探す").act(SemanticsActions.OnClick)

        assertSettled(compose.onNodeWithContentDescription("戻る"))
    }

    @Test
    fun sheetOpensAtOnce() {
        open()

        compose.onNodeWithText("記事").act(SemanticsActions.OnLongClick)

        assertSettled(compose.onNodeWithText("共有"))
    }

    @Test
    fun tabSwitchesAtOnce() {
        open()
        compose.onNodeWithText("あとで読む").performClick()
        waitFor("これから")

        compose.onNodeWithText("ホーム").act(SemanticsActions.OnClick)

        assertSettled(compose.onNodeWithText("届いた記事を探す"))
    }
}
