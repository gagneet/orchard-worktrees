# Orchard

**Plant a branch, keep your place.**

[Marketplace listing](https://plugins.jetbrains.com/plugin/37744-orchard) · [Changelog](CHANGELOG.md) · [Publishing guide](PUBLISHING.md)

Orchard is a JetBrains IDE plugin (WebStorm, IntelliJ IDEA, and other
IntelliJ-based IDEs) for managing **Git worktrees** from inside the IDE — so you
can run several branches side by side without stashing or switching. Built for
parallel, experiment-driven development.

Inspired by CLI tools like [`branchyard`](https://dev.to/sivarampg/building-branchyard-how-i-learned-to-stop-worrying-and-love-git-worktrees-3baf),
but integrated into the IDE to cut context switching.

---

## What it does (v0.1.0)

- **Create a worktree** from a dialog - pick the branch and base, optionally
  create the branch, optionally open it in a new window.
- **Create multiple worktrees** at once, one branch per line.
- **Quick worktree** seeded from your current branch.
- **Tool window** (right dock, "Orchard") listing every worktree with a
  clean / dirty / missing status indicator, plus your saved sessions.
  Double-click a worktree to open it in a new window.
- **Sessions** - save the current set of branches as a named session and
  restore them (recreate all their worktrees) later. Ideal for "spin up my
  whole experiment set again."
- **Safe removal** with an optional branch delete.
- **Statistics** - counts and on-disk size of your worktrees.
- **Settings** under `Settings | Tools | Orchard`.

Worktrees are created in a **sibling folder** next to the repository
(`<repo>-worktrees/<branch>` by default), never inside the working tree, so Git
and the IDE indexer never recurse into them. The location is configurable.

---

## Requirements

- A JetBrains IDE **2025.2+** (build 252+). To target an older IDE, lower
  `platformVersion` and `pluginSinceBuild` in `gradle.properties`.
- **JDK 21 to build.** The Gradle daemon itself must run on JDK 21. A newer JDK
  (24+) makes Gradle 8.14's Kotlin DSL fail while compiling the build scripts,
  with a cryptic error such as `IllegalArgumentException: 27`. The IDE's bundled
  JBR *is* a JDK 21 — point `JAVA_HOME` at it, or install Temurin 21. See
  [Troubleshooting the build](#troubleshooting-the-build).
- `git` on the `PATH`.

---

## Install into your IDE

1. `./gradlew buildPlugin`
2. In the IDE: **Settings | Plugins | ⚙ | Install Plugin from Disk…**
3. Choose `build/distributions/orchard-worktrees-0.1.0.zip` and restart.

---

## Build & run

```bash
# Build the installable plugin zip -> build/distributions/
./gradlew buildPlugin

# Launch a sandbox IDE with the plugin loaded (for development)
./gradlew runIde

# Static compatibility check against recommended IDEs
./gradlew verifyPlugin
```

### Point the build at your installed IDE

`gradle.properties`:

```properties
platformType = WS            # WS = WebStorm, IU = IntelliJ IDEA Ultimate
platformVersion = 2025.2.5   # set to your installed build (Help -> About)
pluginSinceBuild = 252
```

`runIde` downloads the requested IDE the first time; later runs are cached.

On Windows PowerShell, invoke the wrapper as `.\gradlew.bat buildPlugin` (PowerShell
does not run scripts from the current directory without the `.\` prefix).

### Troubleshooting the build

**`IllegalArgumentException: <number>` or a bare cryptic number as the error** —
the Gradle daemon is running on a JDK that's too new for Gradle 8.14 (it only
understands up to Java 24). Point Gradle at JDK 21 and restart the daemon:

```bash
# macOS — use the IDE's bundled JBR (a JDK 21), or Temurin 21
export JAVA_HOME="/Applications/WebStorm.app/Contents/jbr/Contents/Home"
./gradlew --stop && ./gradlew buildPlugin
```
```powershell
# Windows PowerShell — locate a JetBrains JBR automatically
$java = Get-ChildItem "C:\Program Files\JetBrains", "$env:LOCALAPPDATA\JetBrains\Toolbox\apps" `
        -Recurse -Filter java.exe -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match '\\jbr\\bin\\java\.exe$' } | Select-Object -First 1
$env:JAVA_HOME = Split-Path (Split-Path $java.FullName)
.\gradlew.bat --stop ; .\gradlew.bat buildPlugin
```

Keep a JDK 21 for building this project even if your default `java` is newer.

---

## Project layout

```
src/main/kotlin/com/silverfox/orchard/
├── model/        Worktree, WorktreeStatus, WorktreeResult, WorktreeStats
├── git/          GitCli — blocking wrapper around the git executable
├── services/     WorktreeManager (core ops), SessionManager (persisted sessions)
├── settings/     WorktreeSettings (persisted) + WorktreeConfigurable (UI)
├── ui/           Tool window + dialogs (create / multiple / sessions / stats)
├── actions/      Menu + quick actions
├── util/         Background — platform-native background-task helper
└── startup/      Populates the cache on project open
src/main/resources/
├── META-INF/plugin.xml
└── icons/worktree.svg
```

## Design notes

- **No bundled coroutines / Gson.** Background work uses the platform's
  `Task.Backgroundable` + pooled threads; state is persisted via the platform's
  `PersistentStateComponent` (XML). Bundling those libraries into a plugin
  invites classloader conflicts.
- **Git via the CLI**, not Git4Idea internals, so it works against any
  repository regardless of how the IDE indexed it. Git4Idea is used only to
  detect the repository and current branch for action availability.
- **Sequential multi-create** — `git worktree add` writes shared repository
  metadata, so creating in parallel risks index-lock contention.

## Roadmap (phase 2)

Deferred from v0.1.0 to keep the first release lean and reliable:

- Worktree templates (post-create setup, seed files).
- Usage analytics / pattern tracking.
- Performance dashboard and worktree relationship visualization.
- Keyboard shortcuts and richer status (ahead / behind).

## Contributing

Issues and pull requests are welcome. Please run `./gradlew buildPlugin` and
`./gradlew verifyPlugin` before opening a PR.

## License

[MIT](LICENSE) © Silverfox Technologies
