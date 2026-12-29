package io.github.caffelatte23.coranto.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.room.Room
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.core.FeedItem
import io.github.caffelatte23.coranto.core.feedLayout
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class RefreshTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val models = TestViewModels()
    private var clock = 100L

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() = models.close(db)

    private suspend fun add(
        key: Int,
        at: Long,
    ) = articles.insert(
        Article(urlKey = "$key", url = "https://example.com/$key", title = "記事$key", publishedAt = at, fetchedAt = at),
    )

    private fun model(fetch: suspend (onFetched: () -> Unit) -> Unit = { it() }) =
        models.track(
            HomeViewModel(
                articles,
                MutableStateFlow(Settings()),
                HomeRefresh(db.sourceDao(), fetch, { id, count -> app.getString(id, count) }, { clock }),
            ),
        )

    private suspend fun HomeViewModel.await(condition: (HomeState) -> Boolean) =
        withTimeout(30_000) { state.first(condition) }

    private fun HomeState.ids() = rows.map { it.item.id }

    @Test
    fun refreshMessages() =
        runBlocking {
            val first = add(1, 1)
            var third = 0L
            val model =
                model {
                    third = add(3, 300)
                    it()
                }
            model.await { it.rows.isNotEmpty() }
            // 後ろで届いたもの
            val second = add(2, 200)
            clock = 250

            model.refresh()
            val after = model.await { it.message != null && it.rows.size > 1 }

            assertEquals(listOf(third, second, first), after.ids())
            assertEquals("新しい記事が2件届きました", after.message)
        }

    @Test
    fun refreshWithNothingNewKeepsRows() =
        runBlocking {
            add(1, 1)
            val model = model()
            val before = model.await { it.rows.isNotEmpty() }

            model.refresh()

            val after = model.await { it.message != null }
            assertEquals("新しい記事はありませんでした", after.message)
            assertEquals(before.rows, after.rows)
        }

    @Test
    fun refreshOfflineKeepsPage() =
        runBlocking {
            add(1, 1)
            db.sourceDao().insert(Source(feedUrl = "https://example.com/f", title = "F", error = "network"))
            val model = model()
            val before = model.await { it.rows.isNotEmpty() }

            model.refresh()

            val after = model.await { it.message != null }
            assertEquals("つながりませんでした", after.message)
            assertEquals(before.rows, after.rows)
            assertEquals(true, after.offline)
        }

    @Test
    fun refreshClosesBeforeCleanup() =
        runBlocking {
            add(1, 1)
            val model =
                model {
                    it()
                    awaitCancellation()
                }
            model.await { it.rows.isNotEmpty() }

            model.refresh()

            assertEquals(false, model.await { it.message != null }.refreshing)
        }

    private var refreshes = 0

    private fun showList(list: LazyListState = LazyListState()) =
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                PullRefresh(false, { refreshes++ }) { row ->
                    LazyColumn(Modifier.fillMaxSize().testTag("list"), list) {
                        item { row() }
                        items(100) { BasicText("行$it", Modifier.height(48.dp)) }
                    }
                }
            }
        }

    private fun pull(distance: Int) {
        compose.onNodeWithTag("list").performTouchInput {
            down(Offset(centerX, 100.dp.toPx()))
            repeat(10) { moveBy(Offset(0f, distance.dp.toPx() / 10)) }
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun pullPastThresholdRefreshes() {
        showList()

        pull(160)

        assertEquals(1, refreshes)
    }

    @Test
    fun shortPullDoesNothing() {
        showList()

        pull(100)

        assertEquals(0, refreshes)
    }

    @Test
    fun pullOnlyAtTop() {
        showList()
        compose.onNodeWithTag("list").performScrollToIndex(50)

        pull(300)

        assertEquals(0, refreshes)
    }

    @Test
    fun refreshingRowText() {
        compose.setContent {
            CorantoTheme(ThemeName.Light) { PullRefresh(true, {}) { row -> row() } }
        }

        compose.onNodeWithText("新しい記事を取りに行っています").assertIsDisplayed()
    }

    private fun homeState(vararg ids: Long) =
        HomeState(
            rows = feedLayout(ids.map { FeedItem(it, false) }),
            cards =
                ids.toList().associateWith {
                    ArticleCard(it, "test:$it", "題$it", "", null, null, null, 0, 0, null, null, null, 1)
                },
        )

    @Test
    fun titleActionRefreshes() {
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                HomeScreen(homeState(1), {}, {}, swipes = null, onRefresh = { refreshes++ })
            }
        }
        val action =
            compose
                .onNodeWithText("Coranto")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single()
        assertEquals("新しい記事を取りに行く", action.label)

        compose.runOnIdle { action.action() }

        assertEquals(1, refreshes)
    }

    private val old = LongArray(30) { it + 1L }
    private var shown by mutableStateOf(homeState(*old))

    private fun showHome() =
        compose.setContent {
            CorantoTheme(ThemeName.Light) { HomeScreen(shown, {}, {}, swipes = null) }
        }

    private fun arrive() {
        compose.runOnIdle { shown = homeState(*LongArray(200) { 100L + it }, *old) }
        compose.waitForIdle()
    }

    @Test
    fun arrivedAtTopAreShown() {
        showHome()
        // 題字が少し隠れたところ
        compose.onNodeWithText("Coranto").performTouchInput { swipeUp(centerY, centerY - 60.dp.toPx()) }

        arrive()

        compose.onNodeWithText("Coranto").assertIsDisplayed()
        compose.onNodeWithText("題100").assertIsDisplayed()
    }

    @Test
    fun readingPlaceStaysWhenArticlesArrive() {
        showHome()
        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("題1"))).performScrollToIndex(15)
        val before = compose.onNodeWithText("題14").fetchSemanticsNode().positionInRoot

        arrive()

        assertEquals(before, compose.onNodeWithText("題14").fetchSemanticsNode().positionInRoot)
    }
}
