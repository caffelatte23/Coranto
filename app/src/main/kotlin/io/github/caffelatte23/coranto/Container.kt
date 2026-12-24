package io.github.caffelatte23.coranto

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private const val CACHE = 100L * 1024 * 1024

/** 手書きの DI。アプリ全体で1つだけ作る */
class Container(
    context: Context,
) {
    val db by lazy { CorantoDb.open(context) }
    val settingStore by lazy { SettingStore(db.settingDao()) }
    val imageLoader by lazy {
        val cache = DiskCache.Builder().directory(context.cacheDir.resolve("images")).maxSizeBytes(CACHE)
        ImageLoader.Builder(context).diskCache { cache.build() }.build()
    }

    /** 画面を閉じても続ける処理に使う */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
