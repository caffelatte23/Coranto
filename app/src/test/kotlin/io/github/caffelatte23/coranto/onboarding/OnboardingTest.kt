package io.github.caffelatte23.coranto.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.CorantoApplication
import io.github.caffelatte23.coranto.FirstFetch
import io.github.caffelatte23.coranto.MainActivity
import io.github.caffelatte23.coranto.MainScreen
import io.github.caffelatte23.coranto.OnboardedRule
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.feed.BaseFeeds
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.feed.feedsFor
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import io.github.caffelatte23.coranto.ensureSync
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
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
import java.io.IOException

private val defaults = setOf(Topic.Android, Topic.Web, Topic.Ai)

private fun urls(topics: Iterable<Topic>) = (BaseFeeds + topics.flatMap(::feedsFor)).map { it.url }.toSet()

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OnboardingViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val store = SettingStore(db.settingDao())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val models = TestViewModels()
    private val begun = CompletableDeferred<Settings>()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() = models.close(db, scope)

    private fun model(begin: suspend (Settings) -> Unit = { begun.complete(it) }) =
        models.track(OnboardingViewModel(db.sourceDao(), store, scope, begin = begin))

    private fun <T> await(value: CompletableDeferred<T>) = runBlocking { withTimeout(30_000) { value.await() } }

    private fun sources() = runBlocking { db.sourceDao().list() }

    private fun settings() = runBlocking { store.settings.first() }

    @Test
    fun defaultTopics() = assertEquals(defaults, model().topics.value)

    @Test
    fun startAddsSourcesAndMarksOnboarded() {
        model().start()

        assertEquals(defaults.toList(), await(begun).topics)
        assertEquals(urls(defaults), sources().map { it.feedUrl }.toSet())
        assertEquals(true, settings().onboarded)
        assertEquals(
            Topic.Android.name,
            sources().first { it.feedUrl == feedsFor(Topic.Android).first().url }.topic,
        )
    }

    @Test
    fun startTwiceDoesNotDuplicate() {
        runBlocking { db.sourceDao().insert(Source(feedUrl = BaseFeeds.first().url, title = "先にある")) }
        val model = model()

        model.start()
        model.start()
        await(begun)

        assertEquals(urls(defaults).size, sources().size)
    }

    @Test
    fun opmlFinishesOnboarding() {
        val opml = """<opml version="2.0"><body><outline text="手元" xmlUrl="https://example.com/f"/></body></opml>"""

        model().importOpml { opml.byteInputStream() }
        await(begun)

        assertEquals(listOf("https://example.com/f"), sources().map { it.feedUrl })
        assertEquals(true, settings().onboarded)
    }

    @Test
    fun startOfflineStillOpensHome() {
        val http = OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build()
        val sync = SyncRunner(db, FeedClient(http), FeedParser(), System::currentTimeMillis)
        val fetched = CompletableDeferred<Unit>()
        val model =
            model {
                sync.run(onFetched = { fetched.complete(Unit) })
            }

        model.start()
        await(fetched)

        assertEquals(true, settings().onboarded)
        assertEquals(setOf("network"), sources().map { it.error }.toSet())
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-420dpi")
class OnboardingScreenTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = 2)
    val onboarded = OnboardedRule()

    private val app = RuntimeEnvironment.getApplication() as CorantoApplication
    private val container = app.container

    private fun has(text: String) =
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) =
        compose.waitUntil(30_000) {
            compose.waitForIdle()
            has(text)
        }

    private fun add(key: Int) =
        runBlocking {
            container.db.articleDao().insert(
                Article(
                    urlKey = "$key",
                    url = "https://example.com/$key",
                    title = "記事$key",
                    publishedAt = key.toLong(),
                    fetchedAt = key.toLong(),
                ),
            )
        }

    private fun main() =
        compose.setContent {
            CorantoTheme(ThemeName.Std) { MainScreen(container, onAddSource = {}, onSettings = {}) }
        }

    @Test
    fun sourceListFollowsTopics() {
        compose.setContent {
            CorantoTheme(ThemeName.Std) { OnboardingRoute(container) }
        }
        compose.onNodeWithText("Android").assertIsOn()
        compose.onNodeWithText("iOS").assertIsOff()

        compose.onNodeWithText("iOS").performClick()
        compose.onNodeWithText("Android").performClick()

        compose.onNode(hasText("Swift.org ブログ", substring = true)).performScrollTo()
        assertEquals(false, has("Kotlin Blog"))
        compose.onNodeWithText("Android").assertIsOff()
        compose.onNodeWithText("iOS").assertIsOn()
    }

    @Test
    fun emptyMessageWaitsForTheFirstFetch() {
        container.firstFetch.value = FirstFetch.Running
        main()
        waitFor("刷っています")
        assertEquals(false, has("まだ記事がありません"))

        container.firstFetch.value = FirstFetch.Finished
        waitFor("まだ記事がありません")
        assertEquals(false, has("刷っています"))
    }

    @Test
    fun firstPageIsRebuiltOnceAfterTheFirstFetch() {
        add(1)
        main()
        waitFor("記事1")
        add(2)
        compose.waitForIdle()
        assertEquals(false, has("記事2"))

        container.firstFetch.value = FirstFetch.Finished

        waitFor("記事2")
        assertEquals(FirstFetch.Idle, container.firstFetch.value)
    }

    @Test
    fun rebuildWaitsWhileAnArticleIsOpen() {
        add(1)
        main()
        waitFor("記事1")
        compose.onNodeWithText("記事1").performClick()
        compose.waitForIdle()

        container.firstFetch.value = FirstFetch.Finished
        compose.waitForIdle()

        assertEquals(FirstFetch.Finished, container.firstFetch.value)
    }

    @Test
    fun hintIsShownOnceWithTheFirstPage() {
        container.showHint.value = true
        add(1)
        main()

        waitFor("記事は左右に動かせます")

        compose.waitUntil(30_000) {
            compose.waitForIdle()
            !container.showHint.value
        }
    }

    @Test
    fun onboardedUserStartsOnHome() {
        onboarded.finishOnboarding()

        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("まだ記事がありません")
            assertEquals(false, has("はじめる"))
        }
    }

    @Test
    fun newUserStartsOnOnboarding() {
        ActivityScenario.launch(MainActivity::class.java).use { waitFor("はじめる") }
    }

    @Test
    fun startupSchedulesOnlyAfterOnboardingAndKeepsTheSchedule() {
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, config)
        try {
            val manager = WorkManager.getInstance(app)

            fun works() = manager.getWorkInfosForUniqueWork("sync").get()

            ensureSync(app, Settings())
            assertEquals(0, works().size)

            ensureSync(app, Settings(onboarded = true, intervalMin = 60))
            ensureSync(app, Settings(onboarded = true, intervalMin = 180))

            assertEquals(3_600_000L, works().single().periodicityInfo?.repeatIntervalMillis)
        } finally {
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }
}
