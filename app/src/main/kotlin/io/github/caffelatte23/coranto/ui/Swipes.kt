package io.github.caffelatte23.coranto.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.caffelatte23.coranto.ArticleActions
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.Undo
import io.github.caffelatte23.coranto.data.db.ArticleCard
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val RIGHT = 34f
private const val LEFT = -22f
private const val STEP = 275

/** 面を動かしたときに使うもの */
class Swipes(
    val actions: ArticleActions,
    val snack: SnackState,
    val fly: FlyState,
) {
    /** 一番上の面の横のずれ（dp） */
    val nudge = Animatable(0f)

    suspend fun wiggle() {
        for (to in floatArrayOf(RIGHT, 0f, LEFT, 0f)) nudge.animateTo(to, tween(STEP))
    }

    /** 面が一覧から消えても、知らせは出す */
    fun action(
        label: String,
        done: String,
        flies: Boolean = false,
        vanishes: Boolean = false,
        change: suspend ArticleActions.() -> Undo,
    ) = SwipeAction(label, flies, vanishes) {
        withContext(NonCancellable) { snack.show(done, actions.change()) }
    }
}

/** 紙面の面。右で保存、左で既読 */
@Composable
fun HomeSwipe(
    card: ArticleCard,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val saved = card.savedAt != null
    val read = card.readAt != null
    val save = stringResource(if (saved) R.string.swipe_unsave else R.string.swipe_save)
    val saveDone = stringResource(if (saved) R.string.snack_unsaved else R.string.snack_saved)
    val mark = stringResource(if (read) R.string.swipe_unread else R.string.swipe_read)
    val markDone = stringResource(if (read) R.string.snack_unread else R.string.snack_read)
    SwipeFace(
        right = swipes?.action(save, saveDone, flies = !saved) { save(card.id, !saved) },
        left = swipes?.action(mark, markDone) { read(card.id, !read) },
        modifier = modifier,
        fly = swipes?.fly,
        content = content,
    )
}

/** あとで読むの面。右で「読んだ」へ、左で外す */
@Composable
fun SavedSwipe(
    card: ArticleCard,
    swipes: Swipes?,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val done = stringResource(R.string.saved_done)
    val doneMoved = stringResource(R.string.snack_done)
    val remove = stringResource(R.string.swipe_remove)
    val removed = stringResource(R.string.snack_removed)
    key(card.id) {
        SwipeFace(
            right = swipes?.action(done, doneMoved, vanishes = card.readAt == null) { finish(card.id) },
            left = swipes?.action(remove, removed, vanishes = true) { remove(card.id) },
            modifier = modifier,
            content = content,
        )
    }
}
