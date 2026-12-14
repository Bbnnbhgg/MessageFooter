package com.example.translatordiy

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.aliucord.Utils
import com.aliucord.api.PatcherAPI
import com.aliucord.patcher.Hook
import com.discord.utilities.view.text.SimpleDraweeSpanTextView
import com.discord.widgets.chat.list.WidgetChatList
import com.discord.widgets.chat.list.actions.WidgetChatListActions
import com.discord.widgets.chat.list.adapter.WidgetChatListAdapterItemMessage
import com.discord.widgets.chat.list.entries.MessageEntry
import com.facebook.drawee.span.DraweeSpanStringBuilder

/**
 * All patch points for TranslatorDIY.
 *
 * Hook names were verified against the real Discord 126021 dex (the exact
 * build Aliucord compiles against): configureUI, onViewCreated, messageId,
 * processMessageText, mDraweeStringBuilder, access$getAdapter$p and
 * internalData all exist there.
 *
 * Every patch is installed defensively (try/catch): if a future Discord
 * build renames something, the plugin degrades to "menu item missing"
 * instead of crashing Aliucord. Hook callbacks are additionally wrapped
 * by [Hook] itself, which catches and logs anything they throw.
 */
object MessageMenuPatch {

    private val mainHandler = Handler(Looper.getMainLooper())

    // Unique id for the injected menu row (view ids must be positive)
    private val viewId = View.generateViewId()

    private val messageIdField = WidgetChatListActions::class.java
        .getDeclaredField("messageId").apply { isAccessible = true }

    private val draweeBuilderField = SimpleDraweeSpanTextView::class.java
        .getDeclaredField("mDraweeStringBuilder").apply { isAccessible = true }

    fun install(plugin: TranslatorDIY, patcher: PatcherAPI) {
        patchChatListCapture(plugin, patcher)
        patchMessageMenu(plugin, patcher)
        patchAutoTranslate(plugin, patcher)
    }

    // ------------------------------------------------------------------ menu

    private fun patchMessageMenu(plugin: TranslatorDIY, patcher: PatcherAPI) {
        val cls = WidgetChatListActions::class.java
        try {
            // 1) Inject our row into the menu layout when the sheet opens.
            val onViewCreated = cls.getDeclaredMethod(
                "onViewCreated", View::class.java, Bundle::class.java,
            )
            patcher.patch(onViewCreated, Hook { param ->
                val scroll = param.args[0] as? View ?: return@Hook
                val linear = (scroll as? ViewGroup)?.getChildAt(0) as? LinearLayout
                    ?: return@Hook
                if (linear.findViewById<View>(viewId) != null) return@Hook

                val messageId = messageIdField.getLong(param.thisObject)
                val item = TextView(linear.context, null, 0, menuItemStyle()).apply {
                    id = viewId
                    text = "Translate message"
                    plugin.pluginIcon?.let {
                        setCompoundDrawablesRelativeWithIntrinsicBounds(it, null, null, null)
                    }
                    setOnClickListener { v -> onTap(plugin, v.context, messageId) }
                }
                linear.addView(item)
            })
        } catch (t: Throwable) {
            plugin.logger.error("TranslatorDIY: patch onViewCreated failed", t)
        }

        try {
            // 2) Remember which message the open menu belongs to.
            val configureUI = cls.declaredMethods.first {
                it.name == "configureUI" && it.parameterTypes.size == 1
            }
            patcher.patch(configureUI, Hook { param ->
                val model = param.args[0] as WidgetChatListActions.Model
                plugin.pendingMessage = model.message
            })
        } catch (t: Throwable) {
            plugin.logger.error("TranslatorDIY: patch configureUI failed", t)
        }
    }

    /** Menu row tap: cache hit → dialog instantly, else fetch then dialog. */
    private fun onTap(plugin: TranslatorDIY, context: Context, messageId: Long) {
        val content = plugin.pendingMessage?.takeIf { it.id == messageId }?.content
        if (content.isNullOrBlank()) {
            // Empty or attachment-only message — nothing to translate (spec).
            Utils.showToast("Nothing to translate (no text in that message)")
            return
        }
        val cached = TranslatorDIY.cache[messageId]
        if (cached != null) {
            showTranslateDialog(plugin, context, messageId, content, cached)
        } else {
            fetchAndShow(plugin, context, messageId, content)
        }
    }

