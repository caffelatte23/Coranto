package io.github.caffelatte23.coranto

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import coil3.compose.setSingletonImageLoaderFactory
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName

@Composable
fun CorantoApp() {
    val container = (LocalContext.current.applicationContext as CorantoApplication).container
    setSingletonImageLoaderFactory { container.imageLoader }
    val settings by container.settingStore.settings.collectAsStateWithLifecycle(initialValue = null as Settings?)
    // 読み終える前に描くと、選んでいないテーマが一瞬見える
    val loaded = settings ?: return

    val dark = loaded.followDark && isSystemInDarkTheme()
    val theme =
        if (dark) {
            ThemeName.Dark
        } else {
            ThemeName.entries.first { it.name.equals(loaded.theme, ignoreCase = true) }
        }
    SystemBars(dark = theme == ThemeName.Dark)
    CorantoTheme(theme, loaded.textSize) {
        val backStack = rememberNavBackStack(Route.Main)
        NavDisplay(
            backStack = backStack,
            entryProvider = remember { entryProvider { entry<Route.Main> { MainScreen(container) } } },
        )
    }
}

/** 時計や戻るボタンの色を、端末の設定ではなく選んだテーマに合わせる */
@Composable
private fun SystemBars(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        activity.enableEdgeToEdge(style, style)
    }
}
