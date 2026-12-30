package io.github.caffelatte23.coranto.search

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchScreenTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun searchesOnlyFromTheKeyboardAction() {
        val searched = mutableListOf<String>()
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                SearchScreen(
                    SearchState(),
                    onSearch = { searched += it },
                    onClear = {},
                    onBack = {},
                    onOpen = {},
                )
            }
        }
        val field = compose.onNode(hasSetTextAction())

        field.performTextInput("Compose")
        compose.waitForIdle()
        assertEquals(emptyList<String>(), searched)
        field.performImeAction()

        assertEquals(listOf("Compose"), searched)
    }
}
