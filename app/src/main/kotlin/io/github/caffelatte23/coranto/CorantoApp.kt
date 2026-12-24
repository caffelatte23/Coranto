package io.github.caffelatte23.coranto

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import coil3.compose.setSingletonImageLoaderFactory
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.sources.AddActions
import io.github.caffelatte23.coranto.sources.AddSourceScreen
import io.github.caffelatte23.coranto.sources.AddSourceViewModel
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName

@Composable
fun CorantoApp(
    shared: String? = null,
    onShareOpen: () -> Unit = {},
) {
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
    CorantoTheme(theme, loaded.textSize) { Screens(container, shared, onShareOpen) }
}

@Composable
private fun Screens(
    container: Container,
    shared: String?,
    onShareOpen: () -> Unit,
) {
    val backStack = rememberNavBackStack(Route.Main)
    val opened by rememberUpdatedState(onShareOpen)
    LaunchedEffect(shared) {
        if (shared == null) return@LaunchedEffect
        backStack.removeAll { it is Route.AddSource }
        backStack.add(Route.AddSource(shared))
        opened()
    }
    // 続けて押しても、最後の画面は残す
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }
    NavDisplay(
        backStack = backStack,
        onBack = back,
        // 画面を閉じたら、その画面の ViewModel も捨てる
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider {
                entry<Route.Main> { MainScreen(container, onAddSource = { backStack.add(Route.AddSource()) }) }
                entry<Route.AddSource> { AddSourceRoute(container, it.url, back) }
            },
    )
}

@Composable
private fun AddSourceRoute(
    container: Container,
    url: String,
    onBack: () -> Unit,
    model: AddSourceViewModel =
        viewModel {
            AddSourceViewModel(container.db.sourceDao(), container.feedFinder, container.syncRunner, container.scope)
        },
) {
    val search by model.search.collectAsStateWithLifecycle()
    val registered by model.registered.collectAsStateWithLifecycle()
    AddSourceScreen(
        url,
        search,
        registered,
        AddActions(onBack, model::edited, model::find, model::add),
        Modifier.background(CorantoTheme.colors.bg).safeDrawingPadding(),
    )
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
