package io.github.caffelatte23.coranto

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DebugSeedTest {
    @Test fun addsFeedsOnlyToEmptyDatabase() =
        runBlocking {
            val app = RuntimeEnvironment.getApplication()
            assertEquals(CorantoApplication::class.java, app.javaClass)
            val db = Room.inMemoryDatabaseBuilder(app, CorantoDb::class.java).build()
            try {
                val sources = db.sourceDao()
                assertTrue(seedIfEmpty(db))
                val feeds = sources.list()
                val topics = listOf(null, null, null, "Android", "Android", "Infra")
                assertEquals(topics, feeds.map { it.topic })
                sources.delete(feeds.first().id)
                assertFalse(seedIfEmpty(db))
                assertEquals(feeds.drop(1), sources.list())
            } finally {
                db.close()
            }
        }
}
