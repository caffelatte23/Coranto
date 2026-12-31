package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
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

    private fun layout(
        text: String,
        inSheet: Boolean = false,
    ): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        val matcher = if (inSheet) hasText(text) and hasAnyAncestor(isDialog()) else hasText(text)
        compose
            .onNode(matcher, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertEquals(true, it(layouts)) }
        return layouts.single()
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
            CorantoTheme(ThemeName.Light) { TestMainScreen(container) }
        }
        waitFor("記事")
    }

    @Test
    fun pullMessageFitsInTheRow() {
        compose.onRoot().performTouchInput {
            down(Offset(centerX, 200.dp.toPx()))
            repeat(20) { moveBy(Offset(0f, 20.dp.toPx())) }
        }
        waitFor("新しい記事を取りに行っています")

        assertEquals(false, layout("新しい記事を取りに行っています").hasVisualOverflow)
    }

    @Test
    fun longSourceNameFitsOnOneLineAndOpensInFull() {
        compose.onNodeWithText("ソース").performClick()
        waitFor(LONG)

        val name = layout(LONG)
        assertEquals(1, name.lineCount)
        assertEquals(true, name.isLineEllipsized(0))
        assertEquals(false, layout("つながりませんでした").hasVisualOverflow)
        compose.onNodeWithText(LONG).performClick()
        assertEquals(false, layout(LONG, inSheet = true).hasVisualOverflow)
    }

    @Test
    fun segmentsFit() {
        compose.onNodeWithText("あとで読む").performClick()
        waitFor("これから")

        listOf("これから", "読んだ").forEach { assertEquals(it, false, layout(it).hasVisualOverflow) }
    }

    private companion object {
        const val LONG = "はてなブックマーク テクノロジー"
    }
}

private const val LARGE = 1.15f

/** 端末の文字が 200% でアプリが「大きめ」でも、全部の画面を歩けて、文字が切れない */
@Config(qualifiers = "w412dp-h915dp-420dpi", fontScale = 2f)
class LargeTextWalkTest : A11yTest() {
    override val textSize = LARGE
}

/** 同じ条件の横向き */
@Config(qualifiers = "w915dp-h412dp-land-420dpi", fontScale = 2f)
class LargeTextLandscapeTest : A11yTest() {
    override val textSize = LARGE
}
