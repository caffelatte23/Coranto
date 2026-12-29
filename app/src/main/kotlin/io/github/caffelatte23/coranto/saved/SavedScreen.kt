package io.github.caffelatte23.coranto.saved

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.FeedLine
import io.github.caffelatte23.coranto.home.aboutMinutes
import io.github.caffelatte23.coranto.home.settle
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.RowMenu
import io.github.caffelatte23.coranto.ui.SectionLabel
import io.github.caffelatte23.coranto.ui.Segments
import io.github.caffelatte23.coranto.ui.pressable

@Composable
fun SavedScreen(
    state: SavedState,
    onOpen: (ArticleCard) -> Unit,
    modifier: Modifier = Modifier,
    menu: RowMenu? = null,
) {
    var done by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    val cards = if (done) state.done else state.quick + state.long
    Column(modifier.fillMaxSize()) {
        BasicText(
            stringResource(R.string.nav_saved),
            Modifier.padding(start = 16.dp, top = 4.dp).semantics { heading() },
            CorantoTheme.type.title.copy(color = CorantoTheme.colors.ink),
        )
        Segments(
            listOf(stringResource(R.string.saved_todo), stringResource(R.string.saved_done)),
            selected = if (done) 1 else 0,
            onSelect = { done = it == 1 },
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        holder.SaveableStateProvider(done) {
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    // 横に動かした指を受け取る。受けないと、離したときに行を押したことになる
                    .draggable(rememberDraggableState {}, Orientation.Horizontal)
                    .settle(cards.size, y = 6),
            ) {
                when {
                    cards.isEmpty() -> item { Empty(done) }
                    done -> rows(state.done, onOpen, menu)
                    else -> todo(state, onOpen, menu)
                }
            }
        }
    }
}

@Composable
private fun Empty(
    done: Boolean,
    modifier: Modifier = Modifier,
) {
    BasicText(
        stringResource(if (done) R.string.saved_empty_done else R.string.saved_empty_todo),
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 72.dp),
        CorantoTheme.type.meta.copy(
            color = CorantoTheme.colors.mut,
            fontSize = 14.sp,
            lineHeight = 1.7.em,
            textAlign = TextAlign.Center,
        ),
    )
}

private fun LazyListScope.todo(
    state: SavedState,
    onOpen: (ArticleCard) -> Unit,
    menu: RowMenu?,
) {
    section(R.string.saved_quick, state.quick, onOpen, menu)
    section(R.string.saved_long, state.long, onOpen, menu)
    item {
        BasicText(
            stringResource(R.string.saved_note),
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, fontSize = 13.sp, lineHeight = 20.sp),
        )
    }
}

// 見出しにはキーを付けない。付けると、上に区分が増えたときに一覧が見出しを追って動く
private fun LazyListScope.section(
    title: Int,
    cards: List<ArticleCard>,
    onOpen: (ArticleCard) -> Unit,
    menu: RowMenu?,
) {
    if (cards.isEmpty()) return
    item {
        SectionLabel(
            stringResource(title),
            Modifier.padding(horizontal = 16.dp),
            stringResource(R.string.sources_count, cards.size),
        )
    }
    rows(cards, onOpen, menu)
}

private fun LazyListScope.rows(
    cards: List<ArticleCard>,
    onOpen: (ArticleCard) -> Unit,
    menu: RowMenu?,
) {
    itemsIndexed(cards, key = { _, card -> card.id }) { index, card ->
        Column(Modifier.padding(horizontal = 16.dp)) {
            if (index > 0) Hairline()
            // この一覧はすべて保存した記事なので、「保存済み」は出さない
            FeedLine(
                card.copy(savedAt = null),
                Modifier.pressable(card, menu) { onOpen(card) },
                time = aboutMinutes(card),
            )
        }
    }
}
