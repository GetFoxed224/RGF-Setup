package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build76y91Rules
import com.example.sdcardautoloadforandroidsetup.data.PickerRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Build76y91Test {
    private val src = File("src/main/java/com/example/sdcardautoloadforandroidsetup")

    @Test fun joeySignInNeedsSignOutAndTheSameName() {
        val page = listOf("Account", "SomeUser", "3 points · 10 softcore points", "Sign out")
        assertTrue(Build76y91Rules.signedInShown(page, "someuser"))
        assertFalse(Build76y91Rules.signedInShown(page, "OtherUser"))
        assertFalse(Build76y91Rules.signedInShown(listOf("Account", "SomeUser", "Sign in"), "SomeUser"))
        assertFalse(Build76y91Rules.signedInShown(page, null))
    }

    @Test fun dualPickAddsTwoScreenAppsAndFrontEndsToTheTicks() {
        val pk = mapOf("retroarch" to "com.retroarch.aarch64", "azahar" to "org.azahar_emu.azahar", "melonds" to "me.magnum.melonds",
            "iisu" to "com.iisulauncher", "cocoon" to "rip.moth.cocoonshell", "daijisho" to "com.magneticchen.daijishou",
            "gbads" to "io.github.kyannon.gbads", "azaharplus" to "io.github.azaharplus.android")
        // The usual list (golden) plus the two-screen apps; daijisho is neither, azaharplus is unsupported here.
        val rows = pk.keys.map { PickerRules.Row(it, supported = it != "azaharplus", golden = it == "retroarch" || it == "azahar") } +
            PickerRules.Row("x360", supported = true, golden = true, neverAuto = true)
        val out = Build76y91Rules.dualPick(rows, emptySet()) { pk[it] }
        assertEquals(setOf("retroarch", "azahar", "melonds", "iisu", "cocoon", "gbads"), out)
    }

    @Test fun vitaTouchButtonsStayByHandAndTheButtonShowsOnTwoScreensOnly() {
        val taps = File(src, "data/TapScripts.kt").readText()
        assertTrue(taps.contains("val EXTRAS = emptyList<Script>()") && !taps.contains("VITA3K_TOUCH"))
        val picker = File(src, "ui/AppPickerScreen.kt").readText()
        assertTrue(picker.contains("if (state.dualScreenOffered)") && picker.contains("pickPreset(\"dual\")"))
    }
}
