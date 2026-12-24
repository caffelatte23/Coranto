package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.reader.DIGEST
import io.github.caffelatte23.coranto.reader.anchor
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 今日のまとめの面。左右の操作では動かず、既読も保存もない */
@Composable
fun DigestFace(
    title: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val tile = CorantoTheme.type.tile
    Column(
        modifier
            .anchor(DIGEST)
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .background(colors.ai)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        BasicText(
            stringResource(R.string.digest),
            style = tile.copy(color = colors.vi, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(title, Modifier.padding(top = 2.dp), tile.copy(color = Color.White))
    }
}
