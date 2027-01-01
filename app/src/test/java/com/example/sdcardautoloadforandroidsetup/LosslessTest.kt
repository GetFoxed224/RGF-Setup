package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 31 Dec 2026 (owner): one Lossless.dll, chosen at the start, for every emulator that uses it. */
class LosslessTest {
    private val L = FirmwareFinder.LOSSLESS
    private fun dir() = java.nio.file.Files.createTempDirectory("lossless").toFile().apply { deleteOnExit() }
    private fun dll(f: File, size: Int = 6_267_904, head: String = "MZ") = f.apply { parentFile?.mkdirs(); writeBytes(ByteArray(size).also { b -> head.forEachIndexed { i, c -> b[i] = c.code.toByte() } }) }

    @Test fun onlyTheRealLibraryIsAccepted() {
        val d = dir()
        assertNull(FirmwareFinder.problem(L, real(File(d, "Lossless.dll")), d))
        assertEquals("3.3 is refused when it is picked", FirmwareFinder.LOSSLESS_OLD, FirmwareFinder.problem(L, dll(File(d, "new/Lossless.dll")), d))
        assertNotNull("a small file", FirmwareFinder.problem(L, dll(File(d, "a/Lossless.dll"), 160_000), d))
        assertNotNull("not a Windows library", FirmwareFinder.problem(L, dll(File(d, "b/Lossless.dll"), head = "PK"), d))
        assertNotNull("missing", FirmwareFinder.problem(L, File(d, "none.dll"), d))
    }
    /** A usable one: the small library below, padded to a believable size. */
    private fun real(f: File) = f.apply { parentFile?.mkdirs(); writeBytes(library((280..351).toList(), 0x07230203).readBytes().copyOf(6_000_000)) }
    /** RG 47G1, 1 Jan 2027: 3.3 was picked with 3.2.2 beside it, and the run skipped it without a word. */
    @Test fun oneThatWorksWinsOverAnOldPickOfOneThatDoesNot() {
        val d = dir(); val keep = FirmwareFinder.internalRoots
        try {
            FirmwareFinder.internalRoots = emptyList()
            val bad = dll(File(d, "a/Lossless.dll")); val good = real(File(d, "b/Lossless.dll"))
            assertEquals(listOf(good, bad), FirmwareFinder.all(d)[L])
            for (known in listOf(null, mapOf(L to setOf(bad.absolutePath, good.absolutePath))))
                assertEquals(good, FirmwareFinder.scan(FirmwareFinder.all(d), mapOf(L to bad.absolutePath), known)[L])
            good.delete()
            assertEquals("the only one: kept, with its warning", bad, FirmwareFinder.scan(FirmwareFinder.all(d), mapOf(L to bad.absolutePath), null)[L])
        } finally { FirmwareFinder.internalRoots = keep }
    }
    @Test fun itIsFoundByNameWhateverTheCase() {
        val d = dir(); val keep = FirmwareFinder.internalRoots
        try {
            FirmwareFinder.internalRoots = emptyList()
            val f = dll(File(d, "Download/lossless.DLL")); dll(File(d, "Download/LosslessScaling.dll"), 167_424)
            assertEquals(listOf(f), FirmwareFinder.all(d)[L])
        } finally { FirmwareFinder.internalRoots = keep }
    }
    @Test fun everyListedAppIsAskedAboutAndKeepsItsOtherFiles() {
        for (p in FirmwareFinder.LOSSLESS_APPS) assertTrue(p, L in FirmwareFinder.NEEDS.getValue(p))
        assertTrue("prod.keys" in FirmwareFinder.NEEDS.getValue("dev.eden.eden_emulator"))
        assertTrue("PS3UPDAT.PUP" in FirmwareFinder.NEEDS.getValue("com.armsx3"))
        assertTrue(L in FirmwareFinder.LABELS)
    }
    /** 1 Jan 2027: 360 Bones calls 3.3 "Ready" but can't start frame generation with it. */
    @Test fun bonesOnlyGetsAFileItCanUse() {
        val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue("not picked", "k == FirmwareFinder.LOSSLESS && !FirmwareFinder.hasReadyShaders(found)" in vm)
        assertTrue("and said", "result(\"360 Bones\", bones, FRAME_GEN, RunStatus.SKIPPED, LOSSLESS_OLD)" in vm)
        val said = FirmwareFinder.LOSSLESS_OLD
        assertTrue("translated", said.replace("'", "\\'") in File("src/main/res/values/strings.xml").readText())
    }
    @Test fun onlyBuildsThatKnowFrameGenerationGetTheFile() {
        assertTrue(FirmwareFinder.losslessReady("dev.eden.eden_emulator.nightly", "frame_gen\\default=true\nframe_gen=false\n"))
        assertFalse("an older Eden", FirmwareFinder.losslessReady("dev.eden.eden_emulator", "use_vsync=1\n"))
        assertTrue(FirmwareFinder.losslessReady("info.cemu.cemuplus", ""))
    }
    /** A tiny Windows library with one resource section holding [ids], each starting with [magic]. */
    private fun library(ids: List<Int>, magic: Int): File {
        val b = java.nio.ByteBuffer.allocate(0x4000).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put(0, 'M'.code.toByte()).put(1, 'Z'.code.toByte()).putInt(60, 0x80).putInt(0x80, 0x4550)
        b.putShort(0x86, 1).putShort(0x94, 240); val opt = 0x98; b.putShort(opt, 0x20B).putInt(opt + 112 + 16, 0x1000)
        val s = opt + 240; b.putInt(s + 8, 0x3000).putInt(s + 12, 0x1000).putInt(s + 20, 0x400)
        val base = 0x400; val top = 0x80000000.toInt()
        b.putShort(base + 14, 1).putInt(base + 16, 10).putInt(base + 20, top or 24)
        b.putShort(base + 24 + 14, ids.size.toShort())
        ids.forEachIndexed { i, id ->
            val dir = 0x400 + 32 * i; val leaf = 0x1000 + 16 * i; val data = 0x2000 + 4 * i
            b.putInt(base + 24 + 16 + 8 * i, id).putInt(base + 24 + 20 + 8 * i, top or dir)
            b.putShort(base + dir + 14, 1).putInt(base + dir + 16, 1033).putInt(base + dir + 20, leaf)
            b.putInt(base + leaf, 0x1000 + data).putInt(base + leaf + 4, 4).putInt(base + data, magic)
        }
        return File.createTempFile("lossless", ".dll").apply { deleteOnExit(); writeBytes(b.array()) }
    }
    @Test fun onlyAFileWithReadyShadersGoesToEdenAndCemuPlus() {
        assertTrue(FirmwareFinder.hasReadyShaders(library((280..351).toList(), 0x07230203)))
        assertFalse("3.3's layout", FirmwareFinder.hasReadyShaders(library((280..302).toList(), 0x43425844)))
        assertFalse("other shaders", FirmwareFinder.hasReadyShaders(library((280..351).toList(), 0x43425844)))
        assertFalse("not a library", FirmwareFinder.hasReadyShaders(File.createTempFile("notalibrary", ".dll").apply { deleteOnExit(); writeText("hello") }))
    }
    @Test fun edensLateUpdateOfferIsAnsweredNo() {
        val p = "dev.eden.eden_emulator.nightly"
        fun seen(vararg t: String) = t.map { com.example.sdcardautoloadforandroidsetup.data.WindowRules.Seen(it, p) }
        val act = com.example.sdcardautoloadforandroidsetup.data.WindowRules.decide(seen("Update Available", "Would you like to download it?", "Cancel", "Don't Show Again", "OK"), p)
        assertEquals("Cancel", act?.button)
        assertNull(com.example.sdcardautoloadforandroidsetup.data.WindowRules.decide(seen("Search games", "Folder"), p))
    }
    @Test fun aFolderTheAppCannotOpenIsNotDone() {
        assertFalse("the Thor's first try", FirmwareFinder.appCanRead(listOf("2700", "600"), listOf("10170", "0", "0")))
        assertTrue(FirmwareFinder.appCanRead(listOf("2777", "666"), listOf("10170", "2000", "2000")))
        assertTrue(FirmwareFinder.appCanRead(listOf("2770", "660"), listOf("10170", "10170", "10170")))
        assertFalse(FirmwareFinder.appCanRead(listOf("2777"), listOf("10170", "0")))
    }
    @Test fun bonesFrameGenerationIsReadFromItsRow() {
        assertTrue(TapScripts.bonesFgOff(listOf("Display at 60 Hz", "Off", "Frame generation (LSFG)", "Off", "Adds frames")))
        assertTrue(TapScripts.bonesFgOff(listOf("フレーム生成 (LSFG)", "オフ")))
        assertFalse("the user's own choice", TapScripts.bonesFgOff(listOf("Unlock 60 FPS", "Off", "Frame generation (LSFG)", "2×")))
        assertFalse(TapScripts.bonesFgOff(listOf("Brightness", "Off")))
    }
}
