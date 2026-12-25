package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Block
import io.github.caffelatte23.coranto.core.Item
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.core.faceColors
import io.github.caffelatte23.coranto.core.items
import io.github.caffelatte23.coranto.reader.revealing
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.face
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.HomeSwipe
import io.github.caffelatte23.coranto.ui.Swipes

/** 選んだタブは、プロセスが作り直されても戻す */
@Composable
fun Home(
    state: HomeState,
    onSelect: (HomeTab) -> Unit,
    now: Long,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    onShowAll: () -> Unit = {},
    onSettings: () -> Unit = {},
    onRefresh: () -> Unit = {},
) {
    var saved by rememberSaveable { mutableStateOf(HomeTab.Top.key) }
    LaunchedEffect(saved, onSelect) { onSelect(tabOf(saved)) }
    HomeScreen(
        state,
        onSelect = { saved = it.key },
        onOpen = onOpen,
        modifier = modifier,
        now = now,
        onShowAll = onShowAll,
        onSettings = onSettings,
        onRefresh = onRefresh,
        swipes = swipes,
    )
}

private val HomeTab.key: String
    get() =
        when (this) {
            HomeTab.Top -> "top"
            HomeTab.Fresh -> "fresh"
            is HomeTab.ByTopic -> topic.name
        }

private fun tabOf(key: String): HomeTab =
    Topic.entries.find { it.name == key }?.let(HomeTab::ByTopic)
        ?: if (key == HomeTab.Fresh.key) HomeTab.Fresh else HomeTab.Top

