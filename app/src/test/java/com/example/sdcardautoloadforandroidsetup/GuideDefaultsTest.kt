package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.ByHandRules
import com.example.sdcardautoloadforandroidsetup.data.Controllers
import com.example.sdcardautoloadforandroidsetup.data.GuideDefaults
import com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Test 74n (GAP_FIX_PLAN.md M1 to M4). The files in src/test/resources/guide were pulled from a Retroid Pocket Duo on
 * 2 Dec 2026: "before" = as test 74m's Set Up left them, "by-hand" = after that one setting was changed in the app itself.
 * Each rule must turn the "before" file into what the app wrote by hand.
 */
class GuideDefaultsTest {
    private val g = GuideDefaults
    private fun res(name: String): String = listOf(File("src/test/resources/guide/$name"), File("app/src/test/resources/guide/$name")).first { it.isFile }.readText()
    private fun asset(name: String): String = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }.readText()
    private fun src(name: String): String = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$name"),
        File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$name")).first { it.isFile }.readText()

    // ---- M1: PPSSPP hotkeys ----

    @Test fun ppsspp_hotkeysMatchWhatPpssppWroteByHand() {
        val before = res("ppsspp-controls-before.ini")
        assertTrue("PPSSPP's file starts with a byte-order mark", before.startsWith("\uFEFF"))
        val edit = g.ppssppHotkeys(before)!!
        assertEquals(listOf("Save State" to "10-109:10-103", "Load State" to "10-109:10-102", "Exit App" to "10-109:10-108"), edit.set)
        // The app's own lines, with the built-in pad (device 10) in place of the injected test keys (device 1).
        val byHand = res("ppsspp-controls-by-hand.ini").replace("1-109:1-", "10-109:10-")
        assertEquals(byHand.trimEnd().lines(), edit.text.trimEnd().lines())
        assertTrue(edit.text.startsWith("\uFEFF[ControlMapping]"))
        assertEquals(1, Regex("\\[ControlMapping]").findAll(edit.text).count())
        // Every line that was there is still there, unchanged.
        assertTrue(edit.text.lines().containsAll(before.trimEnd().lines()))
    }

    @Test fun ppsspp_userMappingIsNeverReplaced_andSecondRunChangesNothing() {
        val once = g.ppssppHotkeys(res("ppsspp-controls-before.ini"))!!.text
        assertNull("second run", g.ppssppHotkeys(once))
        val own = "[ControlMapping]\nSelect = 10-109\nStart = 10-108\nL = 10-102\nR = 10-103\nSave State = 10-106\nExit App = \n"
        val edit = g.ppssppHotkeys(own)!!
        assertEquals(listOf("Load State" to "10-109:10-102"), edit.set) // their Save State and their cleared Exit App stay
        assertEquals("10-106", g.iniGet(edit.text, "ControlMapping", "Save State"))
        assertEquals("", g.iniGet(edit.text, "ControlMapping", "Exit App"))
    }

    @Test fun ppsspp_followsThePadPpssppMapped_andLeavesOddFilesAlone() {
        // Another handheld's pad: the chords are built from the file's own Select / Start / L / R.
        val other = "[ControlMapping]\nSelect = 20-4,10-109\nStart = 20-5\nL = 20-9\nR = 20-10\n"
        assertEquals(listOf("Save State" to "20-4:20-10", "Load State" to "20-4:20-9", "Exit App" to "20-4:20-5"), g.ppssppHotkeys(other)!!.set)
        assertNull("no section", g.ppssppHotkeys("Select = 10-109\n"))
        assertNull("no Select", g.ppssppHotkeys("[ControlMapping]\nStart = 10-108\n"))
        assertNull("empty file", g.ppssppHotkeys(""))
        // Select itself a chord: no single key to build on.
        assertNull(g.ppssppHotkeys("[ControlMapping]\nSelect = 10-1:10-2\nStart = 10-108\n"))
        // No R: only the hotkeys that can be built.
        assertEquals(listOf("Exit App"), g.ppssppHotkeys("[ControlMapping]\nSelect = 10-109\nStart = 10-108\n")!!.set.map { it.first })
    }

    @Test fun ppsspp_combosSwitchedOnOnlyWithChords() {
        val ini = "\uFEFF[General]\nRunCount = 2\n[Control]\nShowTouchControls = False\nAllowMappingCombos = False\nStrictComboOrder = False\n"
        val on = g.ppssppCombosOn(ini)!!
        assertEquals("True", g.iniGet(on, "Control", "AllowMappingCombos"))
        assertEquals(ini.replace("AllowMappingCombos = False", "AllowMappingCombos = True"), on) // nothing else moved
        assertNull(g.ppssppCombosOn(on))
        assertNull("no [Control]", g.ppssppCombosOn("[General]\nRunCount = 2\n"))
        assertTrue(g.ppssppUsesChords(res("ppsspp-controls-by-hand.ini")))
        assertFalse(g.ppssppUsesChords(res("ppsspp-controls-before.ini")))
        assertFalse(g.ppssppUsesChords("[ControlMapping]\nSave State = 10-106\n"))
    }

    @Test fun iniSet_seesTheFirstSectionBehindAByteOrderMark() {
        val bom = "\uFEFF[ControlMapping]\nPause = 10-104\n"
        val out = g.iniSet(bom, "ControlMapping", "Pause", "10-106")
        assertEquals("\uFEFF[ControlMapping]\nPause = 10-106\n", out)
        // The plain reader does not (that is how PPSSPP Gold's controls.ini once got a second section).
        assertNull(StandaloneLook.getKey(bom, "ControlMapping", "Pause"))
        assertEquals("10-104", g.iniGet(bom, "ControlMapping", "Pause"))
        assertTrue(src("ui/MainViewModel.kt").contains("GuideDefaults.iniSet(c, \"ControlMapping\", \"Exit App\", \"10-109:10-108\")"))
    }

    // ---- M2: Dolphin ----

    @Test fun dolphin_keysMatchWhatDolphinWroteByHand() {
        assertEquals(res("dolphin-GFX-by-hand.ini").trimEnd().lines().sorted(), g.dolphinShaders(res("dolphin-GFX-before.ini"))!!.trimEnd().lines().sorted())
        assertEquals("True", StandaloneLook.getKey(res("dolphin-GFX-by-hand.ini"), "Settings", "WaitForShadersBeforeStarting"))
        val (section, key, value) = g.DOLPHIN_SAVE_STATES
        assertEquals(value, StandaloneLook.getKey(res("dolphin-Dolphin-by-hand.ini"), section, key))
    }

    @Test fun dolphin_userChoiceIsKept_andAnEmptyFileGetsItsSection() {
        assertNull(g.dolphinShaders("[Settings]\nWaitForShadersBeforeStarting = False\n"))
        assertNull(g.dolphinShaders(res("dolphin-GFX-by-hand.ini")))
        assertEquals("True", StandaloneLook.getKey(g.dolphinShaders("")!!, "Settings", "WaitForShadersBeforeStarting"))
        // Save states ride in the list of Dolphin.ini keys RGF sets only where never set.
        assertTrue(Regex("Triple\\(\"Analytics\", \"PermissionAsked\", \"True\"\\),\\s*com\\.example\\.sdcardautoloadforandroidsetup\\.data\\.GuideDefaults\\.DOLPHIN_SAVE_STATES\\)")
            .containsMatchIn(src("ui/MainViewModel.kt")))
    }

    // ---- M3: Azahar ----

    @Test fun azahar_keysMatchWhatAzaharWroteByHand() {
        val edit = g.azaharGraphics(res("azahar-config-before.ini"))!!
        assertEquals(listOf("async_shader_compilation" to "true", "disable_right_eye_render" to "true"), edit.set)
        assertEquals(res("azahar-config-by-hand.ini").trimEnd().lines(), edit.text.trimEnd().lines())
        assertNull("second run", g.azaharGraphics(edit.text))
    }

    @Test fun azahar_userChoiceIsKept_andTheTierGateHolds() {
        val own = "[Renderer]\nasync_shader_compilation = false\ndisable_right_eye_render = \n"
        val edit = g.azaharGraphics(own)!!
        assertEquals(listOf("disable_right_eye_render" to "true"), edit.set)
        assertEquals("false", StandaloneLook.getKey(edit.text, "Renderer", "async_shader_compilation"))
        assertNull("no [Renderer]", g.azaharGraphics("[Layout]\nlayout_option = 1\n"))
        assertFalse(g.azaharAllowed(1)); assertTrue(g.azaharAllowed(2)); assertTrue(g.azaharAllowed(4))
        // The layout RGF set for two screens is not touched.
        assertEquals("1", StandaloneLook.getKey(g.azaharGraphics(res("azahar-config-before.ini"))!!.text, "Layout", "layout_option"))
    }

    @Test fun azahar_undoLineOnlyWhenRgfSetIt() {
        val done = listOf(RunResult("Azahar", "org.azahar_emu.azahar", g.PART, RunStatus.DONE))
        val checked = listOf(RunResult("Azahar", "org.azahar_emu.azahar", g.PART, RunStatus.CHECKED))
        assertTrue(ByHandRules.shown("done:guide settings", "org.azahar_emu.azahar", done, false, false, false))
        assertFalse(ByHandRules.shown("done:guide settings", "org.azahar_emu.azahar", checked, false, false, false))
        assertFalse(ByHandRules.shown("done:guide settings", "org.azahar_emu.azahar", emptyList(), false, false, false))
        assertFalse(ByHandRules.shown("done:guide settings", "other", done, false, false, false))
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("id") }
        for (id in listOf("azahar", "azaharrf")) {
            val lines = apps.getValue(id).getJSONArray("byHandLines").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
            assertTrue(id, lines.any { it.getString("when") == "done:" + g.PART && it.getString("text").contains("Disable Right Eye Render") })
        }
    }

    // ---- M4: Cemu ----

    @Test fun cemu_driverTagMatchesWhatCemuWroteByHand() {
        val before = res("cemu-settings-before.xml")
        val byHand = res("cemu-settings-by-hand.xml")
        assertEquals("", g.cemuChosenDriver(before))
        val chosen = g.cemuChosenDriver(byHand)
        assertTrue(chosen, chosen.startsWith("/storage/emulated/0/Android/data/info.cemu.cemu/files/customDrivers/"))
        // Writing that same folder into the "before" file gives the app's own file.
        assertEquals(byHand.trimEnd().lines(), g.cemuSetDriver(before, chosen)!!.trimEnd().lines())
        assertNull("a chosen driver is never replaced", g.cemuSetDriver(byHand, "/x/rgf-other"))
    }

    @Test fun cemu_driverTagShapes() {
        val path = "/storage/emulated/0/Android/data/info.cemu.cemu/files/customDrivers/rgf-Turnip-Duo-v5.1"
        assertEquals(path, g.cemuChosenDriver(g.cemuSetDriver("<content>\n    <custom_driver_path/>\n</content>\n", path)!!))
        assertEquals(path, g.cemuChosenDriver(g.cemuSetDriver("<content>\n    <logflag>0</logflag>\n</content>\n", path)!!))
        assertNull("not Cemu's file", g.cemuSetDriver("", path))
        assertEquals("rgf-Turnip-Duo-v5.1", g.cemuDriverFolder("Turnip-Duo-v5.1.zip"))
        assertEquals("rgf-turnip_mrpurple_T22-toasted", g.cemuDriverFolder("turnip_mrpurple_T22-toasted.adpkg.zip"))
        assertEquals("rgf-a_b_c", g.cemuDriverFolder("a b/../c.zip".replace("/../", " ")))
        assertFalse(g.cemuDriverFolder("../../evil.zip").contains('/'))
        val meta = "{\n  \"schemaVersion\": 1,\n  \"name\": \"Turnip Duo v5.1\",\n  \"libraryName\": \"libvulkan_freedreno.so\"\n}"
        assertEquals("libvulkan_freedreno.so", g.driverLibrary(meta))
        assertEquals("Turnip Duo v5.1", g.driverName(meta))
        assertNull("a path is not a library name", g.driverLibrary("{\"libraryName\": \"../x.so\"}"))
    }

    @Test fun cemu_gamePadTemplateIsWhatCemuWroteByHand() {
        val byHand = res("cemu-controller0-gamepad-by-hand.xml") // Cemu's "Setup all inputs", then Axis range set to 130 %
        val template = asset(g.cemuTemplate(true))
        assertEquals("Wii U GamePad", g.cemuProfileType(template))
        assertEquals("Wii U Pro Controller", g.cemuProfileType(asset(g.cemuTemplate(false))))
        assertEquals("Wii U GamePad", g.cemuType(true)); assertEquals("Wii U Pro Controller", g.cemuType(false))
        val filled = template.replace("{{UUID}}", "0000000000000000000000000000000000000000").replace("{{NAME}}", "Retroid Pocket Controller")
        // By hand only the left stick ("Axis") was moved to 130 %; the template gives both sticks the same range.
        val want = byHand.replaceFirst("<rotation>\n\t\t\t<deadzone>0.25</deadzone>\n\t\t\t<range>1</range>", "<rotation>\n\t\t\t<deadzone>0.25</deadzone>\n\t\t\t<range>1.3</range>")
        assertEquals(want.trimEnd().lines(), filled.replace("{{STICK_RANGE}}", "1.3").trimEnd().lines())
        assertFalse(filled.replace("{{STICK_RANGE}}", "1").contains("{{"))
        // The Pro template has no range marker, so nothing changes where there is one screen.
        assertFalse(asset(g.cemuTemplate(false)).contains("STICK_RANGE"))
    }

    @Test fun cemu_stickRangeOnlyOnTheDuo() {
        assertEquals("1.3", g.cemuStickRange("Retroid Pocket Duo"))
        assertEquals("1.3", g.cemuStickRange("Retroid_Pocket_Duo"))
        for (m in listOf("AYN Thor", "Retroid Pocket 6", "RG DS", "")) assertEquals(m, "1", g.cemuStickRange(m))
        assertEquals("1.3", g.cemuStickRange("Retroid Pocket Duo Lite"))  // 76y73: the Duo Lite family has the Duo's range (owner 21 Dec)
        assertEquals(false, Controllers.dpadOnlyByModel("Retroid Pocket Duo"))
    }

    @Test fun cemu_byHandLines() {
        val cemu = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "cemu" }
        val lines = cemu.getJSONArray("byHandLines").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val driver = lines.first { it.getString("when") == "Turnip" }
        val done = listOf(RunResult("Cemu (DS)", g.CEMU, g.TURNIP, RunStatus.DONE))
        assertFalse("hidden once RGF chose the driver", ByHandRules.shown(driver.getString("when"), g.CEMU, done, false, true, true))
        assertTrue(ByHandRules.shown(driver.getString("when"), g.CEMU, emptyList(), false, true, true))
        assertFalse("no Turnip on this handheld", ByHandRules.shown(driver.getString("when"), g.CEMU, emptyList(), false, true, false))
        assertTrue(lines.any { it.getString("when") == "always" && it.getString("text").contains("Hotkey settings") })
    }

    // ---- the rules of the build ----

    @Test fun noEdenKeyAndNothingPerGame() {
        val code = src("data/GuideDefaults.kt").lines().filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") || it.trim().startsWith("/**") }.joinToString("\n")
        assertFalse("Eden is never touched", Regex("(?i)eden").containsMatchIn(code))
        // One call in the run, after the Turnip scripts and PPSSPP's own file edit.
        val vm = src("ui/MainViewModel.kt")
        assertEquals(1, Regex("\n\\s+guideDefaults\\(sdRoot\\)").findAll(vm).count())
        assertTrue(vm.indexOf("guideDefaults(sdRoot) //") > vm.indexOf("runTapScripts(taps.TURNIP"))
        // The steps that depend on the handheld are gated: hotkeys by a built-in pad, Azahar by tier, Cemu by a chosen Turnip.
        val fn = vm.substringAfter("private fun guideDefaults(sdRoot: File) {").substringBefore("\n    }\n")
        assertTrue(fn.contains("if (builtInPad() != null) {") && fn.contains("for (pkg in listOf(guide.PPSSPP, guide.PPSSPP_GOLD))"))
        assertTrue(fn.contains("_uiState.value.tier"))
        assertTrue(fn.contains("for ((pkg, name) in guide.CEMU_FAMILY) if (turnipZip.isNotBlank()) attempt(name, pkg, guide.TURNIP)"))
    }

    @Test fun goldGetsHotkeysInItsOwnFolder() {
        // Test 74s (owner, 2 Dec): the Thor has /PSP (PPSSPP) and Roms/roms/psp/PSP (Gold).
        val main = File("/card/PSP/SYSTEM/ppsspp.ini"); val nested = File("/card/Roms/roms/psp/PSP/SYSTEM/ppsspp.ini")
        val both = setOf(GuideDefaults.PPSSPP, GuideDefaults.PPSSPP_GOLD)
        val o = GuideDefaults.ppssppOwners(listOf(GuideDefaults.PPSSPP to main, GuideDefaults.PPSSPP_GOLD to nested)) { it in both }
        assertEquals(listOf(main), o[GuideDefaults.PPSSPP]); assertEquals(listOf(nested), o[GuideDefaults.PPSSPP_GOLD])
        // Only Gold installed: the main folder is Gold's.
        val g = GuideDefaults.ppssppOwners(listOf(GuideDefaults.PPSSPP to main)) { it == GuideDefaults.PPSSPP_GOLD }
        assertEquals(listOf(main), g[GuideDefaults.PPSSPP_GOLD]); assertNull(g[GuideDefaults.PPSSPP])
    }
}
