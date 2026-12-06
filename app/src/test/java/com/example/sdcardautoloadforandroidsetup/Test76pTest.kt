package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.OwnApps
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 76p: Anbernic's EX emulators are listed (with icons) and each has a setup script for a known games folder. */
class Test76pTest {
    @Test fun nineExAppsEachWithAKnownSystem() {
        assertEquals(9, OwnApps.EX_APPS.size)
        OwnApps.EX_APPS.values.forEach { (_, sys) -> assertTrue(sys, sys in RomFolders.ALIASES) }
        assertTrue(OwnApps.OWN_APK_APPS.map { it.first }.containsAll(OwnApps.EX_APPS.keys))
    }

    @Test fun everyExAppHasAnIcon() {
        fun icon(p: String) = listOf(File("src/main/assets/icons/$p.png"), File("app/src/main/assets/icons/$p.png")).any { it.isFile }
        OwnApps.EX_APPS.keys.forEach { assertTrue(it, icon(it)) }
    }

    @Test fun setupIsWiredIn() {
        val base = "java/com/example/sdcardautoloadforandroidsetup"
        val src = listOf(File("src/main/$base/data/TapScripts.kt"), File("app/src/main/$base/data/TapScripts.kt")).first { it.isFile }.readText()
        assertTrue(src.contains("+ EX_SETUP"))
        assertTrue(src.contains("Step.PickRomFolder(system)")) // the kept route, not the typed Custom Path
    }
}
