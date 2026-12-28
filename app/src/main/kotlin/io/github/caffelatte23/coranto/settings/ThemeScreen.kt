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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.ThemeChoice
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.theme.colorsOf
import io.github.caffelatte23.coranto.ui.TopBar

@Composable
fun ThemeScreen(
    settings: Settings,
    onSelect: (ThemeChoice) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings_theme), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp)) {
            Column(Modifier.selectableGroup()) {
                ThemeChoice.entries.forEach { name ->
                    Choice(name, settings.theme == name, onSelect = { onSelect(name) })
                }
            }
        }
    }
}

@Composable
fun themeName(name: ThemeChoice): String =
    stringResource(
        when (name) {
            ThemeChoice.System -> R.string.theme_system
            ThemeChoice.Light -> R.string.theme_light
            ThemeChoice.Dark -> R.string.theme_dark
        },
    )

@Composable
private fun Choice(
    name: ThemeChoice,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CorantoTheme.colors
    val note =
        when (name) {
            ThemeChoice.System -> R.string.theme_system_note
            ThemeChoice.Light -> R.string.theme_light_note
            ThemeChoice.Dark -> R.string.theme_dark_note
        }
    Row(
        modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .border(1.dp, if (selected) colors.ink else colors.hair)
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
        Box(Modifier.size(20.dp).border(1.dp, colors.mut, CircleShape).padding(4.dp)) {
            if (selected) Box(Modifier.fillMaxSize().background(colors.ink, CircleShape))
        }
    }
}

@Composable
private fun Sample(name: ThemeChoice) {
    Row(Modifier.size(64.dp, 88.dp)) {
        val themes =
            when (name) {
                ThemeChoice.System -> listOf(ThemeName.Std, ThemeName.Dark)
                ThemeChoice.Light -> listOf(ThemeName.Std)
                ThemeChoice.Dark -> listOf(ThemeName.Dark)
            }
        themes.forEach { theme ->
            val sample = colorsOf(theme)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(sample.bg)
                    .padding(5.dp),
                Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(32.dp).background(sample.hair))
                Box(Modifier.fillMaxWidth().height(5.dp).background(sample.ink))
                Box(Modifier.fillMaxWidth().height(4.dp).background(sample.mut))
                Box(Modifier.fillMaxWidth().weight(1f).background(sample.hair))
            }
        }
    }
}
