package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch
import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Fingerprint
import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Gpu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HandheldMatchTest {
    private fun fpOf(p: HandheldMatch.Profile) = Fingerprint(
        model = p.modelKey, sdk = p.sdk, gpu = p.gpu, tier = p.tier,
        shortSidePx = when (p.screen) { HandheldMatch.Screen.SMALL -> 480; HandheldMatch.Screen.MID -> 720; else -> 1080 },
        dpadOnly = p.dpadOnly, hasCard = p.card)

    @Test fun everyKnownHandheldMatchesItself() {
        for (p in HandheldMatch.PROFILES) {
            val m = HandheldMatch.nearest(fpOf(p))
            assertEquals(p.id, m.profile.id)
            assertTrue(p.id, m.exact)
            assertNull(HandheldMatch.plainLine(fpOf(p), m))
        }
    }

    @Test fun everyKnownHandheldAlsoMatchesItselfWithoutItsNameOnlyByFacts() {
        // Handhelds whose facts are unique among the profiles find themselves even with an unlisted model name.
        for (id in listOf("rp3plus", "rg405v", "rg557", "classic", "rotate", "duo", "odin3portal")) {
            val p = HandheldMatch.PROFILES.first { it.id == id }
            val m = HandheldMatch.nearest(fpOf(p).copy(model = "Some Unlisted Model"))
            assertFalse(m.exact)
            assertEquals(id, m.profile.id)
        }
    }

    @Test fun anAndroid13Adreno740PhoneLooksLikeThorOrOdinClass() {
        val fp = Fingerprint("PhoneX 5G", 33, Gpu.ADRENO, 4, 1080, dpadOnly = false, hasCard = false)
        val m = HandheldMatch.nearest(fp)
        assertFalse(m.exact)
        assertTrue(m.profile.id, m.profile.id in setOf("thor", "odin2portal", "rp6", "nova"))
        val line = HandheldMatch.plainLine(fp, m)!!
        assertTrue(line.startsWith("RGF Setup doesn't know this handheld yet. It looks closest to "))
        assertTrue(line.contains("Android 13, Adreno")); assertTrue(line.contains("set it up the same way")); assertTrue(line.contains("To do"))
    }

    @Test fun anAndroid12T618LooksLikeTheRp3PlusOrRg405vClass() {
        val small = HandheldMatch.nearest(Fingerprint("NewBox 405", 31, Gpu.MALI, 2, 480, dpadOnly = false, hasCard = true))
        assertEquals("rg405v", small.profile.id)
        val mid = HandheldMatch.nearest(Fingerprint("NewBox 720", 31, Gpu.MALI, 2, 720))
        assertTrue(mid.profile.id, mid.profile.id in setOf("rp3plus", "rg405v", "rotate", "pocketblock"))
        assertEquals(Gpu.MALI, mid.profile.gpu)
    }

    @Test fun anAndroid14MaliGetsMaliRulesAndNoTurnip() {
        val fp = Fingerprint("Mystery Mali", 34, Gpu.MALI, 3, 1080)
        val m = HandheldMatch.nearest(fp)
        assertEquals(Gpu.MALI, m.profile.gpu)
        val plan = HandheldMatch.plan(fp, m)
        assertFalse(plan.turnip); assertTrue(plan.freshReads); assertFalse(plan.fingerTapsOnOldAndroid)
    }

    @Test fun theNearestProfileOnlyFillsFactsThatWereNotRead() {
        val fp = Fingerprint("Mystery D-pad", 31, Gpu.MALI, 2, 720, dpadOnly = null)
        val m = HandheldMatch.nearest(fp)
        assertEquals(m.profile.dpadOnly, HandheldMatch.plan(fp, m).dpadOnly)
        val read = fp.copy(dpadOnly = !m.profile.dpadOnly)
        assertEquals(!m.profile.dpadOnly, HandheldMatch.plan(read, HandheldMatch.nearest(read)).dpadOnly)
    }

    @Test fun turnipIsAdrenoOnlyAndOldAndroidGetsFingerTaps() {
        val adreno = Fingerprint("Unknown A11", 30, Gpu.ADRENO, 3, 1080)
        val p = HandheldMatch.plan(adreno, HandheldMatch.nearest(adreno))
        assertTrue(p.turnip); assertTrue(p.fingerTapsOnOldAndroid); assertFalse(p.freshReads)
        val pvr = Fingerprint("Unknown PVR", 33, Gpu.POWERVR, 2, 1080)
        assertFalse(HandheldMatch.plan(pvr, HandheldMatch.nearest(pvr)).turnip)
    }

    @Test fun noVendorStepsAndNoSpeakerEqOnAnUnknownHandheld() {
        val fp = Fingerprint("Unknown Retroid-like", 33, Gpu.ADRENO, 3, 1080)
        val plan = HandheldMatch.plan(fp, HandheldMatch.nearest(fp))
        assertFalse(plan.vendorSteps); assertFalse(plan.speakerEq)
        // The known Retroid Pocket 5 and Flip 2 are the only ones offered JamesDSP; a known Odin is exact but gets none.
        assertTrue(HandheldMatch.plan(fpOf(HandheldMatch.PROFILES.first { it.id == "flip2" }).copy(model = "Retroid Pocket Flip2"), HandheldMatch.nearest(fpOf(HandheldMatch.PROFILES.first { it.id == "flip2" }).copy(model = "Retroid Pocket Flip2"))).vendorSteps)
        assertFalse(HandheldMatch.plan(fpOf(HandheldMatch.PROFILES.first { it.id == "thor" }), HandheldMatch.nearest(fpOf(HandheldMatch.PROFILES.first { it.id == "thor" }))).speakerEq)
    }

    @Test fun gpuAndScreenClassesAreRead() {
        assertEquals(Gpu.ADRENO, HandheldMatch.gpuFamily("Adreno (TM) 740", false))
        assertEquals(Gpu.MALI, HandheldMatch.gpuFamily("Mali-G52", false))
        assertEquals(Gpu.POWERVR, HandheldMatch.gpuFamily("PowerVR Rogue", false))
        assertEquals(Gpu.ADRENO, HandheldMatch.gpuFamily("", true))
        assertEquals(Gpu.OTHER, HandheldMatch.gpuFamily("", false))
        assertEquals(HandheldMatch.Screen.SMALL, HandheldMatch.screenClass(480))
        assertEquals(HandheldMatch.Screen.MID, HandheldMatch.screenClass(720))
        assertEquals(HandheldMatch.Screen.FULL, HandheldMatch.screenClass(1080))
    }

    @Test fun theReadyPageAndTheLogCarryTheSentence() {
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup")
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        assertTrue(vm.contains(".plainLine(fp, m)"))
        assertTrue(vm.contains("handheldGuess"))
        assertTrue(src.resolve("ui/WizardScreen.kt").readText().contains("state.handheldGuess"))
        assertNotNull(HandheldMatch.PROFILES.firstOrNull { it.id == "rg405v" })
    }

    @Test fun aKnownModelIsNeverActedOnSoItBehavesAsBefore() {
        for (p in HandheldMatch.PROFILES) {
            val fp = fpOf(p); val m = HandheldMatch.nearest(fp)
            assertFalse(p.id, HandheldMatch.actOnGuess(m))
            // The sticks answer is the model table's (or the user's), never the guess, for every model the table lists.
            for (model in com.example.sdcardautoloadforandroidsetup.data.Controllers.MODELS.keys) {
                val table = com.example.sdcardautoloadforandroidsetup.data.Controllers.MODELS[model]!!
                assertEquals(model, table, com.example.sdcardautoloadforandroidsetup.data.Controllers.dpadOnly(null, model, false, false, !table))
            }
        }
    }

    @Test fun anUnknownModelUsesTheGuessOnlyWhereNothingElseAnswers() {
        val c = com.example.sdcardautoloadforandroidsetup.data.Controllers
        assertEquals(true, c.dpadOnly(null, "Mystery X", false, false, true))
        assertEquals(false, c.dpadOnly(null, "Mystery X", true, true, false))      // the guess comes before the old switch and the axes
        assertEquals(false, c.dpadOnly(true, "Mystery X", false, false, true))     // the user's answer (has sticks) always wins
        assertEquals(true, c.dpadOnly(null, "Mystery X", true, false, null))       // no guess: as before
    }

    @Test fun theUnknownHookMakesAKnownModelLookUnknownAndBackAgain() {
        val c = com.example.sdcardautoloadforandroidsetup.data.Controllers
        try {
            c.pretendUnknown = false; assertEquals(false, c.dpadOnlyByModel("RG405V"))
            c.pretendUnknown = true; assertNull(c.dpadOnlyByModel("RG405V"))
        } finally { c.pretendUnknown = false }
        val fp = fpOf(HandheldMatch.PROFILES.first { it.id == "rg405v" }).copy(model = "")
        val m = HandheldMatch.nearest(fp)
        assertTrue(HandheldMatch.actOnGuess(m))
        assertEquals("rg405v", m.profile.id)           // the facts alone find the same profile
    }

    @Test fun theLogCarriesTheFingerprintAndEachChoice() {
        val fp = Fingerprint("", 31, Gpu.MALI, 2, 480, dpadOnly = null, builtInPad = true, access = "none", touch = true)
        val m = HandheldMatch.nearest(fp); val plan = HandheldMatch.plan(fp, m)
        assertTrue(HandheldMatch.fingerprintLine(fp).contains("Android 12 (sdk 31)"))
        val lines = HandheldMatch.decisionLines(fp, m, plan)
        assertTrue(lines.any { it.contains("closest known handheld") }); assertTrue(lines.any { it.contains("Turnip") })
        assertTrue(lines.any { it.contains("D-pad only") || it.contains("analogue sticks") }); assertTrue(lines.any { it.contains("vendor-specific steps off") })
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup")
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("action.startsWith(\"unknown:\")"))
        assertTrue(vm.contains("guessPlan?.turnip ?: isAdrenoHeuristic"))
        assertTrue(vm.contains("noAxes, guessPlan?.dpadOnly)"))
        assertTrue(vm.contains("com.example.sdcardautoloadforandroidsetup.data.GlRenderer.read()"))
        assertTrue(vm.contains("PServer.available()") && vm.contains("FEATURE_TOUCHSCREEN"))
    }
}
