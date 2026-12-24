package io.github.caffelatte23.coranto.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [Source::class, Article::class, ArticleSource::class, Digest::class, Setting::class],
    version = 1,
)
abstract class CorantoDb : RoomDatabase() {
    abstract fun sourceDao(): SourceDao

    abstract fun articleDao(): ArticleDao

    abstract fun articleSourceDao(): ArticleSourceDao

    abstract fun digestDao(): DigestDao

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
