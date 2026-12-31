package io.github.caffelatte23.coranto.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// 列と索引は docs/detailed-design.md 2章の SQL に合わせる

@Entity(tableName = "source", indices = [Index("feed_url", unique = true)])
data class Source(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "feed_url") val feedUrl: String,
    @ColumnInfo(name = "site_url") val siteUrl: String? = null,
    val title: String,
    val topic: String? = null,
    @ColumnInfo(defaultValue = "0") val notify: Boolean = false,
    val etag: String? = null,
    @ColumnInfo(name = "last_modified") val lastModified: String? = null,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long? = null,
    val error: String? = null,
)

@Entity(
    tableName = "article",
    indices = [
        Index("url_key", unique = true),
        Index("published_at", name = "article_published"),
        Index("saved_at", name = "article_saved"),
    ],
)
data class Article(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "url_key") val urlKey: String,
    val url: String,
    val title: String,
    @ColumnInfo(defaultValue = "''") val summary: String = "",
    @ColumnInfo(name = "page_checked_at") val pageCheckedAt: Long? = null,
    @ColumnInfo(name = "image_url") val imageUrl: String? = null,
    val topic: String? = null,
    val minutes: Int? = null,
    @ColumnInfo(name = "published_at") val publishedAt: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "read_at") val readAt: Long? = null,
    @ColumnInfo(name = "saved_at") val savedAt: Long? = null,
)

@Entity(
    tableName = "article_source",
    primaryKeys = ["article_id", "source_id"],
    foreignKeys = [
        ForeignKey(Article::class, ["id"], ["article_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Source::class, ["id"], ["source_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("source_id", "entry_id", name = "source_entry", unique = true)],
)
data class ArticleSource(
    @ColumnInfo(name = "article_id") val articleId: Long,
    @ColumnInfo(name = "source_id") val sourceId: Long,
    @ColumnInfo(name = "entry_id") val entryId: String,
)

data class PageTarget(
    val id: Long,
    val url: String,
)

@Entity(tableName = "setting")
data class Setting(
    @PrimaryKey val key: String,
    val value: String,
)

data class ArticleMatch(
    val id: Long,
    @ColumnInfo(name = "published_at") val publishedAt: Long,
)

/** 一覧に出すぶんの記事 */
data class ArticleCard(
    val id: Long,
    val url: String,
    val title: String,
    val summary: String,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
    val topic: String?,
    val minutes: Int?,
    @ColumnInfo(name = "published_at") val publishedAt: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "read_at") val readAt: Long?,
    @ColumnInfo(name = "saved_at") val savedAt: Long?,
    @ColumnInfo(name = "source_name") val sourceName: String?,
    @ColumnInfo(name = "source_count") val sourceCount: Int,
    @ColumnInfo(name = "source_id") val sourceId: Long? = null,
)
