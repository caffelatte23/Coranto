package io.github.caffelatte23.coranto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.theme.colorsOf
import io.github.caffelatte23.coranto.ui.TopBar

private const val LINE = 0.9f
private const val TALL = 1.4f

@Composable
fun ThemeScreen(
    settings: Settings,
    onSelect: (ThemeName) -> Unit,
    onFollowDark: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings_theme), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp)) {
            Column(Modifier.selectableGroup()) {
                ThemeName.entries.forEach { name ->
                    Choice(name, settings.theme.equals(name.name, ignoreCase = true), onSelect = { onSelect(name) })
                }
            }
            SwitchRow(stringResource(R.string.theme_follow), settings.followDark, onFollowDark)
        }
    }
}

@Composable
fun themeName(name: ThemeName): String =
    stringResource(
        when (name) {
            ThemeName.Std -> R.string.theme_std
            ThemeName.Vivid -> R.string.theme_vivid
            ThemeName.Dark -> R.string.theme_dark
        },
    )

@Composable
private fun Choice(
    name: ThemeName,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val note =
        when (name) {
            ThemeName.Std -> R.string.theme_std_note
            ThemeName.Vivid -> R.string.theme_vivid_note
            ThemeName.Dark -> R.string.theme_dark_note
        }
    Row(
        modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .background(if (selected) colors.band else colors.bg)
            .border(if (selected) 3.dp else 1.dp, if (selected) colors.co else colors.hair)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(12.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Sample(name)
        Column(Modifier.weight(1f)) {
            BasicText(themeName(name), style = CorantoTheme.type.section.copy(color = colors.ink, fontSize = 19.sp))
            BasicText(
                stringResource(note),
                Modifier.padding(top = 4.dp),
                CorantoTheme.type.meta.copy(color = colors.mut, fontSize = 13.sp),
            )
        }
    }
}

/** そのテーマの紙面を小さくした見本 */
@Composable
private fun Sample(
    name: ThemeName,
    modifier: Modifier = Modifier,
) {
    val sample = colorsOf(name)
    Column(
        modifier
            .size(96.dp, 124.dp)
            .background(sample.bg)
            .border(1.dp, sample.hair)
            .padding(8.dp)
            .clearAndSetSemantics {},
        Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.width(38.dp).height(7.dp).background(sample.ink))
        Box(Modifier.fillMaxWidth().height(32.dp).background(sample.co))
        Box(Modifier.fillMaxWidth(LINE).height(5.dp).background(sample.ink))
        Row(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f).fillMaxSize().background(sample.ye))
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth().background(sample.ai))
                Box(Modifier.weight(TALL).fillMaxWidth().background(sample.bl))
            }
        }
    }
}
