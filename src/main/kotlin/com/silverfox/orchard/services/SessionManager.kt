package com.silverfox.orchard.services

import com.silverfox.orchard.model.WorktreeResult
import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.util.xmlb.annotations.XCollection

/**
 * A "session" is a named set of branches you want checked out as worktrees at
 * once - e.g. "auth-spike" = [experiment-oauth2, experiment-jwt, control-main].
 * Restoring a session recreates every worktree in it.
 *
 * Persisted as XML via the platform, so no Gson / manual file IO.
 */
@State(
    name = "GitWorktreeManagerSessions",
    storages = [Storage("gitWorktreeManagerSessions.xml")],
)
class SessionManager : SimplePersistentStateComponent<SessionManager.State>(State()) {

    class State : BaseState() {
        @get:XCollection(style = XCollection.Style.v2)
        val sessions by list<SessionEntry>()
    }

    class SessionEntry : BaseState() {
        var name by string("")
        var description by string("")
        @get:XCollection(style = XCollection.Style.v2)
        val branches by list<String>()
        var createdAtEpoch by property(0L)
        var lastUsedEpoch by property(0L)
    }

    companion object {
        fun getInstance(project: Project): SessionManager = project.service()
    }

    fun all(): List<SessionEntry> = state.sessions.sortedByDescending { it.lastUsedEpoch }

    fun count(): Int = state.sessions.size

    fun exists(name: String): Boolean = state.sessions.any { it.name.equals(name, ignoreCase = true) }

    fun save(name: String, description: String, branches: List<String>) {
        val now = System.currentTimeMillis()
        val existing = state.sessions.firstOrNull { it.name.equals(name, ignoreCase = true) }
        val entry = existing ?: SessionEntry().also { state.sessions.add(it) }
        entry.name = name
        entry.description = description
        entry.branches.clear()
        entry.branches.addAll(branches)
        if (entry.createdAtEpoch == 0L) entry.createdAtEpoch = now
        entry.lastUsedEpoch = now
        state.intIncrementModificationCount()
    }

    fun delete(name: String) {
        state.sessions.removeAll { it.name.equals(name, ignoreCase = true) }
        state.intIncrementModificationCount()
    }

    /**
     * Recreates all worktrees in a session (blocking; call off-EDT).
     */
    fun restore(
        project: Project,
        sessionName: String,
        baseBranch: String,
        createBranch: Boolean,
    ): WorktreeResult<Int> {
        val entry = state.sessions.firstOrNull { it.name.equals(sessionName, ignoreCase = true) }
            ?: return WorktreeResult.Err("Session '$sessionName' not found.")

        val manager = WorktreeManager.getInstance(project)
        val result = manager.createMultiple(entry.branches.toList(), baseBranch, createBranch)

        entry.lastUsedEpoch = System.currentTimeMillis()
        state.intIncrementModificationCount()

        return when (result) {
            is WorktreeResult.Ok -> WorktreeResult.Ok(result.value.size)
            is WorktreeResult.Err -> result
        }
    }
}
