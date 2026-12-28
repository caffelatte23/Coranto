// 配色と書体は画面全体で共有するため、テーマでまとめて提供する。
@file:Suppress("ktlint:compose:compositionlocal-allowlist", "ComposeCompositionLocalUsage")

package io.github.caffelatte23.coranto.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalResources

private val LocalColors = staticCompositionLocalOf { colorsOf(ThemeName.Light) }
private val LocalType = staticCompositionLocalOf<CorantoType> { error("Missing CorantoTheme") }

object CorantoTheme {
    val colors: CorantoColors
        @Composable get() = LocalColors.current
    val type: CorantoType
        @Composable get() = LocalType.current
}

@Composable
fun CorantoTheme(
    name: ThemeName,
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val resources = LocalResources.current
    val type = remember(resources, textScale) { CorantoType(resources, textScale) }
    CompositionLocalProvider(LocalColors provides colorsOf(name), LocalType provides type, content = content)
}
