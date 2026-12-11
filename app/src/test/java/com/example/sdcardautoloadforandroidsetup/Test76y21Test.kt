package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.TapScripts
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76y21 (owner, 11 Dec 2026): PPSSPP 2.0 supported beside 1.20.4 (crawled on the AYN Thor). */
class Test76y21Test {
    private fun asset(name: String): String = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }.readText()

    @Test fun ppssppVersionPicksItsKeys() {
        assertTrue(TapScripts.ppssppTwo("v2.0"))
        assertTrue(TapScripts.ppssppTwo("v2.1.3"))
        assertFalse(TapScripts.ppssppTwo("v1.20.4"))
        assertFalse(TapScripts.ppssppTwo("1.19"))
        assertFalse(TapScripts.ppssppTwo(""))
    }

    @Test fun azaharPicksTheNewestOfTwoTurnips() {
        val r = com.example.sdcardautoloadforandroidsetup.data.DriverRules
        fun card(name: String, on: Boolean) = listOf(com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("", "org.azahar_emu.azahar:id/radio_button", on), com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row(name, "org.azahar_emu.azahar:id/title", null))
        // Thor, 11 Dec: System on, T31 and T30 installed, nothing pressed before 76y22.
        val rows = card("System GPU driver", true) + card("Turnip Adreno Driver T31 (@Mr_Purple_666)", false) + card("Turnip Adreno Driver T30 (@Mr_Purple_666)", false)
        org.junit.Assert.assertEquals(2, r.toSelect(rows, "T31"))
        org.junit.Assert.assertEquals(2, r.toSelect(rows, null)) // the highest number without a hint
        org.junit.Assert.assertEquals(4, r.toSelect(rows, "T30"))
        // One already chosen by the user: left as it is.
        val chosen = card("System GPU driver", false) + card("Turnip Adreno Driver T31 (@Mr_Purple_666)", false) + card("Turnip Adreno Driver T30 (@Mr_Purple_666)", true)
        org.junit.Assert.assertNull(r.toSelect(chosen, "T31"))
    }

    @Test fun bothPpssppVersionsProven() {
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps")
        val pp = (0 until apps.length()).map { apps.getJSONObject(it) }.first { it.getString("package") == "org.ppsspp.ppsspp" }
        val v = pp.getJSONArray("provenVersions").let { a -> (0 until a.length()).map { a.getString(it) } }
        assertTrue("v1.20.4" in v && "v2.0" in v)
    }
}
