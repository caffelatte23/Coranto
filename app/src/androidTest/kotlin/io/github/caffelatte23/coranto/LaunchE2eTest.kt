package io.github.caffelatte23.coranto

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class LaunchE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun survivesRecreation() {
        compose.onNodeWithText("Coranto").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Coranto").assertIsDisplayed()
    }
}
