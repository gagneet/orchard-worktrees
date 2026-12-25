package com.silverfox.orchard.ui

import com.silverfox.orchard.model.Worktree
import com.silverfox.orchard.model.WorktreeStatus
import com.silverfox.orchard.services.SessionManager
import com.silverfox.orchard.services.WorktreeManager
import com.silverfox.orchard.ui.dialogs.CreateMultipleWorktreesDialog
import com.silverfox.orchard.ui.dialogs.CreateWorktreeDialog
import com.silverfox.orchard.ui.dialogs.RestoreSessionDialog
import com.silverfox.orchard.ui.dialogs.SaveSessionDialog
import com.silverfox.orchard.ui.dialogs.WorktreeStatsDialog
import com.silverfox.orchard.util.Background
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.project.Project
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.DoubleClickListener
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil
import java.awt.event.MouseEvent
import javax.swing.JPopupMenu
import javax.swing.JMenuItem
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

class WorktreeToolWindowPanel(private val project: Project) : SimpleToolWindowPanel(true, true) {

    private val manager = WorktreeManager.getInstance(project)
    private val sessions = SessionManager.getInstance(project)

    private val root = DefaultMutableTreeNode("root")
    private val treeModel = DefaultTreeModel(root)
    private val tree = Tree(treeModel).apply {
        isRootVisible = false
        showsRootHandles = true
        cellRenderer = NodeRenderer()
    }

    // Tree node payloads --------------------------------------------------
    private sealed interface Node
    private data class Category(val title: String) : Node
    private data class WtNode(val worktree: Worktree) : Node
    private data class SessionNode(val session: SessionManager.SessionEntry) : Node

    init {
        setToolbar(buildToolbar())
        setContent(JBScrollPane(tree))
        installInteractions()
        refresh()
    }

    // ---------------------------------------------------------------------
    // Toolbar
    // ---------------------------------------------------------------------
    private fun buildToolbar(): javax.swing.JComponent {
        val group = DefaultActionGroup().apply {
            add(SimpleAction("Refresh", AllIcons.Actions.Refresh) { refresh() })
            addSeparator()
            add(SimpleAction("Create Worktree", AllIcons.General.Add) {
                CreateWorktreeDialog(project).show(); refresh()
            })
            add(SimpleAction("Create Multiple", AllIcons.Actions.AddList) {
                CreateMultipleWorktreesDialog(project).show(); refresh()
            })
            addSeparator()
            add(SimpleAction("Save Session", AllIcons.Actions.MenuSaveall) { saveSession() })
            add(SimpleAction("Restore Session", AllIcons.Actions.Download) {
                RestoreSessionDialog(project).show(); refresh()
            })
            addSeparator()
            add(SimpleAction("Statistics", AllIcons.General.InspectionsEye) { showStats() })
        }
        val toolbar = ActionManager.getInstance().createActionToolbar("GitWorktreeToolbar", group, true)
        toolbar.targetComponent = tree
        return toolbar.component
    }

    // ---------------------------------------------------------------------
    // Interactions
    // ---------------------------------------------------------------------
    private fun installInteractions() {
        object : DoubleClickListener() {
            override fun onDoubleClick(event: MouseEvent): Boolean {
                when (val payload = selectedPayload()) {
                    is WtNode -> { manager.openInNewWindow(payload.worktree); return true }
                    is SessionNode -> { RestoreSessionDialog(project).show(); refresh(); return true }
                    else -> return false
                }
            }
        }.installOn(tree)

        tree.componentPopupMenu = JPopupMenu().apply {
            add(JMenuItem("Open in New Window").apply {
                addActionListener { (selectedPayload() as? WtNode)?.let { manager.openInNewWindow(it.worktree) } }
            })
            add(JMenuItem("Check Status").apply {
                addActionListener { (selectedPayload() as? WtNode)?.let { refreshStatus(it.worktree) } }
            })
            add(JMenuItem("Remove Worktree…").apply {
                addActionListener { (selectedPayload() as? WtNode)?.let { removeWorktree(it.worktree) } }
            })
        }
    }

    private fun selectedPayload(): Node? {
        val node = tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return null
        return node.userObject as? Node
    }

    // ---------------------------------------------------------------------
    // Operations
    // ---------------------------------------------------------------------
    private fun refresh() {
        Background.run(
            project = project,
            title = "Refreshing worktrees",
            work = { manager.refresh() },
            onDone = { rebuildTree() },
        )
    }

