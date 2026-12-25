# Publishing Orchard to the JetBrains Marketplace

Marketplace listing: https://plugins.jetbrains.com/plugin/37744-orchard

For personal use you don't need the Marketplace at all — build the zip and use
**Settings | Plugins | ⚙ | Install Plugin from Disk**. The steps below are for
public distribution with automatic updates.

## One-time setup

1. Sign in at [plugins.jetbrains.com](https://plugins.jetbrains.com) with your
   JetBrains account and accept the vendor agreement.
2. Decide on a vendor (here: Silverfox Technologies).

## Release checklist

1. Bump `pluginVersion` in `gradle.properties` and add a matching section to
   [CHANGELOG.md](CHANGELOG.md).
2. Build and verify (on **JDK 21** — see the README):
   ```bash
   ./gradlew clean buildPlugin
   ./gradlew verifyPlugin
   ```
   Fix anything the Plugin Verifier reports; the Marketplace runs the same checks.
3. Tag the release and push the tag:
   ```bash
   git tag -a vX.Y.Z -m "Orchard vX.Y.Z"
   git push origin vX.Y.Z
   ```

## First version — manual upload

The first version of a new plugin must be uploaded through the web UI:

1. On the plugin page, choose **Upload Update** and select
   `build/distributions/orchard-worktrees-X.Y.Z.zip`.
2. The version goes into **moderation**; results are emailed (typically a few
   business days for a brand-new plugin).
3. While waiting, fill in the listing's remaining fields: screenshots
   (1200×760+), Getting Started, Documentation URL, and Bugtracker.

## Later versions — automated

Once the plugin exists, new versions can publish straight from Gradle:

```bash
export PUBLISH_TOKEN=<marketplace-permanent-token>
# optional signing:
export CERTIFICATE_CHAIN=...; export PRIVATE_KEY=...; export PRIVATE_KEY_PASSWORD=...
./gradlew publishPlugin
```

`build.gradle.kts` already wires `publishPlugin` (reads `PUBLISH_TOKEN`) and
`signPlugin` (reads the certificate/key env vars).

## Listing fields worth completing

- **Screenshots** — the Orchard tool window and the Create Worktree dialog.
- **Getting Started** — install + the create/sessions workflow.
- **Documentation URL** — this repository's README.
- **Bugtracker** — the repository's Issues page.
- **A 40×40 `META-INF/pluginIcon.svg`** — shown on the Marketplace card
  (currently only the tool-window icon ships).
