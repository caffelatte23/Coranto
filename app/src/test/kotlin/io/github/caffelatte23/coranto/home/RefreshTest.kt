package io.github.caffelatte23.coranto.home

import androidx.room.Room
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.core.items
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RefreshTest {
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
                db.digestDao(),
            ),
        )

    private suspend fun HomeViewModel.await(condition: (HomeState) -> Boolean) =
        withTimeout(30_000) { state.first(condition) }

    private fun List<io.github.caffelatte23.coranto.core.Block>.ids() = flatMap { it.items }.map { it.id }

    @Test
    fun refreshPutsNewArticlesOnTop() =
        runBlocking {
            add(1, 1)
            var third = 0L
            val model =
                model {
                    third = add(3, 300)
                    it()
                }
            val before = model.await { it.blocks.isNotEmpty() }
            // 後ろで届いたもの
            val second = add(2, 200)
            clock = 250

            model.refresh()
            val after = model.await { it.message != null && it.arrived.isNotEmpty() }

            assertEquals(listOf(third, second), after.arrived.ids())
            assertEquals(before.blocks, after.blocks)
            assertEquals("2件届きました", after.message)
        }

    @Test
    fun refreshWithoutNews() =
        runBlocking {
            add(1, 1)
            val model = model()
            model.await { it.blocks.isNotEmpty() }

            model.refresh()

            val after = model.await { it.message != null }
            assertEquals(app.getString(R.string.refresh_none), after.message)
            assertEquals(emptyList<Long>(), after.arrived.ids())
        }

    @Test
    fun refreshOfflineKeepsPage() =
        runBlocking {
            add(1, 1)
            db.sourceDao().insert(Source(feedUrl = "https://example.com/f", title = "F", error = "network"))
            val model = model()
            val before = model.await { it.blocks.isNotEmpty() }

            model.refresh()

            val after = model.await { it.message != null }
            assertEquals("つながりませんでした", after.message)
            assertEquals(before.blocks, after.blocks)
        }

    @Test
    fun refreshClosesBeforeDigest() =
        runBlocking {
            add(1, 1)
            val model =
                model {
                    it()
                    awaitCancellation()
                }
            model.await { it.blocks.isNotEmpty() }

            model.refresh()

            assertEquals(false, model.await { it.message != null }.refreshing)
        }

    @Test
    fun rebuildClearsArrived() =
        runBlocking {
            add(1, 1)
            val model = model()
            model.await { it.blocks.isNotEmpty() }
            val second = add(2, 200)
            model.refresh()
            model.await { it.arrived.isNotEmpty() }

            model.rebuild()

            val after = model.await { second in it.blocks.ids() }
            assertEquals(emptyList<Long>(), after.arrived.ids())
        }
}