    private fun refreshStatus(worktree: Worktree) {
        Background.run(
            project = project,
            title = "Checking status of '${worktree.name}'",
            work = { manager.computeStatus(worktree) },
            onDone = { refresh() },
        )
    }

    private fun removeWorktree(worktree: Worktree) {
        if (worktree.isMain) {
            Messages.showInfoMessage(project, "The main worktree cannot be removed.", "Remove Worktree")
            return
        }
        val choice = Messages.showYesNoCancelDialog(
            project,
            "Remove worktree '${worktree.name}' (branch '${worktree.branch}')?",
            "Remove Worktree",
            "Remove & Delete Branch",
            "Remove Only",
            Messages.getCancelButton(),
            Messages.getQuestionIcon(),
        )
        if (choice == Messages.CANCEL) return
        val deleteBranch = choice == Messages.YES

        Background.run(
            project = project,
            title = "Removing worktree '${worktree.name}'",
            work = { manager.removeWorktree(worktree, deleteBranch = deleteBranch, force = false) },
            onDone = { result ->
                result.onErr { Messages.showErrorDialog(project, it, "Remove Worktree Failed") }
                refresh()
            },
        )
    }

    private fun saveSession() {
        val branches = manager.cached().filter { !it.isMain }.map { it.branch }
        if (branches.isEmpty()) {
            Messages.showInfoMessage(project, "No non-main worktrees to save.", "Save Session")
            return
        }
        val dialog = SaveSessionDialog(project, branches.size)
        if (dialog.showAndGet()) {
            val (name, description) = dialog.result()
            sessions.save(name, description, branches)
            rebuildTree()
        }
    }

    private fun showStats() {
        Background.run(
            project = project,
            title = "Computing statistics",
            work = { manager.computeStats() },
            onDone = { WorktreeStatsDialog(project, it).show() },
        )
    }

    // ---------------------------------------------------------------------
    // Tree rendering
    // ---------------------------------------------------------------------
    private fun rebuildTree() {
        root.removeAllChildren()

        val worktreesCategory = DefaultMutableTreeNode(Category("Worktrees"))
        manager.cached().forEach { worktreesCategory.add(DefaultMutableTreeNode(WtNode(it))) }
        root.add(worktreesCategory)

        val sessionsCategory = DefaultMutableTreeNode(Category("Sessions"))
        sessions.all().forEach { sessionsCategory.add(DefaultMutableTreeNode(SessionNode(it))) }
        root.add(sessionsCategory)

        treeModel.reload()
        TreeUtil.expandAll(tree)
    }

    private inner class NodeRenderer : ColoredTreeCellRenderer() {
        override fun customizeCellRenderer(
            tree: JTree,
            value: Any?,
            selected: Boolean,
            expanded: Boolean,
            leaf: Boolean,
            row: Int,
            hasFocus: Boolean,
        ) {
            val node = value as? DefaultMutableTreeNode ?: return
            when (val payload = node.userObject) {
                is Category -> {
                    icon = AllIcons.Nodes.Folder
                    append(payload.title, SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                }
                is WtNode -> {
                    val wt = payload.worktree
                    icon = when (wt.status) {
                        WorktreeStatus.CLEAN -> AllIcons.RunConfigurations.TestPassed
                        WorktreeStatus.DIRTY -> AllIcons.General.Modified
                        WorktreeStatus.MISSING -> AllIcons.RunConfigurations.TestError
                        WorktreeStatus.UNKNOWN -> AllIcons.Vcs.Branch
                    }
                    append(wt.displayName)
                    append("  ${wt.branch}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                    if (wt.status == WorktreeStatus.DIRTY) {
                        append("  [modified]", SimpleTextAttributes.ERROR_ATTRIBUTES)
                    } else if (wt.status == WorktreeStatus.MISSING) {
                        append("  [missing]", SimpleTextAttributes.ERROR_ATTRIBUTES)
                    }
                }
                is SessionNode -> {
                    val s = payload.session
                    icon = AllIcons.Actions.GroupByPackage
                    append(s.name ?: "")
                    append("  ${s.branches.size} branch(es)", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                }
            }
        }
    }

    /** A toolbar action backed by a lambda. */
    private class SimpleAction(
        text: String,
        icon: javax.swing.Icon,
        private val onPerform: () -> Unit,
    ) : AnAction(text, text, icon) {
        override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT
        override fun actionPerformed(e: AnActionEvent) = onPerform()
    }
}
