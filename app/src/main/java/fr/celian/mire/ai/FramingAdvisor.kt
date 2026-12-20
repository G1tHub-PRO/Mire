package fr.celian.mire.ai

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

class AdvisorException(message: String) : Exception(message)

/** Sends the viewfinder to Claude and gets back a framing suggestion. */
class FramingAdvisor(private val apiKey: String, private val model: String) {

    suspend fun suggest(viewfinder: Bitmap): FramingSuggestion = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw AdvisorException("Ajoute ta clé API dans les réglages ⚙️")
        val jpeg = encode(viewfinder)
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 400)
            .put("system", SYSTEM_PROMPT)
            .put(
                "messages", JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "content", JSONArray()
                                .put(
                                    JSONObject()
                                        .put("type", "image")
                                        .put(
                                            "source", JSONObject()
                                                .put("type", "base64")
                                                .put("media_type", "image/jpeg")
                                                .put("data", jpeg)
                                        )
                                )
                                .put(JSONObject().put("type", "text").put("text", USER_PROMPT))
                        )
                )
            )

        val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("content-type", "application/json")
            setRequestProperty("x-api-key", apiKey.trim())
            setRequestProperty("anthropic-version", "2023-06-01")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw AdvisorException(errorMessage(code, text))

            val content = JSONObject(text).getJSONArray("content")
            val answer = buildString {
                for (i in 0 until content.length()) {
                    val part = content.getJSONObject(i)
                    if (part.optString("type") == "text") append(part.optString("text"))
                }
            }
            try {
                FramingSuggestion.parse(answer)
            } catch (e: Exception) {
                throw AdvisorException("L'IA n'a pas proposé de cadre, réessaie.")
            }
        } catch (e: java.io.IOException) {
            throw AdvisorException("Pas de connexion à l'IA. Vérifie ton réseau.")
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(bitmap: Bitmap): String {
        val scale = MAX_SIDE.toFloat() / max(bitmap.width, bitmap.height)
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun errorMessage(code: Int, body: String): String {
        val detail = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrNull()
        return when (code) {
            401 -> "Clé API refusée. Vérifie-la dans les réglages."
            404 -> "Modèle introuvable. Vérifie son nom dans les réglages."
            429 -> "Trop de scans d'un coup, attends quelques secondes."
            529, 503 -> "L'IA est surchargée, réessaie dans un instant."
            else -> "Erreur de l'IA ($code)" + (detail?.let { " : $it" } ?: "")
        }
    }

    companion object {
        const val API_URL = "https://api.anthropic.com/v1/messages"
        const val DEFAULT_MODEL = "claude-haiku-5-5"
        private const val MAX_SIDE = 1024

        private val SYSTEM_PROMPT = """
            Tu es un photographe expert en composition. Tu guides quelqu'un en direct derrière son téléphone.
            On te montre l'aperçu actuel de son viseur (format portrait 3:4).
            Trouve le meilleur cadrage possible À L'INTÉRIEUR de cette image : un rectangle aux mêmes proportions
            que l'image, que la personne obtiendra en visant et en zoomant. Pense règle des tiers, lignes
            directrices, sujet clair, horizon droit, arrière-plan épuré, lumière.
            Réponds UNIQUEMENT avec un objet JSON, sans aucun texte autour :
            {"sujet": "ce que tu cadres, 2 à 5 mots",
             "cadre": {"x": bord gauche, "y": bord haut, "w": largeur, "h": hauteur},
             "conseil": "une phrase courte en français, au tutoiement, sur la composition ou le moment de déclencher",
             "note": note entière sur 10 du cadrage actuel}
            x, y, w et h sont des fractions de l'image entre 0 et 1, avec w = h (mêmes proportions que l'image)
            et w entre 0.3 et 1. Si l'image entière est déjà le meilleur cadrage, renvoie x=0, y=0, w=1, h=1.
        """.trimIndent()

        private const val USER_PROMPT = "Voici mon viseur. Quel est le meilleur cadrage ?"
    }
}
