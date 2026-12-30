package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.sources.SourceMark
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.sourceText
import io.github.caffelatte23.coranto.ui.timeText
import java.time.ZoneId

private const val LINES = 3

/**
 * 小さな行。押す操作は [modifier] で付ける。右の場所は画像がなくても空けておき、
 * あとから画像が届いても高さが変わらないようにする。[time] は [ArticleMeta] に渡す
 */
@Composable
fun FeedLine(
    card: ArticleCard,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    time: String? = timeText(card.publishedAt, now, ZoneId.systemDefault()),
    picture: DpSize = DpSize(104.dp, 72.dp),
) {
    var failed by remember(card.imageUrl) { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            TitleUnderMeta(
                title = { Title(card.title, CorantoTheme.type.line, LINES) },
                meta = { ArticleMeta(card, now = now, time = time) },
            )
        }
        Box(
            Modifier
                .size(picture)
                .clip(RoundedCornerShape(8.dp))
                .background(CorantoTheme.colors.field),
            Alignment.Center,
        ) {
            if (card.imageUrl == null || failed) {
                SourceMark(sourceText(card), card.sourceId ?: 0, 36.dp, Modifier.testTag("mark"))
            } else {
                AsyncImage(
                    card.imageUrl,
                    null,
                    Modifier.fillMaxSize().background(CorantoTheme.colors.picture).testTag("picture"),
                    contentScale = ContentScale.Crop,
                    onError = { failed = true },
                )
            }
        }
    }
}
