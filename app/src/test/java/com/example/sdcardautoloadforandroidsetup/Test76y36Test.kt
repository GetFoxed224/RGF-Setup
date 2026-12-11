package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.OwnApps
import com.example.sdcardautoloadforandroidsetup.data.PlayUpdates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76y36 (owner, 12 Dec 2026): before a run, paid Play Store apps older than the newest tested version get an "Update now" pop-up. */
class Test76y36Test {
    private fun src(path: String): String = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$path"),
        File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$path")).first { it.isFile }.readText()

    @Test fun olderThanNewestTestedIsBehind() {
        assertEquals("v1.20.4", PlayUpdates.behind("v1.19.3", listOf("v1.20.4")))
        assertEquals("2.0", PlayUpdates.behind("1.20.4", listOf("1.20.4", "2.0")))
        assertEquals("3.0.332", PlayUpdates.behind("3.0.294", listOf("3.0.294", "3.0.332")))
    }

    @Test fun sameOrNewerIsNotBehind() {
        assertNull(PlayUpdates.behind("v1.20.4", listOf("v1.20.4")))
        assertNull(PlayUpdates.behind("1.21.0", listOf("v1.20.4")))
        assertNull(PlayUpdates.behind("2.0", listOf("1.20.4", "2.0")))
    }

    @Test fun unreadableVersionsAreNeverFlagged() {
        assertNull(PlayUpdates.behind("", listOf("1.0")))
        assertNull(PlayUpdates.behind("1.0", emptyList()))
        assertNull(PlayUpdates.behind("1.0", listOf("nightly")))
    }

    @Test fun onlyPaidPlayAppsAreAsked() {
        // Owner 12 Dec: free apps on the Play Store (PPSSPP) come from GitHub during the run, so they are never in this pop-up.
        assertTrue("org.ppsspp.ppssppgold" in OwnApps.PLAY_PAID)
        assertFalse("org.ppsspp.ppsspp" in OwnApps.PLAY_PAID)
        val vm = src("ui/MainViewModel.kt")
        assertTrue(vm.contains("PLAY_PAID.filter { packages == null || it in packages }"))
        assertTrue(vm.contains("PlayUpdates.PLAY_STORE"))
        assertTrue(vm.contains("if (raAskOff) { go(); return }")) // test runs never stop on it
    }

    @Test fun storeLinks() {
        assertEquals("market://details?id=org.ppsspp.ppssppgold", PlayUpdates.storeLink("org.ppsspp.ppssppgold"))
        assertEquals("https://play.google.com/store/apps/details?id=org.ppsspp.ppssppgold", PlayUpdates.webLink("org.ppsspp.ppssppgold"))
    }
}
