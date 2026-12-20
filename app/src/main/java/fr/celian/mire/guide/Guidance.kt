package fr.celian.mire.guide

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * A target frame in viewfinder coordinates: centre (cx, cy) and size, all as fractions of the
 * viewfinder (0..1). The frame always has the same proportions as the viewfinder, so one size
 * covers both width and height.
 */
data class Box(val cx: Float, val cy: Float, val size: Float)

/**
 * Field of view at zoom ×1, as tan(half angle) across the viewfinder's width (tanX) and height
 * (tanY). The viewfinder is portrait 3:4, so the width matches the sensor's short side.
 */
data class Lens(val tanX: Float, val tanY: Float) {
    companion object {
        /** About 70° along the long side: typical for a phone's main camera. */
        val DEFAULT = Lens(tanX = 0.525f, tanY = 0.700f)

        fun fromSensor(sensorWidthMm: Float, sensorHeightMm: Float, focalMm: Float): Lens {
            if (sensorWidthMm <= 0f || sensorHeightMm <= 0f || focalMm <= 0f) return DEFAULT
            val tanLong = maxOf(sensorWidthMm, sensorHeightMm) / (2f * focalMm)
            return Lens(tanX = tanLong * 0.75f, tanY = tanLong)
        }
    }
}

/** What the phone looked like when the frame was chosen: needed to follow the frame afterwards. */
class Anchor(val box: Box, val rotation: FloatArray, val zoom: Float) {
    /** Zoom that makes the frame fill the viewfinder. */
    val targetZoom: Float get() = zoom / box.size
}

enum class Hint { LOST, TURN_LEFT, TURN_RIGHT, TILT_UP, TILT_DOWN, ZOOM_IN, ZOOM_OUT, GET_CLOSER, LEVEL, READY }

data class GuideState(val hint: Hint, val aligned: Boolean, val zoomGoal: Float)

const val POSITION_TOLERANCE = 0.05f
const val ZOOM_TOLERANCE = 0.08f
const val LEVEL_TOLERANCE_DEG = 2f

val IDENTITY_ROTATION: FloatArray get() = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

/**
 * Where the anchored frame sits now, after the phone turned (rotationNow, from
 * SensorManager.getRotationMatrixFromVector: device → world, row-major 3×3) and zoomed.
 * Returns null when the frame is behind the camera.
 */
fun project(anchor: Anchor, rotationNow: FloatArray, zoomNow: Float, lens: Lens): Box? {
    val tx0 = lens.tanX / anchor.zoom
    val ty0 = lens.tanY / anchor.zoom
    val x = (anchor.box.cx - 0.5f) * 2f * tx0
    val y = (anchor.box.cy - 0.5f) * 2f * ty0
    // Device axes: x to the right, y to the top of the screen, z towards the user.
    // The back camera looks along -z; viewfinder y grows downwards.
    val world = multiply(anchor.rotation, floatArrayOf(x, -y, -1f))
    val now = multiplyTransposed(rotationNow, world)
    val forward = -now[2]
    if (forward <= 1e-3f) return null
    val tx = lens.tanX / zoomNow
    val ty = lens.tanY / zoomNow
    val cx = 0.5f + (now[0] / forward) / (2f * tx)
    val cy = 0.5f + (-now[1] / forward) / (2f * ty)
    return Box(cx, cy, anchor.box.size * zoomNow / anchor.zoom)
}

/**
 * Tilt of the phone around the lens axis, in degrees (0 = upright). Null when the phone points
 * almost straight up or down, where the horizon means nothing.
 */
fun rollDegrees(rotation: FloatArray): Float? {
    val ux = rotation[6]
    val uy = rotation[7]
    if (sqrt(ux * ux + uy * uy) < 0.3f) return null
    return Math.toDegrees(atan2(ux, uy).toDouble()).toFloat()
}

fun guide(box: Box?, zoomNow: Float, zoomGoal: Float, maxZoom: Float, rollDeg: Float?): GuideState {
    if (box == null) return GuideState(Hint.LOST, false, zoomGoal)
    val dx = box.cx - 0.5f
    val dy = box.cy - 0.5f
    if (abs(dx) > POSITION_TOLERANCE || abs(dy) > POSITION_TOLERANCE) {
        val hint = if (abs(dx) >= abs(dy)) {
            if (dx > 0) Hint.TURN_RIGHT else Hint.TURN_LEFT
        } else {
            if (dy > 0) Hint.TILT_DOWN else Hint.TILT_UP
        }
        return GuideState(hint, false, zoomGoal)
    }
    val reachable = minOf(zoomGoal, maxZoom)
    if (zoomNow < reachable * (1f - ZOOM_TOLERANCE)) return GuideState(Hint.ZOOM_IN, false, reachable)
    if (zoomNow > reachable * (1f + ZOOM_TOLERANCE)) return GuideState(Hint.ZOOM_OUT, false, reachable)
    if (zoomGoal > maxZoom * (1f + ZOOM_TOLERANCE)) return GuideState(Hint.GET_CLOSER, false, reachable)
    if (rollDeg != null && abs(rollDeg) > LEVEL_TOLERANCE_DEG) return GuideState(Hint.LEVEL, false, reachable)
    return GuideState(Hint.READY, true, reachable)
}

/** Frame drawn by hand between two corners (fractions of the viewfinder). */
fun boxFromDrag(x0: Float, y0: Float, x1: Float, y1: Float): Box {
    val size = maxOf(abs(x1 - x0), abs(y1 - y0)).coerceIn(MIN_BOX_SIZE, 1f)
    val half = size / 2f
    val cx = ((x0 + x1) / 2f).coerceIn(half, 1f - half)
    val cy = ((y0 + y1) / 2f).coerceIn(half, 1f - half)
    return Box(cx, cy, size)
}

const val MIN_BOX_SIZE = 0.15f

private fun multiply(m: FloatArray, v: FloatArray) = floatArrayOf(
    m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
    m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
    m[6] * v[0] + m[7] * v[1] + m[8] * v[2],
)

private fun multiplyTransposed(m: FloatArray, v: FloatArray) = floatArrayOf(
    m[0] * v[0] + m[3] * v[1] + m[6] * v[2],
    m[1] * v[0] + m[4] * v[1] + m[7] * v[2],
    m[2] * v[0] + m[5] * v[1] + m[8] * v[2],
)
