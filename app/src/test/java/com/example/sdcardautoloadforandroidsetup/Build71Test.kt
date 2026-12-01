package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.BiosFolders
import com.example.sdcardautoloadforandroidsetup.data.Controllers
import com.example.sdcardautoloadforandroidsetup.data.PageTables
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Build 71: X1 Box, the iiSU rewrite, and the RUN70 must-fixes that can be checked on the PC. */
class Build71Test {
    @get:Rule val tmp = TemporaryFolder()

    // ---------------- Gate test (MASTER_PLAN 6.4): replay the crawl dumps through the page tables ----------------

    /** Texts of the nodes owned by [pkg] in a uiautomator dump (other windows, e.g. the launcher on the Thor's second screen, left out). */
    private fun textsOf(xml: String, pkg: String): List<String> {
        val node = Regex("<node [^>]*>")
        return node.findAll(xml).mapNotNull { m ->
            val n = m.value
            val p = Regex("package=\"([^\"]*)\"").find(n)?.groupValues?.get(1)
            val t = Regex(" text=\"([^\"]*)\"").find(n)?.groupValues?.get(1)
            if (p == pkg && !t.isNullOrBlank()) t.replace("&amp;", "&").replace("&quot;", "\"").replace("&#10;", "\n").trim() else null
        }.toList()
    }

    private fun dumps(app: String): List<File> {
        val dir = File(javaClass.classLoader!!.getResource("crawl/$app")!!.toURI())
        return dir.listFiles()!!.filter { it.name.endsWith(".xml") }.sortedBy { it.name }
    }

    /** Every dump is recognised as exactly the page its file is named for; every page in the table has a dump. */
    private fun gate(app: String, pkg: String, table: Map<String, String>) {
        val seen = mutableSetOf<String>()
        for (f in dumps(app)) {
            val want = f.name.substringBefore("__")
            val got = PageTables.pagesOf(table, textsOf(f.readText(), pkg))
            assertEquals("${f.name}: recognised as $got", listOf(want), got)
            seen += want
        }
        assertEquals("pages named by the script with no dump", emptySet<String>(), table.keys - seen)
    }

    @Test fun x1boxGate() = gate("x1box", "com.izzy2lost.x1box", PageTables.X1BOX)

    @Test fun iisuGate() = gate("iisu", "com.iisulauncher", PageTables.IISU)

    @Test fun iisuAllSetCountIsReadable() {
        val count = Regex("^(\\d+) consoles?$", RegexOption.IGNORE_CASE)
        val konkr = dumps("iisu").first { it.name.startsWith("allset__konkradv") }
        val thor = dumps("iisu").first { it.name.startsWith("allset__thor") }
        assertEquals("30", textsOf(konkr.readText(), "com.iisulauncher").firstNotNullOf { count.find(it)?.groupValues?.get(1) })
        // The Thor with the top Roms folder: 0 consoles (its games are in Roms/roms), which the script reports as a failure.
        assertEquals("0", textsOf(thor.readText(), "com.iisulauncher").firstNotNullOf { count.find(it)?.groupValues?.get(1) })
    }

    // ---------------- X1 Box data ----------------

