package io.github.caffelatte23.coranto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class LaunchE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun survivesRecreation() {
        assertShowsAppName()
        compose.activityRule.scenario.recreate()
        assertShowsAppName()
    }

    // 設定値と記事を読み終えるまでは何も描かないので、出るまで待つ
    private fun assertShowsAppName() {
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Coranto").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Coranto").assertIsDisplayed()
    }
}
