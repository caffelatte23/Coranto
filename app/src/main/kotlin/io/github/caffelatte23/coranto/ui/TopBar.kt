package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 重ねて開く画面の、戻るボタンと題名 */
@Composable
fun TopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            val back = stringResource(R.string.article_back)
            Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack), Alignment.Center) {
                Image(painterResource(R.drawable.ic_back), back, colorFilter = ColorFilter.tint(colors.ink))
            }
            BasicText(
                title,
                Modifier.weight(1f).semantics { heading() },
                CorantoTheme.type.section.copy(color = colors.ink, fontSize = 17.sp),
            )
        }
        Hairline()
    }
}
