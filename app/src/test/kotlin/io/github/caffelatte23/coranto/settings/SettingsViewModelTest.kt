package io.github.caffelatte23.coranto.settings

import androidx.room.Room
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Collections

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val store = SettingStore(db.settingDao())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val scheduled = Collections.synchronizedList(mutableListOf<Pair<Int, Boolean>>())
    private val models = TestViewModels()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() = models.close(db, scope)

    private fun model() =
        models.track(
            SettingsViewModel(store, db.sourceDao(), scope) {
                scheduled +=
                    it.intervalMin to it.wifiOnly
            },
        )

    private fun <T> after(
        change: SettingsViewModel.() -> Unit,
        read: (Settings) -> T,
    ): T =
        runBlocking {
            model().change()
            withTimeout(10000) {
                scope.coroutineContext.job.children
                    .toList()
                    .joinAll()
                read(store.settings.first())
            }
        }

    @Test
    fun interestStaysWithinLimit() {
        assertEquals("文".repeat(500), after({ setInterest("文".repeat(501)) }) { it.interest })
    }

    @Test
    fun intervalCycles() {
        val seen = List(3) { after({ cycleInterval() }) { it.intervalMin } }

        assertEquals(listOf(180, 15, 60), seen)
    }

    @Test
    fun textSizeCycles() {
        val seen = List(3) { after({ cycleTextSize() }) { it.textSize } }

        assertEquals(listOf(1.15f, 0.9f, 1f), seen)
        assertEquals(emptyList<Pair<Int, Boolean>>(), scheduled)
    }

    @Test
    fun changingIntervalReschedules() {
        after({ cycleInterval() }) {}

        assertEquals(listOf(180 to false), scheduled)
    }

    @Test
    fun changingWifiReschedules() {
        after({ setWifiOnly(true) }) {}
        after({ setWifiOnly(true) }) {}

        assertEquals(listOf(60 to true), scheduled)
    }

    @Test
    fun choosingLightThemeInDarkTurnsOffFollow() {
        val settings = after({ choose(ThemeName.Std, systemDark = true) }) { it }

        assertEquals("std" to false, settings.theme to settings.followDark)
    }

    @Test
    fun choosingInLightKeepsFollow() {
        val settings = after({ choose(ThemeName.Vivid, systemDark = false) }) { it }

        assertEquals("vivid" to true, settings.theme to settings.followDark)
    }
}
