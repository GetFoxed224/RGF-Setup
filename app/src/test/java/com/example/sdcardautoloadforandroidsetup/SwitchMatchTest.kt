package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
import com.example.sdcardautoloadforandroidsetup.data.SwitchMatch
import com.example.sdcardautoloadforandroidsetup.data.SwitchMatch.Act
import com.example.sdcardautoloadforandroidsetup.data.SwitchMatch.Info
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Made-up keys and firmware files only. */
class SwitchMatchTest {
    @get:Rule val tmp = TemporaryFolder()
    private val hk = ByteArray(32) { (it * 7 + 3).toByte() }

    private fun nca(needs: Int, sdk: Int): ByteArray {
        val h = ByteArray(512)
        "NCA3".toByteArray().copyInto(h); h[0x06] = 2; h[0x20] = (needs + 1).toByte(); h[0x1e] = sdk.toByte()
        return ByteArray(512) + SwitchMatch.sector1(h, hk, encrypt = true) + ByteArray(2048)
    }

    private fun firmware(path: String, needs: Int, sdk: Int) = File(tmp.root, path).also { f ->
        f.parentFile!!.mkdirs()
        ZipOutputStream(f.outputStream()).use { z -> for ((n, b) in listOf("a.nca" to nca(1, 3), "b.nca" to nca(needs, sdk))) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
    }

    private fun keys(path: String, level: Int) = File(tmp.root, path).also { f ->
        f.parentFile!!.mkdirs()
        f.writeText("header_key = " + hk.joinToString("") { "%02x".format(it) } + "\n" + (0..level).joinToString("\n") { "master_key_%02x = ".format(it) + "0".repeat(32) })
    }

    @Test fun readsWhatAFirmwareNeeds() {
        assertEquals(Info(2, 0x15, 22L shl 16), SwitchMatch.infoOf(firmware("Firmware.zip", 0x15, 22), hk))
        assertNull(SwitchMatch.infoOf(firmware("Firmware2.zip", 0x15, 22), ByteArray(32)))
    }

    @Test fun theNewestThatMatchesTheKeysWinsWhateverItsName() {
        keys("a/prod.keys", 0x12); val best = keys("b/prod.keys", 0x15)
        firmware("Firmware 99.0.0.zip", 0x12, 19) // a wrong name
        val match = firmware("Switch/My firmware.zip", 0x15, 22)
        val newer = firmware("Firmware 23.5.0.zip", 0x16, 23) // these keys can't open it
        val s = FirmwareFinder.scan(tmp.root)
        assertEquals(best, s["prod.keys"]); assertEquals(match, s["switch_firmware"])
        val k23 = keys("c/prod.keys", 0x16)
        val t = FirmwareFinder.scan(tmp.root)
        assertEquals(k23, t["prod.keys"]); assertEquals(newer, t["switch_firmware"])
    }

    @Test fun anOldChoiceGivesWayOnlyToSomethingNewerAddedSince() {
        val old = keys("a/prod.keys", 0x12); val fwOld = firmware("Firmware 19.0.1.zip", 0x12, 19)
        val picks = mapOf("prod.keys" to old.path, "switch_firmware" to fwOld.path)
        val copy = keys("copy/prod.keys", 0x12)
        fun now(known: Map<String, Set<String>>) = FirmwareFinder.scan(FirmwareFinder.all(tmp.root), picks, known)
        assertEquals(old, now(emptyMap())["prod.keys"]) // an equal copy changes nothing
        copy.delete()
        val new = keys("b/prod.keys", 0x16); val fwNew = firmware("Firmware 23.5.0.zip", 0x16, 23)
        assertEquals(new, now(emptyMap())["prod.keys"]); assertEquals(fwNew, now(emptyMap())["switch_firmware"])
        val seen = mapOf("prod.keys" to setOf(old.path, new.path), "switch_firmware" to setOf(fwOld.path, fwNew.path))
        assertEquals(old, now(seen)["prod.keys"]); assertEquals(fwOld, now(seen)["switch_firmware"]) // chosen on purpose
    }

    @Test fun anEmulatorOnlyEverGetsNewerFirmwareItsKeysCanOpen() {
        val f22 = Info(238, 0x15, 22); val f23 = Info(238, 0x16, 23)
        assertEquals(Act.INSTALL, SwitchMatch.decide(0, f23, null, 0x16))
        assertEquals(Act.UPDATE, SwitchMatch.decide(238, f23, f22, 0x16))
        assertEquals(Act.KEYS_TOO_OLD, SwitchMatch.decide(238, f23, f22, 0x15))
        assertEquals(Act.KEEP, SwitchMatch.decide(238, f22, f23, 0x16)) // never back to an older one
        assertEquals(Act.KEEP, SwitchMatch.decide(238, f23, f23, 0x16))
        assertEquals(Act.KEEP, SwitchMatch.decide(238, null, f22, 0x16)); assertEquals(Act.KEEP, SwitchMatch.decide(238, f23, null, 0x16))
    }
}
