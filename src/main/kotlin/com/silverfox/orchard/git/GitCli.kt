package com.silverfox.orchard.git

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.openapi.diagnostic.logger
import java.io.File
import java.nio.charset.StandardCharsets

/** Result of running a git process. */
data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
) {
    val success: Boolean get() = exitCode == 0
    val errorText: String get() = stderr.ifBlank { stdout }.trim()
}

/**
 * Thin, blocking wrapper around the `git` executable.
 *
 * Every method here BLOCKS and therefore must be called off the EDT (the UI
 * thread) - callers wrap invocations in a [com.intellij.openapi.progress.Task].
 * We shell out to git rather than reaching into Git4Idea internals so the plugin
 * works against any git repository regardless of how the IDE indexed it.
 */
object GitCli {

    private val LOG = logger<GitCli>()
    private const val DEFAULT_TIMEOUT_MS = 60_000

    fun run(args: List<String>, workingDir: File, timeoutMs: Int = DEFAULT_TIMEOUT_MS): CommandResult {
        val commandLine = GeneralCommandLine(listOf("git") + args)
            .withWorkDirectory(workingDir)
            .withCharset(StandardCharsets.UTF_8)
        // Keep git non-interactive and lock-free so it never hangs the IDE.
        commandLine.environment["GIT_OPTIONAL_LOCKS"] = "0"
        commandLine.environment["GIT_TERMINAL_PROMPT"] = "0"

        return try {
            val output = CapturingProcessHandler(commandLine).runProcess(timeoutMs)
            when {
                output.isTimeout -> CommandResult(
                    exitCode = -1,
                    stdout = output.stdout,
                    stderr = "git timed out after ${timeoutMs}ms: ${args.joinToString(" ")}",
                )
                else -> CommandResult(output.exitCode, output.stdout, output.stderr)
            }
        } catch (e: Exception) {
            LOG.warn("git ${args.joinToString(" ")} failed in $workingDir", e)
            CommandResult(exitCode = -1, stdout = "", stderr = e.message ?: "Failed to run git")
        }
    }

    /** Returns the absolute repository root for [anyDirInsideRepo], or null if not a repo. */
    fun repositoryRoot(anyDirInsideRepo: File): File? {
        val result = run(listOf("rev-parse", "--show-toplevel"), anyDirInsideRepo)
        if (!result.success) return null
        val path = result.stdout.trim()
        return path.ifBlank { null }?.let(::File)
    }

    /** Returns the current branch name (short), or null if detached / unavailable. */
    fun currentBranch(repoRoot: File): String? {
        val result = run(listOf("rev-parse", "--abbrev-ref", "HEAD"), repoRoot)
        val branch = result.stdout.trim()
        return if (result.success && branch.isNotBlank() && branch != "HEAD") branch else null
    }
}
