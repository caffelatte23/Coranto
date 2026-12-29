package io.github.caffelatte23.coranto.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.FeedItem
import io.github.caffelatte23.coranto.core.FeedRow
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.core.feedLayout
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.db.SourceDao
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val PAGE = 60
private const val FRESH = 200
private const val AWAY = 30 * 60_000L

sealed interface HomeFilter {
    data object All : HomeFilter

    data class ByTopic(
        val topic: Topic,
    ) : HomeFilter

    data class BySource(
        val id: Long,
        val title: String,
    ) : HomeFilter
}

data class HomeState(
    val filter: HomeFilter = HomeFilter.All,
    val topics: List<Topic> = emptyList(),
    val rows: List<FeedRow> = emptyList(),
    val cards: Map<Long, ArticleCard> = emptyMap(),
    val refreshing: Boolean = false,
    val message: String? = null,
    val firstFetching: Boolean = false,
    /** すべてのソースが、つながらずに失敗した */
    val offline: Boolean = false,
    /** 記事を読み込むまでは false */
    val loaded: Boolean = true,
)

/** [fetch] は、全ソースの取得が終わったところで onFetched を呼ぶ */
class HomeRefresh(
    val sources: SourceDao,
    val fetch: suspend (onFetched: () -> Unit) -> Unit,
    val text: (id: Int, count: Int) -> String,
    val clock: () -> Long = System::currentTimeMillis,
)

private data class Printing(
    val running: Boolean = false,
    val message: String? = null,
)

class HomeViewModel(
    private val articles: ArticleDao,
    settings: Flow<Settings>,
    private val refresh: HomeRefresh,
) : ViewModel() {
    private val selected = MutableStateFlow<HomeFilter>(HomeFilter.All)
    private val generation = MutableStateFlow(0)

    // 一度組んだ並びは、組み直すまで動かさない
    private val pages = mutableMapOf<HomeFilter, List<FeedRow>>()
    private val builtAt = mutableMapOf<HomeFilter, Long>()
    private val printing = MutableStateFlow(Printing())
    private var stoppedAt: Long? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeState> =
        combine(
            selected,
            settings.map { it.topics }.distinctUntilChanged(),
            refresh.sources.all(),
            generation,
        ) { wanted, topics, sources, built ->
            val gone =
                when (wanted) {
                    HomeFilter.All -> false
                    is HomeFilter.ByTopic -> wanted.topic !in topics
                    is HomeFilter.BySource -> sources.none { it.id == wanted.id }
                }
            val base =
                HomeState(
                    filter = if (gone) HomeFilter.All else wanted,
                    topics = topics,
                    offline = sources.offline(),
                )
            base to built
        }.distinctUntilChanged()
            .flatMapLatest { (base, _) -> newest(base.filter, PAGE).map { page(base, it) } }
            .combine(printing) { state, now -> state.copy(refreshing = now.running, message = now.message) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, HomeState(loaded = false))

    fun show(filter: HomeFilter) {
        selected.value = filter
    }

    /** 画面を作り直したときに分野を戻す。ソースで絞った直後は、そのまま */
    fun restore(filter: HomeFilter) {
        selected.compareAndSet(HomeFilter.All, filter)
    }

    fun rebuild() {
        pages.clear()
        builtAt.clear()
        generation.value++
    }

    /** 届いた記事を前に足して、全体を組み直す */
    fun refresh() {
        if (printing.value.running) return
        printing.value = Printing(running = true)
        val filter = state.value.filter
        val since = builtAt[filter] ?: refresh.clock()
        viewModelScope.launch {
            val fetched = CompletableDeferred<Unit>()
            launch {
                try {
                    refresh.fetch { fetched.complete(Unit) }
                } finally {
                    fetched.complete(Unit)
                }
            }
            fetched.await()
            val old = pages[filter].orEmpty().map { it.item }
            val alive = articles.cardsById(old.map { it.id }).map { it.id }.toSet()
            val page = old.filter { it.id in alive }
            val shown = page.map { it.id }.toSet()
            val new = newest(filter, FRESH).first().filter { it.fetchedAt > since && it.id !in shown }
            val message =
                when {
                    refresh.sources.list().offline() -> R.string.sources_network
                    new.isEmpty() -> R.string.refresh_none
                    else -> R.string.refresh_new
                }
            // 並びの差し替えと組み直しの通知の間で中断すると、古い並びで上書きされる
            if (page.isNotEmpty() && new.isNotEmpty()) pages[filter] = feedLayout(new.map { it.item() } + page)
            generation.value++
            printing.value = Printing(message = refresh.text(message, new.size))
        }
    }

    fun messageShown() {
        printing.value = printing.value.copy(message = null)
    }

    /** 記事を元のサイトで開くときに true にする。戻ってきた回は組み直さない */
    var browsing = false

    fun onStart(now: Long) {
        val stopped = stoppedAt ?: return
        stoppedAt = null
        if (!browsing && now - stopped >= AWAY) rebuild()
        browsing = false
    }

    fun onStop(now: Long) {
        stoppedAt = now
    }

    private fun newest(
        filter: HomeFilter,
        limit: Int,
    ) = articles.cards(
        (filter as? HomeFilter.ByTopic)?.topic?.name,
        (filter as? HomeFilter.BySource)?.id,
        limit,
    )

    private suspend fun page(
        base: HomeState,
        newest: List<ArticleCard>,
    ): HomeState {
        val filter = base.filter
        var rows = pages[filter].orEmpty()
        // 組んだ記事は、新しい順の件数から外れても読み直す
        var cards = articles.cardsById(rows.map { it.item.id }).associateBy { it.id }
        // 消えた記事は、組み直さずに抜く。途中の結果が更新後の並びを上書きしないように、ここでは書き戻さない
        rows = rows.filter { it.item.id in cards }
        if (rows.isEmpty()) {
            rows = feedLayout(newest.map { it.item() })
            cards = newest.associateBy { it.id }
            if (rows.isEmpty()) {
                pages.remove(filter)
                builtAt.remove(filter)
            } else {
                pages[filter] = rows
                builtAt[filter] = refresh.clock()
            }
        }
        return base.copy(rows = rows, cards = cards)
    }
}

private fun ArticleCard.item() = FeedItem(id, imageUrl != null)

private fun List<Source>.offline() = isNotEmpty() && all { it.error == "network" }
