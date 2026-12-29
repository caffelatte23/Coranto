package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 分野のチップ。見た目は 36dp、押せる範囲は 48dp */
@Composable
fun TopicChips(
    topics: List<Topic>,
    selected: HomeFilter,
    onSelect: (HomeFilter) -> Unit,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.bg)
            .horizontalScroll(scroll)
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        (listOf(HomeFilter.All) + topics.map(HomeFilter::ByTopic)).forEach { filter ->
            val on = filter == selected
            val label =
                if (filter is HomeFilter.ByTopic) filter.topic.label else stringResource(R.string.chip_all)
            val shape = RoundedCornerShape(18.dp)
            Box(
                Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .selectable(on, role = Role.Tab) { onSelect(filter) },
                Alignment.Center,
            ) {
                BasicText(
                    label,
                    Modifier
                        .background(if (on) colors.ink else Color.Transparent, shape)
                        .border(1.dp, if (on) colors.ink else colors.hair, shape)
                        .padding(horizontal = 14.dp)
                        // 和文と欧文でベースラインがずれないように、上端からの距離で置く（合わせて 36）
                        .paddingFromBaseline(top = 23.sp, bottom = 13.sp),
                    (if (on) CorantoTheme.type.label else CorantoTheme.type.meta)
                        .copy(color = if (on) colors.bg else colors.ink, fontSize = 13.5.sp, lineHeight = 20.sp),
                    softWrap = false,
                )
            }
        }
    }
}

/** ソースで絞っている間は、チップの代わりに出す */
@Composable
fun SourceFilterBar(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Box(modifier.fillMaxWidth().background(colors.bg).padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
        Row(
            Modifier.background(colors.field, RoundedCornerShape(12.dp)).padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                stringResource(R.string.filter_source, title),
                Modifier.weight(1f).padding(vertical = 8.dp),
                CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 13.5.sp),
            )
            val close = stringResource(R.string.filter_close)
            Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClose), Alignment.Center) {
                Image(painterResource(R.drawable.ic_close), close, colorFilter = ColorFilter.tint(colors.ink))
            }
        }
    }
}
