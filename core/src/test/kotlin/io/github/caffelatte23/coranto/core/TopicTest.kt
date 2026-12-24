package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopicTest {
    @Test
    fun matchesWholeWordsOnly() {
        assertNull(topicOf("MAIL の送り方", emptyList()))
        assertEquals(Topic.Ai, topicOf("AI に任せる", emptyList()))
    }

    @Test
    fun tagBeatsTitleAndTieGoesToUpperTopic() {
        assertEquals(Topic.Web, topicOf("Kotlin の話", listOf("React")))
        assertEquals(Topic.Android, topicOf("Kotlin と Swift", emptyList()))
    }

    @Test
    fun minutesAreRoundedUpPer500Characters() {
        assertEquals(listOf(0, 1, 1, 2), listOf("", "a", "a".repeat(500), "a".repeat(501)).map(::minutesOf))
    }
}
