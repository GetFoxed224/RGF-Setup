package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.FolderMap
import com.example.sdcardautoloadforandroidsetup.data.GameScan
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

/** 29 Dec (owner: Switch games in "Secret console/GAMES" were never found): games are found by the files, whatever the folder's name. */
class GameScanTest {
    @get:Rule val tmp = TemporaryFolder()
    private val root get() = tmp.root
    private fun file(path: String) = File(root, path).also { it.parentFile!!.mkdirs(); it.writeText("x") }
    private fun find(s: String) = RomFolders.findIn(root.path, s)?.relativeTo(root)?.invariantSeparatorsPath

    @Before fun before() = clean()
    @After fun clean() { GameScan.forget(); RomFolders.forgetDeeper(); RomFolders.confirmed = emptyMap(); RomFolders.chosenRoots = emptyMap(); FolderMap.current = emptyMap() }

    /** The owner's Duo and Odin 3 Portal card. */
    private fun ownersCard() {
        for (i in 1..5) file("ROMs/Roms/snes/game$i.zip")
        file("ROMs/Roms/switch/systeminfo.txt")
        file("ROMs/Pico8/one.p8")
        file("ROMs/Secret console/GAMES/Airhead.0100272013014000.v0.US.nsp")
        file("ROMs/Secret console/GAMES/Celeste [01002B30028F6000] [v0].nsp")
        file("ROMs/Secret console/GAMES/Celeste [01002B30028F6800] [v589824].nsp")
        file("ROMs/Secret console/GAMES/ACA NEOGEO (XCI)/ACA NEOGEO [01004B5020470000].xci")
        file("ROMs/Secret console/Firmware package/20.3.0/Firmware.20.3.0.zip")
    }

    @Test fun switchGamesInAFolderThatDoesntNameTheConsole() {
        ownersCard()
        assertEquals("ROMs/Roms/switch", find("switch")) // before the look: as in 1.0.4
        GameScan.look(root)
        assertEquals("ROMs/Secret console/GAMES", find("switch"))
        assertEquals(3, GameScan.result(root.path)!!.found["switch"]!!.games) // the update isn't a game
        assertEquals("ROMs/Roms/snes", find("snes"))
        assertEquals(3, RomFolders.gamesOn(root.path)["switch"])
        // Everything that asks for the console's folder gets it: the folder map, the picker's steps and the path shown.
        assertEquals("GAMES", FolderMap.build(root.path, listOf("switch"), create = false)["switch"]!!.dir.name)
        assertTrue(Regex(RomFolders.pathRegex(root.path, "switch")).containsMatchIn("Secret console/GAMES"))
        assertTrue(GameScan.logLines(root.path).any { it.contains("switch 3") && it.contains("(used") })
    }

    @Test fun theConsolesOwnFolderWinsWhenItHasGames() {
        ownersCard(); file("ROMs/Roms/switch/BZZZT [010091201A3F2000][v0].nsp")
        GameScan.look(root)
        assertEquals("ROMs/Roms/switch", find("switch"))
        assertTrue(GameScan.logLines(root.path).any { it.contains("not used") })
    }

    @Test fun updatesAndDlcAloneAreNoGames() {
        ownersCard(); file("ROMs/Roms/switch/Celeste [01002B30028F6800] [v589824].nsp")
        GameScan.look(root)
        assertEquals("ROMs/Secret console/GAMES", find("switch"))
    }

    @Test fun aConsoleFolderOutsideTheGamesFolderIsFound() {
        for (i in 1..5) file("ROMs/Roms/snes/game$i.zip")
        file("My stuff/gba/a.zip"); file("ROMs/Roms/gba/metadata.txt")
        GameScan.look(root)
        assertEquals("My stuff/gba", find("gba"))
    }

    @Test fun aWholeGamesFolderIsNeverGivenToOneConsole() {
        file("ROMs/snes/a.zip"); file("ROMs/One/a.gba"); file("ROMs/Two/b.gba"); file("ROMs/Two/c.gba")
        GameScan.look(root)
        assertEquals("ROMs/Two", find("gba"))
    }

    @Test fun gamesInFoldersOfTheirOwnGiveTheFolderAbove() {
        for (n in listOf("A", "B", "C")) file("Stuff/Cube/$n/$n.nds")
        GameScan.look(root)
        assertEquals("Stuff/Cube", find("nds"))
    }

