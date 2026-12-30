package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchWordsTest {
    @Test
    fun wordsFromSentence() {
        val words = searchWords("Compose の再コンポーズを減らす話")

        assertEquals(listOf("Compose", "の再コンポーズを減らす話"), words.all)
        assertEquals(listOf("Compose", "再コンポーズ"), words.any)
        assertEquals(listOf("a", "b"), searchWords(" a　b\n").all)
        assertEquals(SearchWords(emptyList(), emptyList()), searchWords(" 　"))
    }
}
