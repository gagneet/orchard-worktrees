package com.silverfox.orchard.ui.dialogs

import com.silverfox.orchard.model.WorktreeResult
import com.silverfox.orchard.services.WorktreeManager
import com.silverfox.orchard.settings.WorktreeSettings
import com.silverfox.orchard.util.Background
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.columns
import com.intellij.ui.dsl.builder.panel
import javax.swing.JComponent

/** Dialog to create a single worktree. */
class CreateWorktreeDialog(
    private val project: Project,
    private val suggestedBranch: String = "",
) : DialogWrapper(project, true) {

    private val settings = WorktreeSettings.getInstance(project).state

    private var branchName: String = suggestedBranch
    private var baseBranch: String = settings.defaultBaseBranch ?: "main"
    private var createBranch: Boolean = settings.createBranchByDefault
    private var openInNewWindow: Boolean = settings.openInNewWindowByDefault

    init {
        title = "Create Worktree"
        init()
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Branch name:") {
            textField()
                .bindText({ branchName }, { branchName = it })
                .focused()
                .columns(30)
        }
        row("Base branch:") {
            textField()
                .bindText({ baseBranch }, { baseBranch = it })
                .columns(30)
        }
        row {
            checkBox("Create new branch from base")
                .bindSelected({ createBranch }, { createBranch = it })
        }
        row {
            checkBox("Open in new window")
                .bindSelected({ openInNewWindow }, { openInNewWindow = it })
        }
    }

    override fun doValidate(): ValidationInfo? {
        val name = branchName.trim()
        if (name.isEmpty()) return ValidationInfo("Branch name cannot be empty.")
        if (name.any { it.isWhitespace() }) return ValidationInfo("Branch name cannot contain spaces.")
        if (baseBranch.trim().isEmpty()) return ValidationInfo("Base branch cannot be empty.")
        return null
    }

    override fun doOKAction() {
        val name = branchName.trim()
        val base = baseBranch.trim()
        val create = createBranch
        val open = openInNewWindow
        val manager = WorktreeManager.getInstance(project)

        Background.run(
            project = project,
            title = "Creating worktree '$name'",
            work = { manager.createWorktree(name, base, create) },
            onDone = { result ->
                result
                    .onOk { if (open) manager.openInNewWindow(it) }
                    .onErr { Messages.showErrorDialog(project, it, "Create Worktree Failed") }
            },
        )
        super.doOKAction()
    }
}
