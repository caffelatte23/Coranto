package io.github.caffelatte23.coranto.core

import org.jsoup.nodes.Document
import java.net.URI

data class PageMeta(
    val image: String?,
    val chars: Int,
)

fun pageMeta(doc: Document): PageMeta {
    val image =
        listOf("meta[property=og:image]", "meta[name=twitter:image]").firstNotNullOfOrNull { selector ->
            doc
                .selectFirst(selector)
                ?.takeIf { it.attr("content").isNotBlank() }
                ?.absUrl("content")
                ?.takeIf { it.startsWith("https://") && runCatching { URI(it).host }.getOrNull() != null }
        }
    val main = doc.selectFirst("article") ?: doc.selectFirst("main") ?: doc.body()
    main.select("script, style, nav, header, footer, aside").remove()
    return PageMeta(image, main.text().count { !it.isWhitespace() })
}

private const val MINIMUM = 200
private const val CPM = 500

fun minutesOf(chars: Int): Int? = if (chars < MINIMUM) null else (chars - 1) / CPM + 1
