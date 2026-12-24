package io.github.caffelatte23.coranto.data.feed

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Call
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class FeedClientTest {
    private val server = MockWebServer().apply { start() }
    private val http = OkHttpClient()
    private val client = FeedClient(http)
    private val url = server.url("/feed").toString()

    @After fun close() = server.close()

    @Test fun conditionalRequest() =
        runBlocking {
            server.enqueue(MockResponse.Builder().code(304).build())
            assertEquals(FetchResult.NotModified(null), client.fetch(url, "tag", "date"))
            val headers = server.takeRequest().headers
            assertEquals("tag", headers["If-None-Match"])
            assertEquals("date", headers["If-Modified-Since"])
        }

    @Test fun onlyPermanentRedirectsChangeUrl() =
        runBlocking {
            for (codes in listOf(listOf(301), listOf(302), listOf(301, 302), listOf(301, 308))) {
                codes.forEachIndexed { i, code ->
                    server.enqueue(
                        MockResponse
                            .Builder()
                            .code(code)
                            .addHeader("Location", "/next$i")
                            .build(),
                    )
                }
                server.enqueue(
                    MockResponse
                        .Builder()
                        .body("feed")
                        .addHeader("Content-Type", "text/xml")
                        .build(),
                )
                val ok = client.fetch(url, null, null) as FetchResult.Ok
                assertEquals("feed", ok.bytes.decodeToString())
                assertEquals("text/xml", ok.contentType)
                assertEquals(server.url("/next${codes.lastIndex}").toString(), ok.url)
                if (302 in codes) assertNull(ok.movedTo) else assertEquals(ok.url, ok.movedTo)
            }
        }

    @Test fun errors() =
        runBlocking {
            for (code in listOf(404, 410, 500)) {
                server.enqueue(MockResponse.Builder().code(code).build())
                val error = if (code == 500) FetchError.Http else FetchError.Gone
                assertEquals(FetchResult.Failed(error), client.fetch(url, null, null))
            }
        }

    @Test fun oversizedChunkedFeed() =
        runBlocking {
            server.enqueue(MockResponse.Builder().chunkedBody("x".repeat(5 * 1024 * 1024 + 1), 8192).build())
            assertEquals(FetchResult.Failed(FetchError.Parse), client.fetch(url, null, null))
        }

    @Test fun timeoutAndDisconnect() =
        runBlocking {
            val short = FeedClient(http.newBuilder().readTimeout(100, TimeUnit.MILLISECONDS).build())
            server.enqueue(MockResponse.Builder().headersDelay(500, TimeUnit.MILLISECONDS).build())
            assertEquals(FetchResult.Failed(FetchError.Network), short.fetch(url, null, null))
            val cut = MockResponse.Builder().body("short").setHeader("Content-Length", 100)
            server.enqueue(cut.addHeader("Connection", "close").build())
            assertEquals(FetchResult.Failed(FetchError.Network), client.fetch(url, null, null))
        }

    @Test fun cancellationStopsCall() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .body("wait")
                    .bodyDelay(2, TimeUnit.SECONDS)
                    .build(),
            )
            val started = CompletableDeferred<Call>()
            val tracked =
                http
                    .newBuilder()
                    .addInterceptor {
                        started.complete(it.call())
                        it.proceed(it.request())
                    }.build()
            val job = launch(Dispatchers.Default) { FeedClient(tracked).fetch(url, null, null) }
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            job.cancelAndJoin()
            assertTrue(started.await().isCanceled())
        }
}
