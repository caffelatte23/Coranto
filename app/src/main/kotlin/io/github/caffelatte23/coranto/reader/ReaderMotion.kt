package io.github.caffelatte23.coranto.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.ui.Edge
import io.github.caffelatte23.coranto.ui.awaitSideways
import io.github.caffelatte23.coranto.ui.follow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 指で戻す・めくるとき、ここを超えて離すと決まる（画面の幅に対する割合） */
private const val BEYOND = 0.3f

/** これより速く左へ弾いたら、手前で離してもめくる（dp/秒） */
private const val FLICK = 420

/** 下のメニューが下がる高さ（dp） */
private const val NAV = 64

/** 記事の開き閉じ。動いている間の次の操作は、残りを飛ばしてすぐ受ける */
@Stable
class ReaderMotion(
    val stack: ReaderStack,
    private val scope: CoroutineScope,
) {
    val anchors = Anchors()
    val gaze = GazeState(scope, open = stack.pages.isNotEmpty())
    val turner = PageTurner(stack, scope)

    /** 閉じている途中。この間は、下の紙面に触れる */
    var closing by mutableStateOf(false)
        private set
    private var job: Job? = null

    private val top get() = (stack.pages.lastOrNull() as? Page.Article)?.id

    fun open(
        id: Long,
        order: List<Long>,
    ) = open(Page.Article(id, order))

    fun open(page: Page.Article) {
        job?.cancel()
        closing = false
        turner.stop()
        val face = faceOf(page.id)
        stack.open(page)
        gaze.aim(face)
        job = scope.launch { if (face != null) gaze.open(face) else gaze.settle() }
    }

    fun close() {
        // 閉じている途中でもう一度戻ったら、すぐに閉じる
        if (closing) return finish()
        turner.stop()
        job?.cancel()
        closing = true
        job =
            scope.launch {
                aim()
                gaze.back()
                finish()
            }
    }

    /** 指で戻し始めるとき、戻り先の面を先に決める */
    fun hold() {
        turner.stop()
        job?.cancel()
        job = scope.launch { aim() }
    }

    fun drag(progress: Float) = gaze.drag(progress)

    fun settle() {
        job?.cancel()
        job = scope.launch { gaze.settle() }
    }

    private fun finish() {
        job?.cancel()
        closing = false
        stack.close()
    }

    /** 画面の上での面の位置 */
    private fun faceOf(id: Long) = anchors.rect(id)?.translate(gaze.origin)

    private suspend fun aim() {
        val id = top ?: return
        if (!visible(id)) {
            anchors.reveal(id)
            withFrameNanos {}
        }
        gaze.aim(faceOf(id))
    }

    private fun visible(id: Long): Boolean {
        val face = faceOf(id) ?: return false
        return face.top >= gaze.origin.y && face.bottom <= gaze.screen.height
    }
}

@Composable
fun rememberReaderMotion(stack: ReaderStack): ReaderMotion {
    val scope = rememberCoroutineScope()
    return remember(stack, scope) { ReaderMotion(stack, scope) }
}

/** 紙面を1枚の紙として動かす */
fun Modifier.paper(motion: ReaderMotion) = with(motion.gaze) { sheet() }.then(motion.anchors.sheetModifier)

/** 記事を開くと、下のメニューは下がる */
fun Modifier.lowered(motion: ReaderMotion) =
    graphicsLayer { translationY = if (motion.stack.pages.isNotEmpty()) NAV.dp.toPx() * motion.gaze.p else 0f }

/** 記事を右へ動かすと紙面へ戻る道のりをなぞり、左へ動かすと紙をめくる。端から始まる動きは端末の戻る操作に任せる */
fun Modifier.sideways(
    motion: ReaderMotion,
    onLast: () -> Unit,
) = pointerInput(motion, onLast) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        motion.turner.landNow()
        val inside = down.position.x >= Edge.toPx() && down.position.x <= size.width - Edge.toPx()
        // フレームが遅れると指の動きはまとめて届くので、途中の点もすべて速さに入れる
        val speed = VelocityTracker().apply { addPointerInputChange(down) }
        val moved = (if (inside) awaitSideways(down, speed::addPointerInputChange) else null) ?: return@awaitEachGesture
        if (moved > 0) back(motion, down, moved) else forward(motion, down, moved, speed, onLast)
    }
}

private suspend fun AwaitPointerEventScope.back(
    motion: ReaderMotion,
    down: PointerInputChange,
    start: Float,
) {
    var moved = start
    motion.hold()
    val released =
        follow(down) { delta ->
            moved += delta
            motion.drag(moved / size.width)
        }
    if (released && moved > size.width * BEYOND) motion.close() else motion.settle()
}

private suspend fun AwaitPointerEventScope.forward(
    motion: ReaderMotion,
    down: PointerInputChange,
    start: Float,
    speed: VelocityTracker,
    onLast: () -> Unit,
) {
    val top = motion.stack.pages.lastOrNull() as? Page.Article
    val ahead =
        motion.turner.turn.ahead
            ?.takeIf { it.id == top?.id } ?: return
    var moved = start
    motion.turner.stop()
    motion.turner.turn.under = ahead.next
    val released =
        follow(down, speed::addPointerInputChange) { delta ->
            moved += delta
            motion.turner.turn.drag(-moved / size.width)
        }
    val flicked = speed.calculateVelocity().x < -FLICK.dp.toPx()
    val meant = released && (flicked || -moved > size.width * BEYOND)
    if (meant && ahead.next != null) {
        ahead.markRead()
        motion.turner.turnTo(ahead.next)
    } else {
        if (meant) onLast()
        motion.turner.turnBack()
    }
}
