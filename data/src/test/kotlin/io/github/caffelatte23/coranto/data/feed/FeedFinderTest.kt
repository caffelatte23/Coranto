package io.github.caffelatte23.coranto.data.feed

import io.github.caffelatte23.coranto.core.Topic
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedFinderTest {
    private val server = MockWebServer().apply { start() }
    private val finder = FeedFinder(FeedClient(OkHttpClient()), FeedParser())
    private val home = server.url("/").toString()
    private val rss = "<rss><channel><title>新聞</title></channel></rss>"

    @After fun close() = server.close()

    private fun page(body: String) = server.enqueue(MockResponse.Builder().body(body).build())

    @Test fun feedUrlIsUsedAsIs() =
        runBlocking {
            page(rss)
            assertEquals(listOf(FoundFeed(home, "新聞")), finder.find(home))
            assertEquals(1, server.requestCount)
        }

    @Test fun linkAlternateFindsAll() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(302)
                    .addHeader("Location", "/news/")
                    .build(),
            )
            page(
                """
                <html><head>
                  <link rel="alternate" type="application/rss+xml" href="rss" title="RSS">
                  <link rel="alternate" type="application/atom+xml" href="/atom" title="Atom">
                  <link rel="alternate" type="text/html" href="/en">
                  <link rel="alternate" type="application/rss+xml" href="javascript:alert(1)">
                </head></html>
                """.trimIndent(),
            )
            val expected = listOf(FoundFeed(home + "news/rss", "RSS"), FoundFeed(home + "atom", "Atom"))
            assertEquals(expected, finder.find(home))
            assertEquals(2, server.requestCount)
        }

    @Test fun missingTitleUsesFeedThenHost() =
        runBlocking {
            page(
                """
                <link rel="alternate" type="application/feed+json" href="/feed.json">
                <link rel="alternate" type="application/rss+xml" href="/feed.xml">
                """.trimIndent(),
            )
            page("""{"title":"題名","items":[]}""")
            page("<rss><channel></channel></rss>")
            assertEquals(listOf("題名", server.url("/").host), finder.find(home).map { it.title })
        }

    @Test fun limitsAlternateRequestsToFirstTenDistinctFeeds() =
        runBlocking {
            val links = listOf(1) + (1..11)
            page(links.joinToString("") { """<link rel="alternate" type="application/rss+xml" href="/$it">""" })
            repeat(11) { page(rss) }
            assertEquals((1..10).map { home + it }, finder.find(home).map { it.url })
            assertEquals(11, server.requestCount)
        }

    @Test fun triesCommonPaths() =
        runBlocking {
            page("<html></html>")
            repeat(3) { server.enqueue(MockResponse.Builder().code(404).build()) }
            page(rss)
            assertEquals(FoundFeed(home + "index.xml", "新聞"), finder.find(home).single())
            val expected = listOf("/", "/feed", "/rss", "/atom.xml", "/index.xml")
            assertEquals(expected, List(5) { server.takeRequest().url.encodedPath })
        }

    @Test fun addsHttpsWhenMissing() =
        runBlocking {
            val urls = mutableListOf<String>()
            val http =
                OkHttpClient
                    .Builder()
                    .addInterceptor {
                        urls.add(it.request().url.toString())
                        it.proceed(
                            it
                                .request()
                                .newBuilder()
                                .url(home)
                                .build(),
                        )
                    }.build()
            val search = FeedFinder(FeedClient(http), FeedParser())
            for (input in listOf("example.com", "example.com:8080", "localhost:8080/feed")) {
                page(rss)
                assertEquals("新聞", search.find(input).single().title)
            }
            assertEquals(
                listOf("https://example.com/", "https://example.com:8080/", "https://localhost:8080/feed"),
                urls,
            )
        }

    @Test fun notFoundIsEmpty() =
        runBlocking {
            page("<html></html>")
            repeat(4) { server.enqueue(MockResponse.Builder().code(404).build()) }
            assertTrue(finder.find(home).isEmpty())
        }

    @Test fun rejectsOtherSchemes() =
        runBlocking {
            assertTrue(finder.find("javascript:alert(1)").isEmpty())
            assertTrue(finder.find("mailto:user@example.com").isEmpty())
            assertTrue(finder.find("ftp://example.com").isEmpty())
            assertEquals(0, server.requestCount)
        }

    @Test fun sharedUrlTakesFirst() {
        val url = "https://example.com/a"
        assertEquals(url, sharedUrl("題名 $url"))
        assertEquals(url, sharedUrl("記事「$url」と http://other.test"))
        assertEquals(url, sharedUrl("${url}です。"))
        assertEquals(url, sharedUrl("($url)."))
        assertEquals(url, sharedUrl("$url、次"))
    }

    @Test fun sharedUrlMissing() = assertNull(sharedUrl("URLなし"))

    @Test fun recommendations() {
        assertEquals(3, BaseFeeds.size)
        assertEquals(4, SuggestedFeeds.size)
        assertEquals(2, feedsFor(Topic.Android).size)
        assertNull(feedsFor(Topic.Infra).single().topic)
        assertEquals("Zenn トピック「AI」", feedsFor(Topic.Ai).single().title)
        assertEquals(16, (BaseFeeds + Topic.entries.flatMap(::feedsFor) + SuggestedFeeds).distinctBy { it.url }.size)
    }
}
