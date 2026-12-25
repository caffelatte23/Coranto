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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caffelatte23.coranto.core.items
import io.github.caffelatte23.coranto.home.Home
import io.github.caffelatte23.coranto.home.HomeRefresh
import io.github.caffelatte23.coranto.home.HomeViewModel
import io.github.caffelatte23.coranto.home.page
import io.github.caffelatte23.coranto.home.settle
import io.github.caffelatte23.coranto.reader.ReaderLayer
import io.github.caffelatte23.coranto.reader.ReaderStack
import io.github.caffelatte23.coranto.reader.lowered
import io.github.caffelatte23.coranto.reader.paper
import io.github.caffelatte23.coranto.reader.rememberReaderMotion
import io.github.caffelatte23.coranto.saved.SavedScreen
import io.github.caffelatte23.coranto.saved.SavedViewModel
import io.github.caffelatte23.coranto.sources.SourceActions
import io.github.caffelatte23.coranto.sources.SourcesScreen
import io.github.caffelatte23.coranto.sources.SourcesViewModel
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.FlyState
import io.github.caffelatte23.coranto.ui.FlyToSaved
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.SnackHost
import io.github.caffelatte23.coranto.ui.SnackState
import io.github.caffelatte23.coranto.ui.Swipes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 記事のボタンの文字の行の高さ（文字の大きさに対する割合） */
private const val LINE = 1.42f

// 選択中の印の幅。項目の 30%〜70%
private const val BAR = 0.4f

private const val WAIT = 700L

@Composable
fun MainScreen(
    container: Container,
    onAddSource: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    home: HomeViewModel = homeViewModel(container),
    tap: Incoming.Tap? = null,
    onConsume: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    val holder = rememberSaveableStateHolder()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val motion = rememberReaderMotion(rememberSaveable(saver = ReaderStack.Saver) { ReaderStack() })
    motion.OpenNotice(tap, container, home.state, onConsume) { tab = MainTab.Home }
    val reading = motion.stack.pages.isNotEmpty()
    BackHandler(tab != MainTab.Home && !reading) { tab = MainTab.Home }
    val snack = remember { SnackState() }
    val swipes = remember(container, snack) { Swipes(container.actions, snack, FlyState()) }
    // ホーム以外のタブを見ている間は「離れた」と数えないので、ここで見る
    LifecycleStartEffect(Unit) {
        now = System.currentTimeMillis()
        home.onStart(now, motion.stack.pages.isNotEmpty())
        onStopOrDispose { home.onStop(System.currentTimeMillis()) }
    }

    val fetching = firstFetching(container, reading, home::rebuild)

    Box(modifier.fillMaxSize().onSizeChanged { motion.gaze.screen = it.toSize() }) {
        // 記事の下に隠れた紙面は、読み上げない
        val hidden = if (reading && !motion.closing) Modifier.clearAndSetSemantics {} else Modifier
        Column(hidden.fillMaxSize().background(CorantoTheme.colors.bg).safeDrawingPadding()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .paper(motion)
                    .settle(tab, y = 6),
            ) {
                holder.SaveableStateProvider(tab) {
                    when (tab) {
                        MainTab.Home -> {
                            val state by home.state.collectAsStateWithLifecycle()
                            if (state.blocks.isNotEmpty()) FirstHint(container, swipes)
                            Message(state.message, snack, home::messageShown)
                            Home(
                                state.copy(firstFetching = fetching),
                                home::select,
                                now,
                                onSettings = onSettings,
                                swipes = swipes,
                                onRefresh = home::refresh,
                                onShowAll = { tab = MainTab.Saved },
                                onOpen = { motion.open(state.page(it)) },
                            )
                        }

                        MainTab.Saved -> {
                            SavedRoute(container, swipes, motion::open)
                        }

                        MainTab.Sources -> {
                            SourcesRoute(container, onAddSource)
                        }
                    }
                }
            }
            BottomNav(tab, swipes.fly, onSelect = { tab = it }, Modifier.lowered(motion))
        }
        FlyToSaved(swipes.fly)
        if (reading) ReaderLayer(motion, container, snack)
        BottomSnack(snack, reading, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun SavedRoute(
    container: Container,
    swipes: Swipes,
    onOpen: (Long, List<Long>) -> Unit,
    model: SavedViewModel = viewModel { SavedViewModel(container.db.articleDao()) },
) {
    val state by model.state.collectAsStateWithLifecycle()
    state?.let { SavedScreen(it, onOpen, swipes = swipes) }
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
    fly: FlyState,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier) {
        Hairline()
        Row(Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Min)) {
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
                        .heightIn(min = 57.dp)
                        .then(if (tab == MainTab.Saved) Modifier.flyTarget(fly) else Modifier)
                        .selectable(on, role = Role.Tab) { onSelect(tab) },
                    Alignment.Center,
                ) {
                    BasicText(
                        stringResource(label),
                        style =
                            (if (on) CorantoTheme.type.tile else CorantoTheme.type.meta).copy(
                                color = if (on) colors.ink else colors.mut,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            ),
                    )
                    if (on) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(BAR)
                                .height(3.dp)
                                .background(colors.co),
                        )
                    }
                }
            }
        }
    }
}

