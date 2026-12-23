package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75xRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Build75xTest {
    private val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup")
    private val old = "/storage/F929-FA97"

    @Test fun aFreshScreenInsideTheFolderIsRecognised() =
        assertEquals("/storage/F929-FA97/Emulator APKs",
            Build75xRules.armsxBrowserNow(old, "Emulator APKs", listOf("Install PS3 firmware", "/storage/F929-FA97/Emulator APKs", "Cancel", "..", "PS3UPDAT.PUP", "196.6 MB")))

    @Test fun theStaleScreenIsNotMoved() =
        assertNull(Build75xRules.armsxBrowserNow(old, "Emulator APKs", listOf("/storage/F929-FA97", "Internal", "F929-FA97", "DCIM", "Documents", "Download", "Emulator APKs", "Es-De", "Movies")))

    @Test fun aGoneRowWithDotDotListedMeansMovedEvenIfThePathLineIsUnchanged() {
        assertEquals("/storage/F929-FA97/Emulator APKs", Build75xRules.armsxBrowserNow(old, "Emulator APKs", listOf("/storage/F929-FA97", "..", "PS3UPDAT.PUP")))
        assertNull(Build75xRules.armsxBrowserNow(old, "Emulator APKs", listOf("/storage/F929-FA97", "..", "📁 Emulator APKs")))
    }

    @Test fun dotDotNeverUsesTheGoneRowBranch() =
        assertNull(Build75xRules.armsxBrowserNow(old, "..", listOf("/storage/F929-FA97", "..", "DCIM")))

    @Test fun theBrowserWalkReadsFreshEverywhere() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun armsx3Firmware"), t.indexOf("ES-DE first run (its configurator"))
        assertTrue(fn.contains("fun texts(): List<String> { TapHelper.freshen()"))
        assertTrue(fn.contains("fun path(): String? = texts()"))
        assertTrue(fn.indexOf("TapHelper.freshen()", fn.indexOf("val file = rel.last()")) < fn.indexOf("findRow(row(file)"))
        assertTrue(fn.indexOf("armsxBrowserNow(p, next, texts())", fn.indexOf("for (attempt")) < fn.indexOf("tapLabel(row(next), pkg)"))
        assertTrue(fn.indexOf("tapLabel(row(next), pkg)") < fn.indexOf("stayed in"))
        val tap = t.substring(t.indexOf("private fun tapLabel"))
        assertTrue(tap.substring(0, 300).contains("TapHelper.freshen()"))
    }

    @Test fun theStockNetherSx2IsSkippedOnlyWhenOlderThanProven() {
        val proven = listOf("v2.2n-4248", "v1.5-3668", "v1.5-4248")
        assertTrue(Build75xRules.skipOldStock("xyz.aethersx2.android", "v1.4-2953", proven))
        org.junit.Assert.assertFalse(Build75xRules.skipOldStock("xyz.aethersx2.android", "v1.5-4248", proven))
        org.junit.Assert.assertFalse(Build75xRules.skipOldStock("xyz.aethersx2.tturnip", "v1.4-2953", proven))
    }

    @Test fun dolphinScrollsBackToItsDeviceRowBeforePressingDefault() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val i = t.indexOf("gcRead scrolled the page down")
        assertTrue(i > 0 && t.indexOf("tapSetting(\"Default\")", i) > i)
    }

    @Test fun theStallGuardFiresAtThreeMinutesNotBefore() {
        org.junit.Assert.assertFalse(Build75xRules.stalled(0, 179_999))
        assertTrue(Build75xRules.stalled(0, 180_000))
        assertTrue(Build75xRules.stalled(1_000, 200_000))
    }

    @Test fun theStallLineNamesTheStepAndTheScreen() {
        val l = Build75xRules.stallLine("ps3", 181_000, listOf("Roms", " ", "Samsung SD card", "USE THIS FOLDER"))
        assertTrue(l.contains("ps3")); assertTrue(l.contains("181 s")); assertTrue(l.contains("Roms | Samsung SD card | USE THIS FOLDER"))
        assertTrue(Build75xRules.stallLine("ps3", 1, emptyList()).contains("nothing could be read"))
    }

    @Test fun everyFolderPickIsGuardedAndTheRowSearchIsBounded() {
        val t = src.resolve("data/TapScripts.kt").readText()
        assertTrue(t.contains("try { return pickFolderWalk(path, file, root) } finally { guard.interrupt() }"))
        assertTrue(t.contains("Build75xRules.PICKER_STALL_MS"))
        val row = t.substring(t.indexOf("private fun pressFolderRow"), t.indexOf("fun pickerPathSignature") .let { if (it < 0) t.indexOf("Test 75d: the picker's path bar as one string") else it })
        assertTrue(row.contains("TapHelper.scrollForward(PICKER)") && row.contains("TapHelper.freshen() // 76a") && row.contains("ROW_SEARCH_MS"))
    }

    @Test fun onlyDolphinsOwnDefaultDeviceIsReplaceable() {
        assertTrue(Build75xRules.replaceableDolphinDevice("Android/0/Touchscreen"))
        assertTrue(Build75xRules.replaceableDolphinDevice("Android/1/touchscreen"))
        assertTrue(Build75xRules.replaceableDolphinDevice(""))
        assertTrue(Build75xRules.replaceableDolphinDevice("Emulated"))
        org.junit.Assert.assertFalse(Build75xRules.replaceableDolphinDevice("Android/3/Xbox Wireless Controller"))
        org.junit.Assert.assertFalse(Build75xRules.replaceableDolphinDevice("Android/2/retrogame_joypad "))
    }

    @Test fun dolphinReplacesOnlyAReplaceableDeviceAndReadsItBack() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val i = t.indexOf("Build75xRules.replaceableDolphinDevice(device)")
        assertTrue(i > 0)
        assertTrue(t.indexOf("TapHelper.scrollAllToStart(DOLPHIN_PKG, 30)", i) > i)
        assertTrue(t.indexOf("shown = gcRead(); device = shown[\"/Device\"]", i) > i)
        assertTrue(t.indexOf("so it was left as it is (set it by hand)", i) > i)
    }

    @Test fun azaharTurnipIsOnlyReadBackWhenItsManagerShowsTheDriver() {
        assertTrue(Build75xRules.azaharTurnipUsable(true, true))
        org.junit.Assert.assertFalse(Build75xRules.azaharTurnipUsable(true, false))
        org.junit.Assert.assertFalse(Build75xRules.azaharTurnipUsable(false, false)) // the app closed itself
        assertTrue(Build75xRules.AZAHAR_TURNIP_CRASH_NOTE.contains("GPU driver tile"))
    }

    @Test fun azaharTurnipInstallIsOptionalAndTheOutcomeIsANoteNotAnError() {
        val t = src.resolve("data/TapScripts.kt").readText()
        // GammaOS fork: AZAHAR_RF_TURNIP (GammaOS only) sits between them; it is left out of the text checked here.
        val all = t.substring(t.indexOf("val AZAHAR_TURNIP = "), t.indexOf("val DOLPHIN_TURNIP = Script"))
        val rf = all.indexOf("val AZAHAR_RF_TURNIP")
        val fn = if (rf < 0) all else all.substring(0, rf) + all.substring(all.indexOf("\n    }\n", rf) + 7)
        assertTrue(fn.contains("Step.Try(listOf(") && fn.indexOf("Step.Try(listOf(") < fn.indexOf("Step.IfNotShown"))
        assertTrue(fn.contains("Step.Do { azaharTurnipOutcome("))
        assertTrue(fn.contains("problem = false"))
        org.junit.Assert.assertFalse(fn.contains("Step.GamepadKey(4), Step.Pause(1_500)"))
    }

    @Test fun dolphinAnswersTheDefaultConfirmationBeforeChoosingTheDevice() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val i = t.indexOf("tapSetting(\"Default\")", t.indexOf("val opened") - 1500)
        assertTrue(i > 0)
        assertTrue(t.indexOf("Are you sure", i) in i until t.indexOf("val opened = tapSetting(\"Device\")"))
    }

    @Test fun aCrashedStepIsRetriedOnceThenBecomesANote() {
        assertTrue(Build75xRules.retryAfterCrash(true, false))
        org.junit.Assert.assertFalse(Build75xRules.retryAfterCrash(true, true))
        org.junit.Assert.assertFalse(Build75xRules.retryAfterCrash(false, false))
        // The RG 55G1 path: the second open did not start ("it didn't open (launcher is in front)"), no new crash record, the first one is on record.
        assertTrue(Build75xRules.stillBrokenAfterCrash(true, "it didn't open (com.android.launcher3 is in front)"))
        assertTrue(Build75xRules.stillBrokenAfterCrash(true, "\"Options\" didn't appear"))   // a step failing because of the crash, not only the open
        org.junit.Assert.assertFalse(Build75xRules.stillBrokenAfterCrash(true, null))      // the retry worked
        org.junit.Assert.assertFalse(Build75xRules.stillBrokenAfterCrash(false, "something else"))
        val (line, todo) = Build75xRules.crashedOnOpen("Citra (MMJ)")
        assertTrue(line.contains("twice") && todo.contains("by hand"))
    }

    @Test fun theRunRetriesACrashedAppOnceAndKeepsTheSecondCrashOutOfTheErrors() {
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        val a = vm.indexOf("Build75xRules.retryAfterCrash(")
        assertTrue(a > 0 && vm.indexOf("err = once()", a) > a)
        assertTrue(vm.contains("else if (pkg in crashedTwice)"))
        assertTrue(vm.contains("stillBrokenAfterCrash(PostChecks.crashedSince(pkg, began) != null, err)) crashedTwice += pkg"))
    }

    @Test fun dolphinRowNameFloorFits160DpiScreens() {
        assertTrue(Build75xRules.MIN_ROW_NAME_PX <= 22)   // the RG405V row name is 22 px tall
        assertTrue(Build75xRules.MIN_ROW_NAME_PX >= 12)
        assertTrue(src.resolve("data/TapScripts.kt").readText().contains("it.name.bounds.height() >= Build75xRules.MIN_ROW_NAME_PX"))
    }

    @Test fun citraFolderIsAddedOnceOnlyAndACrashGivesTheClearDataNote() {
        assertTrue(Build75xRules.citraFolderAlreadyAdded(emptyList(), "n3ds", true))
        // 76y66: the screen decides (RG DDS: cleared data, old marker on the card).
        val empty = listOf("Citra", "Add Folder to Library", "Settings", "More options", "Pull to refresh\nLong press game to edit cheat\nFile Support: .CCI, .CXI, .3DS, .3DSX")
        org.junit.Assert.assertEquals(false, Build75xRules.citraListHasGames(empty))
        org.junit.Assert.assertEquals(true, Build75xRules.citraListHasGames(listOf("Citra", "Add Folder to Library", "Settings", "Art Academy")))
        org.junit.Assert.assertNull(Build75xRules.citraListHasGames(listOf("Show roots")))
        assertTrue(Build75xRules.has3dsGame(listOf("Art Academy (USA).cci")))
        org.junit.Assert.assertFalse(Build75xRules.has3dsGame(listOf("systeminfo.txt", "readme.zip")))
        assertTrue(Build75xRules.citraFolderAlreadyAdded(listOf("All", "N3DS"), "n3ds", false))
        org.junit.Assert.assertFalse(Build75xRules.citraFolderAlreadyAdded(listOf("All", "nds"), "n3ds", false))
        assertEquals("citra-n3ds-added-retroidpocket6-b6b921865.txt", Build75xRules.citraAddedMarker("Retroid Pocket 6", "b6b921865"))
        assertTrue(Build75xRules.crashedOnOpen("Citra (MMJ)", "org.citra.emu").second.contains("clear Citra's data in Android Settings > Apps"))
        assertTrue(Build75xRules.crashedOnOpen("Eden", "dev.eden.eden_emulator").second.contains("Open it once by hand"))
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("val CITRA_MMJ_SETUP"), t.indexOf("private const val CITRA = "))
        assertTrue(fn.contains("citraMarkerSet(pad)") && fn.contains("Step.IfNotShown(\"(?i)^\" + Regex.escape(n3ds.name)") && fn.contains("citraMarkAdded(pad)"))
        assertTrue(fn.indexOf("citraMarkAdded(pad)") > fn.indexOf("Step.PickRomFolder(\"n3ds\")"))
    }

    @Test fun theTestHookClosesALeftoverResultsPage() {
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        val a = vm.indexOf("Test run requested over adb")
        assertTrue(vm.indexOf("if (_uiState.value.resultsOpen) openResults(false)", a) in a..(a + 800))
    }

    @Test fun theCleanUpMarginCoversAppsStartedJustBeforeTheRun() {
        val ps = listOf("15:17 emu.x360mobile.com", "15:17 info.cemu.cemu", "02:00:00 com.someone.else").joinToString("\n")
        val age = 14 * 60 + 51 + Build75xRules.CLOSE_MARGIN_SEC
        assertEquals(setOf("emu.x360mobile.com", "info.cemu.cemu"), com.example.sdcardautoloadforandroidsetup.data.Build75kRules.startedDuringRun(ps, age))
        assertTrue(src.resolve("ui/MainViewModel.kt").readText().contains("/ 1000 + com.example.sdcardautoloadforandroidsetup.data.Build75xRules.CLOSE_MARGIN_SEC"))
    }
}
