package io.github.caffelatte23.coranto.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.node.Ref
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.FeedRow
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.HomeSwipe
import io.github.caffelatte23.coranto.ui.RowMenu
import io.github.caffelatte23.coranto.ui.Swipes
import io.github.caffelatte23.coranto.ui.pressable
import kotlinx.coroutines.launch

/** 選んだ分野は、プロセスが作り直されても戻す。ソースでの絞り込みは、×と端末の戻るで分野に戻る */
@Composable
fun Home(
    state: HomeState,
    onShow: (HomeFilter) -> Unit,
    now: Long,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    onSettings: () -> Unit = {},
    onRefresh: () -> Unit = {},
    menu: RowMenu? = null,
    onRestore: (HomeFilter) -> Unit = onShow,
    onSearch: () -> Unit = {},
) {
    var topic by rememberSaveable { mutableStateOf("") }
    val leave = { onShow(filterOf(topic)) }
    val restore by rememberUpdatedState(onRestore)
    LaunchedEffect(Unit) { if (state.filter == HomeFilter.All) restore(filterOf(topic)) }
    BackHandler(state.filter is HomeFilter.BySource, leave)
    HomeScreen(
        state,
        onShow = {
            topic = (it as? HomeFilter.ByTopic)?.topic?.name.orEmpty()
            onShow(it)
        },
        onOpen = onOpen,
        swipes = swipes,
        modifier = modifier,
        now = now,
        onLeaveSource = leave,
        onSettings = onSettings,
        onRefresh = onRefresh,
        onSearch = onSearch,
        menu = menu,
    )
}

private fun filterOf(topic: String): HomeFilter =
    Topic.entries.find { it.name == topic }?.let(HomeFilter::ByTopic) ?: HomeFilter.All

@Composable
fun HomeScreen(
    state: HomeState,
    onShow: (HomeFilter) -> Unit,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    onLeaveSource: () -> Unit = {},
    onSettings: () -> Unit = {},
    onRefresh: () -> Unit = {},
    menu: RowMenu? = null,
    onSearch: () -> Unit = {},
) {
    // 読み込み前に並べると、戻したスクロール位置が先頭に切り詰められる
    if (!state.loaded) return
    val holder = rememberSaveableStateHolder()
    val chipScroll = rememberScrollState()
    val side = if (rememberForward(state)) SIDE else -SIDE
    val key = state.filter.toString()
    val moved = Modifier.settle(key, x = side)
    // 画面の外に出たカードが戻っても、高さが変わらないように覚える
    val broken = remember(state.rows) { mutableStateListOf<Long>() }
    PullRefresh(state.refreshing, onRefresh, modifier.fillMaxSize()) { refreshingRow ->
        holder.SaveableStateProvider(key) {
            // 分野ごとに、スクロールした位置を残す
            val list = rememberLazyListState()
            KeepUp(list, state.rows)
            LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 24.dp)) {
                item("header") {
                    Column {
                        Header(onSettings, onRefresh)
                        SearchEntry(onSearch)
                    }
                }
                item("refreshing") { refreshingRow() }
                stickyHeader("filter") { FilterBar(state, onShow, onLeaveSource, chipScroll) }
                if (state.rows.isEmpty()) item("empty") { Empty(state) }
                itemsIndexed(state.rows, { _, row -> row.item.id }) { index, row ->
                    val card = state.cards.getValue(row.item.id)
                    // 届いた記事だけを浮かび上がらせる。位置まで動かすと、引く指に一覧が遅れる
                    val arrive = Modifier.animateItem(tween(ARRIVE), placementSpec = null, fadeOutSpec = null)
                    Column(arrive.then(moved).padding(horizontal = 16.dp)) {
                        val large = row is FeedRow.Card
                        // 行のあとのカードは、区切りの線のあとを空ける
                        if (large && state.rows.getOrNull(index - 1) is FeedRow.Line) {
                            Hairline()
                            Spacer(Modifier.height(22.dp))
                        }
                        if (!large) Hairline()
                        HomeSwipe(card, swipes, announce = menu == null) {
                            if (large) {
                                FeedCard(
                                    card,
                                    broken = card.id in broken,
                                    onImageError = { broken += card.id },
                                    onOpen = { onOpen(card.id) },
                                    modifier = it,
                                    now = now,
                                    menu = menu,
                                )
                            } else {
                                FeedLine(card, it.pressable(card, menu) { onOpen(card.id) }, now)
                            }
                        }
                        if (large) Spacer(Modifier.height(22.dp))
                    }
                }
            }
        }
    }
}

