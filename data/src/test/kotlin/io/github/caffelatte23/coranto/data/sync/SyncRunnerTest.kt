package io.github.caffelatte23.coranto.data.sync

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.page.PageLoader
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class SyncRunnerTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val sources = db.sourceDao()
    private val articles = db.articleDao()
    private val server = MockWebServer().apply { start() }
    private var now = Instant.parse("2026-12-23T12:00:00Z").toEpochMilli()
    private val http = OkHttpClient()

    private fun runner(
        client: OkHttpClient = http,
        allowed: Boolean = false,
    ) = SyncRunner(db, FeedClient(client), FeedParser(), {
        now
    }, PageLoader(client, articles, { now }) { allowed })

    private val sync = runner()

    @Test fun pagesAfterFeedsBeforeCleanup() =
        runBlocking {
            source()
            val url = server.url("/old").toString()
            articles.insert(Article(urlKey = "old", url = url, title = "old", publishedAt = 1, fetchedAt = 1))
            feed(item.replace("https://example.com/a", server.url("/new").toString()))
            repeat(2) { server.enqueue(MockResponse.Builder().build()) }
            runner(allowed = true).run()
            assertEquals(3, server.requestCount)
            assertEquals("/feed", server.takeRequest().url.encodedPath)
            assertNull(articles.idByKey("old"))
        }

    @Test fun noticeFailureStillLoadsPagesAndCleansUp() =
        runBlocking {
            val url = server.url("/old").toString()
            articles.insert(Article(urlKey = "old", url = url, title = "old", publishedAt = 1, fetchedAt = 1))
            server.enqueue(MockResponse.Builder().build())
            val failure = IllegalStateException()
            val result = runCatching { runner(allowed = true).run { throw failure } }
            assertEquals(failure, result.exceptionOrNull())
            assertEquals(1, server.requestCount)
            assertNull(articles.idByKey("old"))
        }

    @Test fun refreshClosesBeforePages() =
        runBlocking {
            source()
            feed(item.replace("https://example.com/a", server.url("/new").toString()))
            server.enqueue(MockResponse.Builder().build())
            runner(allowed = true).run { assertEquals(1, server.requestCount) }
            assertEquals(2, server.requestCount)
        }

    @Test fun pageFailureDoesNotFailSync() =
        runBlocking {
            val id = source()
            feed(item.replace("https://example.com/a", server.url("/new").toString()))
            server.enqueue(MockResponse.Builder().code(404).build())
            assertEquals(1, runner(allowed = true).run().newIds.size)
            assertNull(sources.byId(id)?.error)
        }

    @After fun close() {
        server.close()
        db.close()
    }

    private suspend fun source(
        path: String = "/feed",
        notify: Boolean = false,
        topic: String? = null,
    ) = sources.insert(Source(feedUrl = server.url(path).toString(), title = path, notify = notify, topic = topic))

    private fun feed(vararg items: String) {
        val json = """{"title":"新聞","items":[${items.joinToString()}]}"""
        val response =
            MockResponse
                .Builder()
                .body(json)
                .addHeader("ETag", "tag")
                .addHeader("Last-Modified", "date")
        server.enqueue(response.build())
    }

    private val item = """{"url":"https://example.com/a","title":"Kotlin"}"""

    @Test fun responseUpdatesOnlyFetchMetadata() =
        runBlocking {
            val id = source()
            server.enqueue(MockResponse.Builder().code(410).build())
            sync.runOne(id)
            assertEquals("gone", sources.byId(id)?.error)
            server.enqueue(MockResponse.Builder().body("<html></html>").build())
            sync.runOne(id)
            assertEquals("parse", sources.byId(id)?.error)
            assertNull(sources.byId(id)?.fetchedAt)
            feed(item)
            sync.runOne(id)
            val first = checkNotNull(sources.byId(id))
            assertEquals("tag", first.etag)
            assertEquals("date", first.lastModified)
            assertNull(first.error)
            now++
            server.enqueue(MockResponse.Builder().code(304).build())
            sync.runOne(id)
            assertEquals(first.copy(fetchedAt = now), sources.byId(id))
            repeat(3) { server.takeRequest() }
            assertEquals("tag", server.takeRequest().headers["If-None-Match"])
        }

    @Test fun permanentRedirectRespectsRegisteredUrl() =
        runBlocking {
            val id = source()
            source("/taken")
            for (path in listOf("/taken", "/new")) {
                server.enqueue(
                    MockResponse
                        .Builder()
                        .code(301)
                        .addHeader("Location", path)
                        .build(),
                )
                feed(item)
                sync.runOne(id)
                val expected = if (path == "/taken") "/feed" else path
                assertEquals(server.url(expected).toString(), sources.byId(id)?.feedUrl)
                assertNull(sources.byId(id)?.error)
            }
        }

    @Test fun sameUrlFromTwoSourcesIsOneArticle() =
        runBlocking {
            source()
            source("/second")
            repeat(2) { feed(item) }
            assertEquals(1, sync.run().newIds.size)
            val card = articles.cards(null, null, 10).first().single()
            assertEquals(2, card.sourceCount)
            assertEquals("Android", card.topic)
        }

    @Test fun sameSourceSameUrlKeyIsKeptOnce() =
        runBlocking {
            val id = source()
            repeat(2) {
                feed("""{"url":"/a#1"}""", """{"url":"/a#2"}""")
                sync.run()
                assertNull(sources.byId(id)?.error)
                assertEquals(
                    1,
                    articles
                        .cards(null, null, 10)
                        .first()
                        .single()
                        .sourceCount,
                )
            }
        }

    @Test fun sameEntryIdUpdatesTitleOnly() =
        runBlocking {
            source()
            feed("""{"id":"one","url":"/a","title":"Kotlin"}""")
            val id = sync.run().newIds.single()
            articles.setRead(id, 1)
            articles.setSaved(id, 2)
            val old = checkNotNull(articles.byId(id).first())
            feed("""{"id":"one","url":"/b","title":"変更","summary":"要約"}""")
            assertTrue(sync.run().newIds.isEmpty())
            assertEquals(old.copy(title = "変更", summary = "要約"), articles.byId(id).first())
        }

    @Test fun olderThan30DaysIsDropped() =
        runBlocking {
            source()
            feed("""{"url":"/a","date_published":"2026-11-23T11:59:59Z"}""")
            assertTrue(sync.runOne(sources.list().single().id).newIds.isEmpty())
            assertTrue(articles.cards(null, null, 10).first().isEmpty())
        }

    @Test fun futureOrMissingDateBecomesNow() =
        runBlocking {
            source()
            feed(item, """{"url":"/a","date_published":"2027-01-01T00:00:00Z"}""")
            assertEquals(listOf(now, now), articles.cardsById(sync.run().newIds).map { it.publishedAt })
        }

    @Test fun firstFetchDoesNotNotify() =
        runBlocking {
            val id = source(notify = true)
            feed(item)
            val first = sync.runOne(id)
            assertEquals(1, first.newIds.size)
            assertTrue(first.notifyIds.isEmpty())
            feed("""{"url":"/b"}""")
            val second = sync.runOne(id)
            assertEquals(1, second.newIds.size)
            assertEquals(second.newIds, second.notifyIds)
            sources.update(checkNotNull(sources.byId(id)).copy(notify = false))
            feed("""{"url":"/c"}""")
            assertTrue(sync.runOne(id).notifyIds.isEmpty())
        }

    @Test fun sourceTopicWins() =
        runBlocking {
            source(topic = "Ios")
            feed(item)
            assertEquals("Ios", articles.cardsById(sync.run().newIds).single().topic)
        }

    @Test fun fullContentKeepsMinutesAndImage() =
        runBlocking {
            source()
            val text = "途中に…がある" + "文".repeat(192) + "。"
            feed("""{"url":"/a","image":"https://example.com/pic","content_html":"<p>$text</p>"}""")
            val article = articles.byId(sync.run().newIds.single()).first()
            assertEquals("https://example.com/pic", article?.imageUrl)
            assertEquals(1, article?.minutes)
        }

    @Test fun excerptsLeaveMinutesEmpty() =
        runBlocking {
            source()
            val texts = listOf("……", "...", "[…]", "[...]").map { "文".repeat(240) + it } + "文".repeat(199)
            feed(texts.mapIndexed { i, text -> """{"url":"/$i","content_html":"<p>$text</p>"}""" }.joinToString())
            val ids = sync.run().newIds
            assertEquals(texts.size, ids.size)
            for (id in ids) {
                val article = checkNotNull(articles.byId(id).first())
                assertNull(article.minutes)
            }
        }

    @Test fun ignoresHatenaContent() =
        runBlocking {
            val url = "https://b.hatena.ne.jp/hotentry"
            val id = sources.insert(Source(feedUrl = url, title = "はてな"))
            val client =
                http
                    .newBuilder()
                    .addInterceptor { chain ->
                        chain.proceed(
                            chain
                                .request()
                                .newBuilder()
                                .url(server.url("/"))
                                .build(),
                        )
                    }.build()
            feed("""{"url":"https://example.com/a","content_text":"${"抜粋".repeat(140)}"}""")
            val article = runner(client).runOne(id).newIds.single()
            assertNull(articles.byId(article).first()?.minutes)
        }

    @Test fun sourceDeletedWhileFetching() =
        runBlocking {
            val gone = source()
            val kept = source("/kept")
            val client =
                http
                    .newBuilder()
                    .addInterceptor { chain ->
                        runBlocking {
                            if (chain.request().url.encodedPath == "/feed") {
                                sources.delete(gone)
                            } else {
                                sources.update(checkNotNull(sources.byId(kept)).copy(notify = true))
                            }
                        }
                        chain.proceed(chain.request())
                    }.build()
            repeat(2) { feed(item) }
            val result = runner(client).run()
            assertEquals(1, result.newIds.size)
            assertNull(sources.byId(gone))
            assertTrue(checkNotNull(sources.byId(kept)).notify)
            assertEquals(1, articles.cardsById(result.newIds).single().sourceCount)
        }

    @Test fun unexpectedFailureIsIsolated() =
        runBlocking {
            val broken = source()
            source("/ok")
            val client =
                http
                    .newBuilder()
                    .addInterceptor { chain ->
                        check(chain.request().url.encodedPath != "/feed")
                        chain.proceed(chain.request())
                    }.build()
            feed(item)
            assertEquals(1, runner(client).run().newIds.size)
            assertNotNull(sources.byId(broken)?.error)
        }

    @Test fun cleanupKeepsSaved() =
        runBlocking {
            val old = Article(urlKey = "old", url = "https://old", title = "旧", publishedAt = 1, fetchedAt = 1)
            articles.insert(old)
            val saved = articles.insert(old.copy(urlKey = "saved", savedAt = 1))
            var called = false
            sync.run { called = true }
            assertTrue(called)
            assertEquals(
                saved,
                articles
                    .cards(null, null, 10)
                    .first()
                    .single()
                    .id,
            )
        }

    @Test fun runsOneAtATime() =
        runBlocking {
            source()
            repeat(2) { feed(item) }
            val active = AtomicInteger()
            val peak = AtomicInteger()
            val client =
                http
                    .newBuilder()
                    .addInterceptor { chain ->
                        peak.accumulateAndGet(active.incrementAndGet(), ::maxOf)
                        chain.proceed(chain.request()).also { active.decrementAndGet() }
                    }.build()
            val runner = runner(client)
            val first = async { runner.run() }
            val second = async { runner.run() }
            assertEquals(1, first.await().newIds.size + second.await().newIds.size)
            assertEquals(1, peak.get())
            assertEquals(2, server.requestCount)
        }
}
