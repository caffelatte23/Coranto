package io.github.caffelatte23.coranto.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import org.junit.Assert.assertEquals
import org.junit.Test

class BodyPartsTest {
    private fun paragraph(text: String) = BodyPart.Paragraph(AnnotatedString(text))

    /** 書式を除いた、種類と文字 */
    private fun plain(html: String) =
        bodyParts(html).map {
            when (it) {
                is BodyPart.Paragraph -> "p:${it.text}"
                is BodyPart.Heading -> "h${it.level}:${it.text}"
                is BodyPart.ListItem -> "li${it.depth}:${it.marker}${it.text}"
                is BodyPart.Quote -> "q:${it.text}"
                is BodyPart.Code -> "code:${it.text}"
                is BodyPart.Image -> "img:${it.url}"
            }
        }

    @Test
    fun oneOfEach() {
        val html =
            "<h2>見出し</h2><p>段落</p><ul><li>項目</li></ul><blockquote>引用</blockquote>" +
                "<pre><code>x = 1</code></pre><img src=\"https://example.com/a.png\">"

        assertEquals(
            listOf("h2:見出し", "p:段落", "li1:・項目", "q:引用", "code:x = 1", "img:https://example.com/a.png"),
            plain(html),
        )
    }

    @Test
    fun nestedListsAndParagraphsInItems() {
        val html = "<ol><li><p>一</p><p>続き</p><ul><li>内側</li></ul></li><li>二</li></ol>"

        assertEquals(listOf("li1:1.一", "li1:続き", "li2:・内側", "li1:2.二"), plain(html))
    }

    @Test
    fun bareTextAndUnknownElementsAreKept() {
        assertEquals(listOf("p:前", "p:中", "p:後ろ<の>文字"), plain("前<p>中</p><span>後ろ</span><div>&lt;の&gt;文字</div>"))
    }

    @Test
    fun lineBreaksStayAndSpacesCollapse() {
        assertEquals(listOf(paragraph("a b\nc")), bodyParts("<p>  a   b \n c </p>\n"))
    }

    @Test
    fun codeKeepsIndentation() {
        assertEquals(
            listOf(BodyPart.Code("fun a() {\n    b()\n}")),
            bodyParts("<pre>\nfun a() {\n    <code>b()</code>\n}\n</pre>"),
        )
    }

    @Test
    fun nestedQuotesBecomeOne() {
        val html = "<blockquote>外<blockquote><p>内</p></blockquote><ul><li>項目</li></ul><pre>c</pre></blockquote>"

        assertEquals(listOf("q:外\n\n内\n\n・項目", "code:c"), plain(html))
    }

    @Test
    fun linkInParagraphBecomesLinkAnnotation() {
        val text =
            (
                bodyParts(
                    "<p>詳しくは<a href=\"https://example.com/\">こちら</a>。</p>",
                ).single() as BodyPart.Paragraph
            ).text

        val link = text.getLinkAnnotations(0, text.length).single()

        assertEquals("https://example.com/", (link.item as LinkAnnotation.Url).url)
        assertEquals("こちら", text.substring(link.start, link.end))
    }
}
