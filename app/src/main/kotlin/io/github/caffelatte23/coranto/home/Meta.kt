package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.sources.SourceMark
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.sourceText
import io.github.caffelatte23.coranto.ui.timeText
import java.time.ZoneId

/** 出典の印と「出典・時刻・ほかN件・保存済み」。[time] が null なら時刻を出さない。既読は見た目に出さず、読み上げにだけ足す */
@Composable
fun ArticleMeta(
    card: ArticleCard,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    time: String? = timeText(card.publishedAt, now, ZoneId.systemDefault()),
) {
    val source = sourceText(card)
    val separator = stringResource(R.string.meta_separator)
    val more =
        if (card.sourceCount > 1) stringResource(R.string.source_more, card.sourceCount - 1) else null
    val saved = if (card.savedAt != null) stringResource(R.string.face_saved) else null
    val shown =
        listOfNotNull(source, time, more, saved)
            .joinToString(separator)
    val spoken = if (card.readAt == null) shown else shown + separator + stringResource(R.string.meta_read)
    Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        SourceMark(source, card.sourceId ?: 0, 18.dp)
        BasicText(
            shown,
            Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
            CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut),
        )
    }
}

/** 時刻の代わりに出す読む時間。わからなければ null */
@Composable
fun aboutMinutes(card: ArticleCard): String? = card.minutes?.let { stringResource(R.string.saved_minutes, it) }
