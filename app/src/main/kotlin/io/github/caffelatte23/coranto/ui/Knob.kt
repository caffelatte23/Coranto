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

/** スイッチの見た目。押せるのは行の側 */
@Composable
fun Knob(
    on: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Box(
        modifier.size(50.dp, 28.dp).background(if (on) colors.ink else colors.hair, CircleShape).padding(4.dp),
        if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp).background(if (on) colors.bg else colors.mut, CircleShape))
    }
}
