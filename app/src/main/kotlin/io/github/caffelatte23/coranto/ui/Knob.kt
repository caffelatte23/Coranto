package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.theme.CorantoTheme

private const val OFF = 0.2f

/** スイッチの見た目。押せるのは行の側 */
@Composable
fun Knob(
    on: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val track = if (on) colors.ink else colors.ink.copy(alpha = OFF)
    Box(
        modifier.size(46.dp, 28.dp).background(track, CircleShape).padding(3.dp),
        if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(22.dp).background(colors.bg, CircleShape))
    }
}
