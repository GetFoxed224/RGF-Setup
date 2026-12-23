package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.DeviceInfo
import com.example.sdcardautoloadforandroidsetup.data.GraphicsApi
import com.example.sdcardautoloadforandroidsetup.data.RendererRules
import com.example.sdcardautoloadforandroidsetup.data.RetroArchSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76x7 (owner rule, 7 Dec 2026): Vulkan on Snapdragon 865 and stronger, OpenGL on every other chip, in every emulator. */
class Test76x7Test {
    private val src = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private fun v(vararg codes: String) = DeviceInfo.vulkanStandard(codes.toList())

    @Test fun chipRule_sd865AndUpVulkan() {
        assertTrue(v("CQ8725S", "CQ8725S", "sun", "sun"))   // Odin 3 Portal (no row for CQ8725S; "sun" decides)
        assertTrue(v("SM8750"))                              // 8 Elite
        assertTrue(v("QCS8550", "kalama"))                   // Odin 2 Portal / RP6
        assertTrue(v("kalama"))
        assertTrue(v("SM8650", "pineapple"))                 // 8 Gen 3
        assertTrue(v("pineapple"))                           // Retroid Pocket G2 (G2 Gen 2)
        assertTrue(v("SM8475")); assertTrue(v("lahaina")); assertTrue(v("SG8175P")); assertTrue(v("SG8275"))
        assertTrue(v("SM8250", "kona")); assertTrue(v("kona")) // RP5 / RP Mini / Flip 2
    }

    @Test fun keysInUserFolderInsideRomsAreFound() {
        val root = kotlin.io.path.createTempDirectory("fw").toFile()
        try {
            val pkg = File(root, "ROMs/Secret console/Firmware package").apply { mkdirs() }
            File(pkg, "prod.keys").writeText("master_key_00 = 00000000000000000000000000000000\n")
            File(pkg, "title.keys").writeText("x")
            File(root, "ROMs/Roms/psx").mkdirs()
            File(root, "ROMs/Roms/psx/prod.keys").writeText("not looked at: games folder")
            val found = com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder.all(root)
            assertEquals(listOf(File(pkg, "prod.keys").path), found["prod.keys"]?.map { it.path })
            assertEquals(File(pkg, "title.keys").path, found["title.keys"]?.firstOrNull()?.path)
        } finally { root.deleteRecursively() }
        val u = com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder::userFolderInRoms
        assertTrue(u("Secret console")); assertTrue(u("Firmware package")); assertTrue(u("switch")); assertTrue(u("keys"))
        assertFalse(u("psx")); assertFalse(u("xbox360")); assertFalse(u("sega32x")); assertFalse(u("sc-3000"))
    }

    /** Owner (7 Dec, Odin 3 Portal): games on internal + the system's folder on the card (only systeminfo.txt) = ask. */
    @Test fun folderConflict_isAsked_evenWhenCardFolderHasNoGames() {
        val rf = com.example.sdcardautoloadforandroidsetup.data.RomFolders
        val inside = kotlin.io.path.createTempDirectory("int").toFile()
        val card = kotlin.io.path.createTempDirectory("card").toFile()
        val old = rf.INTERNAL_FOR_TESTS
        try {
            rf.INTERNAL_FOR_TESTS = inside.path
            File(inside, "Roms/Switch/Nup roms").mkdirs()
            File(card, "ROMs/Roms/switch").mkdirs(); File(card, "ROMs/Roms/switch/systeminfo.txt").writeText("x")
            File(card, "ROMs/Roms/psx").mkdirs(); File(card, "ROMs/Roms/psx/a.chd").writeText("x")
            File(inside, "Roms/psx").mkdirs() // empty on internal: the card's games, no question
            val asks = rf.inBoth(card.path, listOf("switch", "psx", "n64"))
            assertEquals(listOf(Triple("switch", 1, 0)), asks)
        } finally { rf.INTERNAL_FOR_TESTS = old; inside.deleteRecursively(); card.deleteRecursively() }
    }

