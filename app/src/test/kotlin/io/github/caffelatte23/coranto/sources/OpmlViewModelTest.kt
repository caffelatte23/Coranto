package io.github.caffelatte23.coranto.sources

import androidx.room.Room
import io.github.caffelatte23.coranto.TestViewModels
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedFinder
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.page.PageLoader
import io.github.caffelatte23.coranto.data.sync.SyncRunner
import io.github.caffelatte23.coranto.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.Collections

private const val OPML =
    """<opml version="2.0"><body><outline title="a" xmlUrl="https://example.com/a"/></body></opml>"""

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OpmlViewModelTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val requested = Collections.synchronizedList(mutableListOf<String>())
    private val http =
        OkHttpClient
            .Builder()
            .addInterceptor {
                requested += it.request().url.toString()
                Response
                    .Builder()
                    .request(it.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("x")
                    .body("".toResponseBody())
                    .build()
            }.build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val models = TestViewModels()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() = models.close(db, scope)

    private fun adding() =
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

    private fun settings() = models.track(SettingsViewModel(SettingStore(db.settingDao()), db.sourceDao(), scope) {})

    private suspend fun finish() =
        scope.coroutineContext.job.children
            .toList()
            .joinAll()

    private fun read(text: String) =
        runBlocking {
            val model = adding()
            model.importOpml { text.byteInputStream() }
            finish()
            model.notice.value
        }

    @Test
    fun importAddsAndFetches() {
        assertEquals(OpmlNotice.Imported(1), read(OPML))
        assertEquals(listOf("https://example.com/a"), requested)
    }

    @Test
    fun nothingNewDoesNotFetch() {
        runBlocking { db.sourceDao().insert(Source(feedUrl = "https://example.com/a", title = "前から")) }

        assertEquals(OpmlNotice.Imported(0), read(OPML))
        assertEquals(emptyList<String>(), requested)
    }

    @Test
    fun brokenFileChangesNothing() {
        assertEquals(OpmlNotice.ImportFailed, read(OPML.removeSuffix("</opml>")))
        assertEquals(emptyList<Source>(), runBlocking { db.sourceDao().list() })
    }

    @Test
    fun fileThatCannotBeOpenedIsReported() =
        runBlocking {
            val model = adding()

            model.importOpml { throw SecurityException() }
            finish()
            assertEquals(OpmlNotice.ImportFailed, model.notice.value)

            model.noticeShown()
            model.importOpml { null }
            finish()
            assertEquals(OpmlNotice.ImportFailed, model.notice.value)
        }

    private fun write(open: () -> OutputStream?) =
        runBlocking {
            val model = settings()
            model.exportOpml(open)
            finish()
            model.notice.value
        }

    @Test
    fun exportWritesEverySource() {
        runBlocking { db.sourceDao().insert(Source(feedUrl = "https://example.com/a", title = "記事")) }
        val output = ByteArrayOutputStream()

        assertEquals(OpmlNotice.Exported, write { output })
        assertTrue("https://example.com/a" in output.toString("UTF-8"))
    }

    @Test
    fun failedExportIsNotReportedAsSuccess() {
        val broken =
            object : ByteArrayOutputStream() {
                override fun close() = throw IOException()
            }

        assertEquals(OpmlNotice.ExportFailed, write { broken })
        assertEquals(OpmlNotice.ExportFailed, write { null })
    }
}
