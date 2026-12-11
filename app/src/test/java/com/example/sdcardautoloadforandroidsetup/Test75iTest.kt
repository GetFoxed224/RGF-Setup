package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75iRules.route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 75i (Thor 75h): a Wireless debugging that switched off must not keep the root service from being used. */
class Test75iTest {
    @Test fun shizukuFirst() = assertEquals("shizuku", route(true, true, true, true, false, true))
    @Test fun liveConnectionUsed() = assertEquals("adb", route(false, true, true, true, false, true))
    @Test fun droppedWirelessDebuggingFallsToRootService() = assertEquals("pserver", route(false, false, true, true, false, true))
    @Test fun rootServiceSwitchedOffByThePersonKeepsPairingRoute() = assertEquals("adb", route(false, false, true, true, true, true))
    @Test fun noRootServiceStillTriesThePairing() = assertEquals("adb", route(false, false, true, true, false, false))
    @Test fun nothingAvailable() = assertEquals("none", route(false, false, true, false, false, false))
    @Test fun android10WithoutAnythingIsNone() = assertEquals("none", route(false, false, false, true, false, false))

    @Test fun connectionIsCheckedLive() {
        fun src(p: String) = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$p"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$p")).first { it.isFile }.readText()
        val adb = src("data/AdbWireless.kt")
        // GammaOS fork: GammaOS's own 5555 adbd doesn't use the Wireless debugging switch, so it is exempt.
        assertTrue(adb.contains("val isConnected: Boolean get() = connected && (viaGammaOs || wifiDebuggingOn())") && adb.contains("adb_wifi_enabled"))
        assertTrue(src("ui/MainViewModel.kt").contains("AdbWireless.recheck()") && src("ui/WizardScreen.kt").contains("AdbWireless.recheck()"))
        assertTrue(src("data/ShizukuShell.kt").contains("Build75iRules.route("))
    }

    @Test fun dashboardAccessShowsTheRootServiceAndNeverClaimsDeadWirelessDebugging() {
        val d = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/SetupDashboardScreen.kt"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/ui/SetupDashboardScreen.kt")).first { it.isFile }.readText()
        assertTrue(d.contains("Retroid / AYN root service (Recommended)") && d.contains("AdbWireless.isConnected"))
    }
}
