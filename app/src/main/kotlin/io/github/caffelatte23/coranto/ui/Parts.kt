package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 細い罫線 */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(CorantoTheme.colors.hair))
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    count: String? = null,
) {
    val color = CorantoTheme.colors.mut
    Column(modifier) {
        Row(Modifier.padding(top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(text, Modifier.weight(1f).semantics { heading() }, CorantoTheme.type.label.copy(color = color))
            if (count != null) BasicText(count, style = CorantoTheme.type.meta.copy(color = color))
        }
        Hairline()
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = CorantoTheme.colors
    Box(
        modifier
            .clip(CircleShape)
            .background(if (enabled) colors.ink else colors.mut)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        Alignment.Center,
    ) {
        BasicText(text, style = CorantoTheme.type.button.copy(color = colors.bg))
    }
}

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val color = if (enabled) CorantoTheme.colors.ink else CorantoTheme.colors.mut
    Box(
        modifier
            .widthIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        Alignment.Center,
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier
                .heightIn(min = 40.dp)
                .border(1.dp, color, CircleShape)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            Alignment.Center,
        ) {
            BasicText(text, style = CorantoTheme.type.label.copy(color = color))
        }
    }
}
