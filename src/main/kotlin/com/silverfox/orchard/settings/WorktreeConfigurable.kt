package com.silverfox.orchard.settings

import com.intellij.openapi.options.Configurable
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.columns
import com.intellij.ui.dsl.builder.panel
import javax.swing.JComponent

/** Settings page under Settings | Tools | Orchard. */
class WorktreeConfigurable(project: Project) : Configurable {

    private val state = WorktreeSettings.getInstance(project).state
    private var ui: DialogPanel? = null

    override fun getDisplayName(): String = "Orchard"

    override fun createComponent(): JComponent {
        val dialogPanel = panel {
            group("Defaults") {
                row("Default base branch:") {
                    textField()
                        .bindText({ state.defaultBaseBranch ?: "main" }, { state.defaultBaseBranch = it })
                        .columns(24)
                }
                row {
                    checkBox("Create a new branch when adding a worktree")
                        .bindSelected({ state.createBranchByDefault }, { state.createBranchByDefault = it })
                }
                row {
                    checkBox("Open new worktrees in a new window")
                        .bindSelected({ state.openInNewWindowByDefault }, { state.openInNewWindowByDefault = it })
                }
                row {
                    checkBox("Show notifications")
                        .bindSelected({ state.enableNotifications }, { state.enableNotifications = it })
                }
            }
            group("Location") {
                row("Worktree root folder:") {
                    textField()
                        .bindText({ state.worktreeRoot ?: "" }, { state.worktreeRoot = it })
                        .columns(40)
                        .comment(
                            "Leave blank to use an auto folder named <code>&lt;repo&gt;-worktrees</code> " +
                                "next to the repository root.",
                        )
                }
            }
        }
        ui = dialogPanel
        return dialogPanel
    }

    override fun isModified(): Boolean = ui?.isModified() ?: false

    override fun apply() {
        ui?.apply()
    }

    override fun reset() {
        ui?.reset()
    }

    override fun disposeUIResources() {
        ui = null
    }
}
