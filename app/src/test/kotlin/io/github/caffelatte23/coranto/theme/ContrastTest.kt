package io.github.caffelatte23.coranto.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    @Test
    fun textMeetsMinimumContrast() {
        for (name in ThemeName.entries) {
            with(colorsOf(name)) {
                checkContrast(name, ink, bg)
                checkContrast(name, mut, bg)
                checkContrast(name, accent, bg)
                checkContrast(name, mut, field)
                // 作り替える前の画面が使う色
                checkContrast(name, mut, band)
                for (index in 0..4) checkContrast(name, tx, face(index))
                checkContrast(name, Color.White, ai)
                checkContrast(name, vi, ai)
            }
        }
    }

    private fun checkContrast(
        name: ThemeName,
        text: Color,
        background: Color,
    ) {
        val a = text.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("$name $text on $background = $ratio", ratio >= 4.5f)
    }
}
