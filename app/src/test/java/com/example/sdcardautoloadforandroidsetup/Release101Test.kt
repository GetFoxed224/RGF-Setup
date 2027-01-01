package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.SecurityRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 1.0.1 security fixes (SECURITY_FIX_PLAN_1.0.1.md): H1 install identity, H2 card manifest + paths, M1 restore paths. */
class Release101Test {
    private val s = SecurityRules

    @Test fun safeRel_normalPaths() {
        assertTrue(s.safeRel("Android/data/org.ppsspp.ppsspp/files/PSP/SYSTEM/ppsspp.ini"))
        assertTrue(s.safeRel("prod.keys"))
    }
    @Test fun safeRel_rejectsEscapes() {
        assertFalse(s.safeRel("../../data/data/com.retrogodfox.rgfsetup/no_backup/adb/key.pk8"))
        assertFalse(s.safeRel("Android/../../x"))
        assertFalse(s.safeRel("/sdcard/Download/x"))
        assertFalse(s.safeRel("C:/x"))
        assertFalse(s.safeRel(""))
    }

    private val ppsspp = listOf("PSP/SYSTEM/", "Android/data/org.ppsspp.ppsspp/files")
    @Test fun restore_onlyOwnPaths() {
        assertTrue(s.restoreAllowed("PSP/SYSTEM/ppsspp.ini", ppsspp))
        assertTrue(s.restoreAllowed("Android/data/org.ppsspp.ppsspp/files/a/b.cfg", ppsspp))
        assertFalse(s.restoreAllowed("Android/data/dev.eden.eden_emulator/files/gpu_drivers/evil.zip", ppsspp))
        assertFalse(s.restoreAllowed("PSP/SYSTEMX/ppsspp.ini", ppsspp)) // a prefix of a name isn't the folder
        assertFalse(s.restoreAllowed("PSP/SYSTEM/../../Download/x", ppsspp))
    }

    @Test fun install_identity() {
        assertTrue(s.installMatches("org.ppsspp.ppsspp", "org.ppsspp.ppsspp"))
        assertFalse(s.installMatches("org.ppsspp.ppsspp", "com.evil.app"))
        assertTrue(s.installMatches(null, "anything.from.a.pasted.link"))
        assertTrue(s.installMatches("org.ppsspp.ppsspp", null)) // unreadable file: as before
    }

    @Test fun cardManifestOnlyInDeveloperBuilds() {
        val m = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/AppManifest.kt").readText()
        assertTrue(m.contains("BuildConfig.TEST_HOOKS && onCard != null && onCard.isFile"))
        val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("SecurityRules.installMatches(wanted, info?.packageName)"))
        val cd = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/ConfigDeployer.kt").readText()
        assertTrue(cd.contains("SecurityRules.restoreAllowed(rel, app.configs)"))
    }
}

/** 1.0.1 (Fable review 1 Dec): a card's app list can't change a built-in app's address in a release; wizard runs say Full setup. */
class Release101ListTest {
    private val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
    @Test fun builtInEntriesWinInRelease() =
        assertTrue(vm.contains("else bundled + card.filter { c -> bundled.none { it.id == c.id } }"))
    @Test fun wizardRunIsFullSetup() {
        assertTrue(vm.contains("if (prefs.getBoolean(\"run_wizard\", false)) return \"Full setup\""))
        assertTrue(vm.contains("onlyPackages != null && !prefs.getBoolean(\"run_wizard\", false)) \"OF SOME APPS\""))
    }
    @Test fun portalAndPulseNeverTicked() {
        val p = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/PickerRules.kt").readText()
        assertTrue(p.contains("\"games.portallauncher.app\", \"com.kei.pulse\""))
    }
}

/** 1.0.1 (owner, 1 Dec): the once-a-day "new version" check. */
class Release101UpdateTest {
    private val u = com.example.sdcardautoloadforandroidsetup.data.UpdateCheck
    @Test fun newerVersions() {
        assertTrue(u.newer("1.0.1", "v1.0.2")); assertTrue(u.newer("1.0.1", "1.1")); assertTrue(u.newer("1.0.9", "1.0.10"))
        assertFalse(u.newer("1.0.1", "v1.0.1")); assertFalse(u.newer("1.0.2", "1.0.1")); assertFalse(u.newer("1.0.1", "1.0.1.0"))
    }
    @Test fun testBuildsAndOddTagsNeverShow() {
        assertFalse(u.newer("test 74e", "v9.9.9")); assertFalse(u.newer("1.0.1", "beta")); assertFalse(u.newer("1.0.1", ""))
    }
    @Test fun oncePerDay() {
        assertTrue(u.due(0L, 1_000L))
        assertFalse(u.due(1_000L, 1_000L + u.DAY_MS - 1)); assertTrue(u.due(1_000L, 1_000L + u.DAY_MS))
        assertTrue(u.due(5_000_000L, 1_000L)) // clock set back
    }
    @Test fun publicReleasesRepoOnly() = assertEquals("GetFoxed224/RGF-Setup", u.REPO)
}

