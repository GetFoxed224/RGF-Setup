package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.RetroidLauncherDb
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 76o: Retroid Launcher's ROM_DIRECTORY value (a JSON list of paths). */
class RetroidLauncherDbTest {
    private val all: (String) -> Boolean = { true }

    @Test fun emptyRowGetsOurFolder() =
        assertEquals("[\"/storage/A/Roms/Snes\"]", RetroidLauncherDb.newDirs(null, "/storage/A/Roms/Snes", all))

    @Test fun sameFolderIsLeftAlone() =
        assertNull(RetroidLauncherDb.newDirs("[\"/storage/A/Roms/Snes\"]", "/storage/A/Roms/Snes", all))

    @Test fun userFolderIsKeptAndOursAdded() =
        assertEquals("[\"/storage/emulated/0/MySnes\",\"/storage/A/Roms/Snes\"]",
            RetroidLauncherDb.newDirs("[\"/storage/emulated/0/MySnes\"]", "/storage/A/Roms/Snes", all))

    @Test fun goneCardIsDropped() =
        assertEquals("[\"/storage/A/Roms/Snes\"]",
            RetroidLauncherDb.newDirs("[\"/storage/OLD-CARD/Roms/Snes\"]", "/storage/A/Roms/Snes") { !it.contains("OLD-CARD") })

    @Test fun nothingToDo() = assertNull(RetroidLauncherDb.newDirs(null, null, all))

    @Test fun everyPlatformMapsToAKnownSystem() =
        RetroidLauncherDb.PLATFORMS.values.forEach { assertTrue(it, it in RomFolders.ALIASES) }
}
