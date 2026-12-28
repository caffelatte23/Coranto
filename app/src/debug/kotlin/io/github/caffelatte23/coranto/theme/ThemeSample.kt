package io.github.caffelatte23.coranto.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.R

@Preview
@Composable
private fun ThemeSample() {
    Column {
        ThemeName.entries.forEach { name ->
            CorantoTheme(name) {
                val colors = CorantoTheme.colors
                Column(Modifier.background(colors.bg).padding(16.dp)) {
                    Row {
                        with(colors) {
                            listOf(
                                bg,
                                ink,
                                tx,
                                mut,
                                hair,
                                field,
                                accent,
                                picture,
                                band,
                                co,
                                ye,
                                bl,
                                gr,
                                vi,
                                ai,
                            ).forEach {
                                Box(Modifier.weight(1f).height(32.dp).background(it))
                            }
                        }
                    }
                    with(CorantoTheme.type) {
                        listOf(
                            logo,
                            article,
                            hero,
                            headline,
                            section,
                            tall,
                            tile,
                            lead,
                            body,
                            title,
                            card,
                            line,
                            row,
                            label,
                            meta,
                            button,
                        ).forEach {
                            BasicText(stringResource(R.string.theme_sample), style = it.copy(color = colors.ink))
                        }
                    }
                }
            }
        }
    }
}
