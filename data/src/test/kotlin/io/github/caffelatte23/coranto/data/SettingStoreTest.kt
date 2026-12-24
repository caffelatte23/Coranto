package io.github.caffelatte23.coranto.data

import androidx.room.Room
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Setting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SettingStoreTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val dao = db.settingDao()
    private val store = SettingStore(dao)

    private val changed =
        Settings(
            theme = "vivid",
            followDark = false,
            textSize = 1.15f,
            intervalMin = 180,
            wifiOnly = true,
            notify = NotifyMode.None,
            topics = listOf(Topic.Ios, Topic.Ai),
            aiOn = true,
            interest = "Kotlin,\nAI",
            onboarded = true,
        )

    @After
    fun close() = db.close()

    @Test
    fun defaults() =
        runBlocking {
            assertEquals(Settings(), store.settings.first())
            assertEquals("", store.aiTry())
        }

    @Test
    fun roundTripsEveryField() =
        runBlocking {
            store.update { changed }
            store.setAiTry("2026-12-24:1")

            assertEquals(changed, SettingStore(dao).settings.first())
            assertEquals("2026-12-24:1", store.aiTry())
            assertEquals("Ios,Ai", dao.get("topics"))
            assertEquals("none", dao.get("notify"))

            store.update { Settings() }
            assertEquals(Settings(), store.settings.first())
            assertEquals("2026-12-24:1", store.aiTry())
        }

    @Test
    fun brokenValueFallsBack() =
        runBlocking {
            listOf("theme", "follow_dark", "text_size", "interval_min", "wifi_only", "notify", "ai_on", "onboarded")
                .forEach { dao.put(Setting(it, "abc")) }
            dao.put(Setting("topics", "abc,Web,Web"))

            assertEquals(Settings(topics = listOf(Topic.Web)), store.settings.first())

            dao.put(Setting("interval_min", "0"))
            dao.put(Setting("text_size", "NaN"))
            assertEquals(Settings(topics = listOf(Topic.Web)), store.settings.first())
        }

    @Test
    fun interestIsCutAt500() =
        runBlocking {
            store.update { it.copy(interest = "a".repeat(501)) }
            assertEquals("a".repeat(500), store.settings.first().interest)

            // 500字目にまたがる絵文字は、丸ごと落とす
            store.update { it.copy(interest = "a".repeat(499) + "😀") }
            assertEquals("a".repeat(499), store.settings.first().interest)
        }

    @Test
    fun concurrentUpdatesKeepEveryChange() =
        runBlocking {
            coroutineScope {
                repeat(50) { launch(Dispatchers.Default) { store.update { it.copy(interest = it.interest + "a") } } }
            }

            assertEquals(
                50,
                store.settings
                    .first()
                    .interest.length,
            )
        }
}
