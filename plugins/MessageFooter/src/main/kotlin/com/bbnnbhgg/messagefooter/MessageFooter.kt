package com.bbnnbhgg.messagefooter

import android.content.Context
import com.aliucord.annotations.AliucordPlugin
import com.aliucord.api.CommandsAPI
import com.aliucord.entities.Plugin

// Aliucord Plugin annotation. Must be present on the main class of your plugin
// Plugin class. Must extend Plugin and override start and stop
// Learn more: https://github.com/Aliucord/documentation/blob/main/plugin-dev/1_introduction.md#basic-plugin-structure
@AliucordPlugin(
    requiresRestart = false, // Whether your plugin requires a restart after being installed/updated
)
@Suppress("unused")
class MessageFooter : Plugin() {
    override fun start(context: Context) {
        // TODO: Add your plugin logic here.
        // Typical approach: patch Discord classes with `patcher.after<...>` / `patcher.before<...>`
        // to inject extra info into the message footer.
        // See the Aliucord plugins-template examples for patching/command patterns:
        // https://github.com/Aliucord/plugins-template

        // Placeholder command so the plugin visibly does something once installed.
        commands.registerCommand(
            "messagefooter",
            "Check that the MessageFooter plugin is running",
        ) {
            CommandsAPI.CommandResult(
                "MessageFooter is running ✅",
                null, // List of embeds
                false, // Whether to send visible for everyone
            )
        }
    }

    override fun stop(context: Context) {
        // Remove all patches
        patcher.unpatchAll()
    }
}
