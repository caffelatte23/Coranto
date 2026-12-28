package io.github.caffelatte23.coranto.settings

import io.github.caffelatte23.coranto.data.ThemeChoice
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
    @Test
    fun themeOfFollowsSystemDarkOnlyWhenAsked() {
        assertEquals(ThemeName.Dark, themeOf(ThemeChoice.System, systemDark = true))
        assertEquals(ThemeName.Light, themeOf(ThemeChoice.System, systemDark = false))
        assertEquals(ThemeName.Light, themeOf(ThemeChoice.Light, systemDark = true))
        assertEquals(ThemeName.Light, themeOf(ThemeChoice.Light, systemDark = false))
        assertEquals(ThemeName.Dark, themeOf(ThemeChoice.Dark, systemDark = true))
        assertEquals(ThemeName.Dark, themeOf(ThemeChoice.Dark, systemDark = false))
    }
}
