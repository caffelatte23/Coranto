package io.github.caffelatte23.coranto.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ThemeName { Light, Dark }

@Immutable
data class CorantoColors(
    val bg: Color,
    val ink: Color,
    val tx: Color,
    val mut: Color,
    val hair: Color,
    val field: Color,
    val accent: Color,
    /** 画像がまだ無いところと、テーマの見本の地 */
    val picture: Color,
    // ここから下は作り替える前の画面が使う色
    val band: Color,
    val co: Color,
    val ye: Color,
    val bl: Color,
    val gr: Color,
    val vi: Color,
    val ai: Color,
)

fun CorantoColors.face(index: Int): Color = listOf(co, ye, bl, gr, vi)[index]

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
        tx = Color(0xFF2B2126),
        mut = Color(0xFF62666D),
        hair = Color(0xFFE4E3DD),
        field = Color(0xFFEFEEE9),
        accent = Color(0xFFB5543B),
        picture = Color(0xFFD7DEE5),
        band = Color(0xFFF9EEE9),
        co = Color(0xFFF49C86),
        ye = Color(0xFFF7D59A),
        bl = Color(0xFFD3CDF2),
        gr = Color(0xFFD8E2C6),
        vi = Color(0xFFE8DBF6),
        ai = Color(0xFF43324F),
    )

private val DarkColors =
    CorantoColors(
        bg = Color(0xFF16171A),
        ink = Color(0xFFECECEA),
        tx = Color(0xFF15161A),
        mut = Color(0xFFA3A6AD),
        hair = Color(0xFF2C2E33),
        field = Color(0xFF24262A),
        accent = Color(0xFFE08A6E),
        picture = Color(0xFF3A3F47),
        band = Color(0xFF1D1E24),
        co = Color(0xFFF98567),
        ye = Color(0xFFEFC347),
        bl = Color(0xFF9DBDF3),
        gr = Color(0xFFA2D8B3),
        vi = Color(0xFFC6B8F5),
        ai = Color(0xFF33294F),
    )
