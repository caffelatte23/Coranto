package io.github.caffelatte23.coranto

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import coil3.compose.setSingletonImageLoaderFactory
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.sync.scheduleSync
import io.github.caffelatte23.coranto.home.HomeFilter
import io.github.caffelatte23.coranto.onboarding.OnboardingRoute
import io.github.caffelatte23.coranto.search.SearchRoute
import io.github.caffelatte23.coranto.settings.RevealState
import io.github.caffelatte23.coranto.settings.SettingsActions
import io.github.caffelatte23.coranto.settings.SettingsScreen
import io.github.caffelatte23.coranto.settings.SettingsViewModel
import io.github.caffelatte23.coranto.settings.ThemeReveal
import io.github.caffelatte23.coranto.settings.ThemeScreen
import io.github.caffelatte23.coranto.settings.rememberRevealState
import io.github.caffelatte23.coranto.settings.themeOf
import io.github.caffelatte23.coranto.sources.AddActions
import io.github.caffelatte23.coranto.sources.AddSourceScreen
import io.github.caffelatte23.coranto.sources.AddSourceViewModel
import io.github.caffelatte23.coranto.sources.OpmlSnack
import io.github.caffelatte23.coranto.sources.rememberExport
import io.github.caffelatte23.coranto.sources.rememberImport
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.ui.SnackHost
import io.github.caffelatte23.coranto.ui.SnackState

@Composable
fun CorantoApp(
    request: Incoming? = null,
    onConsume: () -> Unit = {},
) {
    val container = (LocalContext.current.applicationContext as CorantoApplication).container
    setSingletonImageLoaderFactory { container.imageLoader }
    val settings by container.settingStore.settings.collectAsStateWithLifecycle(initialValue = null as Settings?)
    // 読み終える前に描くと、選んでいないテーマが一瞬見える
    val loaded = settings ?: return

    val theme = themeOf(loaded.theme, isSystemInDarkTheme())
    SystemBars(dark = theme == ThemeName.Dark)
    CorantoTheme(theme, loaded.textSize) {
        val reveal = rememberRevealState()
        ThemeReveal(reveal) { Screens(container, loaded.onboarded, reveal, request, onConsume) }
    }
}

@Composable
private fun Screens(
    container: Container,
    onboarded: Boolean,
    reveal: RevealState,
    request: Incoming?,
    onConsume: () -> Unit,
) {
    val tab = rememberSaveable { mutableStateOf(MainTab.Home) }
    var onlySource by remember { mutableStateOf<HomeFilter.BySource?>(null) }
    val backStack = rememberNavBackStack(if (onboarded) Route.Main else Route.Onboarding)
    // はじめにを終えたらホームに入れ替える
    LaunchedEffect(onboarded) {
        val at = backStack.indexOf(Route.Onboarding)
        if (onboarded && at >= 0) backStack[at] = Route.Main
    }
    OpenRequest(request, backStack, onboarded, onConsume)
    // 続けて押しても、最後の画面は残す
    val back: () -> Unit = {
        reveal.clear()
        if (backStack.size > 1) backStack.removeLastOrNull()
    }
    NavDisplay(
        backStack = backStack,
        onBack = back,
        // 一番下の画面が入れ替わるのは、はじめにを終えたときだけ
        transitionSpec = { if (backStack.size == 1) fade() else slide(PUSH, forward = true) },
        popTransitionSpec = { slide(POP, forward = false) },
        predictivePopTransitionSpec = { slide(POP, forward = false) },
        // 画面を閉じたら、その画面の ViewModel も捨てる
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
            entryProvider {
                entry<Route.Onboarding> { OnboardingRoute(container) }
                entry<Route.Main> {
                    MainScreen(
                        container,
                        onAddSource = { backStack.add(Route.AddSource()) },
                        onSettings = { backStack.add(Route.Settings) },
                        tap = request as? Incoming.Tap,
                        onConsume = onConsume,
                        tab = tab.value,
                        onTab = { tab.value = it },
                        onSearch = { backStack.add(Route.Search) },
                        onlySource = onlySource,
                        onShowSource = { onlySource = null },
                    )
                }
                entry<Route.Settings> {
                    SettingsRoute(container, onTheme = { backStack.add(Route.Theme) }, onBack = back) {
                        tab.value = MainTab.Sources
                        back()
                    }
                }
                entry<Route.Theme> { ThemeRoute(container, reveal, back) }
                entry<Route.AddSource> { AddSourceRoute(container, it.url, back) }
                entry<Route.Search> {
                    SearchRoute(container, back) { source ->
                        onlySource = source
                        tab.value = MainTab.Home
                        back()
                    }
                }
            },
    )
}

