package io.github.caffelatte23.coranto.data.sync

import android.app.Application
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import io.github.caffelatte23.coranto.data.feed.FeedClient
import io.github.caffelatte23.coranto.data.feed.FeedParser
import io.github.caffelatte23.coranto.data.page.PageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(application = SyncWorkerTest.Host::class)
class SyncWorkerTest {
    class Host :
        Application(),
        SyncHost {
        override lateinit var syncRunner: SyncRunner
        var completions = 0
        var notified = emptyList<Long>()

        override suspend fun onSynced(result: SyncResult) {
            completions++
            notified = result.notifyIds
        }
    }

    private val host = RuntimeEnvironment.getApplication() as Host

    @Test fun noticeComesBeforePages() =
        runBlocking {
            val db = Room.inMemoryDatabaseBuilder(host, CorantoDb::class.java).build()
            val server = MockWebServer().apply { start() }
            try {
                val http = OkHttpClient()
                val articles = db.articleDao()
                val pages = PageLoader(http, articles, System::currentTimeMillis) { true }
                host.syncRunner = SyncRunner(db, FeedClient(http), FeedParser(), System::currentTimeMillis, pages)
                val feed = server.url("/feed").toString()
                db.sourceDao().insert(Source(feedUrl = feed, title = "A", notify = true, fetchedAt = 1))
                val url = server.url("/page")
                val json = """{"title":"A","items":[{"url":"$url","title":"New"}]}"""
                server.enqueue(MockResponse.Builder().body(json).build())
                server.enqueue(MockResponse.Builder().headersDelay(5, TimeUnit.SECONDS).build())
                val worker = TestListenableWorkerBuilder<SyncWorker>(host).build()
                val job = launch(Dispatchers.Default) { worker.doWork() }
                try {
                    assertEquals("/feed", server.takeRequest(10, TimeUnit.SECONDS)?.url?.encodedPath)
                    assertEquals("/page", server.takeRequest(10, TimeUnit.SECONDS)?.url?.encodedPath)
                    assertEquals(1, host.completions)
                } finally {
                    job.cancelAndJoin()
                }
                assertEquals(1, host.completions)
                assertNull(articles.byId(host.notified.single()).first()!!.pageCheckedAt)
            } finally {
                server.close()
                db.close()
            }
        }

    @Test fun workerSucceedsEvenIfAllSourcesFail() =
        runBlocking {
            val db = Room.inMemoryDatabaseBuilder(host, CorantoDb::class.java).build()
            try {
                val http = OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build()
                host.syncRunner =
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
                    )
                val sources = db.sourceDao()
                sources.insert(Source(feedUrl = "https://example.com/a", title = "A"))
                sources.insert(Source(feedUrl = "https://example.com/b", title = "B"))
                host.syncRunner.run()
                assertEquals(0, host.completions)
                val worker = TestListenableWorkerBuilder<SyncWorker>(host).build()
                assertEquals(ListenableWorker.Result.success(), worker.doWork())
                assertEquals(1, host.completions)
                assertEquals(listOf("network", "network"), sources.list().map { it.error })
            } finally {
                db.close()
            }
        }

    @Test fun rescheduleKeepsOneWork() {
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(host, config)
        try {
            val manager = WorkManager.getInstance(host)
            scheduleSync(host, 60, false)
            val first = manager.getWorkInfosForUniqueWork("sync").get().single()
            assertEquals(NetworkType.CONNECTED, first.constraints.requiredNetworkType)
            scheduleSync(host, 180, true)
            val updated = manager.getWorkInfosForUniqueWork("sync").get().single()
            assertEquals(first.id, updated.id)
            assertEquals(TimeUnit.MINUTES.toMillis(180), updated.periodicityInfo?.repeatIntervalMillis)
            assertEquals(NetworkType.UNMETERED, updated.constraints.requiredNetworkType)
        } finally {
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }
}
