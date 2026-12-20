package fr.celian.mire.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

class GuidanceTest {
    private val lens = Lens(tanX = 0.5f, tanY = 0.7f)
    private val eps = 1e-4f

    private fun rotY(angle: Float): FloatArray {
        val c = cos(angle); val s = sin(angle)
        return floatArrayOf(c, 0f, s, 0f, 1f, 0f, -s, 0f, c)
    }

    @Test
    fun `frame stays put when the phone does not move`() {
        val anchor = Anchor(Box(0.3f, 0.6f, 0.5f), IDENTITY_ROTATION, 1f)
        val box = project(anchor, IDENTITY_ROTATION, 1f, lens)!!
        assertEquals(0.3f, box.cx, eps)
        assertEquals(0.6f, box.cy, eps)
        assertEquals(0.5f, box.size, eps)
    }

    @Test
    fun `zooming in doubles the frame and pushes it outwards`() {
        val anchor = Anchor(Box(0.4f, 0.5f, 0.4f), IDENTITY_ROTATION, 1f)
        val box = project(anchor, IDENTITY_ROTATION, 2f, lens)!!
        assertEquals(0.3f, box.cx, eps)
        assertEquals(0.5f, box.cy, eps)
        assertEquals(0.8f, box.size, eps)
    }

    @Test
    fun `turning the phone moves the frame the other way`() {
        val anchor = Anchor(Box(0.5f, 0.5f, 0.5f), IDENTITY_ROTATION, 1f)
        // Positive rotation about the device y axis turns the camera to the left.
        val box = project(anchor, rotY(atan(0.1f)), 1f, lens)!!
        assertEquals(0.6f, box.cx, eps)
        assertEquals(0.5f, box.cy, eps)
    }

    @Test
    fun `frame behind the camera is lost`() {
        val anchor = Anchor(Box(0.5f, 0.5f, 0.5f), IDENTITY_ROTATION, 1f)
        assertNull(project(anchor, rotY(Math.PI.toFloat()), 1f, lens))
        assertEquals(Hint.LOST, guide(null, 1f, 2f, 8f, 0f).hint)
    }

    @Test
    fun `target zoom fills the viewfinder`() {
        assertEquals(4f, Anchor(Box(0.5f, 0.5f, 0.5f), IDENTITY_ROTATION, 2f).targetZoom, eps)
    }

    @Test
    fun `ready when centred, zoomed and level`() {
        val state = guide(Box(0.51f, 0.49f, 1f), 2f, 2f, 8f, 1f)
        assertEquals(Hint.READY, state.hint)
        assertTrue(state.aligned)
    }

    @Test
    fun `position comes first, along the larger offset`() {
        assertEquals(Hint.TURN_RIGHT, guide(Box(0.7f, 0.55f, 1f), 2f, 2f, 8f, 0f).hint)
        assertEquals(Hint.TURN_LEFT, guide(Box(0.3f, 0.5f, 1f), 1f, 4f, 8f, 20f).hint)
        assertEquals(Hint.TILT_UP, guide(Box(0.52f, 0.3f, 1f), 2f, 2f, 8f, 0f).hint)
        assertEquals(Hint.TILT_DOWN, guide(Box(0.5f, 0.8f, 1f), 2f, 2f, 8f, 0f).hint)
    }

    @Test
    fun `zoom hints use the reachable zoom`() {
        val zoomIn = guide(Box(0.5f, 0.5f, 0.5f), 1f, 2f, 8f, 0f)
        assertEquals(Hint.ZOOM_IN, zoomIn.hint)
        assertEquals(2f, zoomIn.zoomGoal, eps)
        assertEquals(Hint.ZOOM_OUT, guide(Box(0.5f, 0.5f, 1.5f), 3f, 2f, 8f, 0f).hint)
        val closer = guide(Box(0.5f, 0.5f, 1f), 8f, 20f, 8f, 0f)
        assertEquals(Hint.GET_CLOSER, closer.hint)
        assertFalse(closer.aligned)
    }

    @Test
    fun `level checked last and ignored when unknown`() {
        assertEquals(Hint.LEVEL, guide(Box(0.5f, 0.5f, 1f), 2f, 2f, 8f, -5f).hint)
        assertEquals(Hint.READY, guide(Box(0.5f, 0.5f, 1f), 2f, 2f, 8f, null).hint)
    }

    @Test
    fun `roll is zero upright and unknown when flat`() {
        // Phone upright: world up is the device's y axis.
        val upright = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        assertEquals(0f, rollDegrees(upright)!!, eps)
        assertNull(rollDegrees(IDENTITY_ROTATION))
    }

    @Test
    fun `hand-drawn frame keeps proportions and stays inside`() {
        val box = boxFromDrag(0.9f, 0.9f, 1.0f, 0.95f)
        assertEquals(MIN_BOX_SIZE, box.size, eps)
        assertEquals(1f - MIN_BOX_SIZE / 2, box.cx, eps)
        val big = boxFromDrag(0.2f, 0.1f, 0.6f, 0.7f)
        assertEquals(0.6f, big.size, eps)
        assertEquals(0.4f, big.cx, eps)
        assertEquals(0.4f, big.cy, eps)
    }
}
