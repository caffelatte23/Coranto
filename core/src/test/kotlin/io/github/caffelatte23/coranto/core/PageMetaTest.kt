package io.github.caffelatte23.coranto.core

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageMetaTest {
    private fun parse(html: String) = pageMeta(Jsoup.parse(html, "https://example.org/posts/1"))

    @Test
    fun ogImage() {
        val html = "<meta name=twitter:image content='/x'><meta property=og:image content='https://img.example.org/a'>"
        assertEquals("https://img.example.org/a", parse(html).image)
    }

    @Test
    fun twitterImageIsFallback() {
        val html = "<meta property=og:image content='http://example.org/a'><meta name=twitter:image content='/x'>"
        assertEquals("https://example.org/x", parse(html).image)
    }

    @Test
    fun relativeImageUsesBase() {
        assertEquals("https://example.org/posts/a", parse("<meta property=og:image content='a'>").image)
    }

    @Test
    fun httpImageIsIgnored() {
        assertNull(parse("<meta property=og:image content='http://example.org/a'>").image)
    }

    @Test
    fun unusualImageUrlsAreKept() {
        val urls =
            listOf(
                "https://e.org/a b.png",
                "https://e.org/a|b.png",
                "https://e.org/i?t=[x]&u={y}",
                "https://e.org/a.png?x=%zz",
                "https://my_cdn.e.org/a.png",
                "https://日本.jp/a.png",
            )
        for (url in urls) {
            assertEquals(url, parse("<meta property=og:image content='$url'>").image)
        }
    }

    @Test
    fun noImageIsNull() {
        assertEquals(PageMeta(null, 0), parse(""))
        assertNull(parse("<meta property=og:image content=''>").image)
    }

    @Test
    fun countsArticleTextOnly() {
        val html =
            """
            <main>outside<article>A　B C
            <script>x</script><style>x</style><nav>x</nav>
            <header>x</header><footer>x</footer><aside>x</aside></article></main>
            """.trimIndent()
        assertEquals(3, parse(html).chars)
    }

    @Test
    fun fallsBackToMainThenBody() {
        assertEquals(2, parse("abc<main>ab</main>").chars)
        assertEquals(3, parse("abc").chars)
    }

    @Test
    fun minutes() {
        assertNull(minutesOf(199))
        assertEquals(1, minutesOf(200))
        assertEquals(1, minutesOf(500))
        assertEquals(2, minutesOf(501))
    }

    @Test
    fun cutOffHtmlDoesNotThrow() {
        assertEquals(PageMeta(null, 2), parse("<article>ab<img src='"))
    }
}
