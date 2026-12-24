package io.github.caffelatte23.coranto.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Response

internal const val LIMIT = 5L * 1024 * 1024

internal suspend fun <T> Call.readResponse(read: (Response) -> T): T =
    withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancel() }
            continuation.resumeWith(runCatching { execute().use(read) })
        }
    }
