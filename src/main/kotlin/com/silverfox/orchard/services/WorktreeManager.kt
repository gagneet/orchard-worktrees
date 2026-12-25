package com.silverfox.orchard.services

import com.silverfox.orchard.git.GitCli
import com.silverfox.orchard.model.Worktree
import com.silverfox.orchard.model.WorktreeResult
import com.silverfox.orchard.model.WorktreeStats
import com.silverfox.orchard.model.WorktreeStatus
import com.silverfox.orchard.settings.WorktreeSettings
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference

/**
 * All Git-worktree operations for one project.
 *
 * Every public operation BLOCKS and must be invoked off the EDT (callers use a
 * background [com.intellij.openapi.progress.Task]). State is held in an
 * [AtomicReference] so UI reads are always consistent snapshots.
 */
@Service(Service.Level.PROJECT)
class WorktreeManager(private val project: Project) {

    private val log = logger<WorktreeManager>()
    private val cache = AtomicReference<List<Worktree>>(emptyList())

    companion object {
        private const val NOTIFICATION_GROUP = "Orchard"
        fun getInstance(project: Project): WorktreeManager = project.service()
    }

    /** Last known worktree list (snapshot, never null). */
    fun cached(): List<Worktree> = cache.get()

    fun findByName(name: String): Worktree? = cache.get().firstOrNull { it.name == name }

    /** The repository root, resolved via `git rev-parse`. Null if the project is not a git repo. */
    fun repositoryRoot(): File? {
        val base = project.basePath ?: return null
        return GitCli.repositoryRoot(File(base))
    }

    // ---------------------------------------------------------------------
    // Query
    // ---------------------------------------------------------------------

    /** Re-reads worktrees from git and refreshes the cache. */
    fun refresh(): WorktreeResult<List<Worktree>> {
        val root = repositoryRoot()
            ?: return WorktreeResult.Err("This project is not inside a Git repository.")

        val result = GitCli.run(listOf("worktree", "list", "--porcelain"), root)
        if (!result.success) {
            return WorktreeResult.Err("Could not list worktrees: ${result.errorText}")
        }

        val parsed = parsePorcelain(result.stdout, root)
        cache.set(parsed)
        return WorktreeResult.Ok(parsed)
    }

    // ---------------------------------------------------------------------
    // Create
    // ---------------------------------------------------------------------

    fun createWorktree(
        branchName: String,
        baseBranch: String,
        createBranch: Boolean,
    ): WorktreeResult<Worktree> {
        val root = repositoryRoot()
            ?: return WorktreeResult.Err("This project is not inside a Git repository.")

        val targetDir = worktreeBaseDir(root).resolve(sanitize(branchName))
        try {
            Files.createDirectories(targetDir.parent)
        } catch (e: Exception) {
            return WorktreeResult.Err("Could not create worktree directory: ${e.message}")
        }

        if (Files.exists(targetDir)) {
            return WorktreeResult.Err("A worktree directory already exists at $targetDir")
        }

        val args = buildList {
            add("worktree"); add("add")
            if (createBranch) {
                add("-b"); add(branchName)
                add(targetDir.toString())
                add(baseBranch)
            } else {
                add(targetDir.toString())
                add(branchName)
            }
        }

        val result = GitCli.run(args, root)
        if (!result.success) {
            return WorktreeResult.Err("git worktree add failed: ${result.errorText}")
        }

        refreshAsyncVfs(targetDir)
        refresh()
        val created = cache.get().firstOrNull { it.path == targetDir }
            ?: Worktree(targetDir, branchName, "", isMain = false, status = WorktreeStatus.CLEAN)
        notify("Worktree '${created.name}' created on branch '$branchName'.", NotificationType.INFORMATION)
        return WorktreeResult.Ok(created)
    }

