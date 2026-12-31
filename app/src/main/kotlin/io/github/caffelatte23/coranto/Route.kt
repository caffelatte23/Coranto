package io.github.caffelatte23.coranto

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Onboarding : Route

    @Serializable
    data object Main : Route

    @Serializable
    data class AddSource(
        val url: String = "",
    ) : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object Theme : Route

    @Serializable
    data object Search : Route
}

/** 下のメニュー */
enum class MainTab { Home, Saved, Sources }
