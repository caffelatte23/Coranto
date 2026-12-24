package io.github.caffelatte23.coranto.home

import androidx.room.Room
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.core.Block
import io.github.caffelatte23.coranto.core.Item
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.core.items
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Digest
import io.github.caffelatte23.coranto.reader.DIGEST
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

private const val MINUTE = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val settings = MutableStateFlow(Settings())
    private val models = TestViewModels()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() {
        models.close(db)
    }

    private suspend fun add(
        key: Int,
        topic: Topic? = null,
    ) = articles.insert(
        Article(
            urlKey = "$key",
            url = "https://example.com/$key",
            title = "記事$key",
            topic = topic?.name,
            publishedAt = key.toLong(),
            fetchedAt = key.toLong(),
        ),
    )

    private suspend fun HomeViewModel.await(condition: (HomeState) -> Boolean) =
        withTimeout(30_000) { state.first(condition) }

    private fun HomeState.ids() = blocks.flatMap { it.items }.map { it.id }

    @Test
    fun pageDoesNotMoveWhenArticlesArrive() =
        runBlocking {
            val first = add(1)
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )
            val before = model.await { it.blocks.isNotEmpty() }

            add(2)
            articles.setRead(first, 10)
            val after = model.await { it.cards[first]?.readAt != null }

            assertEquals(before.blocks, after.blocks)
        }

    @Test
    fun emptyPageFillsWhenTheFirstArticlesArrive() =
        runBlocking {
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )
            model.await { it.tabs.isNotEmpty() }

            val id = add(1)

            assertEquals(listOf(id), model.await { it.blocks.isNotEmpty() }.ids())
        }

    @Test
    fun rebuildsAfter30Minutes() =
        runBlocking {
            val first = add(1)
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )
            model.await { it.blocks.isNotEmpty() }
            val second = add(2)

            model.onStop(0)
            model.onStart(29 * MINUTE)
            articles.setRead(first, 10)
            assertEquals(listOf(first), model.await { it.cards[first]?.readAt != null }.ids())

            model.onStop(30 * MINUTE)
            model.onStart(60 * MINUTE)
            assertEquals(listOf(second, first), model.await { it.ids().size == 2 }.ids())
        }

    @Test
    fun deletedArticleIsDroppedFromThePage() =
        runBlocking {
            add(1)
            val kept = add(2)
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )
            model.await { it.ids().size == 2 }

            articles.deleteOld(2)

            assertEquals(listOf(kept), model.await { it.ids().size == 1 }.ids())
        }

    @Test
    fun tabsFollowSettings() =
        runBlocking {
            settings.value = Settings(topics = listOf(Topic.Web, Topic.Android))
            val web = add(1, Topic.Web)
            val other = add(2)
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )

            val top = model.await { it.blocks.isNotEmpty() }
            assertEquals(
                listOf(HomeTab.Top, HomeTab.Fresh, HomeTab.ByTopic(Topic.Web), HomeTab.ByTopic(Topic.Android)),
                top.tabs,
            )

            model.select(HomeTab.ByTopic(Topic.Web))
            assertEquals(listOf(web), model.await { it.tab == HomeTab.ByTopic(Topic.Web) }.ids())
            model.select(HomeTab.Fresh)
            assertEquals(listOf(other, web), model.await { it.tab == HomeTab.Fresh }.ids())

            model.select(HomeTab.ByTopic(Topic.Android))
            model.await { it.tab == HomeTab.ByTopic(Topic.Android) }
            settings.value = Settings()
            assertEquals(HomeTab.Top, model.await { it.tabs.size == 2 }.tab)
        }

    @Test
    fun doesNotRebuildWhileReading() =
        runBlocking {
            val first = add(1)
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )
            model.await { it.blocks.isNotEmpty() }
            add(2)

            model.onStop(0)
            model.onStart(60 * MINUTE, reading = true)
            articles.setRead(first, 10)

            assertEquals(listOf(first), model.await { it.cards[first]?.readAt != null }.ids())
        }

    @Test
    fun shelfHidesArticlesOnPage() =
        runBlocking {
            // 紙面に出るのは新しい30件。古い記事は紙面の外になる
            val old = (1..6).map { add(it) }
            val shown = (7..36).map { add(it) }
            (old + shown.last()).forEachIndexed { index, id ->
                articles.setBody(id, "<p>本文</p>", 3)
                articles.setSaved(id, index.toLong())
            }
            val model =
                models.track(
                    HomeViewModel(
                        articles,
                        settings,
                        HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }),
                        db.digestDao(),
                    ),
                )

            val state = model.await { it.shelf.isNotEmpty() }

            // 保存が新しい順に5件まで
            assertEquals(old.reversed().take(5), state.shelf.map { it.id })
            old.forEach { articles.setSaved(it, null) }
            val after = model.await { it.shelf.isEmpty() }
            assertEquals(state.blocks, after.blocks)
        }

    private suspend fun digest(day: LocalDate = LocalDate.now()) =
        db.digestDao().insert(Digest("$day", "まとめの題", "前書き", "[]", 0))

    private fun model() =
        models.track(
            HomeViewModel(articles, settings, HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" }), db.digestDao()),
        )

    private fun List<Block>.hasDigest() = any { block -> block.items.any { it.digest } }

    @Test
    fun digestIsThirdFace() =
        runBlocking {
            settings.value = Settings(aiOn = true)
            (1..5).forEach { add(it) }
            digest(LocalDate.now().minusDays(1))
            digest()

            val state = model().await { it.blocks.isNotEmpty() }

            assertEquals(Item(DIGEST, "まとめの題", digest = true), state.blocks.flatMap { it.items }[2])
            assertEquals("${LocalDate.now()}", state.day)
        }

    @Test
    fun yesterdaysDigestIsNotShown() =
        runBlocking {
            settings.value = Settings(aiOn = true)
            add(1)
            digest(LocalDate.now().minusDays(1))

            assertEquals(false, model().await { it.blocks.isNotEmpty() }.blocks.hasDigest())
        }

    @Test
    fun digestNotInTopicTabs() =
        runBlocking {
            settings.value = Settings(aiOn = true, topics = listOf(Topic.Android))
            add(1, Topic.Android)
            digest()
            val model = model()
            model.await { it.blocks.hasDigest() }

            model.select(HomeTab.ByTopic(Topic.Android))
            assertEquals(false, model.await { it.tab != HomeTab.Top }.blocks.hasDigest())
            model.select(HomeTab.Fresh)
            assertEquals(false, model.await { it.tab == HomeTab.Fresh }.blocks.hasDigest())
        }

    @Test
    fun aiOffHidesDigest() =
        runBlocking {
            settings.value = Settings(aiOn = true)
            val id = add(1)
            digest()
            val model = model()
            model.await { it.blocks.hasDigest() }

            settings.value = Settings(aiOn = false)

            assertEquals(listOf(id), model.await { !it.blocks.hasDigest() }.ids())
        }

    @Test
    fun digestMadeAfterPageIsShownOnRefresh() =
        runBlocking {
            settings.value = Settings(aiOn = true)
            add(1)
            val model = model()
            val before = model.await { it.blocks.isNotEmpty() }

            digest()
            articles.setRead(1, 10)
            assertEquals(false, model.await { it.cards[1]?.readAt != null }.arrived.hasDigest())
            model.refresh()

            val after = model.await { it.arrived.hasDigest() }
            assertEquals(before.blocks, after.blocks)
        }
}