    @Test fun androidsEmulatorsAndDownloadFoldersAreLeftOut() {
        file("Android/data/x/files/a.nsp"); file("RetroArch/cheats/a.nes"); file("ARMSX2/ps2/a.zip"); file("bios/a.gb"); file("Download/a.nsp"); file(".hidden/a.gba")
        file("Cheats/n64/list.txt"); file("Switch/Firmware.22.5.0.zip"); file("Documents/pico8/data.zip") // both seen on the AYN Thor
        GameScan.look(root)
        for (s in listOf("switch", "nes", "ps2", "gb", "gba", "n64", "pico8")) assertNull(s, find(s))
    }

    @Test fun fileTypesSeveralConsolesShareAreNeverGuessed() {
        file("Mixed/a.zip"); file("Mixed/b.chd"); file("Mixed/c.bin"); file("Mixed/readme.md"); file("Mixed/d.iso")
        assertTrue(GameScan.scan(root).found.isEmpty())
    }

    @Test fun discImagesSayWhichConsoleTheyAreFor() {
        fun disc(name: String, size: Long, pos: Long, bytes: ByteArray) = File(root, name).also { f -> RandomAccessFile(f, "rw").use { it.setLength(size); it.seek(pos); it.write(bytes) } }
        val gc = byteArrayOf(0xC2.toByte(), 0x33, 0x9F.toByte(), 0x3D); val wii = byteArrayOf(0x5D, 0x1C, 0x9E.toByte(), 0xA3.toByte())
        assertEquals("gc", GameScan.discSystem(disc("a.iso", 70_000, 0x1C, gc)))
        assertEquals("wii", GameScan.discSystem(disc("b.iso", 70_000, 0x18, wii)))
        assertEquals("psp", GameScan.discSystem(disc("c.iso", 70_000, 0x8008, "PSP GAME".toByteArray())))
        assertEquals("xbox", GameScan.discSystem(disc("d.iso", 70_000, 0x10000, "MICROSOFT*XBOX*MEDIA".toByteArray())))
        assertNull(GameScan.discSystem(disc("e.iso", 70_000, 0x8008, "PLAYSTATION".toByteArray()))) // a CD: PS1 or PS2 can't be told
        val r = File(root, "f.rvz"); RandomAccessFile(r, "rw").use { it.setLength(70_000); it.write("RVZ".toByteArray()); it.seek(0x58 + 0x1C); it.write(gc) }
        assertEquals("gc", GameScan.discSystem(r))
    }

    /** The owner's Odin 3 Portal: internal Roms/Switch holds two folders (Switch 2 files, saves), the card has the games. */
    @Test fun internalFoldersWithoutAGameAreNoChoice() {
        ownersCard()
        val inside = tmp.newFolder("internal"); val was = RomFolders.INTERNAL_FOR_TESTS
        val card = File(root, "card"); File(root, "ROMs").renameTo(File(card.also { it.mkdirs() }, "ROMs"))
        try {
            RomFolders.INTERNAL_FOR_TESTS = inside.path
            File(inside, "Roms/Switch/Nup roms").mkdirs(); File(inside, "Roms/Switch/Nup roms/a.nup").writeText("x"); File(inside, "Roms/Switch/Saves").mkdirs()
            GameScan.look(card)
            assertTrue(RomFolders.inBoth(card.path, listOf("switch")).isEmpty())
            assertNull(RomFolders.resolve(card.path, mapOf("switch" to true))["switch"])
            File(inside, "Roms/Switch/BZZZT [010091201A3F2000][v0].nsp").writeText("x"); GameScan.look(card)
            assertEquals(1, RomFolders.inBoth(card.path, listOf("switch")).size) // real games in both places: the owner is asked
        } finally { RomFolders.INTERNAL_FOR_TESTS = was }
    }

    @Test fun aLookCutShortNeverReplacesAWholeOne() {
        ownersCard()
        assertTrue(GameScan.look(root).complete)
        assertTrue(GameScan.look(root, limitMs = -1).complete)
        assertFalse(GameScan.scan(root, 0).complete)
        assertEquals("ROMs/Secret console/GAMES", find("switch"))
    }
}
