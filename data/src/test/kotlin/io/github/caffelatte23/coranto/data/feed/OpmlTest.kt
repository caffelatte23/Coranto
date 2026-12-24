package io.github.caffelatte23.coranto.data.feed

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OpmlTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val dao = db.sourceDao()
    private val url = "https://example.com/feed"
    private val feed = OpmlFeed("新聞", url, null)
    private val outline = """<outline title="新聞" xmlUrl="$url"/>"""

    @After fun close() = db.close()

    private fun opml(body: String) = "<opml version='2.0'><body>$body</body></opml>"

    @Test fun roundTrip() {
        val title = """A & "B" 新聞"""
        val source = Source(title = title, feedUrl = "$url?a=1&b=2", siteUrl = "https://example.com/")
        val xml = writeOpml(listOf(source))
        assertEquals(OpmlFeed(title, source.feedUrl, source.siteUrl), readOpml(xml.toByteArray()).single())
    }

    @Test fun removesOnlyInvalidXmlCharactersFromTitle() {
        val source = Source(title = "A\u0001\uD800B\uDC00\uFFFE\uFFFF📰\tC", feedUrl = url)
        val xml = writeOpml(listOf(source))
        assertEquals("AB📰\tC", readOpml(xml.toByteArray()).single().title)
    }

    @Test fun readsNestedFolders() {
        val xml = opml("<outline text='A'><outline text='B'>$outline</outline></outline>")
        assertEquals(listOf(feed), readOpml(xml.toByteArray()))
    }

    @Test fun titleFallsBackToTextThenHost() {
        val xml = opml("""<outline title="" text="名前" xmlUrl="$url"/><outline xmlUrl="http://other.test/rss"/>""")
        assertEquals(listOf("名前", "other.test"), readOpml(xml.toByteArray()).map { it.title })
    }

    @Test fun skipsNonHttp() {
        val xml = opml("""<outline xmlUrl="javascript:bad"/><outline xmlUrl="file:///file"/>""")
        assertTrue(readOpml(xml.toByteArray()).isEmpty())
    }

    @Test fun importSkipsRegistered() =
        runBlocking {
            val existing = Source(title = "登録済み", feedUrl = url, notify = true)
            val id = dao.insert(existing)
            val next = feed.copy(url = "https://second.test/feed")
            assertEquals(1, importOpml(dao, listOf(feed, next, next)))
            assertEquals(2, dao.list().size)
            assertEquals(existing.copy(id = id), dao.byId(id))
        }

    @Test fun externalEntityIsNotExpanded() {
        val dtd = """<!DOCTYPE opml [<!ENTITY x SYSTEM "file:///etc/hosts">]>"""
        val xml = dtd + opml("""<outline title="&x;" xmlUrl="$url"/>""")
        assertThrows(FeedParseException::class.java) { readOpml(xml.toByteArray()) }
    }

    @Test fun allowsDoctypeTextInsideDocument() {
        val xml = "<!DOCTYPE opml>" + opml("<![CDATA[<!DOCTYPE opml [test]>]]>$outline")
        assertEquals(listOf(feed), readOpml(xml.toByteArray()))
    }

    @Test fun brokenFileChangesNothing() {
        val id = runBlocking { dao.insert(Source(title = "元", feedUrl = "https://old.test/")) }
        val xml = "<opml><body>$outline<outline></body></opml>"
        assertThrows(FeedParseException::class.java) { runBlocking { importOpml(dao, readOpml(xml.toByteArray())) } }
        assertEquals(id, runBlocking { dao.list().single().id })
    }

    @Test fun rejectsTruncatedDocument() {
        val xml = "<opml><body>$outline</body>"
        assertThrows(FeedParseException::class.java) { readOpml(xml.toByteArray()) }
    }

    @Test fun importRollsBackOnFailure() {
        runBlocking {
            withContext(Dispatchers.IO) {
                db.openHelper.writableDatabase.execSQL(
                    "CREATE TRIGGER abort_second BEFORE INSERT ON source WHEN NEW.title = 'broken' " +
                        "BEGIN SELECT RAISE(ABORT, 'test'); END",
                )
            }
        }
        val second = feed.copy(title = "broken", url = "https://second.test/")
        assertThrows(SQLiteConstraintException::class.java) { runBlocking { importOpml(dao, listOf(feed, second)) } }
        assertTrue(runBlocking { dao.list().isEmpty() })
    }

    @Test fun detectsEncoding() {
        val doc = opml(outline)
        assertEquals(listOf(feed), readOpml(("\uFEFF" + doc).toByteArray()))
        val sjis = """<?xml version="1.0" encoding="Shift_JIS"?>$doc"""
        assertEquals(listOf(feed), readOpml(sjis.toByteArray(charset("Shift_JIS"))))
    }

    @Test fun rejectsOversizedInput() {
        val large = opml(" ".repeat(5 * 1024 * 1024))
        assertThrows(FeedParseException::class.java) { readOpml(large.toByteArray()) }
    }

    @Test fun deepNestingIsBounded() {
        val deep = opml("<outline>".repeat(10000) + outline + "</outline>".repeat(10000))
        assertThrows(FeedParseException::class.java) { readOpml(deep.toByteArray()) }
    }

    @Test
    fun streamOverTheLimitIsRejected() {
        val head = "<opml version=\"2.0\"><body></body></opml>"
        val endless = head + " ".repeat(5 * 1024 * 1024)

        assertThrows(FeedParseException::class.java) { readOpml(endless.byteInputStream()) }
        assertEquals(emptyList<OpmlFeed>(), readOpml(head.byteInputStream()))
    }
}
