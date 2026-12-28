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

enum class ThemeChoice { System, Light, Dark }

data class Settings(
    val theme: ThemeChoice = ThemeChoice.System,
    val textSize: Float = 1f,
    val intervalMin: Int = 60,
    val wifiOnly: Boolean = false,
    val topics: List<Topic> = emptyList(),
    val aiOn: Boolean = false,
    val aiWeb: Boolean = true,
    val hintCount: Int = 0,
    val onboarded: Boolean = false,
)

// 値の候補は docs/detailed-design.md 7章の表
private const val HINTS = 3
private val Sizes = setOf(0.9f, 1f, 1.15f)
private val Intervals = setOf(15, 60, 180)

/** [update] の排他はインスタンスごとなので、アプリで1つだけ作る */
class SettingStore(
    private val dao: SettingDao,
) {
    private val mutex = Mutex()

    val settings: Flow<Settings> = dao.all().map(::decode).distinctUntilChanged()

    suspend fun update(change: (Settings) -> Settings) =
        mutex.withLock {
            val old = decode(dao.all().first())
            val before = encode(old)
            // 変えた項目だけを、1つのトランザクションで書く
            dao.putAll(encode(change(old)).filter { before[it.key] != it.value }.map { Setting(it.key, it.value) })
        }
}

private fun decode(rows: List<Setting>): Settings {
    val map = rows.associate { it.key to it.value }
    val default = Settings()

    fun flag(key: String) = map[key]?.toBooleanStrictOrNull()

    return Settings(
        theme = ThemeChoice.entries.find { it.name.lowercase() == map["theme"] } ?: default.theme,
        textSize = map["text_size"]?.toFloatOrNull()?.takeIf { it in Sizes } ?: default.textSize,
        intervalMin = map["interval_min"]?.toIntOrNull()?.takeIf { it in Intervals } ?: default.intervalMin,
        wifiOnly = flag("wifi_only") ?: default.wifiOnly,
        topics =
            map["topics"]
                .orEmpty()
                .split(',')
                .mapNotNull { name -> Topic.entries.find { it.name == name } }
                .distinct(),
        aiOn = flag("ai_on") ?: default.aiOn,
        aiWeb = flag("ai_web") ?: default.aiWeb,
        hintCount = map["hint_count"]?.toIntOrNull()?.coerceIn(0, HINTS) ?: default.hintCount,
        onboarded = flag("onboarded") ?: default.onboarded,
    )
}

private fun encode(settings: Settings): Map<String, String> =
    with(settings) {
        mapOf(
            "theme" to theme.name.lowercase(),
            "text_size" to textSize.toString(),
            "interval_min" to intervalMin.toString(),
            "wifi_only" to wifiOnly.toString(),
            "topics" to topics.joinToString(",") { it.name },
            "ai_on" to aiOn.toString(),
            "ai_web" to aiWeb.toString(),
            "hint_count" to hintCount.coerceIn(0, HINTS).toString(),
            "onboarded" to onboarded.toString(),
        )
    }
