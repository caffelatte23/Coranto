package io.github.caffelatte23.coranto

import androidx.room.withTransaction
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.sync.scheduleSync
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Task 21 の初回設定ができるまで、デバッグ版だけに購読先を用意する。
class DebugSeed : CorantoApplication() {
    override fun onCreate() {
        super.onCreate()
        container.scope.launch {
            if (!seedIfEmpty(container.db)) return@launch
            val settings = container.settingStore.settings.first()
            scheduleSync(this@DebugSeed, settings.intervalMin, settings.wifiOnly)
        }
    }
}

internal suspend fun seedIfEmpty(db: CorantoDb): Boolean =
    db.withTransaction {
        val sources = db.sourceDao()
        if (sources.list().isNotEmpty()) return@withTransaction false
        for (source in feeds) sources.insert(source)
        true
    }

private val feeds =
    listOf(
        Source(feedUrl = "https://zenn.dev/feed", title = "Zenn"),
        Source(feedUrl = "https://qiita.com/popular-items/feed", title = "Qiita"),
        Source(feedUrl = "https://b.hatena.ne.jp/hotentry/it.rss", title = "はてなブックマーク"),
        Source(
            feedUrl = "https://developer.android.com/static/blog/atom.xml",
            title = "Android Developers Blog",
            topic = Topic.Android.name,
        ),
        Source(feedUrl = "https://blog.jetbrains.com/kotlin/feed/", title = "Kotlin Blog", topic = Topic.Android.name),
        Source(feedUrl = "https://www.publickey1.jp/atom.xml", title = "Publickey", topic = Topic.Infra.name),
    )
