package io.github.caffelatte23.coranto.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** 取得の結果と通知の書き込み。[SourceDao] から使う */
interface SourceStateDao {
    @Query("UPDATE source SET error = :error WHERE id = :id")
    suspend fun setError(
        id: Long,
        error: String,
    )

    @Query(
        "UPDATE source SET fetched_at = :at, feed_url = :url, etag = :etag, last_modified = :modified, " +
            "error = NULL WHERE id = :id",
    )
    suspend fun fetched(
        id: Long,
        at: Long,
        url: String,
        etag: String?,
        modified: String?,
    )

    @Query("UPDATE source SET notify = :on WHERE id = :id")
    suspend fun setNotify(
        id: Long,
        on: Boolean,
    )
}

@Dao
interface SourceDao : SourceStateDao {
    @Query("SELECT * FROM source ORDER BY id")
    fun all(): Flow<List<Source>>

    @Query("SELECT * FROM source ORDER BY id")
    suspend fun list(): List<Source>

    @Query("SELECT * FROM source WHERE id = :id")
    suspend fun byId(id: Long): Source?

    @Query("SELECT * FROM source WHERE feed_url = :feedUrl")
    suspend fun byUrl(feedUrl: String): Source?

    /** 同じ feedUrl が登録済みなら何もせず -1 を返す（id ではないので、そのまま使わない） */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(source: Source): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sources: List<Source>): List<Long>

    @Update
    suspend fun update(source: Source)

    @Query("DELETE FROM source WHERE id = :id")
    suspend fun delete(id: Long)
}

// 出典の名前は最初に登録したソースのもの
private const val CARDS =
    """SELECT a.id, a.url, a.title, a.summary, a.image_url, a.topic, a.minutes,
         a.published_at, a.fetched_at, a.read_at, a.saved_at,
         (SELECT s.title FROM article_source x JOIN source s ON s.id = x.source_id
          WHERE x.article_id = a.id ORDER BY s.id LIMIT 1) AS source_name,
         (SELECT MIN(x.source_id) FROM article_source x WHERE x.article_id = a.id) AS source_id,
         (SELECT COUNT(*) FROM article_source x WHERE x.article_id = a.id) AS source_count
       FROM article a """

private const val NEWEST = " ORDER BY a.published_at DESC, a.id DESC"

// Android 10 の SQLite は、1つの文の変数が999個まで
private const val CHUNK = 900

/** 保存と既読の書き込み。[ArticleDao] から使う */
abstract class ArticleMarkDao {
    @Query("UPDATE article SET read_at = :at WHERE id = :id")
    abstract suspend fun setRead(
        id: Long,
        at: Long?,
    )

    @Query("UPDATE article SET saved_at = :at WHERE id = :id")
    abstract suspend fun setSaved(
        id: Long,
        at: Long?,
    )

    /** 保存と既読をまとめて書き換える */
    @Query("UPDATE article SET read_at = :readAt, saved_at = :savedAt WHERE id = :id")
    abstract suspend fun setMarks(
        id: Long,
        readAt: Long?,
        savedAt: Long?,
    )
}

/** 一覧（[ArticleCard]）の問い合わせ。[ArticleDao] から使う */
abstract class ArticleCardDao : ArticleMarkDao() {
    @Query(
        CARDS + "WHERE (:topic IS NULL OR a.topic = :topic) AND (:sourceId IS NULL OR EXISTS " +
            "(SELECT 1 FROM article_source x WHERE x.article_id = a.id AND x.source_id = :sourceId))" +
            NEWEST + " LIMIT :limit",
    )
    abstract fun cards(
        topic: String?,
        sourceId: Long?,
        limit: Int,
    ): Flow<List<ArticleCard>>

    @Query(CARDS + "WHERE a.saved_at IS NOT NULL ORDER BY a.saved_at DESC")
    abstract fun saved(): Flow<List<ArticleCard>>

    /** [ids] の並びのまま返す。消えた記事は飛ばす。件数の上限はない */
    suspend fun cardsById(ids: List<Long>): List<ArticleCard> {
        val found = ids.chunked(CHUNK).flatMap { cardsIn(it) }.associateBy { it.id }
        return ids.mapNotNull(found::get)
    }

