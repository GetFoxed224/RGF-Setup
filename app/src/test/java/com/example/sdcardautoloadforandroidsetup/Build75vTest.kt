package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75vRules
import com.example.sdcardautoloadforandroidsetup.data.Controllers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 75v: RG405V stock emulators updated in place, RG 55G1 Azahar folder box and ARMSX3 firmware browser chip. */
class Build75vTest {
    private val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup")

    @Test fun anOldStockCopyIsStale() {
        assertTrue(Build75vRules.staleStock("0.1-4196", listOf("0.1-8969-g611bb8fb4", "0.1-8974-g1efe969f7"), false)) // DuckStation
        assertTrue(Build75vRules.staleStock("v1.4-2953", listOf("v2.2n-4248", "v2.2n-3668"), false))                   // NetherSX2
        assertTrue(Build75vRules.staleStock("5.0-17269", listOf("2512", "2609b"), false))                              // Dolphin
        assertTrue(Build75vRules.staleStock("1.11.3", listOf("1.20.4"), false))                                         // PPSSPP
    }

    @Test fun aProvenOrNewerCopyIsNotStale() {
        assertFalse(Build75vRules.staleStock("0.1-8969-g611bb8fb4", listOf("0.1-8969-g611bb8fb4", "0.1-8974-g1efe969f7"), false))
        assertFalse(Build75vRules.staleStock("0.1-9000", listOf("0.1-8969", "0.1-8974"), false))
        assertFalse(Build75vRules.staleStock("2609b", listOf("2512", "2609b"), false))
        assertFalse(Build75vRules.staleStock("1.20.4", listOf("1.20.4"), false))
    }

    @Test fun aSystemAppOrUnreadableVersionOrNoProvenListIsNeverStale() {
        assertFalse(Build75vRules.staleStock("1.11.3", listOf("1.20.4"), true))
        assertFalse(Build75vRules.staleStock("", listOf("1.20.4"), false))
        assertFalse(Build75vRules.staleStock("1.0", emptyList(), false))
    }

    @Test fun theInstallPhaseUpdatesAStaleInstalledAppByTheUpdateRoute() {
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("(updateRun || staleStock(pkgForId(a.id))) && mayChange(pkgForId(a.id))"))
        assertTrue(vm.contains("if (proven.isEmpty() || pkg in UPDATE_NEVER) return false"))
    }

    @Test fun storageChipNamesTheCardVolumeOrInternal() {
        assertEquals("F929-FA97", Build75vRules.storageChip("/storage/F929-FA97/", false))
        assertEquals("Internal", Build75vRules.storageChip("/storage/emulated/0", true))
    }

    @Test fun armsx3BrowserUsesTheChipWhenDotDotDoesNothing() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun armsx3Firmware"), t.indexOf("ES-DE first run (its configurator"))
        assertTrue(fn.contains("switchStorage(p)"))
        assertTrue(fn.contains("tapLabel(chip, pkg)"))          // a finger tap when the press does nothing
        assertTrue(fn.contains("armsxBrowserPath"))              // 75t: the path line (spaces allowed) is still the guide
        assertTrue(src.resolve("data/Build72cRules.kt").readText().contains("(/.*)?\$"))
    }

    @Test fun armsx3FolderRowIsTappedWithAFingerWhenThePressDoesNothing() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun armsx3Firmware"), t.indexOf("ES-DE first run (its configurator"))
        assertTrue(fn.contains("for (attempt in 1..2)"))
        assertTrue(fn.contains("tapLabel(row(next), pkg)"))
        assertTrue(fn.indexOf("tapLabel(row(next), pkg)") < fn.indexOf("stayed in"))
    }

    @Test fun dolphinDuckStationAndNetherSx2HandleTheirUpdatedOrOldScreens() {
        val t = src.resolve("data/TapScripts.kt").readText()
        assertTrue(t.contains("from an old version of Dolphin"))
        assertTrue(t.contains("tapSetting(\"Default\")"))
        assertTrue(t.contains("IfShown(\"MUST migrate your save data\", listOf(Step.Press(\"^No$\""))
        assertTrue(t.contains("autoMap(\"Controller Port 1|^Port 1$\""))
    }

    @Test fun azaharAnswersTheLostWritePermissionsBoxWithTheCardFolder() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun azaharControls"), t.indexOf("val NETHERSX2_CLASSIC_TURNIP_CONTROLS"))
        val box = fn.indexOf("IfShown(\"lost write permissions\"")
        assertTrue(box > 0)
        assertTrue(fn.indexOf("PickFolder(AppHome.rel(pad.cardRoot, \"Azahar\"))", box) in box until fn.indexOf("Step.Press(\"Options\")"))
        assertTrue(fn.indexOf("Step.Press(\"OK\"", box) in box until fn.indexOf("PickFolder", box))
    }

    @Test fun theRg405vHasSticks() {
        assertEquals(false, Controllers.dpadOnlyByModel("RG405V"))
    }
}
