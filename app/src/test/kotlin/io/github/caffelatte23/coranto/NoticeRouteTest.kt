package io.github.caffelatte23.coranto

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import io.github.caffelatte23.coranto.data.db.Article
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NoticeRouteTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val onboarded = OnboardedRule()
    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val home = "Coranto"
    private val url = "https://example.com/"

    private fun has(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) = compose.waitUntil(30_000) { has(text) }

    private fun send(
        scenario: ActivityScenario<MainActivity>,
        intent: Intent,
    ) {
        scenario.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent) }
    }

    /** 起動した先のうち、記事を開いたもの（通知の許可などは数えない） */
    private fun opened(): String? {
        val shadow = shadowOf(app)
        return generateSequence { shadow.nextStartedActivity }
            .firstOrNull { it.action == Intent.ACTION_VIEW }
            ?.dataString
    }

    private fun article(): Pair<Long, Intent> {
        onboarded.finishOnboarding()
        val row = Article(urlKey = "example.com", url = url, title = "通知の記事", publishedAt = 1, fetchedAt = 1)
        val id =
            runBlocking {
                withTimeout(10000) {
                    app.container.db
                        .articleDao()
                        .insert(row)
                }
            }
        return id to noticeIntent(app, Notice.Article(id, row.title, "出典"))
    }

    private fun waitForRead(id: Long) =
        runBlocking {
            withTimeout(30_000) {
                app.container.db
                    .articleDao()
                    .byId(id)
                    .first { it?.readAt != null }
            }
        }

    private fun waitForOpen(): String? {
        var sent: String? = null
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            sent = sent ?: opened()
            sent != null
        }
        return sent
    }

    @Test fun noticeOpensArticleOnSite() {
        val (id, target) = article()
        ActivityScenario.launch<MainActivity>(target).use {
            assertEquals(url, waitForOpen())
            waitForRead(id)
        }
    }

    @Test fun missingArticleOpensHome() {
        val (_, target) = article()
        ActivityScenario.launch<MainActivity>(Intent(target).putExtra("article", Long.MAX_VALUE)).use { scenario ->
            waitFor(home)
            compose.waitForIdle()
            assertNull(opened())
            // 前のアプリのまとめの通知には記事がない
            send(scenario, Intent(target).apply { removeExtra("article") })
            waitFor(home)
            assertNull(opened())
        }
    }

    @Test fun noticeOpensOnlyOnce() {
        val (_, target) = article()
        ActivityScenario.launch<MainActivity>(target).use { scenario ->
            assertEquals(url, waitForOpen())
            scenario.recreate()
            waitFor(home)
            compose.waitForIdle()
            assertNull(opened())
        }
        val history = Intent(target).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        ActivityScenario.launch<MainActivity>(history).use {
            waitFor(home)
            compose.waitForIdle()
            assertNull(opened())
        }
    }

    @Test fun shareStaysSeparateFromNotice() {
        val (_, target) = article()
        ActivityScenario.launch<MainActivity>(target).use { scenario ->
            waitForOpen()
            val share = Intent(target).setAction(Intent.ACTION_SEND).setType("text/plain")
            send(scenario, share.putExtra(Intent.EXTRA_TEXT, "https://example.com/a"))
            waitFor("https://example.com/a")
            send(scenario, target)
            assertEquals(url, waitForOpen())
            compose.waitForIdle()
            assertEquals(false, has("https://example.com/a"))
        }
    }
}
