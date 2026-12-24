package io.github.caffelatte23.coranto.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.db.Digest
import io.github.caffelatte23.coranto.data.db.DigestDao
import io.github.caffelatte23.coranto.data.digest.DigestItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json

/** 通知から開いて紙面の並びがないときは、新しい順のこの件数から次の記事を選ぶ */
private const val NEWEST = 30

/** 選ばれた記事。片付けで消えていたら [card] は null */
data class Pick(
    val item: DigestItem,
    val card: ArticleCard?,
)

class DigestActions(
    val onBack: () -> Unit,
    val onPick: (Pick) -> Unit,
    val onNext: () -> Unit,
)

sealed interface DigestState {
    data object Loading : DigestState

    data object Missing : DigestState

    data class Ready(
        val digest: Digest,
        val picks: List<Pick>,
        /** 紙面の最初の未読。なければ null */
        val next: Long?,
    ) : DigestState
}

class DigestViewModel(
    day: String,
    private val order: List<Long>,
    digests: DigestDao,
    private val articles: ArticleDao,
) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<DigestState> =
        digests
            .byDay(day)
            .flatMapLatest { digest ->
                if (digest == null) return@flatMapLatest flowOf(DigestState.Missing)
                // 記事が消えたり既読になったりしたら読み直す
                articles.readIds().map { ready(digest) }
            }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, DigestState.Loading)

    private suspend fun ready(digest: Digest): DigestState.Ready {
        val items = Json.decodeFromString<List<DigestItem>>(digest.items)
        val cards = articles.cardsById(items.map { it.id }).associateBy { it.id }
        val ids = order.ifEmpty { articles.cards(null, NEWEST).first().map { it.id } }
        val page = articles.cardsById(ids)
        val read = page.filter { it.readAt != null }.map { it.id }.toSet()
        val next = nextUnread(DIGEST, page.map { it.id }, read)
        return DigestState.Ready(digest, items.map { Pick(it, cards[it.id]) }, next)
    }
}
