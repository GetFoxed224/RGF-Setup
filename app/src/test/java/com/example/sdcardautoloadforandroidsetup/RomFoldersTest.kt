package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Owner, 27 Nov: PS1 games folder = psx, else ps1, else the other aliases; item 7b makes psx only when none exists. */
class RomFoldersTest {
    private fun card(vararg dirs: Pair<String, Int>): File {
        val root = Files.createTempDirectory("card").toFile()
        val roms = File(root, "Roms").apply { mkdirs() }
        for ((name, games) in dirs) File(roms, name).apply { mkdirs(); repeat(games) { File(this, "g$it.chd").writeText("x") } }
        return root
    }

    @Test fun psxWinsOverFullerPs1AndPs() {
        val c = card("PS" to 5, "PS1" to 3, "Psx" to 0)
        assertEquals("Psx", RomFolders.findIn(c.path, "psx")!!.name)
    }

    @Test fun ps1WhenNoPsx() {
        val c = card("PS" to 5, "ps1" to 1)
        assertEquals("ps1", RomFolders.findIn(c.path, "psx")!!.name)
    }

    @Test fun otherAliasOnlyWhenNeither() {
        val c = card("PS" to 5)
        assertEquals("PS", RomFolders.findIn(c.path, "psx")!!.name)
        // The Konkr case: no empty psx is made beside PS.
        assertEquals(emptyList<File>(), RomFolders.ensureFor("com.github.stenzek.duckstation", c.path))
    }

    @Test fun psxMadeWhenNone() {
        val c = card("Ps2" to 1)
        assertNull(RomFolders.findIn(c.path, "psx"))
        val made = RomFolders.ensureFor("com.github.stenzek.duckstation", c.path)
        assertEquals(listOf("psx"), made.map { it.name })
        assertEquals("psx", RomFolders.findIn(c.path, "psx")!!.name)
    }

    @Test fun n3dsUses3dsWhenThere() {
        val c = card("3ds" to 0)
        assertEquals(emptyList<File>(), RomFolders.ensureFor("org.azahar_emu.azahar", c.path))
    }
}
