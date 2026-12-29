package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.theme.CorantoTheme
import java.time.ZoneId

/** 記事のメニューの操作 */
class ArticleMenuActions(
    val onSave: (ArticleCard) -> Unit,
    val onTalk: (ArticleCard) -> Unit,
    val onShare: (ArticleCard) -> Unit,
    val onBrowser: (ArticleCard) -> Unit,
    val onOnlySource: (ArticleCard) -> Unit,
    val onRead: (ArticleCard) -> Unit,
)

/** 一覧の行に付けるもの。長押しで [open] する */
class RowMenu(
    val actions: ArticleMenuActions,
    val open: (ArticleCard) -> Unit,
)

private class Item(
    val label: Int,
    val icon: Int,
    val run: (ArticleCard) -> Unit,
)

/** 長押しのメニューと読み上げの操作メニューで同じ並びを使う */
private fun items(
    card: ArticleCard,
    actions: ArticleMenuActions,
): List<Item> {
    val saved = card.savedAt != null
    val read = card.readAt != null
    return listOfNotNull(
        Item(if (saved) R.string.menu_unsave else R.string.nav_saved, R.drawable.ic_bookmark, actions.onSave),
        Item(R.string.menu_talk, R.drawable.ic_chat, actions.onTalk),
        Item(R.string.menu_share, R.drawable.ic_share, actions.onShare),
        Item(R.string.menu_browser, R.drawable.ic_open, actions.onBrowser),
        Item(R.string.menu_only_source, R.drawable.ic_filter, actions.onOnlySource)
            .takeIf { card.sourceId != null && card.sourceName != null },
        Item(if (read) R.string.swipe_unread else R.string.menu_read, R.drawable.ic_check, actions.onRead),
    )
}

/** 記事の行。押すと開き、長押しでメニュー。[menu] がなければ押すだけ */
fun Modifier.pressable(
    card: ArticleCard,
    menu: RowMenu?,
    onOpen: () -> Unit,
): Modifier =
    if (menu == null) {
        clickable(role = Role.Button, onClick = onOpen)
    } else {
        articleActions(card, menu.actions)
            .combinedClickable(role = Role.Button, onLongClick = { menu.open(card) }, onClick = onOpen)
    }

/** 読み上げの操作メニュー */
fun Modifier.articleActions(
    card: ArticleCard,
    actions: ArticleMenuActions,
): Modifier = this then ArticleActionsElement(card, actions)

private data class ArticleActionsElement(
    val card: ArticleCard,
    val actions: ArticleMenuActions,
) : ModifierNodeElement<ArticleActionsNode>() {
    override fun create() = ArticleActionsNode(card, actions)

    override fun update(node: ArticleActionsNode) {
        node.card = card
        node.actions = actions
        node.invalidateSemantics()
    }
}

private class ArticleActionsNode(
    var card: ArticleCard,
    var actions: ArticleMenuActions,
) : Modifier.Node(),
    SemanticsModifierNode,
    CompositionLocalConsumerModifierNode {
    override fun SemanticsPropertyReceiver.applySemantics() {
        val resources = currentValueOf(LocalResources)
        val target = card
        customActions =
            items(target, actions).map {
                CustomAccessibilityAction(resources.getString(it.label)) {
                    it.run(target)
                    true
                }
            }
    }
}

/** 長押しのメニュー。項目を選ぶと閉じる */
@Composable
fun ArticleMenu(
    card: ArticleCard,
    actions: ArticleMenuActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sheet(onClose, modifier, contentPadding = PaddingValues(bottom = 12.dp)) {
        Head(card)
        Hairline()
        items(card, actions).forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.Button) {
                        onClose()
                        item.run(card)
                    }.padding(horizontal = 20.dp, vertical = 4.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Image(painterResource(item.icon), null, colorFilter = ColorFilter.tint(CorantoTheme.colors.ink))
                BasicText(
                    stringResource(item.label),
                    style =
                        CorantoTheme.type.meta.copy(
                            color = CorantoTheme.colors.ink,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        ),
                )
            }
        }
    }
}

@Composable
private fun Head(
    card: ArticleCard,
    modifier: Modifier = Modifier,
) {
    var failed by remember(card.imageUrl) { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        if (card.imageUrl != null && !failed) {
            AsyncImage(
                card.imageUrl,
                null,
                Modifier
                    .size(72.dp, 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CorantoTheme.colors.picture),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
            )
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            BasicText(
                card.title,
                style = CorantoTheme.type.button.copy(color = CorantoTheme.colors.ink, lineHeight = 1.5.em),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val time = timeText(card.publishedAt, System.currentTimeMillis(), ZoneId.systemDefault())
            BasicText(
                sourceText(card) + stringResource(R.string.meta_separator) + time,
                style = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut),
            )
        }
    }
}
