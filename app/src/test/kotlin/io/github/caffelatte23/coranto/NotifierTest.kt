package io.github.caffelatte23.coranto

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import io.github.caffelatte23.coranto.data.NotifyMode
import io.github.caffelatte23.coranto.data.db.ArticleCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class NotifierTest {
    private val app = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val card = ArticleCard(7, "https://example.com", "記事", "", null, null, null, 0, 0, null, null, "出典", 1)
    private val one = Notice.Article(7, "記事", "出典")

    @Test fun modeAndCount() {
        val cards = listOf(card)
        assertNull(noticeOf(NotifyMode.None, cards))
        assertNull(noticeOf(NotifyMode.Digest, cards))
        assertNull(noticeOf(NotifyMode.All, emptyList()))
        assertEquals(one, noticeOf(NotifyMode.All, cards))
        assertEquals(Notice.Many(2), noticeOf(NotifyMode.All, cards + card.copy(id = 8)))
    }

    @Test fun withoutPermissionDoesNotCrash() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Notifier(app).show(one)
        assertTrue(manager.activeNotifications.isEmpty())
    }

    @Test fun distinctImmutableTargetsAndDisabledChannel() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifier = Notifier(app)
        notifier.show(one)
        val first = manager.activeNotifications.single().notification
        val tap = first.contentIntent
        assertTrue(tap.isImmutable)
        assertEquals(R.drawable.ic_notification, first.smallIcon.resId)
        assertEquals(ComponentName(app, MainActivity::class.java), shadowOf(tap).savedIntent.component)
        assertEquals(7L, shadowOf(tap).savedIntent.getLongExtra("article", 0))
        notifier.show(Notice.Many(3))
        val other =
            manager.activeNotifications
                .single { it.notification.contentIntent != tap }
                .notification.contentIntent
        assertNotEquals(shadowOf(tap).requestCode, shadowOf(other).requestCode)
        val channel = manager.getNotificationChannel(first.channelId)
        channel.importance = NotificationManager.IMPORTANCE_NONE
        manager.createNotificationChannel(channel)
        notifier.show(one)
        assertEquals(2, manager.activeNotifications.size)
    }
}
