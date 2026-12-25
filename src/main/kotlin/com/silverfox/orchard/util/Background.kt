package com.silverfox.orchard.util

import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project

/**
 * Runs a blocking [work] lambda on a background thread with a progress bar,
 * then delivers the result to [onDone] on the EDT. This is the platform-native
 * alternative to coroutines and avoids bundling kotlinx-coroutines in a plugin.
 */
object Background {

    fun <T> run(
        project: Project,
        title: String,
        work: (ProgressIndicator) -> T,
        onDone: (T) -> Unit,
    ) {
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, title, false) {
            private lateinit var holder: Holder<T>

            override fun run(indicator: ProgressIndicator) {
                holder = Holder(work(indicator))
            }

            override fun onSuccess() {
                onDone(holder.value)
            }
        })
    }

    private class Holder<T>(val value: T)
}
