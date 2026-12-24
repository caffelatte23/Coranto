package io.github.caffelatte23.coranto.core

import kotlin.math.min

data class Item(
    val id: Long,
    val title: String,
    val digest: Boolean = false,
)

sealed interface Block {
    data class Hero(
        val item: Item,
    ) : Block

    data class TallLeft(
        val tall: Item,
        val top: Item,
        val bottom: Item,
    ) : Block

    data class TallRight(
        val top: Item,
        val bottom: Item,
        val tall: Item,
    ) : Block

    data class Two(
        val left: Item,
        val right: Item,
    ) : Block

    data class Wide(
        val item: Item,
    ) : Block

    data class Headline(
        val item: Item,
    ) : Block

    data object Shelf : Block
}

/** 面の中の記事を、見せる順に返す */
val Block.items: List<Item>
    get() =
        when (this) {
            is Block.Hero -> listOf(item)
            is Block.TallLeft -> listOf(tall, top, bottom)
            is Block.TallRight -> listOf(top, bottom, tall)
            is Block.Two -> listOf(left, right)
            is Block.Wide -> listOf(item)
            is Block.Headline -> listOf(item)
            Block.Shelf -> emptyList()
        }

// 定数名はktlintとdetektの決まりを両方満たすため1語にする
private const val HALF = 0.55 // 半角1字の幅（全角が1）
private const val LONG = 40 // 全角でこの字数を超えると長い見出し
private const val TRIO = 3 // 長い面1つと小さい面2つ
private const val COLORS = 5

/** 小さい面（1行に全角10字）で5行以上になるか。半角は0.55字と数える */
private fun Item.isLong() = !digest && title.sumOf { if (it.code <= Byte.MAX_VALUE) HALF else 1.0 } > LONG

fun frontPage(
    items: List<Item>,
    digest: Item? = null,
): List<Block> {
    if (items.isEmpty()) return listOfNotNull(digest?.let { Block.Wide(it) })
    val q = items.toMutableList()
    if (digest != null) q.add(min(2, q.size), digest)
    val out = mutableListOf<Block>()
    var sheet = 0
    while (q.isNotEmpty()) {
        val odd = sheet % 2 == 0 // 1枚目の型
        if (odd) out += Block.Hero(q.removeAt(0))
        q.moveLongToWide(odd)
        val g = List(min(TRIO, q.size)) { q.removeAt(0) }
        if (g.isNotEmpty()) out += row(g, odd)
        if (q.isNotEmpty()) out += below(q.removeAt(0), odd)
        if (sheet == 0) out += Block.Shelf
        sheet++
    }
    return out
}

/** 長い見出しが小さい面に来たら、下の横長の面と入れ替える */
private fun MutableList<Item>.moveLongToWide(odd: Boolean) {
    if (size <= TRIO || this[TRIO].isLong()) return
    val i = (if (odd) 1..2 else 0..1).firstOrNull { this[it].isLong() } ?: return
    this[i] = set(TRIO, this[i])
}

/** 1〜3件を横に並べる段 */
private fun row(
    g: List<Item>,
    odd: Boolean,
): Block =
    when (g.size) {
        TRIO -> if (odd) Block.TallLeft(g[0], g[1], g[2]) else Block.TallRight(g[0], g[1], g[2])
        2 -> Block.Two(g[0], g[1])
        else -> Block.Wide(g[0])
    }

/** 段の下に置く横長の面 */
private fun below(
    item: Item,
    odd: Boolean,
): Block = if (odd) Block.Wide(item) else Block.Headline(item)

/** 5色の番号。並んだ面で重なったら、後ろの面を次の色へずらす */
fun faceColors(ids: List<Long>): List<Int> =
    buildList {
        for (id in ids) add(generateSequence((id % COLORS).toInt()) { (it + 1) % COLORS }.first { it !in this })
    }
