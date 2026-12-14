package com.bbnnbhgg.translator

import android.content.Context
import com.aliucord.Http
import com.aliucord.Utils
import com.aliucord.annotations.AliucordPlugin
import com.aliucord.api.CommandsAPI
import com.aliucord.entities.Plugin
import com.discord.api.commands.ApplicationCommandType
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Translator — DIY translation for Aliucord.
 *
 * No third-party libraries: just [Http.simpleGet] and Android's built-in
 * org.json. Command handlers run on Utils.threadPool (see CommandsAPI), so
 * blocking HTTP here is safe.
 *
 * Primary endpoint:  Google gtx (translate.googleapis.com) — best quality,
 *                    works from residential IPs (the phone).
 * Fallback:          MyMemory (api.mymemory.translated.net) — works from
 *                    anywhere, supports Autodetect source.
 */
@AliucordPlugin(
    requiresRestart = false,
)
@Suppress("unused")
class Translator : Plugin() {

    override fun start(context: Context) {
        commands.registerCommand(
            "translate",
            "Translate text (auto-detect source → target language)",
            listOf(
                Utils.createCommandOption(
                    ApplicationCommandType.STRING,
                    "text",
                    "Text to translate",
                    required = true,
                ),
                Utils.createCommandOption(
                    ApplicationCommandType.STRING,
                    "to",
                    "Target language code: en, ms, ja, zh-CN... (default en)",
                ),
            ),
        ) { ctx ->
            val text = (ctx.getString("text") ?: "").trim()
            val to = ctx.getStringOrDefault("to", "en").trim().ifEmpty { "en" }

            if (text.isEmpty()) {
                return@registerCommand CommandsAPI.CommandResult(
                    "⚠️ Nothing to translate.\nUsage: `/translate text:hello my friend to:ms`",
                    null,
                    false,
                )
            }
            if (!to.matches(Regex("[a-zA-Z-]{2,8}"))) {
                return@registerCommand CommandsAPI.CommandResult(
                    "⚠️ `$to` doesn't look like a language code.\n" +
                        "Try `en`, `ms`, `ja`, `ko`, `zh-CN`, `fr`…",
                    null,
                    false,
                )
            }

            try {
                val (translated, detected) = translate(text, to)
                val hint = if (detected != null && !detected.equals(to, true)) {
                    "\n\n`$detected → $to`"
                } else {
                    ""
                }
                CommandsAPI.CommandResult(translated + hint, null, false)
            } catch (e: Exception) {
                CommandsAPI.CommandResult(
                    "⚠️ Translation failed: ${e.message ?: e.javaClass.simpleName}",
                    null,
                    false,
                )
            }
        }
    }

    override fun stop(context: Context) {
        patcher.unpatchAll()
    }

    /** Translate [text] to [to]; returns (translatedText, detectedSourceOrNull). */
    private fun translate(text: String, to: String): Pair<String, String?> {
        // --- Primary: Google gtx ------------------------------------------
        try {
            val url = "https://translate.googleapis.com/translate_a/single" +
                "?client=gtx&sl=auto&tl=${enc(to)}&dt=t&q=${enc(text)}"
            val body = Http.simpleGet(url)
            // A successful response is a JSON array; a blocked/rate-limited one
            // is an HTML error page — hence the shape check.
            if (body.startsWith("[")) {
                val root = JSONArray(body)
                val detected = if (root.length() > 2 && !root.isNull(2)) {
                    root.optString(2, "").ifEmpty { null }
                } else {
                    null
                }
                val segments = root.getJSONArray(0)
                val sb = StringBuilder()
                for (i in 0 until segments.length()) {
                    sb.append(segments.getJSONArray(i).optString(0, ""))
                }
                val out = sb.toString()
                if (out.isNotBlank()) return out to detected
            }
        } catch (_: Exception) {
            // fall through to MyMemory
        }

        // --- Fallback: MyMemory -------------------------------------------
        val url = "https://api.mymemory.translated.net/get" +
            "?q=${enc(text)}&langpair=Autodetect|${enc(to)}"
        val obj = JSONObject(Http.simpleGet(url))
        val status = obj.optInt("responseStatus", 200)
        if (status != 200) {
            throw IllegalStateException(
                obj.optString("responseDetails", "MyMemory error $status"),
            )
        }
        val data = obj.optJSONObject("responseData")
            ?: throw IllegalStateException("empty MyMemory response")
        val out = data.optString("translatedText", "")
        if (out.isBlank() || out.startsWith("MYMEMORY WARNING")) {
            throw IllegalStateException(
                out.ifBlank { "MyMemory returned nothing (daily quota?)" },
            )
        }
        val detected = data.optString("detectedLanguage", "").ifEmpty { null }
        return out to detected
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
