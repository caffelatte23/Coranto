package io.github.caffelatte23.coranto.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    private val scope: CoroutineScope,
    private val reschedule: (Settings) -> Unit,
) : ViewModel() {
    val settings = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP), null)

    fun choose(
        theme: ThemeName,
        systemDark: Boolean,
    ) = change { it.choose(theme, systemDark) }

    fun setFollowDark(on: Boolean) = change { it.copy(followDark = on) }

    fun cycleTextSize() = change { it.copy(textSize = sizes.after(it.textSize)) }

    fun cycleInterval() = change { it.copy(intervalMin = intervals.after(it.intervalMin)) }

    fun setWifiOnly(on: Boolean) = change { it.copy(wifiOnly = on) }

    // 画面を閉じても、書き込みと予約は最後まで行う
    private fun change(block: (Settings) -> Settings) {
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

    private fun <T> List<T>.after(value: T) = this[(indexOf(value) + 1) % size]
}

class SettingsActions(
    val onBack: () -> Unit,
    val onTheme: () -> Unit,
    val onTextSize: () -> Unit,
    val onInterval: () -> Unit,
    val onWifi: (Boolean) -> Unit,
)
