package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GammaOS fork (Duo Lite, 1 Dec 2026): ARMSX2 2.9.7's armv8.2 build can't run on the Snapdragon 665 (ARMv8.0, no LSE atomics).
 * File names are the real release files (checked 1 Dec on all 63 GitHub apps; only ARMSX2 and ARMSX3 name builds by ARM level).
 */
class CpuLevelTest {
    private val armsx2 = listOf("ARMSX2-2.9.7-a11-armv8.2-sdk30.apk", "ARMSX2-2.9.7-a13-armv8.2-sdk33.apk",
        "ARMSX2-2.9.7-a15-armv8.2-sdk35.apk", "ARMSX2-2.9.7-legacy-armv8.0-sdk26.apk")
    private val armsx3 = listOf("ARMSX3-1.7.4-a11-armv8.2-sdk30.apk", "ARMSX3-1.7.4-a13-armv8.2-sdk33.apk",
        "ARMSX3-1.7.4-a15-armv8.2-sdk35.apk", "ARMSX3-1.7.4-legacy-armv8.1-sdk30.apk")
    private val d = AppDownloader()

    @Test fun duoLiteFeaturesAreArmv80() {
        // /proc/cpuinfo on the Duo Lite: no "atomics".
        assertEquals(80, AppDownloader.cpuLevelOf("fp asimd evtstrm aes pmull sha1 sha2 crc32 cpuid".split(" ").toSet()))
        assertEquals(82, AppDownloader.cpuLevelOf("fp asimd aes pmull sha1 sha2 crc32 atomics fphp asimdhp cpuid asimdrdm lrcpc dcpop asimddp".split(" ").toSet()))
        assertEquals(81, AppDownloader.cpuLevelOf("fp asimd crc32 atomics cpuid".split(" ").toSet()))
    }

    @Test fun namesGiveTheirLevel() {
        assertEquals(82, AppDownloader.cpuNeed("ARMSX2-2.9.7-a13-armv8.2-sdk33.apk"))
        assertEquals(80, AppDownloader.cpuNeed("ARMSX2-2.9.7-legacy-armv8.0-sdk26.apk"))
        assertEquals(null, AppDownloader.cpuNeed("app-arm64-v8a-release.apk"))
        // Architecture names, not CPU levels (Fable review 1).
        assertEquals(null, AppDownloader.cpuNeed("emu-armv8a-release.apk"))
        assertEquals(null, AppDownloader.cpuNeed("emu-armv8-a.apk"))
        assertEquals(80, AppDownloader.cpuNeed("x-armv8-sdk26.apk".replace("-sdk", "_sdk")))
        assertEquals(90, AppDownloader.cpuNeed("x-armv9.apk"))
    }

    @Test fun armv80HandheldGetsTheLegacyBuild() {
        assertEquals("ARMSX2-2.9.7-legacy-armv8.0-sdk26.apk", d.pickBest(armsx2, cpu = 80))
    }

    @Test fun newerHandheldKeepsAnArmv82Build() {
        assertTrue(d.pickBest(armsx2, cpu = 82).contains("armv8.2"))
        assertTrue(d.pickBest(armsx3, cpu = 90).contains("armv8.2"))
        assertEquals("ARMSX3-1.7.4-legacy-armv8.1-sdk30.apk", d.pickBest(armsx3, cpu = 81))
    }

    @Test fun noBuildFitsIsCpuTooOld() {
        val e = try { d.pickBest(armsx3, cpu = 80); null } catch (x: AppDownloader.CpuTooOld) { x }
        assertEquals("every build of it needs an ARMv8.1 processor or newer, and this handheld's is ARMv8.0, so it can't run here", e?.message)
    }

    @Test fun otherAppsUnchanged() {
        // GameNative's "legacy-xr" is a headset build, still skipped; unknown CPU = no filtering.
        assertEquals("gamenative-v1.4.1.apk", d.pickBest(listOf("gamenative-v1.4.1-legacy-xr.apk", "gamenative-v1.4.1.apk"), cpu = 80))
        assertTrue(d.pickBest(armsx2, cpu = null).contains("armv8.2"))
    }
}
