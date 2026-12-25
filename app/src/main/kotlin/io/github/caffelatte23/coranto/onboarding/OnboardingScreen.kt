package io.github.caffelatte23.coranto.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caffelatte23.coranto.Container
import io.github.caffelatte23.coranto.FirstFetch
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.sync.scheduleSync
import io.github.caffelatte23.coranto.sources.OpmlSnack
import io.github.caffelatte23.coranto.sources.rememberImport
import io.github.caffelatte23.coranto.theme.CorantoColors
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.SnackHost
import io.github.caffelatte23.coranto.ui.SnackState
import kotlinx.coroutines.launch

// 出るときと、はじめるを押して落ちるときの時間（ミリ秒）
private const val ENTER = 1100
private const val LEAVE = 430
private const val FALL = 700
private const val RISE = 520
private const val WIPE = 420
private const val GONE = 200
private const val OFF = 160

// 1つごとの遅れ（ミリ秒）と、面が落ちる距離（dp）・傾き（度）
private const val LEAD = 80
private const val STEP = 70
private const val QUIT = 25
private const val EACH = 40
private const val PAINT = 320
private const val BRUSH = 45
private const val DEPTH = 560
private const val SPREAD = 30
private const val LEFT = -6f
private const val RIGHT = 7f
private const val WIDE = 1.4f

// 文字の段の順。0〜2 は見出し
private const val SOURCES = 3
private const val FOOTER = 4
private val out = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val drop = CubicBezierEasing(0.5f, -0.25f, 0.8f, 0.4f)

@Composable
fun OnboardingRoute(
    container: Container,
    modifier: Modifier = Modifier,
    model: OnboardingViewModel =
        viewModel {
            val app = checkNotNull(this[APPLICATION_KEY])
            OnboardingViewModel(
                container.db.sourceDao(),
                container.settingStore,
                container.scope,
                onStarting = { container.firstFetch.value = FirstFetch.Running },
            ) { settings ->
                scheduleSync(app, settings.intervalMin, settings.wifiOnly)
                container.showHint.value = true
                container.syncRunner.run(onFetched = { container.firstFetch.value = FirstFetch.Finished })
            }
        },
) {
    val topics by model.topics.collectAsStateWithLifecycle()
    val notice by model.notice.collectAsStateWithLifecycle()
    val snack = remember { SnackState() }
    OpmlSnack(notice, model::noticeShown, snack)
    Box(modifier.fillMaxSize()) {
        OnboardingScreen(topics, model::toggle, rememberImport(model::importOpml), model::start)
        SnackHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp, 84.dp))
    }
}

@Composable
fun OnboardingScreen(
    topics: Set<Topic>,
    onToggle: (Topic) -> Unit,
    onImport: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var entered by rememberSaveable { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val enter = remember { Animatable(if (entered) ENTER.toFloat() else 0f) }
    val leave = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        enter.animateTo(ENTER.toFloat(), tween(ENTER, easing = LinearEasing))
        entered = true
    }
    val motion = Motion({ enter.value }, { leave.value })
    val colors = CorantoTheme.colors
    Column(modifier.fillMaxSize().background(colors.bg).safeDrawingPadding()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 20.dp),
        ) {
            Heading(motion)
            Topics(topics, onToggle, motion)
            Sources(topics, Modifier.text(motion, SOURCES))
        }
        Row(
            Modifier
                .text(motion, FOOTER)
                .fillMaxWidth()
                .padding(16.dp, 12.dp, 16.dp, 16.dp)
                .height(IntrinsicSize.Min),
            Arrangement.spacedBy(8.dp),
        ) {
            Action(
                stringResource(R.string.onboarding_opml),
                main = false,
                onImport,
                Modifier.weight(1f).fillMaxHeight(),
            )
            Action(stringResource(R.string.onboarding_start), main = true, onClick = {
                if (leaving) return@Action
                leaving = true
                // 選んだ面が落ちきる前に切り替えて、下の紙面を見せる
                scope.launch {
                    leave.animateTo(LEAVE.toFloat(), tween(LEAVE, easing = LinearEasing))
                    onStart()
                    leave.animateTo(FALL.toFloat(), tween(FALL - LEAVE, easing = LinearEasing))
                }
            }, modifier = Modifier.weight(WIDE).fillMaxHeight())
        }
    }
}

private fun progress(
    time: Float,
    delay: Int,
    duration: Int,
    easing: Easing,
) = easing.transform(((time - delay) / duration).coerceIn(0f, 1f))

