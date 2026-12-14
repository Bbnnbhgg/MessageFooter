# MessageFooter

An [Aliucord](https://github.com/Aliucord/Aliucord) plugin (Discord Android mod) built from the
[Aliucord plugins-template](https://github.com/Aliucord/plugins-template).

## Project layout

```
plugins/MessageFooter/
├── build.gradle.kts        # version, description, changelog, deploy flag
└── src/main/kotlin/com/bbnnbhgg/messagefooter/
    └── MessageFooter.kt    # plugin entry point (@AliucordPlugin class)
```

## Building

CI builds it automatically on every push, and on demand via **workflow_dispatch**
(used by the `ci-mcp` server to trigger/inspect builds from any MCP client).
Workflow: `.github/workflows/build.yml`:

```bash
./gradlew --no-daemon :plugins:MessageFooter:make
```

The built plugin zip lands in `plugins/MessageFooter/build/outputs/` and is uploaded
as the **MessageFooter-plugin** artifact on the GitHub Actions run.

Locally you need **JDK 21+** and an Android SDK.

## Installing on your phone

1. Download `MessageFooter.zip` from the Actions artifact (or the `builds` branch if you enable deploys)
2. Put it in `Android/data/com.discord/files/aliucord/plugins/` (Aliucord plugins folder)
3. Restart Discord / Aliucord and enable the plugin in Settings → Plugins

## Development

The plugin entry point is `MessageFooter.kt`. Add your patches/commands in `start()`.
See the [Aliucord plugin documentation](https://github.com/Aliucord/documentation/blob/main/plugin-dev/1_introduction.md)
and the [plugins-template](https://github.com/Aliucord/plugins-template) examples.

## License

Released into the public domain (template license). Consider adding a `LICENSE` file (GPLv3 recommended).
