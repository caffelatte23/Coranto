package io.github.caffelatte23.coranto

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.Digest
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
import java.time.LocalDate

/** TalkBack が使う情報（セマンティクス）だけで、座標を使わずに操作する */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class A11yTest {
    @get:Rule val compose = createEmptyComposeRule()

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
        app.container.settingStore.update { it.copy(aiOn = true) }
        val now = System.currentTimeMillis()
        for (i in 1..4) {
            app.container.db.articleDao().insert(
                Article(
                    urlKey = "$i",
                    url = "https://example.com/$i",
                    title = "記事$i",
                    body = "<p>本文$i</p>",
                    publishedAt = now - i,
                    fetchedAt = now - i,
                ),
            )
        }
        val items = """[{"id":1,"title":"記事1","url":"https://example.com/1","why":"選んだ理由"}]"""
        app.container.db
            .digestDao()
            .insert(Digest("${LocalDate.now()}", "まとめの題", "まとめの前書き", items, now))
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
        // 引いて更新は、操作メニューからもできる
        assertEquals(true, actions("Coranto").contains("新しい紙面を刷る"))
        click("記事1")
        waitFor("本文1")
        audit("記事")
        click("あとで読む")
        waitFor("あとで読むに保存しました")
        audit("通知の帯")
        click("次の記事へ")
        waitFor("本文2")
        click("戻る")
        waitFor("Coranto")
        choose("記事3", "既読")
        compose.waitUntil(30_000) { texts("記事3").any { "既読" in it } }
        // 見出し、出典、時刻、既読の順に1つで読まれる
        val (title, meta) = texts("記事3")
        assertEquals("記事3", title)
        assertEquals(true, Regex("^.+　.+　既読$").matches(meta))
        click("新着")
        waitFor("記事4")
        audit("新着")
        click("トップ")
        click("まとめの題")
        waitFor("まとめの前書き")
        audit("まとめ")
        click("戻る")
    }

    private fun readLater() {
        click("あとで読む")
        waitFor("読んだ")
        audit("あとで読む")
        // 次の記事へ進んで読み終えた記事は「読んだ」にある。操作メニューから外せる
        click("読んだ")
        waitFor("記事1")
        audit("読んだ")
        choose("記事1", "外す")
        waitFor("まだ読み終えた記事はありません")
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
        click("設定")
        waitFor("テーマ")
        audit("設定")
        click("APIキー")
        waitFor("キャンセル")
        audit("APIキー")
        click("キャンセル")
        click("興味のメモ")
        waitFor("キャンセル")
        audit("興味のメモ")
        click("キャンセル")
        click("テーマ")
        waitFor("くっきり")
        audit("テーマ")
    }
}