private class Motion(
    val enter: () -> Float,
    val leave: () -> Float,
)

/** 文字の段は、下から出て、上へ消える */
private fun Modifier.text(
    motion: Motion,
    index: Int,
) = graphicsLayer {
    val shown = progress(motion.enter(), LEAD + index * STEP, RISE, out)
    val gone = progress(motion.leave(), index * QUIT, GONE, LinearEasing)
    alpha = shown * (1 - gone)
    translationY = (20.dp * (1 - shown) - 14.dp * gone).toPx()
}

/** 分野の面は、左から塗られて、選んだものは落ちる */
private fun Modifier.tile(
    motion: Motion,
    index: Int,
    on: Boolean,
) = this
    .graphicsLayer {
        if (on) {
            val fallen = progress(motion.leave(), index * EACH, RISE, drop)
            translationY = (DEPTH + index * SPREAD).dp.toPx() * fallen
            rotationZ = (if (index % 2 == 0) LEFT else RIGHT) * fallen
        } else {
            alpha = 1 - progress(motion.leave(), 0, OFF, LinearEasing)
        }
    }.drawWithContent {
        clipRect(right = size.width * progress(motion.enter(), PAINT + index * BRUSH, WIPE, out)) {
            this@drawWithContent.drawContent()
        }
    }

@Composable
private fun Heading(motion: Motion) {
    val colors = CorantoTheme.colors
    Column {
        BasicText(
            stringResource(R.string.app_name),
            Modifier.text(motion, 0),
            CorantoTheme.type.logo.copy(color = colors.ink, fontSize = 20.sp, lineHeight = 28.sp),
        )
        BasicText(
            stringResource(R.string.onboarding_title),
            Modifier.text(motion, 1).padding(top = 14.dp, bottom = 10.dp).semantics { heading() },
            CorantoTheme.type.article.copy(color = colors.ink, fontSize = 36.sp, lineHeight = 1.28.em),
        )
        BasicText(
            stringResource(R.string.onboarding_note),
            Modifier.text(motion, 2).padding(bottom = 22.dp),
            CorantoTheme.type.meta.copy(color = colors.mut, fontSize = 15.sp, lineHeight = 1.75.em),
        )
    }
}

@Composable
private fun Topics(
    chosen: Set<Topic>,
    onToggle: (Topic) -> Unit,
    motion: Motion,
) {
    val colors = CorantoTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        onboardingTopics.withIndex().chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                row.forEach { (index, topic) ->
                    val on = topic in chosen
                    Row(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .tile(motion, index, on)
                            .heightIn(min = 64.dp)
                            .background(if (on) colors.of(topic) else colors.band)
                            .toggleable(on, role = Role.Checkbox) { onToggle(topic) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val color = if (on) colors.tx else colors.mut
                        BasicText(
                            topic.label,
                            Modifier.weight(1f),
                            CorantoTheme.type.tile.copy(color = color, fontSize = 17.sp),
                        )
                        if (on) {
                            Image(
                                painterResource(R.drawable.ic_check),
                                null,
                                Modifier.size(20.dp),
                                colorFilter = ColorFilter.tint(color),
                            )
                        } else {
                            Spacer(Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun CorantoColors.of(topic: Topic) =
    when (topic) {
        Topic.Android, Topic.Data -> gr
        Topic.Web, Topic.Security -> bl
        Topic.Ai, Topic.Game -> vi
        Topic.Infra -> ye
        Topic.Ios -> co
    }

@Composable
private fun Sources(
    topics: Set<Topic>,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier.padding(top = 26.dp)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        BasicText(
            stringResource(R.string.onboarding_sources),
            Modifier.padding(top = 10.dp, bottom = 4.dp).semantics { heading() },
            CorantoTheme.type.tall.copy(color = colors.ink),
        )
        BasicText(
            feedsOf(topics).joinToString(stringResource(R.string.list_separator)) { it.title },
            style = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 14.sp, lineHeight = 1.8.em),
        )
    }
}

@Composable
private fun Action(
    label: String,
    main: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Box(
        modifier
            .heightIn(min = 52.dp)
            .then(if (main) Modifier.background(colors.ink) else Modifier.border(1.5.dp, colors.ink))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        Alignment.Center,
    ) {
        BasicText(
            label,
            style =
                CorantoTheme.type.tile.copy(
                    color = if (main) colors.bg else colors.ink,
                    textAlign = TextAlign.Center,
                ),
        )
    }
}
