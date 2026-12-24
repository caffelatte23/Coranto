package io.github.caffelatte23.coranto.settings

import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
    @Test
    fun themeOfFollowsSystemDarkOnlyWhenAsked() {
        assertEquals(ThemeName.Dark, themeOf(Settings(theme = "vivid"), systemDark = true))
        assertEquals(ThemeName.Vivid, themeOf(Settings(theme = "vivid"), systemDark = false))
        assertEquals(ThemeName.Std, themeOf(Settings(followDark = false), systemDark = true))
        assertEquals(ThemeName.Dark, themeOf(Settings(theme = "dark", followDark = false), systemDark = false))
    }
}
