package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import com.example.sdcardautoloadforandroidsetup.data.DeviceInfo
import com.example.sdcardautoloadforandroidsetup.data.OwnApps
import com.example.sdcardautoloadforandroidsetup.data.SpeakerEq
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 75g (owner, 3 Dec): every app RGF Setup lists shows its own icon, and Beacon Game Launcher is on the list. */
class Test75gTest {
    private fun asset(rel: String): File = listOf(File("src/main/assets/$rel"), File("app/src/main/assets/$rel")).first { it.exists() }

    @Test fun everyListedAppHasAnIconFile() {
        @Suppress("UNCHECKED_CAST")
        val golden = (MiniJson.parse(asset("golden-card-obtainium.json").readText()) as Map<String, Any?>)["apps"] as List<Map<String, Any?>>
        // The picker gives AppIcon the package (RetroArch's store id maps to its package).
        val keys = golden.map { (it["id"] as String).let { id -> if (id == "487343354") "com.retroarch.aarch64" else id } } +
            OwnApps.OWN_APK_APPS.map { it.first } + OwnApps.EXTRAS_ICONS + DeviceInfo.FRONT_ENDS.map { it.first } +
            listOf("org.es_de.frontend", SpeakerEq.PACKAGE, AppDownloader.OBTAINIUM_PACKAGE)
        val missing = keys.distinct().filter { !File(asset("icons"), "$it.png").isFile }
        assertTrue("no icon file for $missing", missing.isEmpty())
    }

    @Test fun beaconIsAPaidPlayStoreFrontEnd() {
        assertTrue(OwnApps.BEACON == "com.radikal.gamelauncher")
        assertTrue(OwnApps.BEACON in OwnApps.PLAY_PAID && OwnApps.OWN_APK_APPS.any { it.first == OwnApps.BEACON })
        val vm = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt")).first { it.isFile }.readText()
        assertTrue(vm.contains("a.id == com.example.sdcardautoloadforandroidsetup.data.OwnApps.BEACON -> 2")) // 76y8: front ends are section 2 (dual-screen apps are 1)
    }
}
