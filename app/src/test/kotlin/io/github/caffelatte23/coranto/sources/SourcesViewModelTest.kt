package io.github.caffelatte23.coranto.sources

import androidx.room.Room
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleSource
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.page.PageLoader
import io.github.caffelatte23.coranto.data.sync.SyncRunner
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
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val FEED =
    """<?xml version="1.0"?><rss version="2.0"><channel><title>t</title>
    <item><guid>1</guid><title>記事</title><link>https://example.com/a</link></item></channel></rss>"""

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SourcesViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val requested = Collections.synchronizedList(mutableListOf<String>())
    private val started = CountDownLatch(1)
    private val release = CountDownLatch(1)

    private val http =
        OkHttpClient
            .Builder()
            .addInterceptor {
                requested += it.request().url.toString()
                started.countDown()
                release.await(30, TimeUnit.SECONDS)
                Response
                    .Builder()
                    .request(it.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(FEED.toResponseBody())
                    .build()
            }.build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sync =
        SyncRunner(
            db,
            FeedClient(
                http,
            ),
            FeedParser(),
            System::currentTimeMillis,
            PageLoader(http, db.articleDao(), System::currentTimeMillis) {
                false
            },
        )

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() {
        release.countDown()
        models.close(db, scope)
    }

    private val models = TestViewModels()

    private fun model() = models.track(SourcesViewModel(db, sync, scope))

    private suspend fun source(
        name: String,
        error: String? = null,
    ) = db.sourceDao().insert(Source(feedUrl = "https://example.com/$name", title = name, error = error))

    private suspend fun SourcesViewModel.await(condition: (List<SourceRow>) -> Boolean) =
        withTimeout(30_000) { state.filterNotNull().first(condition) }

    @Test
    fun retryFetchesOnlyThatSource() =
        runBlocking {
            val failed = source("a", error = "network")
            source("b", error = "network")
            val model = model()

            model.retry(failed)
            model.await { rows -> rows.first().fetching }
            model.retry(failed)
            release.countDown()
            val rows = model.await { rows -> rows.first().let { !it.fetching && it.source.error == null } }

            assertEquals(listOf("https://example.com/a"), requested)
            assertEquals("network", rows.last().source.error)
        }

    private suspend fun article(
        key: String,
        sourceId: Long,
        savedAt: Long? = null,
    ): Long {
        val id =
            db.articleDao().insert(
                Article(urlKey = key, url = key, title = key, publishedAt = 0, fetchedAt = 0, savedAt = savedAt),
            )
        db.articleSourceDao().insert(ArticleSource(id, sourceId, key))
        return id
    }

    @Test
    fun removeKeepsSavedArticles() =
        runBlocking {
            val removed = source("a")
            val saved = article("saved", removed, savedAt = 1)
            val plain = article("plain", removed)
            val other = article("other", source("b"))
            val model = model()

            model.remove(removed)
            model.await { it.size == 1 }

            assertEquals(
                "saved",
                db
                    .articleDao()
                    .byId(saved)
                    .first()
                    ?.title,
            )
            assertNull(db.articleDao().byId(plain).first())
            assertEquals(
                "other",
                db
                    .articleDao()
                    .byId(other)
                    .first()
                    ?.title,
            )
        }

    @Test
    fun removingWhileFetchingLeavesNothing() =
        runBlocking {
            val id = source("a")
            val model = model()
            model.retry(id)
            assertTrue(started.await(30, TimeUnit.SECONDS))

            model.remove(id)
            model.await { it.isEmpty() }
            release.countDown()
            // 取得は1つずつなので、次の取得が終われば前の取得も終わっている
            sync.runOne(id)

            assertTrue(
                db
                    .articleDao()
                    .cards(null, null, 10)
                    .first()
                    .isEmpty(),
            )
            assertTrue(db.sourceDao().list().isEmpty())
        }

    @Test
    fun setNotifyChangesOnlyNotify() =
        runBlocking {
            val id = source("a", error = "gone")
            val model = model()

            model.setNotify(id, true)
            val rows = model.await { it.single().source.notify }

            assertEquals("gone", rows.single().source.error)
        }
}
