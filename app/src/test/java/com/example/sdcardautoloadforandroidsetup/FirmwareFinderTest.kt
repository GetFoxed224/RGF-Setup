package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FirmwareFinderTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun zip(path: String, entry: String): File = File(tmp.root, path).also { f ->
        f.parentFile!!.mkdirs()
        ZipOutputStream(f.outputStream()).use { it.putNextEntry(ZipEntry(entry)); it.write(1); it.closeEntry() }
    }

    @Test fun newestFirmwareWinsAndAllAreListed() {
        zip("Switch/Firmware 19.0.1.zip", "a.nca")
        val new = zip("Switch/22.5.0.zip", "sub/b.NCA")
        zip("Switch/Firmware 9.2.0.zip", "a.nca")
        val all = FirmwareFinder.all(tmp.root)["switch_firmware"]!!.map { it.name }
        assertEquals(listOf("22.5.0.zip", "Firmware 19.0.1.zip", "Firmware 9.2.0.zip"), all)
        assertEquals(new, FirmwareFinder.scan(tmp.root)["switch_firmware"])
    }

    @Test fun otherZipsAreNotFirmware() {
        zip("PS3 firmware 4.93.0.zip", "PS3UPDAT.PUP")
        zip("tool-1.2.3.zip", "readme.txt")
        zip("plain.zip", "a.nca")
        zip("Roms/Firmware 22.5.0.zip", "a.nca")
        assertNull(FirmwareFinder.scan(tmp.root)["switch_firmware"])
    }

    @Test fun chosenFileWinsWhileItExists() {
        val old = zip("Firmware 19.0.1.zip", "a.nca")
        val new = zip("Firmware 22.5.0.zip", "a.nca")
        assertEquals(old, FirmwareFinder.scan(tmp.root, mapOf("switch_firmware" to old.path))["switch_firmware"])
        assertEquals(new, FirmwareFinder.scan(tmp.root, mapOf("switch_firmware" to old.path + "x"))["switch_firmware"])
    }

    @Test fun firmwareFolderAndKeys() {
        File(tmp.root, "Firmware 22.5.0").mkdirs(); File(tmp.root, "Firmware 22.5.0/a.nca").writeText("x")
        File(tmp.root, "Switch").mkdirs(); File(tmp.root, "Switch/prod.keys").writeText("x")
        val s = FirmwareFinder.scan(tmp.root)
        assertEquals("Firmware 22.5.0", s["switch_firmware"]!!.name)
        assertEquals("prod.keys", s["prod.keys"]!!.name)
    }

    @Test fun internalFirmwareIsFoundAndCopiedToTheCard() {
        val card = File(tmp.root, "card").apply { mkdirs() }
        val internal = File(tmp.root, "internal").apply { mkdirs() }
        File(card, "BIOS").mkdirs()
        val pup = File(internal, "Download/PS3UPDAT.PUP").apply { parentFile!!.mkdirs(); writeText("firmware") }
        val old = FirmwareFinder.internalRoots
        try {
            FirmwareFinder.internalRoots = listOf(internal)
            assertEquals(pup, FirmwareFinder.scan(card)["PS3UPDAT.PUP"])
            assertNull(FirmwareFinder.problem("PS3UPDAT.PUP", pup, card)) // not refused for being off the card
            val copy = FirmwareFinder.toCard(pup, card)!!
            assertEquals(File(card, "BIOS/PS3UPDAT.PUP"), copy)
            assertEquals("firmware", copy.readText())
            assertEquals(true, pup.isFile) // the original stays
            assertEquals(copy, FirmwareFinder.toCard(pup, card)) // reused, not copied again
            // A different file of the same name on the card is never overwritten.
            File(card, "BIOS/PSVUPDAT.PUP").writeText("other")
            val vita = File(internal, "Download/PSVUPDAT.PUP").apply { writeText("vita fw") }
            assertEquals(File(card, "BIOS/RGF-firmware/PSVUPDAT.PUP"), FirmwareFinder.toCard(vita, card))
            assertEquals("other", File(card, "BIOS/PSVUPDAT.PUP").readText())
            // The card's copy comes first in the scan.
            assertEquals(File(card, "BIOS/PS3UPDAT.PUP"), FirmwareFinder.scan(card)["PS3UPDAT.PUP"])
        } finally { FirmwareFinder.internalRoots = old }
    }

    @Test fun wrongFilesAreRefused() {
        val z = zip("other.zip", "readme.txt")
        assertNotNull(FirmwareFinder.problem("switch_firmware", z, tmp.root))
        assertNotNull(FirmwareFinder.problem("prod.keys", z, tmp.root))
        assertNull(FirmwareFinder.problem("switch_firmware", zip("fw.zip", "a.nca"), tmp.root))
    }

    /** Dummy keys file: master keys 00..[top] (fake values, never real keys). */
    private fun keys(path: String, top: Int): File = File(tmp.root, path).also { f ->
        f.parentFile!!.mkdirs()
        f.writeText((0..top).joinToString("\n") { "master_key_%02x = %s".format(it, "0".repeat(32)) } + "\n")
    }

    @Test fun newestKeysWinOverAnOldCopyInTheGamesFolder() {
        // RG DS card (1 Dec): an old 19.0.1 prod.keys (up to 0x12) deep in the games folder, newer ones (up to 0x15) on top.
        val old = keys("Roms/Switch/Firmware package/19.0.1/ProdKeys.net-v19.0.1/prod.keys", 0x12)
        val new = keys("Switch/prod.keys", 0x15)
        assertEquals(0x15, FirmwareFinder.masterKeyLevel(new.readText()))
        assertEquals(listOf(new, old), FirmwareFinder.bestKeysFirst(listOf(old, new)))
        // Same level: the newer version in the path first.
        val a = keys("A/19.0.1/prod.keys", 0x12); val b = keys("B/20.1.0/prod.keys", 0x12)
        assertEquals(listOf(b, a), FirmwareFinder.bestKeysFirst(listOf(a, b)))
        assertEquals(new, FirmwareFinder.scan(tmp.root)["prod.keys"])
    }
}
