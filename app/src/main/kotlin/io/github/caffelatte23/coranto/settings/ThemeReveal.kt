package io.github.caffelatte23.coranto.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import io.github.caffelatte23.coranto.theme.CorantoColors
import io.github.caffelatte23.coranto.theme.CorantoTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

private const val OPEN = 400
private val easing = CubicBezierEasing(0.4f, 0f, 0.1f, 1f)

internal class Copy(
    val image: ImageBitmap,
    val colors: CorantoColors,
)

/** テーマを変える前の画面を写しておき、新しい画面を押した場所から円く広げる */
@Stable
class RevealState internal constructor(
    internal val layer: GraphicsLayer,
    private val scope: CoroutineScope,
) {
    internal var old by mutableStateOf<Copy?>(null)
    internal val progress = Animatable(0f)
    internal var touched = Offset.Zero
    internal var shown: CorantoColors? = null
    private var job: Job? = null

    val covering: Boolean get() = old != null

    fun reveal(change: () -> Unit) {
        val colors = shown ?: return change()
        job?.cancel()
        job =
            scope.launch {
                val image = layer.toImageBitmap()
                progress.snapTo(0f)
                old = Copy(image, colors)
                change()
            }
    }

    internal suspend fun play(colors: CorantoColors) {
        val copy = old?.takeIf { it.colors != colors } ?: return
        try {
            progress.animateTo(1f, tween(OPEN, easing = easing))
        } finally {
            // 選び直したときの新しい写しは残す
            if (old === copy) old = null
        }
    }

    fun clear() {
        job?.cancel()
        old = null
    }
}

@Composable
fun rememberRevealState(): RevealState {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    return remember(layer, scope) { RevealState(layer, scope) }
}

@Composable
fun ThemeReveal(
    state: RevealState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = CorantoTheme.colors
    SideEffect { state.shown = colors }
    LaunchedEffect(state, colors) { state.play(colors) }
    Box(
        modifier
            .pointerInput(state) {
                awaitEachGesture { state.touched = awaitFirstDown(false, PointerEventPass.Initial).position }
            }.drawWithContent {
                state.layer.record { this@drawWithContent.drawContent() }
                val copy = state.old?.takeIf { it.colors != colors }
                if (copy == null) {
                    drawLayer(state.layer)
                } else {
                    val at = state.touched
                    val far = hypot(max(at.x, size.width - at.x), max(at.y, size.height - at.y))
                    drawImage(copy.image)
                    clipPath(Path().apply { addOval(Rect(at, far * state.progress.value)) }) { drawLayer(state.layer) }
                }
            },
    ) { content() }
}
