package io.github.caffelatte23.coranto

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ShareTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private fun has(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun sharedUrlOpensTheAddScreenWithoutAdding() {
        val intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "題名 https://example.com/a")

        val app = context as CorantoApplication
        runBlocking { app.container.settingStore.update { it.copy(onboarded = true) } }

        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            compose.waitUntil(30_000) { has("https://example.com/a") }
            // 戻ると紙面に戻り、作り直しても開き直さない
            compose.onNodeWithContentDescription("戻る").performClick()
            scenario.recreate()
            compose.waitUntil(30_000) { has("Coranto") }

            assertEquals(false, has("https://example.com/a"))
            val container = (context as CorantoApplication).container
            assertEquals(
                0,
                runBlocking {
                    container.db
                        .sourceDao()
                        .list()
                        .size
                },
            )
        }
    }
}
