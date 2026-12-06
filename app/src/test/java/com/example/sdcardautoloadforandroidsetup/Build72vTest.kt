package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.BiosFolders
import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Test 72v (GoldenCardBuild/REVIEW_FABLE_29NOV_FLIP2.md Fix A, Fix B, section 5). */
class Build72vTest {
    @get:Rule val tmp = TemporaryFolder()

    private val r = Build72cRules
    private val defaults = listOf("Internal shared storage", "Internal storage", "Disk")
    private val internal = "/storage/emulated/0"

    /** The 72u expression, for the layouts that pass today (byte-for-byte check). */
    private fun old(root: String?, cardRoot: String, labels: List<String>, cardLabel: String, removable: List<String>): List<String> {
        val inside = root != null && root.startsWith("/storage/emulated/")
        val cardInside = cardRoot.startsWith("/storage/emulated/")
        return if (inside) r.internalRootNames(labels, defaults, cardLabel, cardInside, removable)
            else if (cardInside) r.notRemovable(listOf(cardLabel) + labels + defaults, removable).filter { it.isNotBlank() }.distinct() else listOf(cardLabel)
    }

    @Test fun inside_internalNamesAsBefore() { // RP6 Azahar: 3DS on internal, games card "disk" chosen
        val labels = listOf("Retroid Pocket 6", "Internal storage")
        val got = r.pickerRootNames(internal, "/storage/9C33-6BBD", labels, defaults, "disk", listOf("disk"), mapOf("/storage/9C33-6BBD" to "disk"))
        assertEquals(old(internal, "/storage/9C33-6BBD", labels, "disk", listOf("disk")), got)
        assertTrue("Retroid Pocket 6" in got); assertFalse(got.any { it.equals("disk", true) })
        assertTrue(r.pickerWantsInternal(internal, "/storage/9C33-6BBD"))
    }

    @Test fun rootOnCard_gamesInternal_flip2() { // Flip 2: games internal, BIOS on the card "disk" (/storage/903C-CFC6)
        val labels = listOf("Retroid Pocket Flip2", "Internal storage")
        val card = "/storage/903C-CFC6"
        val got = r.pickerRootNames(card, internal, labels, defaults, "Internal shared storage", listOf("disk"), mapOf(card to "disk"))
        assertEquals(listOf("disk"), got)
        // 72u gave internal storage's names here (the bug).
        assertFalse(old(card, internal, labels, "Internal shared storage", listOf("disk")).contains("disk"))
        // The picker is after the SD card: place "the SD card", proof line "picked 903C-CFC6:bios".
        assertFalse(r.pickerWantsInternal(card, internal))
        assertEquals("picked 903C-CFC6:bios", com.example.sdcardautoloadforandroidsetup.data.PickerRead.proof(r.pickerWantsInternal(card, internal), File(card).name, listOf("bios")))
        // No map entry: the only removable label; a trailing slash on the root still matches.
        assertEquals(listOf("disk"), r.pickerRootNames(card, internal, labels, defaults, "Internal shared storage", listOf("disk"), emptyMap()))
        assertEquals(listOf("disk"), r.pickerRootNames("$card/", internal, labels, defaults, "Internal shared storage", listOf("disk", "USB drive"), mapOf(card to "disk", "/storage/1234-ABCD" to "USB drive")))
        // Card and USB stick, no map: the name is unknown (blank), never internal storage's names.
        assertEquals(listOf(""), r.pickerRootNames(card, internal, labels, defaults, "Internal shared storage", listOf("disk", "USB drive"), emptyMap()))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(taps.contains("val place = if (inside) \"internal storage\" else \"the SD card\""))
    }

    @Test fun noRoot_gamesInternal_rg557AndClassicAsBefore() {
        val labels = listOf("RG557", "Internal storage")
        val got = r.pickerRootNames(null, internal, labels, defaults, "RG557", emptyList(), emptyMap())
        assertEquals(old(null, internal, labels, "RG557", emptyList()), got)
        assertEquals("RG557", got.first())
        // Flip 2 72o trap: the card "disk" never stands for internal storage.
        val f2 = r.pickerRootNames(null, internal, listOf("Retroid Pocket Flip2"), defaults, "Retroid Pocket Flip2", listOf("disk"), mapOf("/storage/903C-CFC6" to "disk"))
        assertEquals(old(null, internal, listOf("Retroid Pocket Flip2"), "Retroid Pocket Flip2", listOf("disk")), f2)
        assertFalse(f2.any { it.equals("disk", true) })
        assertTrue(r.pickerWantsInternal(null, internal))
    }

