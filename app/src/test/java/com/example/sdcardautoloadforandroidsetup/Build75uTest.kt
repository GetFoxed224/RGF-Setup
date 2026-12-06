package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75uRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Build75uTest {
    private val ui = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup")

    @Test fun dolphinAddsTheCardFoldersWhenOnlyInternalOnesWithTheSameNameAreListed() {
        val listed = listOf("ISOPath0 = content://com.android.externalstorage.documents/tree/primary%3AROMs%2FGc",
            "ISOPath1 = content://com.android.externalstorage.documents/tree/primary%3AROMs%2Fwii")
        assertEquals(listOf("/storage/F929-FA97/Roms/Gc"), Build75uRules.dolphinMissing(listed, listOf("/storage/F929-FA97/Roms/Gc", "/storage/emulated/0/ROMs/wii")))
    }

    @Test fun dolphinSkipsFoldersAlreadyListedInAnyForm() {
        val listed = listOf("ISOPath0 = /storage/emulated/0/ROMs/Gc", "ISOPath1 = content://com.android.externalstorage.documents/tree/F929-FA97%3ARoms%2FWii")
        assertEquals(emptyList<String>(), Build75uRules.dolphinMissing(listed, listOf("/storage/emulated/0/ROMs/gc", "/storage/F929-FA97/Roms/Wii")))
        assertEquals(listOf("/storage/emulated/0/ROMs/Gc"), Build75uRules.dolphinMissing(emptyList(), listOf("/storage/emulated/0/ROMs/Gc", "/storage/emulated/0/ROMs/Gc")))
    }

    @Test fun melonDsNeverAsksForTheBiosFolderButWatermelonAndNightlyStillDo() {
        assertFalse(Build75uRules.melonChecksBios("me.magnum.melonds"))
        assertTrue(Build75uRules.melonChecksBios("me.magnum.melondualds"))
        assertTrue(Build75uRules.melonChecksBios("me.magnum.melonds.nightly"))
        assertTrue(ui.resolve("data/PostChecks.kt").readText().contains("Build75uRules.melonChecksBios(pkg)"))
    }

    @Test fun nethersx2MenuIsRetriedAndTheHookGrantsAllFilesItself() {
        val taps = ui.resolve("data/TapScripts.kt").readText()
        assertEquals(3, taps.split("Step.IfNotShown(\"Start BIOS|Start File\", menuRetry())").size - 1)
        val vm = ui.resolve("ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("Test run stopped: RGF Setup has no All files access"))
        assertTrue(vm.contains("appops set \${app.packageName} MANAGE_EXTERNAL_STORAGE allow"))
    }

    @Test fun scoutIsGoneFromTheApp() {
        for (f in listOf("ui/ResultsScreen.kt", "ui/TabsScreen.kt", "ui/Support.kt", "data/Build75rRules.kt"))
            assertFalse(f, ui.resolve(f).readText().contains("Scout"))
    }

    @Test fun duckStationAddsTheCardGamesFolderWhenItHoldsOnlyAnOldInternalOne() {
        val taps = ui.resolve("data/TapScripts.kt").readText()
        assertTrue(taps.contains("Step.IfNoGrant(\"psx\", listOf(Step.Try(fabAdd(\"psx\"))))"))
        // the grant test compares storage volumes: an internal grant never counts as the card's folder
        assertTrue(taps.contains("private fun fabAdd(system: String)"))
    }
}
