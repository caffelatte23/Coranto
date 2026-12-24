package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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

/** 画面の部品だけでは、つなぎ忘れに気づけないので、MainScreen ごと動かす */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class MainScreenSwipeTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container
    private val articles = container.db.articleDao()

    private fun insert(savedAt: Long? = null) =
        runBlocking {
            articles.insert(
                Article(
                    urlKey = "1",
                    url = "https://example.com/1",
                    title = "記事",
                    publishedAt = 1,
                    fetchedAt = 1,
                    savedAt = savedAt,
                ),
            )
        }

    private fun stored(id: Long) = runBlocking { articles.cardsById(listOf(id)).single() }

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun show() {
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
    }

    private fun swipe(distance: Float) {
        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(distance.dp.toPx() / 10, 0f)) }
            up()
        }
    }

    // 記事を開くと、戻るボタンが出る
    private fun opened() = compose.onAllNodesWithContentDescription("戻る").fetchSemanticsNodes().isNotEmpty()

    private fun shown(text: String) =
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun swipingRightOnHomeSaves() {
        val id = insert()
        show()
        waitFor { shown("記事") }

        swipe(150f)

        waitFor { stored(id).savedAt != null }
        assertEquals(false, opened())
    }

    @Test
    fun swipingLeftOnHomeMarksRead() {
        val id = insert()
        show()
        waitFor { shown("記事") }

        swipe(-150f)

        waitFor { stored(id).readAt != null }
        assertEquals(false, opened())
    }

    @Test
    fun swipingOnTheSavedListFinishesAndRemoves() {
        val id = insert(savedAt = 1)
        show()
        compose.onNodeWithText("あとで読む").performClick()
        waitFor { shown("記事") }

        swipe(150f)

        waitFor { stored(id).readAt != null }
        assertEquals(false, opened())
        compose.onNodeWithText("読んだ").performClick()
        waitFor { shown("記事") }
        swipe(-150f)
        waitFor { stored(id).savedAt == null }
    }

    // ソースがないので、通信はしない
    @Test
    fun pullingDownAtTheTopRefreshes() {
        insert()
        show()
        waitFor { shown("記事") }

        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, 20.dp.toPx())) }
            up()
        }

        waitFor { shown("新しい記事はまだありません") }
        assertEquals(false, opened())
    }

    @Test
    fun shortPullDoesNotRefresh() {
        insert()
        show()
        waitFor { shown("記事") }

        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, 16.dp.toPx())) }
            up()
        }
        compose.waitForIdle()

        assertEquals(false, shown("新しい記事はまだありません"))
        assertEquals(false, opened())
    }
}
