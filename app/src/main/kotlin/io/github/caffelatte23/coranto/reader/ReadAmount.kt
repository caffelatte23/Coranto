package io.github.caffelatte23.coranto.reader

import androidx.compose.foundation.lazy.LazyListLayoutInfo

// 見出し・画像・要約。この後ろに本文が並ぶ
private const val LEAD = 3

// 読んだ量を測るときの、画像1枚ぶんの文字数
private const val PICTURE = 200

internal fun weightsOf(state: ArticleState.Ready): List<Int> {
    val lead =
        listOf(
            state.article.title.length,
            if (state.article.imageUrl == null) 0 else PICTURE,
            state.article.summary.length,
        )
    return lead +
        state.parts.map {
            when (it) {
                is BodyPart.Paragraph -> it.text.length
                is BodyPart.Heading -> it.text.length
                is BodyPart.ListItem -> it.text.length
                is BodyPart.Quote -> it.text.length
                is BodyPart.Code -> it.text.length
                is BodyPart.Image -> PICTURE
            }
        }
}

/** 本文の終わりまでのうち、画面の下端が届いた割合。項目の文字数で重みを付ける */
internal fun readAmount(
    info: LazyListLayoutInfo,
    weights: List<Int>,
): Float {
    val last = info.visibleItemsInfo.lastOrNull()
    return when {
        last == null -> {
            0f
        }

        last.index >= maxOf(weights.size, LEAD) -> {
            1f
        }

        else -> {
            val below = info.viewportEndOffset - last.offset
            val shown = if (last.size == 0) 1f else (below.toFloat() / last.size).coerceIn(0f, 1f)
            (weights.take(last.index).sum() + weights[last.index] * shown) / weights.sum().coerceAtLeast(1)
        }
    }
}

/** 読んだ量の線の長さ。いちばん上では0、[amount] が1になったら1 */
internal fun scrolled(
    info: LazyListLayoutInfo,
    weights: List<Int>,
    amount: Float,
): Float {
    val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
    val off = if (first.size == 0) 0f else (-first.offset.toFloat() / first.size).coerceIn(0f, 1f)
    val above = weights.take(first.index).sum() + weights.getOrElse(first.index) { 0 } * off
    val below = (1f - amount) * weights.sum()
    // スクロールできないときは、最初から全部読める
    return if (above + below > 0f) above / (above + below) else 1f
}
