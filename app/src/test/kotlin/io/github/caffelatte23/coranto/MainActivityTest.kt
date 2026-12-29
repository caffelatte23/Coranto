package io.github.caffelatte23.coranto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsAppName() {
        assertShowsAppName()
    }

    /** 3ボタンのナビゲーションバーの後ろに、端末が白い幕を敷かない */
    @Test
    fun navigationBarHasNoScrim() {
        assertShowsAppName()

        assertFalse(compose.activity.window.isNavigationBarContrastEnforced)
    }

    // 設定値と記事を読み終えるまでは何も描かないので、出るまで待つ
    private fun assertShowsAppName() {
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Coranto").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Coranto").assertIsDisplayed()
    }
}
