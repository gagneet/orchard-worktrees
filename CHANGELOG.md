# Changelog

All notable changes to Orchard are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.1.2] - 2026-12-29

### Added
- Marketplace / IDE plugin icon (`pluginIcon.svg` with a dark-theme variant).
- `PRIVACY.md` — Orchard collects and transmits no data; linked from the listing.

## [0.1.1] - 2026-12-26

### Fixed
- Removed all use of IntelliJ internal API (`BaseState.intIncrementModificationCount()`)
  from `SessionManager`; mutating the persisted list/fields already marks the
  state dirty. Clears the Plugin Verifier's internal-API findings, which were
  reported against every supported IDE build.

### Notes
- The Plugin Verifier now reports Orchard as Compatible on all target builds.
  The newest EAP build (263) still shows one harmless "deprecated API" note for
  `OpenProjectTask.build()`; that method stays binary-stable across builds, so it
  is kept deliberately — the non-deprecated Kotlin builder is unusable because it
  binds an internal constructor whose signature changes between builds.

## [0.1.0] - 2026-12-25

Initial release.

### Added
- Create a single Git worktree from a dialog (choose branch, base branch,
  whether to create the branch, and whether to open it in a new window).
- Create multiple worktrees at once, one branch per line.
- Quick worktree seeded from the current branch.
- "Orchard" tool window (right dock) listing worktrees with a
  clean / dirty / missing status indicator, plus saved sessions. Double-click a
  worktree to open it in a new window.
- Sessions: save the current set of branches as a named session and restore
  them (recreate all their worktrees) later.
- Safe worktree removal with optional branch deletion.
- Worktree statistics (counts and on-disk size).
- Settings page under `Settings | Tools | Orchard`.

### Notes
- Worktrees are created in a sibling `<repo>-worktrees/` folder, never inside
  the working tree, so Git and the IDE indexer never recurse into them.
- Built on the IntelliJ Platform Gradle Plugin 2.x (Kotlin, JDK 21), targeting
  WebStorm / IntelliJ IDEA 2025.2+ (build 252+).

[Unreleased]: https://github.com/gagneet/orchard-worktrees/compare/v0.1.2...HEAD
[0.1.2]: https://github.com/gagneet/orchard-worktrees/compare/v0.1.1...v0.1.2
[0.1.1]: https://github.com/gagneet/orchard-worktrees/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/gagneet/orchard-worktrees/releases/tag/v0.1.0
