# Changelog

All notable changes to Orchard are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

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

[Unreleased]: https://github.com/gagneet/orchard-worktrees/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/gagneet/orchard-worktrees/releases/tag/v0.1.0
