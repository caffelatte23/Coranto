package io.github.caffelatte23.coranto

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.Home
import io.github.caffelatte23.coranto.home.HomeFilter
import io.github.caffelatte23.coranto.home.HomeRefresh
import io.github.caffelatte23.coranto.home.HomeViewModel
import io.github.caffelatte23.coranto.home.settle
import io.github.caffelatte23.coranto.saved.SavedScreen
import io.github.caffelatte23.coranto.saved.SavedViewModel
import io.github.caffelatte23.coranto.sources.SourceActions
import io.github.caffelatte23.coranto.sources.SourcesScreen
import io.github.caffelatte23.coranto.sources.SourcesViewModel
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.SnackHost
import io.github.caffelatte23.coranto.ui.SnackState
import io.github.caffelatte23.coranto.ui.Swipes
import kotlinx.coroutines.launch

// 選択中の印の幅。項目の 30%〜70%
private const val BAR = 0.3f

// 地の色の明るさがこれ未満なら、ダークのテーマ
private const val DARK = 0.5f

@Composable
fun MainScreen(
    container: Container,
    onAddSource: () -> Unit,
    onSettings: () -> Unit,
    tab: MainTab,
    onTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    home: HomeViewModel = homeViewModel(container),
    tap: Incoming.Tap? = null,
    onConsume: () -> Unit = {},
    onSearch: () -> Unit = {},
    onlySource: HomeFilter.BySource? = null,
    onShowSource: () -> Unit = {},
) {
    val holder = rememberSaveableStateHolder()
    val snack = remember { SnackState() }
    val open = opener(container, rememberOnOpen(container, snack) { home.browsing = true })
    OpenNotice(tap, container, onConsume, { onTab(MainTab.Home) }, open)
    BackHandler(tab != MainTab.Home) { onTab(MainTab.Home) }
    val swipes = remember(container, snack) { Swipes(container.actions, snack) }
    val host =
        rememberMenuHost(container, swipes, onBrowse = { home.browsing = true }) {
            home.show(it)
            onTab(MainTab.Home)
        }
    val now = rememberNow(home::onStart, home::onStop)
    ShowSource(onlySource, onShowSource, home::show)
    val fetching = firstFetching(container, home::rebuild)
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(CorantoTheme.colors.bg).safeDrawingPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth().settle(tab, y = 6)) {
                holder.SaveableStateProvider(tab) {
                    when (tab) {
                        MainTab.Home -> {
                            val state by home.state.collectAsStateWithLifecycle()
                            Message(state.message, snack, home::messageShown)
                            Home(
                                state.copy(firstFetching = fetching),
                                home::show,
                                now,
                                onSettings = onSettings,
                                swipes = swipes,
                                onRefresh = home::refresh,
                                menu = host.menu,
                                onRestore = home::restore,
                                onSearch = onSearch,
                                onOpen = { open(state.cards.getValue(it)) },
                            )
                            if (state.loaded) host.Show { state.cards[it] }
                        }

                        MainTab.Saved -> {
                            SavedRoute(container, open, host)
                        }

                        MainTab.Sources -> {
                            SourcesRoute(container, onAddSource)
                        }
                    }
                }
            }
            BottomNav(tab, onSelect = onTab)
        }
        // 下のメニューにかからない高さに出す
        SnackHost(
            snack,
            Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 70.dp),
        )
    }
}

/** 画面に戻った時刻。ホーム以外のタブを見ている間は「離れた」と数えないので、ここで見る */
@Composable
private fun rememberNow(
    onStart: (Long) -> Unit,
    onStop: (Long) -> Unit,
): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val start by rememberUpdatedState(onStart)
    val stop by rememberUpdatedState(onStop)
    LifecycleStartEffect(Unit) {
        now = System.currentTimeMillis()
        start(now)
        onStopOrDispose { stop(System.currentTimeMillis()) }
    }
    return now
}

