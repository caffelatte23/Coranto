package io.github.caffelatte23.coranto.data.feed

import com.prof18.rssparser.RssParserBuilder
import com.prof18.rssparser.exception.RssParsingException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Entities
import java.net.URI
import java.net.URISyntaxException
import java.time.DateTimeException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class Feed(
    val title: String,
    val siteUrl: String?,
    val entries: List<FeedEntry>,
)

data class FeedEntry(
    val id: String,
    val url: String,
    val title: String,
    val summary: String,
    val content: String?,
    val imageUrl: String?,
    val tags: List<String>,
    val publishedAt: Long?,
)

class FeedParseException : Exception()

class FeedParser {
    private val rss = RssParserBuilder(charset = Charsets.UTF_8).build()

    suspend fun parse(
        bytes: ByteArray,
        contentType: String?,
        baseUrl: String,
    ): Feed =
        try {
            val text = decode(bytes, contentType)
            val feed = if (text.startsWith("{")) jsonFeed(text) else xmlFeed(text)
            val base = URI.create(baseUrl)
            Feed(
                plain(feed.title),
                base.resolveHttp(feed.siteUrl),
                feed.entries.mapNotNull { entry ->
                    val url =
                        if (entry.url.isBlank()) {
                            base.resolveHttp(entry.id, allowRelative = false)
                        } else {
                            base.resolveHttp(entry.url)
                        } ?: return@mapNotNull null
                    entry.copy(
                        id = entry.id.ifBlank { url },
                        url = url,
                        title = plain(entry.title),
                        summary = plain(entry.summary),
                        imageUrl = base.resolveHttp(entry.imageUrl),
                    )
                },
            )
        } catch (_: IllegalArgumentException) {
            throw FeedParseException()
        } catch (_: RssParsingException) {
            throw FeedParseException()
        }

    private suspend fun xmlFeed(text: String): Feed {
        if (text.contains("<!DOCTYPE", ignoreCase = true)) throw FeedParseException()
        val channel = rss.parse(text)
        return Feed(
            channel.title.orEmpty(),
            channel.link,
            channel.items.map {
                FeedEntry(
                    it.guid.orEmpty(),
                    it.link.orEmpty(),
                    it.title.orEmpty(),
                    it.description.orEmpty(),
                    it.content,
                    it.image,
                    it.categories,
                    published(it.pubDate),
                )
            },
        )
    }

    private fun jsonFeed(text: String): Feed {
        val feed = Json.parseToJsonElement(text) as? JsonObject ?: throw FeedParseException()
        val items = feed["items"] as? JsonArray ?: throw FeedParseException()
        return Feed(
            feed.string("title").orEmpty(),
            feed.string("home_page_url"),
            items.filterIsInstance<JsonObject>().map {
                FeedEntry(
                    it.string("id").orEmpty(),
                    it.string("url").orEmpty(),
                    it.string("title").orEmpty(),
                    it.string("summary").orEmpty(),
                    it.string("content_html") ?: it.string("content_text")?.let { body -> Entities.escape(body) },
                    it.string("image") ?: it.string("banner_image"),
                    (it["tags"] as? JsonArray)?.mapNotNull { tag -> tag.stringValue() }.orEmpty(),
                    published(it.string("date_published")),
                )
            },
        )
    }
}

private fun JsonElement?.stringValue() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.string(key: String) = get(key).stringValue()

private fun plain(text: String) = Jsoup.parse(text).text()

private fun URI.resolveHttp(
    value: String?,
    allowRelative: Boolean = true,
): String? {
    return try {
        val uri = URI(value?.trim()?.takeIf { it.isNotEmpty() } ?: return null)
        val resolved = if (allowRelative) resolve(uri) else uri
        resolved.takeIf { it.scheme?.lowercase() in listOf("http", "https") && !it.host.isNullOrEmpty() }?.toString()
    } catch (_: URISyntaxException) {
        null
    }
}

private fun published(value: String?): Long? {
    if (value == null) return null
    val format = if (' ' in value) DateTimeFormatter.RFC_1123_DATE_TIME else DateTimeFormatter.ISO_OFFSET_DATE_TIME
    return try {
        ZonedDateTime.parse(value, format).toInstant().toEpochMilli()
    } catch (_: DateTimeException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}

private val headerCharset = Regex("""(?i);\s*charset\s*=\s*["']?([\w.-]+)""")
private val xmlCharset = Regex("""(?i)^\s*<\?xml\s+[^>]*encoding\s*=\s*["']([\w.-]+)["']""")
private const val PROLOG = 512

private fun decode(
    bytes: ByteArray,
    contentType: String?,
): String {
    val prefix = String(bytes, 0, minOf(bytes.size, PROLOG), Charsets.US_ASCII)
    val name = headerCharset.find(contentType.orEmpty()) ?: xmlCharset.find(prefix)
    val encoding = name?.let { charset(it.groupValues[1]) } ?: Charsets.UTF_8
    return bytes.toString(encoding).removePrefix("\uFEFF").trimStart()
}
