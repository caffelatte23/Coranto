package io.github.caffelatte23.coranto.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.caffelatte23.coranto.core.backMillis
import io.github.caffelatte23.coranto.core.clipProgress
import io.github.caffelatte23.coranto.core.gaze
import io.github.caffelatte23.coranto.core.openMillis
import io.github.caffelatte23.coranto.core.pageAlpha
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

/** 行き先の中心の高さ（画面の高さに対する割合） */
private const val GOAL = 0.4f
private const val LIFT = 0.025f
private const val ZOOMED = 0.35f
private const val DRAGGED = 0.8f
private const val SETTLE = 240
private const val DROP = 60
private const val SHRUNK = 0.94f

// プロトタイプの GAZE と同じ曲線
private const val SLOW = 0.45f
private const val PUSH = 1.65f
private const val BRAKE = 1.1f
private const val SOFT = 1.6f
private val look =
    Easing { time ->
        val eased = time * (SLOW + time * (PUSH - BRAKE * time))
        1 - (1 - eased).pow(SOFT)
    }
private val settling = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/** 紙面（p=0）と記事（p=1）の間の進み具合。紙面の面の位置がないときは、記事を下へ引いて閉じる */
@Stable
class GazeState(
    private val scope: CoroutineScope,
    open: Boolean = false,
) {
    private val progress = Animatable(if (open) 1f else 0f)
    val p get() = progress.value

    /** 紙面の面の位置と、画面の大きさ */
    private var from by mutableStateOf<Rect?>(null)
    var screen = Size.Zero

    /** 紙面の動かす部分が、画面のどこから始まるか */
    var origin = Offset.Zero
        private set
    private var lift = 0f

    fun aim(face: Rect?) {
        from = face?.takeIf { it.width > 0 && it.height > 0 }
    }

    suspend fun open(from: Rect) {
        progress.snapTo(0f)
        aim(from)
        val zoom = screen.width / from.width
        val far =
            if (screen.height > 0) {
                val across = screen.width / 2 - from.center.x
                val down = screen.height * GOAL - from.center.y
                hypot(across, down) / screen.height + ln(zoom) * ZOOMED
            } else {
                0f
            }
        lift = LIFT
        progress.animateTo(1f, tween(openMillis(far), easing = look))
        lift = 0f
    }

    suspend fun back() {
        lift = 0f
        progress.animateTo(0f, tween(backMillis(p), easing = look))
    }

    /** 指で戻している間。進みは 0〜1 */
    fun drag(progress: Float) {
        scope.launch { this@GazeState.progress.snapTo(1 - progress.coerceIn(0f, 1f) * DRAGGED) }
    }

    suspend fun settle() {
        lift = 0f
        progress.animateTo(1f, tween(SETTLE, easing = settling))
    }

    /** 紙面の側の動き */
    fun Modifier.sheet() =
        onPlaced { origin = it.positionInRoot() }.graphicsLayer {
            val face = from
            if (face == null || p <= 0f || screen.width <= 0) return@graphicsLayer
            val pose = pose(face)
            transformOrigin = TransformOrigin(0f, 0f)
            // 面の位置も基準点も画面の左上で測るので、紙面の始まる位置の分を戻す
            translationX = pose.x + (pose.scale - 1) * origin.x
            translationY = pose.y + (pose.scale - 1) * origin.y
            scaleX = pose.scale
            scaleY = pose.scale
        }

    /** 記事の側の動き。面の形から画面全体へ広がる */
    fun Modifier.article() =
        graphicsLayer {
            val face = from
            if (p >= 1f) return@graphicsLayer
            if (face == null || screen.width <= 0) {
                alpha = p
                translationY = DROP.dp.toPx() * (1 - p)
                scaleX = lerp(SHRUNK, 1f, p)
                scaleY = scaleX
                return@graphicsLayer
            }
            val pose = pose(face)
            val zoom = screen.width / face.width
            val scale = pose.scale / zoom
            transformOrigin = TransformOrigin(0f, 0f)
            translationX = pose.x - scale * (screen.width / 2 - zoom * face.center.x)
            translationY = pose.y - scale * (screen.height * GOAL - zoom * face.center.y)
            scaleX = scale
            scaleY = scale
            alpha = pageAlpha(p)
        }.drawWithContent {
            val face = from
            val rest = 1 - clipProgress(p)
            if (face == null || rest <= 0f) return@drawWithContent drawContent()
            // p=1 の紙面で、面が映る位置
            val zoom = screen.width / face.width
            val x = screen.width / 2 - zoom * face.center.x
            val y = screen.height * GOAL - zoom * face.center.y
            clipRect(
                left = lerp(0f, zoom * face.left + x, rest),
                top = lerp(0f, zoom * face.top + y, rest),
                right = lerp(size.width, zoom * face.right + x, rest),
                bottom = lerp(size.height, zoom * face.bottom + y, rest),
            ) { this@drawWithContent.drawContent() }
        }

    private fun pose(face: Rect) =
        gaze(
            p,
            face.center.x,
            face.center.y,
            screen.width / 2,
            screen.height * GOAL,
            screen.width / face.width,
            lift,
        )
}
