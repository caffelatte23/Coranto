package io.github.caffelatte23.coranto

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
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
    fun japaneseAndLatinTabsShareABaseline() {
        runBlocking {
            container.settingStore.update { it.copy(topics = listOf(Topic.Android, Topic.Web, Topic.Ai)) }
        }
        val size = mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, size.floatValue)) {
                CorantoTheme(ThemeName.Light) { TestMainScreen(container) }
            }
        }
        waitFor { displayed("Android") }
        val labels = listOf("すべて", "Android", "Web", "AI")
        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle { size.floatValue = scale }
            for (selected in listOf("すべて", "Android")) {
                compose.onNodeWithText(selected).performClick()
                waitFor { compose.onNodeWithText(selected).isSelected() }
                val baselines =
                    labels.map { label ->
                        val node = compose.onNodeWithText(label, useUnmergedTree = true)
                        val results = mutableListOf<TextLayoutResult>()
                        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(results)) }
                        node.fetchSemanticsNode().positionInRoot.y + results.single().firstBaseline
                    }
                assertEquals(baselines.toString(), 1, baselines.distinct().size)
            }
        }
    }

    @Test
    fun backFromAnotherTabGoesHomeFirst() {
        compose.setContent {
            CorantoTheme(ThemeName.Light) { TestMainScreen(container) }
        }
        val dispatcher = compose.activity.onBackPressedDispatcher
        for (tab in listOf("あとで読む", "ソース")) {
            compose.onNodeWithText(tab).performClick()
            waitFor { compose.onAllNodesWithText("ホーム")[0].isSelected().not() }

            compose.runOnUiThread { dispatcher.onBackPressed() }

            waitFor { compose.onNodeWithText("ホーム").isSelected() }
        }
        assertFalse(compose.activity.isFinishing)
        compose.runOnUiThread { dispatcher.onBackPressed() }
        assertTrue(compose.activity.isFinishing)
    }

    private fun insert(count: Int) =
        runBlocking {
            val now = System.currentTimeMillis() - HOUR
            for (key in 1..count) {
                container.db.articleDao().insert(
                    Article(
                        urlKey = "$key",
                        url = "https://example.com/$key",
                        title = "記事$key。",
                        topic = if (key > 20) Topic.Android.name else null,
                        publishedAt = now - key,
                        fetchedAt = now - key,
                    ),
                )
            }
        }

    private fun read() =
        runBlocking {
            container.db
                .articleDao()
                .cards(null, null, 100)
                .first()
                .filter { it.readAt != null }
                .map { it.title }
        }

    @Test
    fun openingMarksReadAndKeepsPosition() {
        insert(40)
        compose.setContent {
            CorantoTheme(ThemeName.Light) { TestMainScreen(container) }
        }
        waitFor { compose.onAllNodesWithText("記事1。").fetchSemanticsNodes().isNotEmpty() }
        scroll(9)
        val title = shown()
        val before = top(title)

        compose.onNodeWithText(title).performSemanticsAction(SemanticsActions.OnClick)

        waitFor { read() == listOf(title) }
        val sent = shadowOf(compose.activity).nextStartedActivity
        assertEquals("https://example.com/${title.removePrefix("記事").removeSuffix("。")}", sent.dataString)
        assertEquals(before, top(title))
    }

    @Test
    fun eachTopicKeepsItsOwnScrollPosition() {
        runBlocking { container.settingStore.update { it.copy(topics = listOf(Topic.Android)) } }
        insert(40)
        compose.setContent {
            CorantoTheme(ThemeName.Light) { TestMainScreen(container) }
        }
        waitFor { compose.onAllNodesWithText("記事1。").fetchSemanticsNodes().isNotEmpty() }
        scroll(9)
        val title = shown()
        val before = top(title)

        compose.onNodeWithText("Android").performClick()

        // 分野の中身は DB から後で届くので、切り替わるまで待つ
        waitFor { compose.onNodeWithText("Android").isSelected() && displayed("記事21。") }
        scroll(12)
        compose.onNodeWithText("すべて").performClick()
        waitFor { compose.onNodeWithText("すべて").isSelected() && displayed(title) && top(title) == before }
    }
}

@Composable
internal fun TestMainScreen(container: Container) {
    val tab = rememberSaveable { mutableStateOf(MainTab.Home) }
    MainScreen(container, onAddSource = {}, onSettings = {}, tab = tab.value, onTab = { tab.value = it })
}
