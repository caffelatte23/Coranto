package io.github.caffelatte23.coranto

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.test.core.app.ActivityScenario
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.caffelatte23.coranto.data.db.Article
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** TalkBack が使う情報（セマンティクス）だけで、座標を使わずに操作する */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
open class A11yTest {
    @get:Rule val compose = createEmptyComposeRule()

    /** アプリの「文字の大きさ」 */
    protected open val textSize = 1f

    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val problems = sortedSetOf<String>()
    private val proxy = mapOf("https.proxyHost" to "127.0.0.1", "https.proxyPort" to "1")

    @Before
    fun offline() {
        // はじめにの直後の取得を、外へ出さずに失敗させる
        proxy.forEach(System::setProperty)
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, config)
        runBlocking { seed() }
    }

    @After
    fun online() {
        proxy.keys.forEach(System::clearProperty)
        WorkManagerTestInitHelper.closeWorkDatabase()
    }

    private suspend fun seed() {
        app.container.settingStore.update { it.copy(textSize = textSize) }
        val now = System.currentTimeMillis()
        for (i in 1..4) {
            app.container.db.articleDao().insert(
                Article(
                    urlKey = "$i",
                    url = "https://example.com/$i",
                    title = "記事$i",
                    publishedAt = now - i,
                    fetchedAt = now - i,
                ),
            )
        }
    }

    private fun named(name: String) = hasText(name) or hasContentDescription(name)

    private fun has(name: String) = compose.onAllNodes(named(name)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(name: String) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            has(name)
        }

    private fun click(name: String) {
        val target = named(name) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)
        compose.waitUntil(30_000) { compose.onAllNodes(target).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(target).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun actions(name: String) =
        compose
            .onAllNodes(hasText(name))
            .fetchSemanticsNodes()
            .first()
            .config[SemanticsActions.CustomActions]
            .map { it.label }

    /** 背の低い画面では、下の行は組まれていない */
    private fun scrollTo(name: String) {
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(name))
        compose.waitForIdle()
    }

    /** TalkBack の操作メニューから選ぶ */
    private fun choose(
        name: String,
        action: String,
    ) {
        val node = compose.onAllNodes(hasText(name)).fetchSemanticsNodes().first()
        val found = node.config[SemanticsActions.CustomActions].first { it.label == action }
        compose.runOnUiThread { found.action() }
    }

    private fun texts(name: String) =
        compose
            .onAllNodes(hasText(name))
            .fetchSemanticsNodes()
            .first()
            .config[SemanticsProperties.Text]
            .map { it.text }

    /** 押せるものには名前と役割があり、48dp 以上ある */
    private fun audit(screen: String) {
        compose.waitForIdle()
        val clickable = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)
        compose.onAllNodes(clickable).fetchSemanticsNodes().forEach { check(screen, it) }
        checkText(screen)
    }

    // hasVisualOverflow は、中身に合わせた幅の文でも true になるので、行の実寸で見る
    private fun cut(layout: TextLayoutResult): Boolean {
        if (layout.layoutInput.overflow == TextOverflow.Ellipsis) return false
        val lines = 0 until layout.lineCount
        return layout.didOverflowHeight ||
            layout.multiParagraph.didExceedMaxLines ||
            lines.any { layout.getLineRight(it) - layout.getLineLeft(it) > layout.size.width + 1 }
    }

    /** 省略記号で切ると決めた題名のほかは、文字が欠けない */
    private fun checkText(screen: String) {
        val text = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        compose.onAllNodes(text, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
            layouts.filter(::cut).forEach { problems += "$screen「${it.layoutInput.text}」が切れる" }
        }
    }

    private fun check(
        screen: String,
        node: SemanticsNode,
    ) {
        val config = node.config
        val text = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
        val name = text ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        val least = 48 * app.resources.displayMetrics.density - 1
        val at = "$screen「${name.orEmpty()}」"
        if (name.isNullOrBlank()) problems += "$at 名前がない ${node.boundsInRoot}"
        val field = config.getOrNull(SemanticsActions.SetText) != null
        if (!field && config.getOrNull(SemanticsProperties.Role) == null) problems += "$at 役割がない"
        val (width, height) = node.size
        if (width < least || height < least) problems += "$at 小さい ${width}x$height"
    }

    @Test
    fun onboardingToSettingsWithSemanticsOnly() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("はじめる")
            audit("はじめに")
            click("はじめる")
            readOnPaper()
            readLater()
            sources()
            settings()
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun readOnPaper() {
        waitFor("記事1")
        audit("ホーム")
        search()
        longPress()
        // 引いて更新は、操作メニューからもできる
        assertEquals(true, actions("Coranto").contains("新しい記事を取りに行く"))
        click("記事1")
        compose.waitUntil(30_000) { texts("記事1").any { "既読" in it } }
        scrollTo("記事2")
        choose("記事2", "あとで読む")
        waitFor("あとで読むに入れました")
        audit("通知の帯")
        scrollTo("記事3")
        choose("記事3", "既読にする")
        compose.waitUntil(30_000) { texts("記事3").any { "既読" in it } }
        // 見出し、出典、時刻、既読の順に1つで読まれる
        val (title, meta) = texts("記事3")
        assertEquals("記事3", title)
        assertEquals(true, Regex("^.+・.+・既読$").matches(meta))
        click("Android")
        waitFor("この分野の記事はまだありません。")
        audit("分野")
        click("すべて")
    }

    private fun search() {
        click("届いた記事を探す")
        waitFor("言葉を含む記事を新しい順に出します。")
        audit("探す")
        type("記事1")
        waitFor("「記事1」を含む記事 1件（新しい順）")
        audit("探した結果")
        type("zzz")
        waitFor("「zzz」を含む記事はありません")
        audit("探して0件")
        click("戻る")
        waitFor("記事1")
    }

    private fun type(words: String) {
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement(words)
        field.performImeAction()
    }

    private fun longPress() {
        val row = hasText("記事1") and SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
        compose.onNode(row).performSemanticsAction(SemanticsActions.OnLongClick)
        waitFor("共有")
        audit("長押しのメニュー")
        click("閉じる")
    }

    private fun readLater() {
        click("あとで読む")
        waitFor("読んだ")
        waitFor("記事2")
        audit("あとで読む")
        // 開いた記事は「読んだ」に移る。操作メニューから外せる
        click("記事2")
        waitFor("ホームで記事を右へ動かすか、長押しのメニューから保存できます。")
        click("読んだ")
        waitFor("記事2")
        audit("読んだ")
        choose("記事2", "あとで読むから外す")
        waitFor("読んだ記事はまだありません。")
    }

    private fun sources() {
        click("ソース")
        waitFor("ソースを追加")
        audit("ソース")
        click("Zenn トレンド")
        waitFor("このソースを外す")
        audit("ソースのシート")
        click("閉じる")
        click("ソースを追加")
        waitFor("おすすめ")
        audit("追加")
        click("戻る")
    }

    private fun settings() {
        click("ホーム")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        click("設定")
        waitFor("テーマ")
        audit("設定")
        click("テーマ")
        waitFor("ライト")
        audit("テーマ")
    }
}
