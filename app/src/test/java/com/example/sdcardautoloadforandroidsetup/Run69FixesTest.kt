package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
import com.example.sdcardautoloadforandroidsetup.data.MainScreen
import com.example.sdcardautoloadforandroidsetup.data.NetRetry
import com.example.sdcardautoloadforandroidsetup.data.PickerRules
import com.example.sdcardautoloadforandroidsetup.data.PostChecks
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Build 70: the fixes from GoldenCardBuild/RUN69_ANALYSIS.md that can be checked on the PC. */
class Run69FixesTest {
    @get:Rule val tmp = TemporaryFolder()

    // ---- Fix 1: RGF Setup's own component ----

    @Test fun selfComponentUsesTheRealClassName() {
        assertEquals("com.retrogodfox.rgfsetup/com.example.sdcardautoloadforandroidsetup.MainActivity",
            MainScreen.selfComponent("com.retrogodfox.rgfsetup"))
    }

    // ---- Fix 2: firmware put straight into Download on a handheld with no card ----

    private fun file(path: String, bytes: Int): File = File(tmp.root, path).also { it.parentFile!!.mkdirs(); it.writeBytes(ByteArray(bytes) { 7 }) }

    @Test fun firmwareAlreadyInDownloadIsUsedAsItIs() {
        val f = file("Download/PS3UPDAT.PUP", 100)
        assertEquals(f.absolutePath, FirmwareFinder.toDownload(f, tmp.root)!!.absolutePath)
    }

    @Test fun firmwareElsewhereIsCopiedIntoDownloadAndTheOriginalKept() {
        val f = file("bios/PS3UPDAT.PUP", 100)
        val t = FirmwareFinder.toDownload(f, tmp.root)!!
        assertEquals(File(tmp.root, "Download/PS3UPDAT.PUP").absolutePath, t.absolutePath)
        assertEquals(100L, t.length())
        assertTrue(f.isFile)
        assertFalse(File(tmp.root, "Download/PS3UPDAT.PUP.rgfpart").exists())
    }

    @Test fun sameSizeCopyInDownloadIsReused() {
        val f = file("bios/PS3UPDAT.PUP", 100)
        val there = file("Download/PS3UPDAT.PUP", 100)
        var copied = false
        val t = FirmwareFinder.toDownload(f, tmp.root) { _, _ -> copied = true; true }
        assertEquals(there.absolutePath, t!!.absolutePath)
        assertFalse(copied)
    }

    @Test fun aDifferentFileInDownloadIsNeverOverwritten() {
        val f = file("bios/PS3UPDAT.PUP", 100)
        val there = file("Download/PS3UPDAT.PUP", 50)
        assertNull(FirmwareFinder.toDownload(f, tmp.root))
        assertEquals(50L, there.length())
        assertTrue(FirmwareFinder.lastProblem!!.contains("already in Download"))
    }

    // ---- Fix 4: aPS3e is only OK with its firmware seen ----

    private val gamesOk = PostChecks.Check(PostChecks.Verdict.OK, "games folder: x")
    private val gamesUnknown = PostChecks.Check(PostChecks.Verdict.UNKNOWN, "no saved access")

    @Test fun aps3eFirmwareThereIsOk() {
        assertEquals(PostChecks.Verdict.OK, PostChecks.aps3eVerdict(true, true, gamesOk).verdict)
        assertEquals(PostChecks.Verdict.UNKNOWN, PostChecks.aps3eVerdict(true, true, gamesUnknown).verdict)
    }

    @Test fun aps3ePupButNoFirmwareIsNotSet() {
        val c = PostChecks.aps3eVerdict(false, true, gamesOk)
        assertEquals(PostChecks.Verdict.NOT_SET, c.verdict)
        assertEquals("PS3 firmware isn't installed", c.detail)
    }

    @Test fun aps3eNoPupOrNoLookIsUnknownNeverOk() {
        assertEquals(PostChecks.Verdict.UNKNOWN, PostChecks.aps3eVerdict(false, false, gamesOk).verdict)
        assertEquals(PostChecks.Verdict.UNKNOWN, PostChecks.aps3eVerdict(null, true, gamesOk).verdict)
    }

    // ---- Fixes 7 and 8: Choose apps ----

    private val rows = listOf(
        PickerRules.Row("A", supported = true, golden = true),
        PickerRules.Row("B", supported = true, golden = false),
        PickerRules.Row("ES", supported = true, golden = true),
        PickerRules.Row("IISU", supported = true, golden = false),
        PickerRules.Row("X", supported = false, golden = true)
    )
    private val fe = setOf("ES", "IISU")

