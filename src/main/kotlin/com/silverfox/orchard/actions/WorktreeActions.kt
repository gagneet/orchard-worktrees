package com.silverfox.orchard.actions

import com.silverfox.orchard.git.GitCli
import com.silverfox.orchard.services.WorktreeManager
import com.silverfox.orchard.ui.dialogs.CreateMultipleWorktreesDialog
import com.silverfox.orchard.ui.dialogs.CreateWorktreeDialog
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.wm.ToolWindowManager
import java.io.File

private fun Project.isGitRepo(): Boolean {
    val base = basePath ?: return false
    return GitCli.repositoryRoot(File(base)) != null
}

/** Create a single worktree. */
class CreateWorktreeAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project?.isGitRepo() == true
    }
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        CreateWorktreeDialog(project).show()
    }
}

/** Create several worktrees at once. */
class CreateMultipleWorktreesAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project?.isGitRepo() == true
    }
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        CreateMultipleWorktreesDialog(project).show()
    }
}

/** Reveal the Orchard tool window. */
class ManageWorktreesAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project != null
    }
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        ToolWindowManager.getInstance(project).getToolWindow("Orchard")?.activate(null)
    }
}

/** Create a worktree seeded from the current branch (quick entry point). */
class QuickCreateWorktreeAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project?.isGitRepo() == true
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val root = WorktreeManager.getInstance(project).repositoryRoot()
        if (root == null) {
            Messages.showErrorDialog(project, "This project is not inside a Git repository.", "Quick Worktree")
            return
        }
        val current = GitCli.currentBranch(root)
        val suggestion = when {
            current == null || current == "main" || current == "master" -> "feature-new"
            current.startsWith("feature/") -> current.replace("feature/", "experiment-")
            else -> "$current-experiment"
        }
        CreateWorktreeDialog(project, suggestedBranch = suggestion).show()
    }
}
