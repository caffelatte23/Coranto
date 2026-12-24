package io.github.caffelatte23.coranto.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.ArticleActions
import io.github.caffelatte23.coranto.data.body.BodyLoader
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val RELATED = 2

sealed interface ArticleState {
    data object Loading : ArticleState

    /** 開いていた記事が、片付けなどで消えた */
    data object Missing : ArticleState

    data class Ready(
        val article: ArticleCard,
        val parts: List<BodyPart>,
        /** 本文がまだないか、取れなかった */
        val summaryOnly: Boolean,
        val related: List<ArticleCard>,
        /** 次にめくる記事。最後なら null */
        val next: Long? = null,
    ) : ArticleState
}

class ArticleViewModel(
    private val id: Long,
    /** 開いた元の並び。次の記事はこの順に選ぶ */
    private val order: List<Long>,
    private val articles: ArticleDao,
    bodies: BodyLoader,
    private val actions: ArticleActions,
) : ViewModel() {
    private var moving = false

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ArticleState> =
        articles
            .byId(id)
            .distinctUntilChanged()
            .flatMapLatest { article ->
                val card = articles.cardsById(listOf(id)).firstOrNull()
                if (article == null || card == null) return@flatMapLatest flowOf(ArticleState.Missing)
                val parts = bodyParts(article.body.orEmpty())
                val same = article.topic?.let { articles.cards(it, RELATED + 1) } ?: flowOf(emptyList())
                // ほかの記事が既読になったら、次の記事を選び直す
                combine(same, articles.readIds().distinctUntilChanged()) { cards, _ ->
                    val related = cards.filter { it.id != id }.take(RELATED)
                    ArticleState.Ready(card, parts, article.body.isNullOrBlank(), related, upcoming())
                }
            }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, ArticleState.Loading)

    init {
        // 途中で閉じても、書き込みの前に打ち切られるだけで記事は壊れない
        viewModelScope.launch { bodies.ensure(id) }
    }

    fun save(on: Boolean) {
        viewModelScope.launch { actions.save(id, on) }
    }

    fun markRead() {
        viewModelScope.launch { actions.finish(id) }
    }

    /** この記事を既読にして、次の未読を [onNext] に渡す。なければ null */
    fun next(onNext: (Long?) -> Unit) {
        if (moving) return
        moving = true
        viewModelScope.launch {
            actions.finish(id)
            onNext(upcoming())
        }
    }

    private suspend fun upcoming(): Long? {
        // 消えた記事は飛ばす
        val cards = articles.cardsById(order)
        val done = cards.filter { it.readAt != null }.map { it.id }.toSet()
        return nextUnread(id, cards.map { it.id }, done)
    }
}
