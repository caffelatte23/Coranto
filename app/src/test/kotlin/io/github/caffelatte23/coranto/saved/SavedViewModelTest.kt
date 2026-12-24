package io.github.caffelatte23.coranto.saved

import androidx.room.Room
import io.github.caffelatte23.coranto.ArticleActions
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.data.body.BodyLoader
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SavedViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val actions = ArticleActions(articles, BodyLoader(OkHttpClient(), articles), scope) { 1L }
    private val models = TestViewModels()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() {
        models.close(db, scope)
    }

    private suspend fun add(
        key: Int,
        minutes: Int?,
        readAt: Long? = null,
        savedAt: Long? = key.toLong(),
    ) = articles.insert(
        Article(
            urlKey = "$key",
            url = "test:$key",
            title = "記事$key",
            minutes = minutes,
            publishedAt = 0,
            fetchedAt = 0,
            readAt = readAt,
            savedAt = savedAt,
        ),
    )

    private suspend fun SavedViewModel.await(condition: (SavedState) -> Boolean) =
        withTimeout(30_000) { state.filterNotNull().first(condition) }

    private fun List<ArticleCard>.ids() = map { it.id }

    @Test
    fun splitsByMinutesAndRead() =
        runBlocking {
            val five = add(1, 5)
            val six = add(2, 6)
            val unknown = add(3, null)
            val done = add(4, 3, readAt = 9)
            add(5, 3, savedAt = null)

            val state = models.track(SavedViewModel(articles, actions)).await { true }

            assertEquals(listOf(five), state.quick.ids())
            assertEquals(listOf(unknown, six), state.long.ids())
            assertEquals(listOf(done), state.done.ids())
        }

    @Test
    fun removingKeepsReadTime() =
        runBlocking {
            val id = add(1, 3, readAt = 9)
            val model = models.track(SavedViewModel(articles, actions))
            model.await { it.done.isNotEmpty() }

            model.remove(id)
            model.await { it.done.isEmpty() }

            val article = articles.byId(id).first()!!
            assertEquals(9L to null, article.readAt to article.savedAt)
        }
}
