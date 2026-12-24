package io.github.caffelatte23.coranto

import android.app.Application
import android.content.Context
import io.github.caffelatte23.coranto.data.NotifyMode
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Digest
import io.github.caffelatte23.coranto.data.sync.SyncHost
import io.github.caffelatte23.coranto.data.sync.SyncResult
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import io.github.caffelatte23.coranto.data.sync.scheduleSync
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CorantoApplication :
    Application(),
    SyncHost {
    val container by lazy { Container(this) }
    override val syncRunner: SyncRunner get() = container.syncRunner

    override suspend fun onSynced(
        result: SyncResult,
        digest: Digest?,
    ) {
        val mode =
            container.settingStore.settings
                .first()
                .notify
        val articles =
            if (mode == NotifyMode.All) {
                container.db.articleDao().cardsById(result.notifyIds)
            } else {
                emptyList()
            }
        noticeOf(mode, digest, articles)?.let { Notifier(this).show(it) }
    }

    override fun onCreate() {
        super.onCreate()
        container.scope.launch { ensureSync(this@CorantoApplication, container.settingStore.settings.first()) }
    }
}

/** はじめにを終えていれば、定期実行の予約があるようにする。予約済みなら次の実行は動かさない */
fun ensureSync(
    context: Context,
    settings: Settings,
) {
    if (settings.onboarded) scheduleSync(context, settings.intervalMin, settings.wifiOnly, keep = true)
}
