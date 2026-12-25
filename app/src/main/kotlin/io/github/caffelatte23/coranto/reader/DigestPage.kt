package io.github.caffelatte23.coranto.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.sourceText
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun DigestPage(
    state: DigestState.Ready,
    actions: DigestActions,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier.background(colors.bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.ai)
                .statusBarsPadding()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(R.drawable.ic_back, stringResource(R.string.article_back), actions.onBack, tint = Color.White)
            BasicText(
                stringResource(R.string.digest),
                style = CorantoTheme.type.tile.copy(color = Color.White, fontSize = 14.sp),
            )
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "intro") { Intro(state) }
            itemsIndexed(state.picks) { index, pick -> Picked(pick, index, actions.onPick) }
            item(key = "note") {
                BasicText(
                    stringResource(R.string.digest_note),
                    Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    CorantoTheme.type.meta.copy(color = colors.mut, fontSize = 13.sp),
                )
            }
        }
        Row(
            Modifier
                .navigationBarsPadding()
                .height(IntrinsicSize.Min)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        ) {
            TextButton(
                stringResource(R.string.article_next),
                colors.bg,
                actions.onNext,
                Modifier.fillMaxWidth().background(colors.ink),
            )
        }
    }
}

@Composable
private fun Intro(
    state: DigestState.Ready,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val type = CorantoTheme.type
    val at = Instant.ofEpochMilli(state.digest.createdAt).atZone(ZoneId.systemDefault())
    Column(
        modifier.fillMaxWidth().background(colors.ai).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 26.dp),
    ) {
        BasicText(
            stringResource(R.string.article_date, at.monthValue, at.dayOfMonth, at.hour, at.minute),
            style = type.meta.copy(color = colors.vi, fontSize = 13.sp, lineHeight = 20.sp),
        )
        BasicText(
            state.digest.title,
            Modifier.padding(top = 6.dp, bottom = 10.dp).semantics { heading() },
            type.article.copy(color = Color.White),
        )
        BasicText(state.digest.lead, style = type.body.copy(color = Color.White, fontSize = 15.sp))
    }
}

@Composable
private fun Picked(
    pick: Pick,
    index: Int,
    onPick: (Pick) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val type = CorantoTheme.type
    val ground = listOf(colors.ye, colors.bl, colors.gr)
    Column(
        modifier
            .fillMaxWidth()
            .background(ground[index % ground.size])
            .clickable(role = Role.Button) { onPick(pick) }
            .padding(20.dp),
    ) {
        BasicText(
            pick.card?.title ?: pick.item.title,
            Modifier.padding(bottom = 8.dp),
            type.section.copy(color = colors.tx, fontSize = 20.sp),
        )
        BasicText(pick.item.why, Modifier.padding(bottom = 10.dp), type.body.copy(color = colors.tx, fontSize = 15.sp))
        pick.card?.let { card ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val small = type.meta.copy(color = colors.tx)
                BasicText(sourceText(card), style = small)
                card.minutes?.let { BasicText(stringResource(R.string.saved_minutes, it), style = small) }
            }
        }
    }
}

/** まとめの見出しはどのテーマでも濃い色なので、出ている間はステータスバーのアイコンを白にする */
@Composable
internal fun WhiteStatusIcons() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        val dark = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = dark }
    }
}
