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
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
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

        override suspend fun onSynced(result: SyncResult) {
            completions++
        }
    }

    private val host = RuntimeEnvironment.getApplication() as Host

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
