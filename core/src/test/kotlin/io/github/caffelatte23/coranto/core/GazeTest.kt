package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GazeTest {
    private fun pose(
        p: Float,
        lift: Float = 0.025f,
    ) = gaze(p, 10f, 20f, 80f, 60f, 2f, lift)

    @Test fun movesCenterAndZooms() {
        assertEquals(Pose(0f, 0f, 1f), pose(0f))
        assertEquals(Pose(60f, 20f, 2f), pose(1f))
        val halfway = pose(0.5f)
        assertEquals(58.45f, halfway.x + 10 * halfway.scale, 0.02f)
        assertEquals(1.292f, halfway.scale, 0.002f)
        val scales = (0..100).map { pose(it / 100f, 0f).scale }
        assertTrue(scales.zipWithNext().all { (a, b) -> a <= b })
    }

    @Test fun durationTracksDistanceAndProgress() {
        assertEquals(300, openMillis(0f))
        assertEquals(350, openMillis(0.5f))
        assertEquals(400, openMillis(2f))
        assertEquals(130, backMillis(0f))
        assertEquals(280, backMillis(1f))
    }

    @Test fun fadesAndClipsInSeparateIntervals() {
        assertEquals(0f, pageAlpha(0.12f))
        assertEquals(0.5f, pageAlpha(0.32f), 0.0001f)
        assertEquals(1f, pageAlpha(0.52f))
        assertEquals(0f, clipProgress(0.15f))
        assertEquals(0.5f, clipProgress(0.525f), 0.0001f)
        assertEquals(1f, clipProgress(0.9f))
    }
}
