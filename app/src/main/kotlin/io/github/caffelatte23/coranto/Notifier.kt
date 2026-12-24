package io.github.caffelatte23.coranto

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import io.github.caffelatte23.coranto.data.NotifyMode
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.Digest
import io.github.caffelatte23.coranto.home.HomeState
import io.github.caffelatte23.coranto.home.order
import io.github.caffelatte23.coranto.reader.ReaderMotion
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

sealed interface Notice {
    data class Digest(
        val day: String,
        val title: String,
        val lead: String,
    ) : Notice

    data class Article(
        val id: Long,
        val title: String,
        val source: String,
    ) : Notice

    data class Many(
        val count: Int,
    ) : Notice
}

fun noticeOf(
    mode: NotifyMode,
    digest: Digest?,
    articles: List<ArticleCard>,
): Notice? {
    val summary = digest?.takeUnless { mode == NotifyMode.None }
    val cards = if (mode == NotifyMode.All) articles else emptyList()
    val count = cards.size + if (summary == null) 0 else 1
    return when {
        count > 1 -> Notice.Many(count)
        summary != null -> Notice.Digest(summary.day, summary.title, summary.lead)
        else -> cards.singleOrNull()?.let { Notice.Article(it.id, it.title, it.sourceName.orEmpty()) }
    }
}

internal const val CHANNEL = "updates"
internal const val NOTICE = "io.github.caffelatte23.coranto.NOTICE"
internal const val ARTICLE = "article"
private val sequence = AtomicInteger(System.currentTimeMillis().toInt())

internal fun noticeIntent(
    context: Context,
    notice: Notice,
): Intent =
    Intent(context, MainActivity::class.java).setAction(NOTICE).apply {
        when (notice) {
            is Notice.Article -> {
                putExtra(ARTICLE, notice.id)
            }

            is Notice.Digest -> {
                putExtra("day", notice.day)
            }

            is Notice.Many -> {}
        }
    }

class Notifier(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun show(notice: Notice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val channel =
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.notice_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        manager.createNotificationChannel(channel)
        if (!manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        ) {
            return
        }
        val id = sequence.incrementAndGet()
        val tap = PendingIntent.getActivity(context, id, noticeIntent(context, notice), PendingIntent.FLAG_IMMUTABLE)
        val (title, body) =
            when (notice) {
                is Notice.Article -> {
                    notice.title to notice.source
                }

                is Notice.Digest -> {
                    notice.title to notice.lead
                }

                is Notice.Many -> {
                    context.getString(R.string.app_name) to
                        context.getString(R.string.notice_many, notice.count)
                }
            }
        val notification =
            Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build()
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // 許可の確認後に端末の設定で無効にされた。
        }
    }
}

private const val PATIENCE = 3_000L

@Composable
internal fun ReaderMotion.OpenNotice(
    tap: Incoming.Tap?,
    container: Container,
    paper: StateFlow<HomeState>,
    onConsume: () -> Unit,
    onHome: () -> Unit,
) {
    val opened by rememberUpdatedState(onConsume)
    val home by rememberUpdatedState(onHome)
    LaunchedEffect(tap) {
        if (tap == null) return@LaunchedEffect
        val id = tap.articleId
        val exists =
            id > 0 &&
                container.db
                    .articleDao()
                    .cardsById(listOf(id))
                    .isNotEmpty()
        // タブが届けば記事が0件でも読み込み済み。紙面の遅延で通知先を開けなくしない。
        val order =
            if (exists) {
                withTimeoutOrNull(PATIENCE) { paper.first { it.tabs.isNotEmpty() }.order(id) }.orEmpty()
            } else {
                emptyList()
            }
        home()
        while (stack.pages.size > 1) stack.close()
        if (exists) {
            if (stack.pages.isNotEmpty()) stack.close()
            open(id, order)
        } else if (stack.pages.isNotEmpty()) {
            close()
        }
        opened()
    }
}
