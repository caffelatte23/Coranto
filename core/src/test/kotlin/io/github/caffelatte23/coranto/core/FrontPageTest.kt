package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FrontPageTest {
    private val digest = Item(id = 1000, title = "今日のまとめ", digest = true)

    private fun item(id: Long) = Item(id, "記事$id")

    private fun items(count: Int) = (1L..count).map(::item)

    private fun withThird(title: String) = items(5).map { if (it.id == 3L) it.copy(title = title) else it }

    @Test
    fun keepsEveryItemOnce() {
        for (count in 0..60) {
            for (extra in listOf(null, digest)) {
                val shown = frontPage(items(count), extra).flatMap { it.items }
                assertEquals(items(count) + listOfNotNull(extra), shown.sortedBy { it.id })
            }
        }
    }

    @Test
    fun firstSheet() {
        assertEquals(
            listOf(
                Block.Hero(item(1)),
                Block.TallLeft(item(2), item(3), item(4)),
                Block.Wide(item(5)),
                Block.Shelf,
            ),
            frontPage(items(5)),
        )
    }

    @Test
    fun secondSheet() {
        val page = frontPage(items(9))
        assertEquals(
            listOf(Block.TallRight(item(6), item(7), item(8)), Block.Headline(item(9))),
            page.drop(4),
        )
        assertEquals(items(9), page.flatMap { it.items })
    }

    @Test
    fun digestIsThird() {
        assertEquals(Block.TallLeft(item(2), digest, item(3)), frontPage(items(5), digest)[1])
    }

    @Test
    fun longTitleMovesToWide() {
        val long = "あ".repeat(41)
        val page = frontPage(withThird(long))
        assertEquals(Block.TallLeft(item(2), item(5), item(4)), page[1])
        assertEquals(Block.Wide(Item(3, long)), page[2])
    }

    @Test
    fun asciiCountsLess() {
        assertEquals(Block.Wide(item(5)), frontPage(withThird("a".repeat(72)))[2])
        assertEquals(Block.Wide(Item(3, "a".repeat(73))), frontPage(withThird("a".repeat(73)))[2])
    }

    @Test
    fun emptyWithDigest() {
        assertEquals(listOf(Block.Wide(digest)), frontPage(emptyList(), digest))
    }

    @Test
    fun empty() {
        assertEquals(emptyList<Block>(), frontPage(emptyList()))
    }

    @Test
    fun faceColorsDiffer() {
        assertEquals(listOf(0, 1, 2), faceColors(listOf(5, 10, 15)))
        assertEquals(listOf(4, 0, 1), faceColors(listOf(4, 9, 0)))
    }
}
