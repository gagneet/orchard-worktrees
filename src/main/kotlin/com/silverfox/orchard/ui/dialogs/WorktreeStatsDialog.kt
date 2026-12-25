package com.silverfox.orchard.ui.dialogs

import com.silverfox.orchard.model.WorktreeStats
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.dsl.builder.panel
import javax.swing.Action
import javax.swing.JComponent

/** Read-only statistics about worktrees and sessions. */
class WorktreeStatsDialog(
    project: Project,
    private val stats: WorktreeStats,
) : DialogWrapper(project, true) {

    init {
        title = "Worktree Statistics"
        setOKButtonText("Close")
        init()
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Total worktrees:") { label(stats.totalWorktrees.toString()) }
        row("Clean:") { label(stats.cleanWorktrees.toString()) }
        row("Dirty:") { label(stats.dirtyWorktrees.toString()) }
        row("Saved sessions:") { label(stats.totalSessions.toString()) }
        row("Disk usage:") { label(humanReadable(stats.diskUsageBytes)) }
    }

    override fun createActions(): Array<Action> = arrayOf(okAction)

    private fun humanReadable(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024; unit++
        }
        return String.format("%.1f %s", value, units[unit])
    }
}
