package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 2択の切り替え。見た目の内側の余白も押せる */
@Composable
fun Segments(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            // 端末の文字が大きいときは、折り返した高さに合わせて伸ばす
            .height(IntrinsicSize.Min)
            .background(colors.field, RoundedCornerShape(24.dp)),
    ) {
        labels.forEachIndexed { index, label ->
            val on = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .selectable(on, role = Role.Tab) { onSelect(index) }
                    .padding(4.dp),
                propagateMinConstraints = true,
            ) {
                Box(
                    Modifier
                        .background(if (on) colors.ink else Color.Transparent, RoundedCornerShape(20.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    Alignment.Center,
                ) {
                    BasicText(
                        label,
                        Modifier.fillMaxWidth(),
                        style =
                            (if (on) CorantoTheme.type.button else CorantoTheme.type.meta).copy(
                                color = if (on) colors.bg else colors.ink,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center,
                            ),
                    )
                }
            }
        }
    }
}
