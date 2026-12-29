package io.github.caffelatte23.coranto.ui

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.TestMainScreen
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleSource
import io.github.caffelatte23.coranto.data.db.Source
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
import org.robolectric.shadows.ShadowDialog

private const val HOUR = 3_600_000L
private const val HINT = "長押しでメニュー"
private const val ONLY = "このソースの記事だけ見る"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class ArticleMenuTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = (RuntimeEnvironment.getApplication() as CorantoApplication).container
    private val articles = container.db.articleDao()
    private val vibrations = mutableListOf<HapticFeedbackType>()
    private val restoration by lazy { StateRestorationTester(compose) }

    private fun insert(
        title: String = "記事",
        readAt: Long? = null,
        savedAt: Long? = null,
        source: Long? = null,
    ) = runBlocking {
        val at = System.currentTimeMillis() - HOUR
        val id =
            articles.insert(
                Article(
                    urlKey = title,
                    url = "https://example.com/$title",
                    title = title,
                    publishedAt = at,
                    fetchedAt = at,
                    readAt = readAt,
                    savedAt = savedAt,
                ),
            )
        if (source != null) container.db.articleSourceDao().insert(ArticleSource(id, source, title))
        id
    }

    private fun source(title: String) =
        runBlocking { container.db.sourceDao().insert(Source(feedUrl = "https://example.com/$title", title = title)) }

    private fun stored(id: Long) = runBlocking { articles.cardsById(listOf(id)).single() }

    private fun hints() =
        runBlocking {
            container.settingStore.settings
                .first()
                .hintCount
        }

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun inMenu(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun menuOpen() = compose.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()

    private fun items() =
        compose
            .onAllNodes(hasClickAction() and hasAnyAncestor(isDialog()))
            .fetchSemanticsNodes()
            .mapNotNull {
                it.config
                    .getOrElseNullable(SemanticsProperties.Text) { null }
                    ?.single()
                    ?.text
            }

    private fun show() {
        val haptic =
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    vibrations += hapticFeedbackType
                }
            }
        restoration.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                CorantoTheme(ThemeName.Light) { TestMainScreen(container) }
            }
        }
    }

    private fun press(title: String = "記事") {
        waitFor { shown(title) }
        compose.onNodeWithText(title).performTouchInput { longClick() }
        waitFor { menuOpen() }
    }

    private fun choose(item: String) {
        inMenu(item).performClick()
        waitFor { !menuOpen() }
    }

    private fun sent(): Intent? = shadowOf(compose.activity).nextStartedActivity

    private fun leaveAndReturn() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

    @Test
    fun longPressOpensMenu() {
        insert()
        show()

        press()

        assertEquals(listOf(HapticFeedbackType.LongPress), vibrations)
        val window = checkNotNull(ShadowDialog.getLatestDialog().window)
        assertEquals(0.42f, window.attributes.dimAmount)
        assertEquals(null, sent())
        assertEquals(null, stored(1).readAt)
    }

    @Test
    fun sixItems() {
        insert(source = source("Zenn"))
        show()
        press()
        val fresh = listOf("あとで読む", "Claudeで話す", "共有", "ブラウザで開く", ONLY, "既読にする")
        assertEquals(fresh, items().filter { it in fresh })
    }

    @Test
    fun savedAndReadChangeTheWords() {
        insert(savedAt = 1, readAt = 1, source = source("Zenn"))
        show()
        press()
        inMenu("あとで読むから外す").assertExists()
        inMenu("未読に戻す").assertExists()
    }

    @Test
    fun eachItemRunsAndCloses() {
        val id = insert()
        show()

        press()
        choose("あとで読む")
        waitFor { stored(id).savedAt != null && shown("あとで読むに入れました") }

        press()
        choose("あとで読むから外す")
        waitFor { stored(id).savedAt == null }

        press()
        choose("Claudeで話す")
        assertEquals("com.anthropic.claude", sent()?.`package`)

        press()
        choose("共有")
        val chooser = checkNotNull(sent())
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val share = checkNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals("記事\nhttps://example.com/記事", share.getStringExtra(Intent.EXTRA_TEXT))

        press()
        choose("既読にする")
        waitFor { stored(id).readAt != null }

        press()
        choose("未読に戻す")
        waitFor { stored(id).readAt == null }

        press()
        choose("ブラウザで開く")
        val view = checkNotNull(sent())
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals("https://example.com/記事", view.dataString)
        waitFor { stored(id).readAt != null }
    }

    @Test
    fun onlySourceShowsHome() {
        val zenn = source("Zenn")
        insert(title = "ほかの記事", source = source("Qiita"))
        val id = insert(savedAt = 1, source = zenn)
        // 出典に出ない方のソースでは絞らない
        runBlocking { container.db.articleSourceDao().insert(ArticleSource(id, source("Later"), "later")) }
        show()
        compose.onNodeWithText("あとで読む").performClick()

        press()
        choose(ONLY)

        waitFor { shown("Zenn の記事だけ") && shown("記事") }
        compose.waitForIdle()
        assertEquals(true, shown("Zenn の記事だけ"))
        assertEquals(false, shown("ほかの記事"))
    }

    @Test
    fun noSourceHidesOnlySource() {
        insert(savedAt = 1)
        show()
        press()
        inMenu("共有").assertExists()
        inMenu(ONLY).assertDoesNotExist()
    }

    @Test
    fun sameItemsForTalkBack() {
        insert(source = source("Zenn"))
        insert(title = "保存した記事", savedAt = 1, readAt = 1, source = source("Qiita"))
        show()
        waitFor { shown("記事") }

        fun labels(title: String) =
            compose
                .onNodeWithText(title)
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .map { it.label }

        assertEquals(listOf("あとで読む", "Claudeで話す", "共有", "ブラウザで開く", ONLY, "既読にする"), labels("記事"))
        compose.onNodeWithText("あとで読む").performClick()
        compose.onNodeWithText("読んだ").performClick()
        waitFor { shown("保存した記事") }
        assertEquals(
            listOf("あとで読むから外す", "Claudeで話す", "共有", "ブラウザで開く", ONLY, "未読に戻す"),
            labels("保存した記事"),
        )
    }

    @Test
    fun holdingOverAnItemDoesNotPressIt() {
        val id = insert()
        show()
        waitFor { shown("記事") }

        compose.onNodeWithText("記事").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_000)
        waitFor { menuOpen() }
        // 同じ題名がメニューにも出るので、下の画面のほうを選ぶ
        compose.onAllNodesWithText("記事").onFirst().performTouchInput {
            moveBy(Offset(0f, 300.dp.toPx()))
            up()
        }
        compose.waitForIdle()

        assertEquals(true, menuOpen())
        assertEquals(null, sent())
        assertEquals(null, stored(id).savedAt)
        assertEquals(null, stored(id).readAt)
    }

    @Test
    fun swipeHeldDownDoesNotOpenMenu() {
        insert()
        show()
        waitFor { shown("記事") }

        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(10.dp.toPx(), 0f)) }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()

        assertEquals(false, menuOpen())
    }

    @Test
    fun menuClosesWhenTheArticleIsGone() {
        val id = insert(source = source("Zenn"))
        show()
        press()

        runBlocking {
            container.db.openHelper.writableDatabase
                .execSQL("DELETE FROM article WHERE id = $id")
        }
        container.db.invalidationTracker.refreshAsync()

        waitFor { !menuOpen() }
    }

    @Test
    fun menuSurvivesRecreation() {
        insert()
        show()
        press()

        restoration.emulateSavedInstanceStateRestore()

        waitFor { menuOpen() }
        inMenu("共有").assertExists()
    }

    @Test
    fun hintThreeTimes() {
        insert()
        show()
        waitFor { shown("記事") }
        for (time in 1..4) {
            compose.onNodeWithText("記事").performClick()
            leaveAndReturn()
            if (time <= 3) {
                waitFor { shown(HINT) && hints() == time }
                compose.mainClock.advanceTimeBy(4_000)
                waitFor { !shown(HINT) }
            } else {
                compose.mainClock.advanceTimeBy(1_000)
                compose.waitForIdle()
                assertEquals(false, shown(HINT))
            }
        }
        assertEquals(3, hints())
    }

    @Test
    fun swipeNoticeBeatsTheHint() {
        val id = insert()
        show()
        waitFor { shown("記事") }
        compose.onNodeWithText("記事").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(15.dp.toPx(), 0f)) }
            up()
        }
        waitFor { stored(id).savedAt != null && shown("あとで読むに入れました") }

        compose.onNodeWithText("記事").performClick()
        leaveAndReturn()

        assertEquals(false, shown(HINT))
        assertEquals(true, shown("あとで読むに入れました"))
        assertEquals(0, hints())
    }
}
