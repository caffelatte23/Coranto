package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOUR = 3_600_000L

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class MainScreenTabTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    /** 画面に出ている記事の題名の、最初の1つ */
    private fun shown() = (1..40).map { "記事$it。" }.first(::displayed)

    private fun displayed(text: String): Boolean {
        val nodes = compose.onAllNodesWithText(text)
        return nodes.fetchSemanticsNodes().isNotEmpty() && nodes[0].isDisplayed()
    }

    private fun SemanticsNodeInteraction.isSelected() =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    private fun top(title: String) = compose.onNodeWithText(title).getUnclippedBoundsInRoot().top

    private fun scroll(index: Int) {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
        compose.waitForIdle()
    }

    @Test
    fun eachTabKeepsItsOwnScrollPosition() {
        runBlocking {
            val now = System.currentTimeMillis() - HOUR
            for (key in 1..40) {
                container.db.articleDao().insert(
                    Article(
                        urlKey = "$key",
                        url = "https://example.com/$key",
                        title = "記事$key。",
                        publishedAt = now - key,
                        fetchedAt = now - key,
                    ),
                )
            }
        }
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        waitFor { compose.onAllNodesWithText("記事1。").fetchSemanticsNodes().isNotEmpty() }
        scroll(9)
        val title = shown()
        val before = top(title)

        compose.onNodeWithText("新着").performClick()

        // 分野の中身は DB から後で届くので、切り替わるまで待つ
        waitFor { compose.onNodeWithText("新着").isSelected() && displayed("Coranto") }
        scroll(20)
        compose.onNodeWithText("トップ").performClick()
        waitFor { compose.onNodeWithText("トップ").isSelected() && displayed(title) && top(title) == before }
    }
}
