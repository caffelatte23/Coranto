package io.github.caffelatte23.coranto.data.db

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun migrate(
        vararg settings: Pair<String, String>,
        empty: Boolean = false,
        check: SupportSQLiteDatabase.() -> Unit,
    ) {
        context.deleteDatabase("coranto.db")
        context.openOrCreateDatabase("coranto.db", 0, null).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            val schema = File("schemas/${CorantoDb::class.java.name}/1.json")
            val tables = JSONObject(schema.readText()).getJSONObject("database").getJSONArray("entities")
            repeat(tables.length()) {
                val table = tables.getJSONObject(it)

                fun create(item: JSONObject) {
                    db.execSQL(item.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
                }
                create(table)
                table.optJSONArray("indices")?.let { indices ->
                    repeat(indices.length()) { index -> create(indices.getJSONObject(index)) }
                }
            }
            if (!empty) db.seed()
            settings.forEach { db.execSQL("INSERT INTO setting VALUES (?,?)", arrayOf(it.first, it.second)) }
            db.version = 1
        }
        val room = CorantoDb.open(context)
        try {
            val db = room.openHelper.writableDatabase
            assertEquals("1", db.scalar("PRAGMA foreign_keys"))
            assertEquals(0, db.query("PRAGMA foreign_key_check").use { it.count })
            db.check()
        } finally {
            room.close()
        }
    }

    private fun SQLiteDatabase.seed() {
        execSQL("INSERT INTO source(id,feed_url,title,notify) VALUES (5,'a','A',1),(7,'b','B',0)")
        execSQL(
            """INSERT INTO article(id,url_key,url,title,published_at,fetched_at,body,minutes,image_url,read_at,saved_at)
                VALUES (3,'x','x','X',1,2,'body',4,'pic',6,8),(9,'y','y','Y',2,3,NULL,NULL,NULL,NULL,NULL)""",
        )
        execSQL("INSERT INTO article_source VALUES (3,5,'a'),(3,7,'b'),(9,5,'c')")
        execSQL("INSERT INTO digest VALUES ('day','title','lead','[]',1)")
    }

    private fun SupportSQLiteDatabase.scalar(sql: String) =
        query(sql).use {
            check(it.moveToFirst())
            it.getString(0)
        }

    @Test
    fun keepsArticlesAndLinks() =
        migrate {
            assertEquals("3,9", scalar("SELECT group_concat(id) FROM (SELECT id FROM article ORDER BY id)"))
            assertEquals("5,7", scalar("SELECT group_concat(id) FROM (SELECT id FROM source ORDER BY id)"))
            assertEquals(
                "3:5:a,3:7:b,9:5:c",
                scalar(
                    """SELECT group_concat(article_id||':'||source_id||':'||entry_id)
                       FROM (SELECT * FROM article_source ORDER BY entry_id)""",
                ),
            )
            execSQL("DELETE FROM article WHERE id = 3")
            assertEquals("1", scalar("SELECT count(*) FROM article_source"))
        }

    @Test
    fun keepsSavedAndRead() =
        migrate {
            assertEquals("6", scalar("SELECT read_at FROM article WHERE id=3"))
            assertEquals("8", scalar("SELECT saved_at FROM article WHERE id=3"))
            assertEquals("4", scalar("SELECT minutes FROM article WHERE id=3"))
            assertEquals("pic", scalar("SELECT image_url FROM article WHERE id=3"))
            assertEquals("0", scalar("SELECT count(page_checked_at) FROM article"))
        }

    @Test
    fun dropsBodyAndDigest() =
        migrate {
            assertEquals("0", scalar("SELECT count(*) FROM sqlite_master WHERE name='digest'"))
            assertEquals("0", scalar("SELECT count(*) FROM pragma_table_info('article') WHERE name='body'"))
        }

    @Test
    fun themeIsConverted() {
        for (theme in listOf("std", "vivid", "dark")) {
            for (follow in listOf(true, false)) {
                migrate("theme" to theme, "follow_dark" to follow.toString()) {
                    val expected =
                        if (theme == "dark") {
                            "dark"
                        } else if (follow) {
                            "system"
                        } else {
                            "light"
                        }
                    assertEquals(expected, scalar("SELECT value FROM setting WHERE key='theme'"))
                }
            }
        }
        migrate(empty = true) {
            assertEquals("system", scalar("SELECT value FROM setting WHERE key='theme'"))
        }
    }

    @Test
    fun quietSourcesStayQuiet() {
        migrate { assertEquals("0", scalar("SELECT sum(notify) FROM source")) }
        for (mode in listOf("all", "none", "digest")) {
            migrate("notify" to mode) {
                assertEquals(if (mode == "all") "1" else "0", scalar("SELECT sum(notify) FROM source"))
                assertEquals("0", scalar("SELECT notify FROM source WHERE id=7"))
            }
        }
    }

    @Test
    fun aiStartsOff() =
        migrate(
            "ai_on" to "true",
            "ai_try" to "1",
            "interest" to "x",
            "notify" to "all",
            "follow_dark" to "true",
        ) {
            assertEquals("theme", scalar("SELECT group_concat(key) FROM setting"))
        }

    @Test
    fun onboardedStays() =
        migrate("onboarded" to "true", "topics" to "Web,Ai") {
            assertEquals("true", scalar("SELECT value FROM setting WHERE key='onboarded'"))
            assertEquals("Web,Ai", scalar("SELECT value FROM setting WHERE key='topics'"))
        }
}
