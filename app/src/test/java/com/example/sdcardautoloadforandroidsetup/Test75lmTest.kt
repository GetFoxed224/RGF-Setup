package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75lRules
import com.example.sdcardautoloadforandroidsetup.data.ButtonLayout
import com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules as R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test 75l (iiSU gets its own run) and 75m (button layout). */
class Test75lmTest {
    private val iisu = Build75lRules.IISU_PKG
    private val min = 60_000L

    // ---- 75l ----
    @Test fun fullRunSkipsIisu() {
        assertTrue(Build75lRules.skipIisuHere(iisu, null))
        assertTrue(Build75lRules.skipIisuHere(iisu, setOf(iisu, "org.ppsspp.ppsspp")))
        assertFalse(Build75lRules.skipIisuHere("org.ppsspp.ppsspp", null))
    }
    @Test fun iisuOwnRunOnlyAlone() {
        assertTrue(Build75lRules.isIisuOwnRun(setOf(iisu)))
        assertFalse(Build75lRules.isIisuOwnRun(null))
        assertFalse(Build75lRules.isIisuOwnRun(setOf(iisu, "x")))
        assertFalse(Build75lRules.skipIisuHere(iisu, setOf(iisu)))
    }
    @Test fun skipTextsArePlain() {
        assertEquals("Set up iiSU on its own: Apps tab > iiSU > Set up", Build75lRules.IISU_SKIP_TODO)
        assertFalse(Build75lRules.IISU_SKIP_LINE.contains("error", true))
    }
    private val log1 = "I OnboardingPrep: AssetPrep phase start phase=IndexingRoms\n"
    private val log2 = log1 + "I OnboardingPrep: AssetPrep phase end phase=IndexingRoms durationMs=612345\n"
    @Test fun endMarker() {
        assertNull(Build75lRules.iisuIndexDone(log1, 0))
        assertEquals(612345L, Build75lRules.iisuIndexDone(log2, 0))
        assertNull(Build75lRules.iisuIndexDone("", 0))
    }
    @Test fun olderRunsPairDoesNotCount() {
        assertEquals(1, Build75lRules.iisuEndCount(log2))
        assertNull(Build75lRules.iisuIndexDone(log2, 1))
        assertNull(Build75lRules.iisuIndexDone(log2 + "I OnboardingPrep: AssetPrep phase start phase=IndexingRoms\n", 0))
        val two = log2 + log1 + "I x: AssetPrep phase end phase=IndexingRoms durationMs=193\n"
        assertEquals(193L, Build75lRules.iisuIndexDone(two, 1))
    }
    @Test fun ownRunVerdicts() {
        assertEquals("wait", Build75lRules.ownRunVerdict(44 * min, true, false))
        assertEquals("cap", Build75lRules.ownRunVerdict(45 * min, true, false))
        assertEquals("done", Build75lRules.ownRunVerdict(50 * min, true, true))
        assertEquals("gone", Build75lRules.ownRunVerdict(5 * min, false, false))
        assertEquals("wait", Build75lRules.ownRunVerdict(20 * min, true, false)) // no 4-minute stall rule in iiSU's own run
    }

