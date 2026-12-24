package io.github.caffelatte23.coranto.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import io.github.caffelatte23.coranto.core.urlKey
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** 本文を画面に並べる単位 */
sealed interface BodyPart {
    data class Paragraph(
        val text: AnnotatedString,
    ) : BodyPart

    data class Heading(
        val level: Int,
        val text: AnnotatedString,
    ) : BodyPart

    /** [marker] は「・」か番号。同じ項目の2段落目は空 */
    data class ListItem(
        val text: AnnotatedString,
        val depth: Int,
        val marker: String,
    ) : BodyPart

    data class Quote(
        val text: AnnotatedString,
    ) : BodyPart

    data class Code(
        val text: String,
    ) : BodyPart

    data class Image(
        val url: String,
    ) : BodyPart
}

fun bodyParts(html: String): List<BodyPart> =
    PartsBuilder()
        .apply {
            Jsoup
                .parseBodyFragment(html)
                .body()
                .childNodes()
                .forEach { walk(it, Inline()) }
            flush()
        }.parts

internal data class Inline(
    val href: String? = null,
    val code: Boolean = false,
)

private const val SPACES = " \t\r\n"
private val headings = Regex("h[1-6]")

// 知らないタグは中の文字をそのまま流すので、裸の文字も落ちない
internal class PartsBuilder {
    val parts = mutableListOf<BodyPart>()
    private val runs = mutableListOf<Pair<String, Inline>>()
    private var heading = 0
    private var quote = 0
    private var depth = 0
    private var marker = ""
    private var joinQuote = false

    fun walk(
        node: Node,
        inline: Inline,
    ) {
        if (node is TextNode) runs += node.wholeText to inline
        if (node !is Element) return
        val tag = node.normalName()
        when {
            tag == "pre" -> code(node)
            tag == "img" -> image(node.attr("src"))
            tag == "br" -> runs += "\n" to inline
            tag == "a" -> children(node, inline.copy(href = node.attr("href").takeIf { urlKey(it) != null }))
            tag == "code" -> children(node, inline.copy(code = true))
            else -> block(node, tag, inline)
        }
    }

    private fun block(
        node: Element,
        tag: String,
        inline: Inline,
    ) {
        when {
            tag == "p" -> {
                around { children(node, inline) }
            }

            headings.matches(tag) -> {
                around {
                    heading = tag.last().digitToInt()
                    children(node, inline)
                    flush()
                    heading = 0
                }
            }

            tag == "blockquote" -> {
                around {
                    quote++
                    children(node, inline)
                    flush()
                    quote--
                }
                if (quote == 0) joinQuote = false
            }

            tag == "ul" || tag == "ol" -> {
                around {
                    depth++
                    children(node, inline)
                    flush()
                    depth--
                }
            }

            tag == "li" -> {
                around {
                    marker = if (node.parent()?.normalName() == "ol") "${node.elementSiblingIndex() + 1}." else "・"
                    children(node, inline)
                    flush()
                    marker = ""
                }
            }

            else -> {
                children(node, inline)
            }
        }
    }

    private fun children(
        node: Element,
        inline: Inline,
    ) = node.childNodes().forEach { walk(it, inline) }

    private inline fun around(content: () -> Unit) {
        flush()
        content()
        flush()
    }

    private fun code(node: Element) {
        flush()
        val text = node.wholeText().trim('\n', '\r')
        if (text.isNotBlank()) parts += BodyPart.Code(text)
    }

    private fun image(url: String) {
        flush()
        if (urlKey(url) != null) parts += BodyPart.Image(url)
    }

    fun flush() {
        val text = annotate(runs)
        runs.clear()
        if (text.isEmpty()) return
        when {
            heading > 0 -> parts += BodyPart.Heading(heading, text)
            quote > 0 -> quoted(text)
            depth > 0 -> parts += BodyPart.ListItem(text, depth, marker)
            else -> parts += BodyPart.Paragraph(text)
        }
        marker = ""
    }

    /** 1つの引用の中の段落は、まとめて1つにする */
    private fun quoted(text: AnnotatedString) {
        val item = AnnotatedString(marker) + text
        val last = parts.lastOrNull()
        if (joinQuote && last is BodyPart.Quote) {
            parts[parts.lastIndex] = BodyPart.Quote(last.text + AnnotatedString("\n\n") + item)
        } else {
            parts += BodyPart.Quote(item)
        }
        joinQuote = true
    }
}

private fun annotate(runs: List<Pair<String, Inline>>): AnnotatedString {
    val out = AnnotatedString.Builder()
    val gap = StringBuilder()
    for ((raw, inline) in runs) {
        val start = out.appendRun(raw, gap)
        if (start >= 0) out.style(inline, start)
    }
    return out.toAnnotatedString()
}

/** 空白はまとめ、改行は2つまで残す。[gap] はまだ書いていない空白。書き始めた位置を返し、空白だけなら-1 */
private fun AnnotatedString.Builder.appendRun(
    raw: String,
    gap: StringBuilder,
): Int {
    var start = -1
    for (char in raw) {
        if (char in SPACES) {
            gap.append(char)
            continue
        }
        if (length > 0 && gap.isNotEmpty()) {
            val breaks = gap.count { it == '\n' }
            append(if (breaks > 0) "\n".repeat(minOf(breaks, 2)) else " ")
        }
        gap.clear()
        if (start < 0) start = length
        append(char)
    }
    return start
}

private fun AnnotatedString.Builder.style(
    inline: Inline,
    start: Int,
) {
    if (inline.code) addStyle(SpanStyle(fontFamily = FontFamily.Monospace), start, length)
    val href = inline.href ?: return
    val underline = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    addLink(LinkAnnotation.Url(href, underline), start, length)
}
