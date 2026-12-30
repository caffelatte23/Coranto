package io.github.caffelatte23.coranto.data.search

import io.github.caffelatte23.coranto.core.searchWords
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.ArticleDao
import io.github.caffelatte23.coranto.data.db.ArticleMatch

private const val HITS = 200

data class Narrowed(
    val cards: List<ArticleCard>,
    /** すべての言葉を含む記事がなく、文から切り出した語のどれかに広げた */
    val widened: Boolean,
)

/** 届いた記事から、文字の一致で探す */
class ArticleSearch(
    private val articles: ArticleDao,
) {
    /** すべての言葉を含む記事。なければ、文から切り出した語のどれかを含む記事。新しい順 */
    suspend fun narrow(query: String): Narrowed {
        val words = searchWords(query)
        var found: List<ArticleMatch> = emptyList()
        words.all.forEachIndexed { index, word ->
            val next = matches(word)
            val ids = next.mapTo(HashSet()) { it.id }
            found = if (index == 0) next else found.filter { it.id in ids }
        }
        val widened = found.isEmpty()
        if (widened) {
            found =
                words.any
                    .flatMap { matches(it) }
                    .distinct()
                    .sortedWith(compareByDescending<ArticleMatch> { it.publishedAt }.thenByDescending { it.id })
        }
        val cards = articles.cardsById(found.take(HITS).map { it.id })
        return Narrowed(cards, widened && cards.isNotEmpty())
    }

    private suspend fun matches(word: String): List<ArticleMatch> =
        articles.matches(word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"))
}
