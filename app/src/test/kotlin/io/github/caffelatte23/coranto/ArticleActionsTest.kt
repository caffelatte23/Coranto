package io.github.caffelatte23.coranto

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.page.PageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ArticleActionsTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val actions =
        ArticleActions(articles, PageLoader(okhttp3.OkHttpClient(), articles, { 0L }) { false }, scope) { NOW }

    @Test fun savingLoadsPage() =
        runBlocking {
            val release = java.util.concurrent.CountDownLatch(1)
            val client =
                okhttp3.OkHttpClient
                    .Builder()
                    .addInterceptor {
                        check(release.await(5, java.util.concurrent.TimeUnit.SECONDS))
                        throw java.io.IOException()
                    }.build()
            val pages = PageLoader(client, articles, { NOW }) { true }
            val id = add()
            val undo = ArticleActions(articles, pages, scope) { NOW }.save(id, true)
            undo.run()
            assertNull(articles.byId(id).first()!!.pageCheckedAt)
            release.countDown()
            kotlinx.coroutines.withTimeout(5000) { articles.byId(id).first { it?.pageCheckedAt == NOW } }
            assertNull(marks(id).second)
        }

    @After
    fun close() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        db.close()
    }

    private suspend fun add(
        readAt: Long? = null,
        savedAt: Long? = null,
    ) = articles.insert(
        Article(
            urlKey = "1",
            url = "https://example.com/1",
            title = "記事",
            publishedAt = 0,
            fetchedAt = 0,
            readAt = readAt,
            savedAt = savedAt,
        ),
    )

    private suspend fun marks(id: Long) = articles.byId(id).first()!!.let { it.readAt to it.savedAt }

    @Test
    fun undoRestoresExactTimes() =
        runBlocking {
            val id = add(readAt = 11, savedAt = 22)

            val undo = actions.save(id, false)
            assertEquals(11L to null, marks(id))
            undo.run()

            assertEquals(11L to 22L, marks(id))
        }

    @Test
    fun savingReadArticleMakesItTodoAgain() =
        runBlocking {
            val id = add(readAt = 11, savedAt = 22)

            val undo = actions.save(id, true)
            assertNull(marks(id).first)
            undo.run()

            assertEquals(11L to 22L, marks(id))
        }

    @Test
    fun readAndFinish() =
        runBlocking {
            val id = add(savedAt = 22)

            actions.finish(id)
            assertEquals(NOW to 22L, marks(id))
            actions.read(id, false)
            assertNull(marks(id).first)
            actions.read(id, true)

            assertNotNull(marks(id).first)
        }
}

private const val NOW = 1_000L
