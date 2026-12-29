package io.github.caffelatte23.coranto.settings

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.MainActivity
import io.github.caffelatte23.coranto.OnboardedRule
import io.github.caffelatte23.coranto.data.ThemeChoice
import io.github.caffelatte23.coranto.data.db.Source
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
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

    private fun openSettings(): ActivityScenario<MainActivity> {
        onboarded.finishOnboarding()
        return ActivityScenario.launch(MainActivity::class.java).also {
            compose.waitUntil(30_000) {
                compose.onAllNodesWithContentDescription("設定").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("設定").performClick()
            waitFor("テーマ")
        }
    }

    @Test
    fun sectionsInOrder() {
        openSettings().use {
            val tops =
                listOf("表示", "更新", "通知", "AI", "データ").map {
                    compose
                        .onNodeWithText(it)
                        .fetchSemanticsNode()
                        .positionInRoot.y
                }
            assertTrue(tops.zipWithNext().all { (a, b) -> a < b })
            compose.onNodeWithText("プライバシーポリシー").assertDoesNotExist()
        }
    }

    @Test
    fun notifyingCount() {
        openSettings().use {
            waitFor("なし")
            val sources = (RuntimeEnvironment.getApplication() as CorantoApplication).container.db.sourceDao()
            val id =
                runBlocking {
                    sources.insert(Source(title = "A", feedUrl = "https://example.com/a", notify = true))
                    sources.insert(Source(title = "B", feedUrl = "https://example.com/b", notify = true))
                }
            waitFor("2件")
            runBlocking { sources.setNotify(id, false) }
            waitFor("1件")
        }
    }

    @Test
    fun notifyRowOpensSources() {
        openSettings().use { scenario ->
            compose.onNodeWithText("通知するソース").performScrollTo().performClick()
            waitForTab("ソース")
            scenario.recreate()
            waitForTab("ソース")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForTab("ホーム")
        }
    }

    private fun waitForTab(name: String) =
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasText(name) and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun changesApplyAtOnce() {
        openSettings().use {
            compose.onNodeWithText("文字の大きさ").performClick()
            waitFor("大きめ")
            compose.onNodeWithText("記事の本文に反映します").assertDoesNotExist()
            compose.onNodeWithText("新着を確認する間隔").performClick()
            waitFor("3時間ごと")
        }
    }

    @Test
    fun choosingAThemeFromHomeChangesTheSetting() {
        val app = RuntimeEnvironment.getApplication() as CorantoApplication
        openSettings().use {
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
