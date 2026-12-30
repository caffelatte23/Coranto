package io.github.caffelatte23.coranto.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.search.ArticleSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable

/** 探した結果の控え。画面の回転やプロセスの再開で戻せるように、記事は番号で持つ */
data class SearchHits(
    val query: String = "",
    val ids: List<Long> = emptyList(),
    val widened: Boolean = false,
    /** 探している間は、結果の上の文を出さない */
    val searching: Boolean = false,
) : Serializable {
    private companion object {
        const val serialVersionUID = 1L
    }
}

data class SearchState(
    val query: String = "",
    val cards: List<ArticleCard> = emptyList(),
    val widened: Boolean = false,
    val searching: Boolean = false,
)

class SearchViewModel(
    private val search: ArticleSearch,
    articles: ArticleDao,
) : ViewModel() {
    private val found = MutableStateFlow(SearchHits())
    val hits: StateFlow<SearchHits> = found.asStateFlow()

    // 保存・既読・片付けを、結果の一覧にも出す
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<SearchState> =
        found
            .flatMapLatest { hits ->
                articles.watch(hits.ids).map { cards ->
                    val byId = cards.associateBy { it.id }
                    SearchState(hits.query, hits.ids.mapNotNull(byId::get), hits.widened, hits.searching)
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchState())

    private var running: Job? = null

    fun search(input: String) {
        val query = input.trim()
        if (query.isEmpty()) return
        running?.cancel()
        found.value = SearchHits(query, searching = true)
        running =
            viewModelScope.launch {
                val narrowed = search.narrow(query)
                found.value = SearchHits(query, narrowed.cards.map { it.id }, narrowed.widened)
            }
    }

    fun clear() {
        running?.cancel()
        found.value = SearchHits()
    }

    /** 作り直した画面の控えを戻す */
    fun restore(saved: SearchHits) {
        if (found.value.query.isEmpty()) found.value = saved
    }
}
