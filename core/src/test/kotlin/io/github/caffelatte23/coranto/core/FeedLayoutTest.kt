package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedLayoutTest {
    @Test
    fun keepsEveryItemInOrder() {
        for (size in 0..60) {
            val items = List(size) { FeedItem(it.toLong(), it % 3 != 0) }
            assertEquals(items, feedLayout(items).map { it.item })
        }
    }

    @Test
    fun firstGroupHasTwoCards() {
        val items = List(9) { FeedItem(it.toLong(), true) }
        val expected =
            items.mapIndexed { i, item ->
                if (i in listOf(0, 1, 5)) FeedRow.Card(item) else FeedRow.Line(item)
            }
        assertEquals(expected, feedLayout(items))
    }

    @Test
    fun noImageIsNeverCard() {
        val items = List(6) { FeedItem(it.toLong(), it != 1) }
        assertEquals(
            listOf(FeedRow.Card(items.first())) + items.slice(1..4).map { FeedRow.Line(it) } +
                FeedRow.Card(items.last()),
            feedLayout(items),
        )
    }
}
