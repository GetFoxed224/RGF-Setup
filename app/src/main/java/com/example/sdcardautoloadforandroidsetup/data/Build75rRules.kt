package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75r: RetroArch stays open for the front ends' test launches. Pure rules, unit-tested in Build75rTest.
 */
object Build75rRules {

    /**
     * 75r (owner): front ends (ES-DE, Daijisho, Beacon, Cocoon, iiSU ...) test-launch a game in RetroArch while they are set up, so
     * RetroArch is never force-stopped in the middle of a run (not by "close the last app" and not by the heavy-emulator free-up).
     * The end-of-run sweep closes it once, after every front-end step.
     */
    val KEEP_UNTIL_END = setOf("com.retroarch.aarch64")
    const val RETROARCH_LINE = "RetroArch left open for the front ends' test launches; closed at the end"
}
