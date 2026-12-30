package io.github.caffelatte23.coranto.data.search

import androidx.room.Room
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleSource
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Source
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ArticleSearchTest {
    private val db =
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CorantoDb::class.java).build()
    private val search = ArticleSearch(db.articleDao())

    @After
    fun close() {
        db.close()
    }

    private fun add(
        title: String,
        summary: String = "",
        publishedAt: Long = 0,
        url: String = "https://host.example/$title",
    ) = runBlocking {
        db.articleDao().insert(
            Article(
                urlKey = url,
                url = url,
                title = title,
                summary = summary,
                publishedAt = publishedAt,
                fetchedAt = 0,
            ),
        )
    }

    private fun narrow(query: String) = runBlocking { search.narrow(query) }

    private fun titles(query: String) = narrow(query).cards.map { it.title }

    @Test
    fun matchesTitleSummarySource() {
        add("Room の話", publishedAt = 3)
        add("b", summary = "room を使う", publishedAt = 2)
        val linked = add("c", publishedAt = 1)
        add("d")
        runBlocking {
            val source = db.sourceDao().insert(Source(feedUrl = "https://s/feed", title = "Classroom Blog"))
            db.articleSourceDao().insert(ArticleSource(linked, source, "e"))
        }

        assertEquals(listOf("Room の話", "b", "c"), titles("ROOM"))
    }

    @Test
    fun allWordsFirstThenAny() {
        add("Compose のビルド", publishedAt = 1)
        add("再コンポーズを数える", publishedAt = 2)
        add("Compose で再コンポーズ", publishedAt = 3)

        assertEquals(listOf("Compose で再コンポーズ"), titles("Compose 再コンポーズ"))
        assertEquals(
            listOf("Compose で再コンポーズ", "再コンポーズを数える", "Compose のビルド"),
            titles("Compose の再コンポーズを減らす話"),
        )
        assertEquals(emptyList<String>(), titles("ない言葉"))
        assertEquals(false, narrow("Compose 再コンポーズ").widened)
        assertEquals(true, narrow("Compose の再コンポーズを減らす話").widened)
        assertEquals(false, narrow("ない言葉").widened)
    }

    @Test
    fun percentAndUnderscoreAreLiteral() {
        add("100%の話")
        add("a_b")
        add("""c\d""")
        add("axb 1000")

        assertEquals(listOf("100%の話"), titles("0%"))
        assertEquals(listOf("a_b"), titles("a_b"))
        assertEquals(listOf("""c\d"""), titles("""\"""))
        assertEquals(emptyList<String>(), titles("' OR 1=1 --"))
    }

    @Test
    fun newestFirstUpTo200() {
        repeat(205) { add("記事 $it", publishedAt = it.toLong()) }

        assertEquals((204 downTo 5).map { "記事 $it" }, titles("記事"))
    }

    @Test
    fun blankQueryFindsNothing() {
        add("a b")

        assertEquals(emptyList<String>(), titles(" 　 "))
    }
}
