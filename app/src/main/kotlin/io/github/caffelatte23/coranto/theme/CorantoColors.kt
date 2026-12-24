package io.github.caffelatte23.coranto.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ThemeName { Std, Vivid, Dark }

@Immutable
data class CorantoColors(
    val bg: Color,
    val ink: Color,
    val tx: Color,
    val mut: Color,
    val hair: Color,
    val band: Color,
    val co: Color,
    val ye: Color,
    val bl: Color,
    val gr: Color,
    val vi: Color,
    val ai: Color,
)

fun CorantoColors.face(index: Int): Color = listOf(co, ye, bl, gr, vi)[index]

fun colorsOf(name: ThemeName): CorantoColors =
    when (name) {
        ThemeName.Std -> StdColors
        ThemeName.Vivid -> VividColors
        ThemeName.Dark -> DarkColors
    }

private val StdColors =
    CorantoColors(
        bg = Color(0xFFFFFBF8),
        ink = Color(0xFF2B2126),
        tx = Color(0xFF2B2126),
        mut = Color(0xFF6F5F62),
        hair = Color(0xFFEDDFD9),
        band = Color(0xFFF9EEE9),
        co = Color(0xFFF49C86),
        ye = Color(0xFFF7D59A),
        bl = Color(0xFFD3CDF2),
        gr = Color(0xFFD8E2C6),
        vi = Color(0xFFE8DBF6),
        ai = Color(0xFF43324F),
    )

private val VividColors =
    CorantoColors(
        bg = Color(0xFFFFFFFF),
        ink = Color(0xFF15161A),
        tx = Color(0xFF15161A),
        mut = Color(0xFF5E6068),
        hair = Color(0xFFE3E4E8),
        band = Color(0xFFF1F2F5),
        co = Color(0xFFFF7A59),
        ye = Color(0xFFFFD24A),
        bl = Color(0xFFBBD4FF),
        gr = Color(0xFFBDEBCB),
        vi = Color(0xFFDCD2FF),
        ai = Color(0xFF15161A),
    )

private val DarkColors =
    CorantoColors(
        bg = Color(0xFF121317),
        ink = Color(0xFFF2F2F4),
        tx = Color(0xFF15161A),
        mut = Color(0xFFA6A9B2),
        hair = Color(0xFF2E3038),
        band = Color(0xFF1D1E24),
        co = Color(0xFFF98567),
        ye = Color(0xFFEFC347),
        bl = Color(0xFF9DBDF3),
        gr = Color(0xFFA2D8B3),
        vi = Color(0xFFC6B8F5),
        ai = Color(0xFF33294F),
    )
