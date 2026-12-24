package io.github.caffelatte23.coranto

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** 手書きの DI。アプリ全体で1つだけ作る */
class Container {
    /** 画面を閉じても続ける処理に使う */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