/** 共有や通知から開いたときに、画面の重なりを合わせる */
@Composable
private fun OpenRequest(
    request: Incoming?,
    backStack: NavBackStack<NavKey>,
    onboarded: Boolean,
    onConsume: () -> Unit,
) {
    val opened by rememberUpdatedState(onConsume)
    LaunchedEffect(request) {
        when (request) {
            is Incoming.Share -> {
                backStack.removeAll { it is Route.AddSource }
                backStack.add(Route.AddSource(request.url))
                opened()
            }

            is Incoming.Tap -> {
                while (backStack.size > 1) backStack.removeLastOrNull()
                if (!onboarded) opened()
            }

            null -> {}
        }
    }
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
    val notice by model.notice.collectAsStateWithLifecycle()
    val snack = remember { SnackState() }
    val onImport = rememberImport(model::importOpml)
    OpmlSnack(notice, model::noticeShown, snack)
    Box {
        AddSourceScreen(
            url,
            search,
            registered,
            AddActions(onBack, model::edited, model::find, model::add, onImport),
            Modifier.background(CorantoTheme.colors.bg).safeDrawingPadding(),
        )
        SnackHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp))
    }
}

/** 時計や戻るボタンの色を、端末の設定ではなく選んだテーマに合わせる */
@Composable
private fun SystemBars(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, dark) {
        // auto だと、3ボタンのナビゲーションバーの後ろに端末が幕を敷く
        val style =
            if (dark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
        activity.enableEdgeToEdge(style, style)
    }
}

private const val PUSH = 230
private const val POP = 190
private const val UNDER = 0.24f
private const val FADE = 260

private fun fade() = fadeIn(tween(FADE)) togetherWith fadeOut(tween(FADE))

/** 上の画面は横から重ね、下の画面は少しだけ動かす */
private fun slide(
    millis: Int,
    forward: Boolean,
): ContentTransform {
    val over = tween<IntOffset>(millis)
    return if (forward) {
        slideInHorizontally(over) { it } togetherWith slideOutHorizontally(over) { -(it * UNDER).toInt() }
    } else {
        ContentTransform(
            slideInHorizontally(over) { -(it * UNDER).toInt() },
            slideOutHorizontally(over) { it },
            targetContentZIndex = -1f,
        )
    }
}

@Composable
private fun settingsViewModel(container: Container): SettingsViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel {
        SettingsViewModel(container.settingStore, container.db.sourceDao(), container.scope) {
            scheduleSync(context, it.intervalMin, it.wifiOnly)
        }
    }
}

@Composable
internal fun SettingsRoute(
    container: Container,
    onTheme: () -> Unit,
    onBack: () -> Unit,
    model: SettingsViewModel = settingsViewModel(container),
    onSources: () -> Unit,
) {
    val state by model.settings.collectAsStateWithLifecycle()
    val settings = state ?: return
    val snack = remember { SnackState() }
    val notice by model.notice.collectAsStateWithLifecycle()
    val notifying by model.notifying.collectAsStateWithLifecycle()
    val onExport = rememberExport(model::exportOpml)
    OpmlSnack(notice, model::noticeShown, snack)
    val screen = Modifier.background(CorantoTheme.colors.bg).safeDrawingPadding()
    Box {
        SettingsScreen(
            settings,
            onBack,
            SettingsActions(
                onTheme,
                model::cycleTextSize,
                model::cycleInterval,
                model::setWifiOnly,
                onSources,
                onExport,
            ),
            notifying = notifying,
            modifier = screen,
        )
        SnackHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp))
    }
}

@Composable
private fun ThemeRoute(
    container: Container,
    reveal: RevealState,
    onBack: () -> Unit,
    model: SettingsViewModel = settingsViewModel(container),
) {
    val state by model.settings.collectAsStateWithLifecycle()
    val settings = state ?: return
    val dark = isSystemInDarkTheme()

    // 見た目が変わるときだけ、円を広げる
    fun apply(
        next: Settings,
        change: () -> Unit,
    ) = if (themeOf(next.theme, dark) == themeOf(settings.theme, dark)) change() else reveal.reveal(change)

    ThemeScreen(
        settings,
        onSelect = { apply(settings.copy(theme = it)) { model.choose(it) } },
        onBack,
        Modifier.background(CorantoTheme.colors.bg).safeDrawingPadding(),
    )
}
