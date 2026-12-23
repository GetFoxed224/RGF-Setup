package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.DualScreenApps
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 76y47 (owner, 17 Dec): Eden Duo with the two-screen apps, launchers in their own section, no tile without its icon. */
class Test76y47Test {
    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }

    @Test fun edenDuoIsWithTheTwoScreenApps() = assertTrue(DualScreenApps.EDEN_DUO in DualScreenApps.SECTION_PACKAGES && DualScreenApps.EDEN_DUO !in DualScreenApps.PACKAGES)

    @Test fun launchersAreSortedBeforeTheSupportedQuestion() {
        // 76y61: the section never asks whether RGF sets the app up; the tile says that.
        assertEquals("Front ends", com.example.sdcardautoloadforandroidsetup.data.AppSections.of("Frontend", dual = false, frontEnd = false, tool = false))
        val f = main.resolve("java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText().substringAfter("private fun sectionOf(").substringBefore("\n    }")
        assertTrue("isSupported(" !in f)
    }

    /** The newest pack on this PC: an app with no icon file fails here, so a new pack app is never missed (skipped elsewhere). */
    @Test fun everyPackAppHasItsIcon() {
        val pack = File(System.getProperty("user.home") + "/GoldenCardBuild/devicefiles").listFiles { f -> f.name.startsWith("obtainium-emulation-pack-") && f.name.endsWith(".json") }?.maxByOrNull { it.lastModified() }
        org.junit.Assume.assumeTrue("no pack on this PC", pack != null)
        val apps = (MiniJson.parse(pack!!.readText()) as Map<*, *>)["apps"] as List<*>
        val missing = apps.map { it as Map<*, *> }.filter { (it["categories"] as? List<*>)?.firstOrNull() != "Track Only" }.map { it["id"].toString() }
            .filter { it != "487343354" && !main.resolve("assets/icons/$it.png").isFile } // RetroArch's store id uses its package's icon
        assertEquals(emptyList<String>(), missing)
    }
}
