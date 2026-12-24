package io.github.caffelatte23.coranto.data.feed

import io.github.caffelatte23.coranto.data.LIMIT
import io.github.caffelatte23.coranto.data.readResponse
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.HttpURLConnection.HTTP_GONE
import java.net.HttpURLConnection.HTTP_MOVED_PERM
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.net.HttpURLConnection.HTTP_OK

enum class FetchError { Gone, Http, Network, Parse }

sealed interface FetchResult {
    data class Ok(
        val bytes: ByteArray,
        val contentType: String?,
        val url: String,
        val movedTo: String?,
        val etag: String?,
        val lastModified: String?,
    ) : FetchResult

    data class NotModified(
        val movedTo: String?,
    ) : FetchResult

    data class Failed(
        val error: FetchError,
    ) : FetchResult
}

private const val PERMANENT = 308

class FeedClient(
    private val http: OkHttpClient,
) {
    suspend fun fetch(
        url: String,
        etag: String?,
        lastModified: String?,
    ): FetchResult =
        try {
            val request = Request.Builder().url(url)
            etag?.let { request.header("If-None-Match", it) }
            lastModified?.let { request.header("If-Modified-Since", it) }
            http.newCall(request.build()).readResponse(::result)
        } catch (_: IOException) {
            FetchResult.Failed(FetchError.Network)
        } catch (_: IllegalArgumentException) {
            FetchResult.Failed(FetchError.Parse)
        }

    private fun result(response: Response): FetchResult {
        val url = response.request.url.toString()
        val prior = generateSequence(response.priorResponse) { it.priorResponse }
        val moved =
            url.takeIf {
                response.priorResponse != null && prior.all { it.code == HTTP_MOVED_PERM || it.code == PERMANENT }
            }
        return when (response.code) {
            HTTP_OK -> readFeed(response, moved)
            HTTP_NOT_MODIFIED -> FetchResult.NotModified(moved)
            HTTP_NOT_FOUND, HTTP_GONE -> FetchResult.Failed(FetchError.Gone)
            else -> FetchResult.Failed(FetchError.Http)
        }
    }

    private fun readFeed(
        response: Response,
        moved: String?,
    ): FetchResult {
        val source = response.body.source()
        if (source.request(LIMIT + 1)) return FetchResult.Failed(FetchError.Parse)
        return FetchResult.Ok(
            source.readByteArray(),
            response.header("Content-Type"),
            response.request.url.toString(),
            moved,
            response.header("ETag"),
            response.header("Last-Modified"),
        )
    }
}
