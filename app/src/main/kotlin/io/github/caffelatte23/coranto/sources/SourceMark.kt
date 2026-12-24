package io.github.caffelatte23.coranto.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.face

private const val COLORS = 5
private const val LETTERS = 2

/** ソースの名前の頭2文字の印 */
@Composable
fun SourceMark(
    title: String,
    seed: Long,
    modifier: Modifier = Modifier,
) {
    val end = title.offsetByCodePoints(0, minOf(LETTERS, title.codePointCount(0, title.length)))
    Box(
        modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .background(CorantoTheme.colors.face((seed % COLORS).toInt()))
            .clearAndSetSemantics {},
        Alignment.Center,
    ) {
        BasicText(
            title.substring(0, end),
            style = CorantoTheme.type.tile.copy(color = CorantoTheme.colors.tx, fontSize = 15.sp),
        )
    }
}
