package io.github.caffelatte23.coranto

import android.content.Context
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** 手書きの DI。アプリ全体で1つだけ作る */
class Container(
    context: Context,
) {
    val db by lazy { CorantoDb.open(context) }
    val settingStore by lazy { SettingStore(db.settingDao()) }

    /** 画面を閉じても続ける処理に使う */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