/** 記事を元のサイトで開いて、読んだ印を付ける */
@Composable
internal fun opener(
    container: Container,
    onBrowse: () -> Unit,
): (ArticleCard) -> Unit {
    val context = LocalContext.current
    val dark = CorantoTheme.colors.bg.luminance() < DARK
    return { card ->
        onBrowse()
        openArticle(context, card.url, dark)
        container.scope.launch { container.actions.finish(card.id) }
    }
}

@Composable
private fun SavedRoute(
    container: Container,
    onOpen: (ArticleCard) -> Unit,
    host: MenuHost,
    model: SavedViewModel = viewModel { SavedViewModel(container.db.articleDao()) },
) {
    val state by model.state.collectAsStateWithLifecycle()
    state?.let { saved ->
        SavedScreen(saved, onOpen, menu = host.menu)
        host.Show { id -> (saved.quick + saved.long + saved.done).find { it.id == id } }
    }
}

@Composable
private fun SourcesRoute(
    container: Container,
    onAdd: () -> Unit,
    model: SourcesViewModel = viewModel { SourcesViewModel(container.db, container.syncRunner, container.scope) },
) {
    val state by model.state.collectAsStateWithLifecycle()
    val rows = state ?: return
    val now = remember(rows) { System.currentTimeMillis() }
    SourcesScreen(rows, SourceActions(model::retry, model::setNotify, model::remove, onAdd), now)
}

@Composable
private fun BottomNav(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier) {
        Hairline()
        Row(Modifier.height(IntrinsicSize.Min)) {
            MainTab.entries.forEach { tab ->
                val on = tab == selected
                val label =
                    when (tab) {
                        MainTab.Home -> R.string.nav_home
                        MainTab.Saved -> R.string.nav_saved
                        MainTab.Sources -> R.string.nav_sources
                    }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 58.dp)
                        .selectable(on, role = Role.Tab) { onSelect(tab) },
                    Alignment.Center,
                ) {
                    val style =
                        (if (on) CorantoTheme.type.label else CorantoTheme.type.meta).copy(
                            color = if (on) colors.ink else colors.mut,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    // 端末の文字が大きくても、1行に収まる大きさまで縮める
                    BasicText(
                        stringResource(label),
                        Modifier.padding(horizontal = 4.dp),
                        style = style,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
                    )
                    if (on) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(BAR)
                                .height(2.dp)
                                .background(colors.accent),
                        )
                    }
                }
            }
        }
    }
}

/** はじめにの直後は、最初に届いた分だけで組まれるので、取得がすべて終わったら1回だけ組み直す */
@Composable
private fun firstFetching(
    container: Container,
    onRebuild: () -> Unit,
): Boolean {
    val fetched by container.firstFetch.collectAsStateWithLifecycle()
    val rebuild by rememberUpdatedState(onRebuild)
    LaunchedEffect(fetched) {
        if (fetched == FirstFetch.Finished) {
            rebuild()
            container.firstFetch.value = FirstFetch.Idle
        }
    }
    return fetched == FirstFetch.Running
}

@Composable
private fun homeViewModel(container: Container): HomeViewModel =
    viewModel {
        val app = checkNotNull(this[APPLICATION_KEY])
        val refresh =
            HomeRefresh(container.db.sourceDao(), { onFetched ->
                // 片付けは、画面を閉じても続ける
                container.scope.launch { container.syncRunner.run { onFetched() } }.join()
            }, { id, count -> app.getString(id, count) })
        HomeViewModel(container.db.articleDao(), container.settingStore.settings, refresh)
    }

@Composable
private fun Message(
    message: String?,
    snack: SnackState,
    onShow: () -> Unit,
) {
    val shown by rememberUpdatedState(onShow)
    LaunchedEffect(message) {
        if (message != null) {
            snack.show(message)
            shown()
        }
    }
}

/** 探す画面で「このソースの記事だけ見る」を選んだら、戻ったホームを絞る */
@Composable
private fun ShowSource(
    source: HomeFilter.BySource?,
    onConsume: () -> Unit,
    show: (HomeFilter) -> Unit,
) {
    val consume by rememberUpdatedState(onConsume)
    val apply by rememberUpdatedState(show)
    LaunchedEffect(source) {
        if (source != null) {
            apply(source)
            consume()
        }
    }
}
