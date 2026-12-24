package io.github.caffelatte23.coranto.data.body

import io.github.caffelatte23.coranto.core.minutesOf
import io.github.caffelatte23.coranto.data.LIMIT
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.readResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import net.dankito.readability4j.Readability4J
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup

class BodyLoader(
    private val http: OkHttpClient,
    private val articles: ArticleDao,
) {
    suspend fun ensure(articleId: Long): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val article = articles.byId(articleId).first() ?: return@withContext false
                if (!article.body.isNullOrBlank()) return@withContext true
                val body = article.url.toHttpUrlOrNull()?.let { fetch(it) } ?: return@withContext false
                ensureActive()
                articles.setBody(articleId, body, minutesOf(plainText(body)))
                true
            }.getOrElse {
                if (it is CancellationException || it !is Exception) throw it
                false
            }
        }

    private suspend fun fetch(target: HttpUrl): String? {
        val request = Request.Builder().url(target).build()
        return http.newCall(request).readResponse { response ->
            if (!response.isSuccessful || response.body.source().request(LIMIT + 1)) return@readResponse null
            val base = response.request.url.toString()
            val charset =
                response.body
                    .contentType()
                    ?.charset()
                    ?.name()
            val document = Jsoup.parse(response.body.byteStream(), charset, base)
            Readability4J(base, document).parse().content?.let { cleanBody(it, base) }
        }
    }
}
