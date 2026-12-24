package io.github.caffelatte23.coranto.reader

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderStackTest {
    private fun article(id: Long) = Page.Article(id, listOf(1, 2, 3))

    @Test
    fun nextUnreadLooksAfterThenFromTheTop() {
        val order = listOf(1L, 2L, 3L, 4L)

        assertEquals(3L, nextUnread(1, order, setOf(2)))
        assertEquals(1L, nextUnread(4, order, emptySet()))
        assertEquals(2L, nextUnread(3, order, setOf(1, 4)))
        assertNull(nextUnread(2, order, setOf(1, 3, 4)))
        assertEquals(1L, nextUnread(9, order, emptySet()))
    }

    @Test
    fun holdsAtMostTwoPages() {
        val stack = ReaderStack()
        stack.open(Page.Digest("2026-12-24"))
        stack.open(article(1))
        stack.open(article(2))
        assertEquals(listOf(Page.Digest("2026-12-24"), article(2)), stack.pages)

        stack.replaceTop(article(3))
        assertEquals(listOf(Page.Digest("2026-12-24"), article(3)), stack.pages)

        stack.close()
        stack.close()
        stack.close()
        assertEquals(emptyList<Page>(), stack.pages)
    }

    @Test
    fun saverRestoresPages() {
        val stack = ReaderStack()
        stack.open(Page.Digest("2026-12-24"))
        stack.open(article(1))

        val saved = with(ReaderStack.Saver) { SaverScope { true }.save(stack) }

        assertEquals(stack.pages, ReaderStack.Saver.restore(saved!!)?.pages)
    }
}