/** 1.0.1 (Odin 3 Portal run 2): a short re-check before "no longer in front", and the log names what was in front. */
class Release101FrontTest {
    private val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
    private fun dump(focus: String) = "junk\nWINDOW MANAGER DISPLAY CONTENTS\nDisplay: mDisplayId=0\n  mCurrentFocus=$focus\n  mTopFocusedDisplayId=0\n"

    @Test fun backInFrontWithinTheWait() {
        var n = 0; var slept = 0L
        assertTrue(r.stillFront({ ++n >= 3 }, { slept += it }))
        assertEquals(3, n); assertEquals(1000L, slept)
    }
    @Test fun reallyGoneGivesUpAfterThreeSeconds() {
        var n = 0; var slept = 0L
        assertFalse(r.stillFront({ n++; false }, { slept += it }))
        assertEquals(7, n); assertEquals(3000L, slept)
    }
    @Test fun inFrontStraightAwayDoesNotWait() {
        var slept = 0L
        assertTrue(r.stillFront({ true }, { slept += it })); assertEquals(0L, slept)
    }
    @Test fun namesWhatHasTheFocus() {
        assertEquals("org.ppsspp.ppsspp", r.focusedPkg(dump("Window{ca0c9a4 u0 org.ppsspp.ppsspp/org.ppsspp.ppsspp.PpssppActivity}")))
        assertEquals("com.odin.gameassistant", r.focusedPkg(dump("Window{14ec9da u0 com.odin.gameassistant}")))
        assertEquals("nothing", r.focusedPkg(dump("null")))
        assertEquals("?", r.focusedPkg("no window list"))
    }
    @Test fun odinOverlayIsNotPpsspp() =
        assertFalse(r.frontIs(dump("Window{14ec9da u0 com.odin.gameassistant}"), "org.ppsspp.ppsspp", true))
}

/** 1.0.1 (owner, 1 Dec, Odin 3 Portal run 3): untested app versions get their usual steps; a stop says what to do. */
class Release101UntestedTest {
    private val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
    private val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()

    @Test fun kinds() {
        assertEquals("newer", r.versionKind("3.0", listOf("2.9.7")))
        assertEquals("newer", r.versionKind("2127.1", listOf("2125.0")))
        assertEquals("older", r.versionKind("3.0.294 (beta)-pro", listOf("3.0.332")))
        // 28 Dec: a build named by its commit has no order (Azahar RF 097eb754f was called older).
        assertEquals("untested", r.versionKind("097eb754f-vanilla", listOf("249b6c58e-vanilla", "9399f2793-vanilla")))
        assertEquals("untested", r.versionKind("3.12.5", listOf("3.11", "3.13")))
        assertEquals("untested", r.versionKind("", listOf("1.0")))
    }
    @Test fun screenStepsAreTriedButBlindKeysWait() {
        assertTrue(r.tryUntested(blind = false)); assertTrue(r.tryUntested(blind = true)) // 76y99g (owner, 23 Dec): blind ones are tried too
    }
    @Test fun tryingLineSaysWhat() {
        assertEquals("ARMSX2 3.0 is newer than RGF Setup has tested (2.9.7): trying its usual steps", r.tryingLine("ARMSX2", "3.0", listOf("2.9.7")))
        assertTrue(r.tryingLine("Mupen64Plus FZ Pro", "3.0.294", listOf("3.0.332")).contains("is older than"))
    }
    @Test fun olderSaysUpdateUnlessItCant() {
        assertEquals("Mupen 3.0.294 is older than RGF Setup has tested: update Mupen to its newest version, then run Set Up again",
            r.untestedStopHint("Mupen", "3.0.294", listOf("3.0.332")))
        val fixed = r.untestedStopHint("RetroArch", "1.19", listOf("1.21"), canUpdate = false)
        assertTrue(fixed.contains("comes with this system") && !fixed.contains("update"))
    }
    @Test fun newerSaysByHand() {
        assertEquals("new version of ARMSX2 (3.0), do by hand: finish setting up ARMSX2 by hand", r.untestedStopHint("ARMSX2", "3.0", listOf("2.9.7")))
        assertEquals("finish setting up Cocoon by hand", r.untestedStopHint("Cocoon", "3.12.5", listOf("3.11", "3.13")))
    }

