package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.GammaOs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** GammaOS fork, phase 1: names, the "own folder" rule behind the never-change guard, and that nothing changes off GammaOS. */
class GammaOsTest {

    @Test fun recognisesGammaOsCoreByLineageVersion() {
        assertEquals("1.5.0", GammaOs.coreVersion("1.5.0", "GammaOS_Next_Lite"))
        assertEquals("Core Beta3", GammaOs.coreVersion("", "GammaOS_Core_Beta3")) // Powkiddy X55, 3 Dec
        assertEquals("", GammaOs.coreVersion("", "21.0-20250101-UNOFFICIAL"))
        assertEquals("", GammaOs.coreVersion("", ""))
    }

    @Test fun spellsUnknownDeviceCodes() {
        assertEquals("Retroid Pocket Duo Lite", GammaOs.spell("retroidpocketduolite"))
        assertEquals("Retroid Pocket Mini", GammaOs.spell("retroidpocketmini"))
    }

    private fun owner(path: String) = GammaOs.OWN_DIR.find(path)?.groupValues?.get(1)

    @Test fun findsTheAppWhoseFolderAPathIsIn() {
        assertEquals("com.retroarch.aarch64", owner("/storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg"))
        assertEquals("org.ppsspp.ppsspp", owner("/data/media/0/Android/data/org.ppsspp.ppsspp"))
        assertEquals("com.dsemu.drastic", owner("/data/data/com.dsemu.drastic/shared_prefs/x.xml"))
        assertEquals("com.flycast.emulator", owner("/data/user/0/com.flycast.emulator/files/emu.cfg"))
        assertEquals("com.magneticchen.daijishou", owner("/data/user_de/0/com.magneticchen.daijishou/x"))
        // Shared folders (RetroArch/, PSP/, Roms/) belong to no app.
        assertNull(owner("/storage/emulated/0/RetroArch/retroarch.cfg"))
        assertNull(owner("/storage/00000000-0000-0000-0000-000000000001/Roms/Gc/game.rvz"))
    }

    @Test fun azaharRfPicksItsOwnDriver() {
        val rows = listOf(
            com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("", "x:id/radio_button", false),
            com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("System GPU driver", "x:id/title", null),
            com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("", "x:id/radio_button", false),
            com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("Turnip for Azahar v15", "x:id/title", null),
            com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("", "x:id/radio_button", true),
            com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row("GammaOS Turnip adreno-610 5b37366d83", "x:id/title", null))
        val want = com.example.sdcardautoloadforandroidsetup.data.DriverRules.BUNDLED
        val cards = com.example.sdcardautoloadforandroidsetup.data.DriverRules.cards(rows)
        assertEquals(listOf("Turnip for Azahar v15"), cards.map { it.second }.filter { want.containsMatchIn(it) })
    }

    @Test fun dualStackListOnlyAdds() {
        assertEquals("io.github.rfandango.azahar", GammaOs.withPackage("", "io.github.rfandango.azahar"))
        assertEquals("io.github.rfandango.azahar,me.magnum.melonds", GammaOs.withPackage("io.github.rfandango.azahar", "me.magnum.melonds"))
        // Already there: unchanged.
        assertEquals("a.b,c.d", GammaOs.withPackage("a.b,c.d", "c.d"))
        // The RG DS's 89-character list has no room for another app (Android keeps 91 at most).
        val rgds = "org.mupen64plusae.v3.fzurita,com.retroarch.aarch64,com.flycast.emulator,org.ppsspp.ppsspp"
        assertNull(GammaOs.withPackage(rgds, "io.github.rfandango.azahar"))
    }

    @Test fun dualStackLayoutMatchesTheRgDs() {
        // RG DS: two 640x480 screens. The values the owner confirmed on the device (30 Nov).
        val l = GammaOs.dualStackPortraitLayout(640, 480, 640, 480)
        assertEquals(mapOf("portrait_layout_option" to 1,
            "custom_portrait_top_x" to 0, "custom_portrait_top_y" to 48, "custom_portrait_top_width" to 640, "custom_portrait_top_height" to 384,
            "custom_portrait_bottom_x" to 0, "custom_portrait_bottom_y" to 480, "custom_portrait_bottom_width" to 640, "custom_portrait_bottom_height" to 480), l)
    }

    @Test fun offGammaOsNothingIsProtected() {
        // Unit tests run on the JVM: no ro.gammaos.* properties, so the fork behaves exactly like RGF Setup 1.0.0.
        assertFalse(GammaOs.isGammaOs)
        assertFalse(GammaOs.isProtected(null, "com.retroarch.aarch64"))
        assertNull(GammaOs.protectedOwner("/storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg"))
        assertNull(GammaOs.deviceName())
        assertFalse(GammaOs.openAdb)
    }
}
