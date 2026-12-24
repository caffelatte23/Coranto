@file:Suppress("MatchingDeclarationName") // Task 13 groups Pose and the gaze functions in Gaze.kt.

package io.github.caffelatte23.coranto.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class Pose(
    val x: Float,
    val y: Float,
    val scale: Float,
)

private const val PAN = 1.7f
private const val ZOOM = 1.3f
private const val OPEN = 300
private const val EXTRA = 100
private const val BACK = 130
private const val RETURN = 150
private const val FADE = 0.12f
private const val VISIBLE = 0.52f
private const val CLIP = 0.15f
private const val FULL = 0.9f

fun gaze(
    p: Float,
    ox: Float,
    oy: Float,
    gx: Float,
    gy: Float,
    zoom: Float = 1f,
    lift: Float = 0f,
): Pose {
    val pan = 1 - (1 - p).pow(PAN)
    val scale = exp(ln(zoom) * p.pow(ZOOM)) * (1 - lift * sin(PI.toFloat() * p))
    return Pose(ox + (gx - ox) * pan - scale * ox, oy + (gy - oy) * pan - scale * oy, scale)
}

fun openMillis(distance: Float): Int = OPEN + (EXTRA * distance.coerceIn(0f, 1f)).roundToInt()

fun backMillis(p: Float): Int = BACK + (RETURN * p).roundToInt()

fun pageAlpha(p: Float): Float = ((p - FADE) / (VISIBLE - FADE)).coerceIn(0f, 1f)

fun clipProgress(p: Float): Float = ((p - CLIP) / (FULL - CLIP)).coerceIn(0f, 1f)
