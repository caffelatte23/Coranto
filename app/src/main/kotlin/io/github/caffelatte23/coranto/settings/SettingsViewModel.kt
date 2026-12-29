package io.github.caffelatte23.coranto.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.ThemeChoice
import io.github.caffelatte23.coranto.data.db.SourceDao
import io.github.caffelatte23.coranto.data.feed.writeOpml
import io.github.caffelatte23.coranto.sources.OpmlNotice
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.OutputStream

private const val KEEP = 5_000L

private val sizes = listOf(1f, 1.15f, 0.9f)
private val intervals = listOf(60, 180, 15)

fun themeOf(
    choice: ThemeChoice,
    systemDark: Boolean,
): ThemeName =
    when (choice) {
        ThemeChoice.System -> if (systemDark) ThemeName.Dark else ThemeName.Light
        ThemeChoice.Light -> ThemeName.Light
        ThemeChoice.Dark -> ThemeName.Dark
    }

class SettingsViewModel(
    private val store: SettingStore,
    private val sources: SourceDao,
    private val scope: CoroutineScope,
    private val reschedule: (Settings) -> Unit,
) : ViewModel() {
    val settings = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP), null)

    val notifying: StateFlow<Int> =
        sources
            .all()
            .map { rows -> rows.count { it.notify } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP), 0)

    fun choose(theme: ThemeChoice) = change { it.copy(theme = theme) }

    fun cycleTextSize() = change { it.copy(textSize = sizes.after(it.textSize)) }

    fun cycleInterval() = change { it.copy(intervalMin = intervals.after(it.intervalMin)) }

    fun setWifiOnly(on: Boolean) = change { it.copy(wifiOnly = on) }

    private val mutableNotice = MutableStateFlow<OpmlNotice?>(null)
    val notice: StateFlow<OpmlNotice?> = mutableNotice.asStateFlow()

    fun noticeShown() {
        mutableNotice.value = null
    }

    fun exportOpml(open: () -> OutputStream?) {
        scope.launch(Dispatchers.IO) {
            val bytes = writeOpml(sources.list()).toByteArray()
            // 閉じるところまで終わって、はじめて成功
            val written = runCatching { open()?.use { it.write(bytes) } }.getOrNull()
            mutableNotice.value = if (written == null) OpmlNotice.ExportFailed else OpmlNotice.Exported
        }
    }

    // 画面を閉じても、書き込みと予約は最後まで行う
    internal fun change(block: (Settings) -> Settings) {
        scope.launch {
            var changed: Settings? = null
            store.update { old ->
                block(old).also { new ->
                    if (old.intervalMin != new.intervalMin || old.wifiOnly != new.wifiOnly) changed = new
                }
            }
            changed?.let(reschedule)
        }
    }
}

private fun <T> List<T>.after(value: T) = this[(indexOf(value) + 1) % size]

class SettingsActions(
    val onTheme: () -> Unit,
    val onTextSize: () -> Unit,
    val onInterval: () -> Unit,
    val onWifi: (Boolean) -> Unit,
    val onSources: () -> Unit,
    val onExport: () -> Unit,
)
