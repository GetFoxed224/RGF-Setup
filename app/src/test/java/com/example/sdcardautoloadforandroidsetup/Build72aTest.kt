package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Test 72a: the RG Rotate's card (3837-6662). ROMs/ holds capitalised system folders with games plus bios/, AND ROMs/Roms/
 * holds a second full set of (empty) system folders in capitals. Test 72's games count never finished on it, so page 1
 * said "No SD card found". The top set has the games, so it wins; the nested set is never followed further.
 */
class Build72aTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun games(dir: File, n: Int) { dir.mkdirs(); repeat(n) { File(dir, "game$it.bin").writeBytes(byteArrayOf(1)) } }

    /** A copy of the Rotate card's layout (game counts as on the card, the biggest folders cut down to keep it quick). */
    private fun rotateCard(): File {
        val card = tmp.newFolder("3837-6662")
        val roms = File(card, "ROMs")
        games(File(roms, "Psx"), 21); games(File(roms, "n64"), 213); games(File(roms, "Psp"), 13)
        games(File(roms, "nes"), 300); games(File(roms, "snes"), 300); games(File(roms, "gba"), 200)
        games(File(roms, "Mame"), 223); games(File(roms, "fbneo"), 93); games(File(roms, "bios"), 403)
        for (empty in listOf("Ps2", "3ds", "Dreamcast", "saturn", "Gc", "Wii", "nds", "wiiu", "Art", "Saves", "Config", "Media"))
            File(roms, empty).mkdirs()
        // The second set, one level down, same systems in other case and other names.
        for (s in listOf("32X", "3DS", "AMIGA", "ATARI2600", "DC", "DOS", "FBN", "GB", "GBA", "GC", "MAME", "MD", "N64", "NDS",
                "NES", "PS", "PS2", "PSP", "PSVITA", "SATURN", "SNES", "WII", "WIIU", "WS", "WSC"))
            File(roms, "Roms/$s").mkdirs()
        return card
    }

    @Test fun rotateCardTopRomsWinsOverTheNestedSet() {
        val card = rotateCard()
        val top = File(card, "ROMs")
        assertEquals(top.absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
        assertNull(RomFolders.nestedOf(top))
        assertEquals(File(top, "Psx").absolutePath, RomFolders.findIn(card.absolutePath, "psx")!!.absolutePath)
        assertEquals(File(top, "n64").absolutePath, RomFolders.findIn(card.absolutePath, "n64")!!.absolutePath)
    }

    @Test fun rotateCardGamesCountFinishesAndIsRight() {
        val card = rotateCard()
        val t0 = System.currentTimeMillis()
        val g = RomFolders.gamesOn(card.absolutePath, System.currentTimeMillis() + 4000)
        val ms = System.currentTimeMillis() - t0
        assertTrue("games count took $ms ms", ms < 2000)
        assertEquals(21, g["psx"]); assertEquals(213, g["n64"]); assertEquals(13, g["psp"])
        assertEquals(300, g["nes"]); assertEquals(223, g["mame"])
        assertTrue("empty systems left out: $g", "ps2" !in g && "n3ds" !in g && "dreamcast" !in g)
        assertTrue("bios is not a system: $g", g.keys.none { it.contains("bios") })
        // The one-argument form (no limit) gives the same.
        assertEquals(g, RomFolders.gamesOn(card.absolutePath))
    }

    @Test fun gamesCountStopsAtItsTimeLimit() {
        val card = rotateCard()
        assertEquals(emptyMap<String, Int>(), RomFolders.gamesOn(card.absolutePath, System.currentTimeMillis() - 1))
    }

    @Test fun topWinsEvenWhenTheNestedSetHasSomeGames() {
        val card = rotateCard()
        games(File(card, "ROMs/Roms/PS"), 500) // more than the top's Psx: still the top, as it has games
        assertEquals(File(card, "ROMs").absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
        assertEquals(File(card, "ROMs/Psx").absolutePath, RomFolders.findIn(card.absolutePath, "psx")!!.absolutePath)
    }

    @Test fun nestedSetUsedOnlyWhenTheTopHasNoGamesAndNeverDeeper() {
        val card = tmp.newFolder("thorlike")
        File(card, "ROMs/Psx").mkdirs(); File(card, "ROMs/n64").mkdirs(); games(File(card, "ROMs/bios"), 50)
        games(File(card, "ROMs/Roms/PS"), 5)
        games(File(card, "ROMs/Roms/Roms/N64"), 9) // a third level is never followed
        val nested = File(card, "ROMs/Roms")
        assertEquals(nested.absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
        val g = RomFolders.gamesOn(card.absolutePath)
        assertEquals(mapOf("psx" to 5), g)
    }

    @Test fun noRomsFolderGivesNoGamesAndNoError() {
        val card = tmp.newFolder("blank")
        assertEquals(emptyMap<String, Int>(), RomFolders.gamesOn(card.absolutePath, System.currentTimeMillis() + 4000))
        assertEquals(emptyMap<String, Int>(), RomFolders.gamesOn(File(card, "missing").absolutePath))
    }
}
