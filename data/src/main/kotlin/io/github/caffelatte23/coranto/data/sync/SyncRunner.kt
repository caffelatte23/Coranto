package io.github.caffelatte23.coranto.data.sync

import androidx.room.withTransaction
import io.github.caffelatte23.coranto.core.minutesOf
import io.github.caffelatte23.coranto.core.topicOf
import io.github.caffelatte23.coranto.core.urlKey
import io.github.caffelatte23.coranto.data.body.cleanBody
import io.github.caffelatte23.coranto.data.body.plainText
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleSource
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Digest
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.digest.DigestMaker
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedEntry
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.feed.FetchError
import io.github.caffelatte23.coranto.data.feed.FetchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class SyncResult(
    val newIds: List<Long>,
    val notifyIds: List<Long>,
    val digest: Digest? = null,
)

private val empty = SyncResult(emptyList(), emptyList())
private const val DAYS = 30L
private val retention = TimeUnit.DAYS.toMillis(DAYS)
private const val PARALLELISM = 4

class SyncRunner(
    private val db: CorantoDb,
    private val client: FeedClient,
    private val parser: FeedParser,
    private val clock: () -> Long,
    private val digestMaker: DigestMaker? = null,
) {
    private val sources = db.sourceDao()
    private val articles = db.articleDao()
    private val links = db.articleSourceDao()
    private val mutex = Mutex()
    private val slots = Semaphore(PARALLELISM)

    suspend fun run(onFetched: (SyncResult) -> Unit = {}): SyncResult {
        val result =
            mutex.withLock {
                val results =
                    coroutineScope {
                        sources
                            .list()
                            .map { source ->
                                async(Dispatchers.Default) { slots.withPermit { sync(source) } }
                            }.awaitAll()
                    }
                SyncResult(results.flatMap { it.newIds }, results.flatMap { it.notifyIds })
            }
        onFetched(result)
        val now = clock()
        val local = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        val digest =
            runCatching { digestMaker?.makeIfDue(local) }
                .onFailure {
                    if (it is CancellationException || it is Error) throw it
                }.getOrNull()
        mutex.withLock {
            articles.deleteOld(now - retention)
            db.digestDao().deleteBefore(local.toLocalDate().minusDays(DAYS).toString())
        }
        return result.copy(digest = digest)
    }

    suspend fun runOne(sourceId: Long): SyncResult =
        mutex.withLock {
            val source = sources.byId(sourceId) ?: return@withLock empty
            sync(source)
        }

    private suspend fun sync(source: Source): SyncResult =
        runCatching {
            when (val result = client.fetch(source.feedUrl, source.etag, source.lastModified)) {
                is FetchResult.Failed -> {
                    sources.setError(source.id, result.error.name.lowercase())
                    empty
                }

                is FetchResult.NotModified -> {
                    store(source.id, result.movedTo, null, emptyList())
                }

                is FetchResult.Ok -> {
                    val feed = parser.parse(result.bytes, result.contentType, result.url)
                    store(source.id, result.movedTo, result, feed.entries)
                }
            }
        }.getOrElse {
            if (it is CancellationException || it !is Exception) throw it
            sources.setError(source.id, FetchError.Parse.name.lowercase())
            empty
        }

    private suspend fun store(
        id: Long,
        movedTo: String?,
        response: FetchResult.Ok?,
        entries: List<FeedEntry>,
    ): SyncResult =
        db.withTransaction {
            val source = sources.byId(id) ?: return@withTransaction empty
            val now = clock()
            val url = movedTo?.takeIf { sources.byUrl(it) == null } ?: source.feedUrl
            val etag = if (response == null) source.etag else response.etag
            val modified = if (response == null) source.lastModified else response.lastModified
            sources.fetched(id, now, url, etag, modified)
            val hatena =
                source.feedUrl.toHttpUrl().host == "b.hatena.ne.jp" ||
                    response?.url?.toHttpUrl()?.host == "b.hatena.ne.jp"
            val ids = entries.mapNotNull { write(source, it, now, hatena) }
            SyncResult(ids, if (source.notify && source.fetchedAt != null) ids else emptyList())
        }

    private suspend fun write(
        source: Source,
        entry: FeedEntry,
        now: Long,
        hatena: Boolean,
    ): Long? {
        val published = minOf(entry.publishedAt ?: now, now)
        val key = urlKey(entry.url)
        if (published < now - retention || key.isNullOrEmpty()) return null
        val link = links.find(source.id, entry.id)
        return if (link != null) {
            articles.updateText(link.articleId, entry.title, entry.summary)
            null
        } else {
            val existing = articles.idByKey(key)
            val id = existing ?: articles.insert(entry.toArticle(key, source.topic, published, now, hatena))
            if (existing == null || !links.exists(id, source.id)) {
                links.insert(ArticleSource(id, source.id, entry.id))
            }
            id.takeIf { existing == null }
        }
    }
}

private val omission = Regex("""(?:…|\.{3})\s*]?$""")

private fun FeedEntry.toArticle(
    key: String,
    topic: String?,
    published: Long,
    now: Long,
    hatena: Boolean,
): Article {
    val body = if (hatena) null else content?.let { cleanBody(it, url) }
    val text = body?.let(::plainText)?.takeUnless(omission::containsMatchIn)
    return Article(
        urlKey = key,
        url = url,
        title = title,
        summary = summary,
        body = body.takeIf { text != null },
        imageUrl = imageUrl,
        topic = topic ?: topicOf(title, tags)?.name,
        minutes = text?.let(::minutesOf),
        publishedAt = published,
        fetchedAt = now,
    )
}
