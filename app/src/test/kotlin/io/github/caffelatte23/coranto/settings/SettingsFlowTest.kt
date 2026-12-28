package io.github.caffelatte23.coranto.settings

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.MainActivity
import io.github.caffelatte23.coranto.OnboardedRule
import io.github.caffelatte23.coranto.data.ThemeChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val onboarded = OnboardedRule()

    private fun waitFor(text: String) =
        compose.waitUntil(30_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun choosingAThemeFromHomeChangesTheSetting() {
        val app = RuntimeEnvironment.getApplication() as CorantoApplication
        onboarded.finishOnboarding()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(30_000) {
                compose.onAllNodesWithContentDescription("設定").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("設定").performClick()
            waitFor("テーマ")
            compose.onNodeWithText("テーマ").performClick()
            waitFor("ダーク")
            compose.onNodeWithText("ダーク").performClick()

            compose.waitUntil(30_000) {
                runBlocking {
                    app.container.settingStore.settings
                        .first()
                }.theme == ThemeChoice.Dark
            }
            // 画面は DB の値を受け取ってから変わる
            compose.waitUntil(30_000) {
                compose.waitForIdle()
                compose.onAllNodes(hasText("ダーク") and isSelected()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("戻る").performClick()
            waitFor("文字の大きさ")
        }
    }
}
