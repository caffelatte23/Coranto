package io.github.caffelatte23.coranto

import android.Manifest
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import io.github.caffelatte23.coranto.data.db.Source
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationPermissionTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val onboarded = OnboardedRule()
    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val confirm = "通知を許可する"
    private val toggle = "新着を知らせる"

    private fun press(text: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun openSource() {
        compose.waitUntil(15000) { compose.onAllNodesWithText("ソース").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("ソース").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("新聞").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("新聞").performClick()
        press(toggle)
    }

    private fun launch(): ActivityScenario<MainActivity> {
        onboarded.finishOnboarding()
        runBlocking {
            withTimeout(
                10000,
            ) {
                app.container.db
                    .sourceDao()
                    .insert(Source(title = "新聞", feedUrl = "https://example.com/feed"))
            }
        }
        return ActivityScenario.launch(MainActivity::class.java)
    }

    @Test fun sourceSwitchExplainsOnlyOnceAndSettingsKeepTheChoice() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        launch().use {
            openSource()
            press("今はしない")
            compose.onNodeWithText(toggle).assertIsOn()
            press(toggle)
            compose.waitForIdle()
            press(toggle)
            assertTrue(compose.onAllNodesWithText(confirm).fetchSemanticsNodes().isEmpty())
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(
                15000,
            ) { compose.onAllNodesWithContentDescription("設定").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("設定").performClick()
            press("今日のまとめだけ")
            press("すべて")
            press("なし")
            compose.waitUntil(15000) { compose.onAllNodesWithText("端末の通知設定を開く").fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Config(sdk = [32])
    @Test
    fun noRequestOnAndroid12() {
        launch().use {
            openSource()
            compose.waitUntil(
                15000,
            ) {
                runBlocking {
                    withTimeout(5000) {
                        app.container.db
                            .sourceDao()
                            .list()
                            .single()
                            .notify
                    }
                }
            }
            assertTrue(compose.onAllNodesWithText(confirm).fetchSemanticsNodes().isEmpty())
        }
    }
}
