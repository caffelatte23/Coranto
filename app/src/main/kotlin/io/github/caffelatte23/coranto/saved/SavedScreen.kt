package io.github.caffelatte23.coranto.saved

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.faceColors
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.Face
import io.github.caffelatte23.coranto.home.FaceShape
import io.github.caffelatte23.coranto.home.aboutMinutes
import io.github.caffelatte23.coranto.home.settle
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.face
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.SavedSwipe
import io.github.caffelatte23.coranto.ui.Swipes

private const val GROUP = 3

/** [onOpen] には、開いた記事と、「次の記事へ」で進む並びを渡す */
@Composable
fun SavedScreen(
    state: SavedState,
    onOpen: (Long, List<Long>) -> Unit,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
) {
    var done by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    val cards = if (done) state.done else state.quick + state.long
    val open: (Long) -> Unit = { id -> onOpen(id, cards.map { it.id }) }
    Column(modifier.fillMaxSize()) {
        BasicText(
            stringResource(R.string.nav_saved),
            Modifier.padding(start = 16.dp, top = 6.dp).semantics { heading() },
            CorantoTheme.type.logo.copy(
                color = CorantoTheme.colors.ink,
                fontSize = 28.sp,
                letterSpacing = (-0.02).em,
            ),
        )
        Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(24.dp)) {
            Tab(stringResource(R.string.saved_todo), !done, { done = false })
            Tab(stringResource(R.string.saved_done), done, { done = true })
        }
        Hairline()
        holder.SaveableStateProvider(done) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).settle(cards.size, y = 6)) {
                when {
                    cards.isEmpty() -> item { Empty(done) }
                    done -> done(state.done, open, swipes)
                    else -> todo(state, open, swipes)
                }
            }
        }
    }
}

@Composable
private fun Tab(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(
        modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .selectable(selected, role = Role.Tab, onClick = onSelect),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            label,
            Modifier.padding(vertical = 13.dp),
            (if (selected) CorantoTheme.type.tile else CorantoTheme.type.meta)
                .copy(color = if (selected) colors.ink else colors.mut, fontSize = 15.sp, lineHeight = 22.sp),
        )
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (selected) colors.co else colors.bg))
    }
}

@Composable
private fun Empty(
    done: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            stringResource(if (done) R.string.saved_empty_done else R.string.saved_empty_todo),
            Modifier.padding(bottom = 8.dp),
            CorantoTheme.type.section.copy(color = colors.ink, textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(if (done) R.string.saved_empty_done_hint else R.string.saved_empty_todo_hint),
            style =
                CorantoTheme.type.meta.copy(
                    color = colors.mut,
                    fontSize = 14.sp,
                    lineHeight = 1.7.em,
                    textAlign = TextAlign.Center,
                ),
        )
    }
}

private fun LazyListScope.done(
    cards: List<ArticleCard>,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
) {
    items(cards, key = { it.id }) {
        Saved(it, FaceShape.Wide, onOpen, stringResource(R.string.saved_read), swipes, Modifier.row())
    }
    item { Box(Modifier.height(24.dp)) }
}

private fun LazyListScope.todo(
    state: SavedState,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
) {
    if (state.quick.isNotEmpty()) {
        item { Section(stringResource(R.string.saved_quick), Modifier.padding(start = 16.dp, top = 18.dp)) }
        items(state.quick.chunked(GROUP), key = { it.first().id }) { Group(it, onOpen, swipes) }
        item { Box(Modifier.height(24.dp)) }
    }
    val first = state.long.firstOrNull()
    if (first != null) {
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(CorantoTheme.colors.ink))
                Section(stringResource(R.string.saved_long), Modifier.padding(top = 12.dp, bottom = 12.dp))
                Saved(first, FaceShape.Hero, onOpen, aboutMinutes(first), swipes)
            }
        }
        items(state.long.drop(1), key = { it.id }) {
            Saved(it, FaceShape.Wide, onOpen, aboutMinutes(it), swipes, Modifier.row())
        }
        item { Box(Modifier.height(24.dp)) }
    }
    item {
        BasicText(
            stringResource(R.string.saved_note),
            Modifier.fillMaxWidth().background(CorantoTheme.colors.band).padding(horizontal = 16.dp, vertical = 14.dp),
            CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, fontSize = 13.sp, lineHeight = 20.sp),
        )
    }
}

private fun Modifier.row() = padding(start = 16.dp, end = 16.dp, top = 14.dp)

@Composable
private fun Section(
    title: String,
    modifier: Modifier = Modifier,
) {
    BasicText(
        title,
        modifier.semantics { heading() },
        CorantoTheme.type.section.copy(color = CorantoTheme.colors.ink, fontSize = 20.sp),
    )
}

@Composable
private fun Saved(
    card: ArticleCard,
    shape: FaceShape,
    onOpen: (Long) -> Unit,
    note: String,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    color: Int = faceColors(listOf(card.id)).single(),
) {
    SavedSwipe(card, swipes, modifier) {
        Face(card, shape, CorantoTheme.colors.face(color), { onOpen(card.id) }, it, note = note)
    }
}

/** 5分で読める棚は3件ずつ組む。3件は縦長と小2つ、2件は縦長2つ、1件は横長 */
@Composable
private fun Group(
    cards: List<ArticleCard>,
    onOpen: (Long) -> Unit,
    swipes: Swipes?,
) {
    if (cards.size == 1) {
        Saved(cards[0], FaceShape.Wide, onOpen, aboutMinutes(cards[0]), swipes, Modifier.row())
        return
    }
    val colors = faceColors(cards.map { it.id })
    Row(Modifier.row().height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
        val side = Modifier.weight(1f).fillMaxHeight()

        @Composable
        fun Tile(
            index: Int,
            shape: FaceShape,
            modifier: Modifier = Modifier,
        ) = Saved(cards[index], shape, onOpen, aboutMinutes(cards[index]), swipes, modifier, colors[index])

        Box(side, propagateMinConstraints = true) { Tile(0, FaceShape.Tall, Modifier) }
        if (cards.size == GROUP) {
            Column(side, Arrangement.spacedBy(10.dp)) {
                Tile(1, FaceShape.Small, Modifier.fillMaxWidth())
                Tile(2, FaceShape.Small, Modifier.fillMaxWidth().weight(1f))
            }
        } else {
            Box(side, propagateMinConstraints = true) { Tile(1, FaceShape.Tall, Modifier) }
        }
    }
}
