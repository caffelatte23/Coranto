package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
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

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container

    private fun waitFor(text: String) =
        compose.waitUntil(30_000) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    /** DB への書き込みが終わるのを待つ。時計は進めない */
    private fun load() =
        repeat(20) {
            Thread.sleep(25)
            compose.waitForIdle()
        }

    @Test
    fun refreshRowDoesNotWaitForAnimation() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CorantoTheme(ThemeName.Light) { PullRefresh(true, {}) { row -> row() } }
        }
        repeat(SOON) { compose.mainClock.advanceTimeByFrame() }

        compose.onNodeWithText("新しい記事を取りに行っています").assertIsDisplayed()
    }

    @Test
    fun savedSwipeDoesNotWaitForAnimation() {
        val dao = container.db.articleDao()
        val id =
            runBlocking {
                dao.insert(
                    Article(
                        urlKey = "saved",
                        url = "test:saved",
                        title = "保存した記事",
                        publishedAt = 1,
                        fetchedAt = 1,
                        savedAt = 1,
                    ),
                )
            }
        compose.setContent {
            CorantoTheme(ThemeName.Light) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        compose.onNodeWithText("あとで読む").performClick()
        waitFor("保存した記事")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("保存した記事").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-15.dp.toPx(), 0f)) }
            up()
        }
        repeat(SOON) { compose.mainClock.advanceTimeByFrame() }
        load()
        assertEquals(null, runBlocking { dao.cardsById(listOf(id)).single().savedAt })
    }
}
