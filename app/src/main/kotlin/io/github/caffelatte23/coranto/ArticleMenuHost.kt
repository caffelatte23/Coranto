package io.github.caffelatte23.coranto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.HomeFilter
import io.github.caffelatte23.coranto.ui.ArticleMenu
import io.github.caffelatte23.coranto.ui.ArticleMenuActions
import io.github.caffelatte23.coranto.ui.RowMenu
import io.github.caffelatte23.coranto.ui.SnackState
import io.github.caffelatte23.coranto.ui.Swipes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// 長押しのヒントを出す回数
private const val HINTS = 3

/** 一覧の行に渡す [menu] と、開いているメニュー。開いている記事は作り直しても残す */
internal class MenuHost(
    val menu: RowMenu,
    private val opened: MutableState<Long?>,
) {
    /** [find] は一覧にある記事を返す。開いていた記事が消えていたら閉じる */
    @Composable
    fun Show(find: (Long) -> ArticleCard?) {
        val id = opened.value ?: return
        val card = find(id)
        if (card != null) {
            ArticleMenu(card, menu.actions, onClose = { opened.value = null })
        } else {
            SideEffect { opened.value = null }
        }
    }
}

@Composable
internal fun rememberMenuHost(
    container: Container,
    swipes: Swipes,
    onBrowse: () -> Unit,
    onOnlySource: (HomeFilter.BySource) -> Unit,
): MenuHost {
    val opened = rememberSaveable { mutableStateOf<Long?>(null) }
    val actions = rememberMenuActions(container, swipes, onBrowse, onOnlySource)
    return remember(actions, opened) { MenuHost(RowMenu(actions) { opened.value = it.id }, opened) }
}

@Composable
private fun rememberMenuActions(
    container: Container,
    swipes: Swipes,
    onBrowse: () -> Unit,
    onOnlySource: (HomeFilter.BySource) -> Unit,
): ArticleMenuActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val save = stringResource(R.string.snack_saved)
    val unsave = stringResource(R.string.snack_removed)
    val read = stringResource(R.string.snack_read)
    val unread = stringResource(R.string.snack_unread)
    val browse by rememberUpdatedState(onBrowse)
    val only by rememberUpdatedState(onOnlySource)
    return remember(context, container, swipes) {
        fun mark(
            done: String,
            change: suspend ArticleActions.() -> Undo,
        ) {
            scope.launch { swipes.action("", done, change = change).run() }
        }
        ArticleMenuActions(
            onSave = { card ->
                val on = card.savedAt == null
                mark(if (on) save else unsave) { save(card.id, on) }
            },
            onTalk = { talkToClaude(context, it.title, it.url) },
            onShare = { shareArticle(context, it.title, it.url) },
            onBrowser = { card ->
                // 開いた扱いにして、戻っても並びを組み直さない
                browse()
                openInBrowser(context, card.url)
                container.scope.launch { container.actions.finish(card.id) }
            },
            onOnlySource = { card ->
                val id = card.sourceId
                val name = card.sourceName
                if (id != null && name != null) only(HomeFilter.BySource(id, name))
            },
            onRead = { card ->
                val on = card.readAt == null
                mark(if (on) read else unread) { read(card.id, on) }
            },
        )
    }
}

/** 記事を開くときに返り値を呼ぶ。戻っても並びを組み直さず、長押しのヒントを出す */
@Composable
internal fun rememberOnOpen(
    container: Container,
    snack: SnackState,
    onBrowse: () -> Unit,
): () -> Unit {
    val browse by rememberUpdatedState(onBrowse)
    var returning by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val text = stringResource(R.string.hint_long_press)
    LifecycleStartEffect(Unit) {
        if (returning) {
            returning = false
            scope.launch { hint(container.settingStore, snack, text) }
        }
        onStopOrDispose {}
    }
    return {
        browse()
        returning = true
    }
}

/** 長押しに気づけるように、使い始めの3回だけ出す。ほかの知らせがあれば、そちらを優先する */
private suspend fun hint(
    store: SettingStore,
    snack: SnackState,
    text: String,
) {
    if (store.settings.first().hintCount >= HINTS || snack.message != null) return
    snack.show(text)
    store.update { it.copy(hintCount = it.hintCount + 1) }
}
