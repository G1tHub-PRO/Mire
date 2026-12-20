package fr.celian.mire.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FramingSuggestionTest {
    private val eps = 1e-4f

    @Test
    fun `reads a fenced JSON answer`() {
        val text = """
            Voici :
            ```json
            {"sujet": "le phare", "cadre": {"x": 0.1, "y": 0.2, "w": 0.5, "h": 0.5},
             "conseil": "Mets le phare sur le tiers gauche.", "note": 6}
            ```
        """.trimIndent()
        val s = FramingSuggestion.parse(text)
        assertEquals("le phare", s.subject)
        assertEquals(0.35f, s.box.cx, eps)
        assertEquals(0.45f, s.box.cy, eps)
        assertEquals(0.5f, s.box.size, eps)
        assertEquals("Mets le phare sur le tiers gauche.", s.tip)
        assertEquals(6, s.score)
    }

    @Test
    fun `clamps frames that leave the image`() {
        val s = FramingSuggestion.parse("""{"cadre": {"x": 0.8, "y": -0.2, "w": 0.4, "h": 0.3}}""")
        assertEquals(0.4f, s.box.size, eps)
        assertEquals(0.8f, s.box.cx, eps)
        assertEquals(0.2f, s.box.cy, eps)
        assertNull(s.score)
    }

    @Test
    fun `tiny or oversized frames are bounded`() {
        assertEquals(FramingSuggestion.MIN_SIZE, FramingSuggestion.parse("""{"cadre":{"x":0.5,"y":0.5,"w":0.01,"h":0.01}}""").box.size, eps)
        val whole = FramingSuggestion.parse("""{"cadre":{"x":0,"y":0,"w":1.4,"h":1.4},"note":14}""")
        assertEquals(1f, whole.box.size, eps)
        assertEquals(0.5f, whole.box.cx, eps)
        assertEquals(10, whole.score)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `answer without a frame is rejected`() {
        FramingSuggestion.parse("""{"sujet": "rien"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `answer without JSON is rejected`() {
        FramingSuggestion.parse("Désolé, je ne peux pas.")
    }
}
