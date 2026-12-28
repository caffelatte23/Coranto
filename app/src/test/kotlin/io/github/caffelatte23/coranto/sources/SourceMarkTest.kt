package io.github.caffelatte23.coranto.sources

import io.github.caffelatte23.coranto.theme.sourceColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SourceMarkTest {
    @Test
    fun letterIsTheFirstCharacterEvenOutsideTheBmp() {
        assertEquals("は", initial("はてな"))
        assertEquals("𠮷", initial("𠮷野"))
        assertEquals("", initial(""))
    }

    @Test
    fun colorCyclesByNine() {
        assertEquals(sourceColor(1), sourceColor(10))
        assertNotEquals(sourceColor(0), sourceColor(8))
    }
}
