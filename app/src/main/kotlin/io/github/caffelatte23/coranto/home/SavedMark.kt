package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme

private const val NOTCH = 0.72f

/** note があるのは棚と保存一覧。時刻の代わりに出し、保存の印は付けない */
internal fun marked(
    card: ArticleCard,
    note: String? = null,
) = card.savedAt != null && note == null

/** 印にかからないように、題名の右に空ける幅。[inset] は面の内側の余白 */
internal fun Modifier.besideMark(
    saved: Boolean,
    inset: Dp = 0.dp,
) = if (saved) padding(end = 34.dp - inset) else this

/** 保存した記事の印。右上から下がる、切れ込みのある帯 */
@Composable
internal fun Modifier.savedMark(saved: Boolean): Modifier {
    if (!saved) return this
    val ink = CorantoTheme.colors.ink
    val bg = CorantoTheme.colors.bg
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
        // 印と近い色の画像の上でも見えるように縁を付ける
        drawPath(ribbon, bg, style = Stroke(3.dp.toPx()))
        drawPath(ribbon, ink)
    }
}
