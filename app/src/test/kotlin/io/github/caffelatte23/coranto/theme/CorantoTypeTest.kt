package io.github.caffelatte23.coranto.theme

import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CorantoTypeTest {
    @Test
    fun textSizeSettingScalesOnlyArticleTitles() {
        val large = CorantoType(RuntimeEnvironment.getApplication().resources, 1.15f)

        with(large) {
            assertEquals((17 * 1.15f).sp, card.fontSize)
            assertEquals((15 * 1.15f).sp, line.fontSize)
            assertEquals(
                listOf(22.sp, 15.sp, 13.sp, 12.5.sp, 14.sp),
                listOf(title, row, label, meta, button).map { it.fontSize },
            )
        }
    }
}
