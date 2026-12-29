package io.github.caffelatte23.coranto.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import io.github.caffelatte23.coranto.ArticleActions
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.page.PageLoader
import io.github.caffelatte23.coranto.saved.SavedScreen
import io.github.caffelatte23.coranto.saved.SavedState
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import io.github.caffelatte23.coranto.theme.colorsOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class SwipeFaceTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ComponentActivityRule()).around(compose)

    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val snack = SnackState()
    private val swipes =
        Swipes(
            ArticleActions(articles, PageLoader(okhttp3.OkHttpClient(), articles, { 0L }) { false }, scope) { 9L },
            snack,
        )

    @After
    fun close() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        db.close()
    }

    private fun insert(
        readAt: Long? = null,
        savedAt: Long? = null,
    ) = runBlocking {
        articles.insert(
            Article(
                urlKey = "1",
                url = "test:1",
                title = "記事",
                publishedAt = 0,
                fetchedAt = 0,
                readAt = readAt,
                savedAt = savedAt,
            ),
        )
    }

    private fun card(
        id: Long,
        readAt: Long? = null,
        savedAt: Long? = null,
        title: String = "記事",
    ) = ArticleCard(id, "test:$id", title, "", null, null, null, 0, 0, readAt, savedAt, null, 1)

    private fun marks(id: Long) = runBlocking { articles.byId(id).first()!!.let { it.readAt to it.savedAt } }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) =
        compose.setContent { CorantoTheme(ThemeName.Light) { content() } }

    /** DB の状態を映す面 */
    private fun showFace(id: Long) =
        show {
            val saved by androidx.compose.runtime.produceState(card(id), id) {
                articles.byId(id).collect { value = card(id, it?.readAt, it?.savedAt) }
            }
            androidx.compose.foundation.layout.Column {
                HomeSwipe(saved, swipes, Modifier.padding(horizontal = 40.dp).fillMaxWidth()) {
                    androidx.compose.foundation.text
                        .BasicText("面", it.testTag("face").fillMaxWidth().height(100.dp))
                }
                SnackHost(snack)
            }
        }

    private fun actionLabels() =
        compose
            .onNodeWithTag("face")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
            .map { it.label }

    private fun drag(
        x: Float,
        y: Float = 0f,
        from: Offset? = null,
    ) {
        compose.onNodeWithTag("face").performTouchInput {
            val start = from ?: center
            down(start)
            repeat(10) { moveBy(Offset(x.dp.toPx() / 10, y.dp.toPx() / 10)) }
            up()
        }
        compose.waitForIdle()
    }

    private fun waitFor(condition: () -> Boolean) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            condition()
        }

    @Test
    fun thresholdIsSmallerOf42PercentAnd110dp() {
        assertEquals(73.08f, swipeLimit(174.dp).value, 0.01f)
        assertEquals(110f, swipeLimit(358.dp).value, 0.01f)
    }

    @Test
    fun labels() {
        val id = insert()
        showFace(id)
        assertEquals(listOf("保存", "既読"), actionLabels())

        drag(150f)
        waitFor { actionLabels().first() == "保存を外す" }
        drag(-150f)
        waitFor { actionLabels() == listOf("保存を外す", "未読に戻す") }
    }

    @Test
    fun undoRestores() {
        val id = insert(readAt = 3)
        showFace(id)

        drag(150f)
        waitFor { marks(id) == (null to 9L) }
        waitFor { compose.onAllNodesWithText("元に戻す").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("元に戻す").performClick()

        waitFor { marks(id) == (3L to null) }
    }

    @Test
    fun shortOrVerticalOrEdgeDragDoesNothing() {
        val id = insert()
        showFace(id)

        drag(90f)
        drag(150f, y = 200f)
        // 画面の左端から 24dp の内側から始まる動きは、端末の戻る操作に任せる
        compose.onNodeWithTag("face").performTouchInput {
            down(Offset((-30).dp.toPx(), centerY))
            repeat(10) { moveBy(Offset(20.dp.toPx(), 0f)) }
            up()
        }
        compose.waitForIdle()

        assertNull(snack.message)
        assertEquals(null to null, marks(id))
    }

    @Test
    fun talkBackActions() {
        val id = insert()
        showFace(id)
        val actions =
            compose
                .onNodeWithTag("face")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]

        compose.runOnIdle { actions.last().action() }
        waitFor { marks(id) == (9L to null) }

        // 知らせは DB の更新のあとに出る
        waitFor { snack.message != null }
    }

    @Test
    fun faceWithoutActionsDoesNotMove() {
        show {
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                SwipeFace(null, null, Modifier.width(300.dp)) {
                    androidx.compose.foundation.text
                        .BasicText("面", it.testTag("face").fillMaxWidth().height(100.dp))
                }
            }
        }
        val before = compose.onNodeWithTag("face").getBoundsInRoot()

        compose.onNodeWithTag("face").performTouchInput {
            down(center)
            moveBy(Offset(100.dp.toPx(), 0f))
        }

        assertEquals(before, compose.onNodeWithTag("face").getBoundsInRoot())
        assertEquals(emptyList<String>(), actionLabels())
    }

    @Test
    fun groundIsFieldAndTurnsAccentPastTheLimit() {
        showFace(insert())
        val colors = colorsOf(ThemeName.Light)

        fun drawn() =
            compose.onRoot().captureToImage().toPixelMap().let { map ->

                buildSet { for (x in 0 until map.width) for (y in 0 until 200) add(map[x, y]) }
            }

        compose.onNodeWithTag("face").performTouchInput {
            down(center)
            // 1回目の動きは、横だと決めるのに使われる
            moveBy(Offset(30.dp.toPx(), 0f))
            moveBy(Offset(30.dp.toPx(), 0f))
        }
        compose.waitForIdle()
        assertTrue(colors.field in drawn())
        assertFalse(colors.accent in drawn())

        compose.onNodeWithTag("face").performTouchInput { moveBy(Offset(100.dp.toPx(), 0f)) }
        compose.waitForIdle()
        assertTrue(colors.field in drawn())
        assertTrue(colors.accent in drawn())
    }

    @Test
    fun savedListOffersReadAndRemove() {
        val id = insert(savedAt = 5)
        show {
            SavedScreen(
                SavedState(emptyList(), listOf(card(id, savedAt = 5)), emptyList()),
                {},
                swipes = swipes,
            )
        }
        val actions =
            compose
                .onNodeWithText("記事")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
        assertEquals(listOf("読んだ", "外す"), actions.map { it.label })

        compose.runOnIdle { actions.first().action() }
        waitFor { marks(id) == (9L to 5L) }
        compose.runOnIdle { actions.last().action() }
        waitFor { marks(id) == (9L to null) }
    }

    @Test
    fun faceRemovedMidDragDoesNotCrash() {
        var shown by androidx.compose.runtime.mutableStateOf(true)
        var ran = false
        val action = SwipeAction("保存") { ran = true }
        show {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp)
                    .height(100.dp)
                    .testTag("area"),
            ) {
                if (shown) {
                    SwipeFace(action, action) {
                        androidx.compose.foundation.text.BasicText(
                            "面",
                            it.testTag("face").fillMaxWidth().height(100.dp),
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("face").performTouchInput {
            down(center)
            moveBy(Offset(150.dp.toPx(), 0f))
        }

        compose.runOnIdle { shown = false }
        compose.onNodeWithTag("area").performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(false, ran)
    }
}
