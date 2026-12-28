package io.github.caffelatte23.coranto.data.page

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class PageLoaderTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val server = MockWebServer().apply { start() }
    private val http = OkHttpClient()
    private var allowed = true
    private val pages = PageLoader(http, articles, { 42L }) { allowed }
    private val image = "https://example.org/img"
    private val meta = "<meta property='og:image' content='$image'>"

    @After fun close() {
        server.close()
        db.close()
    }

    private suspend fun add(
        key: String = "a",
        feed: String? = null,
    ) = articles.insert(
        Article(
            urlKey = key,
            url = server.url("/$key").toString(),
            title = key,
            publishedAt = 0,
            fetchedAt = 0,
            imageUrl = feed,
        ),
    )

    private suspend fun article(id: Long) = articles.byId(id).first()!!

    private fun html(body: String = meta) = MockResponse.Builder().addHeader("Content-Type", "text/html").body(body)

    @Test fun fillsImageAndMinutes() =
        runBlocking {
            val id = add()
            server.enqueue(html(meta + "a".repeat(501)).build())
            pages.loadPending()
            assertEquals(image, article(id).imageUrl)
            assertEquals(2, article(id).minutes)
        }

    @Test fun feedImageIsKept() =
        runBlocking {
            val id = add(feed = "https://example.org/feed")
            server.enqueue(html().build())
            pages.load(id)
            assertEquals("https://example.org/feed", article(id).imageUrl)
        }

    @Test fun checksEachArticleOnce() =
        runBlocking {
            val client = http.newBuilder().readTimeout(500, TimeUnit.MILLISECONDS).build()
            val loader = PageLoader(client, articles, { 42L }) { true }
            listOf(html(), html().code(404), MockResponse.Builder(), html().headersDelay(2, TimeUnit.SECONDS))
                .forEachIndexed { i, response ->
                    val id = add("$i")
                    server.enqueue(response.build())
                    loader.load(id)
                    assertEquals(42L, article(id).pageCheckedAt)
                    loader.load(id)
                }
            assertEquals(4, server.requestCount)
        }

    @Test fun readsFirstMegabyteOnly() =
        runBlocking {
            listOf(meta + " ".repeat(2097152), " ".repeat(1048576) + meta).forEachIndexed { i, body ->
                val compressed = Buffer()
                GzipSink(compressed).buffer().use { it.writeUtf8(body) }
                server.enqueue(html().addHeader("Content-Encoding", "gzip").body(compressed).build())
                val id = add("$i")
                pages.load(id)
                assertEquals(if (i == 0) image else null, article(id).imageUrl)
            }
        }

    @Test fun brokenResponsesDoNotStopBatch() =
        runBlocking {
            val cut = html().setHeader("Content-Length", Long.MAX_VALUE).addHeader("Connection", "close")
            server.enqueue(cut.build())
            server.enqueue(html(meta + "<article><").setHeader("Content-Type", "text/html; charset=unknown").build())
            val ids = listOf(add("a"), add("b"))
            pages.loadPending()
            val rows = ids.map { article(it) }
            assertEquals(listOf(42L, 42L), rows.map { it.pageCheckedAt })
            assertEquals(listOf(image), rows.mapNotNull { it.imageUrl })
        }

    @Test fun nonHtmlIsNotRead() =
        runBlocking {
            val id = add()
            server.enqueue(
                MockResponse
                    .Builder()
                    .addHeader("Content-Type", "text/plain")
                    .body(meta)
                    .build(),
            )
            pages.load(id)
            assertNull(article(id).imageUrl)
        }

    @Test fun charsetFromHeaderOrMeta() =
        runBlocking {
            listOf("EUC-JP", "Shift_JIS").forEachIndexed { i, encoding ->
                val type = if (i == 0) "text/html; charset=$encoding" else "text/html"
                val head = if (i == 0) "" else "<meta charset='$encoding'>"
                val body = Buffer().write((head + "あ".repeat(400)).toByteArray(charset(encoding)))
                server.enqueue(
                    MockResponse
                        .Builder()
                        .addHeader("Content-Type", type)
                        .body(body)
                        .build(),
                )
                val id = add("$i")
                pages.load(id)
                assertEquals(1, article(id).minutes)
            }
        }

    @Test fun atMostFourAtOnce() =
        runBlocking {
            val active = AtomicInteger()
            val peak = AtomicInteger()
            val client =
                http
                    .newBuilder()
                    .addInterceptor {
                        peak.accumulateAndGet(active.incrementAndGet(), ::maxOf)
                        try {
                            it.proceed(it.request())
                        } finally {
                            active.decrementAndGet()
                        }
                    }.build()
            repeat(8) {
                add("$it")
                server.enqueue(html().headersDelay(250, TimeUnit.MILLISECONDS).build())
            }
            val loader = PageLoader(client, articles, { 42L }) { true }
            val batch = async { loader.loadPending() }
            loader.loadPending()
            batch.await()
            assertEquals(4, peak.get())
            assertEquals(8, server.requestCount)
        }

    @Test fun atMostTwentyPerRun() =
        runBlocking {
            repeat(21) {
                add("$it")
                server.enqueue(html().build())
            }
            pages.loadPending()
            assertEquals(20, server.requestCount)
        }

    @Test fun notAllowedLeavesUnchecked() =
        runBlocking {
            val id = add()
            allowed = false
            pages.loadPending()
            pages.load(id)
            assertEquals(0, server.requestCount)
            assertNull(article(id).pageCheckedAt)
        }

    @Test fun cancelLeavesUnchecked() =
        runBlocking {
            val id = add()
            server.enqueue(html().headersDelay(1, TimeUnit.SECONDS).build())
            val job = async(Dispatchers.Default) { pages.load(id) }
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            job.cancelAndJoin()
            assertNull(article(id).pageCheckedAt)
        }

    @Test fun articleDeletedWhileLoading() =
        runBlocking {
            val id = add()
            server.enqueue(html().headersDelay(1, TimeUnit.SECONDS).build())
            val job = async(Dispatchers.Default) { pages.load(id) }
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            articles.deleteOld(1)
            job.await()
            assertNull(articles.byId(id).first())
        }
}
