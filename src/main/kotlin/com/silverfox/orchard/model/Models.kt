package com.silverfox.orchard.model

import java.nio.file.Path

/**
 * A single Git worktree as reported by `git worktree list --porcelain`.
 */
data class Worktree(
    val path: Path,
    val branch: String,
    val head: String,
    val isMain: Boolean,
    val isDetached: Boolean = false,
    val isLocked: Boolean = false,
    val status: WorktreeStatus = WorktreeStatus.UNKNOWN,
) {
    /** Last path segment, used as the display name. */
    val name: String get() = path.fileName?.toString() ?: path.toString()

    val displayName: String get() = if (isMain) "$name  (main)" else name
}

enum class WorktreeStatus {
    /** Working tree is clean and present on disk. */
    CLEAN,

    /** Working tree has uncommitted changes. */
    DIRTY,

    /** The directory is gone but Git still references it (prunable). */
    MISSING,

    /** Status has not been computed yet. */
    UNKNOWN,
}

/**
 * Outcome of a worktree operation. A deliberately small Result type so the UI
 * layer can branch on success/failure without exceptions crossing threads.
 */
sealed interface WorktreeResult<out T> {
    data class Ok<T>(val value: T) : WorktreeResult<T>
    data class Err(val message: String) : WorktreeResult<Nothing>

    fun onOk(block: (T) -> Unit): WorktreeResult<T> {
        if (this is Ok) block(value)
        return this
    }

    fun onErr(block: (String) -> Unit): WorktreeResult<T> {
        if (this is Err) block(message)
        return this
    }
}

/** Aggregate numbers shown in the statistics dialog. */
data class WorktreeStats(
    val totalWorktrees: Int,
    val cleanWorktrees: Int,
    val dirtyWorktrees: Int,
    val totalSessions: Int,
    val diskUsageBytes: Long,
)
