package io.github.caffelatte23.coranto.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.data.NotifyMode
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.SourceDao
import io.github.caffelatte23.coranto.data.digest.stopReasonOf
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
import java.time.LocalDate

private const val KEEP = 5_000L

private val sizes = listOf(1f, 1.15f, 0.9f)
private val intervals = listOf(60, 180, 15)

fun themeOf(
    settings: Settings,
    systemDark: Boolean,
): ThemeName =
    if (settings.followDark && systemDark) {
        ThemeName.Dark
    } else {
        ThemeName.entries.first { it.name.equals(settings.theme, ignoreCase = true) }
    }

/** 端末がダークのときに明るいテーマを選んだら、合わせるのをやめないと画面が変わらない */
fun Settings.choose(
    theme: ThemeName,
    systemDark: Boolean,
): Settings =
    copy(
        theme = theme.name.lowercase(),
        followDark = followDark && !(systemDark && theme != ThemeName.Dark),
    )

class SettingsViewModel(
    private val store: SettingStore,
    private val sources: SourceDao,
    private val scope: CoroutineScope,
    private val reschedule: (Settings) -> Unit,
) : ViewModel() {
    val settings = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP), null)
    val stopReason = store.aiAttempts.map { stopReasonOf(it, LocalDate.now()) }

    fun choose(
        theme: ThemeName,
        systemDark: Boolean,
    ) = change { it.choose(theme, systemDark) }

    fun setFollowDark(on: Boolean) = change { it.copy(followDark = on) }

    fun cycleTextSize() = change { it.copy(textSize = sizes.after(it.textSize)) }

    fun cycleInterval() = change { it.copy(intervalMin = intervals.after(it.intervalMin)) }

    fun setWifiOnly(on: Boolean) = change { it.copy(wifiOnly = on) }

    fun cycleNotification() = change { it.copy(notify = NotifyMode.entries.after(it.notify)) }

    fun setInterest(value: String) = change { it.copy(interest = value) }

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
    val onBack: () -> Unit,
    val onTheme: () -> Unit,
    val onTextSize: () -> Unit,
    val onInterval: () -> Unit,
    val onWifi: (Boolean) -> Unit,
    val onExport: () -> Unit,
)
