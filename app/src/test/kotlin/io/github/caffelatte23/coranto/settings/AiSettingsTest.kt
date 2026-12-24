package io.github.caffelatte23.coranto.settings

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.SettingsRoute
import io.github.caffelatte23.coranto.data.KeyBox
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSettingsTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(ComponentActivityRule()).around(compose)

    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val key = KeyGenerator.getInstance("AES").generateKey()
    private val keys = KeyBox(app.cacheDir.resolve("test-key")) { key }
    private val toggle = "今日のまとめを作る"

    private fun show() {
        compose.setContent {
            CorantoTheme(ThemeName.Std) { SettingsRoute(app.container, onTheme = {}, onBack = {}, keys = keys) }
        }
        waitFor(toggle)
    }

    private fun waitFor(text: String) =
        compose.waitUntil(30000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun press(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun secure() =
        ShadowDialog
            .getLatestDialog()
            .window!!
            .attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test fun cancelLeavesAiOffAndSaveShowsOnlyStatus() {
        show()
        waitFor("未設定")
        press(toggle)
        compose.waitForIdle()
        assertTrue(secure())
        compose.onNode(hasSetTextAction()).performTextInput("discard")
        press("キャンセル")
        compose.onNodeWithText(toggle).assertIsOff()
        press(toggle)
        compose.onNodeWithText("保存").assertIsNotEnabled()
        val dummy =
            java.util.UUID
                .randomUUID()
                .toString()
        compose.onNode(hasSetTextAction()).performTextInput(dummy)
        press("保存")
        waitFor("設定済み")
        compose.waitUntil(30000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
        assertTrue(compose.onAllNodesWithText(dummy, substring = true).fetchSemanticsNodes().isEmpty())
        compose.waitUntil(30000) { compose.onAllNodes(hasText(toggle) and isOn()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(toggle).assertIsOn()
        press("APIキー")
        compose.onNodeWithText("保存").assertIsNotEnabled()
        press("キャンセル")
        press(toggle)
        compose.waitUntil(30000) { compose.onAllNodes(hasText(toggle) and isOff()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun memoIsEditableOutsideSecureWindow() {
        show()
        press("興味のメモ")
        compose.waitForIdle()
        assertFalse(secure())
        compose.onNode(hasSetTextAction()).performTextInput("AndroidとKotlin")
        press("保存")
        waitFor("AndroidとKotlin")
    }
}