/** 先頭の記事が見えている間に記事が前に足されたら、一番上へ動かす。読み進めていれば動かさない */
@Composable
private fun KeepUp(
    list: LazyListState,
    rows: List<FeedRow>,
) {
    val scope = rememberCoroutineScope()
    val before = remember { Ref<List<FeedRow>>() }
    // 新しい並びを置く前に動くので、ここで読むのは置き換える前の位置
    SideEffect {
        val old = before.value
        before.value = rows
        if (old == null || old === rows) return@SideEffect
        val at = list.firstVisibleItemIndex
        if (at <= HEADERS) {
            val arrived = old.firstOrNull()?.item?.id != rows.firstOrNull()?.item?.id
            if (arrived) scope.launch { list.animateScrollToItem(0) }
        } else {
            val id = old.getOrNull(at - HEADERS)?.item?.id
            val moved = rows.indexOfFirst { it.item.id == id } + HEADERS - at
            // 一覧がキーで追えるのは近くの項目だけなので、大きくずれるときは位置を指定する
            if (moved > NEARBY) list.requestScrollToItem(at + moved, list.firstVisibleItemScrollOffset)
        }
    }
}

@Composable
private fun FilterBar(
    state: HomeState,
    onShow: (HomeFilter) -> Unit,
    onLeaveSource: () -> Unit,
    chipScroll: ScrollState,
) {
    val filter = state.filter
    if (filter is HomeFilter.BySource) {
        SourceFilterBar(filter.title, onLeaveSource)
    } else {
        TopicChips(state.topics, filter, onShow, chipScroll)
    }
}

@Composable
private fun Header(
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
) {
    val refresh = stringResource(R.string.home_refresh)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            stringResource(R.string.app_name),
            Modifier.weight(1f).padding(start = 16.dp).semantics {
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
            CorantoTheme.type.title.copy(color = CorantoTheme.colors.ink),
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
private fun Empty(state: HomeState) {
    val message =
        when {
            state.firstFetching -> R.string.refreshing
            state.filter is HomeFilter.ByTopic -> R.string.home_empty_topic
            state.offline -> R.string.home_offline
            else -> R.string.home_empty
        }
    BasicText(
        stringResource(message),
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        CorantoTheme.type.meta.copy(
            color = CorantoTheme.colors.mut,
            fontSize = CorantoTheme.type.button.fontSize,
            lineHeight = 1.8.em,
            textAlign = TextAlign.Center,
        ),
    )
}

private const val SIDE = 16
private const val ARRIVE = 300
private const val NEARBY = 50

/** 一覧の中で記事の前にある項目（題字、更新中の行、分野のチップ）の数。先頭の記事の番号でもある */
private const val HEADERS = 3

/** 右の分野へ移ったか。一覧が入ってくる向きを決める */
@Composable
private fun rememberForward(state: HomeState): Boolean {
    val filter = state.filter
    val at = if (filter is HomeFilter.ByTopic) state.topics.indexOf(filter.topic) + 1 else 0
    val last = remember { mutableIntStateOf(at) }
    return remember(at) { (at >= last.intValue).also { last.intValue = at } }
}

/** 探す画面への入り口。見た目は 46dp、押せる範囲は 48dp */
@Composable
private fun SearchEntry(
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Box(
        modifier
            // 大きい文字でもチップとくっつかないように空ける
            .padding(bottom = 4.dp)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onSearch)
            .padding(start = 16.dp, end = 16.dp, top = 1.dp, bottom = 1.dp),
        propagateMinConstraints = true,
    ) {
        Row(
            Modifier
                .heightIn(min = 46.dp)
                .background(colors.field, RoundedCornerShape(23.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_search), null, colorFilter = ColorFilter.tint(colors.mut))
            BasicText(
                stringResource(R.string.search_entry),
                style = CorantoTheme.type.meta.copy(color = colors.mut, fontSize = 14.5.sp, lineHeight = 20.sp),
            )
        }
    }
}
