package io.github.caffelatte23.coranto.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ThemeName { Light, Dark }

@Immutable
data class CorantoColors(
    val bg: Color,
    val ink: Color,
    val mut: Color,
    val hair: Color,
    val field: Color,
    val accent: Color,
    /** 画像がまだ無いところと、テーマの見本の地 */
    val picture: Color,
)

/** ソースの印の地。白い文字を載せる */
fun sourceColor(seed: Long): Color = sourceColors[seed.mod(sourceColors.size)]

private val sourceColors =
    listOf(
        Color(0xFF4F8FC9),
        Color(0xFF6E9E4A),
        Color(0xFFC77B45),
        Color(0xFF4E9C70),
        Color(0xFF7A6BB8),
        Color(0xFF4A6FA8),
        Color(0xFF5D6E80),
        Color(0xFF9A6A55),
        Color(0xFF3E4146),
    )

fun colorsOf(name: ThemeName): CorantoColors =
    when (name) {
        ThemeName.Light -> LightColors
        ThemeName.Dark -> DarkColors
    }

private val LightColors =
    CorantoColors(
        bg = Color(0xFFFAFAF7),
        ink = Color(0xFF1E2023),
        mut = Color(0xFF62666D),
        hair = Color(0xFFE4E3DD),
        field = Color(0xFFEFEEE9),
        accent = Color(0xFFB5543B),
        picture = Color(0xFFD7DEE5),
    )

private val DarkColors =
    CorantoColors(
        bg = Color(0xFF16171A),
        ink = Color(0xFFECECEA),
        mut = Color(0xFFA3A6AD),
        hair = Color(0xFF2C2E33),
        field = Color(0xFF24262A),
        accent = Color(0xFFE08A6E),
        picture = Color(0xFF3A3F47),
    )
