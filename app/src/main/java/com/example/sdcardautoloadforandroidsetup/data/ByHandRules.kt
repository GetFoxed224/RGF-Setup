package com.example.sdcardautoloadforandroidsetup.data

import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus

/** Build 72 (BUILD72_SPEC 2): pure rules for the by-hand data in manifest.json (unit-tested on the PC). */
object ByHandRules {
    /**
     * Whether an AUTO-PARTIAL line is shown. [whenShown]: "always"; "ra" (only with a RetroAchievements sign-in);
     * "twoScreens" (only with a second screen); "Turnip" (only when a Turnip zip was used, and its Turnip part was not done
     * or checked); "done:<part>" (test 74n: only when [pkg] has that part done this run, e.g. how to undo a setting RGF made); "unproven:<tag>" (a script recorded "<pkg>:<tag>" in [unproven]); any other word is a result part ("setup", "controls", "sign-in"): shown unless [pkg] has that part done
     * or checked in [results].
     */
    fun shown(whenShown: String, pkg: String, results: List<RunResult>, raSignedIn: Boolean, twoScreens: Boolean, turnip: Boolean,
              unproven: Set<String> = emptySet(), ownControls: Boolean = false): Boolean {
        // 76y11 (Thor 76y10: "skipped: Cemu Plus, setup (it already has a games folder)" still listed its by-hand steps): a part
        // skipped because it is already done counts as done.
        fun proven(part: String) = results.any { it.pkg == pkg && it.part.equals(part, true) && (it.status == RunStatus.DONE || it.status == RunStatus.CHECKED ||
            it.status == RunStatus.SKIPPED && alreadyDone(it.note)) }
        return when (whenShown.trim().lowercase()) {
            "always", "" -> true
            "ra" -> raSignedIn
            // GammaOS fork (Cocoon, 2 Dec): its two-screen line is its setup steps, so it goes once its setup is done.
            "twoscreens" -> twoScreens && !(GammaOs.isGammaOs && proven("setup"))
            // 76x4 (owner 7 Dec 2026): "turn off on-screen controls" lines only on a handheld from our list; phones keep them.
            // GammaOS fork (Duo Lite, 10 Dec): on GammaOS, where RGF switches them off by file, the line goes once that is done.
            "owncontrols" -> ownControls && !(GammaOs.isGammaOs && proven("touch buttons"))
            // 76x7 (owner 7 Dec, Moto G57): lines for phones and tablets only, e.g. slot. has no on-screen buttons.
            "noowncontrols" -> !ownControls
            "turnip" -> turnip && !proven("Turnip")
            // "unproven:<tag>": a script said that part could not be proven (e.g. Eden's deep_scan=true not read back).
            else -> if (whenShown.trim().startsWith("done:", true)) results.any { it.pkg == pkg && it.part.equals(whenShown.trim().substringAfter(':').trim(), true) && it.status == RunStatus.DONE }
                else if (whenShown.trim().startsWith("unproven:", true)) "$pkg:${whenShown.trim().substringAfter(':')}" in unproven
                else !proven(whenShown.trim())
        }
    }

    /** 76y11: a skip reason that means the part was already done ("it already has a games folder", "already set up"). */
    fun alreadyDone(note: String): Boolean = Regex("(?i)\\balready (has|set up|done|in place)\\b").containsMatchIn(note)

    /**
     * A by-hand app's result row is never red (BUILD72_SPEC 2.3 and 23.5): a failure of a part other than its install
     * becomes "skipped", with the reason kept and the pointer to its steps under To do by hand.
     */
    fun soften(row: RunResult, byHand: Boolean): RunResult =
        if (byHand && row.status == RunStatus.FAILED && row.part != "install")
            row.copy(status = RunStatus.SKIPPED, note = "by hand in this version (see To do by hand)" + if (row.note.isNotBlank()) ": ${row.note}" else "")
        else row

    /**
     * Build 72 (BUILD72_SPEC 22): the APK's file name in a user line only when it carries the app's own name (X1 Box's
     * file is "xemu-1.3.3.apk", the project's name: never shown). " (<file>)" or "".
     */
    fun fileNote(name: String, file: String): String {
        val key = name.lowercase().filter { it.isLetterOrDigit() }
        val f = file.lowercase().filter { it.isLetterOrDigit() }
        return if (file.isNotBlank() && key.length >= 3 && f.contains(key.take(maxOf(3, minOf(key.length, 6))))) " ($file)" else ""
    }
}
