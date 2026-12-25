package io.github.caffelatte23.coranto.reader

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.MainScreen
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.Digest
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

private const val HOUR = 3_600_000L
private const val SLOW = 200L
private const val FACE = "戻る操作と、CIの時短"
private const val LEAD = "きのうの新着から選びました。"
private const val WHY = "先に読んでおきたい記事です。"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class DigestPageTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val container = app.container

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun titled(title: String) = compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()

    private fun described(text: String) =
        compose.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty()

    private fun card(id: Long) =
        runBlocking {
            container.db
                .articleDao()
                .byId(id)
                .first()
        }

    /** 記事は新しい順に 記事一・記事二・記事三。まとめは [pick] の記事を1件選んでいる */
    private fun open(pick: Long = 2) {
        runBlocking {
            container.settingStore.update { it.copy(aiOn = true) }
            val now = System.currentTimeMillis() - HOUR
            listOf("記事一", "記事二", "記事三").forEachIndexed { i, title ->
                container.db.articleDao().insert(
                    Article(
                        urlKey = "$i",
                        url = "https://example.com/$i",
                        title = title,
                        publishedAt = now - i,
                        fetchedAt = now - i,
                    ),
                )
            }
            val items = """[{"id":$pick,"title":"選んだ記事","url":"https://example.com/pick","why":"$WHY"}]"""
            container.db.digestDao().insert(Digest("${LocalDate.now()}", FACE, LEAD, items, now))
        }
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }
        waitFor { titled(FACE) }
        compose.onNodeWithText(FACE).performClick()
        waitFor { titled(LEAD) && titled(WHY) }
    }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun swipe(
        from: Float,
        x: Float,
    ) = compose.onRoot().performTouchInput {
        down(Offset(width * from, height / 2f))
        repeat(10) { moveBy(Offset(width * x / 10, 0f), SLOW) }
        up()
    }

    @Test
    fun pickOpensArticleAndBackReturnsToDigest() {
        open()

        compose.onNodeWithText("記事二").performClick()
        waitFor { titled("次の記事へ") && titled("元のサイト") }
        back()

        waitFor { titled(LEAD) }
        back()
        waitFor { !described("戻る") && titled("記事一") }
    }

    @Test
    fun draggingThePickedArticleReturnsToDigest() {
        open()
        compose.onNodeWithText("記事二").performClick()
        waitFor { titled("元のサイト") }

        swipe(0.25f, 0.5f)

        waitFor { titled(LEAD) && !titled("元のサイト") }
    }

    private fun darkIcons() =
        compose.runOnUiThread {
            val window = compose.activity.window
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
        }

    @Test
    fun statusBarIconsAreLightOnlyWhileTheDigestIsInFront() {
        compose.runOnUiThread {
            val window = compose.activity.window
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        }
        open()
        waitFor { !darkIcons() }

        compose.onNodeWithText("記事二").performClick()
        waitFor { titled("元のサイト") && darkIcons() }
        back()
        waitFor { !titled("元のサイト") && !darkIcons() }
        back()
        waitFor { !titled(LEAD) && darkIcons() }

        compose.onNodeWithText(FACE).performClick()
        waitFor { titled(LEAD) && !darkIcons() }
        compose.onNodeWithText("次の記事へ").performClick()
        waitFor { titled("元のサイト") && !titled(LEAD) && darkIcons() }
    }

    @Test
    fun backButtonReturnsToThePage() {
        open()

        compose.onNodeWithContentDescription("戻る").performClick()

        waitFor { !titled(LEAD) && !described("戻る") }
        compose.onNodeWithText(FACE).performClick()
        waitFor { titled(LEAD) }
    }

    @Test
    fun deletedPickOpensSite() {
        open(pick = 99)

        compose.onNodeWithText("選んだ記事").performClick()
        compose.waitForIdle()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://example.com/pick", intent.dataString)
    }

    @Test
    fun digestHasNoReadOrSave() {
        open()

        assertEquals(false, described("あとで読む"))
        back()
        waitFor { !titled(LEAD) }
        compose.onNodeWithText(FACE).performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(40.dp.toPx(), 0f), SLOW) }
            up()
        }
        compose.waitForIdle()

        assertEquals(false, titled("あとで読むに保存しました"))
        assertEquals(listOf(null, null, null), (1L..3L).map { card(it)?.savedAt })
    }

    @Test
    fun nextButtonOpensTheFirstUnreadOfThePage() {
        open()

        compose.onNodeWithText("次の記事へ").performClick()

        waitFor { titled("元のサイト") && titled("記事一") && !titled(LEAD) }
        back()
        waitFor { !described("戻る") }
    }

    @Test
    fun removedDigestClosesThePage() {
        open()

        runBlocking { container.db.digestDao().deleteBefore("${LocalDate.now().plusDays(1)}") }

        waitFor { !titled(LEAD) && !described("戻る") && titled("記事一") }
    }
}
