package io.github.caffelatte23.coranto.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DaosTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val sources = db.sourceDao()
    private val articles = db.articleDao()
    private val links = db.articleSourceDao()

    @After
    fun close() = db.close()

    private suspend fun source(name: String) = sources.insert(Source(feedUrl = "https://$name/feed", title = name))

    private suspend fun article(
        key: String,
        publishedAt: Long = 100,
        fetchedAt: Long = publishedAt,
        topic: String? = null,
        minutes: Int? = null,
        readAt: Long? = null,
        savedAt: Long? = null,
        image: String? = null,
    ) = articles.insert(
        Article(
            urlKey = key,
            url = "https://$key",
            title = key,
            topic = topic,
            minutes = minutes,
            publishedAt = publishedAt,
            fetchedAt = fetchedAt,
            readAt = readAt,
            savedAt = savedAt,
            imageUrl = image,
        ),
    )

    private suspend fun link(
        articleId: Long,
        sourceId: Long,
    ) = links.insert(ArticleSource(articleId, sourceId, "entry-$articleId"))

    private suspend fun titles() = articles.cards(null, null, 100).first().map { it.title }

    @Test
    fun cardsAreNewestFirst() =
        runBlocking {
            article("old", publishedAt = 1)
            article("first", publishedAt = 2)
            article("second", publishedAt = 2)

            assertEquals(listOf("second", "first", "old"), titles())
            assertEquals(listOf("second"), articles.cards(null, null, 1).first().map { it.title })
        }

    @Test
    fun cardsFilterByTopic() =
        runBlocking {
            article("a", topic = "AI")
            article("w", topic = "Web")
            article("n")

            assertEquals(listOf("a"), articles.cards("AI", null, 100).first().map { it.title })
            assertEquals(3, titles().size)
        }

    @Test
    fun cardsFilterBySource() =
        runBlocking {
            val first = source("first")
            val second = source("second")
            val both = article("both", publishedAt = 2)
            link(both, first)
            link(both, second)
            link(article("only", publishedAt = 1), first)

            val cards = articles.cards(null, second, 100).first()

            assertEquals(listOf("both"), cards.map { it.title })
            assertEquals(first, cards.single().sourceId)
        }

    @Test
    fun firstRegisteredSourceIsShown() =
        runBlocking {
            val first = source("first")
            val second = source("second")
            val id = article("a")
            link(id, second)
            link(id, first)

            val card = articles.cards(null, null, 1).first().single()

            assertEquals("first", card.sourceName)
            assertEquals(2, card.sourceCount)
        }

    @Test
    fun savedIsOrderedBySavedAt() =
        runBlocking {
            article("later", publishedAt = 1, savedAt = 2)
            article("earlier", publishedAt = 2, savedAt = 1)
            article("unsaved")

            assertEquals(listOf("later", "earlier"), articles.saved().first().map { it.title })
        }

    @Test
    fun cardsByIdKeepsRequestOrderBeyondTheSqliteVariableLimit() =
        runBlocking {
            val a = article("a", publishedAt = 2)
            val b = article("b", publishedAt = 1)
            val missing = (1_000L..41_000L).toList()

            val cards = articles.cardsById(listOf(b) + missing + a)

            assertEquals(listOf("b", "a"), cards.map { it.title })
            assertEquals(emptyList<ArticleCard>(), articles.cardsById(emptyList()))
        }

    @Test
    fun savedArticleSurvivesSourceDeletion() =
        runBlocking {
            val source = source("s")
            val kept = article("kept", savedAt = 1)
            link(kept, source)
            link(article("gone"), source)

            sources.delete(source)

            // 外部キーの CASCADE で出典が消えている
            assertNull(links.find(source, "entry-$kept"))
            assertEquals(false, links.exists(kept, source))

            articles.deleteOrphans()

            val card = articles.cards(null, null, 100).first().single()
            assertEquals("kept", card.title)
            assertNull(card.sourceName)
            assertEquals(0, card.sourceCount)
        }

    @Test
    fun deletingArticleDeletesItsLinks() =
        runBlocking {
            val source = source("s")
            val id = article("a", publishedAt = 1)
            link(id, source)
            assertEquals(true, links.exists(id, source))

            articles.deleteOld(2)

            assertEquals(false, links.exists(id, source))
        }

    @Test
    fun linkNeedsExistingArticle() {
        runBlocking {
            val source = source("s")

            assertThrows(SQLiteConstraintException::class.java) { runBlocking { link(99, source) } }
        }
    }

    @Test
    fun deleteOldKeepsSaved() =
        runBlocking {
            article("old", publishedAt = 1)
            article("saved", publishedAt = 1, savedAt = 1)
            article("edge", publishedAt = 2)

            articles.deleteOld(2)

            assertEquals(listOf("edge", "saved"), titles())
        }

    @Test
    fun articleStateIsUpdated() =
        runBlocking {
            val id = article("a")

            articles.setRead(id, 1)
            articles.setSaved(id, 2)
            articles.setPage(id, "pic", 3, 4)

            val saved = articles.byId(id).first()
            assertEquals(saved, articles.byKey("a"))
            assertEquals(listOf(1L, 2L, 3L), listOf(saved?.readAt, saved?.savedAt, saved?.minutes?.toLong()))
            assertEquals("pic", saved?.imageUrl)

            articles.setRead(id, null)
            assertNull(articles.byKey("a")?.readAt)
        }

    @Test
    fun duplicateSourceIsIgnored() =
        runBlocking {
            val id = source("s")

            assertEquals(-1L, source("s"))

            val stored = sources.byUrl("https://s/feed")
            assertEquals(id, stored?.id)
            assertEquals(false, stored?.notify)
            sources.update(checkNotNull(stored).copy(notify = true))
            assertEquals(true, sources.byId(id)?.notify)
            assertEquals(sources.list(), sources.all().first())
        }

    @Test
    fun pagesToCheckOrder() =
        runBlocking {
            val saved = article("saved", 1, savedAt = 2, image = "feed")
            val old = article("old", 2)
            val recent = article("recent", 3)
            article("image", 4, image = "feed")
            val done = article("done", 5, savedAt = 1)
            articles.setPage(done, null, null, 9)
            assertNull(articles.pageOf(done))
            assertEquals(PageTarget(saved, "https://saved"), articles.pageOf(saved))
            assertEquals(listOf(saved, recent, old), articles.pagesToCheck(9).map { it.id })
            assertEquals(listOf(saved), articles.pagesToCheck(1).map { it.id })
        }

    @Test
    fun setPageKeepsFeedImage() =
        runBlocking {
            val id = article("a", image = "feed", minutes = 2)
            articles.setPage(id, "page", null, 9)
            val stored = checkNotNull(articles.byKey("a"))
            assertEquals("feed", stored.imageUrl)
            assertEquals(2, stored.minutes)
            assertEquals(9L, stored.pageCheckedAt)
        }

    @Test
    fun settingIsOverwritten() =
        runBlocking {
            val settings = db.settingDao()
            assertNull(settings.get("theme"))

            settings.put(Setting("theme", "std"))
            settings.put(Setting("theme", "dark"))

            assertEquals("dark", settings.get("theme"))
            assertEquals(listOf(Setting("theme", "dark")), settings.all().first())
        }
}
