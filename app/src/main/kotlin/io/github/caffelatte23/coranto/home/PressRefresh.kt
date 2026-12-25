package io.github.caffelatte23.coranto.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

// 高さ（dp）
private const val READY = 84f
private const val FARTHEST = 120f
private const val SHEET = 96

/** 指の動きのうち、紙が出てくる分 */
private const val HALF = 0.5f

private const val OPEN = 200
private const val SHUT = 300

/** 3本の線は、引いた量（dp）に合わせて順に伸び、刷っている間は往復する */
private const val LINES = 3
private const val FIRST = 18
private const val APART = 14
private const val GROW = 44
private const val SHORTEST = 0.15f
private const val BEAT = 700
private const val LAG = 120
private val swing = CubicBezierEasing(0.5f, 0f, 0.2f, 1f)

/** 紙面の一番上から下に引くと出てくる、刷る帯 */
class PressState internal constructor(
    private val scope: CoroutineScope,
    private val unit: Float,
    private val refreshing: State<Boolean>,
    private val onRefresh: State<() -> Unit>,
) : NestedScrollConnection {
    private val shown = Animatable(0f)
    private var pull by mutableFloatStateOf(0f)

    /** 離すたびに増やして、帯の高さを決め直す */
    internal var releases by mutableIntStateOf(0)
        private set

    /** 帯の高さ（dp） */
    val height get() = shown.value

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (pull <= 0 || available.y >= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
        val used = max(available.y, -pull * unit / HALF)
        drag(used)
        return Offset(0f, used)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (refreshing.value || available.y <= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
        drag(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pull <= 0) return Velocity.Zero
        if (pull >= READY) onRefresh.value()
        pull = 0f
        releases++
        return available
    }

    internal suspend fun settle(printing: Boolean) {
        shown.animateTo(if (printing) READY else 0f, tween(if (printing) OPEN else SHUT))
    }

    private fun drag(pixels: Float) {
        pull = min(FARTHEST, max(0f, pull + pixels / unit * HALF))
        val to = pull
        scope.launch { shown.snapTo(to) }
    }
}

@Composable
fun rememberPress(
    refreshing: Boolean,
    onRefresh: () -> Unit,
): PressState {
    val scope = rememberCoroutineScope()
    val unit = LocalDensity.current.density
    val printing = rememberUpdatedState(refreshing)
    val refresh = rememberUpdatedState(onRefresh)
    val press = remember(scope, unit) { PressState(scope, unit, printing, refresh) }
    LaunchedEffect(refreshing, press.releases) { press.settle(refreshing) }
    return press
}

@Composable
fun PressPanel(
    press: PressState,
    refreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val height = press.height
    if (height <= 0f) return
    val colors = CorantoTheme.colors
    val message =
        when {
            refreshing -> R.string.press_printing
            height >= READY -> R.string.press_release
            else -> R.string.press_pull
        }
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .clipToBounds()
            .background(colors.band),
        Alignment.BottomStart,
    ) {
        Row(
            Modifier
                .wrapContentHeight(Alignment.Bottom, unbounded = true)
                .height(SHEET.dp)
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
            Arrangement.spacedBy(18.dp),
            Alignment.CenterVertically,
        ) {
            Lines(height, refreshing)
            val style = CorantoTheme.type.tile.copy(color = colors.ink)
            // 帯の高さは決まっているので、大きい文字では1行に収まる大きさまで縮める
            BasicText(
                stringResource(message),
                style = style,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize),
            )
        }
    }
}

@Composable
private fun Lines(
    height: Float,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val beat = rememberInfiniteTransition()
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        repeat(LINES) { index ->
            val swung by beat.animateFloat(
                SHORTEST,
                1f,
                infiniteRepeatable(tween(BEAT, easing = swing), RepeatMode.Reverse, StartOffset(index * LAG)),
            )
            Box(
                Modifier
                    .size(84.dp, 10.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = if (running) swung else ((height - FIRST - index * APART) / GROW).coerceIn(0f, 1f)
                    }.background(if (index == LINES - 1) colors.co else colors.ink),
            )
        }
    }
}
