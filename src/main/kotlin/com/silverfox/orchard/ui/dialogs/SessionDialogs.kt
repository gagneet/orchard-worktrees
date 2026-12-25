package com.silverfox.orchard.ui.dialogs

import com.silverfox.orchard.services.SessionManager
import com.silverfox.orchard.services.WorktreeManager
import com.silverfox.orchard.settings.WorktreeSettings
import com.silverfox.orchard.util.Background
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.columns
import com.intellij.ui.dsl.builder.panel
import java.awt.Dimension
import javax.swing.DefaultListModel
import javax.swing.JComponent
import javax.swing.ListSelectionModel

/** Dialog to name and save the current set of (non-main) worktrees as a session. */
class SaveSessionDialog(
    private val project: Project,
    private val branchCount: Int,
) : DialogWrapper(project, true) {

    private var sessionName: String = ""
    private var description: String = ""

    init {
        title = "Save Worktree Session"
        init()
    }

    override fun createCenterPanel(): JComponent = panel {
        row {
            label("Saving $branchCount branch(es) as a reusable session.")
        }
        row("Session name:") {
            textField().bindText({ sessionName }, { sessionName = it }).focused().columns(28)
        }
        row("Description:") {
            textField().bindText({ description }, { description = it }).columns(28)
        }
    }

    override fun doValidate(): ValidationInfo? {
        val name = sessionName.trim()
        if (name.isEmpty()) return ValidationInfo("Session name cannot be empty.")
        return null
    }

    fun result(): Pair<String, String> = sessionName.trim() to description.trim()
}

/** Dialog to pick a saved session and recreate its worktrees. */
class RestoreSessionDialog(
    private val project: Project,
) : DialogWrapper(project, true) {

    private val sessions = SessionManager.getInstance(project).all()
    private val listModel = DefaultListModel<SessionManager.SessionEntry>().apply {
        sessions.forEach(::addElement)
    }
    private val list = JBList(listModel).apply {
        selectionMode = ListSelectionModel.SINGLE_SELECTION
        cellRenderer = SessionRenderer()
        if (!listModel.isEmpty) selectedIndex = 0
    }

    init {
        title = "Restore Worktree Session"
        init()
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Select a session to restore:") {}
        row {
            cell(JBScrollPane(list)).applyToComponent {
                preferredSize = Dimension(420, 220)
            }
        }
    }

    override fun doValidate(): ValidationInfo? =
        if (list.selectedValue == null) ValidationInfo("Select a session.", list) else null

    override fun doOKAction() {
        val entry = list.selectedValue ?: return
        val settings = WorktreeSettings.getInstance(project).state
        val base = settings.defaultBaseBranch ?: "main"
        val create = settings.createBranchByDefault
        val manager = SessionManager.getInstance(project)

        Background.run(
            project = project,
            title = "Restoring session '${entry.name}'",
            work = { manager.restore(project, entry.name.orEmpty(), base, create) },
            onDone = { result ->
                result
                    .onOk { count ->
                        WorktreeManager.getInstance(project).refresh()
                        Messages.showInfoMessage(
                            project,
                            "Restored $count worktree(s) from '${entry.name}'.",
                            "Session Restored",
                        )
                    }
                    .onErr { Messages.showErrorDialog(project, it, "Restore Session Failed") }
            },
        )
        super.doOKAction()
    }

    private class SessionRenderer : javax.swing.DefaultListCellRenderer() {
        override fun getListCellRendererComponent(
            list: javax.swing.JList<*>?,
            value: Any?,
            index: Int,
            isSelected: Boolean,
            cellHasFocus: Boolean,
        ): java.awt.Component {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus)
            if (value is SessionManager.SessionEntry) {
                text = "${value.name}  (${value.branches.size} branch${if (value.branches.size == 1) "" else "es"})"
                toolTipText = buildString {
                    append("<html><b>").append(value.name).append("</b><br/>")
                    if (!value.description.isNullOrBlank()) append(value.description.orEmpty()).append("<br/>")
                    append("Branches: ").append(value.branches.joinToString(", "))
                    append("</html>")
                }
            }
            return this
        }
    }
}
