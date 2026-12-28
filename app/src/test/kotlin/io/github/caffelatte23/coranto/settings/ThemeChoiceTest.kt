package io.github.caffelatte23.coranto.settings

import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.ThemeChoice
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
    @Test
    fun themeOfFollowsSystemDarkOnlyWhenAsked() {
        assertEquals(ThemeName.Dark, themeOf(Settings(), systemDark = true))
        assertEquals(ThemeName.Std, themeOf(Settings(), systemDark = false))
        assertEquals(ThemeName.Std, themeOf(Settings(theme = ThemeChoice.Light), systemDark = true))
        assertEquals(ThemeName.Dark, themeOf(Settings(theme = ThemeChoice.Dark), systemDark = false))
    }
}
