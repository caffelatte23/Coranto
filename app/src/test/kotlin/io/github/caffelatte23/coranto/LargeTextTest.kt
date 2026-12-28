package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 端末の文字の大きさを 200% にしたとき、切れたり重なったりしない */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi", fontScale = 2f)
class LargeTextTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container

    private fun waitFor(text: String) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private fun assertNotCut(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertEquals(true, it(layouts)) }
        assertEquals(text, false, layouts.single().hasVisualOverflow)
    }

    @Before
    fun open() {
        runBlocking {
            container.db.sourceDao().insert(
                Source(feedUrl = "https://example.com/feed", title = LONG, error = "network"),
            )
            val now = System.currentTimeMillis()
            container.db.articleDao().insert(
                Article(
                    urlKey = "1",
                    url = "https://example.com/1",
                    title = "記事",
                    publishedAt = now,
                    fetchedAt = now,
                ),
            )
        }
        compose.setContent {
            CorantoTheme(ThemeName.Light) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        waitFor("記事")
    }

    @Test
    fun pullMessageFitsInTheBand() {
        compose.onRoot().performTouchInput {
            down(Offset(centerX, 200.dp.toPx()))
            repeat(20) { moveBy(Offset(0f, 20.dp.toPx())) }
        }
        waitFor("離すと刷り始めます")

        assertNotCut("離すと刷り始めます")
    }

    @Test
    fun longSourceNameIsNotCut() {
        compose.onNodeWithText("ソース").performClick()
        waitFor(LONG)

        assertNotCut(LONG)
    }

    private companion object {
        const val LONG = "はてなブックマーク テクノロジー"
    }
}
