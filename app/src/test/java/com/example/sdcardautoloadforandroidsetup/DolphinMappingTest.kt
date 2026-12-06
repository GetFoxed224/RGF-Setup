package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.DolphinMapping
import com.example.sdcardautoloadforandroidsetup.data.ParkRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DolphinMappingTest {
    private fun asset(name: String): String {
        val f = listOf(File("src/main/assets/controls/$name"), File("app/src/main/assets/controls/$name")).first { it.isFile }
        return f.readText()
    }

    /** What the RG557's Anbernic Dolphin 2609b shows (maps/dumps/dolphin-rg557/SUMMARY.txt, 27 Nov). */
    private val rg557 = mapOf(
        "/Device" to "Android/1/retrogame_joypad",
        "Buttons/A" to "`Button A`", "Buttons/B" to "`Button B`", "Buttons/X" to "`Button X`", "Buttons/Y" to "`Button Y`",
        "Buttons/Z" to "`Button R1`", "Buttons/Start" to "Start",
        "Main Stick/Up" to "`Axis 1-`", "Main Stick/Down" to "`Axis 1+`", "Main Stick/Left" to "`Axis 0-`", "Main Stick/Right" to "`Axis 0+`",
        "Main Stick/Modifier" to "`Button L3`",
        "C-Stick/Up" to "`Axis 14-`", "C-Stick/Down" to "`Axis 14+`", "C-Stick/Left" to "`Axis 11-`", "C-Stick/Right" to "`Axis 11+`",
        "Triggers/L" to "`Button L2`", "Triggers/R" to "`Button R2`", "Triggers/L-Analog" to "`Button L2`", "Triggers/R-Analog" to "`Button R2`",
        "D-Pad/Up" to "`Axis 16-`", "D-Pad/Down" to "`Axis 16+`", "D-Pad/Left" to "`Axis 15-`", "D-Pad/Right" to "`Axis 15+`"
    )

    @Test fun rg557AlreadyMatchesTemplate() {
        val want = DolphinMapping.template(asset("dolphin_gcpad.ini"))
        assertEquals(22, want.size) // 6 buttons, 4 + 4 sticks, 4 triggers, 4 D-pad; no Device, no Rumble
        assertEquals(emptyList<String>(), DolphinMapping.differences(rg557, want))
    }

    @Test fun onlyDifferingRowsAreListed() {
        val want = DolphinMapping.template(asset("dolphin_gcpad.ini"))
        val shown = rg557 + mapOf("Buttons/Z" to "`Button L1`", "C-Stick/Up" to "") - "D-Pad/Left"
        assertEquals(listOf("Buttons/Z", "C-Stick/Up", "D-Pad/Left"), DolphinMapping.differences(shown, want))
    }

    @Test fun dpadOnlyTemplateWantsTheDpadOnTheMainStick() {
        val want = DolphinMapping.template(asset("dolphin_gcpad_dpad.ini"))
        assertEquals(listOf("Main Stick/Up", "Main Stick/Down", "Main Stick/Left", "Main Stick/Right"), DolphinMapping.differences(rg557, want))
    }

    @Test fun rowsFollowHeadersAcrossScreens() {
        // The top of a screen under "Control Stick" (its header scrolled off), then the C Stick header.
        val items = listOf(
            Triple("x:id/text_setting_name", "Up", 209), Triple("x:id/text_setting_description", "`Axis 1-`", 225),
            Triple("x:id/text_header_name", "C Stick", 412),
            Triple("x:id/text_setting_name", "Up", 513), Triple("x:id/text_setting_description", "`Axis 14-`", 575),
            Triple("x:id/text_setting_name", "START", 700), Triple("x:id/text_setting_name", "Down", 900)
        )
        val rows = DolphinMapping.rows(items, "Control Stick").map { it.first to it.second }
        assertEquals(listOf("Main Stick/Up" to "`Axis 1-`", "C-Stick/Up" to "`Axis 14-`", "C-Stick/Start" to ""), rows)
        assertEquals("Buttons/Start", DolphinMapping.key("Buttons", "START"))
        assertEquals("/Device", DolphinMapping.key("", "Device"))
    }

    @Test fun parkOnlyWhenDoneIsNotPressable() {
        // Cocoon's Platform database: a greyed-out Finish while the download runs is not "done".
        assertTrue(ParkRules.parkNow(ParkRules.doneShown(listOf("Platform database" to true, "Finish" to false), "^Finish$")))
        assertFalse(ParkRules.parkNow(ParkRules.doneShown(listOf("Finish" to true), "^Finish$")))
        assertTrue(ParkRules.parkNow(ParkRules.doneShown(listOf("Importing games…" to true), "^Imported \\d+ games!?$")))
        assertFalse(ParkRules.parkNow(ParkRules.doneShown(listOf("Imported 4694 games!" to true), "^Imported \\d+ games!?$")))
        assertFalse(ParkRules.parkNow(doneShown = false, parkingOn = false))
    }

    @Test fun armsx3CompileParksOnceCounting() {
        assertTrue(ParkRules.parkCompile("com.armsx3", compiling = true, count = "19 of 76", parkingOn = true))
        assertFalse(ParkRules.parkCompile("com.armsx3", compiling = true, count = "", parkingOn = true))
        assertFalse(ParkRules.parkCompile("com.armsx2", compiling = true, count = "19 of 76", parkingOn = true))
        assertFalse(ParkRules.parkCompile("com.armsx3", compiling = true, count = "19 of 76", parkingOn = false))
    }

    @Test fun lastWaitingAppStaysInFront() {
        // Thor 72x, 2 Dec: ARMSX3 only, RGF swapped back 3 times; at the end with one app waiting it now stays on screen.
        assertTrue(ParkRules.stayInFront(finalWait = true, waiting = 1))
        assertFalse(ParkRules.stayInFront(finalWait = true, waiting = 2))   // two waiting: they take turns
        assertFalse(ParkRules.stayInFront(finalWait = false, waiting = 1))  // mid-run: other apps are set up meanwhile
        assertFalse(ParkRules.stayInFront(finalWait = true, waiting = 0))
    }
}
