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
import java.util.concurrent.atomic.AtomicInteger

sealed interface Notice {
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
    articles: List<ArticleCard>,
): Notice? {
    val cards = if (mode == NotifyMode.All) articles else emptyList()
    return if (cards.size > 1) {
        Notice.Many(cards.size)
    } else {
        cards.singleOrNull()?.let { Notice.Article(it.id, it.title, it.sourceName.orEmpty()) }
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

                is Notice.Many -> {
                    context.getString(R.string.app_name) to
                        context.getString(R.string.notice_many, notice.count)
                }
            }
        val notification =
            Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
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

/** 通知の指す記事を開く。記事が片付けられていたら、ホームを出すだけ */
@Composable
internal fun OpenNotice(
    tap: Incoming.Tap?,
    container: Container,
    onConsume: () -> Unit,
    onHome: () -> Unit,
    onOpen: (ArticleCard) -> Unit,
) {
    val opened by rememberUpdatedState(onConsume)
    val home by rememberUpdatedState(onHome)
    val open by rememberUpdatedState(onOpen)
    LaunchedEffect(tap) {
        if (tap == null) return@LaunchedEffect
        val card =
            container.db
                .articleDao()
                .cardsById(listOf(tap.articleId))
                .firstOrNull()
        home()
        opened()
        card?.let(open)
    }
}
