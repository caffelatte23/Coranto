package io.github.caffelatte23.coranto.data.page

import io.github.caffelatte23.coranto.core.PageMeta
import io.github.caffelatte23.coranto.core.minutesOf
import io.github.caffelatte23.coranto.core.pageMeta
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.readResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val LIMIT = 1024L * 1024
private const val BATCH = 20
private const val PARALLELISM = 4
private const val TIMEOUT = 30L

class PageLoader(
    http: OkHttpClient,
    private val articles: ArticleDao,
    private val clock: () -> Long,
    private val allowed: () -> Boolean,
) {
    private val client = http.newBuilder().callTimeout(TIMEOUT, TimeUnit.SECONDS).build()
    private val slots = Semaphore(PARALLELISM)
    private val loading = ConcurrentHashMap.newKeySet<Long>()

    suspend fun loadPending() =
        coroutineScope {
            articles.pagesToCheck(BATCH).forEach { launch { load(it.id) } }
        }

    suspend fun load(id: Long) {
        if (!loading.add(id)) return
        try {
            slots.withPermit {
                val page = articles.pageOf(id) ?: return@withPermit
                if (!withContext(Dispatchers.IO) { allowed() }) return@withPermit
                val meta = fetch(page.url)
                currentCoroutineContext().ensureActive()
                articles.setPage(id, meta?.image, meta?.chars?.let(::minutesOf), clock())
            }
        } finally {
            loading.remove(id)
        }
    }

    private suspend fun fetch(url: String): PageMeta? =
        runCatching {
            val request = Request.Builder().url(url).build()
            client.newCall(request).readResponse { response ->
                val type = response.body.contentType()
                if (!response.isSuccessful || type?.type != "text" || type.subtype != "html") return@readResponse null
                val source = response.body.source()
                source.request(LIMIT)
                val bytes = source.readByteArray(minOf(LIMIT, source.buffer.size))
                pageMeta(Jsoup.parse(bytes.inputStream(), type.charset()?.name(), response.request.url.toString()))
            }
        }.getOrElse {
            if (it is CancellationException || it !is Exception) throw it
            null
        }
}
