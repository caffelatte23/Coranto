package io.github.caffelatte23.coranto.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.NotificationSettingsLink
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.NotifyMode
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.Knob
import io.github.caffelatte23.coranto.ui.TopBar

private const val QUARTER = 15
private const val SLOWEST = 180
private const val FLIP = 180f

@Composable
fun SettingsScreen(
    settings: Settings,
    actions: SettingsActions,
    onNotify: () -> Unit,
    notificationsBlocked: Boolean,
    modifier: Modifier = Modifier,
    ai: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings_title), actions.onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 20.dp)) {
            Group(stringResource(R.string.settings_display)) {
                ValueRow(stringResource(R.string.settings_theme), themeName(themeOfChoice(settings)), actions.onTheme)
                ValueRow(stringResource(R.string.settings_text_size), sizeName(settings.textSize), actions.onTextSize)
            }
            Group(stringResource(R.string.settings_update)) {
                ValueRow(
                    stringResource(R.string.settings_interval),
                    intervalName(settings.intervalMin),
                    actions.onInterval,
                )
                SwitchRow(stringResource(R.string.settings_wifi), settings.wifiOnly, actions.onWifi)
                val mode =
                    when (settings.notify) {
                        NotifyMode.Digest -> R.string.notice_digest
                        NotifyMode.All -> R.string.notice_all
                        NotifyMode.None -> R.string.notice_none
                    }
                ValueRow(stringResource(R.string.notice_label), stringResource(mode), onNotify)
                if (notificationsBlocked) NotificationSettingsLink()
            }
            Group(stringResource(R.string.ai_title)) { ai() }
            Group(stringResource(R.string.settings_data)) {
                ValueRow(stringResource(R.string.opml_export), "", actions.onExport)
            }
        }
    }
}

/** 端末のダークに関係なく、選んであるテーマ */
private fun themeOfChoice(settings: Settings): ThemeName = themeOf(settings, systemDark = false)

@Composable
private fun sizeName(size: Float) =
    stringResource(
        when {
            size < 1f -> R.string.size_small
            size > 1f -> R.string.size_large
            else -> R.string.size_normal
        },
    )

@Composable
private fun intervalName(minutes: Int) =
    stringResource(
        when (minutes) {
            QUARTER -> R.string.interval_15
            SLOWEST -> R.string.interval_180
            else -> R.string.interval_60
        },
    )

@Composable
private fun Group(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CorantoTheme.colors
    Column(modifier.padding(start = 16.dp, end = 16.dp, bottom = 26.dp)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        BasicText(
            title,
            Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
            CorantoTheme.type.section.copy(color = colors.ink),
        )
        content()
    }
}

@Composable
internal fun ValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    note: String = "",
) {
    val colors = CorantoTheme.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                BasicText(label, style = rowStyle())
                if (note.isNotBlank()) {
                    BasicText(
                        note,
                        Modifier.padding(top = 2.dp),
                        rowStyle().copy(color = colors.mut, fontSize = 13.sp, lineHeight = 21.sp),
                    )
                }
            }
            if (value.isNotEmpty()) {
                BasicText(value, style = CorantoTheme.type.tile.copy(color = colors.ink, fontSize = 14.sp))
            }
            // 戻るの矢印を反転して、進むの矢印にする
            Image(
                painterResource(R.drawable.ic_back),
                null,
                Modifier.size(18.dp).rotate(FLIP),
                colorFilter = ColorFilter.tint(colors.mut),
            )
        }
        Hairline()
    }
}

@Composable
internal fun SwitchRow(
    label: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = onChange),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            BasicText(label, Modifier.weight(1f), rowStyle())
            Knob(on)
        }
        Hairline()
    }
}

@Composable
private fun rowStyle() = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.ink, fontSize = 15.sp)
