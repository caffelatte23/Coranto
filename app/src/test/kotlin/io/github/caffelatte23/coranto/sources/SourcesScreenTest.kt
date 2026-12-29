package io.github.caffelatte23.coranto.sources

import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.theme.colorsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

private const val NOW = 100 * 60_000L

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "h1200dp")
class SourcesScreenTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()
    private var rows by mutableStateOf(emptyList<SourceRow>())

    private fun row(
        id: Long,
        fetchedAt: Long? = NOW - 8 * 60_000L,
        error: String? = null,
        fetching: Boolean = false,
    ) = SourceRow(
        Source(id, "https://example.com/$id", title = "ソース$id", fetchedAt = fetchedAt, error = error),
        fetching,
    )

    private fun show(vararg initial: SourceRow) {
        rows = initial.toList()
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                SourcesScreen(
                    rows,
                    SourceActions(
                        onRetry = { calls += "retry $it" },
                        onNotify = { id, on -> calls += "notify $id $on" },
                        onRemove = { calls += "remove $it" },
                        onAdd = {},
                    ),
                    now = NOW,
                )
            }
        }
    }

    @Test
    fun retryOnlyOnError() {
        show(row(1), row(2, error = "network"))

        compose.onAllNodesWithText("再試行").fetchSemanticsNodes().let { assertEquals(1, it.size) }
        compose.onNodeWithText("再試行").performClick()

        assertEquals(listOf("retry 2"), calls)
    }

    @Test
    fun notifyShownInRow() {
        val item = row(1)
        show(item.copy(source = item.source.copy(notify = true)))
        compose.onNodeWithText("8分前に更新・新着を知らせる").assertIsDisplayed()
    }

    @Test
    fun errorTextIsAccent() {
        show(row(1, error = "http"))
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("取得できませんでした", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                check(it(layouts))
            }
        assertEquals(
            colorsOf(ThemeName.Light).accent,
            layouts
                .single()
                .layoutInput.style.color,
        )
    }

    @Test
    fun touchTargets() {
        show(row(1, error = "http"))
        compose.onNodeWithText("再試行").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun statusText() {
        show(
            row(1),
            row(2, fetching = true, error = "http"),
            row(3, fetchedAt = null),
            row(4, error = "gone"),
            row(5, error = "http"),
            row(6, error = "parse"),
            row(7, error = "network"),
            row(8, fetchedAt = NOW),
        )

        listOf("8分前に更新", "取得しています", "まだ取得していません", "フィードが見つかりません", "つながりませんでした", "いま更新")
            .forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        assertEquals(2, compose.onAllNodesWithText("取得できませんでした").fetchSemanticsNodes().size)
        compose.onNodeWithText("取得中").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    fun removeOutlineSpansTheButton() {
        show(row(1))
        compose.onNodeWithText("ソース1").performClick()

        val pixels = compose.onNodeWithText("このソースを外す").captureToImage().toPixelMap()
        val middle = pixels.height / 2
        val background = colorsOf(ThemeName.Light).bg
        assertNotEquals(background, pixels[0, middle])
        assertNotEquals(background, pixels[pixels.width - 1, middle])
    }

    @Test
    fun removingNeedsASecondPress() {
        show(row(1))
        compose.onNodeWithText("ソース1").performClick()

        compose.onNodeWithText("このソースを外す").performClick()

        compose.onNodeWithText("保存していない記事も消えます", substring = true).assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
        compose.onNodeWithText("もう一度押して外す").performClick()
        assertEquals(listOf("remove 1"), calls)
        compose.onNodeWithText("もう一度押して外す").assertDoesNotExist()
    }

    @Test
    fun sheetTurnsNotificationOnAndClosesByBack() {
        show(row(1))
        compose.onNodeWithText("ソース1").performClick()

        compose.onNodeWithText("新着を知らせる").performClick()
        assertEquals(listOf("notify 1 true"), calls)

        compose.runOnUiThread {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        compose.onNodeWithText("新着を知らせる").assertDoesNotExist()
    }
}
