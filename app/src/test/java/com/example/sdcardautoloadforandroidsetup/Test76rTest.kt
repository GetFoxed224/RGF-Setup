package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** 76r (G2, 6 Dec): ROMs/Pico8 with one game must not hide ROMs/Roms with the real set. */
class Test76rTest {
    private fun games(dir: File, n: Int) { dir.mkdirs(); repeat(n) { File(dir, "g$it.zip").writeText("x") } }

    @Test fun biggerNestedSetWins() {
        RomFolders.forgetDeeper()
        val card = Files.createTempDirectory("g2card").toFile()
        val top = File(card, "ROMs")
        games(File(top, "Pico8"), 1)
        games(File(top, "Roms/gba"), 40); games(File(top, "Roms/snes"), 30); games(File(top, "Roms/psx"), 5)
        assertEquals(File(top, "Roms").absolutePath, RomFolders.romsRoot(card.absolutePath)!!.absolutePath)
        RomFolders.forgetDeeper()
    }
}
