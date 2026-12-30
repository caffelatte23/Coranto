package io.github.caffelatte23.coranto.search

import androidx.room.Room
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.search.ArticleSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val models = TestViewModels()
    private val newest = listOf("apple new", "apple old")

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        add("apple old", 1)
        add("apple new", 2)
        add("banana", 3)
    }

    @After
    fun close() = models.close(db)

    private fun add(
        title: String,
        at: Long,
    ) = runBlocking {
        articles.insert(
            Article(urlKey = title, url = "https://e/$at", title = title, publishedAt = at, fetchedAt = at),
        )
    }

    private fun model() = models.track(SearchViewModel(ArticleSearch(articles), articles))

    private fun SearchViewModel.await(condition: (SearchState) -> Boolean) =
        runBlocking { withTimeout(30_000) { state.first(condition) } }

    private fun SearchState.titles() = cards.map { it.title }

    @Test
    fun showsMatchesNewestFirst() {
        val model = model()
        model.search(" apple ")

        val state = model.await { it.cards.size == 2 }
        assertEquals("apple", state.query)
        assertEquals(newest, state.titles())

        model.search("  ")
        assertEquals("apple", model.state.value.query)
        model.clear()
        model.await { it.query.isEmpty() && it.cards.isEmpty() }
    }

    @Test
    fun laterQueryWins() {
        val model = model()
        model.search("apple")
        model.search("banana")

        assertEquals(listOf("banana"), model.await { !it.searching && it.cards.isNotEmpty() }.titles())
    }

    @Test
    fun changesInTheDatabaseShow() {
        val model = model()
        model.search("apple")
        val ids = model.await { it.cards.size == 2 }.cards.map { it.id }

        runBlocking {
            db.openHelper.writableDatabase.execSQL("DELETE FROM article WHERE id = ${ids[1]}")
            db.invalidationTracker.refreshAsync()
            articles.setSaved(ids[0], 5)
        }

        model.await { it.cards.size == 1 && it.cards[0].savedAt == 5L }
    }

    @Test
    fun restoresResultsAfterProcessDeath() {
        val first = model()
        first.search("apple")
        first.await { it.cards.size == 2 }
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(first.hits.value) }
        val saved = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).readObject() as SearchHits

        val model = model()
        model.restore(saved)

        assertEquals(newest, model.await { it.cards.size == 2 }.titles())
        // 回転では同じ ViewModel が残るので、控えで上書きしない
        model.restore(SearchHits("banana"))
        assertEquals("apple", model.state.value.query)
    }
}
