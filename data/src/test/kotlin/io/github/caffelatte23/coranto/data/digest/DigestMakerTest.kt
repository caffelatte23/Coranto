package io.github.caffelatte23.coranto.data.digest

import androidx.room.Room
import io.github.caffelatte23.coranto.core.Pick
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class DigestMakerTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val settings = SettingStore(db.settingDao())
    private val day = LocalDate.parse("2026-12-24")
    private val now = day.atTime(7, 0).atZone(ZoneId.systemDefault())
    private val time = now.toInstant().toEpochMilli()
    private var calls = 0
    private var key: String? = "dummy"
    private var result: ClaudeResult = ClaudeResult.Retry
    private val maker =
        DigestMaker(db, settings, { key }) { _, _ ->
            calls++
            result
        }

    @After fun close() = db.close()

    private suspend fun add(
        n: Int,
        at: Long = time,
    ): Long =
        db.articleDao().insert(
            Article(urlKey = "$n", url = "https://example.com/$n", title = "記事$n", publishedAt = at, fetchedAt = at),
        )

    private suspend fun prepare() {
        settings.update { it.copy(aiOn = true) }
        (1..3).forEach { add(it, time - it) }
    }

    @Test fun checksSettingsTimeAndFirstDayWindow() =
        runBlocking {
            add(1)
            add(2)
            add(3, now.minusHours(25).toInstant().toEpochMilli())
            settings.update { it.copy(aiOn = true) }
            maker.makeIfDue(now)
            add(4)
            maker.makeIfDue(now.minusMinutes(1))
            key = null
            maker.makeIfDue(now)
            key = "dummy"
            settings.update { it.copy(aiOn = false) }
            maker.makeIfDue(now)
            assertEquals(0, calls)
        }

    @Test fun makesOnceAtSevenAndUsesOnlyNewArrivalsTomorrow() =
        runBlocking {
            prepare()
            result = ClaudeResult.Ok("題", "説明", listOf(Pick(0, "無効"), Pick(1, "理由"), Pick(1, "重複")))
            val digest = checkNotNull(maker.makeIfDue(now))
            assertEquals("題", digest.title)
            assertEquals(
                listOf(DigestItem(1, "記事1", "https://example.com/1", "理由")),
                Json.decodeFromString<List<DigestItem>>(digest.items),
            )
            assertEquals(digest, db.digestDao().latest())
            assertNull(maker.makeIfDue(now))
            assertNull(maker.makeIfDue(now.plusDays(1)))
            assertEquals(1, calls)
        }

    @Test fun retriesOnlyOnceThenResetsTomorrow() =
        runBlocking {
            prepare()
            repeat(3) { maker.makeIfDue(now) }
            assertEquals(2, calls)
            assertEquals("$day:2", settings.aiTry())
            (4..6).forEach { add(it, time + it) }
            maker.makeIfDue(now.plusDays(1))
            assertEquals(3, calls)
            assertEquals("${day.plusDays(1)}:1", settings.aiTry())
        }

    @Test fun stopBlocksFurtherCallsToday() =
        runBlocking {
            prepare()
            result = ClaudeResult.Stop(StopReason.Key)
            repeat(2) { maker.makeIfDue(now) }
            assertEquals(1, calls)
            assertEquals("$day:key", settings.aiTry())
            for (reason in StopReason.entries) {
                val stored = "$day:${reason.name.lowercase()}"
                assertEquals(reason, stopReasonOf(stored, day))
                assertNull(stopReasonOf(stored, day.plusDays(1)))
            }
        }

    @Test fun noValidPicksDoesNotSave() =
        runBlocking {
            prepare()
            result = ClaudeResult.Ok("題", "説明", listOf(Pick(4, "範囲外")))
            assertNull(maker.makeIfDue(now))
            assertNull(db.digestDao().latest())
            assertEquals("$day:1", settings.aiTry())
        }

    @Test fun tryIsCountedBeforeCallAndFailureDoesNotBlockSync() =
        runBlocking {
            prepare()
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            var fetched = false
            val slow =
                DigestMaker(db, settings, { key }) { _, input ->
                    calls++
                    assertTrue(fetched)
                    assertTrue(input.contains("記事1"))
                    assertEquals("$day:1", settings.aiTry())
                    entered.complete(Unit)
                    release.await()
                    throw IOException()
                }
            val sync = SyncRunner(db, FeedClient(OkHttpClient()), FeedParser(), { time }, slow)
            val first = async { sync.run { fetched = true } }
            try {
                withTimeout(5000) {
                    entered.await()
                    sync.runOne(99)
                    sync.run()
                }
            } finally {
                release.complete(Unit)
            }
            assertTrue(first.await().newIds.isEmpty())
            assertEquals(1, calls)
        }
}
