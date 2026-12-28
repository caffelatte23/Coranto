package io.github.caffelatte23.coranto.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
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
import kotlin.math.roundToInt

// 引いて更新で届いた記事を、区切って送り出す
private const val FEED = 1150
private const val STEPS = 9

private const val SMALL = 150
private const val DIM = 0.3f
private val out = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val press = Easing { time -> (floor(time * STEPS) + out.transform(time * STEPS % 1f)) / STEPS }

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
