package io.github.caffelatte23.coranto.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

private const val FLIGHT = 560
private const val MID = 0.4f
private const val SHRUNK = 0.55f
private const val SMALLEST = 0.06f
private const val FADED = 0.9f
private const val BOUNCE = 320
private const val JUMP = -7f
private const val ACROSS = 0.35f
private const val DOWN = 0.2f
private val Lift = 40.dp
private val path = CubicBezierEasing(0.45f, 0f, 0.4f, 1f)

internal class Flight(
    val image: ImageBitmap,
    val from: Rect,
)

/** 保存した面が、下のメニューの「あとで読む」へ飛ぶ */
@Stable
class FlyState {
    internal var flight by mutableStateOf<Flight?>(null)

    /** 飛んでいく先。下のメニューが置いた場所を入れる */
    var target = Rect.Zero

    /** 届いたときに、行き先が跳ねる高さ */
    val bounce = Animatable(0f)

    fun launch(
        image: ImageBitmap,
        from: Rect,
    ) {
        flight = Flight(image, from)
    }
}

@Composable
fun FlyToSaved(
    state: FlyState,
    modifier: Modifier = Modifier,
) {
    val flight = state.flight ?: return
    val progress = remember(flight) { Animatable(0f) }
    LaunchedEffect(flight) {
        progress.animateTo(1f, tween(FLIGHT, easing = path))
        state.bounce.animateTo(
            0f,
            keyframes {
                durationMillis = BOUNCE
                JUMP at BOUNCE / 2 using LinearOutSlowInEasing
            },
        )
        state.flight = null
    }
    Canvas(modifier.fillMaxSize()) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val move = state.target.center - flight.from.center
        val mid = Offset(move.x * ACROSS, move.y * DOWN - Lift.toPx())
        val first = t < MID
        val part = if (first) t / MID else (t - MID) / (1 - MID)
        val at = if (first) mid * part else mid + (move - mid) * part
        val scale = if (first) lerp(1f, SHRUNK, part) else lerp(SHRUNK, SMALLEST, part)
        withTransform({
            translate(flight.from.left + at.x, flight.from.top + at.y)
            scale(scale, scale, Offset(flight.from.width / 2, flight.from.height / 2))
        }) {
            drawImage(flight.image, alpha = if (first) 1f else lerp(1f, FADED, part))
        }
    }
}
