package io.github.caffelatte23.coranto.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.theme.CorantoColors
import io.github.caffelatte23.coranto.theme.CorantoTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private const val SHARE = 0.42f
private val Limit = 110.dp

/** これを超えて動かした分は、ゆっくり付いてくる */
private const val DRAG = 0.3f
private const val VANISH = 200
private const val EXIT = 0.6f
private val fade = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
private const val BACK = 380
private val spring = CubicBezierEasing(0.25f, 1.45f, 0.45f, 1f)

/** 端末の戻る操作に使われる、画面の左右の端 */
internal val Edge = 24.dp

/** これより狭い面は、下の文字を縦に並べる */
private val Narrow = 200.dp

fun swipeLimit(width: Dp): Dp = min(width * SHARE, Limit)

/** [flies] は、決まったら面が「あとで読む」へ飛ぶ */
data class SwipeAction(
    val label: String,
    val flies: Boolean = false,
    val vanishes: Boolean = false,
    val run: suspend () -> Unit,
)

/** 1つの面の動き。指の処理と下地の絵が共に使う */
private class SwipeState(
    private val scope: CoroutineScope,
    val right: State<SwipeAction?>,
    val left: State<SwipeAction?>,
    private val fly: FlyState?,
    val layer: GraphicsLayer,
) {
    val offset = Animatable(0f)
    var gone by mutableFloatStateOf(0f)
    var placed: LayoutCoordinates? = null

    private var leaving = false

    fun run(
        action: SwipeAction,
        swipe: Boolean = false,
    ) {
        if (leaving) return
        leaving = swipe && action.vanishes
        scope.launch {
            val bounds = placed?.takeIf { it.isAttached }?.boundsInRoot()
            if (action.flies && fly != null && bounds != null) fly.launch(layer.toImageBitmap(), bounds)
            try {
                if (leaving) {
                    animate(0f, 1f, animationSpec = tween(VANISH, easing = fade)) { value, _ -> gone = value }
                }
            } finally {
                // 途中でタブを離れても、確定した操作は反映する。
                action.run()
            }
        }
    }

    fun follow(to: Float) {
        if (leaving) return
        scope.launch { offset.snapTo(to) }
    }

    /** 一覧に残る面だけ、離した位置から元に戻す */
    fun release(
        moved: Float,
        limit: Float,
    ) {
        if (abs(moved) >= limit) {
            val action = (if (moved > 0) right else left).value
            if (action != null) run(action, swipe = true)
            if (action?.vanishes == true) return
        }
        scope.launch { offset.animateTo(0f, tween(BACK, easing = spring)) }
    }
}

/** 端の外で始まり、横だと決まった動きだけを追う */
private suspend fun PointerInputScope.swipes(
    state: SwipeState,
    windowWidth: () -> Int,
    onPass: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val x = (state.placed?.positionInWindow()?.x ?: 0f) + down.position.x
    val inside = x >= Edge.toPx() && x <= windowWidth() - Edge.toPx()
    val movable = state.right.value != null || state.left.value != null
    var moved = (if (inside && movable) awaitSideways(down) else null) ?: return@awaitEachGesture
    val limit = swipeLimit(size.width.toDp()).toPx()
    var passed = false
    val released =
        follow(down) { delta ->
            moved += delta
            val over = abs(moved) - limit
            if (over >= 0 && !passed) {
                onPass()
                passed = true
            }
            state.follow(if (over < 0) moved else sign(moved) * (limit + over * DRAG))
        }
    state.release(if (released) moved else 0f, limit)
}

/** 面の下に、離したら何が起きるかを出す */
private fun Modifier.ground(
    state: SwipeState,
    measurer: TextMeasurer,
    style: TextStyle,
    colors: CorantoColors,
) = drawWithContent {
    val at = state.offset.value
    val action = (if (at > 0) state.right else state.left).value
    if (state.gone == 0f && at != 0f && action != null) {
        val hit = abs(at) >= swipeLimit(size.width.toDp()).toPx()
        val filled = if (at > 0) colors.co else colors.ink
        val ink = if (at > 0) colors.tx else colors.bg
        drawRect(if (hit) filled else colors.band)
        drawLabel(measurer, action.label, style.copy(color = if (hit) ink else colors.mut), at > 0)
    }
    drawContent()
}

/**
 * 左右に動かせる面。[content] に渡す Modifier は、押せる要素そのものに付ける。
 * 読み上げの操作メニューは、そこに付けないと出ない
 */
@Composable
fun SwipeFace(
    right: SwipeAction?,
    left: SwipeAction?,
    modifier: Modifier = Modifier,
    fly: FlyState? = null,
    content: @Composable (Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val toRight = rememberUpdatedState(right)
    val toLeft = rememberUpdatedState(left)
    val layer = rememberGraphicsLayer()
    val state = remember(scope, fly, layer) { SwipeState(scope, toRight, toLeft, fly, layer) }
    val haptic by rememberUpdatedState(LocalHapticFeedback.current)
    val window by rememberUpdatedState(LocalWindowInfo.current)
    val colors = CorantoTheme.colors
    val style = CorantoTheme.type.tile.copy(fontSize = 14.sp, lineHeight = 1.15.em, textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    val actions =
        listOfNotNull(right, left).map {
            CustomAccessibilityAction(it.label) {
                state.run(it)
                true
            }
        }
    Box(
        modifier
            .onPlaced { state.placed = it }
            .pointerInput(state) {
                swipes(state, { window.containerSize.width }) {
                    haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                }
            }.ground(state, measurer, style, colors),
        propagateMinConstraints = true,
    ) {
        content(
            Modifier
                .semantics { if (actions.isNotEmpty()) customActions = actions }
                .offset { IntOffset(state.offset.value.roundToInt(), 0) }
                .drawWithContent {
                    layer.alpha = 1f - state.gone
                    layer.translationX = (-size.width * EXIT - state.offset.value) * state.gone
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
                // 地の色がない面は、下の文字が透けないようにする
                .background(colors.bg),
        )
    }
}

private fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    label: String,
    style: TextStyle,
    atStart: Boolean,
) {
    val shown = if (size.width < Narrow.toPx()) label.toList().joinToString("\n") else label
    val text = measurer.measure(shown, style)
    val pad = 16.dp.toPx()
    val left = if (atStart) pad else size.width - pad - text.size.width
    drawText(text, topLeft = Offset(left, (size.height - text.size.height) / 2))
}

/** 横に動かすと決まるまで待つ。縦が先なら null。決まれば、そこまでの横の動きを返す */
internal suspend fun AwaitPointerEventScope.awaitSideways(
    down: PointerInputChange,
    seen: (PointerInputChange) -> Unit = {},
): Float? {
    var total = Offset.Zero
    var change: PointerInputChange?
    do {
        change = awaitPointerEvent().changes.firstOrNull { it.id == down.id && it.pressed && !it.isConsumed }
        change?.let(seen)
        total += change?.positionChange() ?: Offset.Zero
    } while (change != null && total.getDistance() <= viewConfiguration.touchSlop)
    if (change == null || abs(total.x) <= abs(total.y)) return null
    change.consume()
    return total.x
}

/** 指を離すまで追う。取り消されたら false */
internal suspend fun AwaitPointerEventScope.follow(
    down: PointerInputChange,
    seen: (PointerInputChange) -> Unit = {},
    onMove: (Float) -> Unit,
): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        if (change == null || change.isConsumed) return false
        seen(change)
        onMove(change.positionChange().x)
        val released = !change.pressed
        change.consume()
        if (released) return true
    }
}
