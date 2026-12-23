package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75p (owner, 3 Dec: "look at why the iiSU setup worked and apply it to the other setup procedures"): a slow step waits on the
 * app's OWN finished signal (a log line or file it writes), read-only, instead of screen text that can vanish while the app is
 * behind another window. Pure rules, no device calls. See GoldenCardBuild/WAIT_MARKERS.md.
 */
object Build75pRules {
    /** 23 Dec (ARMSX3 1.9.8): "log file 76 of 76, module 97 of 97": both counts full means its firmware compile finished. */
    fun armsx3CountsFull(text: String): Boolean {
        val m = Regex("(?i)log file (\\d+) of (\\d+),? module (\\d+) of (\\d+)").find(text) ?: return false
        val (a, b, c, d) = m.destructured
        return b.toInt() > 0 && a == b && d.toInt() > 0 && c == d
    }

    /** Fetched on the handheld (grep) so the 1+ MB ARMSX3.log is never copied whole. */
    const val ARMSX3_LOG_LINES = "Compiling PPU Modules|Loading PPU Modules|ProgressBarSetMsg.0, Progress: file|ANDROID: Finalization|Leaving ppu_initialize"

    private val PROGRESS = Regex("""Progress: file (\d+) of (\d+)(?:, module (\d+) of (\d+))?""")

    /** The last "file N of M[, module a of b]" in ARMSX3's log, or "". It is the compile's progress (moves while the screen is hidden). */
    fun armsx3Progress(log: String): String {
        val m = PROGRESS.findAll(log).lastOrNull() ?: return ""
        return "file " + m.groupValues[1] + " of " + m.groupValues[2] + (if (m.groupValues[3].isNotEmpty()) ", module " + m.groupValues[3] + " of " + m.groupValues[4] else "")
    }

    /**
     * ARMSX3's own log says the firmware compile finished: it had a compile (progress or "Compiling PPU Modules") and its
     * "ANDROID: Finalization" line comes after the last progress/compile line. A log without a compile never counts as done.
     */
    fun armsx3CompileDone(log: String): Boolean {
        val lines = log.lines()
        val lastWork = lines.indexOfLast { it.contains("Compiling PPU Modules") || it.contains("Loading PPU Modules") || PROGRESS.containsMatchIn(it) }
        if (lastWork < 0) return false
        val fin = lines.indexOfLast { it.contains("ANDROID: Finalization") }
        return fin > lastWork
    }
}
