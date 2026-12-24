package io.github.caffelatte23.coranto.data.digest

import io.github.caffelatte23.coranto.core.Candidate
import io.github.caffelatte23.coranto.core.digestInput
import io.github.caffelatte23.coranto.core.validPicks
import io.github.caffelatte23.coranto.data.SettingStore
import io.github.caffelatte23.coranto.data.db.ArticleCard
import io.github.caffelatte23.coranto.data.db.CorantoDb
import io.github.caffelatte23.coranto.data.db.Digest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZonedDateTime

@Serializable
data class DigestItem(
    val id: Long,
    val title: String,
    val url: String,
    val why: String,
)

fun stopReasonOf(
    aiTry: String,
    today: LocalDate,
): StopReason? = StopReason.entries.firstOrNull { aiTry == "$today:${it.name.lowercase()}" }

private const val MORNING = 7
private const val HOURS = 24L
private const val MIN = 3
private const val MAX = 200

class DigestMaker(
    db: CorantoDb,
    private val settings: SettingStore,
    private val loadKey: suspend () -> String?,
    private val digest: suspend (String, String) -> ClaudeResult,
) {
    private val articles = db.articleDao()
    private val digests = db.digestDao()
    private val making = Mutex()

    suspend fun makeIfDue(now: ZonedDateTime): Digest? {
        if (now.hour < MORNING || !making.tryLock()) return null
        return try {
            val day = now.toLocalDate().toString()
            val attempt =
                when (val last = settings.aiTry()) {
                    "$day:1" -> 2
                    else -> if (last.startsWith("$day:")) null else 1
                }
            val prefs = settings.settings.first()
            if (prefs.aiOn && attempt != null && digests.byDay(day).first() == null) {
                make(now, day, attempt, prefs.interest)
            } else {
                null
            }
        } finally {
            making.unlock()
        }
    }

    private suspend fun make(
        now: ZonedDateTime,
        day: String,
        attempt: Int,
        interest: String,
    ): Digest? {
        val since = digests.latest()?.createdAt ?: now.minusHours(HOURS).toInstant().toEpochMilli()
        val cards = articles.arrivedSince(since, MAX)
        val key = if (cards.size >= MIN) loadKey() else null
        if (key.isNullOrBlank()) return null
        val input =
            digestInput(
                interest,
                articles.recentTitles(),
                cards.map { Candidate(it.sourceName.orEmpty(), it.title) },
            )
        settings.setAiTry("$day:$attempt")
        return when (val result = digest(key, input)) {
            is ClaudeResult.Ok -> {
                save(result, cards, day, now.toInstant().toEpochMilli())
            }

            is ClaudeResult.Stop -> {
                settings.setAiTry("$day:${result.reason.name.lowercase()}")
                null
            }

            ClaudeResult.Retry -> {
                null
            }
        }
    }

    private suspend fun save(
        result: ClaudeResult.Ok,
        cards: List<ArticleCard>,
        day: String,
        time: Long,
    ): Digest? {
        val items =
            validPicks(result.picks, cards.size).map { pick ->
                val card = cards[pick.n - 1]
                DigestItem(card.id, card.title, card.url, pick.why)
            }
        if (items.isEmpty()) return null
        val saved = Digest(day, result.title, result.lead, Json.encodeToString(items), time)
        digests.insert(saved)
        return saved
    }
}
