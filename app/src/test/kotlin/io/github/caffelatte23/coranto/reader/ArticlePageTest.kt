package io.github.caffelatte23.coranto.reader

import androidx.activity.ComponentActivity
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.ui.SnackState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ArticlePageTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container get() = (RuntimeEnvironment.getApplication() as CorantoApplication).container
    private val snack = SnackState()
    private val long = (1..40).joinToString("") { "<p>段落$it の本文です。本文です。本文です。</p>" }

    // http でない URL にして、本文の取得が通信しないようにする
    private fun add(
        key: Int,
        body: String?,
    ) = runBlocking {
        container.db.articleDao().insert(
            Article(
                urlKey = "$key",
                url = "test:$key",
                title = "記事$key",
                summary = "要約$key",
                body = body,
                publishedAt = 0,
                fetchedAt = 0,
            ),
        )
    }

    private fun readAt(id: Long) =
        runBlocking {
            container.db
                .articleDao()
                .byId(id)
                .first()
                ?.readAt
        }

    private fun show(vararg ids: Long): ReaderStack {
        val stack = ReaderStack()
        stack.open(Page.Article(ids.first(), ids.toList()))
        compose.setContent {
            CorantoTheme(
                ThemeName.Std,
            ) { ReaderLayer(rememberReaderMotion(stack), container, snack) }
        }
        return stack
    }

    // waitForIdle でメインのキューを回さないと、ViewModel の処理が進まない
    private fun await(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun awaitText(text: String) =
        await { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun missingArticleClosesPage() {
        val stack = show(99)

        await { stack.pages.isEmpty() }
    }

    @Test
    fun openAndBackDoesNotMarkRead() {
        val id = add(1, long)
        val stack = show(id)
        awaitText("段落1 ")

        compose.onNodeWithContentDescription("戻る").performClick()

        await { stack.pages.isEmpty() }
        assertNull(readAt(id))
    }

    @Test
    fun systemBackClosesPage() {
        val stack = show(add(1, long))
        awaitText("段落1 ")

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertEquals(emptyList<Page>(), stack.pages)
    }

    @Test
    fun scrollTo97PercentMarksRead() {
        val id = add(1, long)
        show(id)
        awaitText("段落1 ")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        compose.waitForIdle()
        assertNull(readAt(id))

        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(42)

        await { readAt(id) != null }
    }

    @Test
    fun shortArticleIsReadWhenFullyVisible() {
        val id = add(1, "<p>短い本文</p>")
        show(id)

        await { readAt(id) != null }
        assertNotNull(readAt(id))
    }

    @Test
    fun noBodyShowsSummaryAndSiteButton() {
        val id = add(1, null)
        show(id)

        awaitText("要約1")

        compose.onNodeWithText("元のサイト").assertExists()
        compose.waitForIdle()
        assertNull(readAt(id))
    }

    @Test
    fun nextMarksReadAndOpensTheNextUnreadThenCloses() {
        val first = add(1, null)
        val second = add(2, null)
        val stack = show(first, second)
        awaitText("記事1")

        compose.onNodeWithText("次の記事へ").performClick()
        awaitText("記事2")
        assertNotNull(readAt(first))

        compose.onNodeWithText("次の記事へ").performClick()
        await { stack.pages.isEmpty() }
        assertNotNull(readAt(second))
        assertEquals("ここまでで全部です", snack.message?.text)
    }

    @Test
    fun restoresOpenedArticleAndPosition() {
        val id = add(1, long)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val stack =
                rememberSaveable(saver = ReaderStack.Saver) {
                    ReaderStack().apply { open(Page.Article(id, listOf(id))) }
                }
            CorantoTheme(ThemeName.Std) { ReaderLayer(rememberReaderMotion(stack), container, snack) }
        }
        awaitText("段落1 ")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(20)

        restoration.emulateSavedInstanceStateRestore()

        awaitText("段落18 ")
        compose.onNodeWithText("段落18 ", substring = true).assertIsDisplayed()
    }

    @Test
    fun bookmarkSavesAndUnsaves() {
        val id = add(1, long)
        show(id)
        awaitText("段落1 ")
        val bookmark = compose.onNodeWithContentDescription("あとで読む")
        bookmark.assertIsOff()

        bookmark.performClick()

        // DB より画面の反映が遅れるので、印が変わるまで待つ
        await { bookmark.fetchSemanticsNode().config[SemanticsProperties.ToggleableState] == ToggleableState.On }
        assertNotNull(savedAt(id))
        assertEquals("あとで読むに保存しました", snack.message?.text)
        bookmark.performClick()
        await { savedAt(id) == null }
        assertEquals("保存をやめました", snack.message?.text)
    }

    private fun savedAt(id: Long) =
        runBlocking {
            container.db
                .articleDao()
                .byId(id)
                .first()
                ?.savedAt
        }
}
