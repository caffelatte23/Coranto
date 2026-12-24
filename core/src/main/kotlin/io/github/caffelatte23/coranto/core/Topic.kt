package io.github.caffelatte23.coranto.core

enum class Topic(
    val label: String,
    val words: List<String>,
) {
    Android("Android", listOf("android", "kotlin", "jetpack", "gradle", "workmanager")),
    Ios("iOS", listOf("ios", "swift", "swiftui", "xcode")),
    Web("Web", listOf("typescript", "javascript", "react", "next.js", "vue", "css", "hono", "フロントエンド")),
    Ai("AI", listOf("ai", "llm", "claude", "chatgpt", "gemini", "mcp", "機械学習", "エージェント")),
    Infra("インフラ", listOf("aws", "gcp", "azure", "cloudflare", "docker", "kubernetes", "terraform", "github actions")),
    Security("セキュリティ", listOf("security", "脆弱性", "セキュリティ", "cve")),
    Data("データ", listOf("bigquery", "dbt", "sql", "postgresql", "データ基盤", "データ分析")),
    Game("ゲーム開発", listOf("unity", "unreal engine", "godot", "ゲーム開発")),
}

private fun has(
    text: String,
    word: String,
): Boolean =
    if (word.any { it.code > Byte.MAX_VALUE }) {
        word in text
    } else {
        Regex("(?<![a-z0-9])${Regex.escape(word)}(?![a-z0-9])").containsMatchIn(text)
    }

/** タグの一致は2点、題名の一致は1点。同点なら上にある分野 */
fun topicOf(
    title: String,
    tags: List<String>,
): Topic? {
    val t = title.lowercase()
    val g = tags.map { it.lowercase() }.toSet()
    return Topic.entries
        .map { topic -> topic to topic.words.sumOf { (if (it in g) 2 else 0) + (if (has(t, it)) 1 else 0) } }
        .filter { it.second > 0 }
        .maxByOrNull { it.second }
        ?.first
}

// 1分で読む文字数。ktlintとdetektの定数名の決まりを両方満たすため1語にする
private const val CPM = 500

fun minutesOf(text: String): Int = (text.length + CPM - 1) / CPM
