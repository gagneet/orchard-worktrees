package com.silverfox.orchard.settings

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

/**
 * Persisted, per-project configuration. Stored by the platform as XML under
 * `.idea/gitWorktreeManager.xml` - no hand-rolled JSON, no external deps.
 */
@State(
    name = "GitWorktreeManagerSettings",
    storages = [Storage("gitWorktreeManager.xml")],
)
class WorktreeSettings : SimplePersistentStateComponent<WorktreeSettings.State>(State()) {

    class State : BaseState() {
        /** Default branch new worktrees are created from. */
        var defaultBaseBranch by string("main")

        /**
         * Directory that holds worktrees. Blank means "auto": a sibling folder
         * named `<repo>-worktrees` next to the repository root. Worktrees are
         * kept OUTSIDE the main working tree on purpose, so Git and the IDE
         * indexer never recurse into them.
         */
        var worktreeRoot by string("")

        var createBranchByDefault by property(true)
        var openInNewWindowByDefault by property(true)
        var enableNotifications by property(true)
    }

    companion object {
        fun getInstance(project: Project): WorktreeSettings = project.service()
    }
}
