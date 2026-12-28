package io.github.caffelatte23.coranto.theme

import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.toArgb
import io.github.caffelatte23.coranto.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 起動直後の窓の地が、テーマの地と同じ色になる */
@RunWith(RobolectricTestRunner::class)
class WindowBackgroundTest {
    private fun windowBackground(): Int {
        val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_Coranto)
        val attrs = context.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        return attrs.getColor(0, 0).also { attrs.recycle() }
    }

    @Test
    @Config(qualifiers = "notnight")
    fun light() = assertEquals(colorsOf(ThemeName.Light).bg.toArgb(), windowBackground())

    @Test
    @Config(qualifiers = "night")
    fun dark() = assertEquals(colorsOf(ThemeName.Dark).bg.toArgb(), windowBackground())
}
