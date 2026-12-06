package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75kRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test 75k-close: the apps a run opened are closed at its end; an old Obtainium is updated first. */
class Build75kTest {
    @Test fun launchesAreRecognisedFromEveryPath() {
        assertEquals("org.citra.emu", Build75kRules.launchedPackage("monkey -p org.citra.emu -c android.intent.category.LAUNCHER 1"))
        assertEquals("com.neogamelab.neostation", Build75kRules.launchedPackage("am start --display 0 --activity-clear-task -n com.neogamelab.neostation/.MainActivity"))
        assertEquals("com.retroarch.aarch64", Build75kRules.launchedPackage("am start -n 'com.retroarch.aarch64/com.retroarch.browser.mainmenu.MainMenuActivity'"))
        assertEquals("io.github.rfandango.azahar", Build75kRules.launchedPackage("am start -n io.github.rfandango.azahar/org.citra.citra_emu.ui.main.MainActivity -f 0x10020000"))
    }

    @Test fun otherCommandsAreNotLaunches() {
        assertNull(Build75kRules.launchedPackage("am force-stop org.citra.emu"))
        assertNull(Build75kRules.launchedPackage("pm grant org.citra.emu android.permission.POST_NOTIFICATIONS"))
        assertNull(Build75kRules.launchedPackage("input keyevent 3"))
        assertNull(Build75kRules.launchedPackage("am start -a android.settings.SETTINGS"))
    }

    private val third = setOf("io.github.rfandango.azahar", "org.citra.emu", "xendroid.compose", "com.neogamelab.neostation", "com.retroarch.aarch64",
        "com.rpcsx", "james.dsp", "it.kokoko3k.jdsp4rp5", "com.example.sdcardautoloadforandroidsetup", "moe.shizuku.privileged.api", "other.app")

    @Test fun closeListKeepsParkedSelfAndAppsTheRunDidNotOpen() {
        val launched = setOf("org.citra.emu", "xendroid.compose", "com.rpcsx", "james.dsp", "com.example.sdcardautoloadforandroidsetup",
            "moe.shizuku.privileged.api", "com.android.settings", "gone.app")
        val list = Build75kRules.closeList(launched, setOf("com.rpcsx"), third, "com.example.sdcardautoloadforandroidsetup")
        assertEquals(listOf("org.citra.emu", "xendroid.compose"), list) // never other.app (not launched), settings (system), gone.app (not installed)
    }

    @Test fun closeListEmptyWhenNothingOpened() {
        assertTrue(Build75kRules.closeList(emptySet(), emptySet(), third, "x").isEmpty())
    }

    @Test fun closedLineNamesTheApps() {
        assertEquals("Closed 2 apps after Set Up to free memory: a.b, c.d", Build75kRules.closedLine(listOf("a.b", "c.d")))
        assertEquals("Closed 1 app after Set Up to free memory: a.b", Build75kRules.closedLine(listOf("a.b")))
    }

    @Test fun removedLineSaysWhy() {
        val l = Build75kRules.removedLine("1.2.5", listOf("1.7.5"))
        assertTrue(l.startsWith("Removed the old Obtainium 1.2.5") && l.contains("older than the tested 1.7.5"))
    }

    @Test fun obtainiumOlderThanTested() {
        assertTrue(Build75kRules.olderThanTested("1.2.5", listOf("1.7.5")))
        assertFalse(Build75kRules.olderThanTested("1.7.5", listOf("1.7.5")))
        assertFalse(Build75kRules.olderThanTested("1.10.0", listOf("1.7.5")))
        assertFalse(Build75kRules.olderThanTested("", listOf("1.7.5")))
        assertFalse(Build75kRules.olderThanTested("1.2.5", emptyList()))
    }

    // ---- test 75q ----
    @Test fun etimeParses() {
        assertEquals(42L, Build75kRules.etimeSeconds("42"))
        assertEquals(125L, Build75kRules.etimeSeconds(" 02:05"))
        assertEquals(3725L, Build75kRules.etimeSeconds("01:02:05"))
        assertEquals(90061L, Build75kRules.etimeSeconds("1-01:01:01"))
        assertNull(Build75kRules.etimeSeconds("x"))
        assertNull(Build75kRules.etimeSeconds(""))
    }

    @Test fun safetyNetFindsAppsStartedDuringTheRun() {
        val ps = "    ELAPSED NAME\n      05:10 com.retroarch.aarch64\n      05:09 com.retroarch.aarch64:remote\n   2-03:00:00 org.es_de.frontend\n      00:20 zygote64\n"
        assertEquals(setOf("com.retroarch.aarch64"), Build75kRules.startedDuringRun(ps, 600))
    }

    @Test fun closeAllAddsUnrecordedListedAppsButNotOthers() {
        val net = setOf("com.retroarch.aarch64", "other.app", "com.rpcsx", "moe.shizuku.privileged.api")
        val list = Build75kRules.closeAll(setOf("org.citra.emu"), net, setOf("com.retroarch.aarch64", "com.rpcsx", "org.citra.emu", "moe.shizuku.privileged.api"),
            setOf("com.rpcsx"), third, "com.example.sdcardautoloadforandroidsetup")
        assertEquals(listOf("com.retroarch.aarch64", "org.citra.emu"), list) // other.app is not in RGF's list; rpcsx is parked; shizuku never
    }
}
