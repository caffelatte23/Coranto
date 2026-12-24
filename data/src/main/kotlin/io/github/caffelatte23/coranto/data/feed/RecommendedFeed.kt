package io.github.caffelatte23.coranto.data.feed

import io.github.caffelatte23.coranto.core.Topic

data class RecommendedFeed(
    val title: String,
    val url: String,
    val topic: Topic?,
)

val BaseFeeds =
    listOf(
        RecommendedFeed("Zenn トレンド", "https://zenn.dev/feed", null),
        RecommendedFeed("Qiita 人気の記事", "https://qiita.com/popular-items/feed", null),
        RecommendedFeed("はてなブックマーク テクノロジー", "https://b.hatena.ne.jp/hotentry/it.rss", null),
    )

// Publickey はインフラで勧めるが、記事の分野は自動判定に任せる。
private val byTopic =
    listOf(
        RecommendedFeed(
            "Android Developers Blog",
            "https://developer.android.com/static/blog/atom.xml",
            Topic.Android,
        ),
        RecommendedFeed("Kotlin Blog", "https://blog.jetbrains.com/kotlin/feed/", Topic.Android),
        RecommendedFeed("web.dev", "https://web.dev/static/blog/feed.xml", Topic.Web),
        RecommendedFeed("Zenn トピック「AI」", "https://zenn.dev/topics/ai/feed", Topic.Ai),
        RecommendedFeed("Publickey", "https://www.publickey1.jp/atom.xml", null),
        RecommendedFeed("Swift.org ブログ", "https://www.swift.org/atom.xml", Topic.Ios),
        RecommendedFeed("JPCERT/CC", "https://www.jpcert.or.jp/rss/jpcert.rdf", Topic.Security),
        RecommendedFeed(
            "BigQuery リリースノート",
            "https://docs.cloud.google.com/feeds/bigquery-release-notes.xml",
            Topic.Data,
        ),
        RecommendedFeed("Unity ブログ", "https://unity.com/blog/rss", Topic.Game),
    ).groupBy { it.topic ?: Topic.Infra }

fun feedsFor(topic: Topic): List<RecommendedFeed> = byTopic.getValue(topic)

val SuggestedFeeds =
    listOf(
        RecommendedFeed("Zenn トピック「Android」", "https://zenn.dev/topics/android/feed", Topic.Android),
        RecommendedFeed("Qiita タグ「Kotlin」", "https://qiita.com/tags/kotlin/feed", Topic.Android),
        RecommendedFeed("GitHub ブログ", "https://blog.github.com/feed/", null),
        RecommendedFeed("Cloudflare ブログ", "https://blog.cloudflare.com/rss/", Topic.Infra),
    )
