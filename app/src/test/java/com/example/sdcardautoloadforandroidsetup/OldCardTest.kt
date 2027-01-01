package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import com.example.sdcardautoloadforandroidsetup.data.OldCard
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Owner, 26 Dec 2026 (RG 55G1): apps kept the games folder of an SD card that was no longer in the handheld. */
class OldCardTest {
    private val here: (String) -> Boolean = { it == "75D7-DC5F" || it == "primary" }
    private val tree = "content://com.android.externalstorage.documents/tree/"

    @Test fun storageIsReadFromEveryWayAFolderIsSaved() {
        assertEquals("EFAF-3D4B", OldCard.volumeOf(tree + "EFAF-3D4B%3ARoms%2Fdreamcast"))
        assertEquals("EFAF-3D4B", OldCard.volumeOf(tree + "EFAF-3D4B%3ARoms%2FWiiu/document/EFAF-3D4B%3ARoms%2FWiiu"))
        assertEquals("primary", OldCard.volumeOf(tree + "primary%3ARoms%2FPsx"))
        assertEquals("F929-FA97", OldCard.volumeOf("F929-FA97:Roms/Ps2"))
        assertEquals("75D7-DC5F", OldCard.volumeOf("/storage/75D7-DC5F/Roms/roms/dreamcast"))
        assertEquals("primary", OldCard.volumeOf("/storage/emulated/0/Roms/dreamcast"))
        assertNull(OldCard.volumeOf("something else"))
    }
    @Test fun onlyMissingCardsDoNotCountAsAGamesFolder() {
        assertTrue(OldCard.allGone(listOf("F929-FA97:Roms/Ps2", "9C33-6BBD:Roms/Ps2"), here))
        assertFalse(OldCard.allGone(listOf("F929-FA97:Roms/Ps2", "75D7-DC5F:Roms/roms/ps2"), here))
        assertFalse(OldCard.allGone(emptyList(), here))
        // a folder that can't be told is left alone, as before
        assertTrue(OldCard.hasUsable(listOf("something else"), here))
        assertFalse(OldCard.hasUsable(emptyList(), here))
    }
    @Test fun settingsFilesAsOnTheRg55g1() {
        val fly = "[config]\nDreamcast.ContentPath = ${tree}EFAF-3D4B%3ARoms%2Fdreamcast\nrend.x = 1\n"
        assertFalse(OldCard.hasUsable(OldCard.listed(fly, "Dreamcast.ContentPath"), here))
        assertTrue(OldCard.hasUsable(OldCard.listed(fly.replace("dreamcast\n", "dreamcast;/storage/75D7-DC5F/Roms/roms/dreamcast\n"), "Dreamcast.ContentPath"), here))
        assertTrue(OldCard.listed("Dreamcast.ContentPath = \nx = y\n", "Dreamcast.ContentPath").isEmpty())
        assertTrue(OldCard.allGone(OldCard.listed("gamedir=${tree}EFAF-3D4B%3ARoms%2Fdreamcast;\n", "gamedir"), here))
        val cemu = "<GamePaths>\n <Entry>${tree}EFAF-3D4B%3ARoms%2FWiiu/document/EFAF-3D4B%3ARoms%2FWiiu</Entry>\n</GamePaths><GameCache/>"
        assertEquals(1, OldCard.cemuPaths(cemu).size)
        assertFalse(OldCard.hasUsable(OldCard.cemuPaths(cemu), here))
        assertTrue(OldCard.cemuPaths("<GamePaths></GamePaths><Other><Entry>x</Entry></Other>").isEmpty())
    }
    @Test fun byHandLineIsATodoNotAnError() = assertTrue(Build72cRules.waitsForUser(OldCard.byHand("Redream", "x")))

    @Test fun aGamesFolderWithAnotherNameIsRecognised() {
        val c = Files.createTempDirectory("card").toFile()
        File(c, "Games/ps2").mkdirs(); File(c, "Games/ps2/a.iso").writeText("x"); File(c, "Games/snes").mkdirs(); File(c, "Games/snes/b.sfc").writeText("x")
        RomFolders.forgetDeeper(); RomFolders.confirmed = mapOf(c.absolutePath to File(c, "Games").absolutePath)
        try {
            val re = Regex(RomFolders.pathRegex(c.absolutePath, "ps2"))
            assertTrue(re.containsMatchIn("Games/ps2")); assertTrue(re.containsMatchIn("Roms/Ps2")); assertFalse(re.containsMatchIn("ARMSX2/ps2"))
        } finally { RomFolders.confirmed = emptyMap(); RomFolders.forgetDeeper() }
    }
}
