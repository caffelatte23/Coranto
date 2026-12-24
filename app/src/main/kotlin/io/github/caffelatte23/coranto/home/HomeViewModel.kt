package io.github.caffelatte23.coranto.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Block
import io.github.caffelatte23.coranto.core.Item
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.core.frontPage
import io.github.caffelatte23.coranto.core.items
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.db.SourceDao
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val PAGE = 30
private const val FRESH = 200
private const val AWAY = 30 * 60_000L
private const val SHELF = 5

enum class FaceShape { Hero, Tall, Small, Wide, Headline, Shelf }

sealed interface HomeTab {
    data object Top : HomeTab

    data object Fresh : HomeTab

    data class ByTopic(
        val topic: Topic,
    ) : HomeTab
}

data class HomeState(
    val tab: HomeTab = HomeTab.Top,
    /** 読み込みが終わるまでは空 */
    val tabs: List<HomeTab> = emptyList(),
    val blocks: List<Block> = emptyList(),
    val cards: Map<Long, ArticleCard> = emptyMap(),
    val refreshing: Boolean = false,
    /** 保存した5分以内の記事のうち、紙面に出ていないもの */
    val shelf: List<ArticleCard> = emptyList(),
    /** 引いて更新で足した、いま届いた記事 */
    val arrived: List<Block> = emptyList(),
    val message: String? = null,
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
    private val selected = MutableStateFlow<HomeTab>(HomeTab.Top)
    private val generation = MutableStateFlow(0)

    // 一度組んだ紙面は、組み直すまで動かさない
    private val pages = mutableMapOf<HomeTab, List<Block>>()

    // 組んだ時刻と、そのあとに届いて足した記事
    private val builtAt = mutableMapOf<HomeTab, Long>()
    private val arrived = mutableMapOf<HomeTab, List<Long>>()
    private val printing = MutableStateFlow(Printing())
    private var stoppedAt: Long? = null

    private val tabs =
        settings
            .map { listOf(HomeTab.Top, HomeTab.Fresh) + it.topics.map(HomeTab::ByTopic) }
            .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeState> =
        combine(selected, tabs, generation) { wanted, tabs, _ ->
            (if (wanted in tabs) wanted else HomeTab.Top) to tabs
        }.flatMapLatest { (tab, tabs) ->
            val topic = (tab as? HomeTab.ByTopic)?.topic?.name
            val newest = articles.cards(topic, if (tab == HomeTab.Fresh) FRESH else PAGE)
            val saved = if (tab == HomeTab.Top) articles.shelf() else flowOf(emptyList())
            combine(newest, saved) { cards, shelf ->
                val state = page(tab, tabs, cards)
                val shown = state.blocks.flatMap { it.items }.mapTo(mutableSetOf()) { it.id }
                val extra = state.arrived.flatMap { it.items }.map { it.id }
                state.copy(shelf = shelf.filterNot { it.id in shown || it.id in extra }.take(SHELF))
            }
        }.combine(printing) { state, now -> state.copy(refreshing = now.running, message = now.message) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    fun select(tab: HomeTab) {
        selected.value = tab
    }

    fun rebuild() {
        pages.clear()
        builtAt.clear()
        arrived.clear()
        generation.value++
    }

    /** 紙面は動かさず、組んだあとに届いた記事を一番上に足す */
    fun refresh() {
        if (printing.value.running) return
        printing.value = Printing(running = true)
        val tab = state.value.tab
        val since = builtAt[tab] ?: refresh.clock()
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
            val topic = (tab as? HomeTab.ByTopic)?.topic?.name
            val new = articles.arrivedSince(since, FRESH).filter { topic == null || it.topic == topic }.map { it.id }
            val count = (new - arrived[tab].orEmpty().toSet()).size
            arrived[tab] = new
            val errors = refresh.sources.list().map { it.error }
            val offline = errors.isNotEmpty() && errors.all { it == "network" }
            val message =
                when {
                    offline -> R.string.sources_network
                    count == 0 -> R.string.refresh_none
                    else -> R.string.refresh_new
                }
            generation.value++
            printing.value = Printing(message = refresh.text(message, count))
        }
    }

    fun messageShown() {
        printing.value = printing.value.copy(message = null)
    }

    /** [reading] は紙面の上に記事を開いている間。その間は組み直さない */
    fun onStart(
        now: Long,
        reading: Boolean = false,
    ) {
        val stopped = stoppedAt ?: return
        stoppedAt = null
        if (!reading && now - stopped >= AWAY) rebuild()
    }

    fun onStop(now: Long) {
        stoppedAt = now
    }

    private suspend fun page(
        tab: HomeTab,
        tabs: List<HomeTab>,
        newest: List<ArticleCard>,
    ): HomeState {
        var blocks = pages[tab].orEmpty()
        val ids = blocks.flatMap { it.items }.map { it.id }
        // 組んだ記事は、新しい順の件数から外れても読み直す
        var cards = articles.cardsById(ids).associateBy { it.id }
        // まだ組んでいないか、面の記事が消えた
        if (blocks.isEmpty() || cards.size < ids.size) {
            blocks = build(tab, newest)
            cards = newest.associateBy { it.id }
            if (blocks.isEmpty()) {
                pages.remove(tab)
                builtAt.remove(tab)
            } else {
                pages[tab] = blocks
                builtAt[tab] = refresh.clock()
            }
        }
        val extra = articles.cardsById(arrived[tab].orEmpty() - blocks.flatMap { it.items }.map { it.id }.toSet())
        return HomeState(
            tab,
            tabs,
            blocks,
            cards + extra.associateBy { it.id },
            arrived =
                build(tab, extra) - Block.Shelf,
        )
    }
}

private fun build(
    tab: HomeTab,
    newest: List<ArticleCard>,
): List<Block> {
    val items = newest.map { Item(it.id, it.title) }
    return when (tab) {
        HomeTab.Top -> frontPage(items)
        HomeTab.Fresh -> items.map(Block::Headline)
        is HomeTab.ByTopic -> frontPage(items) - Block.Shelf
    }
}

/** 記事の「次」の順。棚から開いたら棚の中、ほかは紙面の上から下 */
fun HomeState.order(id: Long): List<Long> {
    val shelved = shelf.map { it.id }
    val page = (arrived + blocks).flatMap { it.items }.map { it.id }
    return if (id in shelved) shelved else page
}