    @Test fun wiredIntoTheRun() {
        val gate = vm.substringAfter("private fun screenGate(pkg: String, name: String, blind: Boolean = false): String? {").substringBefore("\n    }")
        // English stays a hard stop; the version only stops blind scripts.
        assertTrue(gate.indexOf("r.englishSystem(lang)") in 0 until gate.indexOf("r.tryUntested(blind)"))
        assertTrue(gate.contains("untestedHint[pkg] = r.untestedStopHint(name, v, proven)"))
        assertTrue(gate.contains("if (ok) { untestedHint.remove(pkg); return null }"))
        // A stopped script's reason and To do line carry the hint; a stopped front-end link too.
        assertTrue(vm.contains("\"\$err; the app closed by itself (\$crash)\") + untestedSuffix(pkg)"))
        assertTrue(vm.contains("else \"stopped (\$err)\${untestedSuffix(script.packageName)}\""))
        assertTrue(vm.contains("versionLogged.clear(); untestedHint.clear()"))
    }
}

/** 1.0.1 (owner, 1 Dec): the Odin 3 Portal is known, so the wizard doesn't ask about analogue sticks. */
class Release101OdinTest {
    private val c = com.example.sdcardautoloadforandroidsetup.data.Controllers
    @Test fun odin3PortalHasSticks() {
        assertEquals(false, c.dpadOnlyByModel("Odin3 Portal"))
        assertFalse(c.shouldAsk(null, "Odin3 Portal"))
        assertEquals(false, c.dpadOnlyByModel("Odin2 Portal"))
    }
}

/** 1.0.1 (Odin 3 Portal, test 74g, 1 Dec 20:48-20:51): the newest versions passed their usual steps and are now tested. */
class Release101NewVersionsTest {
    private val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
    private val apps = org.json.JSONObject(File("src/main/assets/manifest.json").readText()).getJSONArray("apps")
        .let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("package") }
    private fun pv(p: String) = apps.getValue(p).getJSONArray("provenVersions").let { a -> (0 until a.length()).map { a.getString(it) } }
    @Test fun armsx2_3_0() = assertTrue(r.versionProven("3.0", pv("com.armsx2")))
    @Test fun armsx3_1_7_4() = assertTrue(r.versionProven("1.7.4", pv("com.armsx3")))
    @Test fun azahar_2127_1() = assertTrue(r.versionProven("2127.1-vanilla", pv("org.azahar_emu.azahar")))
    @Test fun olderOnesStay() = assertTrue(r.versionProven("2.9.7", pv("com.armsx2")) && r.versionProven("1.7.3", pv("com.armsx3")))
}

/** 1.0.1 (owner, 1 Dec: "ARMSX2 should just work"): ARMSX2 3.0 signs in on its own RetroAchievements page. */
class Release101Armsx2SignInTest {
    private val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
    private val taps = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
    private val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
    @Test fun versions() {
        assertTrue(r.armsx2SignsInInApp("3.0")); assertTrue(r.armsx2SignsInInApp("3.1.2"))
        assertFalse(r.armsx2SignsInInApp("2.9.7")); assertFalse(r.armsx2SignsInInApp(""))
    }
    @Test fun scriptFindsTheBoxesByTheirWords() {
        val s = taps.substringAfter("fun armsx2Ra(").substringBefore("\n    }")
        assertTrue(s.contains("sensitive = true"))
        assertTrue(s.contains("Step.FillRaLogin(\"label:^Username\", \"label:^Password\")"))
        assertTrue(s.contains("Step.Press(\"^Sign in\$\"") && s.contains("Step.Press(\"Open navigation\""))
        assertTrue(s.contains("WaitGone(\"Sign in to RetroAchievements\", 120_000, why = \"the RetroAchievements sign-in didn't go through\")"))
        assertTrue(taps.contains("MELONDS_RA, WATERMELONDS_RA, ARMSX2_RA, ARMSX2_NIGHTLY_RA"))
    }
    @Test fun fileRouteOnlyForOlderVersions() {
        assertTrue(vm.contains("val armsx2There = !armsx2InApp && (armsx2.isFile || isThere(armsx2))"))
        assertTrue(vm.contains("if (!armsx2InApp && !armsx2There &&"))
    }
}

