package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.faceColors
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.face

/** 保存した5分以内の記事を横に並べる棚 */
@Composable
fun Shelf(
    cards: List<ArticleCard>,
    onOpen: (Long) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier.padding(vertical = 24.dp).background(colors.band).padding(top = 18.dp, bottom = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                stringResource(R.string.shelf_title),
                Modifier.weight(1f).semantics { heading() },
                CorantoTheme.type.section.copy(color = colors.ink),
            )
            Box(
                Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onShowAll).padding(12.dp),
                Alignment.Center,
            ) {
                BasicText(
                    stringResource(R.string.shelf_all),
                    style = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 13.sp),
                )
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            cards.forEach { card ->
                val color = colors.face(faceColors(listOf(card.id)).single())
                Face(
                    card,
                    FaceShape.Shelf,
                    color,
                    { onOpen(card.id) },
                    Modifier.width(148.dp),
                    note = aboutMinutes(card),
                )
            }
        }
    }
}

/** 時刻の代わりに出す読む時間。わからなければ空 */
@Composable
fun aboutMinutes(card: ArticleCard): String = card.minutes?.let { stringResource(R.string.saved_minutes, it) }.orEmpty()
