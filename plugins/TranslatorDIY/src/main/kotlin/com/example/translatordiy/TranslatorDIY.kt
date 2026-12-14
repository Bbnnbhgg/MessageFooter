package com.example.translatordiy

import android.content.Context
import android.graphics.drawable.Drawable
import com.aliucord.Utils
import com.aliucord.annotations.AliucordPlugin
import com.aliucord.entities.Plugin
import com.discord.models.message.Message
import com.discord.widgets.chat.list.WidgetChatList

/**
 * TranslatorDIY — translate chat messages from the message long-press menu.
 *
 * Flow: long-press message → "Translate message" → background fetch
 * (Google gtx, LibreTranslate fallback) → dialog with Copy / Retranslate.
 * Results are cached per message id ([TranslatorDIY.cache]).
 *
 * When the `autoTranslateChannel` setting is on, incoming messages are also
 * translated in place automatically (see [MessageMenuPatch]).
 */
@AliucordPlugin(requiresRestart = false)
@Suppress("unused")
class TranslatorDIY : Plugin() {

    /** Icon shown next to the menu item; initialised in [start]. */
    var pluginIcon: Drawable? = null

    /** Chat list captured from the WidgetChatList constructor (auto rerender). */
    @Volatile
    var chatList: WidgetChatList? = null

    /**
     * The message backing the currently open long-press menu. Set by the
     * configureUI hook, read when the menu item is tapped.
     */
    @Volatile
    var pendingMessage: Message? = null

    init {
        settingsTab = SettingsTab(Settings::class.java).withArgs(settings)
    }

    override fun start(context: Context) {
        val iconId = Utils.getResId("ic_locale_24dp", "drawable")
        pluginIcon = if (iconId != 0) context.getDrawable(iconId) else null
        // `patcher` is protected — must be handed over from inside the class
        MessageMenuPatch.install(this, patcher)
    }

    override fun stop(context: Context) {
        patcher.unpatchAll()
        cache.clear()
    }

    companion object {
        /** Spec: results cached in a HashMap keyed by message id. */
        val cache = HashMap<Long, String>()

        /** Message ids with an auto-translate fetch in flight (thread-safe). */
        val inFlight: MutableSet<Long> = java.util.Collections.newSetFromMap(
            java.util.concurrent.ConcurrentHashMap(),
        )
    }
}
