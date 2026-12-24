package io.github.caffelatte23.coranto.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max

// 値と曲線は、プロトタイプの turn と finishTurn
private const val ANGLE = -96f
private const val SHIFT = 14
private const val PERSPECTIVE = 1500f
private const val INCH = 72f
private const val MIDDLE = 0.5f
private const val BENEATH = 0.965f
private const val SHADE = 0.5f
private const val DARK = 0.6f
private const val LIGHT = 0.12f
private const val RESIST = 0.2f
private const val HELD = 40
private const val TURN = 300
private const val TAIL = 60
private const val BACK = 320
private val out = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val whole = CubicBezierEasing(0.45f, 0.05f, 0.2f, 1f)

/** 一番上の記事から見た、次の記事（なければ null）と、今の記事を既読にする方法 */
data class Ahead(
    val id: Long,
    val next: Long?,
    val markRead: () -> Unit,
)

/** 紙をめくる進み具合。0でめくっていない、1でめくり終わり */
@Stable
class PageTurnState {
    var p by mutableFloatStateOf(0f)
        private set

    /** 下に敷いている次の記事。null のままめくると、抵抗して動くだけ */
    var under by mutableStateOf<Long?>(null)
    var ahead: Ahead? = null

    fun drag(progress: Float) {
        p = progress.coerceIn(0f, 1f)
    }

    suspend fun finish() {
        val easing = if (p > 0f) out else whole
        Animatable(p).animateTo(1f, tween((TURN * (1 - p)).toInt() + TAIL, easing = easing)) { p = value }
    }

    suspend fun cancel() {
        Animatable(p).animateTo(0f, tween(BACK, easing = out)) { p = value }
    }

    fun clear() {
        under = null
        p = 0f
    }
}

/** めくりの始まりと終わり */
class PageTurner(
    private val stack: ReaderStack,
    private val scope: CoroutineScope,
) {
    val turn = PageTurnState()
    private var job: Job? = null
    private var landing: (() -> Unit)? = null

    /** [next] をめくって一番上にする */
    fun turnTo(next: Long) {
        val page = stack.pages.lastOrNull() as? Page.Article ?: return
        landNow()
        job?.cancel()
        turn.under = next
        landing = {
            stack.replaceTop(page.copy(id = next))
            turn.clear()
        }
        job =
            scope.launch {
                turn.finish()
                landNow()
            }
    }

    /** めくりかけを戻す */
    fun turnBack() {
        job?.cancel()
        job =
            scope.launch {
                turn.cancel()
                turn.clear()
            }
    }

    /** めくっている途中の次の操作は、残りを飛ばして受ける */
    fun landNow() {
        val land = landing ?: return
        landing = null
        job?.cancel()
        land()
    }

    /** めくりかけを残さない */
    fun stop() {
        landNow()
        job?.cancel()
        turn.clear()
    }
}

/** めくる紙（[front]）と、その下の紙の動き */
fun Modifier.sheetOfPaper(
    turn: PageTurnState,
    front: Boolean,
): Modifier =
    if (front) {
        graphicsLayer {
            if (turn.under == null) {
                translationX = max(-HELD.dp.toPx(), -turn.p * size.width * RESIST)
                return@graphicsLayer
            }
            if (turn.p <= 0f) return@graphicsLayer
            transformOrigin = TransformOrigin(0f, MIDDLE)
            rotationY = ANGLE * turn.p
            translationX = -SHIFT.dp.toPx() * turn.p
            cameraDistance = PERSPECTIVE * density / INCH
        }.drawWithContent {
            drawContent()
            if (turn.under != null && turn.p > 0f) {
                val shade =
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = DARK),
                        DARK to Color.Black.copy(alpha = LIGHT),
                    )
                drawRect(shade, alpha = turn.p * SHADE)
            }
        }
    } else {
        graphicsLayer {
            scaleX = lerp(BENEATH, 1f, turn.p)
            scaleY = scaleX
        }.clearAndSetSemantics {}
    }
