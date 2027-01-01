package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.NetRetry
import com.example.sdcardautoloadforandroidsetup.data.RecoveryRules
import org.junit.Assert.*
import org.junit.Test

/** 30 Dec 2026: what Set Up does by itself when an app stops. The errors are the ones the Flip and RG 47G1 runs logged. */
class RecoveryRulesTest {
    private fun again(e: String?) = RecoveryRules.again(e, sensitive = false, blindKeysPressed = false)

    @Test fun tonightsStopsAreTriedAgain() {
        for (e in listOf("couldn't find \"Navigate up\"", "\"Configure emulator settings\" didn't appear", "couldn't find the SD card in the picker",
            "it didn't open (ImmersiveModeConfirmation is in front)", "couldn't find folder \"Xbox \" on the SD card (it shows \"\")", "its file picker was still busy after 5 minutes"))
            assertTrue(e, again(e))
    }

    @Test fun whatOnlyTheUserCanFixIsNot() {
        assertFalse(again(null))
        for (e in listOf("there's no Xbox games folder, and X1 Box's Finish needs one", "PS3UPDAT.PUP (the PS3 firmware) wasn't found on this handheld", "stopped by you",
            "a press on \"ps2\" landed on the picker's Use this folder bar and it closed with the folder above; set this folder again by hand"))
            assertFalse(e, again(e))
    }

    @Test fun loginsAndBlindKeysAreNeverRepeated() {
        assertFalse(RecoveryRules.again("couldn't find \"Log in\"", sensitive = true, blindKeysPressed = false))
        assertFalse(RecoveryRules.again("PSP/SYSTEM didn't appear", sensitive = false, blindKeysPressed = true))
    }

    @Test fun laterTriesEndWithTheRunsExtraTime() {
        assertTrue(RecoveryRules.later(0)); assertFalse(RecoveryRules.later(RecoveryRules.LATER_BUDGET_MS))
    }

    @Test fun shortOfMemory() {
        assertTrue(RecoveryRules.lowMemory("MemTotal:        3584276 kB\nMemFree: 60000 kB\nMemAvailable:    1900000 kB\n")) // the Flip
        assertFalse(RecoveryRules.lowMemory("MemTotal:        7800000 kB\nMemAvailable:    4000000 kB\n"))
        assertTrue(RecoveryRules.lowMemory("MemTotal:        7800000 kB\nMemAvailable:     700000 kB\n"))
        assertFalse(RecoveryRules.lowMemory(""))
    }

    @Test fun aRunAndroidCutOffCarriesOn_oneTheUserClosedDoesNot() {
        assertTrue(RecoveryRules.resumes(3, 0)); assertTrue(RecoveryRules.resumes(2, 0)); assertTrue(RecoveryRules.resumes(null, 1))
        assertFalse(RecoveryRules.resumes(10, 0)); assertFalse(RecoveryRules.resumes(11, 0))
        assertFalse(RecoveryRules.resumes(3, RecoveryRules.MAX_RESUMES))
    }

    @Test fun theWatcherNeedsItsFlagAndHasBalancedQuotes() {
        val w = RecoveryRules.watcher("a.b", "am start --display 0 -n a.b/c.Main --ez " + RecoveryRules.RESUME_EXTRA + " true", "/data/local/tmp/x")
        assertEquals(0, w.count { it == '\'' } % 2); assertEquals(0, w.count { it == '"' } % 2)
        assertTrue(w.contains("[ -e /data/local/tmp/x ] || exit 0")); assertTrue(w.contains("--ez rgf_resume true"))
    }

    @Test fun aServersBadMomentIsAskedAgain() {
        assertTrue(NetRetry.isNetwork(IllegalStateException("HTTP 500"))); assertTrue(NetRetry.isNetwork(IllegalStateException("HTTP 503")))
        assertFalse(NetRetry.isNetwork(IllegalStateException("HTTP 404")))
    }
}
