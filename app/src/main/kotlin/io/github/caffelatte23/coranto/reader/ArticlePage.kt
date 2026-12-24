package io.github.caffelatte23.coranto.reader

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.core.faceColors
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.home.Meta
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.sourceText
import java.time.Instant
import java.time.ZoneId

private const val READ = 0.97f

private const val YELLOW = 1

/** 記事の画面でできる操作 */
internal class ArticleActions(
    val onBack: () -> Unit,
    val onShare: () -> Unit,
    val onRead: () -> Unit,
    val onNext: () -> Unit,
    val onOpen: (Long) -> Unit,
)

@Composable
internal fun ArticlePage(
    state: ArticleState.Ready,
    actions: ArticleActions,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val weights = remember(state.article, state.parts) { weightsOf(state) }
    val amount = remember(weights) { derivedStateOf { readAmount(list.layoutInfo, weights) } }
    val finished by remember(amount) { derivedStateOf { amount.value >= READ } }
    // 要約だけのときは、最後まで見えても読んだことにしない
    LaunchedEffect(finished, state.summaryOnly) { if (finished && !state.summaryOnly) actions.onRead() }
    val uris = LocalUriHandler.current

    Column(modifier) {
        Header(state.article, { scrolled(list.layoutInfo, weights, amount.value) }, actions.onBack, actions.onShare)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list) {
            item(key = "head") { Head(state.article) }
            item(key = "hero") { state.article.imageUrl?.let { Picture(it, crop = true) } }
            item(key = "summary") { Summary(state.article.summary) }
            itemsIndexed(state.parts, key = { index, _ -> index }) { _, part ->
                Part(part, Modifier.padding(horizontal = 20.dp))
            }
            if (state.related.isNotEmpty()) item(key = "related") { Related(state, actions.onOpen) }
        }
        Footer(onSite = { uris.openUri(state.article.url) }, onNext = actions.onNext)
    }
}

@Composable
private fun Header(
    article: ArticleCard,
    amount: () -> Float,
    onBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val co = CorantoTheme.colors.co
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    val line = 4.dp.toPx()
                    drawRect(co, Offset(0f, size.height - line), Size(size.width * amount(), line))
                }.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(R.drawable.ic_back, stringResource(R.string.article_back), onBack)
            BasicText(
                Topic.entries
                    .find { it.name == article.topic }
                    ?.label
                    .orEmpty(),
                Modifier.weight(1f),
                CorantoTheme.type.tile.copy(color = CorantoTheme.colors.ink, fontSize = 14.sp),
            )
            IconButton(R.drawable.ic_share, stringResource(R.string.article_share), onShare)
        }
        Hairline()
    }
}

@Composable
private fun IconButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Image(painterResource(icon), label, colorFilter = ColorFilter.tint(CorantoTheme.colors.ink))
    }
}

@Composable
private fun Head(
    article: ArticleCard,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val type = CorantoTheme.type
    val at = Instant.ofEpochMilli(article.publishedAt).atZone(ZoneId.systemDefault())
    val date =
        stringResource(R.string.article_date, at.monthValue, at.dayOfMonth, at.hour, at.minute) +
            article.minutes?.let { stringResource(R.string.article_minutes, it) }.orEmpty()
    val small = type.meta.copy(fontSize = 13.sp, lineHeight = 20.sp)
    Column(modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp)) {
        BasicText(
            article.title,
            Modifier.padding(bottom = 14.dp).semantics { heading() },
            type.article.copy(color = colors.ink),
        )
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
            val bold = small.copy(fontFamily = type.lead.fontFamily, fontWeight = type.lead.fontWeight)
            BasicText(sourceText(article), Modifier.weight(1f), bold.copy(color = colors.ink))
            BasicText(date, style = small.copy(color = colors.mut))
        }
    }
}

