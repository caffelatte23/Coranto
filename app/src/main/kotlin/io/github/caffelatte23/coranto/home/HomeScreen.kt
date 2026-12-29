package io.github.caffelatte23.coranto.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.FeedRow
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.HomeSwipe
import io.github.caffelatte23.coranto.ui.Swipes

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
) {
    var topic by rememberSaveable { mutableStateOf("") }
    val leave = { onShow(filterOf(topic)) }
    LaunchedEffect(Unit) { if (state.filter == HomeFilter.All) leave() }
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
) {
    // 読み込み前に並べると、戻したスクロール位置が先頭に切り詰められる
    if (!state.loaded) return
    val holder = rememberSaveableStateHolder()
    val chipScroll = rememberScrollState()
    val press = rememberPress(state.refreshing, onRefresh)
    val side = if (rememberForward(state)) SIDE else -SIDE
    val key = state.filter.toString()
    val moved = Modifier.settle(key, x = side)
    // 画面の外に出たカードが戻っても、高さが変わらないように覚える
    val broken = remember(state.rows) { mutableStateListOf<Long>() }
    holder.SaveableStateProvider(key) {
        // 分野ごとに、スクロールした位置を残す
        val list = rememberLazyListState()
        LazyColumn(modifier.fillMaxSize().nestedScroll(press), list, PaddingValues(bottom = 24.dp)) {
            item("header") { Header(onSettings, onRefresh) }
            stickyHeader("filter") {
                val filter = state.filter
                if (filter is HomeFilter.BySource) {
                    SourceFilterBar(filter.title, onLeaveSource)
                } else {
                    TopicChips(state.topics, filter, onShow, chipScroll)
                }
            }
            item("press") { PressPanel(press, state.refreshing) }
            if (state.rows.isEmpty()) item("empty") { Empty(state) }
            itemsIndexed(state.rows, { _, row -> row.item.id }) { index, row ->
                val card = state.cards.getValue(row.item.id)
                val nudge = if (index == 0 && swipes != null) Modifier.nudged(swipes) else Modifier
                Column(nudge.then(moved).padding(horizontal = 16.dp)) {
                    val large = row is FeedRow.Card
                    // 行のあとのカードは、区切りの線のあとを空ける
                    if (large && state.rows.getOrNull(index - 1) is FeedRow.Line) {
                        Hairline()
                        Spacer(Modifier.height(22.dp))
                    }
                    if (!large) Hairline()
                    HomeSwipe(card, swipes) {
                        if (large) {
                            FeedCard(
                                card,
                                broken = card.id in broken,
                                onImageError = { broken += card.id },
                                onOpen = { onOpen(card.id) },
                                modifier = it,
                                now = now,
                            )
                        } else {
                            FeedLine(card, it.clickable(role = Role.Button) { onOpen(card.id) }, now)
                        }
                    }
                    if (large) Spacer(Modifier.height(22.dp))
                }
            }
        }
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
            state.firstFetching -> R.string.sources_fetching
            state.filter is HomeFilter.ByTopic -> R.string.home_empty_topic
            state.offline -> R.string.sources_network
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

private fun Modifier.nudged(swipes: Swipes) =
    offset {
        IntOffset(
            swipes.nudge.value.dp
                .roundToPx(),
            0,
        )
    }

/** 右の分野へ移ったか。一覧が入ってくる向きを決める */
@Composable
private fun rememberForward(state: HomeState): Boolean {
    val filter = state.filter
    val at = if (filter is HomeFilter.ByTopic) state.topics.indexOf(filter.topic) + 1 else 0
    val last = remember { mutableIntStateOf(at) }
    return remember(at) { (at >= last.intValue).also { last.intValue = at } }
}