/** 保存した面が飛んでくる先。届くと跳ねる */
private fun Modifier.flyTarget(fly: FlyState) =
    onPlaced { fly.target = it.boundsInRoot() }.offset {
        IntOffset(
            0,
            fly.bounce.value.dp
                .roundToPx(),
        )
    }

/** はじめにの直後は、最初に届いた分だけで組まれるので、取得がすべて終わったら1回だけ組み直す */
@Composable
private fun firstFetching(
    container: Container,
    reading: Boolean,
    onRebuild: () -> Unit,
): Boolean {
    val fetched by container.firstFetch.collectAsStateWithLifecycle()
    val rebuild by rememberUpdatedState(onRebuild)
    LaunchedEffect(fetched, reading) {
        if (fetched == FirstFetch.Finished && !reading) {
            rebuild()
            container.firstFetch.value = FirstFetch.Idle
        }
    }
    return fetched == FirstFetch.Running
}

/** 紙面が出たら、左右に動かせることを1回だけ知らせて、一番上の面を揺らす */
@Composable
private fun FirstHint(
    container: Container,
    swipes: Swipes,
) {
    val show by container.showHint.collectAsStateWithLifecycle()
    if (!show) return
    val text = stringResource(R.string.swipe_hint)
    LaunchedEffect(swipes) {
        delay(WAIT)
        swipes.snack.show(text)
        swipes.wiggle()
        container.showHint.value = false
    }
}

@Composable
private fun homeViewModel(container: Container): HomeViewModel =
    viewModel {
        val app = checkNotNull(this[APPLICATION_KEY])
        val refresh =
            HomeRefresh(container.db.sourceDao(), { onFetched ->
                // まとめと片付けは、画面を閉じても続ける
                container.scope.launch { container.syncRunner.run { onFetched() } }.join()
            }, { id, count -> app.getString(id, count) })
        HomeViewModel(container.db.articleDao(), container.settingStore.settings, refresh, container.db.digestDao())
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

/** 記事のフッターと下のメニューにかからない高さに出す */
@Composable
private fun BottomSnack(
    snack: SnackState,
    reading: Boolean,
    modifier: Modifier = Modifier,
) {
    // 記事のボタンは、大きい文字では2行になって高くなる
    // 大きい文字は sp が比例して伸びないので、1行分ずつ換算する
    val buttons =
        with(LocalDensity.current) {
            max(
                52.dp,
                CorantoTheme.type.tile.fontSize
                    .toDp() * 2 * LINE,
            )
        }
    val above = if (reading) buttons + 32.dp else 70.dp
    SnackHost(snack, modifier.safeDrawingPadding().padding(start = 12.dp, end = 12.dp, bottom = above))
}
