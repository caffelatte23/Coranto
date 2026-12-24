package io.github.caffelatte23.coranto.reader

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed interface Page {
    /** 記事の番号。まとめは [DIGEST] */
    val id: Long

    /** 開いた元の並び。「次の記事へ」はこの順に進む */
    val order: List<Long>

    @Serializable
    data class Article(
        override val id: Long,
        override val order: List<Long>,
    ) : Page

    @Serializable
    data class Digest(
        val day: String,
        override val order: List<Long> = emptyList(),
    ) : Page {
        override val id get() = DIGEST
    }
}

/** 紙面の面と記事の番号で、今日のまとめを表す */
const val DIGEST = -1L

/** 紙面の上に重ねたページ。下がまとめ、上が記事の2つまで */
@Stable
class ReaderStack(
    initial: List<Page> = emptyList(),
) {
    var pages by mutableStateOf(initial)
        private set

    fun open(page: Page) {
        pages = pages.take(1) + page
    }

    fun replaceTop(page: Page) {
        pages = pages.dropLast(1) + page
    }

    fun close() {
        pages = pages.dropLast(1)
    }

    companion object {
        val Saver: Saver<ReaderStack, String> =
            Saver({ Json.encodeToString(it.pages) }, { ReaderStack(Json.decodeFromString(it)) })
    }
}

/** [order] で [id] の後ろにある未読。なければ先頭から探す */
fun nextUnread(
    id: Long,
    order: List<Long>,
    read: Set<Long>,
): Long? {
    val at = order.indexOf(id)
    val rest = order.drop(at + 1) + order.take(at.coerceAtLeast(0))
    return rest.firstOrNull { it != id && it !in read }
}
