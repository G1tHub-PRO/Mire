package fr.celian.mire.settings

import android.content.Context
import fr.celian.mire.ai.FramingAdvisor

/** Stored on the phone only. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("mire", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString("api_key", "").orEmpty()
        set(value) = prefs.edit().putString("api_key", value.trim()).apply()

    var model: String
        get() = prefs.getString("model", null)?.takeIf { it.isNotBlank() } ?: FramingAdvisor.DEFAULT_MODEL
        set(value) = prefs.edit().putString("model", value.trim()).apply()
}
