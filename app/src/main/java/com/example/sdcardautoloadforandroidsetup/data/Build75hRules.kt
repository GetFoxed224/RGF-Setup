package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75h (Thor 75e full run): iiSU's indexing wait never ended, and two emulators crashed by themselves after their setup
 * (ARMSX3 while it closed its firmware compile, Xendroid while it scanned its games folder). Pure rules, no device calls.
 */
object Build75hRules {
    const val IISU_REPORT_MS = 2 * 60_000L
    const val IISU_STALL_MS = 4 * 60_000L
    const val IISU_CAP_MS = 15 * 60_000L

    /**
     * What iiSU's "Preparing Assets" wait does next. [sinceMovedMs]: how long the page text has been the same; [totalMs]: how
     * long the wait has run; [alive]: iiSU's process exists. One of "gone", "background" (a stall or the cap: R1 sends the
     * indexing to the background), "report" (2 minutes still, said once) or "wait".
     */
    fun iisuAssetsVerdict(sinceMovedMs: Long, totalMs: Long, alive: Boolean, reported: Boolean): String = when {
        !alive -> "gone"
        sinceMovedMs >= IISU_STALL_MS || totalMs >= IISU_CAP_MS -> "background"
        sinceMovedMs >= IISU_REPORT_MS && !reported -> "report"
        else -> "wait"
    }

    const val IISU_GONE_LINE = "iiSU closed while it was indexing your games. Open iiSU again to carry on with its setup, then run Set Up again to check it"

    fun iisuBackgroundTodo(seen: String): String =
        "iiSU is still indexing your games in the background (it showed \"$seen\" with nothing moving). Leave it running; its " +
            "notification says when it is done, then open iiSU and check its consoles"

    /**
     * ARMSX3 (1.7.4, Thor): after its firmware compile it finalizes ("Finalization", then unmounting its VFS) and the app crashed
     * (native, signal 11) there, with RGF Setup's Home press having left it paused. The compile was complete before the crash.
     * [logTail] is the end of its ARMSX3.old.log (the log of the process that crashed).
     */
    fun armsx3CrashAfterCompile(logTail: String): Boolean =
        logTail.contains("Finalization") && logTail.contains("VFS: Unmounting") && logTail.contains("Compiled module")

    const val ARMSX3_OWN_CRASH_LINE = "ARMSX3's own app closed itself right after its firmware compile finished (it crashes while it shuts the compile " +
        "down); the firmware is compiled and ARMSX3 opens normally afterwards, so nothing is wrong with the setup"
    const val ARMSX3_OWN_CRASH_TODO = "ARMSX3 closed itself once as its firmware compile finished (a bug in ARMSX3 itself, after the compile was done). " +
        "Open ARMSX3 once: if it lists your PS3 games, nothing more is needed"

    /**
     * Xendroid's own logcat ("logs/logcat-current.txt") names the game file its native code was reading when it crashed (the
     * denied crash dump's "path=<hex>"); the crash itself is a stack overflow in its libe.so. Returns that file's name, or null.
     */
    fun xendroidCrashFile(logcat: String): String? {
        val hex = Regex("(?<![A-Za-z])path=((?:[0-9A-Fa-f]{2}){4,})").findAll(logcat).map { it.groupValues[1] }.toList()
        for (h in hex.reversed()) {
            val path = try { String(ByteArray(h.length / 2) { h.substring(it * 2, it * 2 + 2).toInt(16).toByte() }, Charsets.UTF_8) } catch (_: Exception) { continue }
            if (path.startsWith("/") && path.substringAfterLast('/').contains('.')) return path.substringAfterLast('/')
        }
        return null
    }

    fun xendroidCrashLine(file: String?): String =
        "Xendroid's own app closed itself while it read its games folder" + (file?.let { " (a stack overflow inside Xendroid while it opened \"$it\")" } ?: "") +
            "; the setup itself was done"

    fun xendroidCrashTodo(file: String?): String =
        if (file == null) Build72cRules.XENDROID_CRASH_LINE
        else "Xendroid closed itself while it scanned your xbox360 folder: it can't read \"$file\" (a bug in Xendroid). Move that game out of the " +
            "folder (RGF Setup does not touch your games), then open Xendroid again"
}
