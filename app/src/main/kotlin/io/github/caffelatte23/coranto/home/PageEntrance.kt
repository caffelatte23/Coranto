package io.github.caffelatte23.coranto.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

// 起動直後に1件ずつ組む（ミリ秒）
private const val PIECE = 300
private const val NEXT = 28

/** 画面に入りきらない分は、同時に組む */
private const val PIECES = 20

// 引いて更新で届いた記事を、区切って送り出す
private const val FEED = 1150
private const val STEPS = 9

private const val SMALL = 150
private const val DIM = 0.3f
private val out = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val press = Easing { time -> (floor(time * STEPS) + out.transform(time * STEPS % 1f)) / STEPS }

/** 起動直後の1回だけ、[ready] になったら面を順に組む。返すのは、何番目の面かに応じた Modifier */
@Composable
fun rememberEntrance(ready: Boolean): (Int) -> Modifier {
    var played by rememberSaveable { mutableStateOf(false) }
    val end = (PIECE + NEXT * PIECES).toFloat()
    val time = remember { Animatable(if (played) end else 0f) }
    LaunchedEffect(ready) {
        if (ready && !played) {
            time.animateTo(end, tween(end.toInt(), easing = LinearEasing))
            played = true
        }
    }
    return { index ->
        val shown = { out.transform(((time.value - min(index, PIECES) * NEXT) / PIECE).coerceIn(0f, 1f)) }
        Modifier
            .graphicsLayer { translationY = (22.dp * (1 - shown())).toPx() }
            .drawWithContent {
                // 組み終わったら切り抜かない。左右に動かした面が余白に出られる
                val part = shown()
                if (part < 1f) {
                    clipRect(bottom = size.height * part) { this@drawWithContent.drawContent() }
                } else {
                    drawContent()
                }
            }
    }
}

/** [key] が変わったら、[from] の側から小さく動いて収まる。最初は動かない */
@Composable
fun Modifier.settle(
    key: Any,
    x: Int = 0,
    y: Int = 0,
): Modifier {
    val moved = remember { Animatable(1f) }
    var last by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (key != last) {
            last = key
            moved.snapTo(0f)
            moved.animateTo(1f, tween(SMALL))
        }
    }
    return graphicsLayer {
        alpha = DIM + (1 - DIM) * moved.value
        translationX = x.dp.toPx() * (1 - moved.value)
        translationY = y.dp.toPx() * (1 - moved.value)
    }
}

/** [key] が変わるたびに、上から送り出して高さを広げる */
@Composable
fun Modifier.fedIn(key: String): Modifier {
    var seen by rememberSaveable { mutableStateOf("") }
    val fed = remember { Animatable(1f) }
    LaunchedEffect(key) {
        if (key != seen) {
            fed.snapTo(0f)
            seen = key
            fed.animateTo(1f, tween(FEED, easing = press))
        }
    }
    return drawWithContent {
        if (key == seen && fed.value >= 1f) drawContent() else clipRect { this@drawWithContent.drawContent() }
    }.layout { measurable, constraints ->
        val content = measurable.measure(constraints)
        val height = if (key == seen) (content.height * fed.value).roundToInt() else 0
        layout(content.width, height) { content.place(0, height - content.height) }
    }
}
