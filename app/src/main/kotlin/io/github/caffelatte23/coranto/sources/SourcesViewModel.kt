package io.github.caffelatte23.coranto.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SourceRow(
    val source: Source,
    /** 再試行で取得している最中 */
    val fetching: Boolean,
)

/** 再試行と削除は、画面を閉じても止まらないように [scope] で動かす */
class SourcesViewModel(
    private val db: CorantoDb,
    private val sync: SyncRunner,
    private val scope: CoroutineScope,
) : ViewModel() {
    private val fetching = MutableStateFlow(emptySet<Long>())

    /** 読み込みが終わるまでは null */
    val state: StateFlow<List<SourceRow>?> =
        db
            .sourceDao()
            .all()
            .combine(fetching) { sources, busy -> sources.map { SourceRow(it, it.id in busy) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun retry(id: Long) {
        if (id in fetching.value) return
        fetching.update { it + id }
        scope.launch {
            try {
                sync.runOne(id)
            } finally {
                fetching.update { it - id }
            }
        }
    }

    fun setNotify(
        id: Long,
        on: Boolean,
    ) {
        scope.launch { db.sourceDao().setNotify(id, on) }
    }

    fun remove(id: Long) {
        scope.launch { db.removeSource(id) }
    }
}
