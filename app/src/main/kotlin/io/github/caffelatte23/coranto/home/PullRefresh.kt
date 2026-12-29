package io.github.caffelatte23.coranto.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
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

// 高さ（dp）。TRIGGER を超えて離すと始まる
private const val TRIGGER = 56f
private const val FARTHEST = 64f
private const val SHOWN = 52f
private val LINE = 44.dp

/** 指の動きのうち、行が出てくる分 */
private const val HALF = 0.5f
private const val SETTLE = 200
private const val TURN = 800
private const val CIRCLE = 360f
private const val QUARTER = 90f

private class Pull(
    private val scope: CoroutineScope,
    private val unit: Float,
    private val refreshing: State<Boolean>,
    private val onRefresh: State<() -> Unit>,
) : NestedScrollConnection {
    val height = Animatable(0f)
    private var pulled by mutableFloatStateOf(0f)

    /** 離すたびに増やして、行の高さを決め直す */
    var releases by mutableIntStateOf(0)
        private set

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (pulled <= 0 || available.y >= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
        val used = max(available.y, -pulled * unit / HALF)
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
        if (pulled <= 0) return Velocity.Zero
        if (pulled > TRIGGER) onRefresh.value()
        pulled = 0f
        releases++
        return available
    }

    private fun drag(pixels: Float) {
        pulled = min(FARTHEST, max(0f, pulled + pixels / unit * HALF))
        val to = pulled
        scope.launch { height.snapTo(to) }
    }
}

/** 一覧の一番上から下に引くと更新する。[content] は、渡された行を一覧の中の出したい位置に置く */
@Composable
fun PullRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (row: @Composable () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val unit = LocalDensity.current.density
    val running = rememberUpdatedState(refreshing)
    val refresh = rememberUpdatedState(onRefresh)
    val pull = remember(scope, unit) { Pull(scope, unit, running, refresh) }
    LaunchedEffect(refreshing, pull.releases) {
        pull.height.animateTo(if (refreshing) SHOWN else 0f, tween(SETTLE))
    }
    Box(modifier.nestedScroll(pull), propagateMinConstraints = true) {
        content { RefreshingRow(pull) }
    }
}

@Composable
private fun RefreshingRow(
    pull: Pull,
    modifier: Modifier = Modifier,
) {
    val height = pull.height.value
    if (height <= 0f) return
    Box(modifier.fillMaxWidth().height(height.dp).clipToBounds(), Alignment.BottomCenter) {
        Row(
            Modifier
                .wrapContentHeight(Alignment.Bottom, unbounded = true)
                .height(LINE)
                .padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Spinner()
            val style = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, fontSize = 13.sp)
            // 行の高さは決まっているので、大きい文字では1行に収まる大きさまで縮める
            BasicText(
                stringResource(R.string.refreshing),
                style = style,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
            )
        }
    }
}

@Composable
private fun Spinner(modifier: Modifier = Modifier) {
    val colors = CorantoTheme.colors
    val turn by rememberInfiniteTransition().animateFloat(
        0f,
        CIRCLE,
        infiniteRepeatable(tween(TURN, easing = LinearEasing)),
    )
    Canvas(modifier.size(16.dp).graphicsLayer { rotationZ = turn }) {
        val stroke = Stroke(2.dp.toPx())
        drawCircle(colors.hair, (size.minDimension - stroke.width) / 2, style = stroke)
        val inset = Offset(stroke.width / 2, stroke.width / 2)
        drawArc(
            colors.mut,
            -QUARTER,
            QUARTER,
            false,
            inset,
            size.copy(
                size.width - stroke.width,
                size.height - stroke.width,
            ),
            style = stroke,
        )
    }
}