    @Test fun gamesOnCard_rp6AndThorAsBefore() {
        val labels = listOf("Retroid Pocket 6", "Internal storage")
        for ((cardRoot, label) in listOf("/storage/9C33-6BBD" to "disk", "/storage/75D7-DC5F" to "SD card")) {
            // The map's name differs from cardLabel: cardLabel still wins on the games card itself.
            val map = mapOf(cardRoot to "Other name")
            assertEquals(listOf(label), r.pickerRootNames(cardRoot, cardRoot, labels, defaults, label, listOf(label), map))
            assertEquals(listOf(label), r.pickerRootNames(null, cardRoot, labels, defaults, label, listOf(label), map))
            assertEquals(old(cardRoot, cardRoot, labels, label, listOf(label)), r.pickerRootNames(cardRoot, cardRoot, labels, defaults, label, listOf(label), map))
            assertFalse(r.pickerWantsInternal(cardRoot, cardRoot)); assertFalse(r.pickerWantsInternal(null, cardRoot))
        }
        // A second volume that is not the games card: its own name; cardLabel kept when it agrees.
        assertEquals(listOf("USB drive"), r.pickerRootNames("/storage/1234-ABCD", "/storage/9C33-6BBD", labels, defaults, "disk", listOf("disk", "USB drive"), mapOf("/storage/1234-ABCD" to "USB drive")))
        assertEquals(listOf("disk"), r.pickerRootNames("/storage/1234-ABCD", "/storage/9C33-6BBD", labels, defaults, "disk", listOf("disk"), mapOf("/storage/1234-ABCD" to "DISK")))
    }

    private fun file(root: File, rel: String, bytes: Int = 1024) =
        File(root, rel).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(bytes) { 1 }) }

    @Test fun ps1Bios_notTheNeoGeoCdFolder() { // test 74w, RP4 Pro: bios/neocd/ holds 512 KB .bin files too
        val card = tmp.newFolder("card74w")
        BiosFolders.internalRoots = emptyList()
        file(card, "bios/neocd/neocd.bin", 512 * 1024); file(card, "bios/neocd/top-sp1.bin", 512 * 1024)
        assertFalse(BiosFolders.holds(card) { BiosFolders.isPs1Bios(it) })
        file(card, "bios/scph1001.bin", 512 * 1024)
        assertEquals(File(card, "bios").absolutePath, BiosFolders.folderHolding(card) { BiosFolders.isPs1Bios(it) }!!.absolutePath)
    }

    @Test fun needsBios_noPs1Bios_skips() { // Flip 2: a bios folder with other files, no PS1 BIOS
        val card = tmp.newFolder("card")
        BiosFolders.internalRoots = emptyList()
        file(card, "bios/dc_boot.bin", 2 * 1024 * 1024); file(card, "bios/ps2/SCPH-70012.bin", 4 * 1024 * 1024)
        assertFalse(BiosFolders.holds(card) { BiosFolders.isPs1Bios(it) }) // ARMSX1 skipped ("add a PS1 BIOS")
        assertTrue(BiosFolders.holds(card) { BiosFolders.isPs2Bios(it) })
        assertNotNull(BiosFolders.folderHolding(card) { BiosFolders.isPs1Bios(it) }) // armsxBios keeps its fallback
        file(card, "bios/scph5501.bin", 512 * 1024)
        assertTrue(BiosFolders.holds(card) { BiosFolders.isPs1Bios(it) })
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val needs = taps.substringAfter("private fun needsBios(").substringBefore("val ARMSX2_SETUP")
        assertTrue(needs.contains("BiosFolders.holds(java.io.File(pad.cardRoot))")); assertFalse(needs.contains("folderHolding"))
        assertTrue(taps.substringAfter("private fun armsxBios(").substringBefore("return listOf(").contains("BiosFolders.folderHolding("))
    }

    @Test fun iisuWaitAndCocoonBox() {
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(taps.contains("No ES-DE gamelists found\", 240_000, why = \"iiSU didn't read the artwork folder\")"))
        val art = taps.substringAfter("fun cocoonArt(").substringBefore("keyevent 108")
        assertTrue(art.contains("Step.IfShown(\"^Enhanced device access$\", listOf(Step.Do { pageTap(COCOON, \"^Keep disabled$\", \"^Enhanced device access$\") }, Step.Pause(1_500)))"))
    }
}
