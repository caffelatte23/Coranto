package io.github.caffelatte23.coranto.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.NotificationSettingsLink
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.rememberNotificationPermission
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Hairline
import io.github.caffelatte23.coranto.ui.Knob
import io.github.caffelatte23.coranto.ui.SectionLabel
import io.github.caffelatte23.coranto.ui.TopBar

private const val QUARTER = 15
private const val SLOWEST = 180

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    actions: SettingsActions,
    notifying: Int,
    modifier: Modifier = Modifier,
    ai: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings_title), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionLabel(stringResource(R.string.settings_display))
            SettingRow(
                stringResource(R.string.settings_theme),
                value = themeName(settings.theme),
                onClick = actions.onTheme,
            )
            Hairline()
            SettingRow(
                stringResource(R.string.settings_text_size),
                value = sizeName(settings.textSize),
                onClick = actions.onTextSize,
            )
            SectionLabel(stringResource(R.string.settings_update))
            SettingRow(
                stringResource(R.string.settings_interval),
                value = intervalName(settings.intervalMin),
                onClick = actions.onInterval,
            )
            Hairline()
            SwitchRow(
                stringResource(R.string.settings_wifi),
                stringResource(R.string.settings_wifi_note),
                settings.wifiOnly,
                actions.onWifi,
            )
            SectionLabel(stringResource(R.string.notice_label))
            SettingRow(
                stringResource(R.string.settings_sources),
                stringResource(R.string.settings_sources_note),
                if (notifying == 0) {
                    stringResource(R.string.settings_none)
                } else {
                    stringResource(R.string.settings_count, notifying)
                },
                actions.onSources,
            )
            if (notifying > 0 && rememberNotificationPermission().blocked) NotificationSettingsLink()
            SectionLabel(stringResource(R.string.ai_title))
            ai()
            SectionLabel(stringResource(R.string.settings_data))
            SettingRow(stringResource(R.string.opml_export), onClick = actions.onExport)
        }
    }
}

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
internal fun SettingRow(
    title: String,
    note: String? = null,
    value: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        RowText(title, note, Modifier.weight(1f))
        if (value != null) {
            BasicText(value, style = CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut, fontSize = 14.sp))
        }
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    note: String?,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = onChange),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        RowText(title, note, Modifier.weight(1f))
        Knob(on)
    }
}

@Composable
private fun RowText(
    title: String,
    note: String?,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    Column(modifier.padding(vertical = 9.dp)) {
        val type = CorantoTheme.type
        val style = type.meta.copy(color = colors.ink, fontSize = type.line.fontSize, lineHeight = type.row.lineHeight)
        BasicText(title, style = style)
        if (note != null) BasicText(note, style = CorantoTheme.type.meta.copy(color = colors.mut))
    }
}
