package io.github.caffelatte23.coranto.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.reader.anchor
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 紙面の1つの面。面全体が1つの押せる要素になる。[color] は画像の下と、画像がないときの地の色 */
@Composable
fun Face(
    card: ArticleCard,
    shape: FaceShape,
    color: Color,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    note: String? = null,
) {
    var failed by remember(card.imageUrl) { mutableStateOf(false) }
    // 画像がないか読めないときは null
    val image: (@Composable (Modifier) -> Unit)? =
        card.imageUrl?.takeUnless { failed }?.let { url ->
            {
                AsyncImage(
                    url,
                    null,
                    it.background(color),
                    contentScale = ContentScale.Crop,
                    onError = { failed = true },
                )
            }
        }
    val face =
        modifier
            .anchor(card.id)
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .savedMark(marked(card, note))

    when (shape) {
        FaceShape.Hero -> HeroFace(card, color, image, now, face, note)
        FaceShape.Tall -> TallFace(card, image, now, face.background(color), note)
        FaceShape.Small -> SmallFace(card, now, face.background(color), note)
        FaceShape.Wide -> WideFace(card, color, image, now, face, note)
        FaceShape.Headline -> HeadlineFace(card, now, face)
        FaceShape.Shelf -> ShelfFace(card, color, image, note.orEmpty(), face)
    }
}

@Composable
private fun HeroFace(
    card: ArticleCard,
    color: Color,
    image: (@Composable (Modifier) -> Unit)?,
    now: Long,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val colors = CorantoTheme.colors
    val title = CorantoTheme.type.hero.copy(color = colors.ink)
    Column(modifier.fillMaxWidth()) {
        if (image != null) {
            image(Modifier.fillMaxWidth().height(158.dp))
            Title(card, title, Modifier.padding(top = 10.dp, bottom = 6.dp))
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 158.dp)
                    .background(color)
                    .padding(12.dp),
                Alignment.BottomStart,
            ) { Title(card, title.copy(color = colors.tx)) }
        }
        if (note == null) Lead(card, Modifier.padding(top = if (image == null) 6.dp else 0.dp, bottom = 4.dp))
        Meta(card, now, colors.mut, note)
    }
}

@Composable
private fun TallFace(
    card: ArticleCard,
    image: (@Composable (Modifier) -> Unit)?,
    now: Long,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val tx = CorantoTheme.colors.tx
    Column(modifier) {
        image?.invoke(Modifier.fillMaxWidth().height(104.dp))
        val top = if (image == null) 12.dp else 0.dp
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = top, bottom = 12.dp)) {
            val beside = Modifier.besideMark(image == null && marked(card, note), 12.dp)
            Title(card, CorantoTheme.type.tall.copy(color = tx), beside.padding(bottom = 6.dp))
            Meta(card, now, tx, note)
        }
    }
}

@Composable
private fun SmallFace(
    card: ArticleCard,
    now: Long,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val tx = CorantoTheme.colors.tx
    Column(modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
        val beside = Modifier.besideMark(marked(card, note), 12.dp)
        Title(card, CorantoTheme.type.tile.copy(color = tx), beside.padding(bottom = 6.dp))
        Meta(card, now, tx, note)
    }
}

/** 画像がないときは、面全体を色の面にする */
@Composable
private fun WideFace(
    card: ArticleCard,
    color: Color,
    image: (@Composable (Modifier) -> Unit)?,
    now: Long,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val colors = CorantoTheme.colors
    val onColor = image == null
    val ground =
        if (onColor) Modifier.background(color).padding(horizontal = 12.dp, vertical = 11.dp) else Modifier
    Row(modifier.fillMaxWidth().then(ground), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        image?.invoke(Modifier.size(112.dp, 76.dp))
        Column(Modifier.weight(1f)) {
            val ink = if (onColor) colors.tx else colors.ink
            val beside = Modifier.besideMark(marked(card, note), if (onColor) 12.dp else 0.dp)
            Title(card, CorantoTheme.type.tile.copy(color = ink), beside.padding(bottom = 4.dp))
            Meta(card, now, if (onColor) colors.tx else colors.mut, note)
        }
    }
}

@Composable
private fun HeadlineFace(
    card: ArticleCard,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier.fillMaxWidth()) {
        val beside = Modifier.besideMark(marked(card))
        Title(card, CorantoTheme.type.headline.copy(color = colors.ink), beside.padding(bottom = 6.dp))
        Lead(card, Modifier.padding(bottom = 4.dp))
        Meta(card, now, colors.mut)
    }
}

@Composable
private fun ShelfFace(
    card: ArticleCard,
    color: Color,
    image: (@Composable (Modifier) -> Unit)?,
    note: String,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier) {
        val size = Modifier.fillMaxWidth().height(96.dp)
        if (image == null) Box(size.background(color)) else image(size)
        val style = CorantoTheme.type.tile.copy(color = colors.ink, fontSize = 14.sp)
        Title(card, style, Modifier.padding(top = 8.dp, bottom = 4.dp))
        Meta(card, 0, colors.mut, note)
    }
}

/** 新着の1列の1行 */
@Composable
fun FreshRow(
    card: ArticleCard,
    onOpen: () -> Unit,
    now: Long,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .anchor(card.id)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .savedMark(marked(card))
            .padding(vertical = 14.dp),
    ) {
        val style = CorantoTheme.type.section.copy(color = CorantoTheme.colors.ink, fontSize = 17.sp)
        Title(card, style, Modifier.besideMark(marked(card)).padding(bottom = 4.dp))
        Meta(card, now, CorantoTheme.colors.mut)
    }
}

@Composable
private fun Title(
    card: ArticleCard,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    BasicText(card.title, modifier, style)
}

// 読み上げは見出し・出典・時刻・既読の順にするので、要約は読ませない
@Composable
private fun Lead(
    card: ArticleCard,
    modifier: Modifier = Modifier,
) {
    if (card.summary.isEmpty()) return
    BasicText(
        card.summary,
        modifier.clearAndSetSemantics {},
        CorantoTheme.type.meta.copy(color = CorantoTheme.colors.ink, fontSize = 14.sp, lineHeight = 1.65.em),
        overflow = TextOverflow.Ellipsis,
        maxLines = 3,
    )
}
