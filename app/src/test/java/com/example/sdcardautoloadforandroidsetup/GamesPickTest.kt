package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import com.example.sdcardautoloadforandroidsetup.data.RomFolders.Why
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Owner, 26 Dec 2026 (RG 55G1): the ARMSX2 folder was accepted as the folder for every system's games. */
class GamesPickTest {
    private fun card(vararg files: String): File {
        val c = Files.createTempDirectory("card").toFile()
        files.forEach { File(c, it).apply { parentFile!!.mkdirs(); writeText("x") } }
        return c
    }
    private fun pick(c: File, rel: String): RomFolders.GamesPick {
        RomFolders.forgetDeeper()
        return RomFolders.gamesPick(File(c, rel), RomFolders.foundWithoutPick(c.absolutePath))
    }

    @Test fun anEmulatorsOwnFolderIsNotTheGamesFolder() {
        // as on the RG 55G1: Roms/roms has the games; ARMSX2/ps2 is empty at first, later full of the emulator's own files
        val c = card("Roms/roms/ps2/a.iso", "Roms/roms/snes/b.sfc", "ARMSX2/readme.txt")
        assertEquals(RomFolders.GamesPick(null, Why.APP_FOLDER), pick(c, "ARMSX2"))
        File(c, "ARMSX2/ps2/memcards").mkdirs(); File(c, "ARMSX2/ps2/PCSX2-Android.ini").writeText("x")
        assertEquals(RomFolders.GamesPick(null, Why.APP_FOLDER), pick(c, "ARMSX2"))
    }
    @Test fun aFolderWithNoGamesIsRefusedOnlyWhenGamesAreElsewhere() {
        val c = card("Roms/ps2/a.iso"); File(c, "Movies").mkdirs()
        assertEquals(Why.NO_GAMES, pick(c, "Movies").why)
        val empty = card(); File(empty, "MyGames").mkdirs()
        assertEquals(File(empty, "MyGames"), pick(empty, "MyGames").folder)
    }
    @Test fun oneSystemsFolderMeansTheFolderAbove() {
        val c = card("Roms/roms/ps2/a.iso", "Roms/roms/snes/b.sfc")
        assertEquals(RomFolders.GamesPick(File(c, "Roms/roms"), Why.ABOVE), pick(c, "Roms/roms/ps2"))
    }
    @Test fun theOuterRomsMeansTheOneWithTheGames() {
        val c = card("Roms/roms/ps2/a.iso"); File(c, "Roms/ps2").mkdirs()
        assertEquals(RomFolders.GamesPick(File(c, "Roms/roms"), Why.INSIDE), pick(c, "Roms"))
    }
    @Test fun thePickerOpensOnTheFolderInUse() {
        assertEquals("75D7-DC5F:Roms/roms", RomFolders.pickerId("/storage/75D7-DC5F/Roms/roms"))
        assertEquals("primary:Roms", RomFolders.pickerId("/storage/emulated/0/Roms"))
        assertNull(RomFolders.pickerId("")); assertNull(RomFolders.pickerId("none found yet"))
    }
    @Test fun aSecondFolderWithGamesIsTheUsersChoice() {
        val c = card("Roms/ps2/a.iso", "Kids/snes/b.sfc")
        assertEquals(RomFolders.GamesPick(File(c, "Kids"), Why.OK), pick(c, "Kids"))
    }
}
