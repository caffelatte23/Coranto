package io.github.caffelatte23.coranto.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.db.SourceDao
import io.github.caffelatte23.coranto.data.feed.FeedFinder
import io.github.caffelatte23.coranto.data.feed.FoundFeed
import io.github.caffelatte23.coranto.data.feed.importOpml
import io.github.caffelatte23.coranto.data.feed.readOpml
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream

sealed interface Search {
    data object Idle : Search

    data object Searching : Search

    /** 入力が URL の形をしていない */
    data object Invalid : Search

    data object NotFound : Search

    data class Added(
        val title: String,
    ) : Search

    /** 候補が複数あるか、1件がもう登録されている */
    data class Choose(
        val feeds: List<FoundFeed>,
    ) : Search
}

data class Registered(
    val urls: Set<String> = emptySet(),
    val titles: Set<String> = emptySet(),
)

/** 追加と取得は、画面を閉じても止まらないように [scope] で動かす */
class AddSourceViewModel(
    private val sources: SourceDao,
    private val finder: FeedFinder,
    private val sync: SyncRunner,
    private val scope: CoroutineScope,
) : ViewModel() {
    private val mutableSearch = MutableStateFlow<Search>(Search.Idle)
    val search: StateFlow<Search> = mutableSearch.asStateFlow()

    val registered: StateFlow<Registered> =
        sources
            .all()
            .map { all -> Registered(all.map { it.feedUrl }.toSet(), all.map { it.title }.toSet()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, Registered())

    private var job: Job? = null

    private val mutableNotice = MutableStateFlow<OpmlNotice?>(null)
    val notice: StateFlow<OpmlNotice?> = mutableNotice.asStateFlow()

    fun noticeShown() {
        mutableNotice.value = null
    }

    /** 画面を閉じても、読み込みと取得は最後まで行う */
    fun importOpml(open: () -> InputStream?) {
        scope.launch(Dispatchers.IO) {
            // 選ばれたファイルは外部からの入力なので、どんな失敗でも何も変えずに知らせる
            val feeds = runCatching { open()?.use(::readOpml) }.getOrNull()
            if (feeds == null) {
                mutableNotice.value = OpmlNotice.ImportFailed
                return@launch
            }
            val added = importOpml(sources, feeds)
            mutableNotice.value = OpmlNotice.Imported(added)
            if (added > 0) sync.run()
        }
    }

    /** 入力が変わったら、前の結果は出さない */
    fun edited() {
        job?.cancel()
        mutableSearch.value = Search.Idle
    }

    fun find(input: String) {
        edited()
        val text = input.trim()
        if ('.' !in text && "localhost" !in text) {
            mutableSearch.value = Search.Invalid
            return
        }
        mutableSearch.value = Search.Searching
        job =
            viewModelScope.launch {
                val feeds = finder.find(text)
                val only = feeds.singleOrNull()
                mutableSearch.value =
                    when {
                        feeds.isEmpty() -> {
                            Search.NotFound
                        }

                        only != null && sources.all().first().none { it.feedUrl == only.url } -> {
                            add(only.url, only.title, null)
                            Search.Added(only.title)
                        }

                        else -> {
                            Search.Choose(feeds)
                        }
                    }
            }
    }

    fun add(
        url: String,
        title: String,
        topic: Topic?,
    ) {
        scope.launch {
            // 登録済みなら -1 で、何もしない
            val id = sources.insert(Source(feedUrl = url, title = title, topic = topic?.name))
            if (id > 0) sync.runOne(id)
        }
    }
}

class AddActions(
    val onBack: () -> Unit,
    val onEdit: () -> Unit,
    val onFind: (String) -> Unit,
    val onAdd: (url: String, title: String, topic: Topic?) -> Unit,
    val onImport: () -> Unit,
)
