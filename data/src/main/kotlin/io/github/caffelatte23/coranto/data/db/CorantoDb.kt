package io.github.caffelatte23.coranto.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.DeleteTable
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Source::class, Article::class, ArticleSource::class, Setting::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = Migration1To2::class)],
)
abstract class CorantoDb : RoomDatabase() {
    abstract fun sourceDao(): SourceDao

    abstract fun articleDao(): ArticleDao

    abstract fun articleSourceDao(): ArticleSourceDao

    abstract fun settingDao(): SettingDao

    /** ソースを外し、ほかに出典のない記事も消す。保存した記事は残る */
    suspend fun removeSource(id: Long) =
        withTransaction {
            sourceDao().delete(id)
            articleDao().deleteOrphans()
        }

    companion object {
        fun open(context: Context): CorantoDb =
            Room.databaseBuilder(context, CorantoDb::class.java, "coranto.db").build()
    }
}

@DeleteTable(tableName = "digest")
@DeleteColumn(tableName = "article", columnName = "body")
class Migration1To2 : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """UPDATE source SET notify = 0
               WHERE NOT EXISTS (SELECT 1 FROM setting WHERE key = 'notify' AND value = 'all')""",
        )
        db.execSQL(
            """INSERT OR REPLACE INTO setting(key, value)
               SELECT 'theme', CASE
                   WHEN (SELECT value FROM setting WHERE key = 'theme') = 'dark' THEN 'dark'
                   WHEN (SELECT value FROM setting WHERE key = 'follow_dark') = 'false' THEN 'light'
                   ELSE 'system' END""",
        )
        // 以前の同意はまとめ用で、探すときに送る内容は異なる
        db.execSQL("DELETE FROM setting WHERE key IN ('follow_dark', 'notify', 'interest', 'ai_try', 'ai_on')")
    }
}