/** 読み込めない画像は場所ごと消す。読み込むまでは場所を空けて、本文が短いと取り違えない */
@Composable
private fun Picture(
    url: String,
    modifier: Modifier = Modifier,
    crop: Boolean = false,
) {
    var failed by remember(url) { mutableStateOf(false) }
    var loaded by remember(url) { mutableStateOf(false) }
    if (failed) return
    AsyncImage(
        url,
        null,
        modifier
            .fillMaxWidth()
            .then(if (crop || !loaded) Modifier.height(190.dp) else Modifier)
            .background(CorantoTheme.colors.band),
        contentScale = if (crop) ContentScale.Crop else ContentScale.FillWidth,
        onSuccess = { loaded = true },
        onError = { failed = true },
    )
}

@Composable
private fun Summary(
    summary: String,
    modifier: Modifier = Modifier,
) {
    if (summary.isEmpty()) return
    BasicText(
        summary,
        modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
        CorantoTheme.type.lead.copy(color = CorantoTheme.colors.ink),
    )
}

@Composable
private fun Part(
    part: BodyPart,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val type = CorantoTheme.type
    val body = type.body.copy(color = colors.ink)
    when (part) {
        is BodyPart.Paragraph -> {
            BasicText(part.text, modifier.padding(bottom = 20.dp), body)
        }

        is BodyPart.Heading -> {
            BasicText(
                part.text,
                modifier.padding(top = 6.dp, bottom = 10.dp).semantics { heading() },
                type.section.copy(color = colors.ink, fontSize = if (part.level <= 2) 20.sp else 18.sp),
            )
        }

        is BodyPart.ListItem -> {
            Row(modifier.padding(start = 16.dp * (part.depth - 1), bottom = 8.dp), Arrangement.spacedBy(6.dp)) {
                BasicText(part.marker, Modifier.widthIn(min = 18.dp), body)
                BasicText(part.text, style = body)
            }
        }

        is BodyPart.Quote -> {
            Column(modifier.padding(top = 8.dp, bottom = 26.dp)) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
                BasicText(
                    part.text,
                    Modifier.padding(vertical = 14.dp),
                    type.headline.copy(color = colors.ink, fontSize = 22.sp, lineHeight = 1.5.em),
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.ink))
            }
        }

        is BodyPart.Code -> {
            Box(
                modifier
                    .padding(bottom = 20.dp)
                    .fillMaxWidth()
                    .background(colors.band)
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                BasicText(
                    part.text,
                    style = body.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                    softWrap = false,
                )
            }
        }

        is BodyPart.Image -> {
            Picture(part.url, modifier.padding(bottom = 20.dp))
        }
    }
}

@Composable
private fun Related(
    state: ArticleState.Ready,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    // 記事の色が黄なら、地は青にする
    val ground: Color = if (faceColors(listOf(state.article.id)).single() == YELLOW) colors.bl else colors.ye
    val label =
        Topic.entries
            .find { it.name == state.article.topic }
            ?.label
            .orEmpty()
    val now = remember { System.currentTimeMillis() }
    Column(modifier.fillMaxWidth().background(ground).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) {
        BasicText(
            stringResource(R.string.article_related, label),
            Modifier.padding(bottom = 2.dp).semantics { heading() },
            CorantoTheme.type.section.copy(color = colors.tx),
        )
        state.related.forEachIndexed { index, card ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.tx))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onOpen(card.id) }
                    .padding(vertical = 12.dp),
            ) {
                BasicText(card.title, Modifier.padding(bottom = 4.dp), CorantoTheme.type.tile.copy(color = colors.tx))
                Meta(card, now, colors.tx)
            }
        }
    }
}

@Composable
private fun Footer(
    onSite: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        TextButton(
            stringResource(R.string.article_site),
            colors.ink,
            onSite,
            Modifier.border(1.5.dp, colors.ink),
        )
        TextButton(
            stringResource(R.string.article_next),
            colors.bg,
            onNext,
            Modifier.weight(1f).background(colors.ink),
        )
    }
}

@Composable
private fun TextButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        BasicText(label, style = CorantoTheme.type.tile.copy(color = color))
    }
}
