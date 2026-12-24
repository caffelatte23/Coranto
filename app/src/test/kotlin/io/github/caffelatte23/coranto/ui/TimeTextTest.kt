package io.github.caffelatte23.coranto.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import io.github.caffelatte23.coranto.ComponentActivityRule
import io.github.caffelatte23.coranto.data.db.ArticleCard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class TimeTextTest {
    @get:Rule(order = 0)
    val activity = ComponentActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val zone = ZoneId.of("Asia/Tokyo")

    private fun at(
        month: Int,
        day: Int,
        hour: Int,
        minute: Int = 0,
        second: Int = 0,
    ) = LocalDateTime
        .of(2026, month, day, hour, minute, second)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun timeTextFollowsElapsedTime() {
        val now = at(12, 24, 19, 0)
        val cases =
            listOf(
                at(12, 24, 18, 59, 1) to "いま",
                at(12, 24, 19, 5) to "いま",
                at(12, 24, 18, 42) to "18分前",
                at(12, 24, 16) to "3時間前",
                at(12, 23, 23) to "昨日",
                at(12, 21, 12) to "3日前",
                at(12, 17, 12) to "先週",
                at(12, 11, 12) to "先週",
                at(12, 1, 12) to "12月1日",
            )
        var actual = emptyList<String>()

        compose.setContent { actual = cases.map { timeText(it.first, now, zone) } }
        compose.waitForIdle()

        assertEquals(cases.map { it.second }, actual)
    }

    @Test
    fun sourceTextShowsOtherSourcesOrHost() {
        var actual = emptyList<String>()

        compose.setContent {
            actual = listOf(sourceText(card("Zenn", 3)), sourceText(card("Zenn", 1)), sourceText(card(null, 0)))
        }
        compose.waitForIdle()

        assertEquals(listOf("Zenn　ほか2件", "Zenn", "example.com"), actual)
    }

    private fun card(
        source: String?,
        count: Int,
    ) = ArticleCard(1, "https://example.com/a", "t", "", null, null, null, 0, 0, null, null, source, count)
}
