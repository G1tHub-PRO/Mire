package fr.celian.mire.ai

import fr.celian.mire.guide.Box
import org.json.JSONObject

/** What the AI proposes for one scan. */
data class FramingSuggestion(
    val subject: String,
    val box: Box,
    val tip: String,
    val score: Int?,
) {
    companion object {
        const val MIN_SIZE = 0.2f

        /** Reads the model's answer: a JSON object, possibly wrapped in text or a code fence. */
        fun parse(text: String): FramingSuggestion {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            require(start >= 0 && end > start) { "Réponse de l'IA illisible" }
            val json = JSONObject(text.substring(start, end + 1))
            val frame = json.optJSONObject("cadre")
                ?: throw IllegalArgumentException("Réponse de l'IA sans cadre")
            val x = frame.optDouble("x", 0.0).toFloat()
            val y = frame.optDouble("y", 0.0).toFloat()
            val w = frame.optDouble("w", 1.0).toFloat()
            val h = frame.optDouble("h", 1.0).toFloat()
            val size = maxOf(w, h).let { if (it.isNaN()) 1f else it }.coerceIn(MIN_SIZE, 1f)
            val half = size / 2f
            val cx = (x + w / 2f).let { if (it.isNaN()) 0.5f else it }.coerceIn(half, 1f - half)
            val cy = (y + h / 2f).let { if (it.isNaN()) 0.5f else it }.coerceIn(half, 1f - half)
            val score = if (json.has("note")) json.optInt("note").coerceIn(0, 10) else null
            return FramingSuggestion(
                subject = json.optString("sujet", ""),
                box = Box(cx, cy, size),
                tip = json.optString("conseil", ""),
                score = score,
            )
        }
    }
}
