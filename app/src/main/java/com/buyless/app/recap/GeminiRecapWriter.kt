package com.buyless.app.recap

import android.content.Context
import com.buyless.app.split.GeminiException
import com.buyless.app.split.GeminiReceiptReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Writes the "Gemini's take" recap slide. Kept apart from the receipt reader because it sends text
 * only and its failures must never block the recap: every problem ends in null and the slide is
 * skipped, so the story plays exactly as it did before this feature.
 *
 * Answers are cached per period, together with the exact facts they were written from in their own small prefs file. Replaying a
 * recap costs no call; editing a transaction in that month changes the facts and earns a fresh one.
 * Uses the same models and key as receipt reading, so there is still only one key in local.properties.
 */
class GeminiRecapWriter(context: Context, private val apiKey: String) {

    private val cache = context.applicationContext.getSharedPreferences(CACHE_FILE, Context.MODE_PRIVATE)

    val isConfigured: Boolean get() = apiKey.isNotBlank()

    /** Cached answer for these exact facts, without touching the network. */
    fun cached(period: String, facts: String): RecapAiNote? {
        val saved = cache.getString(cacheKey(period), null) ?: return null
        val json = runCatching { JSONObject(saved) }.getOrNull() ?: return null
        // The full facts text is stored and compared, so a changed month can never reuse an old note.
        if (json.optString("facts") != facts) return null
        return RecapAiPrompt.parse(json.optString("note"))
    }

    /**
     * Cache first, then the fast model, then the stronger one if the fast answer is unusable.
     * Null on no key, no network, quota or a bad answer.
     */
    suspend fun write(period: String, facts: String): RecapAiNote? = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext null
        cached(period, facts)?.let { return@withContext it }
        val prompt = RecapAiPrompt.prompt(facts)
        for (model in listOf(GeminiReceiptReader.FAST_MODEL, GeminiReceiptReader.ACCURATE_MODEL)) {
            val text = try {
                post(model, prompt)
            } catch (e: GeminiException) {
                // No point asking the second model when the key, quota or network is the problem.
                if (e.kind == GeminiException.Kind.BAD_KEY || e.kind == GeminiException.Kind.RATE_LIMITED || e.kind == GeminiException.Kind.NO_NETWORK) {
                    return@withContext null
                }
                continue
            }
            val note = RecapAiPrompt.parse(text) ?: continue
            // Only one recap per period is kept, so the file never grows past a few KB a year.
            cache.edit().putString(cacheKey(period), JSONObject().put("facts", facts).put("note", text).toString()).apply()
            return@withContext note
        }
        null
    }

    private fun cacheKey(period: String) = "note_$period"

    /** One generateContent call with a JSON schema, so the answer is always the three fields. */
    private fun post(model: String, prompt: String): String {
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseJsonSchema", JSONObject(RecapAiPrompt.SCHEMA))
                    .put("temperature", 0.8),
            )
            .toString()
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            when (code) {
                in 200..299 -> return answerText(response)
                400 -> throw GeminiException(GeminiException.Kind.BAD_RESPONSE, "Request rejected")
                401, 403 -> throw GeminiException(GeminiException.Kind.BAD_KEY, "Gemini API key was rejected")
                429 -> throw GeminiException(GeminiException.Kind.RATE_LIMITED, "Gemini is busy or out of quota")
                else -> throw GeminiException(GeminiException.Kind.SERVER, "Gemini error $code")
            }
        } catch (e: SocketTimeoutException) {
            throw GeminiException(GeminiException.Kind.NO_NETWORK, "Gemini took too long to answer")
        } catch (e: GeminiException) {
            throw e
        } catch (e: IOException) {
            throw GeminiException(GeminiException.Kind.NO_NETWORK, "No internet connection")
        } finally {
            conn.disconnect()
        }
    }

    /** Joins the answer's text parts, skipping any "thought" parts. */
    private fun answerText(response: String): String {
        val parts = runCatching {
            JSONObject(response).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        }.getOrNull() ?: throw GeminiException(GeminiException.Kind.BAD_RESPONSE, "Empty answer from Gemini")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            sb.append(part.optString("text"))
        }
        return sb.toString()
    }

    private companion object {
        const val CACHE_FILE = "recap_ai"
    }
}