    @Test fun presetsLeaveTheFrontEndsAlone() {
        val now = setOf("A", "ES", "IISU")
        assertEquals(emptySet<String>(), PickerRules.preset("none", rows, now) { it in fe }) // 72k: None = 0, front ends too
        assertEquals(setOf("A", "B", "IISU"), PickerRules.preset("all", rows, setOf("IISU")) { it in fe })
        assertEquals(setOf("A"), PickerRules.preset("golden", rows, emptySet()) { it in fe })
    }

    @Test fun presetsWithoutFrontEndRulesWorkAsBefore() {
        assertEquals(emptySet<String>(), PickerRules.preset("none", rows, setOf("A", "ES")) { false })
        assertEquals(setOf("A", "B", "ES", "IISU"), PickerRules.preset("all", rows, emptySet()) { false })
    }

    @Test fun hiddenRememberedTickIsDropped() {
        // X360 remembered while the Xbox 360 group was off (listed but not shown); None, then Xendroid ticked.
        val saved = PickerRules.saved(remembered = setOf("X360", "A", "OTHER"), listed = setOf("X360", "A", "XENDROID"), selected = setOf("XENDROID"))
        assertEquals(setOf("OTHER", "XENDROID"), saved)
        assertFalse("X360" in saved)
    }

    // ---- Fix 9: folders by word match ----

    @Test fun wordMatchFindsCommonNames() {
        assertEquals("psx", RomFolders.systemOf("Sony PlayStation"))
        assertEquals("ps2", RomFolders.systemOf("PlayStation 2"))
        assertEquals("saturn", RomFolders.systemOf("Sega Saturn"))
        assertEquals("gba", RomFolders.systemOf("Nintendo - Game Boy Advance"))
        assertEquals("psx", RomFolders.systemOf("PS1 Games"))
        assertEquals("dreamcast", RomFolders.systemOf("Sega - Dreamcast"))
        assertEquals("gbc", RomFolders.systemOf("GameBoy Color"))
        assertEquals("gb", RomFolders.systemOf("Nintendo Game Boy"))
        assertEquals("genesis", RomFolders.systemOf("Sega Mega Drive"))
        assertEquals("segacd", RomFolders.systemOf("Sega CD"))
        assertEquals("lynx", RomFolders.systemOf("Atari Lynx"))
        assertEquals("atari2600", RomFolders.systemOf("Atari 2600"))
    }

    @Test fun shortNamesAndCaseStillWork() {
        assertEquals("saturn", RomFolders.systemOf("SS"))
        assertEquals("psx", RomFolders.systemOf("PS"))
        assertEquals("psx", RomFolders.systemOf("psx"))
        assertEquals("nds", RomFolders.systemOf("NDS"))
        assertEquals("nds", RomFolders.systemOf("ds"))
        assertEquals("switch", RomFolders.systemOf("Nintendo Switch"))
        assertEquals("gba", RomFolders.systemOf("GBADVANCE"))
    }

    @Test fun wordMatchDoesNotOverreach() {
        assertFalse(RomFolders.matches("PS2", "psx"))
        assertFalse(RomFolders.matches("GB", "gba"))
        assertNull(RomFolders.systemOf("Sega"))
        assertNull(RomFolders.systemOf("Nintendo"))
        assertNull(RomFolders.systemOf("My Games"))
        assertTrue(RomFolders.matches("Sega Saturn", "saturn"))
        assertFalse(RomFolders.matches("Sega Saturn", "genesis"))
    }

    @Test fun psxStillBeatsPsAndWordMatchedFoldersAreFound() {
        val root = tmp.newFolder("card")
        val roms = File(root, "Roms").apply { mkdirs() }
        File(roms, "PS").mkdirs(); File(roms, "PS/a.chd").writeText("x"); File(roms, "PS/b.chd").writeText("x")
        File(roms, "psx").mkdirs()
        File(roms, "Sega Saturn").mkdirs()
        assertEquals("psx", RomFolders.findIn(root.path, "psx")!!.name)
        assertEquals("Sega Saturn", RomFolders.findIn(root.path, "saturn")!!.name)
        assertTrue(RomFolders.hasFolderFor(roms, "saturn"))
        assertTrue(RomFolders.pathRegex(root.path, "saturn").contains("Sega Saturn"))
    }

    // ---- Fix 16: which download failures get a second go ----

    @Test fun networkFailuresAreRecognised() {
        assertTrue(NetRetry.isNetwork(java.net.UnknownHostException("github.com")))
        assertTrue(NetRetry.isNetwork(java.io.IOException("Unable to resolve host \"github.com\": No address associated with hostname")))
        assertTrue(NetRetry.isNetwork(RuntimeException("wrapped", java.net.SocketTimeoutException("read timed out"))))
        assertFalse(NetRetry.isNetwork(IllegalStateException("no APK in its release")))
        assertFalse(NetRetry.isNetwork(null))
    }
}