    /**
     * Creates several worktrees SEQUENTIALLY. Sequential is intentional: `git
     * worktree add` writes to the shared repository metadata, so running them in
     * parallel risks index-lock contention. Returns whatever succeeded.
     */
    fun createMultiple(
        branchNames: List<String>,
        baseBranch: String,
        createBranch: Boolean,
    ): WorktreeResult<List<Worktree>> {
        val created = mutableListOf<Worktree>()
        val errors = mutableListOf<String>()

        for (name in branchNames) {
            when (val r = createWorktree(name, baseBranch, createBranch)) {
                is WorktreeResult.Ok -> created += r.value
                is WorktreeResult.Err -> errors += "$name: ${r.message}"
            }
        }

        return when {
            errors.isEmpty() -> {
                notify("Created ${created.size} worktrees.", NotificationType.INFORMATION)
                WorktreeResult.Ok(created)
            }
            created.isNotEmpty() -> {
                notify(
                    "Created ${created.size} worktrees; ${errors.size} failed:\n" +
                        errors.take(5).joinToString("\n"),
                    NotificationType.WARNING,
                )
                WorktreeResult.Ok(created)
            }
            else -> WorktreeResult.Err("No worktrees created:\n" + errors.take(5).joinToString("\n"))
        }
    }

    // ---------------------------------------------------------------------
    // Remove
    // ---------------------------------------------------------------------

    fun removeWorktree(
        worktree: Worktree,
        deleteBranch: Boolean,
        force: Boolean,
    ): WorktreeResult<Unit> {
        if (worktree.isMain) {
            return WorktreeResult.Err("The main worktree cannot be removed.")
        }
        val root = repositoryRoot()
            ?: return WorktreeResult.Err("This project is not inside a Git repository.")

        val args = buildList {
            add("worktree"); add("remove")
            if (force) add("--force")
            add(worktree.path.toString())
        }
        val result = GitCli.run(args, root)
        if (!result.success) {
            return WorktreeResult.Err("git worktree remove failed: ${result.errorText}")
        }

        if (deleteBranch && !worktree.isDetached) {
            val branchResult = GitCli.run(listOf("branch", "-D", worktree.branch), root)
            if (!branchResult.success) {
                notify(
                    "Worktree removed, but branch '${worktree.branch}' could not be deleted: " +
                        branchResult.errorText,
                    NotificationType.WARNING,
                )
            }
        }

        refresh()
        notify("Worktree '${worktree.name}' removed.", NotificationType.INFORMATION)
        return WorktreeResult.Ok(Unit)
    }

    /** `git worktree prune` - clears references to worktrees whose dirs are gone. */
    fun prune(): WorktreeResult<Unit> {
        val root = repositoryRoot()
            ?: return WorktreeResult.Err("This project is not inside a Git repository.")
        val result = GitCli.run(listOf("worktree", "prune"), root)
        if (!result.success) return WorktreeResult.Err("git worktree prune failed: ${result.errorText}")
        refresh()
        return WorktreeResult.Ok(Unit)
    }

    // ---------------------------------------------------------------------
    // Open
    // ---------------------------------------------------------------------

    /** Opens a worktree directory in a new IDE window (on the EDT). */
    fun openInNewWindow(worktree: Worktree) {
        ApplicationManager.getApplication().invokeLater {
            // OpenProjectTask.build() is a binary-stable companion factory across
            // all supported builds. (The OpenProjectTask { } Kotlin builder is NOT
            // an option: it inlines the internal all-args constructor, whose
            // signature changes between builds -> NoSuchMethodError at runtime.
            // build() is only @Deprecated on the newest build, which is a harmless
            // warning, not an incompatibility.)
            @Suppress("DEPRECATION")
            com.intellij.ide.impl.ProjectUtil.openOrImport(
                worktree.path,
                com.intellij.ide.impl.OpenProjectTask.build(),
            )
        }
    }

    // ---------------------------------------------------------------------
    // Stats
    // ---------------------------------------------------------------------

