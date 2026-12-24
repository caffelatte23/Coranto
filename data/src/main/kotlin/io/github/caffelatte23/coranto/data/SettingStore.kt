package io.github.caffelatte23.coranto.data

import io.github.caffelatte23.coranto.core.Topic
import io.github.caffelatte23.coranto.data.db.Setting
import io.github.caffelatte23.coranto.data.db.SettingDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class NotifyMode { Digest, All, None }

data class Settings(
    val theme: String = "std",
    val followDark: Boolean = true,
    val textSize: Float = 1f,
    val intervalMin: Int = 60,
    val wifiOnly: Boolean = false,
    val notify: NotifyMode = NotifyMode.Digest,
    val topics: List<Topic> = emptyList(),
    val aiOn: Boolean = false,
    val interest: String = "",
    val onboarded: Boolean = false,
)

// 値の候補は docs/detailed-design.md 7章の表
private val Themes = setOf("std", "vivid", "dark")
private val Sizes = setOf(0.9f, 1f, 1.15f)
private val Intervals = setOf(15, 60, 180)
private const val INTEREST = 500
private const val AITRY = "ai_try"

/** [update] の排他はインスタンスごとなので、アプリで1つだけ作る */
class SettingStore(
    private val dao: SettingDao,
) {
    private val mutex = Mutex()

    val settings: Flow<Settings> = dao.all().map(::decode).distinctUntilChanged()
    val aiAttempts: Flow<String> =
        dao
            .all()
            .map { rows ->
                rows.firstOrNull { it.key == AITRY }?.value.orEmpty()
            }.distinctUntilChanged()

    suspend fun update(change: (Settings) -> Settings) =
        mutex.withLock {
            val old = decode(dao.all().first())
            val before = encode(old)
            // 変えた項目だけを、1つのトランザクションで書く
            dao.putAll(encode(change(old)).filter { before[it.key] != it.value }.map { Setting(it.key, it.value) })
        }

    suspend fun aiTry(): String = dao.get(AITRY).orEmpty()

    suspend fun setAiTry(value: String) = dao.put(Setting(AITRY, value))
}

private fun decode(rows: List<Setting>): Settings {
    val map = rows.associate { it.key to it.value }
    val default = Settings()

    fun flag(key: String) = map[key]?.toBooleanStrictOrNull()

    return Settings(
        theme = map["theme"]?.takeIf { it in Themes } ?: default.theme,
        followDark = flag("follow_dark") ?: default.followDark,
        textSize = map["text_size"]?.toFloatOrNull()?.takeIf { it in Sizes } ?: default.textSize,
        intervalMin = map["interval_min"]?.toIntOrNull()?.takeIf { it in Intervals } ?: default.intervalMin,
        wifiOnly = flag("wifi_only") ?: default.wifiOnly,
        notify = NotifyMode.entries.find { it.name.lowercase() == map["notify"] } ?: default.notify,
        topics =
            map["topics"]
                .orEmpty()
                .split(',')
                .mapNotNull { name -> Topic.entries.find { it.name == name } }
                .distinct(),
        aiOn = flag("ai_on") ?: default.aiOn,
        interest = cut(map["interest"].orEmpty()),
        onboarded = flag("onboarded") ?: default.onboarded,
    )
}

private fun encode(settings: Settings): Map<String, String> =
    with(settings) {
        mapOf(
            "theme" to theme,
            "follow_dark" to followDark.toString(),
            "text_size" to textSize.toString(),
            "interval_min" to intervalMin.toString(),
            "wifi_only" to wifiOnly.toString(),
            "notify" to notify.name.lowercase(),
            "topics" to topics.joinToString(",") { it.name },
            "ai_on" to aiOn.toString(),
            "interest" to cut(interest),
            "onboarded" to onboarded.toString(),
        )
    }

/** サロゲートペアを割らずに先頭500字にする */
private fun cut(text: String): String {
    val head = text.take(INTEREST)
    return if (head.lastOrNull()?.isHighSurrogate() == true) head.dropLast(1) else head
}