    /** Owner (7 Dec): dual-screen apps get their own section, between Emulators and Front ends. */
    @Test fun dualScreenApps_ownSection_betweenEmulatorsAndFrontEnds() {
        val vm = src.resolve("java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertEquals(listOf("Emulators", "Dual-screen apps", "Front ends"), com.example.sdcardautoloadforandroidsetup.data.AppSections.ORDER.take(3))
        assertTrue(vm.contains("dual = pkg in com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.SECTION_PACKAGES"))
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.SECTION_PACKAGES.containsAll(com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.PACKAGES + "com.pokedaisy.app"))
        assertEquals("Dual-screen apps", com.example.sdcardautoloadforandroidsetup.ui.DUAL_SCREEN_SECTION)
    }

    /** RP Duo 76y8: GBA Duo read "0 games" while its library was still loading 1018 files. */
    @Test fun gbaDuo_zeroWhileLoading_saysStillLoading() {
        val w = com.example.sdcardautoloadforandroidsetup.data.TapScripts::gbaDuoCountWords
        assertEquals(", its library shows 1532 games", w(1532, 1018))
        assertTrue(w(0, 1018).contains("still loading (1018 files"))
        assertTrue(w(null, 1018).contains("still loading"))
        assertEquals(", its library shows 0 games (the gba folder is empty)", w(0, 0))
        assertEquals("", w(null, 0))
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(t.contains("gbaDuoCountWords(games, inFolder)") && t.contains("System.currentTimeMillis() + 90_000"))
    }

