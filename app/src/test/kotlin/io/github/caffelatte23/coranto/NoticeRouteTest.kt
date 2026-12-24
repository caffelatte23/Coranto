package io.github.caffelatte23.coranto

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.Digest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NoticeRouteTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule val onboarded = OnboardedRule()
    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val button = "Claudeで話す"
    private val home = "Coranto"

    private fun has(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) = compose.waitUntil(30000) { has(text) }

    private fun send(
        scenario: ActivityScenario<MainActivity>,
        intent: Intent,
    ) {
        scenario.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent) }
    }

    private fun article(): Intent {
        onboarded.finishOnboarding()
        val row =
            Article(
                urlKey = "example.com",
                url = "https://example.com/",
                title = "通知の記事",
                body = "<p>記事の本文</p>",
                publishedAt = 1,
                fetchedAt = 1,
            )
        val id =
            runBlocking {
                withTimeout(10000) {
                    app.container.db
                        .articleDao()
                        .insert(row)
                }
            }
        return noticeIntent(app, Notice.Article(id, row.title, "出典"))
    }

    @Test fun tapOpensTargetAndDoesNotReplayAfterRecreation() {
        val target = article()
        ActivityScenario.launch<MainActivity>(target).use { scenario ->
            waitFor(button)
            waitFor("記事の本文")
            compose.onNodeWithContentDescription("戻る").performClick()
            waitFor(home)
            scenario.recreate()
            waitFor(home)
            assertFalse(has(button))
            send(scenario, target)
            waitFor(button)
            send(scenario, noticeIntent(app, Notice.Many(2)))
            waitFor(home)
            send(scenario, target)
            waitFor(button)
            send(scenario, noticeIntent(app, Notice.Digest("2026-12-25", "見出し", "本文")))
            waitFor(home)
        }
    }

    @Test fun missingOrMalformedArticleShowsHomeAndShareStaysSeparate() {
        val target = article()
        ActivityScenario.launch<MainActivity>(Intent(target).putExtra("article", "1")).use { scenario ->
            waitFor(home)
            assertFalse(has(button))
            send(scenario, target)
            waitFor(button)
            send(scenario, Intent(target).putExtra("article", Long.MAX_VALUE))
            waitFor(home)
            send(
                scenario,
                Intent(
                    target,
                ).setAction(
                    Intent.ACTION_SEND,
                ).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "https://example.com/a"),
            )
            waitFor("https://example.com/a")
            send(scenario, target)
            waitFor(button)
            assertFalse(has("https://example.com/a"))
        }
    }

    @Test fun nextUnreadFromColdAndRunningNotification() {
        val target = article()
        runBlocking {
            withTimeout(10000) {
                val dao = app.container.db.articleDao()
                for (index in 1..2) {
                    dao.insert(
                        Article(
                            urlKey = "other$index",
                            url = "test:$index",
                            title = "未読$index",
                            body = "<p>別の本文</p>",
                            publishedAt = index.toLong() + 1,
                            fetchedAt = index.toLong() + 1,
                        ),
                    )
                }
            }
        }
        ActivityScenario.launch<MainActivity>(target).use { scenario ->
            repeat(2) { turn ->
                if (turn > 0) send(scenario, target)
                waitFor("記事の本文")
                compose.onNodeWithText("次の記事へ").performClick()
                waitFor("別の本文")
                compose.onNodeWithContentDescription("戻る").performClick()
                waitFor(home)
            }
        }
    }

    @Test fun digestNoticeOpensThatDay() {
        onboarded.finishOnboarding()
        runBlocking {
            withTimeout(10000) {
                app.container.db
                    .digestDao()
                    .insert(Digest("2026-12-01", "見出し", "通知のまとめ本文", "[]", 1))
            }
        }
        val target = noticeIntent(app, Notice.Digest("2026-12-01", "見出し", "本文"))
        ActivityScenario.launch<MainActivity>(target).use { scenario ->
            waitFor("通知のまとめ本文")
            compose.onNodeWithContentDescription("戻る").performClick()
            waitFor(home)
            scenario.recreate()
            waitFor(home)
            assertFalse(has("通知のまとめ本文"))
            send(scenario, target)
            waitFor("通知のまとめ本文")
            send(scenario, noticeIntent(app, Notice.Digest("2026-11-30", "見出し", "本文")))
            waitFor(home)
            send(scenario, target)
            waitFor("通知のまとめ本文")
            send(scenario, Intent(target).putExtra("day", "きのう"))
            waitFor(home)
        }
    }

    @Test fun fromHistoryDoesNotReopen() {
        val history = article().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        ActivityScenario.launch<MainActivity>(history).use {
            waitFor(home)
            assertFalse(has(button))
        }
    }
}
