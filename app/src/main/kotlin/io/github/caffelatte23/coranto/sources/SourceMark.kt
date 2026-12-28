package io.github.caffelatte23.coranto.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.sourceColor

/** ソースの名前の頭1文字の印 */
@Composable
fun SourceMark(
    title: String,
    seed: Long,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val corner =
        when {
            size <= 18.dp -> 5.dp
            size <= 32.dp -> 8.dp
            else -> 9.dp
        }
    // 印の大きさは固定なので、文字も端末の文字の大きさに合わせない
    val letter = with(LocalDensity.current) { (if (size <= 18.dp) 11.dp else 15.dp).toSp() }
    Box(
        modifier
            .size(size)
            .background(sourceColor(seed), RoundedCornerShape(corner))
            .clearAndSetSemantics {},
        Alignment.Center,
    ) {
        BasicText(
            initial(title),
            style = CorantoTheme.type.button.copy(color = Color.White, fontSize = letter),
        )
    }
}

internal fun initial(title: String): String =
    title.substring(0, if (title.isEmpty()) 0 else title.offsetByCodePoints(0, 1))
