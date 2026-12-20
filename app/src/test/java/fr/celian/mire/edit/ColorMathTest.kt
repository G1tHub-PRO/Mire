package fr.celian.mire.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {
    private val eps = 1e-3f
    private val grey = floatArrayOf(100f, 100f, 100f)

    @Test
    fun `identity changes nothing`() {
        assertArrayEquals(floatArrayOf(10f, 120f, 250f), ColorMath.apply(ColorMath.identity(), floatArrayOf(10f, 120f, 250f)), eps)
    }

    @Test
    fun `concat applies the first matrix first`() {
        val m = ColorMath.concat(ColorMath.gain(2f, 2f, 2f), ColorMath.offset(10f, 10f, 10f))
        assertArrayEquals(floatArrayOf(210f, 210f, 210f), ColorMath.apply(m, grey), eps)
        val reversed = ColorMath.concat(ColorMath.offset(10f, 10f, 10f), ColorMath.gain(2f, 2f, 2f))
        assertArrayEquals(floatArrayOf(220f, 220f, 220f), ColorMath.apply(reversed, grey), eps)
    }

    @Test
    fun `blend at zero is identity and at one is the matrix`() {
        val m = ColorMath.gain(1.5f, 1f, 0.5f)
        assertArrayEquals(ColorMath.identity(), ColorMath.blend(m, 0f), eps)
        assertArrayEquals(m, ColorMath.blend(m, 1f), eps)
    }

    @Test
    fun `saturation zero gives grey and contrast keeps mid-grey`() {
        val out = ColorMath.apply(ColorMath.saturation(0f), floatArrayOf(255f, 0f, 0f))
        assertEquals(out[0], out[1], eps)
        assertEquals(out[1], out[2], eps)
        assertArrayEquals(floatArrayOf(128f, 128f, 128f), ColorMath.apply(ColorMath.contrast(1.4f), floatArrayOf(128f, 128f, 128f)), eps)
    }

    @Test
    fun `fade lifts the blacks`() {
        assertTrue(ColorMath.apply(ColorMath.fade(0.2f), floatArrayOf(0f, 0f, 0f))[0] > 10f)
    }

    @Test
    fun `default edit leaves the photo untouched`() {
        assertArrayEquals(ColorMath.identity(), EditParams().matrix(), eps)
    }

    @Test
    fun `black and white looks have no colour`() {
        LOOKS.filter { it.blackAndWhite }.forEach { look ->
            val out = ColorMath.apply(look.matrix(), floatArrayOf(200f, 60f, 30f))
            assertEquals(look.name, out[0], out[1], eps)
            assertEquals(look.name, out[1], out[2], eps)
        }
    }
}
