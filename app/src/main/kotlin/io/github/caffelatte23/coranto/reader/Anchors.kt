package io.github.caffelatte23.coranto.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.modifier.modifierLocalOf
import androidx.compose.ui.modifier.modifierLocalProvider

/** 送った先の面は、画面の高さのこの分の1だけ下に置く */
private const val BELOW = 4

private val Found = modifierLocalOf<Anchors?> { null }

/** 紙面にある面の位置。記事との間を動かすのに使う */
class Anchors {
    private val faces = mutableMapOf<Long, LayoutCoordinates>()
    private val shown = mutableMapOf<LayoutCoordinates, Long>()
    private var sheet: LayoutCoordinates? = null

    /** 面が見える位置まで一覧を送る。一覧にない記事なら何もしない */
    var reveal: suspend (Long) -> Unit = {}

    /** 紙面の側の、動かす層の内側に付ける */
    val sheetModifier: Modifier =
        Modifier.modifierLocalProvider(Found) { this }.onPlaced { sheet = it }

    internal fun place(
        id: Long,
        at: LayoutCoordinates,
    ) {
        faces[id] = at
        shown[at] = id
    }

    /** 動かす前の紙面の上での位置。面がなければ null */
    fun rect(id: Long): Rect? {
        val root = sheet?.takeIf { it.isAttached }
        // 一覧が面を使い回すと、別の記事を映していることがある
        val face = faces[id]?.takeIf { it.isAttached && shown[it] == id }
        return if (root == null || face == null) null else root.localBoundingBoxOf(face, clipBounds = false)
    }
}

private class Slot {
    var anchors: Anchors? = null
}

/** この面が記事 [id] のものだと知らせる */
@Composable
fun Modifier.anchor(id: Long): Modifier {
    val slot = remember { Slot() }
    return modifierLocalConsumer { slot.anchors = Found.current }.onPlaced { slot.anchors?.place(id, it) }
}

/** [list] で、記事 [id] が何番目にあるかを [indexOf] で答える */
@Composable
fun Modifier.revealing(
    list: LazyListState,
    indexOf: (Long) -> Int,
): Modifier {
    val slot = remember { Slot() }
    return modifierLocalConsumer {
        slot.anchors = Found.current
        slot.anchors?.reveal = { id ->
            val index = indexOf(id)
            // 固定の見出しに隠れないように、少し下に置く
            if (index >= 0) list.scrollToItem(index, -list.layoutInfo.viewportSize.height / BELOW)
        }
    }
}
