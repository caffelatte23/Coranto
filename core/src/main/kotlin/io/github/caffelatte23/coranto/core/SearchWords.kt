package io.github.caffelatte23.coranto.core

data class SearchWords(
    val all: List<String>,
    val any: List<String>,
)

private val spaces = Regex("[\\s　]+")

// 漢字・カタカナ・英数字の2文字以上の続き
private val terms = Regex("[\\p{script=Han}々ァ-ヺー-ヾｦ-ﾟA-Za-z0-9Ａ-Ｚａ-ｚ０-９]{2,}")

/** [SearchWords.all] で0件のときに、[SearchWords.any] に広げる */
fun searchWords(query: String): SearchWords =
    SearchWords(
        all = query.split(spaces).filter { it.isNotEmpty() }.distinct(),
        any =
            terms
                .findAll(query)
                .map { it.value }
                .distinct()
                .toList(),
    )
