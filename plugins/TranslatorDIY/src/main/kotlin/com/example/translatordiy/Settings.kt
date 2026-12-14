package com.example.translatordiy

import android.view.View
import android.widget.TextView
import com.aliucord.Utils
import com.aliucord.api.SettingsAPI
import com.aliucord.fragments.SettingsPage
import com.aliucord.views.Button
import com.aliucord.views.TextInput

/**
 * TranslatorDIY settings page:
 *  - targetLang            (string,  default "en")
 *  - libreTranslateUrl     (string,  blank = fallback disabled)
 *  - autoTranslateChannel  (boolean, default false)
 *  - Clear translation cache
 */
class Settings(private val settings: SettingsAPI) : SettingsPage() {

    override fun onViewBound(view: View?) {
        super.onViewBound(view)
        setActionBarTitle("TranslatorDIY")
        val ctx = requireContext()

        addView(
            TextView(ctx).apply {
                text = "Long-press a message → \"Translate message\".\n" +
                    "Primary: Google gtx · Fallback: LibreTranslate\n" +
                    "Translations are cached per message."
                textSize = 13f
            },
        )

        // --- target language -------------------------------------------
        val langInput = TextInput(ctx, "Target language code (default: en)")
        langInput.editText.setText(settings.getString("targetLang", "en"))
        langInput.editText.maxLines = 1
        addView(langInput)
        addView(
            Button(ctx).apply {
                text = "Save target language"
                setOnClickListener {
                    val value = langInput.editText.text.toString().trim()
                    if (!value.matches(Regex("[a-zA-Z-]{1,10}"))) {
                        Utils.showToast("Invalid code — try en, ms, ja, zh-CN…")
                        return@setOnClickListener
                    }
                    settings.setString("targetLang", value)
                    Utils.showToast("Saved — translating to: $value")
                }
            },
        )

        // --- LibreTranslate fallback ------------------------------------
        val urlInput = TextInput(ctx, "LibreTranslate URL (fallback, blank = off)")
        urlInput.editText.setText(settings.getString("libreTranslateUrl", ""))
        addView(urlInput)
        addView(
            Button(ctx).apply {
                text = "Save fallback URL"
                setOnClickListener {
                    val value = urlInput.editText.text.toString().trim()
                    if (value.isNotEmpty() && !value.startsWith("http")) {
                        Utils.showToast("URL must start with http(s)://")
                        return@setOnClickListener
                    }
                    settings.setString("libreTranslateUrl", value)
                    Utils.showToast(if (value.isEmpty()) "Fallback disabled" else "Fallback saved")
                }
            },
        )

        // --- auto-translate toggle --------------------------------------
        val autoBtn = Button(ctx)
        fun refreshAuto() {
            val on = settings.getBool("autoTranslateChannel", false)
            autoBtn.text = if (on) {
                "Auto-translate incoming: ON — tap to disable"
            } else {
                "Auto-translate incoming: OFF — tap to enable"
            }
        }
        refreshAuto()
        autoBtn.setOnClickListener {
            settings.setBool("autoTranslateChannel", !settings.getBool("autoTranslateChannel", false))
            refreshAuto()
        }
        addView(autoBtn)

        // --- cache -------------------------------------------------------
        addView(
            Button(ctx).apply {
                text = "Clear translation cache"
                setOnClickListener {
                    val size = TranslatorDIY.cache.size
                    TranslatorDIY.cache.clear()
                    Utils.showToast("Cache cleared ($size entries)")
                }
            },
        )
    }
}
