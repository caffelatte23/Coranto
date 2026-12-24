package io.github.caffelatte23.coranto.reader

import android.content.Context
import android.content.Intent
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caffelatte23.coranto.Container
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.urlKey
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.SnackState
import kotlin.coroutines.cancellation.CancellationException

/** 紙面の上に重ねる記事の層。開いているページがあるときだけ置く */
@Composable
fun ReaderLayer(
    motion: ReaderMotion,
    container: Container,
    snack: SnackState,
    modifier: Modifier = Modifier,
) {
    // まとめのページは Task 24
    val page = motion.stack.pages.lastOrNull() as? Page.Article ?: return
    PredictiveBackHandler { events ->
        var held = false
        try {
            events.collect {
                if (!held) motion.hold()
                held = true
                motion.drag(it.progress)
            }
            motion.close()
        } catch (cancelled: CancellationException) {
            motion.settle()
            throw cancelled
        }
    }
    val holder = rememberSaveableStateHolder()
    val platform = LocalUriHandler.current
    val links = remember(platform) { webOnly(platform) }
    CompositionLocalProvider(LocalUriHandler provides links) {
        // 下の紙面に触れないようにする。閉じている途中は、次の操作を受ける
        val block = if (motion.closing) Modifier else Modifier.pointerInput(Unit) {}.dragBack(motion)
        Box(
            modifier
                .fillMaxSize()
                .then(with(motion.gaze) { Modifier.article() })
                .background(CorantoTheme.colors.bg)
                .then(block)
                .safeDrawingPadding(),
        ) {
            holder.SaveableStateProvider(page.id) { ArticleRoute(page, motion, container, snack) }
        }
    }
}

/** http と https だけを開く。開けるアプリがなくても落とさない */
private fun webOnly(platform: UriHandler) =
    object : UriHandler {
        override fun openUri(uri: String) {
            if (urlKey(uri) == null) return
            try {
                platform.openUri(uri)
            } catch (_: IllegalArgumentException) {
                // 開けるアプリがないときに、この例外になる
            }
        }
    }

/** ページを閉じたら ViewModel も捨てるための入れ物 */
@Composable
private fun rememberPageOwner(): ViewModelStoreOwner {
    val owner =
        remember {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    return owner
}

@Composable
private fun ArticleRoute(
    page: Page.Article,
    motion: ReaderMotion,
    container: Container,
    snack: SnackState,
    model: ArticleViewModel =
        viewModel(rememberPageOwner()) {
            ArticleViewModel(page.id, container.db.articleDao(), container.bodyLoader, container.actions)
        },
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val end = stringResource(R.string.article_end)
    val saved = stringResource(R.string.snack_saved)
    val unsaved = stringResource(R.string.snack_unsaved)
    when (val current = state) {
        ArticleState.Loading -> {}

        ArticleState.Missing -> {
            LaunchedEffect(motion) { motion.close() }
        }

        is ArticleState.Ready -> {
            ArticlePage(
                current,
                PageActions(
                    onBack = motion::close,
                    onShare = { context.share(current.article) },
                    onSave = { on ->
                        model.save(on)
                        snack.show(if (on) saved else unsaved)
                    },
                    onRead = model::markRead,
                    onNext = {
                        model.next(page.order) { next ->
                            if (next != null) {
                                motion.stack.replaceTop(page.copy(id = next))
                            } else {
                                snack.show(end)
                                motion.close()
                            }
                        }
                    },
                    onOpen = { motion.stack.replaceTop(page.copy(id = it)) },
                ),
            )
        }
    }
}

private fun Context.share(article: ArticleCard) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.url}")
    startActivity(Intent.createChooser(send, null))
}
