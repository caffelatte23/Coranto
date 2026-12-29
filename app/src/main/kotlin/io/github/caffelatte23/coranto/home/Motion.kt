package io.github.caffelatte23.coranto.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private const val SMALL = 150
private const val DIM = 0.3f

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
