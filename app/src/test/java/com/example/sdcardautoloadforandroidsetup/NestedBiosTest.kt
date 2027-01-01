package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** 30 Dec 2026 (RG 47G1): firmware in ROMs/Roms/bios, the BIOS folder in use, was "not found", so ARMSX3, aPS3e and Vita3K were left out. */
class NestedBiosTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun scan(vararg files: String): Map<String, File> {
        val card = tmp.newFolder("card"); val old = FirmwareFinder.internalRoots
        for (p in files) File(card, p).apply { parentFile!!.mkdirs(); writeText("x") }
        FirmwareFinder.internalRoots = emptyList()
        return try { FirmwareFinder.scan(card) } finally { FirmwareFinder.internalRoots = old }
    }

    @Test fun firmwareInTheNestedBiosFolderIsFound() {
        val r = scan("ROMs/Roms/bios/PS3UPDAT.PUP", "ROMs/Roms/bios/PSVUPDAT.PUP", "ROMs/Roms/bios/Vita/PSP2UPDAT.PUP", "ROMs/Roms/psx/a.chd")
        for (k in listOf("PS3UPDAT.PUP", "PSVUPDAT.PUP", "PSP2UPDAT.PUP")) assertNotNull(k, r[k])
    }

    @Test fun theUsualPlaceStillCountsAndGameFoldersAreNotSearched() {
        assertNotNull(scan("Roms/bios/Ps3/PS3UPDAT.PUP")["PS3UPDAT.PUP"])
    }

    @Test fun aGameFolderIsNotSearched() {
        assertNull(scan("ROMs/Roms/ps3/PS3UPDAT.PUP")["PS3UPDAT.PUP"])
    }
}
