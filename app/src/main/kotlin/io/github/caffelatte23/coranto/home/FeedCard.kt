package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.RowMenu
import io.github.caffelatte23.coranto.ui.pressable

private const val WIDE = 16f / 9f

/** 大きなカード。画像を読めなければ [broken] にして、題名だけにする */
@Composable
fun FeedCard(
    card: ArticleCard,
    broken: Boolean,
    onImageError: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    menu: RowMenu? = null,
) {
    Column(modifier.fillMaxWidth().pressable(card, menu, onOpen)) {
        if (!broken) {
            // 表示の大きさに合わせて、Coil が縮小して読む
            AsyncImage(
                card.imageUrl,
                null,
                Modifier
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
                    .aspectRatio(WIDE)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CorantoTheme.colors.picture)
                    .testTag("picture"),
                contentScale = ContentScale.Crop,
                onError = { onImageError() },
            )
        }
        TitleUnderMeta(
            title = { Title(card.title, CorantoTheme.type.card, 2) },
            meta = { ArticleMeta(card, now = now) },
        )
    }
}

@Composable
internal fun Title(
    title: String,
    style: TextStyle,
    lines: Int,
    modifier: Modifier = Modifier,
) {
    BasicText(
        title,
        modifier,
        style.copy(color = CorantoTheme.colors.ink),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 出典を上に見せるが、読み上げは題名が先になるように、題名から置く */
@Composable
internal fun TitleUnderMeta(
    title: @Composable () -> Unit,
    meta: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(listOf(title, meta), modifier) { (titles, metas), constraints ->
        val loose = constraints.copy(minHeight = 0)
        val above = metas.first().measure(loose)
        val below = titles.first().measure(loose)
        val top = above.height + 6.dp.roundToPx()
        layout(constraints.maxWidth, top + below.height) {
            below.place(0, top)
            above.place(0, 0)
        }
    }
}
