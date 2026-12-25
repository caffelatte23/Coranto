package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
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
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOUR = 3_600_000L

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

    private fun insert(
        savedAt: Long? = null,
        title: String = "記事",
    ) = runBlocking {
        articles.insert(
            Article(
                urlKey = title,
                url = "https://example.com/$title",
                title = title,
                // 引いて更新の片付けで消えない、最近の日時
                publishedAt = System.currentTimeMillis() - HOUR,
                fetchedAt = System.currentTimeMillis() - HOUR,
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

    // 空の紙面の文にも「記事」が入るので、題名は丸ごとで探す
    private fun titled(title: String) = compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()

    private fun shown(text: String) =
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun swipingRightOnHomeSaves() {
        val id = insert()
        show()
        waitFor { titled("記事") }

        swipe(150f)

        waitFor { stored(id).savedAt != null }
        assertEquals(false, opened())
    }

    @Test
    fun swipingLeftOnHomeMarksRead() {
        val id = insert()
        show()
        waitFor { titled("記事") }

        swipe(-150f)

        waitFor { stored(id).readAt != null }
        assertEquals(false, opened())
    }

    @Test
    fun swipingOnTheSavedListFinishesAndRemoves() {
        insert(savedAt = 0, title = "下の記事")
        val id = insert(savedAt = 1)
        show()
        compose.onNodeWithText("あとで読む").performClick()
        waitFor { titled("記事") && titled("下の記事") }
        val below = compose.onNodeWithText("下の記事")
        val before = below.fetchSemanticsNode().positionInRoot.y

        compose.mainClock.autoAdvance = false
        swipe(150f)
        compose.mainClock.advanceTimeBy(100)
        assertEquals(null, stored(id).readAt)
        assertEquals(before, below.fetchSemanticsNode().positionInRoot.y)
        compose.mainClock.autoAdvance = true

        waitFor { stored(id).readAt != null && !titled("記事") }
        assertEquals(true, below.fetchSemanticsNode().positionInRoot.y < before)
        assertEquals(false, opened())
        compose.onNodeWithText("読んだ").performClick()
        waitFor { titled("記事") }
        compose.mainClock.autoAdvance = false
        swipe(-150f)
        compose.mainClock.advanceTimeBy(100)
        assertEquals(1L, stored(id).savedAt)
        compose.mainClock.autoAdvance = true
        waitFor { stored(id).savedAt == null && !titled("記事") }
    }

    // ソースがないので、通信はしない
    @Test
    fun pullingDownAtTheTopRefreshes() {
        insert()
        show()
        waitFor { titled("記事") }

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
        waitFor { titled("記事") }

        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, 16.dp.toPx())) }
            up()
        }
        compose.waitForIdle()

        assertEquals(false, shown("新しい記事はまだありません"))
        assertEquals(false, opened())
    }

    private fun arrive(
        key: Int,
        title: String,
    ) = runBlocking {
        val later = System.currentTimeMillis() + key * 1000L
        articles.insert(
            Article(
                urlKey = "n$key",
                url = "https://example.com/n$key",
                title = title,
                publishedAt = later,
                fetchedAt = later,
            ),
        )
    }

    // 紙面を組んだあとに2件届いてから、引く
    private fun pullWithTwoArrivals() {
        insert()
        show()
        waitFor { titled("記事") }
        arrive(1, "届いた一")
        arrive(2, "届いた二")

        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, 20.dp.toPx())) }
            up()
        }

        waitFor { shown("いま届いた記事") && shown("2件届きました") }
    }

    @Test
    fun pullingOnTopShowsTheArrivedArticles() {
        pullWithTwoArrivals()

        assertEquals(true, shown("届いた一"))
        assertEquals(true, shown("届いた二"))
    }

    @Test
    fun nextFromAnArrivedArticleFollowsThePage() {
        pullWithTwoArrivals()
        compose.onNodeWithText("届いた二").performClick()
        waitFor { opened() }

        compose.onNodeWithText("次の記事へ").performClick()

        waitFor { shown("届いた一") }
    }

    @Test
    fun swipedFaceIsNotClippedAtTheMargin() {
        insert()
        show()
        waitFor { titled("記事") }
        val face = compose.onNodeWithText("記事")
        val middle =
            face
                .fetchSemanticsNode()
                .boundsInRoot.center.y
                .toInt()

        face.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(8.dp.toPx(), 0f)) }
        }

        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().toPixelMap()
        // 右へ動かしている間は、面が右の余白に出る
        assertNotEquals(image[image.width - 1, 0], image[image.width - 8, middle])
    }
}
