package io.github.caffelatte23.coranto.core

data class FeedItem(
    val id: Long,
    val hasImage: Boolean,
)

sealed interface FeedRow {
    val item: FeedItem

    data class Card(
        override val item: FeedItem,
    ) : FeedRow

    data class Line(
        override val item: FeedItem,
    ) : FeedRow
}

private const val GROUP = 4

fun feedLayout(items: List<FeedItem>): List<FeedRow> =
    items.mapIndexed { index, item ->
        // 先頭の1件に続いて、大1件と小3件を繰り返す。
        val large = index == 0 || (index - 1) % GROUP == 0
        if (large && item.hasImage) FeedRow.Card(item) else FeedRow.Line(item)
    }
