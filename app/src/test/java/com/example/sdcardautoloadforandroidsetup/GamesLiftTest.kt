package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

/** 31 Dec 2026: ROMs/Roms moved up to ROMs, and app folders in Apps. */
class GamesLiftTest {
    private lateinit var card: File
    @Before fun up() { card = java.nio.file.Files.createTempDirectory("lift").toFile(); RomFolders.confirmed = emptyMap(); RomFolders.forgetDeeper() }
    @After fun down() { card.deleteRecursively(); RomFolders.forgetDeeper() }
    private fun put(p: String, s: String = p) = File(card, p).also { it.parentFile!!.mkdirs(); it.writeText(s) }
    /** Every file with its content (AutoSetup left out). */
    private fun all() = card.walkTopDown().filter { it.isFile && !it.path.contains("AutoSetup") }.associate { it.relativeTo(card).path.replace('\\', '/') to it.readText() }.toSortedMap()
    private fun ownersCard() {
        put("ROMs/Roms/snes/a.sfc"); put("ROMs/Roms/snes/b.sfc"); put("ROMs/Roms/gba/c.gba"); put("ROMs/Roms/bios/scph1001.bin"); put("ROMs/Roms/ps2/media/x.png")
        put("ROMs/Secret console/GAMES/s.nsp"); put("ROMs/Winlator/w.txt"); put("ROMs/gba/.nomedia"); put("ROMs/Roms/gba/.nomedia"); put("ROMs/gba/saves/c.sav")
        put("PSP/SAVEDATA/s.bin")
    }

    @Test fun movesUpAndBack() {
        ownersCard(); val before = all()
        val p = GamesLift.plan(card)!!
        assertEquals("ROMs/Roms" to "ROMs", p.from to p.to)
        assertNull(GamesLift.apply(card, p)); RomFolders.forgetDeeper()
        assertEquals("ROMs", RomFolders.romsRoot(card.path)!!.name); assertEquals(card, RomFolders.romsRoot(card.path)!!.parentFile)
        val after = all()
        assertEquals("nothing lost, nothing changed", before.values.sorted(), after.values.sorted())
        for (f in listOf("ROMs/snes/a.sfc", "ROMs/gba/c.gba", "ROMs/gba/saves/c.sav", "ROMs/bios/scph1001.bin", "ROMs/Secret console/GAMES/s.nsp", "PSP/SAVEDATA/s.bin")) assertTrue(f, f in after)
        assertFalse(File(card, "ROMs/Roms/snes").exists())
        assertNull("not offered twice", GamesLift.plan(card)); assertTrue(GamesLift.canUndo(card))
        assertNull(GamesLift.undo(card)); RomFolders.forgetDeeper()
        assertEquals(before, all()); assertFalse(GamesLift.canUndo(card)); assertNotNull(GamesLift.plan(card))
    }
    @Test fun theEmptyInnerFolderGoes() {
        put("Roms/roms/snes/a.sfc"); GamesLift.apply(card, GamesLift.plan(card)!!); RomFolders.forgetDeeper()
        assertEquals(listOf("snes"), File(card, "Roms").list()!!.toList())
    }
    @Test fun notOfferedWhenAFileIsInBoth() {
        put("ROMs/Roms/snes/a.sfc", "one"); put("ROMs/Roms/snes/b.sfc"); put("ROMs/Roms/gb/c.gb"); put("ROMs/snes/a.sfc", "two")
        assertNull(GamesLift.plan(card))
    }
    @Test fun notOfferedOnANormalCard() { put("ROMs/snes/a.sfc"); assertNull(GamesLift.plan(card)); down(); up(); assertNull(GamesLift.plan(card)) }
    @Test fun oneFailurePutsEverythingBack() {
        ownersCard(); val before = all(); val p = GamesLift.plan(card)!!; var n = 0
        val why = GamesLift.apply(card, p) { a, b -> n++; if (n == 3) false else a.renameTo(b) }
        assertTrue(why!!, why.contains("everything was put back")); assertEquals(before, all()); assertFalse(File(card, "AutoSetup/games-lift.json").exists())
    }
    @Test fun aPowerCutIsPutBack() {
        ownersCard(); val before = all(); val p = GamesLift.plan(card)!!; var n = 0
        try { GamesLift.apply(card, p) { a, b -> if (++n == 3) throw IllegalStateException("power") else a.renameTo(b) } } catch (_: IllegalStateException) {}
        assertNotEquals(before, all()); assertTrue(GamesLift.recover(card)); assertEquals(before, all()); assertFalse(GamesLift.recover(card))
    }
    @Test fun settingsFollow() {
        val m = "/storage/75D7-DC5F/ROMs/Roms" to "/storage/75D7-DC5F/ROMs"
        val there = setOf("/storage/75D7-DC5F/ROMs", "/storage/75D7-DC5F/ROMs/psp", "/storage/75D7-DC5F/ROMs/bios")
        fun r(t: String) = GamesLift.repoint(t, m) { it in there }
        assertEquals("<string name=\"ROMDirectory\" value=\"/storage/75D7-DC5F/ROMs\" />", r("<string name=\"ROMDirectory\" value=\"/storage/75D7-DC5F/ROMs/Roms\" />"))
        assertEquals("system_directory = \"/storage/75D7-DC5F/ROMs/bios/\"\nx = 1", r("system_directory = \"/storage/75D7-DC5F/ROMs/Roms/bios/\"\nx = 1"))
        for (same in listOf("a = /storage/75D7-DC5F/ROMs/Roms/gone", "a = /storage/75D7-DC5F/ROMs/RomsOld/psp", "content://com.android.externalstorage.documents/tree/75D7-DC5F%3AROMs%2FRoms%2Fpsp")) assertEquals(same, r(same))
    }
    @Test fun savedFoldersAreRead() {
        assertEquals("/storage/75D7-DC5F/ROMs/Roms/ps2", OldCard.pathOf("content://com.android.externalstorage.documents/tree/75D7-DC5F%3AROMs%2FRoms%2Fps2"))
        assertEquals("/storage/75D7-DC5F/ROMs/Roms/ps2", OldCard.pathOf("75D7-DC5F:ROMs/Roms/ps2"))
        assertEquals("/storage/emulated/0/ROMs", OldCard.pathOf("primary:ROMs"))
        assertEquals("/storage/75D7-DC5F/ROMs", OldCard.pathOf("/storage/75D7-DC5F/ROMs/"))
    }
    @Test fun appFolders() {
        val c = card.path
        assertEquals(listOf("Apps", "Azahar"), AppHome.rel(c, "Azahar"))
        File(card, "Azahar").mkdirs()
        assertEquals("the one with the saves stays in use", listOf("Azahar"), AppHome.rel(c, "Azahar"))
        assertEquals(File(card, "Apps/PSP"), AppHome.dir(card, "PSP"))
        assertEquals(listOf("Joey64"), AppHome.rel("/storage/emulated/0", "Joey64"))
        put("Apps/ES-DE/settings/es_settings.xml"); assertEquals("ES-DE", TapScripts.esdeDataDir(c)?.name)
    }
}
