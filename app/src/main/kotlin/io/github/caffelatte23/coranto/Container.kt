package io.github.caffelatte23.coranto

import android.content.Context
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.body.BodyLoader
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val CONNECT = 10L
private const val READ = 20L

/** 手書きの DI。アプリ全体で1つだけ作る */
class Container(
    context: Context,
) {
    val db by lazy { CorantoDb.open(context) }
    val settingStore by lazy { SettingStore(db.settingDao()) }
    val http by lazy {
        OkHttpClient
            .Builder()
            .connectTimeout(CONNECT, TimeUnit.SECONDS)
            .readTimeout(READ, TimeUnit.SECONDS)
            .build()
    }
    val syncRunner by lazy { SyncRunner(db, FeedClient(http), FeedParser(), System::currentTimeMillis) }
    val bodyLoader by lazy { BodyLoader(http, db.articleDao()) }

    /** 画面を閉じても続ける処理に使う */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