    @Query(CARDS + "WHERE a.id IN (:ids)")
    protected abstract suspend fun cardsIn(ids: List<Long>): List<ArticleCard>

    /** [ids] の記事の、いまの状態。並びは決まっていない。[ids] は900件まで */
    @Query(CARDS + "WHERE a.id IN (:ids)")
    abstract fun watch(ids: List<Long>): Flow<List<ArticleCard>>

    /** 題名・要約・出典の名前のどれかに [q] を含む記事。[q] の % と _ と \ は \ で逃がして渡す */
    @Query(
        """SELECT a.id, a.published_at FROM article a
           WHERE a.title LIKE '%' || :q || '%' ESCAPE '\'
              OR a.summary LIKE '%' || :q || '%' ESCAPE '\'
              OR EXISTS (SELECT 1 FROM article_source x JOIN source s ON s.id = x.source_id
                         WHERE x.article_id = a.id AND s.title LIKE '%' || :q || '%' ESCAPE '\')""" + NEWEST,
    )
    abstract suspend fun matches(q: String): List<ArticleMatch>
}

@Dao
abstract class ArticleDao : ArticleCardDao() {
    @Query("SELECT * FROM article WHERE id = :id")
    abstract fun byId(id: Long): Flow<Article?>

    @Query("SELECT * FROM article WHERE url_key = :key")
    abstract suspend fun byKey(key: String): Article?

    @Query("SELECT id FROM article WHERE url_key = :key")
    abstract suspend fun idByKey(key: String): Long?

    @Query("UPDATE article SET title = :title, summary = :summary WHERE id = :id")
    abstract suspend fun updateText(
        id: Long,
        title: String,
        summary: String,
    )

    /** 追加した id を返す。同じ urlKey があれば例外にするので、先に [byKey] で確かめる */
    @Insert
    abstract suspend fun insert(article: Article): Long

    @Query(
        """SELECT id, url FROM article
           WHERE page_checked_at IS NULL AND (image_url IS NULL OR saved_at IS NOT NULL)
           ORDER BY saved_at IS NULL, published_at DESC LIMIT :limit""",
    )
    abstract suspend fun pagesToCheck(limit: Int): List<PageTarget>

    @Query("SELECT id, url FROM article WHERE id = :id AND page_checked_at IS NULL")
    abstract suspend fun pageOf(id: Long): PageTarget?

    @Query(
        """UPDATE article SET image_url = COALESCE(image_url, :image),
           minutes = COALESCE(:minutes, minutes), page_checked_at = :at WHERE id = :id""",
    )
    abstract suspend fun setPage(
        id: Long,
        image: String?,
        minutes: Int?,
        at: Long,
    )

    /** 公開日時が [limit]（エポックミリ秒）より前の、保存していない記事を消す */
    @Query("DELETE FROM article WHERE saved_at IS NULL AND published_at < :limit")
    abstract suspend fun deleteOld(limit: Long)

    @Query("DELETE FROM article WHERE saved_at IS NULL AND id NOT IN (SELECT article_id FROM article_source)")
    abstract suspend fun deleteOrphans()
}

@Dao
interface ArticleSourceDao {
    @Query("SELECT * FROM article_source WHERE source_id = :sourceId AND entry_id = :entryId")
    suspend fun find(
        sourceId: Long,
        entryId: String,
    ): ArticleSource?

    @Query("SELECT EXISTS(SELECT 1 FROM article_source WHERE article_id = :articleId AND source_id = :sourceId)")
    suspend fun exists(
        articleId: Long,
        sourceId: Long,
    ): Boolean

    /** 同じ出典や同じ entryId があれば例外にするので、先に [find] と [exists] で確かめる */
    @Insert
    suspend fun insert(link: ArticleSource)
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM setting")
    fun all(): Flow<List<Setting>>

    @Query("SELECT value FROM setting WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Upsert
    suspend fun put(setting: Setting)

    @Upsert
    suspend fun putAll(settings: List<Setting>)
}
