package io.github.caffelatte23.coranto.sources

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.OutlineButton
import io.github.caffelatte23.coranto.ui.SectionLabel
import io.github.caffelatte23.coranto.ui.timeText
import java.time.ZoneId

private const val MINUTE = 60_000L

class SourceActions(
    val onRetry: (Long) -> Unit,
    val onNotify: (Long, Boolean) -> Unit,
    val onRemove: (Long) -> Unit,
    val onAdd: () -> Unit,
)

@Composable
fun SourcesScreen(
    rows: List<SourceRow>,
    actions: SourceActions,
    now: Long,
    modifier: Modifier = Modifier,
) {
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(modifier.fillMaxSize()) {
        Title(actions.onAdd)
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
            item {
                SectionLabel(
                    stringResource(R.string.sources_feeds),
                    count = stringResource(R.string.sources_count, rows.size),
                )
            }
            items(rows, key = { it.source.id }) { row ->
                SourceItem(row, { opened = row.source.id }, actions.onRetry, now)
            }
        }
    }
    rows.find { it.source.id == opened }?.let { row ->
        SourceSheet(row.source, actions, onClose = { opened = null })
    }
}

@Composable
private fun SourceItem(
    row: SourceRow,
    onOpen: () -> Unit,
    onRetry: (Long) -> Unit,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(
                        1f,
                    ).clickable(role = Role.Button, onClick = onOpen)
                    .heightIn(min = 64.dp)
                    .padding(vertical = 8.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                SourceMark(row.source.title, row.source.id, 36.dp)
                Column {
                    BasicText(
                        row.source.title,
                        style = CorantoTheme.type.row.copy(color = colors.ink),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val update = status(row, now)
                    val text =
                        if (row.source.notify) {
                            stringResource(
                                R.string.sources_with_notify,
                                update,
                                stringResource(R.string.sources_notify),
                            )
                        } else {
                            update
                        }
                    val failed = !row.fetching && row.source.error != null
                    BasicText(
                        text,
                        style = CorantoTheme.type.meta.copy(color = if (failed) colors.accent else colors.mut),
                    )
                }
            }
            if (row.fetching || row.source.error != null) {
                OutlineButton(
                    stringResource(if (row.fetching) R.string.sources_busy else R.string.sources_retry),
                    onClick = { onRetry(row.source.id) },
                    modifier = Modifier.padding(start = 8.dp),
                    enabled = !row.fetching,
                )
            }
        }
        Hairline()
    }
}

@Composable
private fun status(
    row: SourceRow,
    now: Long,
): String {
    val at = row.source.fetchedAt
    val error = row.source.error
    return when {
        row.fetching -> stringResource(R.string.sources_fetching)
        error == "gone" -> stringResource(R.string.sources_gone)
        error == "network" -> stringResource(R.string.sources_network)
        error != null -> stringResource(R.string.sources_failed)
        at == null -> stringResource(R.string.sources_never)
        now - at < MINUTE -> stringResource(R.string.sources_updated_now)
        else -> stringResource(R.string.sources_updated, timeText(at, now, ZoneId.systemDefault()))
    }
}

@Composable
private fun Title(
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Row(
        modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            stringResource(R.string.nav_sources),
            Modifier.weight(1f).semantics { heading() },
            CorantoTheme.type.title.copy(color = colors.ink),
        )
        val label = stringResource(R.string.add_title)
        Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onAdd), Alignment.Center) {
            Image(painterResource(R.drawable.ic_add), label, colorFilter = ColorFilter.tint(colors.ink))
        }
    }
}
