package io.github.caffelatte23.coranto.sources

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.room.Room
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedFinder
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.page.PageLoader
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.theme.ThemeName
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
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val FEED =
    """<?xml version="1.0"?><rss version="2.0"><channel><title>フィード</title>
    <item><guid>1</guid><title>記事</title><link>https://example.com/a</link></item></channel></rss>"""

private const val PAGE =
    """<html><head><link rel="alternate" type="application/rss+xml" title="RSS" href="/rss">
    <link rel="alternate" type="application/atom+xml" title="Atom" href="/atom"></head></html>"""

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AddSourceTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val release = CountDownLatch(1)

    // /slow は許すまで返さない
    private val http =
        OkHttpClient
            .Builder()
            .addInterceptor {
                val path = it.request().url.encodedPath
                if (path == "/slow") release.await(30, TimeUnit.SECONDS)
                val body =
                    when (path) {
                        "/feed", "/slow" -> FEED
                        "/page" -> PAGE
                        else -> ""
                    }
                Response
                    .Builder()
                    .request(it.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (body.isEmpty()) 404 else 200)
                    .message("x")
                    .body(body.toResponseBody())
                    .build()
            }.build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() {
        release.countDown()
        models.close(db, scope)
    }

    private val models = TestViewModels()

    private fun model() =
        models.track(
            AddSourceViewModel(
                db.sourceDao(),
                FeedFinder(FeedClient(http), FeedParser()),
                SyncRunner(
                    db,
                    FeedClient(
                        http,
                    ),
                    FeedParser(),
                    System::currentTimeMillis,
                    PageLoader(
                        http,
                        db.articleDao(),
                        System::currentTimeMillis,
                    ) {
                        false
                    },
                ),
                scope,
            ),
        )

    private suspend fun AddSourceViewModel.await(condition: (Search) -> Boolean) =
        withTimeout(30_000) { search.first(condition) }

    private suspend fun sources() = db.sourceDao().list()

    @Test
    fun singleFeedIsAddedAndFetched() =
        runBlocking {
            val model = model()

            model.find("https://example.com/feed")

            assertEquals(Search.Added("フィード"), model.await { it is Search.Added })
            withTimeout(30_000) { db.sourceDao().all().first { it.singleOrNull()?.fetchedAt != null } }
            assertEquals("https://example.com/feed", sources().single().feedUrl)
        }

    @Test
    fun severalFeedsWaitForAChoiceAndAreAddedOnce() =
        runBlocking {
            val model = model()

            model.find("https://example.com/page")
            val choose = model.await { it is Search.Choose } as Search.Choose
            assertEquals(listOf("RSS", "Atom"), choose.feeds.map { it.title })
            assertEquals(emptyList<Source>(), sources())
            val first = choose.feeds.first()
            model.add(first.url, first.title, null)
            model.add(first.url, first.title, null)

            val urls = withTimeout(30_000) { model.registered.first { it.urls.isNotEmpty() } }.urls

            assertEquals(setOf("https://example.com/rss"), urls)
            assertEquals(1, sources().size)
        }

    @Test
    fun alreadyRegisteredIsMarkedNotAddedAgain() =
        runBlocking {
            db.sourceDao().insert(Source(feedUrl = "https://example.com/feed", title = "前から"))
            val model = model()

            model.find("https://example.com/feed")

            assertEquals(1, (model.await { it is Search.Choose } as Search.Choose).feeds.size)
            assertEquals("前から", sources().single().title)
        }

    @Test
    fun resultOfAnOldInputIsNotShown() =
        runBlocking {
            val model = model()
            model.find("https://example.com/slow")
            assertEquals(Search.Searching, model.search.value)

            model.edited()
            release.countDown()
            model.find("https://example.com/none")

            model.await { it == Search.NotFound }
            assertEquals(emptyList<Source>(), sources())
        }

    @Test
    fun textThatIsNotAnAddressIsRejected() =
        runBlocking {
            val model = model()

            model.find("abc")

            assertEquals(Search.Invalid, model.search.value)
        }

    private fun send(text: CharSequence?) =
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    @Test
    fun sharedTextGivesTheFirstWebAddress() {
        assertEquals("https://example.com/a", sharedInput(send("題名 https://example.com/a")))
        assertEquals("", sharedInput(send("URLなし")))
        assertEquals("", sharedInput(send("ftp://example.com/a")))
        assertEquals("", sharedInput(send("https://example.com/" + "a".repeat(3000))))
        assertEquals("", sharedInput(send(null)))
        assertNull(sharedInput(Intent(Intent.ACTION_MAIN)))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "h1200dp")
class AddSourceScreenTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun touchTargets() {
        val url = "https://example.com/"
        val calls = mutableListOf<String>()
        compose.setContent {
            CorantoTheme(ThemeName.Light) {
                AddSourceScreen(
                    url,
                    Search.Idle,
                    Registered(),
                    AddActions(
                        onBack = {},
                        onEdit = {},
                        onFind = { calls += it },
                        onAdd = { _, title, _ -> calls += title },
                        onImport = { calls += "opml" },
                    ),
                )
            }
        }
        compose.onNodeWithText("探す").assertHeightIsAtLeast(48.dp).performClick()
        compose
            .onNodeWithContentDescription(
                "GitHub ブログを追加",
            ).assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithText("OPMLを読み込む").performClick()
        assertEquals(listOf(url, "GitHub ブログ", "opml"), calls)
    }
}
