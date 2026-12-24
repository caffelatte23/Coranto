package io.github.caffelatte23.coranto.sources

/** OPML の読み込みと書き出しの結果 */
sealed interface OpmlNotice {
    data class Imported(
        val count: Int,
    ) : OpmlNotice

    data object ImportFailed : OpmlNotice

    data object Exported : OpmlNotice

    data object ExportFailed : OpmlNotice
}
