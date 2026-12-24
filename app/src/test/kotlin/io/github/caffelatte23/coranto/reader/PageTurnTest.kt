package io.github.caffelatte23.coranto.reader

import androidx.activity.ComponentActivity
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOUR = 3_600_000L
private const val SLOW = 200L

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class PageTurnTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container
    private val ids = mutableListOf<Long>()

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun titled(title: String) = compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()

    private fun readAt(at: Int = 0) =
        runBlocking {
            container.db
                .articleDao()
                .byId(ids[at])
                .first()
                ?.readAt
        }

    /** 画面からは分からない DB の書き込みと読み直しを待つ */
    private fun settle() =
        repeat(20) {
            Thread.sleep(25)
            compose.waitForIdle()
        }

    private fun open(
        vararg titles: String,
        body: String? = null,
    ) {
        runBlocking {
            val now = System.currentTimeMillis() - HOUR
            titles.forEachIndexed { i, title ->
                ids +=
                    container.db.articleDao().insert(
                        Article(
                            urlKey = "$i",
                            url = "https://example.com/$i",
                            title = title,
                            // 本文は2件目から付ける
                            body = body.takeIf { i > 0 },
                            publishedAt = now - i,
                            fetchedAt = now - i,
                        ),
                    )
            }
        }
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        waitFor { titled(titles.first()) }
        compose.onNodeWithText(titles.first()).performClick()
        waitFor {
            compose.onAllNodesWithContentDescription("戻る").fetchSemanticsNodes().isNotEmpty() &&
                titled("次の記事へ")
        }
    }

    /** 画面の幅に対する割合で左へ動かす。速さで決まらないように、ゆっくり動かす */
    private fun turn(
        share: Float,
        up: Float = 0f,
        fromRight: Int = 40,
        cancel: Boolean = false,
    ) {
        compose.onRoot().performTouchInput {
            down(Offset(width - fromRight.dp.toPx(), height / 2f))
            repeat(10) { moveBy(Offset(-width * share / 10, -up.dp.toPx() / 10), SLOW) }
        }
        // 指を置いたままの間に、下の紙が読み込まれる
        settle()
        compose.onRoot().performTouchInput { if (cancel) cancel() else up() }
        compose.waitForIdle()
    }

    /** 一番上の紙の題名の幅。めくれると縮む */
    private fun width() = compose.onNodeWithText("記事一").getBoundsInRoot().run { right - left }

    private fun assertStayed() {
        assertEquals(true, titled("記事一"))
        assertEquals(false, titled("記事二"))
        assertNull(readAt())
    }

    @Test
    fun turnsPast30Percent() {
        open("記事一", "記事二")

        turn(0.31f)

        waitFor { titled("記事二") && !titled("記事一") }
        assertNotNull(readAt())
    }

    @Test
    fun cancelsBelow30Percent() {
        open("記事一", "記事二")

        turn(0.29f)

        assertStayed()
    }

    @Test
    fun articleUnderneathIsReadOnlyOnceItIsOnTop() {
        open("記事一", "記事二", body = "<p>短い本文。</p>")

        turn(0.2f)
        settle()
        assertNull(readAt(1))

        turn(0.6f)
        waitFor { titled("記事二") && readAt(1) != null }
    }

    @Test
    fun turningPastTheLastDoesNotGoBackToReadArticles() {
        open("記事一", "記事二")
        turn(0.6f)
        waitFor { titled("記事二") && !titled("記事一") }
        settle()

        turn(0.6f)

        waitFor { titled("ここまでで全部です") || titled("記事一") }
        assertEquals(true, titled("記事二"))
        assertEquals(false, titled("記事一"))
    }

    /** 画面の幅の2割を、[step] ミリ秒おきの5回で左へ動かして離す */
    private fun short(step: Long) {
        compose.onRoot().performTouchInput {
            down(Offset(width - 40.dp.toPx(), height / 2f))
            repeat(5) { moveBy(Offset(-width * 0.2f / 5, 0f), step) }
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun flickBelow30PercentTurns() {
        open("記事一", "記事二")

        short(16)

        waitFor { titled("記事二") && !titled("記事一") }
    }

    @Test
    fun slowShortDragComesBack() {
        open("記事一", "記事二")

        short(SLOW)
        settle()

        assertStayed()
    }

    /** 下の紙を組んでいる間は、指の動きがまとめて1つのイベントで届く */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun flickDeliveredInOneEventTurns() {
        open("記事一", "記事二")

        compose.onRoot().performTouchInput {
            val start = Offset(width - 40.dp.toPx(), height / 2f)

            fun at(part: Float) = start - Offset(width * 0.2f * part, 0f)
            down(start)
            updatePointerTo(0, at(1f))
            moveWithHistory(listOf(-48L, -32L, -16L), listOf(at(0.25f), at(0.5f), at(0.75f)), 64)
            up()
        }

        waitFor { titled("記事二") && !titled("記事一") }
    }

    @Test
    fun cancelledGestureLeavesNoLayer() {
        open("記事一", "記事二")

        turn(0.6f, cancel = true)

        assertStayed()
    }

    @Test
    fun edgeStartIsIgnored() {
        open("記事一", "記事二")

        turn(0.6f, fromRight = 23)

        assertStayed()
    }

    @Test
    fun verticalScrollWins() {
        open("記事一", "記事二")

        turn(0.4f, up = 400f)

        assertStayed()
    }

    @Test
    fun lastArticleShowsMessage() {
        open("記事一")

        turn(0.5f)

        waitFor { titled("ここまでで全部です") }
        assertStayed()
    }

    @Test
    fun nextButtonTurnsToTheNextArticle() {
        open("記事一", "記事二")

        compose.onNodeWithText("次の記事へ").performClick()

        waitFor { titled("記事二") && !titled("記事一") }
    }

    @Test
    fun pageTurnsWhileDragging() {
        open("記事一", "記事二")

        val flat = width()

        compose.onRoot().performTouchInput {
            down(Offset(width - 40.dp.toPx(), height / 2f))
            repeat(10) { moveBy(Offset(-width / 20f, 0f), SLOW) }
        }
        compose.waitForIdle()

        assertTrue(width() < flat * 0.9f)
    }

    @Test
    fun backDuringTurnLeavesNoLayer() {
        open("記事一", "記事二")
        val flat = width()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("次の記事へ").performClick()
        // 次の記事は DB から後で届くので、めくれ始めるまで待つ
        compose.waitUntil(30_000) {
            compose.mainClock.advanceTimeByFrame()
            width() < flat * 0.99f
        }

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.autoAdvance = true

        waitFor { compose.onAllNodesWithContentDescription("戻る").fetchSemanticsNodes().isEmpty() }
        assertEquals(true, titled("記事二"))
    }
}

@RunWith(RobolectricTestRunner::class)
class PageTurnStateTest {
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
    fun finishesInOneFrameWhenAnimationsAreOff() {
        val state = PageTurnState()
        lateinit var scope: CoroutineScope
        compose.setContent { scope = rememberCoroutineScope() }
        compose.mainClock.autoAdvance = false

        compose.runOnUiThread { scope.launch { state.finish() } }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(1f, state.p, 0f)
    }
}
