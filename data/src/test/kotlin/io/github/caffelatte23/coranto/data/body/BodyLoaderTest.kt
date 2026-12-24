package io.github.caffelatte23.coranto.data.body

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BodyLoaderTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val server = MockWebServer().apply { start() }
    private val loader = BodyLoader(OkHttpClient(), articles)

    @After fun close() {
        server.close()
        db.close()
    }

    private suspend fun insert(
        body: String? = null,
        url: String = server.url("/post").toString(),
    ) = articles.insert(Article(urlKey = url, url = url, title = "記事", body = body, publishedAt = 1, fetchedAt = 1))

    @Test fun ensureStoresBodyAndMinutes() =
        runBlocking {
            val text = "新聞を読みました。".repeat(60)
            server.enqueue(MockResponse.Builder().body("<article><p>$text</p></article>").build())
            val id = insert()
            assertTrue(loader.ensure(id))
            val article = checkNotNull(articles.byId(id).first())
            assertEquals(text, plainText(checkNotNull(article.body)))
            assertEquals(2, article.minutes)
        }

    @Test fun decodesShiftJisFromMetaOnly() =
        runBlocking {
            val text = "新聞を読みました。".repeat(30)
            val page = """<meta charset="Shift_JIS"><article><p>$text</p></article>"""
            val bytes = Buffer().writeString(page, charset("Shift_JIS"))
            server.enqueue(MockResponse.Builder().body(bytes).build())
            val id = insert()
            assertTrue(loader.ensure(id))
            assertEquals(text, plainText(checkNotNull(articles.byId(id).first()?.body)))
        }

    @Test fun ensureSkipsWhenPresent() =
        runBlocking {
            assertTrue(loader.ensure(insert("保存済み")))
            assertEquals(0, server.requestCount)
        }

    @Test fun ensureReturnsFalseOn404() =
        runBlocking {
            server.enqueue(MockResponse.Builder().code(404).build())
            assertFalse(loader.ensure(insert()))
        }

    @Test fun ensureReturnsFalseWhenOffline() =
        runBlocking {
            val id = insert()
            server.close()
            assertFalse(loader.ensure(id))
        }

    @Test fun rejectsNonHttp() =
        runBlocking {
            assertFalse(loader.ensure(insert(url = "file:///private")))
            assertEquals(0, server.requestCount)
        }

    @Test fun rejectsLargeChunkedResponse() =
        runBlocking {
            val page = "<p>" + "x".repeat(5 * 1024 * 1024) + "</p>"
            server.enqueue(MockResponse.Builder().chunkedBody(page, 8192).build())
            assertFalse(loader.ensure(insert()))
        }

    @Test(expected = CancellationException::class)
    fun propagatesCancellation() =
        runBlocking {
            val client = OkHttpClient.Builder().addInterceptor { throw CancellationException() }.build()
            BodyLoader(client, articles).ensure(insert())
            Unit
        }
}
