package io.github.caffelatte23.coranto.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.core.FeedItem
import io.github.caffelatte23.coranto.core.FeedRow
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

private const val MISSING = "file:///missing.png"

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    // 画像を出すと Coil の共有の読み込み役ができ、後のテストでアプリが差し替えられなくなる
    @OptIn(DelicateCoilApi::class)
    @After
    fun resetImageLoader() = SingletonImageLoader.reset()

    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun card(
        id: Long,
        readAt: Long? = null,
        title: String = "記事$id",
        image: String? = null,
    ) = ArticleCard(id, "https://example.com/$id", title, "要約$id", image, null, null, 0, 0, readAt, null, "Zenn", 1)

    private fun state(
        vararg cards: ArticleCard,
        large: Boolean = false,
    ) = HomeState(
        rows =
            cards.map {
                val item = FeedItem(it.id, large)
                if (large) FeedRow.Card(item) else FeedRow.Line(item)
            },
        cards = cards.associateBy { it.id },
    )

    private fun show(state: HomeState) =
        compose.setContent {
            CorantoTheme(ThemeName.Light) { HomeScreen(state, onShow = {}, onOpen = {}, swipes = null, now = 0) }
        }

    private fun spoken(title: String) =
        compose
            .onNodeWithText(title)
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .map { it.text }

    private fun layout(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertEquals(true, it(layouts)) }
        return layouts.single()
    }

    private fun count(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun cardIsOneButton() {
        show(state(card(1, readAt = 1).copy(savedAt = 1, sourceCount = 3)))

        compose.onNodeWithText("記事1").assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertEquals(listOf("記事1", "Zenn・いま・ほか2件・保存済み・既読"), spoken("記事1"))
    }

    @Test
    fun readLooksTheSame() {
        show(state(card(1), card(2, readAt = 1)))

        assertEquals(layout("記事1").layoutInput.style, layout("記事2").layoutInput.style)
        // 「既読」は読み上げだけに足す
        assertEquals("Zenn・いま・既読", spoken("記事2").last())
    }

    @Test
    fun brokenImageFallsBack() {
        var large by mutableStateOf(true)
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                HomeScreen(state(card(1, image = MISSING), large = large), onShow = {}, onOpen = {}, swipes = null)
            }
        }
        compose.waitUntil(30_000) { count("picture") == 0 }
        assertEquals(0, count("mark"))

        compose.runOnIdle { large = false }
        compose.waitUntil(30_000) { count("mark") == 1 }
        assertEquals(0, count("picture"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun longTitleIsCut() {
        val long = "とても長い題名".repeat(20)
        var large by mutableStateOf(true)
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                HomeScreen(state(card(1, title = long), large = large), onShow = {}, onOpen = {}, swipes = null)
            }
        }
        assertEquals(2, layout(long).lineCount)
        assertEquals(true, layout(long).hasVisualOverflow)

        compose.runOnIdle { large = false }
        compose.waitForIdle()
        assertEquals(3, layout(long).lineCount)
        assertEquals(true, layout(long).hasVisualOverflow)
    }

    @Test
    fun sourceFilterBar() {
        var state by mutableStateOf(HomeState(topics = listOf(Topic.Web)))
        val shown = mutableListOf<HomeFilter>()
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                Home(state, onShow = {
                    shown += it
                    state = state.copy(filter = it)
                }, now = 0, onOpen = {}, swipes = null)
            }
        }
        compose.onNodeWithText("Web").performClick()

        compose.runOnIdle { state = state.copy(filter = HomeFilter.BySource(1, "Kotlin Blog")) }
        compose.onNodeWithText("Kotlin Blog の記事だけ").assertIsDisplayed()
        compose.onNodeWithText("Web").assertDoesNotExist()
        compose.onNodeWithContentDescription("絞り込みをやめる").performClick()
        assertEquals(HomeFilter.ByTopic(Topic.Web), shown.last())

        // 端末の戻るも×と同じ
        compose.runOnIdle { state = state.copy(filter = HomeFilter.BySource(1, "Kotlin Blog")) }
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(HomeFilter.ByTopic(Topic.Web), state.filter)
        assertEquals(false, compose.activity.isFinishing)
    }

    @Test
    fun hasNoSearchButton() {
        show(state(card(1)))

        compose.onNodeWithContentDescription("検索").assertDoesNotExist()
        compose.onNodeWithText("検索").assertDoesNotExist()
    }

    @Test
    fun saysWhyThereAreNoArticles() {
        var state by mutableStateOf(HomeState(firstFetching = true))
        compose.setContent {
            CorantoTheme(ThemeName.Light) { HomeScreen(state, onShow = {}, onOpen = {}, swipes = null) }
        }
        compose.onNodeWithText("新しい記事を取りに行っています").assertIsDisplayed()
        compose.runOnIdle { state = HomeState() }
        compose.onNodeWithText("まだ記事がありません").assertIsDisplayed()
        compose.runOnIdle { state = HomeState(offline = true) }
        compose.onNodeWithText("つながりませんでした。下に引くと、もう一度取りに行きます").assertIsDisplayed()
        compose.runOnIdle { state = HomeState(HomeFilter.ByTopic(Topic.Web), listOf(Topic.Web)) }
        compose.onNodeWithText("この分野の記事はまだありません。").assertIsDisplayed()
    }

    @Test
    fun scrollPositionSurvivesRecreation() {
        val restoration = StateRestorationTester(compose)
        val state = state(*Array(40) { card(it + 1L) })
        restoration.setContent {
            CorantoTheme(ThemeName.Light) { HomeScreen(state, onShow = {}, onOpen = {}, swipes = null) }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        compose.onNodeWithText("記事1").assertDoesNotExist()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("記事29").assertIsDisplayed()
    }
}
