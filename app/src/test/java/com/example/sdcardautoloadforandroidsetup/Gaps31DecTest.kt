package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test
import com.example.sdcardautoloadforandroidsetup.data.RecoveryRules

/** 31 Dec 2026: the gaps found on the RG 47G1 and the Pocket Flip. */
class Gaps31DecTest {
    private fun res(n: String) = java.io.File("src/test/resources/$n").let { if (it.exists()) it else java.io.File("app/src/test/resources/$n") }.readText()
    private val bundled by lazy { res("esde-3.5.0-es_systems.xml") }
    private val custom by lazy { res("esde-custom-no-armsx2.xml") }
    private val R = EsdeAltRules
    private val duck = "com.github.stenzek.duckstation"; private val a1 = "com.nanodata.armsx"; private val nether = "xyz.aethersx2.android"; private val a2 = "com.armsx2"

    @Test fun everyChoiceIsInEsde() {
        for ((s, l) in R.CHOICES) for ((label, _) in l) assertEquals("$s $label", label, R.choose(R.labelsFor(bundled, s), listOf(label)))
        for ((s, l) in R.CHOICES) { assertEquals(R.WANTED.getValue(s).first.first(), l.first().first); assertEquals(R.WANTED.getValue(s).second, l.first().second) }
    }
    @Test fun tickedAppIsPicked() {
        val both = setOf(duck, a1)
        assertEquals(a1, R.pick("psx", setOf(a1)) { it in both }?.second)
        assertEquals(duck, R.pick("psx", both) { it in both }?.second)
        assertEquals(duck, R.pick("psx", null) { it in both }?.second)
        assertEquals(a1, R.pick("psx", null) { it == a1 }?.second)
        assertEquals("ticked but not installed", duck, R.pick("psx", setOf(a1)) { it == duck }?.second)
        assertNull(R.pick("psx", null) { false }); assertNull(R.pick("snes", null) { true })
    }
    @Test fun ownChoiceIsKept() {
        val ps2 = R.labelsFor(bundled, "ps2"); val other = ps2.first { l -> R.CHOICES.getValue("ps2").none { it.first == l } }
        assertTrue(R.keep(other, ps2, "ps2") { false })
        assertTrue(R.keep("ARMSX2 (Standalone)", ps2, "ps2") { it == a2 })
        assertFalse("its app is gone", R.keep("AetherSX2 (Standalone)", ps2, "ps2") { it == a2 })
        assertFalse("ES-DE would say invalid", R.keep("ARMSX2 (Standalone)", R.labelsFor(custom, "ps2"), "ps2") { true })
        assertFalse(R.keep(null, ps2, "ps2") { true })
        // Both installed: the old default gives way to the one ticked, a choice of the user's own doesn't.
        assertFalse(R.keep("AetherSX2 (Standalone)", ps2, "ps2", setOf(a2)) { true })
        assertTrue(R.keep("AetherSX2 (Standalone)", ps2, "ps2", setOf("org.es_de.frontend")) { true })
        assertTrue(R.keep("ARMSX2 (Standalone)", ps2, "ps2", setOf("xyz.aethersx2.android")) { true })
    }
    @Test fun missingLineIsAddedOnce() {
        val label = "ARMSX2 (Standalone)"
        assertNull(R.choose(R.labelsFor(custom, "ps2"), listOf(label)))
        val out = R.withCommand(custom, bundled, "ps2", label)!!
        assertEquals(R.labelsFor(custom, "ps2") + label, R.labelsFor(out, "ps2"))
        val added = out.lines().toMutableList().also { l -> custom.lines().forEach { l.remove(it) } }
        assertEquals(1, added.size)
        assertEquals("<command label=\"ARMSX2 (Standalone)\">%EMULATOR_ARMSX2% %ACTION%=android.intent.action.VIEW %DATA%=%ROMSAF%</command>", added[0].trim())
        assertEquals(custom, out.lines().toMutableList().also { it.remove(added[0]) }.joinToString("\n"))
        assertNull(R.withCommand(out, bundled, "ps2", label))
        assertNull(R.withCommand(custom, bundled, "ps2", "Nothing (Standalone)")); assertNull(R.withCommand(custom, bundled, "nosuch", label))
        val f = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        assertNotNull(f.newDocumentBuilder().parse(out.byteInputStream()))
    }

