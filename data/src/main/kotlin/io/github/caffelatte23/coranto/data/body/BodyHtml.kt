package io.github.caffelatte23.coranto.data.body

import org.jsoup.Jsoup
import org.jsoup.nodes.TextNode
import org.jsoup.safety.Cleaner
import org.jsoup.safety.Safelist

private const val MINIMUM = 200

private val cleaner =
    Cleaner(
        Safelist
            .none()
            .addTags("p", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "blockquote", "pre", "code", "img", "a")
            .addAttributes("img", "src")
            .addAttributes("a", "href")
            .addProtocols("img", "src", "http", "https")
            .addProtocols("a", "href", "http", "https"),
    )

fun cleanBody(
    html: String,
    baseUrl: String,
): String? {
    val document = Jsoup.parseBodyFragment(html, baseUrl)
    document.select("script, style, iframe, object, embed").remove()
    document.select("br").forEach { it.replaceWith(TextNode("\n")) }
    for (row in document.select("tr")) {
        val line = row.children().joinToString(" ") { it.text() }
        row.tagName("p").text(line)
    }
    val cleaned = cleaner.clean(document)
    cleaned.outputSettings().prettyPrint(false)
    val body = cleaned.body().html()
    return body.takeIf { plainText(it).length >= MINIMUM }
}

fun plainText(html: String): String = Jsoup.parse(html).text()
