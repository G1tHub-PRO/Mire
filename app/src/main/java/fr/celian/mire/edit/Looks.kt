package fr.celian.mire.edit

/** A film-like look. Grain and vignette are 0..1. */
data class Look(
    val name: String,
    val saturation: Float = 1f,
    val contrast: Float = 1f,
    val gains: Triple<Float, Float, Float> = Triple(1f, 1f, 1f),
    val offsets: Triple<Float, Float, Float> = Triple(0f, 0f, 0f),
    val fade: Float = 0f,
    val blackAndWhite: Boolean = false,
    val grain: Float = 0f,
    val vignette: Float = 0f,
) {
    fun matrix(): FloatArray = ColorMath.chain(
        ColorMath.contrast(contrast),
        if (blackAndWhite) ColorMath.saturation(0f) else ColorMath.saturation(saturation),
        ColorMath.gain(gains.first, gains.second, gains.third),
        ColorMath.offset(offsets.first, offsets.second, offsets.third),
        ColorMath.fade(fade),
    )
}

val LOOKS = listOf(
    Look("Original"),
    Look("Doré", 1.10f, 0.95f, Triple(1.08f, 1.02f, 0.88f), Triple(6f, 2f, -4f), fade = 0.08f, grain = 0.25f, vignette = 0.25f),
    Look("Pastel", 0.85f, 0.90f, Triple(1.02f, 1.02f, 1.00f), Triple(10f, 8f, 12f), fade = 0.20f, grain = 0.20f, vignette = 0.10f),
    Look("Vif", 1.30f, 1.15f, Triple(1.03f, 1.00f, 0.97f), grain = 0.15f, vignette = 0.20f),
    Look("Brume", 0.80f, 0.85f, Triple(0.97f, 1.02f, 1.04f), Triple(4f, 8f, 10f), fade = 0.25f, grain = 0.30f, vignette = 0.15f),
    Look("Néon", 1.15f, 1.10f, Triple(1.06f, 0.98f, 1.08f), Triple(-6f, 0f, 12f), fade = 0.05f, grain = 0.30f, vignette = 0.35f),
    Look("Instant", 0.90f, 0.90f, Triple(1.04f, 1.00f, 0.94f), Triple(14f, 10f, 4f), fade = 0.22f, grain = 0.20f, vignette = 0.30f),
    Look("Lomo", 1.35f, 1.25f, Triple(1.05f, 1.03f, 0.92f), grain = 0.25f, vignette = 0.60f),
    Look("Givre", 0.75f, 1.00f, Triple(0.94f, 1.00f, 1.10f), Triple(0f, 4f, 10f), fade = 0.12f, grain = 0.15f, vignette = 0.15f),
    Look("Argent", contrast = 1.05f, fade = 0.10f, blackAndWhite = true, grain = 0.35f, vignette = 0.25f),
    Look("Charbon", contrast = 1.35f, blackAndWhite = true, grain = 0.50f, vignette = 0.40f),
)

enum class FrameStyle(val label: String) {
    NONE("Aucun"),
    WHITE("Marge"),
    POLAROID("Instantané"),
    FILM("Pellicule"),
    GALLERY("Galerie"),
}

/** Everything the editor lets you change. */
data class EditParams(
    val exposure: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val look: Int = 0,
    val intensity: Float = 1f,
    val frame: FrameStyle = FrameStyle.NONE,
) {
    val selectedLook: Look get() = LOOKS[look.coerceIn(0, LOOKS.lastIndex)]

    fun matrix(): FloatArray {
        val light = Math.pow(2.0, exposure.toDouble()).toFloat()
        return ColorMath.chain(
            ColorMath.gain(light, light, light),
            ColorMath.contrast(contrast),
            ColorMath.saturation(saturation),
            ColorMath.gain(1f + 0.12f * warmth, 1f + 0.02f * warmth, 1f - 0.12f * warmth),
            ColorMath.blend(selectedLook.matrix(), intensity),
        )
    }

    val grain: Float get() = selectedLook.grain * intensity
    val vignette: Float get() = selectedLook.vignette * intensity
}
