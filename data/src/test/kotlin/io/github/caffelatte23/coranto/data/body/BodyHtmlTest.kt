package io.github.caffelatte23.coranto.data.body

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyHtmlTest {
    private val base = "https://example.com/posts/1"
    private val text = "本文".repeat(100)

    private fun clean(html: String) = Jsoup.parse(checkNotNull(cleanBody(html + text, base)))

    @Test fun keepsAllowedElements() {
        val headings = (1..6).joinToString("") { "<h$it>見出し</h$it>" }
        val lists = "<ol><li>一</li></ol><ul><li>二</li></ul>"
        val doc = clean("$headings$lists<p>段落</p><blockquote>引用</blockquote><pre><code>x</code></pre>")
        assertEquals(6, doc.select("h1,h2,h3,h4,h5,h6").size)
        assertEquals(2, doc.select("ul > li, ol > li").size)
        assertEquals(3, doc.select("p, blockquote, pre > code").size)
    }

    @Test fun dropsDangerous() {
        val html = """<style>bad</style><script>bad</script><iframe>bad</iframe><p onclick="bad" style="bad">安全</p>"""
        val doc = clean(html + """<a href="javascript:bad">文</a><img src="data:text/html,bad">""")
        assertTrue(doc.select("style,script,iframe,[style],[onclick],[href],[src]").isEmpty())
        assertEquals("安全文$text", doc.text().replace(" ", ""))
    }

    @Test fun preservesBreaksAndIndentation() {
        val doc = clean("<p>前<br>後</p><pre><code>if (ok) {<br>    run()<br>}</code></pre>")
        assertEquals("前\n後", doc.select("p").single().wholeText())
        assertEquals("if (ok) {\n    run()\n}", doc.select("pre").single().wholeText())
    }

    @Test fun tableBecomesLines() {
        val doc = clean("<table><tr><th>A</th><th>B</th></tr><tr><td>C</td><td>D</td></tr></table>")
        assertEquals(listOf("A B", "C D"), doc.select("p").eachText())
    }

    @Test fun relativeUrlsAreResolved() {
        val doc = clean("""<img src="/i"><a href="next">次</a>""")
        assertEquals("https://example.com/i", doc.select("img").attr("src"))
        assertEquals("https://example.com/posts/next", doc.select("a").attr("href"))
    }

    @Test fun shortBodyIsNull() {
        assertNull(cleanBody("<p>${text.dropLast(1)}</p>", base))
        assertEquals(text, plainText(checkNotNull(cleanBody("<p>$text</p>", base))))
    }
}
