package io.github.caffelatte23.coranto.sources

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.feed.RecommendedFeed
import io.github.caffelatte23.coranto.data.feed.SuggestedFeeds
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.PrimaryButton
import io.github.caffelatte23.coranto.ui.SectionLabel
import io.github.caffelatte23.coranto.ui.TopBar
import kotlinx.coroutines.flow.drop

@Composable
fun AddSourceScreen(
    initialUrl: String,
    search: Search,
    registered: Registered,
    actions: AddActions,
    modifier: Modifier = Modifier,
) {
    val field = rememberTextFieldState(initialUrl)
    // 最初の値は編集ではないので飛ばす
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { actions.onEdit() } }
    val colors = CorantoTheme.colors
    Column(modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.add_title), actions.onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            BasicText(
                stringResource(R.string.add_label),
                Modifier.padding(bottom = 8.dp),
                CorantoTheme.type.meta.copy(color = colors.mut),
            )
            UrlField(field, onFind = { actions.onFind(field.text.toString()) })
            // 読み上げに結果が伝わるように、入れ物は出したままにする
            Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                Result(search, registered, actions)
            }
            SectionLabel(stringResource(R.string.add_suggested))
            SuggestedFeeds.forEachIndexed { index, feed -> Suggestion(feed, index, registered, actions) }
            ImportPanel(actions.onImport)
        }
    }
}

@Composable
private fun UrlField(
    field: TextFieldState,
    onFind: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val style = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 15.sp, lineHeight = 21.sp)
    val label = stringResource(R.string.add_field)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
        BasicTextField(
            field,
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .heightIn(min = 48.dp)
                .border(1.dp, colors.hair, CircleShape)
                .semantics { contentDescription = label },
            textStyle = style,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.ink),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            onKeyboardAction = { onFind() },
            decorator = { inner ->
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
                    if (field.text.isEmpty()) BasicText("https://", style = style.copy(color = colors.mut))
                    inner()
                }
            },
        )
        PrimaryButton(stringResource(R.string.add_find), onFind, Modifier.fillMaxHeight())
    }
}

@Composable
private fun Result(
    search: Search,
    registered: Registered,
    actions: AddActions,
) {
    val colors = CorantoTheme.colors
    val strong = CorantoTheme.type.button.copy(color = colors.ink)
    val space = Modifier.padding(top = 12.dp)
    when (search) {
        Search.Idle -> {}

        Search.Searching -> {
            BasicText(stringResource(R.string.add_searching), space.padding(vertical = 20.dp), strong)
        }

        Search.Invalid -> {
            BasicText(stringResource(R.string.add_invalid), space, strong)
        }

        Search.NotFound -> {
            BasicText(stringResource(R.string.add_not_found), space, strong)
        }

        is Search.Added -> {
            BasicText(
                stringResource(R.string.add_done, search.title),
                space,
                strong,
            )
        }

        is Search.Choose -> {
            search.feeds.forEachIndexed { index, feed ->
                FeedRow(feed.title, index, feed.url in registered.urls, feed.url, onAdd = {
                    actions.onAdd(feed.url, feed.title, null)
                })
            }
        }
    }
}

@Composable
private fun Suggestion(
    feed: RecommendedFeed,
    index: Int,
    registered: Registered,
    actions: AddActions,
) {
    // 移転して URL が変わっても二重に足さないように、名前でも見る
    val added = feed.url in registered.urls || feed.title in registered.titles
    FeedRow(feed.title, index, added, null, onAdd = { actions.onAdd(feed.url, feed.title, feed.topic) })
}

@Composable
private fun FeedRow(
    title: String,
    index: Int,
    added: Boolean,
    detail: String?,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val label = stringResource(if (added) R.string.add_already else R.string.add_one, title)
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            SourceMark(title, index.toLong(), 32.dp)
            Column(Modifier.weight(1f)) {
                BasicText(title, style = CorantoTheme.type.row.copy(color = colors.ink))
                if (detail != null) BasicText(detail, style = CorantoTheme.type.meta.copy(color = colors.mut))
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clickable(enabled = !added, role = Role.Button, onClick = onAdd)
                    .semantics { contentDescription = label },
                Alignment.Center,
            ) {
                Image(
                    painterResource(if (added) R.drawable.ic_check else R.drawable.ic_add),
                    null,
                    Modifier.size(44.dp).border(1.dp, colors.hair, CircleShape).padding(12.dp),
                    colorFilter = ColorFilter.tint(if (added) colors.mut else colors.ink),
                )
            }
        }
        Hairline()
    }
}

@Composable
private fun ImportPanel(
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onImport)
            .padding(vertical = 12.dp),
    ) {
        BasicText(
            stringResource(R.string.opml_import),
            Modifier.padding(bottom = 6.dp),
            CorantoTheme.type.button.copy(color = colors.ink),
        )
        BasicText(
            stringResource(R.string.opml_import_note),
            style = CorantoTheme.type.meta.copy(color = colors.mut),
        )
    }
}
