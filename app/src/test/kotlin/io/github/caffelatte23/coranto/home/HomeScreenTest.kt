package io.github.caffelatte23.coranto.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.core.Block
import io.github.caffelatte23.coranto.core.Item
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun card(
        id: Long,
        readAt: Long? = null,
    ) = ArticleCard(id, "https://example.com/$id", "記事$id", "要約$id", null, null, null, 0, 0, readAt, null, "Zenn", 1)

    private fun state(vararg cards: ArticleCard) =
        HomeState(
            tabs = listOf(HomeTab.Top, HomeTab.Fresh),
            blocks = cards.map { Block.Headline(Item(it.id, it.title)) },
            cards = cards.associateBy { it.id },
        )

    private fun show(state: HomeState) =
        compose.setContent {
            CorantoTheme(
                ThemeName.Std,
            ) { HomeScreen(state, onSelect = {}, onOpen = {}, swipes = null) }
        }

    @Test
    fun readArticleIsOneElementThatEndsWithRead() {
        show(state(card(1, readAt = 1)))

        val face = compose.onNodeWithText("記事1", substring = true)
        face.assertHasClickAction().assertHeightIsAtLeast(48.dp)
        val spoken = face.fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertEquals("記事1", spoken.first())
        assertEquals(2, spoken.size)
        assert(spoken.last().startsWith("Zenn　") && spoken.last().endsWith("　既読")) { spoken.last() }
    }

    @Test
    fun hasNoSearchButton() {
        show(state(card(1)))

        compose.onNodeWithContentDescription("検索").assertDoesNotExist()
        compose.onNodeWithText("検索").assertDoesNotExist()
    }

    @Test
    fun saysSoWhenThereAreNoArticles() {
        show(state())

        compose.onNodeWithText("まだ記事がありません").assertIsDisplayed()
    }

    @Test
    fun scrollPositionSurvivesRecreation() {
        val restoration = StateRestorationTester(compose)
        val state = state(*Array(40) { card(it + 1L) })
        restoration.setContent {
            CorantoTheme(
                ThemeName.Std,
            ) { HomeScreen(state, onSelect = {}, onOpen = {}, swipes = null) }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        compose.onNodeWithText("記事1").assertDoesNotExist()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("記事29").assertIsDisplayed()
    }

    @Test
    fun drawsShelfOnlyWhenItHasArticles() {
        var state by mutableStateOf(state(card(1)).let { it.copy(blocks = it.blocks + Block.Shelf) })
        compose.setContent {
            CorantoTheme(
                ThemeName.Std,
            ) { HomeScreen(state, onSelect = {}, onOpen = {}, swipes = null) }
        }
        compose.onNodeWithText("保存した中から、5分で読める").assertDoesNotExist()

        state = state.copy(shelf = listOf(card(2)))

        compose.onNodeWithText("保存した中から、5分で読める").assertIsDisplayed()
        compose.onNodeWithText("記事2", substring = true).assertHasClickAction()
    }

    @Test
    fun savedFaceSaysSo() {
        show(state(card(1).copy(savedAt = 1)))

        compose.onNodeWithText("記事1", substring = true).assert(hasStateDescription("保存済み"))
    }

    /** 印は右端から 10〜28dp の幅で、題名の1行目の高さまで下がる */
    @Test
    fun titleStaysClearOfTheSavedMark() {
        val long = card(1).copy(title = "とても長い題名".repeat(12), savedAt = 1, imageUrl = null)
        var draw by mutableStateOf<@Composable () -> Unit>({ FreshRow(long, {}, 0) })
        compose.setContent { CorantoTheme(ThemeName.Std) { Box(Modifier.width(300.dp).testTag("face")) { draw() } } }
        val shapes = listOf(FaceShape.Tall, FaceShape.Small, FaceShape.Wide, FaceShape.Headline)
        val faces = shapes.map<FaceShape, @Composable () -> Unit> { { Face(long, it, Color.Gray, {}) } }
        for (face in listOf(draw) + faces) {
            draw = face
            compose.waitForIdle()
            val right = compose.onNodeWithTag("face").getUnclippedBoundsInRoot().right
            val title = compose.onNodeWithText(long.title, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assert(title.right <= right - 28.dp) { "${title.right} / $right" }
        }
    }
}
