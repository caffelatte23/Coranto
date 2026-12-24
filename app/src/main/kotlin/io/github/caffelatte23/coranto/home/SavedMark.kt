package io.github.caffelatte23.coranto.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme

private const val NOTCH = 0.72f

/** 保存した記事の印。右上から下がる、切れ込みのある帯 */
@Composable
internal fun Modifier.savedMark(saved: Boolean): Modifier {
    if (!saved) return this
    val ink = CorantoTheme.colors.ink
    val spoken = stringResource(R.string.face_saved)
    return semantics { stateDescription = spoken }.drawWithContent {
        drawContent()
        val left = size.width - 28.dp.toPx()
        val right = size.width - 10.dp.toPx()
        val bottom = 26.dp.toPx()
        val ribbon =
            Path().apply {
                moveTo(left, 0f)
                lineTo(right, 0f)
                lineTo(right, bottom)
                lineTo((left + right) / 2, bottom * NOTCH)
                lineTo(left, bottom)
                close()
            }
        drawPath(ribbon, ink)
    }
}
