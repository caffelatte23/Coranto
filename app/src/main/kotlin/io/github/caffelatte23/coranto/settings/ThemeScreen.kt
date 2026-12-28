package io.github.caffelatte23.coranto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

private const val HALF = 0.5f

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
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(12.dp)) {
                ThemeChoice.entries.forEach { name ->
                    Choice(name, settings.theme == name, onSelect = { onSelect(name) })
                }
            }
            BasicText(
                stringResource(R.string.theme_accent_note),
                Modifier.padding(vertical = 16.dp),
                CorantoTheme.type.meta.copy(color = CorantoTheme.colors.mut),
            )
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
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.ink else colors.hair, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Sample(name)
        Column(Modifier.weight(1f)) {
            BasicText(themeName(name), style = CorantoTheme.type.button.copy(color = colors.ink, fontSize = 15.sp))
            BasicText(
                stringResource(note),
                Modifier.padding(top = 2.dp),
                CorantoTheme.type.meta.copy(color = colors.mut, fontSize = 13.sp, lineHeight = 22.sp),
            )
        }
        Box(
            Modifier.size(22.dp).border(1.dp, if (selected) colors.ink else colors.mut, CircleShape).padding(5.dp),
        ) {
            if (selected) Box(Modifier.fillMaxSize().background(colors.ink, CircleShape))
        }
    }
}

@Composable
private fun Sample(name: ThemeChoice) {
    val light = colorsOf(ThemeName.Light)
    val dark = colorsOf(ThemeName.Dark)
    val base = if (name == ThemeChoice.Dark) dark else light
    // 端末に合わせる見本は、地を左右で塗り分けて、どちらでも見える色を載せる
    val right = if (name == ThemeChoice.System) dark.bg else base.bg
    val bar = if (name == ThemeChoice.System) dark.mut else base.ink
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .size(72.dp, 96.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(HALF to base.bg, HALF to right))
            .border(1.dp, base.hair, shape)
            .padding(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(33.dp).background(base.picture, RoundedCornerShape(4.dp)))
        Box(Modifier.padding(top = 5.dp).size(43.dp, 5.dp).background(bar))
        Box(Modifier.padding(top = 5.dp).size(30.dp, 5.dp).background(bar))
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(17.dp).background(base.picture, RoundedCornerShape(3.dp)))
    }
}
