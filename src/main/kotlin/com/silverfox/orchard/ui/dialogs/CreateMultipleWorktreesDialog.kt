package com.silverfox.orchard.ui.dialogs

import com.silverfox.orchard.services.WorktreeManager
import com.silverfox.orchard.settings.WorktreeSettings
import com.silverfox.orchard.util.Background
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import javax.swing.JComponent

/** Dialog to create many worktrees at once, one branch name per line. */
class CreateMultipleWorktreesDialog(
    private val project: Project,
) : DialogWrapper(project, true) {

    private val settings = WorktreeSettings.getInstance(project).state

    private val branchesArea = JBTextArea(8, 36).apply {
        lineWrap = false
        toolTipText = "One branch name per line"
    }
    private val baseBranchField = JBTextField(settings.defaultBaseBranch ?: "main", 30)
    private var createBranch: Boolean = settings.createBranchByDefault
    private var openInNewWindows: Boolean = false

    init {
        title = "Create Multiple Worktrees"
        init()
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Branch names (one per line):") {}
        row {
            cell(branchesArea).comment("e.g. feature-auth, bugfix-login, experiment-new-ui")
        }
        row("Base branch:") {
            cell(baseBranchField)
        }
        row {
            checkBox("Create new branches from base")
                .bindSelected({ createBranch }, { createBranch = it })
        }
        row {
            checkBox("Open all in new windows")
                .bindSelected({ openInNewWindows }, { openInNewWindows = it })
        }
    }

    override fun doValidate(): ValidationInfo? {
        val names = branchNames()
        if (names.isEmpty()) return ValidationInfo("Enter at least one branch name.", branchesArea)
        val bad = names.filter { it.any(Char::isWhitespace) }
        if (bad.isNotEmpty()) {
            return ValidationInfo("Branch names cannot contain spaces: ${bad.joinToString(", ")}", branchesArea)
        }
        if (baseBranchField.text.trim().isEmpty()) {
            return ValidationInfo("Base branch cannot be empty.", baseBranchField)
        }
        return null
    }

    override fun doOKAction() {
        val names = branchNames()
        val base = baseBranchField.text.trim()
        val create = createBranch
        val open = openInNewWindows
        val manager = WorktreeManager.getInstance(project)

        Background.run(
            project = project,
            title = "Creating ${names.size} worktrees",
            work = { manager.createMultiple(names, base, create) },
            onDone = { result ->
                result
                    .onOk { created -> if (open) created.forEach(manager::openInNewWindow) }
                    .onErr { Messages.showErrorDialog(project, it, "Create Worktrees Failed") }
            },
        )
        super.doOKAction()
    }

    private fun branchNames(): List<String> =
        branchesArea.text.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}
