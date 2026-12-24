package io.github.caffelatte23.coranto.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.ArticleActions
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val QUICK = 5

data class SavedState(
    /** これから読むもののうち、5分で読める */
    val quick: List<ArticleCard>,
    /** これから読むもののうち、5分を超えるか、長さがわからない */
    val long: List<ArticleCard>,
    /** 読んだ。新しく読んだ順 */
    val done: List<ArticleCard>,
)

class SavedViewModel(
    articles: ArticleDao,
    private val actions: ArticleActions,
) : ViewModel() {
    /** 読み込みが終わるまでは null */
    val state: StateFlow<SavedState?> =
        articles
            .saved()
            .map { cards ->
                val (done, todo) = cards.partition { it.readAt != null }
                val (quick, long) = todo.partition { card -> card.minutes?.let { it <= QUICK } == true }
                SavedState(quick, long, done.sortedByDescending { it.readAt })
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // 左右に動かす操作は Task 15 で付ける
    fun remove(id: Long) {
        viewModelScope.launch { actions.remove(id) }
    }
}
