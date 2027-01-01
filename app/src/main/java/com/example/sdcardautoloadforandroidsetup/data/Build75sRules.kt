package com.example.sdcardautoloadforandroidsetup.data

import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus

/** Test 75s: MelonDS without the BIOS step, Eden's missing keys as a WARN + To do, front ends one at a time. Unit-tested in Test75sTest. */
object Build75sRules {
    /**
     * melonDS has its own built-in BIOS (FreeBIOS), so RGF only sets its games folder. The BIOS-folder step timed out on the RP5 in 75r
     * (its DS BIOS directory row never showed the folder) and is not needed.
     */
    const val MELON_SKIP_BIOS = true
    const val MELON_BIOS_TODO = "%s works without BIOS; add bios7.bin/bios9.bin/firmware.bin to its BIOS folder only if a game needs them"

    /** Eden (and Citron): keys and firmware are the owner's own, never supplied, so a missing one is a WARN and a To do, not an ERROR. */
    const val KEYS_WARN = "WARN %s: no prod.keys found (set it in Keys and firmware)"
    const val FIRMWARE_WARN = "WARN %s: no Switch firmware found (set it in Keys and firmware)"
    /** 29 Dec: the firmware in an emulator (or the user's newest) needs newer keys than any found. */
    const val KEYS_OLD_TODO = "Your prod.keys are older than your firmware. Add newer prod.keys from your own console, then run Set Up again"

    const val KEYS_TODO = "Add your own prod.keys and firmware (RGF Setup never supplies them): put them anywhere on the card or in Download, then run Set Up again"

    fun keysTodoNeeded(found: Map<String, java.io.File>): Boolean = found["prod.keys"] == null || found["switch_firmware"] == null

    const val ONE_AT_A_TIME_TODO = "Run the front ends one at a time: tick just one front end and run Set Up again"
    const val ONE_AT_A_TIME_TIP = "Tip: set up front ends one at a time"

    /** More than one front end was set up in a run that failed (a FAILED row) or was cut off. */
    fun oneAtATimeNeeded(results: List<RunResult>, frontEndPkgs: Set<String>, cutOff: Boolean = false): Boolean {
        val fe = results.filter { it.pkg in frontEndPkgs && it.status != RunStatus.LEFT_ALONE && it.status != RunStatus.SKIPPED }.map { it.pkg }.toSet()
        return fe.size > 1 && (cutOff || results.any { it.status == RunStatus.FAILED })
    }

    /** versionName "test 75s" -> "75s"; null when it isn't a test build. */
    fun testNumber(versionName: String): String? = Regex("""^test (\d+[a-z]*)$""").find(versionName)?.groupValues?.get(1)
}