    // ---- 75m ----
    @Test fun defaultByModel() {
        assertEquals(ButtonLayout.XBOX, R.defaultFor("Odin3 Portal"))
        assertEquals(ButtonLayout.XBOX, R.defaultFor("Odin2 Portal"))
        assertEquals(ButtonLayout.XBOX, R.defaultFor("AYN Odin 2 Portal"))
        for (m in listOf("AYN Thor", "Retroid Pocket Flip 2", "Retroid Pocket 6", "RG557", "RG Rotate", "GT78_VN", "Retroid Pocket Duo", "Odin2", "Odin3"))
            assertEquals(m, ButtonLayout.NINTENDO, R.defaultFor(m))
    }
    @Test fun savedChoiceWins() {
        assertEquals(ButtonLayout.NINTENDO, R.resolve("nintendo", "Odin3 Portal"))
        assertEquals(ButtonLayout.XBOX, R.resolve("xbox", "AYN Thor"))
        assertEquals(ButtonLayout.XBOX, R.resolve(null, "Odin3 Portal"))
        assertEquals(ButtonLayout.NINTENDO, R.resolve("junk", "AYN Thor"))
    }
    @Test fun printedKeys() {
        assertEquals(listOf(97, 96, 100, 99), "ABXY".map { R.keyFor(ButtonLayout.NINTENDO, it) })
        assertEquals(listOf(96, 97, 99, 100), "ABXY".map { R.keyFor(ButtonLayout.XBOX, it) })
    }
    private val profile = mapOf("input_a_btn" to "97", "input_b_btn" to "96", "input_x_btn" to "100", "input_y_btn" to "99", "input_start_btn" to "108")
    @Test fun retroProfileNintendoUnchanged() {
        assertEquals(profile, R.retroProfile(profile, ButtonLayout.NINTENDO))
    }
    @Test fun retroProfileXboxSwaps() {
        val x = R.retroProfile(profile, ButtonLayout.XBOX)
        assertEquals("96", x["input_a_btn"]); assertEquals("97", x["input_b_btn"])
        assertEquals("99", x["input_x_btn"]); assertEquals("100", x["input_y_btn"])
        assertEquals("108", x["input_start_btn"])
        assertEquals(x, R.retroProfile(x, ButtonLayout.XBOX)) // never twice
        val back = R.retroProfile(x, ButtonLayout.NINTENDO)
        assertEquals("97", back["input_a_btn"]); assertEquals("96", back["input_b_btn"])
    }
    @Test fun retroProfileTextRoundTrip() {
        val text = "input_driver = \"android\"\ninput_a_btn = \"97\"\ninput_b_btn = \"96\"\ninput_x_btn = \"100\"\ninput_y_btn = \"99\"\ninput_start_btn = \"108\"\n"
        val x = R.retroProfileText(text, ButtonLayout.XBOX)
        assertTrue(x.contains("input_a_btn = \"96\"")); assertTrue(x.contains("input_b_btn = \"97\""))
        assertTrue(x.contains("input_x_btn = \"99\"")); assertTrue(x.contains("input_y_btn = \"100\""))
        assertTrue(x.contains("input_start_btn = \"108\"")); assertTrue(x.contains("rgf_button_layout = \"xbox\""))
        assertEquals(x, R.retroProfileText(x, ButtonLayout.XBOX))
        val n = R.retroProfileText(x, ButtonLayout.NINTENDO)
        assertTrue(n.contains("input_a_btn = \"97\"")); assertTrue(n.contains("input_y_btn = \"99\""))
    }
    private val gc = "[GCPad1]\nDevice = Android/1/Pad\nButtons/A = `Button A`\nButtons/B = `Button B`\nButtons/X = `Button X`\nButtons/Y = `Button Y`\nButtons/Z = `Button R1`\nTriggers/L = `Button L2`\n"
    @Test fun dolphinGcTable() {
        assertEquals(gc, R.dolphinIni(gc, ButtonLayout.XBOX))
        val n = R.dolphinIni(gc, ButtonLayout.NINTENDO)
        assertTrue(n.contains("Buttons/A = `Button B`")); assertTrue(n.contains("Buttons/B = `Button A`"))
        assertTrue(n.contains("Buttons/X = `Button Y`")); assertTrue(n.contains("Buttons/Y = `Button X`"))
        assertTrue(n.contains("Buttons/Z = `Button R1`")); assertTrue(n.contains("Triggers/L = `Button L2`"))
    }
    @Test fun dolphinWiiTable() {
        val wii = "[Wiimote1]\nButtons/A = `Button A`\nButtons/B = `Button R2` | `Axis 22+`\nButtons/1 = `Button X`\nButtons/2 = `Button Y`\nShake/X = `Button B`\nNunchuk/Shake/X = `Button R1`\n"
        val n = R.dolphinIni(wii, ButtonLayout.NINTENDO)
        assertTrue(n.contains("Buttons/A = `Button B`")); assertTrue(n.contains("Buttons/B = `Button R2` | `Axis 22+`"))
        assertTrue(n.contains("Buttons/1 = `Button Y`")); assertTrue(n.contains("Buttons/2 = `Button X`"))
        assertTrue(n.contains("Shake/X = `Button A`")); assertTrue(n.contains("Nunchuk/Shake/X = `Button R1`"))
    }
    @Test fun dolphinSectionLayoutDetection() {
        assertEquals(ButtonLayout.XBOX, R.dolphinSectionLayout(gc))
        assertEquals(ButtonLayout.NINTENDO, R.dolphinSectionLayout(R.dolphinIni(gc, ButtonLayout.NINTENDO)))
        assertNull(R.dolphinSectionLayout(gc.replace("Buttons/A = `Button A`", "Buttons/A = `Button L1`")))
    }
    @Test fun dolphinHandheldLayoutDetection() {
        val d = { k: Int -> "Device 'x'-Button $k" }
        assertEquals(ButtonLayout.XBOX, R.dolphinHandheldLayout(listOf(96, 97, 99, 100).map(d)))
        assertEquals(ButtonLayout.NINTENDO, R.dolphinHandheldLayout(listOf(97, 96, 100, 99).map(d)))
        assertNull(R.dolphinHandheldLayout(listOf(d(96), null, d(99), d(100))))
    }
    private val cemu = listOf(1 to 96, 2 to 97, 3 to 99, 4 to 100, 14 to 37, 24 to 40)
        .joinToString("") { "<entry><mapping>${it.first}</mapping>\n<button>${it.second}</button></entry>" }
    @Test fun cemuTable() {
        assertEquals(ButtonLayout.XBOX, R.cemuLayout(cemu))
        val n = R.cemuXml(cemu, ButtonLayout.NINTENDO)
        assertEquals(ButtonLayout.NINTENDO, R.cemuLayout(n))
        assertTrue(n.contains("<mapping>14</mapping>\n<button>37</button>"))
        assertTrue(n.contains("<mapping>1</mapping>\n<button>97</button>"))
        assertEquals(cemu, R.cemuXml(n, ButtonLayout.XBOX))
    }
    @Test fun menuConfirmNeverSwapped() { assertEquals("false", R.MENU_SWAP_VALUE) }
    @Test fun appsThatMapThemselvesGetATodoLine() {
        val t = R.todos(listOf("dev.eden.eden_emulator", "org.dolphinemu.dolphinemu"), ButtonLayout.XBOX)
        assertEquals(1, t.size)
        assertTrue(t[0].second.startsWith("Eden:")); assertTrue(t[0].second.contains("Xbox (A on the bottom)"))
        assertTrue(R.todos(emptyList(), ButtonLayout.NINTENDO).isEmpty())
        assertTrue(R.FOLLOWS.none { it in R.OWN_MAPPING })
    }

