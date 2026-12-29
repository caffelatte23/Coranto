package io.github.caffelatte23.coranto.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.FeedLine
import io.github.caffelatte23.coranto.home.aboutMinutes
import io.github.caffelatte23.coranto.home.settle
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.RowMenu
import io.github.caffelatte23.coranto.ui.SavedSwipe
import io.github.caffelatte23.coranto.ui.Swipes
import io.github.caffelatte23.coranto.ui.pressable

@Composable
fun SavedScreen(
    state: SavedState,
    onOpen: (ArticleCard) -> Unit,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    menu: RowMenu? = null,
) {
    var done by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    val cards = if (done) state.done else state.quick + state.long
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
                    done -> done(state.done, onOpen, swipes, menu)
                    else -> todo(state, onOpen, swipes, menu)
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
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (selected) colors.ink else colors.bg))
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
    onOpen: (ArticleCard) -> Unit,
    swipes: Swipes?,
    menu: RowMenu?,
) {
    items(cards, key = { it.id }) { Saved(it, onOpen, stringResource(R.string.saved_read), swipes, menu) }
}

private fun LazyListScope.todo(
    state: SavedState,
    onOpen: (ArticleCard) -> Unit,
    swipes: Swipes?,
    menu: RowMenu?,
) {
    if (state.quick.isNotEmpty()) {
        item { Section(stringResource(R.string.saved_quick)) }
        items(state.quick, key = { it.id }) { Saved(it, onOpen, aboutMinutes(it), swipes, menu) }
    }
    if (state.long.isNotEmpty()) {
        item { Section(stringResource(R.string.saved_long)) }
        items(state.long, key = { it.id }) { Saved(it, onOpen, aboutMinutes(it), swipes, menu) }
    }
    item {
        BasicText(
            stringResource(R.string.saved_note),
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, fontSize = 13.sp, lineHeight = 20.sp),
        )
    }
}

@Composable
private fun Section(
    title: String,
    modifier: Modifier = Modifier,
) {
    BasicText(
        title,
        modifier.padding(start = 16.dp, top = 18.dp).semantics { heading() },
        CorantoTheme.type.section.copy(color = CorantoTheme.colors.ink, fontSize = 20.sp),
    )
}

@Composable
private fun Saved(
    card: ArticleCard,
    onOpen: (ArticleCard) -> Unit,
    note: String,
    swipes: Swipes?,
    menu: RowMenu?,
) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        SavedSwipe(card, swipes, announce = menu == null) {
            // この一覧はすべて保存した記事なので、「保存済み」は出さない
            FeedLine(card.copy(savedAt = null), it.pressable(card, menu) { onOpen(card) }) {
                if (note.isNotEmpty()) {
                    BasicText(note, style = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut))
                }
            }
        }
        Hairline()
    }
}
