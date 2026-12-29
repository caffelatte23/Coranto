package io.github.caffelatte23.coranto.saved

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.TestMainScreen
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val QUICK = "5分で読める"
private const val LONG = "じっくり読む"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class SavedScreenTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container
    private val articles = container.db.articleDao()

    // 保存した順を key の順にするため、1つの時刻から引く
    private val started = System.currentTimeMillis()

    private fun insert(
        key: Int,
        minutes: Int? = null,
    ) = runBlocking {
        val now = started
        articles.insert(
            Article(
                urlKey = "$key",
                url = "https://example.com/$key",
                title = "記事$key。",
                minutes = minutes,
                publishedAt = now,
                fetchedAt = now,
                savedAt = now - key,
            ),
        )
    }

    private fun marks(id: Long) = runBlocking { articles.byId(id).first()!!.let { it.readAt to it.savedAt } }

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun containing(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

    private fun open(waitsFor: String) {
        compose.setContent { CorantoTheme(ThemeName.Light) { TestMainScreen(container) } }
        compose.onNodeWithText("あとで読む").performClick()
        waitFor { shown(waitsFor) }
    }

    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .positionInRoot.y

    private fun SemanticsNodeInteraction.isSelected() =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    @Test
    fun countsAreShown() {
        (1..3).forEach { insert(it, minutes = 3) }
        insert(4, minutes = 12)

        open(QUICK)

        assertEquals(true, shown("3件"))
        assertEquals(true, shown("1件"))
        assertEquals(1, containing("・約12分"))
    }

    @Test
    fun unknownMinutesShowsNoTime() {
        insert(1)

        open("記事1。")

        assertEquals(true, shown(LONG))
        assertEquals(0, containing("約"))
        assertEquals(0, containing("null"))
        // 時刻も、時間が空の区切りも出さない
        assertEquals(0, containing("いま"))
        assertEquals(0, containing("・"))
    }

    @Test
    fun emptySectionIsHidden() {
        insert(1, minutes = 3)

        open("記事1。")

        assertEquals(true, shown(QUICK))
        assertEquals(false, shown(LONG))
        assertEquals(true, shown("開いた記事は「読んだ」に移ります。長押しで外せます。"))
    }

    @Test
    fun openedMovesToDone() {
        val id = insert(1, minutes = 3)
        open("記事1。")

        compose.onNodeWithText("記事1。").performClick()

        waitFor { !shown("記事1。") }
        assertEquals("https://example.com/1", shadowOf(compose.activity).nextStartedActivity.dataString)
        assertEquals(true, marks(id).first != null)
        assertEquals(true, shown("ホームで記事を右へ動かすか、長押しのメニューから保存できます。"))
        compose.onNodeWithText("読んだ").performClick()
        waitFor { shown("記事1。") }
        assertEquals(1, containing("・約3分"))
        assertEquals(false, shown(QUICK))
    }

    @Test
    fun menuRemoves() {
        val id = insert(1, minutes = 3)
        val savedAt = marks(id).second
        open("記事1。")

        compose.onNodeWithText("記事1。").performTouchInput { longClick() }
        waitFor { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("あとで読むから外す") and hasAnyAncestor(isDialog())).performClick()

        waitFor { marks(id).second == null && !shown("記事1。") }
        waitFor { shown("元に戻す") }
        compose.onNodeWithText("元に戻す").performClick()
        waitFor { shown("記事1。") }
        assertEquals(savedAt, marks(id).second)
    }

    @Test
    fun minutesAppearWhenPageLoads() {
        val id = insert(1)
        insert(2, minutes = 12)
        open("記事1。")
        assertEquals(false, shown(QUICK))

        runBlocking { articles.setPage(id, null, 3, 1) }

        waitFor { shown(QUICK) }
        assertEquals(true, top("記事1。") < top(LONG))
        // 区分の最後の1件が移ると、区分ごと消える
        runBlocking { articles.setMarks(id, null, null) }
        waitFor { !shown(QUICK) }
    }

    @Test
    fun segmentsTellWhichIsSelected() {
        open("これから")

        listOf("これから", "読んだ").forEach {
            val config = compose.onNodeWithText(it).fetchSemanticsNode().config
            assertEquals(Role.Tab, config.getOrNull(SemanticsProperties.Role))
        }
        assertEquals(true, compose.onNodeWithText("これから").isSelected())
        assertEquals(false, compose.onNodeWithText("読んだ").isSelected())
        compose.onNodeWithText("読んだ").performClick()
        assertEquals(true, compose.onNodeWithText("読んだ").isSelected())
        assertEquals(false, compose.onNodeWithText("これから").isSelected())
        assertEquals(true, shown("読んだ記事はまだありません。"))
    }

    @Test
    fun bottomTabsKeepSectionAndScroll() {
        (1..30).forEach { insert(it, minutes = 3) }
        open("記事1。")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(12)
        compose.waitForIdle()
        val before = top("記事14。")

        // 下のメニューを行き来する
        compose.onNodeWithText("ソース").performClick()
        compose.onNodeWithText("あとで読む").performClick()
        waitFor { shown("記事14。") }
        assertEquals(before, top("記事14。"))
        compose.onNodeWithText("読んだ").performClick()
        compose.onNodeWithText("ホーム").performClick()
        compose.onNodeWithText("あとで読む").performClick()
        assertEquals(true, compose.onNodeWithText("読んだ").isSelected())
    }
}
