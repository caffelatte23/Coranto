package io.github.caffelatte23.coranto.data.feed

import com.prof18.rssparser.RssParserBuilder
import com.prof18.rssparser.exception.RssParsingException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Entities
import org.jsoup.parser.Parser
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
            val base = baseUrl.toHttpUrl()
            Feed(
                plain(feed.title),
                base.resolveHttp(feed.siteUrl),
                feed.entries.mapNotNull { entry ->
                    val url =
                        if (entry.url.isBlank()) {
                            entry.id.toHttpUrlOrNull()?.toString()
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
        if (internalSubset.containsMatchIn(text)) throw FeedParseException()
        val channel = rss.parse(text)
        val images = hatenaImages(text)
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
                    it.image ?: it.rawEnclosure
                        ?.takeUnless { enclosure ->
                            val type = enclosure.type.orEmpty().trim()
                            type.startsWith("audio/", true) || type.startsWith("video/", true)
                        }?.url ?: images[it.link],
                    it.categories,
                    published(it.pubDate),
                )
            },
        )
    }

    private fun hatenaImages(text: String): Map<String, String> {
        if ("<hatena:imageurl" !in text) return emptyMap()
        return Jsoup
            .parse(text, "", Parser.xmlParser())
            .select("item")
            .mapNotNull { item ->
                val link = item.selectFirst("link")?.text() ?: return@mapNotNull null
                item
                    .getElementsByTag("hatena:imageurl")
                    .first()
                    ?.text()
                    ?.let { link to it }
            }.toMap()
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

// XML 宣言・処理命令・コメントを飛ばし、外部識別子の引用符内の [ は無視する。
internal val internalSubset =
    Regex(
        """(?s)^(?:\s++|<\?.*?\?>|<!--.*?-->)*+<!DOCTYPE\s+(?:[^>"'\[]++|"[^"]*"|'[^']*')*+\[""",
    )

private val missingHost = Regex("""(?i)^(?:https?:(?!//[^/])|///)""")

private fun HttpUrl.resolveHttp(value: String?): String? {
    val link = value?.trim()?.takeUnless { it.isEmpty() || missingHost.containsMatchIn(it) } ?: return null
    return resolve(link)?.toString()
}

private val zones = mapOf("UTC" to "GMT", "UT" to "GMT", "EST" to "-0500", "JST" to "+0900")
private val compactOffset = Regex("""([+-]\d\d)(\d\d)$""")

private fun published(value: String?): Long? {
    if (value == null) return null
    return try {
        val date =
            if (' ' in value) {
                val zone = value.substringAfterLast(' ')
                val normalized = zones[zone]?.let { value.replaceAfterLast(' ', it) } ?: value
                ZonedDateTime.parse(normalized, DateTimeFormatter.RFC_1123_DATE_TIME)
            } else {
                ZonedDateTime.parse(compactOffset.replace(value, "$1:$2"), DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            }
        date.toInstant().toEpochMilli()
    } catch (_: DateTimeException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}

private val headerCharset = Regex("""(?i);\s*charset\s*=\s*["']?([\w.-]+)""")
private val xmlCharset = Regex("""(?i)^\s*<\?xml\s+[^>]*encoding\s*=\s*["']([\w.-]+)["']""")
private const val PROLOG = 512

internal fun decode(
    bytes: ByteArray,
    contentType: String?,
): String {
    val prefix = String(bytes, 0, minOf(bytes.size, PROLOG), Charsets.US_ASCII)
    val name = headerCharset.find(contentType.orEmpty()) ?: xmlCharset.find(prefix)
    val encoding = name?.let { charset(it.groupValues[1]) } ?: Charsets.UTF_8
    return bytes.toString(encoding).removePrefix("\uFEFF").trimStart()
}
