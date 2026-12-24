package io.github.caffelatte23.coranto.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Sheet

/** 決めごと F。通知の切り替えと、ソースを外す操作 */
@Composable
fun SourceSheet(
    source: Source,
    actions: SourceActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable(source.id) { mutableStateOf(false) }
    val colors = CorantoTheme.colors
    Sheet(onClose, modifier) {
        BasicText(
            source.title,
            Modifier.padding(bottom = 6.dp).semantics { heading() },
            CorantoTheme.type.section.copy(color = colors.ink),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(source.notify, role = Role.Switch) { actions.onNotify(source.id, it) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                stringResource(R.string.sources_notify),
                Modifier.weight(1f),
                CorantoTheme.type.meta.copy(color = colors.ink, fontSize = CorantoTheme.type.tile.fontSize),
            )
            Knob(source.notify)
        }
        if (confirming) {
            BasicText(
                stringResource(R.string.sources_remove_note),
                Modifier.padding(vertical = 8.dp),
                CorantoTheme.type.meta.copy(color = colors.ink),
            )
        }
        Box(
            Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .then(if (confirming) Modifier.background(colors.ink) else Modifier.border(1.5.dp, colors.ink))
                .clickable(role = Role.Button) {
                    if (confirming) {
                        actions.onRemove(source.id)
                        onClose()
                    } else {
                        confirming = true
                    }
                }.padding(horizontal = 16.dp),
            Alignment.Center,
        ) {
            BasicText(
                stringResource(if (confirming) R.string.sources_remove_confirm else R.string.sources_remove),
                style = CorantoTheme.type.tile.copy(color = if (confirming) colors.bg else colors.ink),
            )
        }
    }
}

@Composable
private fun Knob(
    on: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Box(
        modifier.size(50.dp, 28.dp).background(if (on) colors.co else colors.hair).padding(4.dp),
        if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp).background(if (on) colors.tx else colors.mut))
    }
}
