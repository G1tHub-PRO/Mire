package fr.celian.mire.edit

/**
 * 4×5 colour matrices in Android's ColorMatrix layout (rows R, G, B, A; values 0..255).
 * Pure Kotlin so the looks can be unit-tested.
 */
object ColorMath {
    fun identity() = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    fun gain(r: Float, g: Float, b: Float) = floatArrayOf(
        r, 0f, 0f, 0f, 0f,
        0f, g, 0f, 0f, 0f,
        0f, 0f, b, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    fun offset(r: Float, g: Float, b: Float) = floatArrayOf(
        1f, 0f, 0f, 0f, r,
        0f, 1f, 0f, 0f, g,
        0f, 0f, 1f, 0f, b,
        0f, 0f, 0f, 1f, 0f,
    )

    /** Contrast around mid-grey. */
    fun contrast(c: Float): FloatArray {
        val o = 128f * (1f - c)
        return floatArrayOf(
            c, 0f, 0f, 0f, o,
            0f, c, 0f, 0f, o,
            0f, 0f, c, 0f, o,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    fun saturation(s: Float): FloatArray {
        val lr = 0.2126f * (1f - s)
        val lg = 0.7152f * (1f - s)
        val lb = 0.0722f * (1f - s)
        return floatArrayOf(
            lr + s, lg, lb, 0f, 0f,
            lr, lg + s, lb, 0f, 0f,
            lr, lg, lb + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** Lifts the blacks and softens the whites, like faded film. */
    fun fade(amount: Float): FloatArray {
        val lift = 255f * amount * 0.35f
        val scale = 1f - amount * 0.5f
        return concat(gain(scale, scale, scale), offset(lift, lift, lift))
    }

    /** Matrix that applies [first], then [then]. */
    fun concat(first: FloatArray, then: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (row in 0 until 4) {
            for (col in 0 until 5) {
                var v = if (col == 4) then[row * 5 + 4] else 0f
                for (k in 0 until 4) v += then[row * 5 + k] * first[k * 5 + col]
                out[row * 5 + col] = v
            }
        }
        return out
    }

    fun chain(vararg ms: FloatArray): FloatArray = ms.fold(identity()) { acc, m -> concat(acc, m) }

    /** Mix between no change (t = 0) and [m] (t = 1). */
    fun blend(m: FloatArray, t: Float): FloatArray {
        val id = identity()
        return FloatArray(20) { id[it] + (m[it] - id[it]) * t }
    }

    /** Applies [m] to one colour (r, g, b in 0..255), clamped like Android does. */
    fun apply(m: FloatArray, rgb: FloatArray): FloatArray = FloatArray(3) { row ->
        (m[row * 5] * rgb[0] + m[row * 5 + 1] * rgb[1] + m[row * 5 + 2] * rgb[2] + m[row * 5 + 3] * 255f + m[row * 5 + 4])
            .coerceIn(0f, 255f)
    }
}
