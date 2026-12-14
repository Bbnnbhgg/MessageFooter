version = "1.0.0" // Plugin version. Increment this to trigger an update
description = "Translate text with /translate — auto-detect, no libraries" // Plugin description that will be shown to user

aliucord {
    // Changelog of your plugin
    changelog.set(
        """
        # 1.0.0
        * Initial release: /translate command
        * Auto-detects source language, targets any language code
        * Google gtx primary endpoint with MyMemory fallback
        """.trimIndent(),
    )

    // Excludes this plugin from publishing and global plugin repositories.
    // Set this to false if the plugin is unfinished
    deploy.set(false)
}