    @Test fun retroidKeysFollowTheLetters() {
        val b = ButtonLayoutRules
        assertEquals(listOf(96, 97, 99, 100), b.faceKeys(b.keyLayout(ButtonLayout.NINTENDO, "Retroid Pocket Controller")))
        for (n in listOf("X-Box Controller", "Xbox Wireless Controller", "Odin Controller", "retrogame_joypad", null)) for (l in ButtonLayout.entries) assertEquals(l, b.keyLayout(l, n))
        assertEquals(ButtonLayout.NINTENDO, b.keyLayout(ButtonLayout.XBOX, "retroid pocket controller "))
    }
    @Test fun cemuTurnChangesOnlyTheFaceButtons() {
        val b = ButtonLayoutRules
        fun xml(a: Int, bb: Int, x: Int, y: Int) = "<c><display_name>P</display_name>" + listOf(1 to a, 2 to bb, 3 to x, 4 to y, 5 to 102).joinToString("") { "<entry><mapping>${it.first}</mapping>\n<button>${it.second}</button></entry>" } + "</c>"
        assertEquals(ButtonLayout.NINTENDO, b.cemuLayout(xml(97, 96, 100, 99)))
        assertEquals(xml(96, 97, 99, 100), b.cemuXml(xml(97, 96, 100, 99), ButtonLayout.XBOX))
        assertNull("the user's own", b.cemuLayout(xml(97, 96, 99, 100)))
    }

    @Test fun armsx1BackendReadFromItsVideoPage() {
        fun page(on: Int) = listOf(Armsx1Rules.Cell("", 14, 457, 406, 555, true)) + listOf("Vulkan" to (490 to 610), "OpenGL ES (system)" to (624 to 891), "OpenGL ES (ANGLE)" to (905 to 1170), "SDL accel" to (1184 to 1268))
            .flatMapIndexed { i, (t, x) -> listOf(Armsx1Rules.Cell("", x.first, 651, x.second, 735, i == on), Armsx1Rules.Cell(t, x.first + 23, 670, x.second - 23, 714, null)) }
        assertEquals(Armsx1Rules.VULKAN, Armsx1Rules.chosen(page(0))); assertEquals(Armsx1Rules.OPENGL, Armsx1Rules.chosen(page(1)))
        assertNull(Armsx1Rules.chosen(page(9))); assertNull(Armsx1Rules.chosen(emptyList()))
        assertEquals("words and state in one", Armsx1Rules.OPENGL, Armsx1Rules.chosen(listOf(Armsx1Rules.Cell("Vulkan", 0, 0, 9, 9, false), Armsx1Rules.Cell("OpenGL ES (system)", 10, 0, 19, 9, true))))
        assertTrue(Armsx1Rules.needsOpenGl(listOf("SG4250P", "parrot"))); assertFalse(Armsx1Rules.needsOpenGl(listOf("T618", "kona", "SM8550")))
    }

    /** "Why could it not figure it out by itself?": pages no step knows, read for a games folder button. */
    @Test fun folderPagesAreRead() {
        fun b(vararg t: String) = RecoveryRules.folderButton(t.toList())
        assertEquals("Choose the folder again", b("Can't reach your ROMs folder", "Android stopped letting Joey64 open Samsung SD card \u203a ROMs \u203a Roms \u203a n64. If the SD card was taken out, put it back. Games from that folder are greyed out until then.", "Try again", "Choose the folder again", "Not now"))
        assertEquals("Select folder", b("No games found", "Select folder", "Exit"))
        assertEquals("Add game directory", b("Games", "Add game directory"))
        assertEquals("the button, not the title", "Choose ROMs folder", b("Choose your ROMs folder", "Choose ROMs folder", "Skip"))
        assertEquals("Add Folder", b("Applications Folders", "Azahar lists the applications in these folders.", "Remove from List", "Close", "Add Folder"))
        assertNull("its data, not games", b("Where should Joey64 keep your data?", "Your games stay where they are", "Choose folder"))
        assertNull(b("Choose your BIOS folder", "Needed for some games", "Select folder"))
        assertNull(b("Games", "Remove folder")); assertNull(b("Games", "Select user folder")); assertNull(b("Games", "Set save folder"))
        assertNull("nothing about games", b("Welcome", "Choose folder")); assertNull(b("Library", "All games", "Settings"))
    }
    @Test fun theFolderThePageIsAbout() {
        val f = listOf("gc", "wii")
        assertEquals("n64", RecoveryRules.whichFolder(listOf("n64"), { it }, emptyList()))
        assertEquals("wii", RecoveryRules.whichFolder(f, { it }, listOf("Can't open SD card/ROMs/wii")))
        assertNull(RecoveryRules.whichFolder(f, { it }, listOf("Choose a folder"))); assertNull(RecoveryRules.whichFolder(emptyList<String>(), { it }, listOf("x")))
    }
}
