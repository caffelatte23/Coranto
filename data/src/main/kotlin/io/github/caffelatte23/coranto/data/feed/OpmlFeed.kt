package io.github.caffelatte23.coranto.data.feed

import android.util.Xml
import io.github.caffelatte23.coranto.data.LIMIT
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.db.SourceDao
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.buffer
import okio.source
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.io.InputStream
import java.io.StringWriter

data class OpmlFeed(
    val title: String,
    val url: String,
    val siteUrl: String?,
)

private const val DEPTH = 128

/** 上限を超える分は読まずに打ち切る */
fun readOpml(input: InputStream): List<OpmlFeed> {
    val source = input.source().buffer()
    if (source.request(LIMIT + 1)) throw FeedParseException()
    return readOpml(source.readByteArray())
}

fun readOpml(bytes: ByteArray): List<OpmlFeed> =
    try {
        require(bytes.size <= LIMIT)
        val text = decode(bytes, null)
        require(!internalSubset.containsMatchIn(text))
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(text.reader())
        parser.readOutlines()
    } catch (_: XmlPullParserException) {
        throw FeedParseException()
    } catch (_: IOException) {
        throw FeedParseException()
    } catch (_: IllegalArgumentException) {
        throw FeedParseException()
    }

private fun XmlPullParser.readOutlines(): List<OpmlFeed> {
    require(nextTag() == XmlPullParser.START_TAG && name == "opml")
    val feeds = mutableListOf<OpmlFeed>()
    var body = false
    var found = false
    while (next() != XmlPullParser.END_DOCUMENT) {
        require(depth <= DEPTH)
        if (depth == 2 && name == "body") {
            body = eventType == XmlPullParser.START_TAG
            found = true
        }
        if (body && eventType == XmlPullParser.START_TAG && name == "outline") {
            outline()?.let(feeds::add)
        }
    }
    require(found && !body && depth == 0)
    return feeds
}

private fun XmlPullParser.outline(): OpmlFeed? {
    fun attr(key: String) = getAttributeValue(null, key)?.trim()?.takeIf { it.isNotEmpty() }
    val url = attr("xmlUrl").orEmpty()
    val host = url.toHttpUrlOrNull()?.host ?: return null
    val site = attr("htmlUrl")?.takeIf { it.toHttpUrlOrNull() != null }
    return OpmlFeed(attr("title") ?: attr("text") ?: host, url, site)
}

private val invalidXmlChars = Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F\p{Cs}\uFFFE\uFFFF]""")

fun writeOpml(sources: List<Source>): String {
    val output = StringWriter()
    with(Xml.newSerializer()) {
        setOutput(output)
        startDocument("UTF-8", true)
        startTag(null, "opml").attribute(null, "version", "2.0")
        startTag(null, "head")
        startTag(null, "title").text("Coranto").endTag(null, "title")
        endTag(null, "head")
        startTag(null, "body")
        for (source in sources) {
            val title = source.title.replace(invalidXmlChars, "")
            startTag(null, "outline")
            attribute(null, "type", "rss")
            attribute(null, "text", title)
            attribute(null, "title", title)
            attribute(null, "xmlUrl", source.feedUrl)
            source.siteUrl?.let { attribute(null, "htmlUrl", it) }
            endTag(null, "outline")
        }
        endTag(null, "body")
        endTag(null, "opml")
        endDocument()
    }
    return output.toString()
}

suspend fun importOpml(
    dao: SourceDao,
    feeds: List<OpmlFeed>,
): Int {
    val sources = feeds.map { Source(feedUrl = it.url, siteUrl = it.siteUrl, title = it.title) }
    return dao.insertAll(sources).count { it != -1L }
}
