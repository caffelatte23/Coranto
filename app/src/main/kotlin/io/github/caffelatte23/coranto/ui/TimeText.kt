package io.github.caffelatte23.coranto.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.urlKey
import io.github.caffelatte23.coranto.data.db.ArticleCard
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val WEEK = 7L

/** 一覧に出す時刻。日をまたぐ判定は [zone] の日付で行う */
@Composable
fun timeText(
    at: Long,
    now: Long,
    zone: ZoneId,
): String {
    val elapsed = now - at
    val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(date, Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
    return when {
        elapsed < MINUTE -> stringResource(R.string.time_now)
        elapsed < HOUR -> stringResource(R.string.time_minutes, elapsed / MINUTE)
        days == 0L -> stringResource(R.string.time_hours, elapsed / HOUR)
        days == 1L -> stringResource(R.string.time_yesterday)
        days < WEEK -> stringResource(R.string.time_days, days)
        days < 2 * WEEK -> stringResource(R.string.time_last_week)
        else -> stringResource(R.string.time_date, date.monthValue, date.dayOfMonth)
    }
}

/** 出典の名前。ソースを消した記事は URL のホスト名 */
@Composable
fun sourceText(card: ArticleCard): String {
    // urlKey はホスト名で始まる
    val name = card.sourceName ?: urlKey(card.url).orEmpty().substringBefore('/').substringBefore('?')
    return if (card.sourceCount > 1) {
        stringResource(R.string.source_more, name, card.sourceCount - 1)
    } else {
        name
    }
}
