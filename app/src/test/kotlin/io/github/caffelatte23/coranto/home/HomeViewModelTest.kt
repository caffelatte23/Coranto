package io.github.caffelatte23.coranto.home

import androidx.room.Room
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.core.FeedRow
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleSource
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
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
        image: String? = null,
    ) = articles.insert(
        Article(
            urlKey = "$key",
            url = "https://example.com/$key",
            title = "記事$key",
            topic = topic?.name,
            imageUrl = image,
            publishedAt = key.toLong(),
            fetchedAt = key.toLong(),
        ),
    )

    private suspend fun HomeViewModel.await(condition: (HomeState) -> Boolean) =
        withTimeout(30_000) { state.first(condition) }

    private fun HomeState.ids() = rows.map { it.item.id }

    private fun model() =
        models.track(HomeViewModel(articles, settings, HomeRefresh(db.sourceDao(), { it() }, { _, _ -> "" })))

    private suspend fun source(name: String) =
        db.sourceDao().insert(Source(feedUrl = "https://example.com/$name", title = name))

    @Test
    fun layoutStaysWhileArticlesArrive() =
        runBlocking {
            val first = add(1, image = "https://example.com/image")
            val model = model()
            val before = model.await { it.rows.isNotEmpty() }

            add(2)
            articles.setRead(first, 10)
            val after = model.await { it.cards[first]?.readAt != null }

            assertEquals(before.rows, after.rows)
            assertEquals(true, after.rows.single() is FeedRow.Card)
        }

    @Test
    fun lateImageShowsInLine() =
        runBlocking {
            val first = add(1)
            val model = model()
            model.await { it.rows.isNotEmpty() }

            articles.setPage(first, "https://example.com/image", 2, 9)
            val after = model.await { it.cards[first]?.imageUrl != null }

            assertEquals(true, after.rows.single() is FeedRow.Line)
        }

    @Test
    fun emptyHomeFillsOnArrival() =
        runBlocking {
            val model = model()
            model.await { it.loaded }

            val id = add(1)

            assertEquals(listOf(id), model.await { it.rows.isNotEmpty() }.ids())
        }

    /** はじめにの直後の組み直しは1回だけで、そのあとに届いた記事では動かない */
    @Test
    fun rebuildsOnceAfterOnboarding() =
        runBlocking {
            val first = add(1)
            val model = model()
            model.await { it.rows.isNotEmpty() }
            val second = add(2)

            model.rebuild()
            assertEquals(listOf(second, first), model.await { it.ids().size == 2 }.ids())

            add(3)
            articles.setRead(first, 10)
            assertEquals(listOf(second, first), model.await { it.cards[first]?.readAt != null }.ids())
        }

    @Test
    fun rebuildsAfterThirtyMinutes() =
        runBlocking {
            val first = add(1)
            val model = model()
            model.await { it.rows.isNotEmpty() }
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
    fun returningAfterLongReadKeepsLayout() =
        runBlocking {
            val first = add(1)
            val model = model()
            model.await { it.rows.isNotEmpty() }
            val second = add(2)

            model.browsing = true
            model.onStop(0)
            model.onStart(31 * MINUTE)
            articles.setRead(first, 10)
            assertEquals(listOf(first), model.await { it.cards[first]?.readAt != null }.ids())

            // 次に開かずに離れた回は、組み直す
            model.onStop(31 * MINUTE)
            model.onStart(62 * MINUTE)
            assertEquals(listOf(second, first), model.await { it.ids().size == 2 }.ids())
        }

    @Test
    fun deletedArticleIsDroppedFromThePage() =
        runBlocking {
            add(1)
            val kept = add(2)
            val model = model()
            model.await { it.ids().size == 2 }
            add(3)

            articles.deleteOld(2)

            // 残りは組み直さないので、あとから届いた記事は入らない
            assertEquals(listOf(kept), model.await { it.ids().size == 1 }.ids())
        }

    @Test
    fun filterByTopic() =
        runBlocking {
            settings.value = Settings(topics = listOf(Topic.Web, Topic.Android))
            val web = add(1, Topic.Web)
            add(2)
            val model = model()
            assertEquals(listOf(Topic.Web, Topic.Android), model.await { it.rows.isNotEmpty() }.topics)

            model.show(HomeFilter.ByTopic(Topic.Web))
            assertEquals(listOf(web), model.await { it.filter == HomeFilter.ByTopic(Topic.Web) }.ids())

            // 選んでいた分野が設定から消えたら、すべてに戻る
            settings.value = Settings()
            assertEquals(HomeFilter.All, model.await { it.topics.isEmpty() }.filter)
        }

    @Test
    fun filterBySource() =
        runBlocking {
            val zenn = source("Zenn")
            val mine = add(1)
            add(2)
            db.articleSourceDao().insert(ArticleSource(mine, zenn, "1"))
            val model = model()
            model.await { it.ids().size == 2 }
            val filter = HomeFilter.BySource(zenn, "Zenn")

            model.show(filter)

            assertEquals(listOf(mine), model.await { it.filter == filter }.ids())
        }

    @Test
    fun removedSourceClearsFilter() =
        runBlocking {
            val zenn = source("Zenn")
            val mine = add(1)
            db.articleSourceDao().insert(ArticleSource(mine, zenn, "1"))
            val model = model()
            model.show(HomeFilter.BySource(zenn, "Zenn"))
            model.await { it.filter is HomeFilter.BySource }

            db.sourceDao().delete(zenn)

            model.await { it.filter == HomeFilter.All }
            Unit
        }
}
