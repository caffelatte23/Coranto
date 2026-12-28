package io.github.caffelatte23.coranto

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import io.github.caffelatte23.coranto.data.KeyBox
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedFinder
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.keystoreKey
import io.github.caffelatte23.coranto.data.page.PageLoader
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val CONNECT = 10L
private const val READ = 20L

private const val CACHE = 100L * 1024 * 1024

/** 手書きの DI。アプリ全体で1つだけ作る */
class Container(
    context: Context,
) {
    val db by lazy { CorantoDb.open(context) }
    val settingStore by lazy { SettingStore(db.settingDao()) }
    val keyBox by lazy { KeyBox(context.noBackupFilesDir.resolve("api_key"), ::keystoreKey) }
    val imageLoader by lazy {
        val cache = DiskCache.Builder().directory(context.cacheDir.resolve("images")).maxSizeBytes(CACHE)
        ImageLoader.Builder(context).diskCache { cache.build() }.build()
    }
    val http by lazy {
        OkHttpClient
            .Builder()
            .connectTimeout(CONNECT, TimeUnit.SECONDS)
            .readTimeout(READ, TimeUnit.SECONDS)
            .build()
    }
    private val pages by lazy {
        val network = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
        PageLoader(http, db.articleDao(), System::currentTimeMillis) {
            val capabilities = network.getNetworkCapabilities(network.activeNetwork)
            capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true &&
                (
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
                        !runBlocking { settingStore.settings.first().wifiOnly }
                )
        }
    }
    val syncRunner by lazy { SyncRunner(db, FeedClient(http), FeedParser(), System::currentTimeMillis, pages) }
    val feedFinder by lazy { FeedFinder(FeedClient(http), FeedParser()) }
    val actions by lazy { ArticleActions(db.articleDao(), pages, scope, System::currentTimeMillis) }

    val firstFetch = MutableStateFlow(FirstFetch.Idle)

    /** 左右に動かせることの案内を、まだ出していない */
    val showHint = MutableStateFlow(false)

    /** 画面を閉じても続ける処理に使う */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

enum class FirstFetch {
    Idle,
    Running,
    Finished,
}
