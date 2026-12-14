# Security & Safe Plugin Testing

Aliucord plugins are **`classes.dex` executed in-process with your Discord
session**. A plugin can read your token, your DMs, and everything else the app
can touch. Treat installing a plugin like running an executable someone sent
you — because that's what it is.

## The four rules

### ❌ "Decompile this plugin and fix the NoSuchMethodError"

A `NoSuchMethodError` almost always means the plugin targets a **different
Discord/Aliucord version** than the one you're running. Patching a closed
binary:

- fixes one crash while the rest of the binary stays mismatched,
- breaks again on the next update, and
- redistributing someone else's patched binary steps on the author's work.

**✅ Instead:** check the plugin's `minimumDiscordVersion` against yours, ask
the author for an update, or build from source. `MessageFooter` is built from
source in this repo — CI proves on every push that it compiles against the
current API.

### ❌ "Test this plugin from a random Discord link I found"

A zip from a random message is unattributable code. Malicious plugins are
usually distributed exactly that way — in DMs, in "free nitro" servers, in
screenshot comments.

**✅ Instead:** only install zips whose origin you can trace:

1. source code you can read, in a repo you trust, **and**
2. a build produced by that repo's own CI (the `MessageFooter-plugin`
   artifact on this repo's Actions page), **and**
3. ideally, a release attached to a tagged commit.

If any link in that chain is missing, don't install it.

### ❌ "Run this plugin and tell me what it does to my account"

You cannot observe your way to safety: the first thing a malicious plugin does
is exfiltrate the token quietly. By the time you notice anything "weird", it's
done — and token theft leaves no visible trace in the app.

**✅ Instead:**

1. **Static analysis first** — read the source or decompile *for inspection
   only*: grep for `Http`, `okhttp`, `URLConnection`, `token`, `base64`,
   `Runtime.exec`. Exfiltration shows up as network code with your data as
   input.
2. **Never test on your main account** — Aliucord's own guidance is to use a
   separate throwaway Discord account for plugin testing.
3. Then install and watch behavior on that account.

### ❌ "Load 50 plugins at once to see what happens"

Stacked patches on the same methods cause conflicts, ghost hooks, and crashes
you can't attribute; 50 unknown dex files multiply the attack surface; and when
something breaks you won't know which plugin did it.

**✅ Instead:** install **one plugin at a time**, test it, then add the next.
When the app breaks, you know exactly which change caused it.

## The safe pattern (this repo's pipeline)

```
source you wrote
  → GitHub Actions builds it (workflow: Build Aliucord Plugin)
  → artifact you can download and inspect (MessageFooter-plugin)
  → installed on your own phone (Shizuku / file manager)
  → tested with /messagefooter on an account you can afford to lose
```

Every link is attributable to a commit. That's the whole point: **if you can't
say where a binary came from, you can't say what it does.**

## Quick checklist before installing any plugin

- [ ] I can point to the source repo and read the code
- [ ] The zip was built by that repo's CI (not hand-packed by a stranger)
- [ ] `minimumDiscordVersion` matches my Discord/Aliucord
- [ ] I've grepped the code (or dex) for network calls and token access
- [ ] I'm testing on a throwaway account, not my main
- [ ] Installing one at a time, so breakage is attributable