@Composable
fun HomeScreen(
    state: HomeState,
    onSelect: (HomeTab) -> Unit,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    onShowAll: () -> Unit = {},
    onSettings: () -> Unit = {},
    onRefresh: () -> Unit = {},
) {
    // 読み込み前に並べると、戻したスクロール位置が先頭に切り詰められる
    if (state.tabs.isEmpty()) return
    val holder = rememberSaveableStateHolder()
    val tabScroll = rememberScrollState()
    val press = rememberPress(state.refreshing, onRefresh)
    val entrance = rememberEntrance(state.blocks.isNotEmpty())
    val order = state.blocks.flatMap { it.items }.map { it.id }
    val side = if (rememberForward(state)) SIDE else -SIDE
    val moved = Modifier.settle(state.tab.key, x = side)
    holder.SaveableStateProvider(state.tab.key) {
        // 分野ごとに、スクロールした位置を残す
        val list = rememberLazyListState()
        // ロゴ・分野・刷る帯・届いた記事・余白の次から、紙面が並ぶ
        val faces =
            modifier.fillMaxSize().nestedScroll(press).revealing(list) { id ->
                val index = state.blocks.indexOfFirst { block -> block.items.any { it.id == id } }
                if (index < 0) index else index + HEADER
            }
        LazyColumn(faces, list, PaddingValues(bottom = 28.dp)) {
            item { Logo(onSettings, onRefresh) }
            stickyHeader { Tabs(state.tabs, state.tab, onSelect, tabScroll) }
            item { PressPanel(press, state.refreshing) }
            item { Spacer(Modifier.height(14.dp)) }
            item {
                Arrived(
                    state,
                    Modifier.then(moved).fedIn(
                        state.arrived.joinToString {
                            it.items
                                .first()
                                .id
                                .toString()
                        },
                    ),
                ) {
                    BlockView(it, state, onOpen, now, swipes)
                }
            }
            if (state.blocks.isEmpty()) item { Empty(state.firstFetching) }
            itemsIndexed(state.blocks) { index, block ->
                // 棚は地の色を画面の端まで敷く
                if (block == Block.Shelf && state.shelf.isNotEmpty()) {
                    Shelf(state.shelf, onOpen, onShowAll)
                    return@itemsIndexed
                }
                val nudge = if (index == 0 && swipes != null) Modifier.nudged(swipes) else Modifier
                Box(nudge.then(moved).padding(horizontal = 16.dp)) {
                    if (state.tab == HomeTab.Fresh && block is Block.Headline) {
                        val card = state.cards.getValue(block.item.id)
                        Column {
                            HomeSwipe(card, swipes, entrance(index)) { FreshRow(card, { onOpen(card.id) }, now, it) }
                            Hairline()
                        }
                    } else {
                        BlockView(block, state, onOpen, now, swipes) { entrance(order.indexOf(it)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockView(
    block: Block,
    state: HomeState,
    onOpen: (Long) -> Unit,
    now: Long,
    swipes: Swipes?,
    entrance: (Long) -> Modifier = { Modifier },
) {
    val colors = CorantoTheme.colors

    @Composable
    fun Tile(
        item: Item,
        shape: FaceShape,
        color: Int,
        modifier: Modifier = Modifier,
    ) {
        if (item.digest) {
            DigestFace(item.title, { onOpen(item.id) }, modifier.then(entrance(item.id)))
            return
        }
        val card = state.cards.getValue(item.id)
        HomeSwipe(card, swipes, modifier.then(entrance(item.id))) {
            Face(card, shape, colors.face(color), { onOpen(card.id) }, it, now)
        }
    }

    @Composable
    fun Single(
        item: Item,
        shape: FaceShape,
        top: Dp,
    ) = Tile(item, shape, faceColors(listOf(item.id)).single(), Modifier.padding(top = top))

    @Composable
    fun Beside(content: @Composable (Modifier) -> Unit) {
        Row(
            Modifier.padding(top = 14.dp).height(IntrinsicSize.Min),
            Arrangement.spacedBy(10.dp),
        ) { content(Modifier.weight(1f).fillMaxHeight()) }
    }

    @Composable
    fun Stacked(
        top: Item,
        bottom: Item,
        topColor: Int,
        bottomColor: Int,
        modifier: Modifier = Modifier,
    ) {
        Column(modifier, Arrangement.spacedBy(10.dp)) {
            Tile(top, FaceShape.Small, topColor, Modifier.fillMaxWidth())
            Tile(bottom, FaceShape.Small, bottomColor, Modifier.fillMaxWidth().weight(1f))
        }
    }

    when (block) {
        is Block.Hero -> {
            Single(block.item, FaceShape.Hero, if (block == state.blocks.firstOrNull()) 0.dp else 14.dp)
        }

        is Block.TallLeft -> {
            val (a, b, c) = faceColors(listOf(block.tall.id, block.top.id, block.bottom.id))
            Beside { side ->
                Box(side, propagateMinConstraints = true) { Tile(block.tall, FaceShape.Tall, a) }
                Stacked(block.top, block.bottom, b, c, side)
            }
        }

        is Block.TallRight -> {
            val (a, b, c) = faceColors(listOf(block.top.id, block.bottom.id, block.tall.id))
            Beside { side ->
                Stacked(block.top, block.bottom, a, b, side)
                Box(side, propagateMinConstraints = true) { Tile(block.tall, FaceShape.Tall, c) }
            }
        }

        is Block.Two -> {
            val (a, b) = faceColors(listOf(block.left.id, block.right.id))
            Beside { side ->
                Tile(block.left, FaceShape.Tall, a, side)
                Tile(block.right, FaceShape.Tall, b, side)
            }
        }

        is Block.Wide -> {
            Single(block.item, FaceShape.Wide, 14.dp)
        }

        is Block.Headline -> {
            Single(block.item, FaceShape.Headline, 16.dp)
        }

        // 棚に出す記事がないときは、余白だけを空ける
        Block.Shelf -> {
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Logo(
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
) {
    val refresh = stringResource(R.string.home_refresh)
    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            stringResource(R.string.app_name),
            Modifier.weight(1f).padding(start = 16.dp, top = 6.dp).semantics {
                heading()
                // 引く操作ができない人のための入り口
                customActions =
                    listOf(
                        CustomAccessibilityAction(refresh) {
                            onRefresh()
                            true
                        },
                    )
            },
            CorantoTheme.type.logo.copy(color = CorantoTheme.colors.ink),
        )
        val label = stringResource(R.string.settings_title)
        Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onSettings), Alignment.Center) {
            Image(
                painterResource(R.drawable.ic_settings),
                label,
                colorFilter = ColorFilter.tint(CorantoTheme.colors.ink),
            )
        }
    }
}

@Composable
private fun Tabs(
    tabs: List<HomeTab>,
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    scroll: ScrollState,
) {
    val colors = CorantoTheme.colors
    Column(Modifier.fillMaxWidth().background(colors.bg)) {
        BoxWithConstraints {
            Row(
                Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).padding(horizontal = 16.dp),
                Arrangement.SpaceBetween,
            ) {
                tabs.forEach { tab ->
                    val on = tab == selected
                    val label =
                        when (tab) {
                            HomeTab.Top -> stringResource(R.string.tab_top)
                            HomeTab.Fresh -> stringResource(R.string.tab_fresh)
                            is HomeTab.ByTopic -> tab.topic.label
                        }
                    Column(
                        Modifier
                            .alignByBaseline()
                            .width(IntrinsicSize.Max)
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .selectable(on, role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BasicText(
                            label,
                            Modifier.padding(horizontal = 4.dp, vertical = 14.dp),
                            (if (on) CorantoTheme.type.tile else CorantoTheme.type.meta).copy(
                                color = if (on) colors.ink else colors.mut,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            ),
                            softWrap = false,
                        )
                        Box(Modifier.fillMaxWidth().height(4.dp).background(if (on) colors.co else colors.bg))
                    }
                }
            }
        }
        Hairline()
    }
}

@Composable
private fun Empty(fetching: Boolean) {
    BasicText(
        stringResource(if (fetching) R.string.press_printing else R.string.home_empty),
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 72.dp),
        CorantoTheme.type.section.copy(color = CorantoTheme.colors.ink, textAlign = TextAlign.Center),
    )
}

private const val SIDE = 16
private const val HEADER = 5

private fun Modifier.nudged(swipes: Swipes) =
    offset {
        IntOffset(
            swipes.nudge.value.dp
                .roundToPx(),
            0,
        )
    }

/** 分野を右へ移ったか。紙面が入ってくる向きを決める */
@Composable
private fun rememberForward(state: HomeState): Boolean {
    val at = state.tabs.indexOf(state.tab)
    val last = remember { mutableIntStateOf(at) }
    val forward = remember(at) { (at >= last.intValue).also { last.intValue = at } }
    return forward
}

@Composable
private fun Arrived(
    state: HomeState,
    modifier: Modifier = Modifier,
    block: @Composable (Block) -> Unit,
) {
    if (state.arrived.isEmpty()) return
    Column(modifier.padding(start = 16.dp, end = 16.dp, bottom = 22.dp)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(CorantoTheme.colors.ink))
        BasicText(
            stringResource(R.string.home_arrived),
            Modifier.padding(top = 10.dp, bottom = 12.dp).semantics { heading() },
            CorantoTheme.type.section.copy(color = CorantoTheme.colors.ink),
        )
        state.arrived.forEach { block(it) }
    }
}
