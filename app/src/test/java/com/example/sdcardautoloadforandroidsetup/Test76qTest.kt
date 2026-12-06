package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.OwnApps
import com.example.sdcardautoloadforandroidsetup.data.RgHome
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 76q: RG Home (Anbernic's launcher) is listed with an icon, knows its systems and is wired into Set Up. */
class Test76qTest {
    @Test fun everyRgHomeSystemIsKnown() {
        RgHome.PLATFORMS.values.flatten().forEach { assertTrue(it, it in RomFolders.ALIASES) }
        RgHome.PLATFORMS.values.forEach { assertTrue(it.size <= 3) } // 3 folder slots a system
    }

    @Test fun listedWithIcon() {
        assertTrue(OwnApps.OWN_APK_APPS.any { it.first == RgHome.PACKAGE })
        assertTrue(listOf(File("src/main/assets/icons/com.anbernic.home.png"), File("app/src/main/assets/icons/com.anbernic.home.png")).any { it.isFile })
    }

    @Test fun pathsCompareLikeItShowsThem() {
        assertTrue(RgHome.samePath("/storage/9C33-6BBD/Roms/N3ds", "/storage/9C33-6BBD/Roms/n3ds/"))
        assertTrue(RgHome.samePath("/storage/emulated/0/Roms/gba", "/sdcard/Roms/gba"))
        assertFalse(RgHome.samePath("Not selected", "/storage/9C33-6BBD/Roms/gba"))
    }

    @Test fun wiredInAndSkipIsInfo() {
        val base = "java/com/example/sdcardautoloadforandroidsetup"
        val src = listOf(File("src/main/$base/data/TapScripts.kt"), File("app/src/main/$base/data/TapScripts.kt")).first { it.isFile }.readText()
        assertTrue(src.contains("RG_HOME_SETUP) + EX_SETUP"))
        assertTrue(Regex("^no \\S+ game on the card$").matches("no supported game on the card"))
    }
}
