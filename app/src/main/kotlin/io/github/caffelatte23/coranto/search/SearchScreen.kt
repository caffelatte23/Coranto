package io.github.caffelatte23.coranto.search

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.FeedLine
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.RowMenu
import io.github.caffelatte23.coranto.ui.pressable

private val PICTURE = DpSize(96.dp, 66.dp)

/** 届いた記事から探す。探すのは、キーボードの「検索」を押したときだけ */
@Composable
fun SearchScreen(
    state: SearchState,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onOpen: (ArticleCard) -> Unit,
    modifier: Modifier = Modifier,
    menu: RowMenu? = null,
    now: Long = System.currentTimeMillis(),
) {
    val field = rememberTextFieldState()
    val list = rememberLazyListState()
    Column(modifier.fillMaxSize()) {
        SearchBar(field, list, onSearch, onClear, onBack)
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 24.dp)) {
            // いつも置いておくと、中身が変わったことが読み上げに伝わる
            item("note") { Note(state) }
            items(state.cards, key = { it.id }) { card ->
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Hairline()
                    FeedLine(
                        card,
                        Modifier.pressable(card, menu) { onOpen(card) },
                        now,
                        picture = PICTURE,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchBar(
    field: TextFieldState,
    list: LazyListState,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var entered by rememberSaveable { mutableStateOf(false) }
    // 開いたときに1回だけ、キーボードを出す
    LaunchedEffect(Unit) {
        if (!entered) requester.requestFocus()
        entered = true
    }
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(R.drawable.ic_back, stringResource(R.string.article_back), onBack)
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).background(colors.field, RoundedCornerShape(24.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.ic_search),
                null,
                Modifier.padding(start = 16.dp, end = 10.dp),
                colorFilter = ColorFilter.tint(colors.mut),
            )
            val label = stringResource(R.string.search_field)
            val style = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 15.sp, lineHeight = 22.sp)
            BasicTextField(
                state = field,
                modifier =
                    Modifier
                        .weight(1f)
                        // 欄のどこを押しても入力できるように、入れ物の高さいっぱいにする
                        .heightIn(min = 48.dp)
                        .focusRequester(requester)
                        .semantics { contentDescription = label },
                textStyle = style,
                cursorBrush = SolidColor(colors.ink),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = {
                    if (field.text.isNotBlank()) {
                        focus.clearFocus()
                        list.requestScrollToItem(0)
                        onSearch(field.text.toString())
                    }
                },
                decorator = placeholder(field),
            )
            if (field.text.isNotEmpty()) {
                IconButton(R.drawable.ic_close, stringResource(R.string.search_clear), {
                    field.clearText()
                    onClear()
                    requester.requestFocus()
                })
            }
        }
    }
}

// 大きい文字では折り返して、欄を高くする
@Composable
private fun placeholder(field: TextFieldState): TextFieldDecorator {
    val text = stringResource(R.string.search_placeholder)
    val style = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, fontSize = 15.sp, lineHeight = 22.sp)
    return TextFieldDecorator { inner ->
        Box(Modifier.padding(vertical = 10.dp), Alignment.CenterStart) {
            if (field.text.isEmpty()) BasicText(text, style = style)
            inner()
        }
    }
}

@Composable
private fun IconButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Image(painterResource(icon), label, colorFilter = ColorFilter.tint(CorantoTheme.colors.ink))
    }
}

/** 結果の上の文 */
@Composable
private fun Note(
    state: SearchState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp),
    ) {
        val style = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, lineHeight = 20.sp)
        val line = Modifier.padding(vertical = 6.dp)
        when {
            state.query.isEmpty() -> {
                BasicText(stringResource(R.string.search_hint), line, style)
            }

            state.searching -> {}

            state.cards.isEmpty() -> {
                BasicText(
                    stringResource(R.string.search_empty, state.query),
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    style.copy(fontSize = 14.sp, lineHeight = 1.8.em, textAlign = TextAlign.Center),
                )
            }

            else -> {
                val text = if (state.widened) R.string.search_widened else R.string.search_plain
                BasicText(stringResource(text, state.query, state.cards.size), line, style)
            }
        }
    }
}