    /** Network on threadPool, UI on main thread; toast on failure (spec). */
    private fun fetchAndShow(
        plugin: TranslatorDIY,
        context: Context,
        messageId: Long,
        content: String,
    ) {
        Utils.threadPool.execute {
            try {
                val (translated, _) = plugin.translateText(content)
                TranslatorDIY.cache[messageId] = translated
                mainHandler.post {
                    showTranslateDialog(plugin, context, messageId, content, translated)
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    Utils.showToast(
                        "⚠️ Translation failed: ${t.message ?: t.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    /** Dialog with Copy and Retranslate buttons (spec) + Close. */
    private fun showTranslateDialog(
        plugin: TranslatorDIY,
        context: Context,
        messageId: Long,
        content: String,
        translated: String,
    ) {
        try {
            val body = TextView(context).apply {
                setPadding(48, 24, 48, 24)
                textSize = 16f
                text = translated
            }
            AlertDialog.Builder(context)
                .setTitle("Translate")
                .setView(body)
                .setPositiveButton("Copy") { _, _ ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                        as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("translation", translated))
                    Utils.showToast("Translation copied")
                }
                .setNeutralButton("Retranslate") { _, _ ->
                    // Force a fresh fetch: drop the cache entry first.
                    TranslatorDIY.cache.remove(messageId)
                    fetchAndShow(plugin, context, messageId, content)
                }
                .setNegativeButton("Close", null)
                .show()
        } catch (t: Throwable) {
            // Dialog fallback (spec): plain toast with the translation.
            plugin.logger.error("TranslatorDIY: dialog failed", t)
            Utils.showToast(translated)
        }
    }

    // ------------------------------------------------------- auto-translate

    private fun patchChatListCapture(plugin: TranslatorDIY, patcher: PatcherAPI) {
        try {
            patcher.patch(
                WidgetChatList::class.java.getDeclaredConstructor(),
                Hook { param -> plugin.chatList = param.thisObject as WidgetChatList },
            )
        } catch (t: Throwable) {
            plugin.logger.error("TranslatorDIY: capture WidgetChatList failed", t)
        }
    }

    private fun patchAutoTranslate(plugin: TranslatorDIY, patcher: PatcherAPI) {
        try {
            patcher.patch(
                WidgetChatListAdapterItemMessage::class.java,
                "processMessageText",
                arrayOf(SimpleDraweeSpanTextView::class.java, MessageEntry::class.java),
                Hook { param ->
                    val auto = plugin.settings.getBool("autoTranslateChannel", false)
                    val entry = param.args[1] as MessageEntry
                    val message = entry.message ?: return@Hook
                    val content = message.content
                    if (content.isNullOrBlank()) return@Hook

                    val cached = TranslatorDIY.cache[message.id]
                    if (cached != null) {
                        // Show the translation in place.
                        val textView = param.args[0] as SimpleDraweeSpanTextView
                        val builder = draweeBuilderField[textView] as? DraweeSpanStringBuilder
                            ?: return@Hook
                        if (applyTranslation(builder, content, cached)) {
                            textView.setDraweeSpanStringBuilder(builder)
                        }
                    } else if (auto && content.length <= 600 &&
                        TranslatorDIY.inFlight.add(message.id)
                    ) {
                        // Kick off a background fetch, then rerender.
                        val id = message.id
                        Utils.threadPool.execute {
                            try {
                                val (translated, _) = plugin.translateText(content)
                                TranslatorDIY.cache[id] = translated
                            } catch (t: Throwable) {
                                plugin.logger.error("TranslatorDIY: auto-translate failed", t)
                            } finally {
                                TranslatorDIY.inFlight.remove(id)
                            }
                            mainHandler.post { rerender(plugin, id) }
                        }
                    }
                },
            )
        } catch (t: Throwable) {
            plugin.logger.error("TranslatorDIY: patch processMessageText failed", t)
        }
    }

    /** Replace the rendered message text with the translation + small suffix. */
    private fun applyTranslation(
        builder: DraweeSpanStringBuilder,
        source: String,
        translated: String,
    ): Boolean {
        if (translated == source) return false
        val text = builder.toString()
        val start = text.indexOf(source)
        if (start < 0 || start + source.length > builder.length) return false
        builder.replace(start, start + source.length, translated)
        val end = builder.length
        builder.append(" (translated)")
        builder.setSpan(
            RelativeSizeSpan(0.75f), end, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return true
    }

    private fun rerender(plugin: TranslatorDIY, messageId: Long) {
        val list = plugin.chatList ?: return
        try {
            val adapter = WidgetChatList.`access$getAdapter$p`(list)
            val data = adapter.internalData
            for (i in data.indices) {
                val entry = data[i]
                if (entry is MessageEntry && entry.message?.id == messageId) {
                    adapter.notifyItemChanged(i)
                    return
                }
            }
        } catch (t: Throwable) {
            plugin.logger.error("TranslatorDIY: rerender failed", t)
        }
    }

    // ----------------------------------------------------------------- misc

    private fun menuItemStyle(): Int = Utils.getResId("UiKit_Settings_Item_Icon", "id")
}
