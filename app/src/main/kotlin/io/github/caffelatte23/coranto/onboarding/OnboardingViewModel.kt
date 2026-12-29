package io.github.caffelatte23.coranto.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.db.SourceDao
import io.github.caffelatte23.coranto.data.feed.BaseFeeds
import io.github.caffelatte23.coranto.data.feed.feedsFor
import io.github.caffelatte23.coranto.data.feed.importOpml
import io.github.caffelatte23.coranto.data.feed.readOpml
import io.github.caffelatte23.coranto.sources.OpmlNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream

private const val TOPICS = "topics"

/** はじめにで並べる順。分野のタブもこの順になる */
val onboardingTopics =
    with(Topic.entries) {
        listOf(Topic.Android, Topic.Web, Topic.Ai, Topic.Infra, Topic.Ios).let {
            it +
                (this - it.toSet())
        }
    }

/** 選んだ分野で入れておくソース */
fun feedsOf(topics: Set<Topic>) = BaseFeeds + onboardingTopics.filter { it in topics }.flatMap(::feedsFor)

/** 登録と取得は、画面が切り替わっても止まらないように [scope] で動かす。[begin] は定期実行の予約と初回の取得 */
class OnboardingViewModel(
    private val sources: SourceDao,
    private val store: SettingStore,
    private val scope: CoroutineScope,
    private val saved: SavedStateHandle,
    private val onStarting: () -> Unit = {},
    private val begin: suspend (Settings) -> Unit,
) : ViewModel() {
    // 画面が作り直されても、選んだ分野を残す
    private val mutableTopics =
        MutableStateFlow(
            saved.get<ArrayList<String>>(TOPICS)?.map(Topic::valueOf)?.toSet()
                ?: setOf(Topic.Android, Topic.Web, Topic.Ai),
        )
    val topics: StateFlow<Set<Topic>> = mutableTopics.asStateFlow()

    private val mutableNotice = MutableStateFlow<OpmlNotice?>(null)
    val notice: StateFlow<OpmlNotice?> = mutableNotice.asStateFlow()

    private var started = false

    fun toggle(topic: Topic) {
        mutableTopics.update { if (topic in it) it - topic else it + topic }
        saved[TOPICS] = ArrayList(topics.value.map { it.name })
    }

    fun noticeShown() {
        mutableNotice.value = null
    }

    fun start() {
        if (started) return
        started = true
        val chosen = topics.value
        scope.launch {
            sources.insertAll(
                feedsOf(chosen).map { Source(feedUrl = it.url, title = it.title, topic = it.topic?.name) },
            )
            finish(chosen)
        }
    }

    /** 読み込めたら、おすすめは入れずにそのまま使い始める */
    fun importOpml(open: () -> InputStream?) {
        scope.launch(Dispatchers.IO) {
            // 選ばれたファイルは外部からの入力なので、どんな失敗でも何も変えずに知らせる
            val feeds = runCatching { open()?.use(::readOpml) }.getOrNull()
            if (feeds == null) {
                mutableNotice.value = OpmlNotice.ImportFailed
                return@launch
            }
            importOpml(sources, feeds)
            finish(topics.value)
        }
    }

    private suspend fun finish(chosen: Set<Topic>) {
        onStarting()
        store.update { it.copy(topics = onboardingTopics.filter(chosen::contains), onboarded = true) }
        begin(store.settings.first())
    }
}
