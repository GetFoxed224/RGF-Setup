package com.example.sdcardautoloadforandroidsetup.data

import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus

/** 1.0.0 (owner, 1 Dec): the Log page's past runs. */
object RunHistoryRules {
    /** How many past runs are kept (the oldest drops off). */
    const val KEEP = 5

    /** A past run's "Didn't work" rows: its failed parts. */
    fun failed(results: List<RunResult>): List<RunResult> = results.filter { it.status == RunStatus.FAILED }

    /** The apps a past run set up or installed, one row each (for its Open buttons), in run order. */
    fun apps(results: List<RunResult>): List<RunResult> = results
        .filter { it.pkg.isNotBlank() && it.status in setOf(RunStatus.DONE, RunStatus.CHECKED, RunStatus.NOT_CHECKED) }
        .distinctBy { it.pkg }

    /** One line under a past run's title: counts, time taken, and stopped part-way when it was. */
    fun summary(results: List<RunResult>, todo: Int, seconds: Long, stopped: String): String {
        val time = if (seconds >= 60) "${seconds / 60} min" else "$seconds s"
        return listOfNotNull(
            "${apps(results).size} app${if (apps(results).size == 1) "" else "s"} set up",
            failed(results).size.takeIf { it > 0 }?.let { "$it didn't work" },
            todo.takeIf { it > 0 }?.let { "$it to do by hand" },
            time,
            stopped.takeIf { it.isNotBlank() }?.let { "stopped part-way" }
        ).joinToString(" · ")
    }
}
