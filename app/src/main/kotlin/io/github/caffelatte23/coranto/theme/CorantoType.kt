package io.github.caffelatte23.coranto.theme

import android.content.res.Resources
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import android.graphics.fonts.FontFamily as AndroidFontFamily

class CorantoType internal constructor(
    resources: Resources,
    textScale: Float,
) {
    private val heading = resources.style(FontWeight.ExtraBold)
    private val bold = resources.style(FontWeight.Bold)
    private val semiBold = resources.style(FontWeight.SemiBold)
    private val regular = resources.style(FontWeight.Normal)

    val title = heading.copy(fontSize = 22.sp, lineHeight = 48.sp)

    // 設定の文字の大きさは、記事の題名の card と line に掛ける
    val card = bold.copy(fontSize = (17 * textScale).sp, lineHeight = 1.5.em)
    val line = bold.copy(fontSize = (15 * textScale).sp, lineHeight = 1.5.em)
    val row = semiBold.copy(fontSize = 15.sp, lineHeight = 1.4.em)
    val label = bold.copy(fontSize = 13.sp, lineHeight = 20.sp)
    val button = bold.copy(fontSize = 14.sp)

    val logo = heading.copy(fontSize = 30.sp, lineHeight = 48.sp, letterSpacing = (-0.05).em)
    val article = heading.copy(fontSize = 30.sp, lineHeight = 1.32.em, letterSpacing = (-0.01).em)
    val hero = heading.copy(fontSize = 24.sp, lineHeight = 1.35.em)
    val headline = heading.copy(fontSize = 21.sp, lineHeight = 1.4.em)
    val section = heading.copy(fontSize = 18.sp)
    val tall = heading.copy(fontSize = 16.sp)
    val tile = heading.copy(fontSize = 15.sp)
    val lead = bold.copy(fontSize = (18 * textScale).sp, lineHeight = 1.75.em)
    val body = regular.copy(fontSize = (16 * textScale).sp, lineHeight = 1.95.em)
    val meta = regular.copy(fontSize = 12.5.sp, lineHeight = 18.sp)
}

private fun Resources.style(weight: FontWeight): TextStyle {
    fun family(id: Int): AndroidFontFamily {
        val font =
            Font
                .Builder(this, id)
                .setFontVariationSettings("'wght' ${weight.weight}")
                .setWeight(weight.weight)
                .build()
        return AndroidFontFamily.Builder(font).build()
    }

    val typeface =
        Typeface
            .CustomFallbackBuilder(family(R.font.inter))
            .addCustomFallback(family(R.font.noto_sans_jp))
            .setStyle(FontStyle(weight.weight, FontStyle.FONT_SLANT_UPRIGHT))
            .build()
    return TextStyle(fontFamily = FontFamily(typeface), fontWeight = weight, lineHeight = 1.42.em)
}