    fun computeStats(): WorktreeStats {
        val worktrees = cache.get()
        val root = repositoryRoot()
        val disk = if (root != null) directorySize(worktreeBaseDir(root)) else 0L
        val sessions = SessionManager.getInstance(project).count()
        return WorktreeStats(
            totalWorktrees = worktrees.size,
            cleanWorktrees = worktrees.count { it.status == WorktreeStatus.CLEAN },
            dirtyWorktrees = worktrees.count { it.status == WorktreeStatus.DIRTY },
            totalSessions = sessions,
            diskUsageBytes = disk,
        )
    }

    // ---------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------

    /** Base directory for new worktrees, from settings or the auto sibling default. */
    private fun worktreeBaseDir(root: File): Path {
        val configured = WorktreeSettings.getInstance(project).state.worktreeRoot
        if (!configured.isNullOrBlank()) return File(configured).toPath()
        val parent = root.parentFile ?: root
        return parent.toPath().resolve("${root.name}-worktrees")
    }

    private fun parsePorcelain(output: String, root: File): List<Worktree> {
        val rootCanonical = runCatching { root.canonicalFile }.getOrDefault(root)
        val worktrees = mutableListOf<Worktree>()

        var path: Path? = null
        var head = ""
        var branch = "(detached)"
        var detached = false
        var locked = false

        fun flush() {
            val p = path ?: return
            val onDisk = Files.exists(p)
            val isMain = runCatching { p.toFile().canonicalFile == rootCanonical }.getOrDefault(false)
            worktrees += Worktree(
                path = p,
                branch = branch,
                head = head,
                isMain = isMain,
                isDetached = detached,
                isLocked = locked,
                status = if (onDisk) WorktreeStatus.UNKNOWN else WorktreeStatus.MISSING,
            )
            path = null; head = ""; branch = "(detached)"; detached = false; locked = false
        }

        for (raw in output.lines()) {
            val line = raw.trimEnd()
            when {
                line.startsWith("worktree ") -> {
                    flush()
                    path = File(line.removePrefix("worktree ")).toPath()
                }
                line.startsWith("HEAD ") -> head = line.removePrefix("HEAD ")
                line.startsWith("branch ") ->
                    branch = line.removePrefix("branch ").removePrefix("refs/heads/")
                line == "detached" -> detached = true
                line.startsWith("locked") -> locked = true
                line.isBlank() -> flush()
            }
        }
        flush()
        return worktrees
    }

    /** Computes whether a specific worktree is dirty (blocking; call off-EDT). */
    fun computeStatus(worktree: Worktree): WorktreeStatus {
        if (!Files.exists(worktree.path)) return WorktreeStatus.MISSING
        val result = GitCli.run(listOf("status", "--porcelain"), worktree.path.toFile())
        if (!result.success) return WorktreeStatus.UNKNOWN
        return if (result.stdout.isBlank()) WorktreeStatus.CLEAN else WorktreeStatus.DIRTY
    }

    private fun refreshAsyncVfs(path: Path) {
        ApplicationManager.getApplication().invokeLater {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)
        }
    }

    private fun directorySize(dir: Path): Long {
        if (!Files.exists(dir)) return 0L
        return try {
            Files.walk(dir).use { stream ->
                stream.filter { Files.isRegularFile(it) }
                    .mapToLong { runCatching { Files.size(it) }.getOrDefault(0L) }
                    .sum()
            }
        } catch (e: Exception) {
            log.debug("Failed to size $dir", e)
            0L
        }
    }

    private fun sanitize(branchName: String): String =
        branchName.trim().replace(Regex("[^A-Za-z0-9._-]"), "-").trim('-').ifBlank { "worktree" }

    private fun notify(message: String, type: NotificationType) {
        if (!WorktreeSettings.getInstance(project).state.enableNotifications &&
            type == NotificationType.INFORMATION
        ) return
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(message, type)
            .notify(project)
    }
}
