package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.sourceText
import io.github.caffelatte23.coranto.ui.timeText
import java.time.ZoneId

@Composable
fun Meta(
    card: ArticleCard,
    now: Long,
    color: Color,
    note: String? = null,
) {
    // 太さは書体ごとに焼き込まれているので、書体ごと切り替える
    val bold = CorantoTheme.type.lead
    val source = sourceText(card)
    val time = note ?: timeText(card.publishedAt, now, ZoneId.systemDefault())
    val read = if (card.readAt != null && note == null) stringResource(R.string.meta_read) else ""
    val rest = stringResource(R.string.meta_time, time) + read
    BasicText(
        buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = bold.fontFamily, fontWeight = bold.fontWeight)) { append(source) }
            append(rest)
        },
        style = CorantoTheme.type.meta.copy(color = color),
    )
}

/** 時刻の代わりに出す読む時間。わからなければ空 */
@Composable
fun aboutMinutes(card: ArticleCard): String = card.minutes?.let { stringResource(R.string.saved_minutes, it) }.orEmpty()
