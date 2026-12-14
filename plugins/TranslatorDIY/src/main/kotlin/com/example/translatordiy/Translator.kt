package com.example.translatordiy

import com.aliucord.Http
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** Thrown when both translation backends fail; message is user-facing. */
class TranslationException(message: String) : Exception(message)

/**
 * Translate [text] to the configured target language.
 *
 * Primary:  Google gtx (`translate.googleapis.com`) — one retry after a
 *           delay when the response is rate-limited or malformed (HTTP 429
 *           surfaces as a non-JSON body on this endpoint).
 * Fallback: LibreTranslate `POST /translate` — used when configured in
 *           settings and gtx failed.
 *
 * Returns (translatedText, detectedSourceLanguageOrNull).
 * Runs blocking HTTP — call from Utils.threadPool, never the main thread.
 */
fun TranslatorDIY.translateText(text: String): Pair<String, String?> {
    val to = settings.getString("targetLang", "en")?.trim()?.ifEmpty { "en" } ?: "en"

    // --- Primary: Google gtx, single retry + delay -------------------------
    var lastError: String? = null
    repeat(2) { attempt ->
        try {
            val url = "https://translate.googleapis.com/translate_a/single" +
                "?client=gtx&sl=auto&tl=${enc(to)}&dt=t&q=${enc(text)}"
            val body = Http.simpleGet(url)
            // Success is a JSON array; a rate-limited/blocked response is an
            // HTML error page — hence the shape check.
            if (body.startsWith("[")) {
                val root = JSONArray(body)
                val detected = if (root.length() > 2 && !root.isNull(2)) {
                    root.optString(2, "").ifEmpty { null }
                } else {
                    null
                }
                val segments = root.getJSONArray(0)
                val out = StringBuilder()
                for (i in 0 until segments.length()) {
                    out.append(segments.getJSONArray(i).optString(0, ""))
                }
                val translated = out.toString()
                if (translated.isNotBlank()) return translated to detected
                lastError = "gtx returned an empty translation"
            } else {
                lastError = "gtx rate-limited or blocked (non-JSON response)"
            }
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
        }
        if (attempt == 0) Thread.sleep(1_500) // single retry + delay (spec)
    }

    // --- Fallback2: MyMemory (works from the phone's networks; gtx is
    // frequently rate-limited429 from residential/mobile IPs) --------------
    try {
        val url = "https://api.mymemory.translated.net/get" +
            "?q=${enc(text)}&langpair=Autodetect|${enc(to)}"
        val obj = JSONObject(Http.simpleGet(url))
        val status = obj.optInt("responseStatus", 200)
        if (status == 200) {
            val data = obj.optJSONObject("responseData")
            val translated = data?.optString("translatedText", "") ?: ""
            if (translated.isNotBlank() && !translated.startsWith("MYMEMORY WARNING")) {
                val detected = data?.optString("detectedLanguage", "")?.ifEmpty { null }
                return translated to detected
            }
            lastError = translated.ifBlank { "MyMemory returned nothing (daily quota?)" }
        } else {
            lastError = obj.optString("responseDetails", "MyMemory error $status")
        }
    } catch (e: Exception) {
        lastError = "MyMemory: ${e.message ?: e.javaClass.simpleName}"
    }

    // --- Fallback3: LibreTranslate (if configured) -------------------------
    val ltBase = settings.getString("libreTranslateUrl", "")?.trim()?.trimEnd('/') ?: ""
    if (ltBase.isNotEmpty()) {
        try {
            val payload = JSONObject()
                .put("q", text)
                .put("source", "auto")
                .put("target", to)
                .put("format", "text")
            val resp = Http.Request("$ltBase/translate", "POST")
                .setHeader("Content-Type", "application/json")
                .setHeader("Accept", "application/json")
                .executeWithBody(payload.toString())
            if (resp.ok()) {
                val translated = JSONObject(resp.text())
                    .optString("translatedText", "")
                if (translated.isNotBlank()) return translated to null
                lastError = "LibreTranslate returned an empty translation"
            } else {
                lastError = "LibreTranslate HTTP ${resp.statusCode}"
            }
        } catch (e: Exception) {
            lastError = "LibreTranslate: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    throw TranslationException(lastError ?: "translation failed")
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
