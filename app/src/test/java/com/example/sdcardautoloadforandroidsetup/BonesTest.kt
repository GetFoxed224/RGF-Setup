package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test

/** 31 Dec 2026 (owner): 360 Bones (Xbox 360). Places measured on the virtual handheld in 6 screen shapes; words read from its own app. */
class BonesTest {
    @Test fun itsSettingsButtonIsFoundOnEveryScreenShape() {
        val seen = mapOf((1920 to 1080) to (215f to 565f), (1440 to 1080) to (162f to 424f), (1240 to 1080) to (139f to 365f), (1080 to 1080) to (121f to 318f), (1620 to 1080) to (181f to 477f), (2400 to 1080) to (215f to 565f))
        for ((s, at) in seen) for ((w, h) in listOf(s, s.second to s.first)) {
            val (x, y) = TapScripts.bonesSettingsAt(w, h)
            assertEquals("$w x $h", at.first, x, 3f); assertEquals("$w x $h", at.second, y, 3f)
        }
    }
    /** 1 Jan 2027 (owner, RG 47G1): its picture-only first page cost 2 x 15 s of waiting for words, and it looked stalled. */
    @Test fun noWaitingForWordsOnItsPicturePage() {
        assertTrue(TapScripts.BONES_SETUP.pictureFirst)
        assertFalse("its Settings page is still read", TapScripts.BONES_SETUP.blind)
        val src = listOf("src/main/java", "app/src/main/java").map { java.io.File(it, "com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt") }.first { it.exists() }.readText()
        val body = src.substringAfter("private fun bonesSettings()").substringBefore("@Volatile private var bonesPick")
        assertFalse("waitForApp(" in body)
        assertTrue("gives up after two looks", "++noRow >= 2" in body)
        assertTrue("Stop is noticed while waiting", "&& !RunControl.stopRequested" in body)
    }
    @Test fun itsRowsAreReadInItsLanguages() {
        for (t in listOf("Games folder", "ゲームフォルダー", "Thư mục game", "게임 폴더", "Carpeta de juegos")) assertTrue(t, Regex(TapScripts.BONES_ROW).matches(t))
        for (t in listOf("Main games folder", "メインのゲームフォルダー", "Thư mục game chính", "기본 게임 폴더", "Carpeta de juegos principal")) assertTrue("1.2: $t", Regex(TapScripts.BONES_ROW).matches(t))
        for (t in listOf("Extra games folder 1", "サブのゲームフォルダー 2", "Thư mục game phụ 1", "보조 게임 폴더 1", "Carpeta de juegos adicional 2")) {
            assertTrue(t, Regex(TapScripts.BONES_EXTRA).matches(t)); assertFalse(t, Regex(TapScripts.BONES_ROW).matches(t))
        }
        for (t in listOf("No folder chosen", "未選択", "Ninguna carpeta elegida")) assertTrue(t, Regex(TapScripts.BONES_NONE).matches(t))
        assertFalse(Regex(TapScripts.BONES_ROW).matches("Save state folder"))
    }
    @Test fun itsFolderIsReadFromItsSettingsPage() {
        val page = listOf("Settings", "App", "Games folder", "/storage/emulated/0/ROMs/Xbox360", "The folder with your ISO files and other games.")
        assertEquals("/storage/emulated/0/ROMs/Xbox360", TapScripts.bonesPathIn(page))
        assertEquals("/storage/75D7-DC5F/ROMs/xbox360", TapScripts.bonesPathIn(listOf("/storage/75D7-DC5F/ROMs/\nxbox360")))
        assertNull(TapScripts.bonesPathIn(listOf("Games folder", "No folder chosen")))
        val two = listOf("App", "Main games folder", "/storage/emulated/0/ROMs/\nXbox360", "Extra games folder 1", "/storage/75D7-DC5F/more")
        assertEquals("/storage/emulated/0/ROMs/Xbox360", TapScripts.bonesPathIn(two))
        assertNull("an extra folder is not the main one", TapScripts.bonesPathIn(listOf("Main games folder", "No folder chosen", "Extra games folder 1", "/storage/75D7-DC5F/more")))
        assertTrue("none yet", TapScripts.bonesNeedsFolder(null) { true })
        assertTrue("a swapped card", TapScripts.bonesNeedsFolder("/storage/OLD/x") { false })
        assertFalse("yours is left alone", TapScripts.bonesNeedsFolder("/storage/emulated/0/My games") { true })
    }
    /** Its maker went from 1.102 to 1.2: read as dotted numbers that looks older, and the failure line told people to update the newest one. */
    @Test fun itsNewestVersionIsNeverCalledOlder() {
        val proven = AppManifest.parse(java.io.File("src/main/assets/manifest.json").readText()).apps.first { it.packageName == TapScripts.BONES }.provenVersions
        assertTrue("1.102" in proven && "1.2" in proven)
        for (v in listOf("1.2", "1.3", "1.102")) assertFalse(v, com.example.sdcardautoloadforandroidsetup.data.Build72cRules.versionKind(v, proven) == "older")
    }
    @Test fun itIsOfferedButNeverTickedForYou() {
        assertTrue(TapScripts.BONES in PickerRules.NEVER_AUTO_TICK)
        assertTrue(TapScripts.SETUP.any { it.packageName == TapScripts.BONES })
    }
}
