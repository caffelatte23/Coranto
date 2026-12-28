package io.github.caffelatte23.coranto

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.CorantoDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ArticleActionsTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val articles = db.articleDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val actions = ArticleActions(articles, scope) { NOW }

    @After
    fun close() {
        scope.cancel()
        db.close()
    }

    private suspend fun add(
        readAt: Long? = null,
        savedAt: Long? = null,
    ) = articles.insert(
        Article(
            urlKey = "1",
            url = "https://example.com/1",
            title = "記事",
            publishedAt = 0,
            fetchedAt = 0,
            readAt = readAt,
            savedAt = savedAt,
        ),
    )

    private suspend fun marks(id: Long) = articles.byId(id).first()!!.let { it.readAt to it.savedAt }

    @Test
    fun undoRestoresExactTimes() =
        runBlocking {
            val id = add(readAt = 11, savedAt = 22)

            val undo = actions.remove(id)
            assertEquals(11L to null, marks(id))
            undo.run()

            assertEquals(11L to 22L, marks(id))
        }

    @Test
    fun savingReadArticleMakesItTodoAgain() =
        runBlocking {
            val id = add(readAt = 11, savedAt = 22)

            val undo = actions.save(id, true)
            assertNull(marks(id).first)
            undo.run()

            assertEquals(11L to 22L, marks(id))
        }

    @Test
    fun readAndFinish() =
        runBlocking {
            val id = add(savedAt = 22)

            actions.finish(id)
            assertEquals(NOW to 22L, marks(id))
            actions.read(id, false)
            assertNull(marks(id).first)
            actions.read(id, true)

            assertNotNull(marks(id).first)
        }
}

private const val NOW = 1_000L
