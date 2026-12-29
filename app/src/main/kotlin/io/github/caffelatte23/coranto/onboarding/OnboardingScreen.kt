package io.github.caffelatte23.coranto.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caffelatte23.coranto.Container
import io.github.caffelatte23.coranto.FirstFetch
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.sync.scheduleSync
import io.github.caffelatte23.coranto.sources.OpmlSnack
import io.github.caffelatte23.coranto.sources.rememberImport
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.PrimaryButton
import io.github.caffelatte23.coranto.ui.SnackHost
import io.github.caffelatte23.coranto.ui.SnackState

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
                createSavedStateHandle(),
                onStarting = { container.firstFetch.value = FirstFetch.Running },
            ) { settings ->
                scheduleSync(app, settings.intervalMin, settings.wifiOnly)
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
    val colors = CorantoTheme.colors
    Column(modifier.fillMaxSize().background(colors.bg).safeDrawingPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 28.dp, bottom = 16.dp)) {
            Pictures()
            Column(Modifier.padding(horizontal = 16.dp)) {
                Heading()
                Topics(topics, onToggle)
                Sources(topics, Modifier.padding(top = 16.dp))
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onImport),
                Alignment.Center,
            ) {
                BasicText(
                    stringResource(R.string.onboarding_opml),
                    style = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 13.5.sp),
                )
            }
            Spacer(Modifier.height(4.dp))
            PrimaryButton(
                stringResource(R.string.onboarding_start),
                onStart,
                Modifier.fillMaxWidth().heightIn(min = 52.dp),
            )
        }
    }
}

/** 上の見本の図。実在のサイトの画像は使わない。右の端は画面からはみ出る */
@Composable
private fun Pictures() {
    val colors = CorantoTheme.colors

    fun colorOf(tone: Tone) =
        when (tone) {
            Tone.Field -> colors.field
            Tone.Hair -> colors.hair
            Tone.Mut -> colors.mut
        }
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        pictures.forEach { picture ->
            Canvas(Modifier.size(108.dp, 64.dp).clip(RoundedCornerShape(8.dp))) {
                drawRect(colorOf(picture.ground))
                picture.blocks.forEach {
                    drawRect(
                        colorOf(it.tone),
                        Offset(it.x.dp.toPx(), it.y.dp.toPx()),
                        Size(it.width.dp.toPx(), it.height.dp.toPx()),
                    )
                }
            }
        }
    }
}

private enum class Tone { Field, Hair, Mut }

/** 位置と大きさは dp */
private class Block(
    val tone: Tone,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

private class Picture(
    val ground: Tone,
    val blocks: List<Block>,
)

private val pictures =
    listOf(
        // コード
        Picture(
            Tone.Mut,
            listOf(
                Block(Tone.Field, 8, 12, 33, 4),
                Block(Tone.Hair, 44, 12, 24, 4),
                Block(Tone.Hair, 16, 21, 41, 4),
                Block(Tone.Field, 16, 30, 29, 4),
                Block(Tone.Hair, 23, 38, 44, 4),
                Block(Tone.Field, 8, 47, 16, 4),
            ),
        ),
        // 記事の画面
        Picture(
            Tone.Hair,
            listOf(
                Block(Tone.Field, 6, 6, 96, 52),
                Block(Tone.Mut, 13, 16, 80, 7),
                Block(Tone.Mut, 13, 27, 54, 7),
                Block(Tone.Mut, 13, 45, 7, 7),
                Block(Tone.Mut, 24, 47, 26, 3),
            ),
        ),
        // 端末と矢印
        Picture(
            Tone.Hair,
            listOf(
                Block(Tone.Mut, 38, 5, 32, 59),
                Block(Tone.Field, 40, 7, 28, 57),
                Block(Tone.Mut, 44, 15, 20, 4),
                Block(Tone.Hair, 44, 23, 20, 14),
                Block(Tone.Mut, 74, 31, 14, 3),
            ),
        ),
        // グラフ
        Picture(
            Tone.Field,
            listOf(
                Block(Tone.Mut, 16, 28, 14, 26),
                Block(Tone.Hair, 36, 16, 14, 38),
                Block(Tone.Mut, 10, 54, 88, 2),
            ),
        ),
    )

@Composable
private fun Heading() {
    val colors = CorantoTheme.colors
    val type = CorantoTheme.type
    Column {
        BasicText(
            stringResource(R.string.app_name),
            Modifier.padding(top = 20.dp),
            type.logo.copy(color = colors.ink, fontSize = 32.sp),
        )
        BasicText(
            stringResource(R.string.onboarding_title),
            Modifier.padding(top = 4.dp, bottom = 8.dp).semantics { heading() },
            type.label.copy(color = colors.ink, fontSize = 17.sp, lineHeight = 1.5.em),
        )
        BasicText(
            stringResource(R.string.onboarding_note),
            Modifier.padding(bottom = 14.dp),
            type.meta.copy(color = colors.mut, fontSize = 13.sp, lineHeight = 1.8.em),
        )
    }
}

@Composable
private fun Topics(
    chosen: Set<Topic>,
    onToggle: (Topic) -> Unit,
) {
    val colors = CorantoTheme.colors
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        onboardingTopics.forEach { topic ->
            val on = topic in chosen
            // 見た目は40dp、押せる高さは48dp
            Box(
                Modifier.heightIn(min = 48.dp).toggleable(on, role = Role.Checkbox) { onToggle(topic) },
                Alignment.Center,
            ) {
                Row(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (on) {
                                Modifier.background(colors.ink)
                            } else {
                                Modifier.border(1.dp, colors.hair, RoundedCornerShape(20.dp))
                            },
                        ).padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (on) {
                        Image(
                            painterResource(R.drawable.ic_check),
                            null,
                            Modifier.padding(end = 6.dp).size(16.dp),
                            colorFilter = ColorFilter.tint(colors.bg),
                        )
                    }
                    BasicText(
                        topic.label,
                        style =
                            if (on) {
                                CorantoTheme.type.label.copy(color = colors.bg)
                            } else {
                                CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 13.sp)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun Sources(
    topics: Set<Topic>,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val label = stringResource(R.string.onboarding_sources)
    val list = feedsOf(topics).joinToString(stringResource(R.string.list_separator)) { it.title }
    val bold =
        CorantoTheme.type.label
            .toSpanStyle()
            .copy(color = colors.ink)
    BasicText(
        buildAnnotatedString {
            withStyle(bold) { append(label) }
            append("　")
            append(list)
        },
        modifier,
        CorantoTheme.type.meta.copy(color = colors.mut, fontSize = 13.sp, lineHeight = 1.75.em),
    )
}
