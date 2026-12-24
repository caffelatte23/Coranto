package io.github.caffelatte23.coranto.reader

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.MainScreen
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOUR = 3_600_000L

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class ReaderLayerTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun titled(title: String) = compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()

    private fun opened() = compose.onAllNodesWithContentDescription("戻る").fetchSemanticsNodes().isNotEmpty()

    private fun open() {
        runBlocking {
            val now = System.currentTimeMillis() - HOUR
            container.db.articleDao().insert(
                Article(urlKey = "1", url = "https://example.com/1", title = "記事一", publishedAt = now, fetchedAt = now),
            )
        }
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        waitFor { titled("記事一") }
        compose.onNodeWithText("記事一").performClick()
        waitFor { opened() && compose.onAllNodesWithText("次の記事へ").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun drag(
        from: Float?,
        x: Int,
        y: Int = 0,
    ) = compose.onRoot().performTouchInput {
        down(Offset(from?.dp?.toPx() ?: (width / 4f), height / 2f))
        repeat(10) { moveBy(Offset(x.dp.toPx() / 10, y.dp.toPx() / 10)) }
        up()
    }

    private fun assertOnPage() {
        waitFor { !opened() }
        compose.onNodeWithText("記事一").performClick()
        waitFor { opened() }
    }

    @Test
    fun backButtonReturnsToThePageWithNoLayerLeft() {
        open()

        compose.onNodeWithContentDescription("戻る").performClick()

        assertOnPage()
    }

    @Test
    fun backScrollsThePageToTheCurrentArticle() {
        runBlocking {
            val now = System.currentTimeMillis() - HOUR
            for (key in 2..30) {
                container.db.articleDao().insert(
                    Article(
                        urlKey = "$key",
                        url = "https://example.com/$key",
                        title = "記事$key",
                        publishedAt = now - key,
                        fetchedAt = now - key,
                    ),
                )
            }
        }
        open()

        // 次の記事は DB から後で届くので、題名が変わるまで待つ
        fun current() = (2..30).map { "記事$it" }.singleOrNull(::titled)
        var title = "記事一"
        repeat(20) {
            compose.onNodeWithText("次の記事へ").performClick()
            waitFor { current().let { it != null && it != title && titled("次の記事へ") } }
            title = requireNotNull(current())
        }

        compose.onNodeWithContentDescription("戻る").performClick()

        waitFor { !opened() && titled(title) }
        compose.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun shortDragReturnsToTheArticle() {
        open()

        drag(null, 80)
        compose.waitForIdle()

        assertEquals(true, opened())
    }

    @Test
    fun longDragClosesTheArticle() {
        open()

        drag(null, 200)

        assertOnPage()
    }

    @Test
    fun dragFromTheEdgeIsIgnored() {
        open()

        drag(10f, 300)
        compose.waitForIdle()

        assertEquals(true, opened())
    }

    @Test
    fun verticalScrollWins() {
        open()

        drag(null, 150, -300)
        compose.waitForIdle()

        assertEquals(true, opened())
    }

    private fun back(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    @Test
    fun cancelledSystemBackKeepsTheArticle() {
        open()
        val dispatcher = compose.activity.onBackPressedDispatcher

        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.6f))
        }
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        compose.waitForIdle()

        assertEquals(true, opened())
        compose.runOnUiThread { dispatcher.onBackPressed() }
        assertOnPage()
    }

    @Test
    fun backDuringOpeningLeavesNoLayer() {
        open()
        compose.onNodeWithContentDescription("戻る").performClick()
        waitFor { !opened() }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("記事一").performClick()
        compose.mainClock.advanceTimeBy(100)

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.autoAdvance = true

        assertOnPage()
    }
}

@RunWith(RobolectricTestRunner::class)
class GazeStateTest {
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
    fun opensInOneFrameWhenAnimationsAreOff() {
        lateinit var state: GazeState
        lateinit var scope: CoroutineScope
        compose.setContent {
            scope = rememberCoroutineScope()
            state = GazeState(scope)
        }
        compose.mainClock.autoAdvance = false

        compose.runOnUiThread { scope.launch { state.open(Rect(0f, 0f, 10f, 10f)) } }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(1f, state.p, 0f)
    }

    @Test
    fun draggingAllTheWayKeepsAFifth() {
        lateinit var state: GazeState
        compose.setContent { state = GazeState(rememberCoroutineScope(), open = true) }

        compose.runOnUiThread { state.drag(1f) }
        compose.waitForIdle()

        assertEquals(0.2f, state.p, 0.001f)
    }
}