/** 1.0.1 (Odin 3 Portal, 1 Dec 22:17: ARMSX2 3.0 signed in, read back on its page): the keyboard is closed before Sign in. */
class Release101Armsx2KeyboardTest {
    private val s = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        .substringAfter("fun armsx2Ra(").substringBefore("\n    }")
    @Test fun keyboardClosedThenSignIn() =
        assertTrue(s.indexOf("Step.Do { TapHelper.hideKeyboard(true); null }") in 0 until s.indexOf("Step.Press(\"^Sign in\$\", scroll = true)"))
    @Test fun signedInPageIsKnown() = assertTrue(s.contains("Library progress|Web API key"))
}

/** 1.0.1 (owner, 1 Dec): PICO-8 is set up from the user's own Raspberry Pi zip; Azahar RF gets Azahar's setup without Turnip. */
class Release101Pico8AzaharRfTest {
    private val ff = com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
    private val taps = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
    private val apps = org.json.JSONObject(File("src/main/assets/manifest.json").readText()).getJSONArray("apps")
        .let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("package") }
    private val pack = org.json.JSONObject(File("src/main/assets/golden-card-obtainium.json").readText()).getJSONArray("apps")
        .let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("id") } }

    @Test fun pico8ZipIsFoundInItsFolder() {
        val d = java.nio.file.Files.createTempDirectory("p8").toFile()
        val z = File(d, "bios/pico-8/pico-8_0.2.7a6_raspi.zip").apply { parentFile.mkdirs(); writeText("x") }
        File(d, "bios/pico-8/pico8.dat").writeText("x"); File(d, "bios/pico-8/readme.zip").writeText("x")
        ff.internalRoots = emptyList()
        assertEquals(z.absolutePath, ff.scan(d)[ff.PICO8_ZIP]?.absolutePath)
        assertEquals(null, ff.problem(ff.PICO8_ZIP, z, d))
        assertTrue(ff.PICO8_ZIP in ff.PICKED_ON_CARD && ff.NEEDS["io.wip.pico8"] == listOf(ff.PICO8_ZIP))
    }
    @Test fun pico8IsSetUpNotByHand() {
        val p = apps.getValue("io.wip.pico8")
        assertFalse(p.optBoolean("installOnly")); assertFalse(p.optBoolean("byHand")); assertTrue(p.optBoolean("grantAllFiles"))
        assertTrue(taps.contains("listOf(PICO8_SETUP, VITA3K_FIRMWARE,"))
        val s = taps.substringAfter("val PICO8_SETUP = Script(").substringBefore("\n    }")
        assertTrue(s.contains("Step.PickFile(FirmwareFinder.PICO8_ZIP)") && s.contains("Documents/pico8") && taps.contains("private fun pico8Ready()") && s.contains("pico8Ready()"))
    }
    @Test fun azaharRfListedAndSetUpLikeAzahar() {
        assertTrue("io.github.rfandango.azahar" in apps && "io.github.rfandango.azahar" in pack)
        assertTrue(taps.contains("AZAHAR_CONTROLS, AZAHAR_RF_CONTROLS"))
        // main: its own bundled Turnip, no Turnip step. GammaOS fork: AZAHAR_RF_TURNIP keeps its own driver selected and adds
        // GammaOS Turnip beside it, so the fork keeps that script.
        assertTrue(taps.contains("AZAHAR_RF_TURNIP"))
        assertEquals("3DS", com.example.sdcardautoloadforandroidsetup.data.AppSystems.plays("io.github.rfandango.azahar"))
    }
}

/** 1.0.1 (Odin, 1 Dec 22:43): PICO-8's setup is read back from its own data folder; Azahar RF 249b6c58e is tested. */
class Release101Pico8CheckTest {
    private val pc = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/PostChecks.kt").readText()
    @Test fun pico8ReadBack() = assertTrue(pc.contains("\"io.wip.pico8\" -> if (java.io.File(RomFolders.INTERNAL, \"Documents/pico8/data/log.txt\").isFile)"))
    @Test fun azaharRfTested() {
        val a = org.json.JSONObject(File("src/main/assets/manifest.json").readText()).getJSONArray("apps")
        val rf = (0 until a.length()).map { a.getJSONObject(it) }.first { it.getString("package") == "io.github.rfandango.azahar" }
        assertEquals("249b6c58e-vanilla", rf.getJSONArray("provenVersions").getString(0))
    }
}
