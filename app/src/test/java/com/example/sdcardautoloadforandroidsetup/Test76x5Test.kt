package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.DigiBitCfg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76x5 (owner, 7 Dec 2026): DigiBit Play plays more systems, gets pictures without ES-DE, and says what its free version shows. */
class Test76x5Test {
    private val src = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private fun players(id: String) = DigiBitCfg.SYSTEMS.first { it.id == id }.players

    @Test fun gopher64PlaysN64_afterMupen() {
        val p = players("n64").map { it.pkg }
        assertTrue(p.indexOf("io.github.gopher64.gopher64") in 1 until p.indexOf(DigiBitCfg.RETROARCH))
        assertEquals("{\"mode\": \"view\", \"name\": \"Gopher64\", \"package\": \"io.github.gopher64.gopher64\"}",
            players("n64").first { it.pkg == "io.github.gopher64.gopher64" }.json())
    }

    @Test fun armsx2PlaysPs2_namedMainScreen_afterAether() {
        val p = players("ps2")
        assertEquals("xyz.aethersx2.android", p.first().pkg)
        assertEquals("{\"activity\": \"com.armsx2.Main\", \"mode\": \"view\", \"name\": \"ARMSX2\", \"package\": \"com.armsx2\"}", p.last().json())
    }

    @Test fun manifest_freeVersionAndRetroArchLines() {
        val m = src.resolve("assets/manifest.json").readText()
        assertTrue(m.contains("Free version: DigiBit shows Nintendo 64"))
        assertTrue(m.contains("play through RetroArch"))
    }

    @Test fun retroArchVulkanOnSd865AndUp() {
        val r = com.example.sdcardautoloadforandroidsetup.data.Build76xRules
        assertTrue(r.retroArchNeedsVulkan(listOf("CQ8725S", "sun", "qcom")))   // Odin 3 Portal
        assertTrue(r.retroArchNeedsVulkan(listOf("SM8750")))
        assertTrue(r.retroArchNeedsVulkan(listOf("CQ7790S", "pineapple")))      // Retroid Pocket Duo (owner, 7 Dec: Vulkan)
        assertTrue(r.retroArchNeedsVulkan(listOf("SM8650", "pineapple")))       // 76x7: 8 Gen 3 is above the 865, so Vulkan
        assertTrue(!r.retroArchNeedsVulkan(listOf("MT6855", "sunflower")))      // "sun" only as the whole name
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/RetroArchSetup.kt").readText()
        assertTrue(t.contains("(driver == \"\" || driver == \"gl\")"))
    }

    @Test fun artworkPage_connectsDigiBit_andSetUpFallsBackToOwnFolder() {
        val vm = src.resolve("java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(vm.contains("TapScripts.digibitArtFrom("))
        assertTrue(t.contains("val artRoot = plan.esde ?: digibitOwnArtRoot(cardRoot)"))
    }
}
