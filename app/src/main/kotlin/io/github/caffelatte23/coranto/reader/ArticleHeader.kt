package io.github.caffelatte23.coranto.reader

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline

@Composable
internal fun Header(
    article: ArticleCard,
    amount: () -> Float,
    actions: PageActions,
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
            IconButton(R.drawable.ic_back, stringResource(R.string.article_back), actions.onBack)
            BasicText(
                Topic.entries
                    .find { it.name == article.topic }
                    ?.label
                    .orEmpty(),
                Modifier.weight(1f),
                CorantoTheme.type.tile.copy(color = CorantoTheme.colors.ink, fontSize = 14.sp),
            )
            Bookmark(article.savedAt != null, actions.onSave)
            IconButton(R.drawable.ic_share, stringResource(R.string.article_share), actions.onShare)
        }
        Hairline()
    }
}

@Composable
private fun Bookmark(
    saved: Boolean,
    onSave: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val label = stringResource(R.string.article_save)
    Box(
        modifier
            .size(48.dp)
            .toggleable(saved, role = Role.Switch, onValueChange = onSave)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        if (saved) Image(painterResource(R.drawable.ic_save_fill), null, colorFilter = ColorFilter.tint(colors.co))
        Image(painterResource(R.drawable.ic_save), null, colorFilter = ColorFilter.tint(colors.ink))
    }
}

@Composable
internal fun IconButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CorantoTheme.colors.ink,
) {
    Box(modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Image(painterResource(icon), label, colorFilter = ColorFilter.tint(tint))
    }
}