    @Test fun retroProfileLabelsStayWithTheRole() {
        val text = "input_a_btn = \"97\"\ninput_a_btn_label = \"A\"\ninput_b_btn = \"96\"\ninput_b_btn_label = \"B\"\n"
        val x = R.retroProfileText(text, ButtonLayout.XBOX)
        assertTrue(x.contains("input_a_btn_label = \"A\"")); assertTrue(x.contains("input_b_btn_label = \"B\""))
        assertTrue(x.contains("input_a_btn = \"96\""))
    }

    // ---- 75n: Bachata S4 and CapyPS5 ----
    private fun asset(rel: String): java.io.File = listOf(java.io.File("src/main/assets/$rel"), java.io.File("app/src/main/assets/$rel")).first { it.exists() }

    @Test fun experimentalListEntries() {
        val e = com.example.sdcardautoloadforandroidsetup.data.OwnApps.EXPERIMENTAL
        assertEquals(listOf("com.bachatas4.android.github", "org.capyps5.emulator", "dev.polar.android"), e.map { it.pkg })
        assertEquals(listOf("JICA98/Bachata-S4", "Ghael-V/CapyPS5", "hidayat077/Polar"), e.map { it.repo })
        assertEquals(listOf("dev.polar.android"), e.filter { it.adrenoOnly }.map { it.pkg }) // 76y70: never offered on Mali
        assertTrue(e.all { it.about.contains(" By ") }) // credit shown
        val golden = asset("golden-card-obtainium.json").readText()
        assertTrue("never ticked by default", e.none { golden.contains("\"${it.pkg}\"") })
        val manifest = asset("manifest.json").readText()
        assertTrue(e.all { manifest.contains("\"package\": \"${it.pkg}\"") })
    }
    @Test fun experimentalIconsExist() {
        for (p in com.example.sdcardautoloadforandroidsetup.data.OwnApps.EXPERIMENTAL.map { it.pkg }) assertTrue(p, java.io.File(asset("icons"), "$p.png").isFile)
    }
    @Test fun experimentalFolderMapping() {
        val m = com.example.sdcardautoloadforandroidsetup.data.RomFolders.PACKAGE_SYSTEMS
        assertEquals(listOf("ps4"), m["com.bachatas4.android.github"]); assertEquals(listOf("ps5"), m["org.capyps5.emulator"])
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.RomFolders.ALIASES.getValue("ps4").contains("playstation4"))
        assertEquals("PlayStation 4 (experimental)", com.example.sdcardautoloadforandroidsetup.data.AppSystems.plays("com.bachatas4.android.github"))
    }
    @Test fun emptyGamesFolderTodoWording() {
        val g = com.example.sdcardautoloadforandroidsetup.data.GamesFolder
        assertEquals("Add your games to the PS4 Roms folder", g.emptyTodo("PS4"))
        assertEquals("Add your games to the PS5 Roms folder (/storage/AB/Roms/ps5)", g.emptyTodo("PS5", "/storage/AB/Roms/ps5"))
        assertEquals("Add your games to the PS2 Roms folder (/storage/AB/Roms/ps2)", g.emptyTodoFor(g.emptyLine("PS2", "/storage/AB/Roms/ps2")))
        assertNull(g.emptyTodoFor("skipped, no psx game on the card"))
    }
    @Test fun psGamesAreFoundByEbootOrPackage() {
        val g = com.example.sdcardautoloadforandroidsetup.data.GamesFolder
        assertFalse(g.hasPsGame(emptyList())); assertFalse(g.hasPsGame(listOf("systeminfo.txt", "gamelist.xml")))
        assertTrue(g.hasPsGame(listOf("param.sfo", "eboot.bin"))); assertTrue(g.hasPsGame(listOf("CUSA00001.PKG")))
    }
}
