package io.github.caffelatte23.coranto.data.feed

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import org.jsoup.Jsoup

data class FoundFeed(
    val url: String,
    val title: String,
)

private val types = setOf("application/rss+xml", "application/atom+xml", "application/feed+json")
private val paths = listOf("/feed", "/rss", "/atom.xml", "/index.xml")
private val scheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
private val hostWithPort = Regex("""(?i)^(localhost|[a-z0-9.-]+\.[a-z0-9-]+):[0-9]+([/?#]|$)""")

class FeedFinder(
    private val client: FeedClient,
    private val parser: FeedParser,
) {
    suspend fun find(input: String): List<FoundFeed> =
        withContext(Dispatchers.Default) {
            val raw = input.trim()
            val needsHttps = !scheme.containsMatchIn(raw) || hostWithPort.containsMatchIn(raw)
            val url = (if (needsHttps) "https://$raw" else raw).toHttpUrlOrNull() ?: return@withContext emptyList()
            val page = fetch(url.toString()) ?: return@withContext emptyList()
            val direct = parse(page)
            if (direct != null) return@withContext listOf(direct)
            alternates(page).ifEmpty { commonPath(page.url.toHttpUrl()) }
        }

    private suspend fun fetch(url: String) = client.fetch(url, null, null) as? FetchResult.Ok

    private suspend fun parse(page: FetchResult.Ok): FoundFeed? =
        try {
            val feed = parser.parse(page.bytes, page.contentType, page.url)
            FoundFeed(page.url, feed.title.ifBlank { page.url.toHttpUrl().host })
        } catch (_: FeedParseException) {
            null
        }

    private suspend fun alternates(page: FetchResult.Ok): List<FoundFeed> {
        val charset =
            page.contentType
                ?.toMediaTypeOrNull()
                ?.charset()
                ?.name()
        val doc = Jsoup.parse(page.bytes.inputStream(), charset, page.url)
        val links = doc.select("link[rel=alternate][href][type]").asSequence()
        val candidates =
            links.mapNotNull { link ->
                val type =
                    link
                        .attr("type")
                        .substringBefore(';')
                        .trim()
                        .lowercase()
                if (type !in types || link.attr("href").isBlank()) return@mapNotNull null
                val url = link.absUrl("href").toHttpUrlOrNull() ?: return@mapNotNull null
                FoundFeed(url.toString(), link.attr("title").trim())
            }
        return candidates.distinctBy { it.url }.take(MAX_CANDIDATES).toList().map { candidate ->
            if (candidate.title.isNotBlank()) {
                candidate
            } else {
                val feed = fetch(candidate.url)?.let { parse(it) }
                candidate.copy(title = feed?.title ?: candidate.url.toHttpUrl().host)
            }
        }
    }

    private suspend fun commonPath(base: HttpUrl): List<FoundFeed> {
        val candidates = paths.mapNotNull { base.resolve(it) }.filterNot { it == base }
        val feed = candidates.firstNotNullOfOrNull { url -> fetch(url.toString())?.let { parse(it) } }
        return listOfNotNull(feed)
    }

    private companion object {
        const val MAX_CANDIDATES = 10
    }
}

private val shared = Regex("""(?i)https?://[a-z0-9._~:/?#\[\]@!$&'()*+,;=%-]+""")

fun sharedUrl(text: String): String? =
    shared.findAll(text).firstNotNullOfOrNull {
        val match = it.value.trimEnd { c -> c in ".,;:!?]'" }
        val url = if (match.count { c -> c == ')' } > match.count { c -> c == '(' }) match.trimEnd(')') else match
        url.takeIf { it.toHttpUrlOrNull() != null }
    }
