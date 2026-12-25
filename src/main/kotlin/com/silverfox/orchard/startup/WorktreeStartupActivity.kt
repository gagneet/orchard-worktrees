package com.silverfox.orchard.startup

import com.silverfox.orchard.services.WorktreeManager
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity

/**
 * On project open, populate the worktree cache in the background so the tool
 * window has data the first time it is shown.
 */
class WorktreeStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        ApplicationManager.getApplication().executeOnPooledThread {
            runCatching { WorktreeManager.getInstance(project).refresh() }
        }
    }
}
