package io.github.caffelatte23.coranto

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.data.db.Article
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
private const val LATER = 2_000L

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

    private fun shot(): Bitmap = compose.onRoot().captureToImage().asAndroidBitmap()

    /** 数フレームで出た絵が、時間をおいた絵と同じ */
    private fun assertSettledAtOnce(what: String) {
        repeat(SOON) { compose.mainClock.advanceTimeByFrame() }
        val soon = shot()
        compose.mainClock.advanceTimeBy(LATER)
        assertEquals(what, true, soon.sameAs(shot()))
    }

    private fun waitFor(text: String) =
        compose.waitUntil(30_000) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    /** 本文と次の記事を DB から読み終えるのを待つ。時計は進めない */
    private fun load() =
        repeat(20) {
            Thread.sleep(25)
            compose.waitForIdle()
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
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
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

    @Test
    fun readerMovesWithoutAnimation() {
        runBlocking {
            for (i in 1..2) {
                container.db.articleDao().insert(
                    Article(
                        urlKey = "$i",
                        url = "https://example.com/$i",
                        title = "記事$i",
                        body = "<p>本文$i</p>",
                        publishedAt = 10L - i,
                        fetchedAt = 10L - i,
                    ),
                )
            }
        }
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        compose.waitUntil(30_000) { compose.onAllNodesWithText("記事1").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.advanceTimeBy(LATER)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText("記事1").performClick()
        waitFor("本文1")
        load()
        assertSettledAtOnce("開く")

        compose.onNodeWithText("次の記事へ").performClick()
        waitFor("本文2")
        load()
        assertSettledAtOnce("めくる")

        compose.onNodeWithContentDescription("戻る").performClick()
        compose.mainClock.advanceTimeByFrame()
        load()
        assertSettledAtOnce("戻る")
    }
}