    private fun asset(name: String): String {
        val f = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }
        return f.readText()
    }

    @Test fun manifestHasX1BoxAndXboxBios() {
        val m = asset("manifest.json")
        assertTrue(Regex("\"version\": (1[4-9]|[2-9][0-9]),").containsMatchIn(m)) // 15 in build 72
        assertTrue(m.contains("\"package\": \"com.izzy2lost.x1box\""))
        assertTrue(m.contains("\"d49c52a4102f6df7bcf8d0617ac475ed\"")) // mcpx_1.0.bin
        assertTrue(m.contains("\"ec00e31e746de2473acfe7903c5a4cb7\"")) // Complex_4627.bin
        val o = asset("golden-card-obtainium.json")
        assertTrue(o.contains("\"id\": \"com.izzy2lost.x1box\"") && o.contains("https://github.com/izzy2lost/xemu"))
    }

    @Test fun xboxFolderMadeForX1Box() {
        assertEquals(listOf("xbox"), RomFolders.PACKAGE_SYSTEMS["com.izzy2lost.x1box"])
    }

    // ---------------- Item 3 / M1: one BIOS search ----------------

    private fun file(root: File, rel: String, bytes: Int = 16): File =
        File(root, rel).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(bytes) { 1 }) }

    @Test fun biosFoundInRomsBiosOnTheCard() { // RG Rotate: <card>/ROMs/bios
        val card = tmp.newFolder("card"); val internal = tmp.newFolder("internal")
        BiosFolders.internalRoots = listOf(internal)
        file(card, "ROMs/bios/scph5500.bin")
        assertEquals(File(card, "ROMs/bios").absolutePath, BiosFolders.dir(card)!!.absolutePath)
        assertEquals(File(card, "ROMs/bios").absolutePath, BiosFolders.dirOn(card)!!.absolutePath)
        assertTrue(BiosFolders.candidates(card).any { it.name == "scph5500.bin" })
    }

    @Test fun biosFoundOnInternalWhenTheCardHasNone() { // Flip 2: /sdcard/ROMs/bios
        val card = tmp.newFolder("card2"); val internal = tmp.newFolder("internal2")
        BiosFolders.internalRoots = listOf(internal)
        file(internal, "ROMs/bios/ps2/SCPH-70012.bin", 4 * 1024 * 1024)
        assertNull(BiosFolders.dirOn(card))
        val ps2 = BiosFolders.folderHolding(card) { BiosFolders.isPs2Bios(it) }
        assertEquals(File(internal, "ROMs/bios/ps2").absolutePath, ps2!!.absolutePath)
    }

    @Test fun biosTopFolderStillWins() { // RP6, Konkr Advance: <card>/bios, unchanged
        val card = tmp.newFolder("card3")
        BiosFolders.internalRoots = emptyList()
        file(card, "bios/dc_boot.bin"); file(card, "Roms/bios/other.bin")
        assertEquals(File(card, "bios").absolutePath, BiosFolders.dir(card)!!.absolutePath)
    }

    @Test fun biosInDownloadAndNestedRomsRoms() {
        val card = tmp.newFolder("card4")
        BiosFolders.internalRoots = emptyList()
        file(card, "Download/mcpx_1.0.bin", 512)
        file(card, "Roms/roms/bios/Complex_4627.bin", 1024)
        val c = BiosFolders.candidates(card).map { it.name }
        assertTrue(c.containsAll(listOf("mcpx_1.0.bin", "Complex_4627.bin")))
    }

    // ---------------- Item 4: nested games folders (Thor) ----------------

    @Test fun nestedRomsRomsIsUsedWhenTheTopIsEmpty() {
        val card = tmp.newFolder("thor")
        File(card, "Roms/psx").mkdirs(); File(card, "Roms/n64").mkdirs() // RGF's empty placeholders
        file(card, "Roms/roms/psx/game.chd"); file(card, "Roms/roms/n64/game.z64")
        assertEquals(File(card, "Roms/roms").absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
        assertEquals(File(card, "Roms/roms/psx").absolutePath, RomFolders.findIn(card.absolutePath, "psx")!!.absolutePath)
        // No empty folder is made on top: n64 exists one level down.
        assertTrue(RomFolders.hasFolderFor(RomFolders.romsRoot(card.absolutePath)!!, "n64"))
    }

    @Test fun topRomsKeptWhenItHasTheGames() {
        val card = tmp.newFolder("konkr")
        file(card, "Roms/psx/game.chd"); File(card, "Roms/roms").mkdirs()
        assertEquals(File(card, "Roms").absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
    }

    @Test fun storageRootAndPathFromTheStorage() {
        assertEquals("/storage/75D7-DC5F", RomFolders.rootOf(File("/storage/75D7-DC5F/Roms/roms/psx")))
        assertEquals(listOf("Roms", "roms", "psx"), RomFolders.relPath(File("/storage/75D7-DC5F/Roms/roms/psx")))
        assertEquals("/storage/emulated/0", RomFolders.rootOf(File("/storage/emulated/0/ROMs/bios")))
        assertEquals(listOf("ROMs", "bios"), RomFolders.relPath(File("/storage/emulated/0/ROMs/bios")))
    }

    // ---------------- M16: two doors, confirmed folders ----------------

    /** RUN70 M16: "roms" and "bios" are only looked up through RomFolders and BiosFolders (no split-brain lookups). */
    @Test fun onlyTwoDoorsLookForRomsAndBios() {
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bad = Regex("""equals\(\s*"(roms|bios)"\s*,\s*(true|ignoreCase\s*=\s*true)\s*\)""", RegexOption.IGNORE_CASE)
        val hits = src.walkTopDown().filter { it.isFile && it.extension == "kt" && it.name !in setOf("RomFolders.kt", "BiosFolders.kt") }
            .flatMap { f -> f.readLines().withIndex().filter { bad.containsMatchIn(it.value) }.map { "${f.name}:${it.index + 1}" } }.toList()
        assertEquals("private roms/bios lookups", emptyList<String>(), hits)
    }

    @Test fun confirmedGamesFolderAtAnyDepthWins() {
        val card = tmp.newFolder("conf")
        file(card, "Roms/psx/game.chd")
        file(card, "Games/Emulation/roms/psx/other.chd")
        val deep = File(card, "Games/Emulation/roms")
        try {
            RomFolders.confirmed = mapOf(card.absolutePath to deep.absolutePath)
            assertEquals(deep.absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
            assertEquals(File(deep, "psx").absolutePath, RomFolders.findIn(card.absolutePath, "psx")!!.absolutePath)
        } finally { RomFolders.confirmed = emptyMap() }
        assertEquals(File(card, "Roms").absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
    }

    @Test fun confirmedBiosFolderComesFirst() {
        val card = tmp.newFolder("confb")
        BiosFolders.internalRoots = emptyList()
        file(card, "bios/a.bin"); file(card, "my/bios stuff/b.bin")
        try {
            BiosFolders.confirmed = File(card, "my/bios stuff").absolutePath
            assertEquals(File(card, "my/bios stuff").absolutePath, BiosFolders.dir(card)!!.absolutePath)
            assertTrue(BiosFolders.candidates(card).map { it.name }.containsAll(listOf("a.bin", "b.bin"))) // the search stays
        } finally { BiosFolders.confirmed = null }
    }

    // ---------------- Item 5 / M6: controllers ----------------

    private val mtkKpd = Controllers.Device("mtk-kpd", gamepadSource = true, face = 0, shoulders = 0, startSelect = 0, dpad = true, external = false)
    private val x360 = Controllers.Device("Microsoft X-box 360 pad", gamepadSource = true, face = 4, shoulders = 2, startSelect = 2, dpad = true, external = true)

    @Test fun konkrAdvancePicksTheRealPadNotTheKeypad() {
        assertEquals("Microsoft X-box 360 pad", Controllers.choose(listOf(mtkKpd, x360))!!.name)
    }

    @Test fun builtInWinsATie() {
        val builtIn = Controllers.Device("Retroid Pocket Controller", true, 4, 2, 2, true, external = false)
        val bt = Controllers.Device("Xbox Wireless Controller", true, 4, 2, 2, true, external = true)
        assertEquals("Retroid Pocket Controller", Controllers.choose(listOf(bt, builtIn))!!.name)
        assertNull(Controllers.choose(listOf(mtkKpd)))
    }

    @Test fun dpadOnlyFromTheConfirmedTable() {
        assertEquals(true, Controllers.dpadOnlyByModel("GT78-VN"))
        assertEquals(true, Controllers.dpadOnlyByModel("RG Rotate"))
        assertEquals(true, Controllers.dpadOnlyByModel("Pocket Block"))
        assertEquals(true, Controllers.dpadOnlyByModel("Retroid Pocket Classic"))
        assertEquals(false, Controllers.dpadOnlyByModel("Retroid Pocket Flip2"))
        assertEquals(false, Controllers.dpadOnlyByModel("Retroid_Pocket_6"))
        assertNull(Controllers.dpadOnlyByModel("Some New Handheld"))
        // Konkr Advance: the pad lists sticks, the table says D-pad only.
        assertTrue(Controllers.dpadOnly(null, "GT78-VN", oldSwitch = false, axesSayNoSticks = false))
        // The user's answer wins, both ways.
        assertFalse(Controllers.dpadOnly(true, "GT78-VN", oldSwitch = true, axesSayNoSticks = true))
        assertTrue(Controllers.dpadOnly(false, "Retroid_Pocket_6", oldSwitch = false, axesSayNoSticks = false))
        assertTrue(Controllers.shouldAsk(null, "Some New Handheld"))
        assertFalse(Controllers.shouldAsk(null, "RG Rotate"))
        assertFalse(Controllers.shouldAsk(false, "Some New Handheld"))
    }

    @Test fun staleKeypadMappingIsRewrittenButAnAbsentPadIsLeft() {
        assertTrue(Controllers.isStale("mtk-kpd", listOf("Microsoft X-box 360 pad")))
        assertFalse(Controllers.isStale("Microsoft X-box 360 pad", listOf("Microsoft X-box 360 pad")))
        assertFalse(Controllers.isStale("8BitDo Pro 2", listOf("Retroid Pocket Controller"))) // the user's own pad, not connected now
        assertFalse(Controllers.isStale(null, listOf("x")))
    }

    @Test fun deviceListEntry() {
        assertEquals("Microsoft X-box 360 pad 0", Controllers.pickEntry(listOf("mtk-kpd", "Microsoft X-box 360 pad 0"), "Microsoft X-box 360 pad 0"))
        assertEquals("Microsoft X-box 360 pad", Controllers.pickEntry(listOf("Microsoft X-box 360 pad"), "mtk-kpd"))
        assertNull(Controllers.pickEntry(listOf("a", "b"), "c"))
        assertNotNull(Controllers.pickEntry(listOf("Android/1/Retroid Pocket Controller"), "Retroid Pocket Controller"))
    }
}
