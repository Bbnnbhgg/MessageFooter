import com.android.build.gradle.LibraryExtension

version = "1.0.1" // Plugin version. Increment this to trigger an update
description = "Long-press a message → Translate message: dialog with Copy / Retranslate"

// The spec calls for package com.example.translatordiy — override the
// repo-wide namespace (which is derived from the project name) to match.
configure<LibraryExtension> {
    namespace = "com.example.translatordiy"
}

aliucord {
    // Changelog of your plugin
    changelog.set(
        """
        # 1.0.1
        * Fix: gtx is rate-limited (429) from mobile networks — added MyMemory
          as the working fallback (before LibreTranslate)
        # 1.0.0
        * Initial release: "Translate message" in the message long-press menu
        * Result dialog with Copy and Retranslate buttons (toast fallback)
        * Google gtx primary endpoint, LibreTranslate fallback (configurable)
        * Settings: target language, auto-translate toggle, cache controls
        * Handles rate limits (one retry), empty/attachment-only and null content
        """.trimIndent(),
    )

    // Excludes this plugin from publishing and global plugin repositories.
    // Set this to false if the plugin is unfinished
    deploy.set(false)
}