    /** Thor 76y10: Cemu Plus "skipped (it already has a games folder)" must not list its by-hand folder steps. */
    @Test fun byHand_setupLineHidden_whenSkippedAsAlreadyDone() {
        val r = com.example.sdcardautoloadforandroidsetup.data.ByHandRules
        fun row(s: com.example.sdcardautoloadforandroidsetup.model.RunStatus, note: String) =
            listOf(com.example.sdcardautoloadforandroidsetup.model.RunResult("Cemu Plus", "info.cemu.cemuplus", "setup", s, note))
        assertFalse(r.shown("setup", "info.cemu.cemuplus", row(com.example.sdcardautoloadforandroidsetup.model.RunStatus.SKIPPED, "it already has a games folder"), false, true, false))
        assertTrue(r.shown("setup", "info.cemu.cemuplus", row(com.example.sdcardautoloadforandroidsetup.model.RunStatus.SKIPPED, "by hand in this version (see To do by hand)"), false, true, false))
        assertTrue(r.shown("setup", "info.cemu.cemuplus", row(com.example.sdcardautoloadforandroidsetup.model.RunStatus.FAILED, "couldn't find wiiu"), false, true, false))
        // Rebuilt default (owner 7 Dec): the games-in-two-places question starts on the SD card, never "more games wins".
        val vm = src.resolve("java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertFalse(vm.contains("saved[a.system] ?: (a.internal > a.card)"))
    }

    /** Odin 76y10: Eden kept internal Roms/Switch after "SD card" was chosen; it now adds the chosen folder when it has no access. */
    @Test fun eden_addsChosenSwitchFolder_whenNoAccess() {
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val eden = t.substring(t.indexOf("val EDEN_SETUP"), t.indexOf("(if (pad.name.isBlank()) listOf(", t.indexOf("val EDEN_SETUP")))
        assertTrue(eden.contains("Step.IfNoGrant(\"switch\""))
        assertTrue(eden.contains("its other folders were kept"))
    }

    @Test fun chipRule_belowSd865OpenGl() {
        assertTrue(v("CQ7790S", "pineapple"))                // Retroid Pocket Duo (owner, 7 Dec)
        assertTrue(v("SM6115", "bengal"))                    // Snapdragon 662 (owner, 7 Dec)
        assertFalse(v("SM8150")); assertFalse(v("sdm845")); assertFalse(v("SM7475")); assertFalse(v("SG4250P", "parrot"))
        assertFalse(v("MT6897")); assertFalse(v("MT6989"))   // Dimensity (not Snapdragon)
        assertFalse(v("ums9620")); assertFalse(v("rk3566")); assertFalse(v("sun50iw10")) // Unisoc, Rockchip, Allwinner
        assertFalse(v("MT6855", "sunflower"))
        assertFalse(v("bengal")); assertFalse(v("SM6225")); assertFalse(v("SM4250", "bengal")) // 460 / 680: other 6xx
        assertFalse(v("whatever")); assertFalse(v())         // unknown chip: OpenGL
    }

    @Test fun ppsspp_bothWays_keepsOthers() {
        val gl = "[Graphics]\nGraphicsBackend = 0 (OPENGL)\n"
        val vk = "[Graphics]\nGraphicsBackend = 3 (VULKAN)\n"
        assertEquals("[Graphics]\nGraphicsBackend = 3 (VULKAN)\n", GraphicsApi.ppsspp(gl, true))
        assertEquals("[Graphics]\nGraphicsBackend = 0 (OPENGL)\n", GraphicsApi.ppsspp(vk, false))
        assertNull(GraphicsApi.ppsspp(vk, true)); assertNull(GraphicsApi.ppsspp(gl, false))
        assertNull(GraphicsApi.ppsspp("[Graphics]\nGraphicsBackend = 2 (D3D11)\n", true))
        assertNull(GraphicsApi.ppsspp("[General]\nx = 1\n", true)) // never opened
        assertTrue(GraphicsApi.ppsspp("[Graphics]\nx = 1\n", false)!!.contains("GraphicsBackend = 0 (OPENGL)"))
    }

    @Test fun dolphin_bothWays_keepsOthers() {
        assertEquals("[Core]\nGFXBackend = Vulkan", GraphicsApi.dolphin("[Core]\nGFXBackend = OGL", true))
        assertEquals("[Core]\nGFXBackend = OGL", GraphicsApi.dolphin("[Core]\nGFXBackend = Vulkan", false))
        assertNull(GraphicsApi.dolphin("[Core]\nGFXBackend = Null", false))
        assertTrue(GraphicsApi.dolphin("[Core]\nx = 1", true)!!.contains("GFXBackend = Vulkan"))
        assertTrue(GraphicsApi.dolphin("[Core]\nx = 1", false)!!.contains("GFXBackend = OGL"))
    }

    @Test fun azahar_emptyIsVulkan() {
        assertNull(GraphicsApi.azahar("[Renderer]\ngraphics_api = \n", true))
        assertTrue(GraphicsApi.azahar("[Renderer]\ngraphics_api = \n", false)!!.contains("graphics_api = 1"))
        assertTrue(GraphicsApi.azahar("[Renderer]\ngraphics_api = 1\n", true)!!.contains("graphics_api = 2"))
        assertNull(GraphicsApi.azahar("[Renderer]\ngraphics_api = 0\n", true)) // Software kept
    }

    @Test fun flycast_keepsSorting() {
        assertEquals("4", GraphicsApi.flycastRend("0", true)); assertEquals("0", GraphicsApi.flycastRend("4", false))
        assertEquals("5", GraphicsApi.flycastRend("3", true)); assertEquals("3", GraphicsApi.flycastRend("5", false))
        assertEquals("0", GraphicsApi.flycastRend(null, false)); assertNull(GraphicsApi.flycastRend("7", true))
    }

    @Test fun duckAndNether_openGlBelow865_turnipAlwaysVulkan() {
        assertEquals("Hardware (OpenGL)", RendererRules.target("com.github.stenzek.duckstation", false))
        assertEquals("OpenGL", RendererRules.target("xyz.aethersx2.android", false))
        assertEquals("Vulkan", RendererRules.target("xyz.aethersx2.tturnip", false))
        assertEquals("Vulkan", RendererRules.target("xyz.aethersx2.cturnip", false))
        assertEquals("Hardware (Vulkan)", RendererRules.target("com.github.stenzek.duckstation", true))
    }

    @Test fun retroArch_slangPackAndPresetsOnVulkan() {
        val ra = RetroArchSetup.Companion
        assertEquals("crt/zfast-crt-geo.slangp", ra.slangName("crt/zfast_crt_geo.glslp"))
        assertEquals("handheld/lcd-grid-v2.slangp", ra.slangName("handheld/lcd-grid-v2.glslp"))
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/RetroArchSetup.kt").readText()
        assertTrue(t.contains("PACKS.map { if (it.first == \"shaders_glsl\") SLANG_PACK else it }"))
        assertTrue(t.contains("settings[\"video_driver\"] = \"gl\""))
        val vm = src.resolve("java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("attempt(\"Set Up\", \"\", \"graphics\") { setGraphicsApi(sdRoot) }"))
        assertFalse(vm.contains("Triple(\"Core\", \"GFXBackend\", \"Vulkan\")"))
    }

    @Test fun digiBit_alwaysListed_asFrontEnd() {
        val own = com.example.sdcardautoloadforandroidsetup.data.OwnApps
        assertTrue(own.DIGIBITPLAY in own.ALWAYS_LISTED)
        assertEquals("DigiBit Play", own.OWN_APK_APPS.toMap()[own.DIGIBITPLAY])
        val vm = src.resolve("java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("a.id == own.DIGIBITPLAY ||")) // 76y61: AppSections
        assertTrue(vm.contains("pkg in com.example.sdcardautoloadforandroidsetup.data.OwnApps.ALWAYS_LISTED"))
    }

    @Test fun slot_controllerLine_onPhonesOnly() {
        val r = com.example.sdcardautoloadforandroidsetup.data.ByHandRules
        assertTrue(r.shown("noowncontrols", "fyi.slot.konkr", emptyList(), false, false, false, ownControls = false))
        assertFalse(r.shown("noowncontrols", "fyi.slot.konkr", emptyList(), false, false, false, ownControls = true))
        assertTrue(src.resolve("assets/manifest.json").readText().contains("slot. has no on-screen buttons"))
    }

    @Test fun yaba_scriptRuns_andAddsSaturnFolder() {
        val m = src.resolve("assets/manifest.json").readText()
        val yaba = m.substring(m.indexOf("\"id\": \"yabasanshiro2pro\""), m.indexOf("\"id\": \"redream\""))
        assertFalse(yaba.contains("\"byHand\": true"))
        assertTrue(yaba.contains("\"byHandIfFails\": true"))
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(t.contains("Step.PickRomFolder(\"saturn\")"))
        assertTrue(t.contains("Step.Do { yabaFolderSaved(pkg, pad.cardRoot) }")) // 76y69 (owner): the saved folder is the proof, its list is not waited for
        assertTrue(t.contains("Step.Do { pressFolderAllow(\"YabaSanshiro\") }"))
    }

    @Test fun yaba_gameList_provenByCountOrTitle() {
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val files = listOf("Alien Trilogy (USA).cue", "Alien Trilogy (USA).bin", ".nomedia", "Die Hard Trilogy (USA) [!].chd")
        assertEquals("Games: 20", r.yabaGameSeen(listOf("Yaba", "Games: 20"), files))
        assertEquals("\"ALIEN TRILOGY\"", r.yabaGameSeen(listOf("Yaba Sanshiro Z Pro 3.1.3-PRO", "ALIEN TRILOGY", "Play"), files))
        assertEquals("\"Die Hard Trilogy\"", r.yabaGameSeen(listOf("Die Hard Trilogy"), files))
        assertNull(r.yabaGameSeen(listOf("Games: 0", "Add Folder", "games", "Scan All"), files))
        assertNull(r.yabaGameSeen(listOf("Play", "Delete"), emptyList()))
    }
}
