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
            theme = ThemeChoice.Dark,
            textSize = 1.15f,
            intervalMin = 180,
            wifiOnly = true,
            topics = listOf(Topic.Ios, Topic.Ai),
            aiOn = true,
            aiWeb = false,
            hintCount = 2,
            onboarded = true,
        )

    @After
    fun close() = db.close()

    @Test
    fun defaults() =
        runBlocking {
            assertEquals(Settings(), store.settings.first())
        }

    @Test
    fun settingsRoundTrip() =
        runBlocking {
            store.update { changed }

            assertEquals(changed, SettingStore(dao).settings.first())
            assertEquals("Ios,Ai", dao.get("topics"))
            assertEquals("dark", dao.get("theme"))

            store.update { Settings() }
            assertEquals(Settings(), store.settings.first())
        }

    @Test
    fun brokenValueFallsBack() =
        runBlocking {
            listOf("theme", "hint_count", "text_size", "interval_min", "wifi_only", "ai_web", "ai_on", "onboarded")
                .forEach { dao.put(Setting(it, "abc")) }
            dao.put(Setting("topics", "abc,Web,Web"))

            assertEquals(Settings(topics = listOf(Topic.Web)), store.settings.first())

            dao.put(Setting("interval_min", "0"))
            dao.put(Setting("text_size", "NaN"))
            assertEquals(Settings(topics = listOf(Topic.Web)), store.settings.first())
        }

    @Test
    fun hintCountIsBounded() =
        runBlocking {
            store.update { it.copy(hintCount = 4) }
            assertEquals(3, store.settings.first().hintCount)
            dao.put(Setting("hint_count", "-1"))
            assertEquals(0, store.settings.first().hintCount)
        }

    @Test
    fun concurrentUpdatesKeepEveryChange() =
        runBlocking {
            coroutineScope {
                repeat(3) { launch(Dispatchers.Default) { store.update { it.copy(hintCount = it.hintCount + 1) } } }
            }
            assertEquals(3, store.settings.first().hintCount)
        }
}
