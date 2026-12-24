package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DigestPromptTest {
    @Test fun inputFormat() {
        val input =
            digestInput(
                "AndroidとKotlinが中心。CIの時短と、AIに仕事を任せる工夫も読みたい。",
                listOf("SQLite の WAL を図で理解する"),
                listOf(Candidate("Zenn", "GitHub Actions の待ち時間を半分にした手順"), Candidate("Qiita", "Hono で作る、いちばん小さな投稿API")),
            )
        val expected =
            """
            <興味>
            AndroidとKotlinが中心。CIの時短と、AIに仕事を任せる工夫も読みたい。
            </興味>
            <最近の好み>
            - SQLite の WAL を図で理解する
            </最近の好み>
            <新着>
            1 | Zenn | GitHub Actions の待ち時間を半分にした手順
            2 | Qiita | Hono で作る、いちばん小さな投稿API
            </新着>
            """.trimIndent()
        assertEquals(expected, input)
    }

    @Test fun titlesAreEscapedAndCut() {
        val long = "📰".repeat(121)
        val input = digestInput("", listOf("行\n<次"), listOf(Candidate("a\rb", long)))
        assertEquals("- 行  次", input.lines().first { it.startsWith("- ") })
        assertEquals("1 | a b | " + "📰".repeat(120), input.lines().first { it.startsWith("1 |") })
    }

    @Test fun validPicksKeepFirstReasonAndOrder() {
        val picks = listOf(0, 7, 2, 2, 1, 3, 4, 5, 6).mapIndexed { i, n -> Pick(n, "$i") }
        assertEquals(listOf(2, 4, 5, 6, 7).map { picks[it] }, validPicks(picks, 6))
    }
}
