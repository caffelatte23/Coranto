package io.github.caffelatte23.coranto.data.feed

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import kotlin.text.charset

@RunWith(RobolectricTestRunner::class)
class FeedParserTest {
    private val parser = FeedParser()
    private val base = "https://example.com/feed"

    private suspend fun parse(text: String) = parser.parse(text.toByteArray(), null, base)

    private suspend fun fixture(name: String): Feed {
        val feed = parse(checkNotNull(javaClass.getResource("/feeds/$name")).readText())
        assertEquals("新聞", feed.title)
        assertEquals("https://example.com/", feed.siteUrl)
        assertEquals(2, feed.entries.size)
        val first = feed.entries.first()
        assertEquals("記事", first.title)
        assertEquals("https://example.com/posts/1", first.url)
        assertEquals(listOf("Kotlin"), first.tags)
        assertEquals(Instant.parse("2026-12-23T12:10:00Z").toEpochMilli(), first.publishedAt)
        return feed
    }

    @Test fun readsRss() = runTest { fixture("rss.xml") }

    @Test fun readsAtom() = runTest { fixture("atom.xml") }

    @Test fun readsRdf() = runTest { fixture("rdf.xml") }

    @Test fun readsJsonFeed() =
        runTest {
            val first = fixture("jsonfeed.json").entries.first()
            assertEquals("one", first.id)
            assertEquals("<p>本文</p>", first.content)
            assertEquals("https://example.com/photo", first.imageUrl)
        }

    @Test fun titleIsPlainText() =
        runTest {
            val text = "A &amp;amp; B &lt;b&gt;C&lt;/b&gt;"
            val item = "<item><link>/1</link><title>$text</title><description>$text</description></item>"
            val entry = parse("<rss><channel>$item</channel></rss>").entries.single()
            assertEquals("A & B C", entry.title)
            assertEquals("A & B C", entry.summary)
        }

    @Test fun linkFallsBackToGuid() =
        runTest {
            val entries = fixture("rss.xml").entries
            assertEquals("http://example.com/2", entries.last().url)
            assertEquals(entries.first().url, entries.first().id)
        }

    @Test fun relativeLinkIsResolved() =
        runTest {
            assertEquals("https://example.com/posts/1", fixture("rss.xml").entries.first().url)
        }

    @Test fun charset() =
        runTest {
            val rss = "<rss><channel><title>新聞</title></channel></rss>"
            val xml = """<?xml version="1.0" encoding="EUC-JP"?>$rss"""
            val header = "application/rss+xml; charset=Shift_JIS"
            assertEquals("新聞", parser.parse(xml.toByteArray(charset("Shift_JIS")), header, base).title)
            assertEquals("新聞", parser.parse(xml.toByteArray(charset("EUC-JP")), null, base).title)
            assertEquals("新聞", parse(rss).title)
        }

    @Test fun invalidEntriesAreSkipped() =
        runTest {
            val items =
                listOf("http://", "https:///path", "ftp://example.com", "/ok").joinToString("") {
                    "<item><link>$it</link></item>"
                }
            assertEquals("https://example.com/ok", parse("<rss><channel>$items</channel></rss>").entries.single().url)
            val json = """{"title":"test","items":[null,{"url":[]},{"url":"/ok"}]}"""
            assertEquals("https://example.com/ok", parse(json).entries.single().url)
        }

    @Test fun unknownDateIsNull() = runTest { assertNull(fixture("rss.xml").entries.last().publishedAt) }

    @Test(expected = FeedParseException::class)
    fun htmlIsParseError() = runTest { parse("<html><body>oops</body></html>") }

    @Test(expected = FeedParseException::class)
    fun emptyIsParseError() = runTest { parse("") }

    @Test(expected = FeedParseException::class)
    fun rejectsExternalEntities() =
        runTest {
            val dtd = """<!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/hosts">]>"""
            parse("$dtd<rss><channel><title>&x;</title></channel></rss>")
        }
}
