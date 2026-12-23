package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import com.example.sdcardautoloadforandroidsetup.data.SpeakerEq
import com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.Effect
import com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.Handheld
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Test 74q: the JamesDSP speaker EQ opt-in (Retroid Pocket 5 and Retroid Pocket Flip 2 only). Every fixture in
 * src/test/resources/speakereq is the Flip 2's own (firmware RPFlip2_HV1.0.0.311, Jdsp4rp5 0.3, JamesDSP 1.6.8, 2 Dec 2026),
 * copied from GoldenCardBuild/maps/james.dsp/crawl-flip2 and maps/it.kokoko3k.jdsp4rp5/crawl-0.3-flip2.
 */
class Test74qTest {
    private fun res(name: String): File = File(javaClass.classLoader!!.getResource("speakereq/$name")!!.toURI())
    private fun text(name: String): String = res(name).readText()
    private fun src(name: String): String = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$name"),
        File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$name")).first { it.isFile }.readText()
    private fun asset(name: String): String = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }.readText()

    /** A `uiautomator dump` as the script's reader would hand it over: JamesDSP's own nodes with text or a description. */
    private fun seen(name: String): List<SpeakerEq.Seen> = Regex("<node ([^>]*?)/?>").findAll(text(name)).mapNotNull { m ->
        val a = Regex("([\\w-]+)=\"([^\"]*)\"").findAll(m.groupValues[1]).associate { it.groupValues[1] to it.groupValues[2] }
        if (a["package"] != SpeakerEq.JAMESDSP) return@mapNotNull null
        val b = Regex("\\[(\\d+),(\\d+)]\\[(\\d+),(\\d+)]").find(a["bounds"].orEmpty()) ?: return@mapNotNull null
        SpeakerEq.Seen(a["text"].orEmpty().ifEmpty { a["content-desc"].orEmpty() }, a["resource-id"].orEmpty(), b.groupValues[2].toInt(), b.groupValues[4].toInt(),
            if (a["checkable"] == "true") a["checked"] == "true" else null)
    }.toList()

    // ---- Which handheld is offered it ----

    @Test fun gate_onlyTheFlip2AndThePocket5() {
        assertEquals(Handheld.FLIP2, SpeakerEq.handheld("Retroid Pocket Flip2")) // Build.MODEL read from the owner's Flip 2
        assertEquals(Handheld.FLIP2, SpeakerEq.handheld("Retroid_Pocket_Flip2")) // the way adb lists it
        assertEquals(Handheld.FLIP2, SpeakerEq.handheld(" retroid pocket flip 2 "))
        assertEquals(Handheld.RP5, SpeakerEq.handheld("Retroid Pocket 5"))       // the Geekbench name; not read from a handheld of ours
        for (other in listOf("Retroid Pocket 6", "Retroid Pocket Mini", "Retroid Pocket Mini V2", "Retroid Pocket Duo", "Retroid Pocket Classic",
            "Retroid Pocket Flip", "Retroid Pocket 5 Plus", "Retroid Pocket 4 Pro", "Retroid Pocket 3 Plus", "Odin3 Portal", "Odin2 Portal", "AYN Thor",
            "RG557", "RG Rotate", "Pocket Block", "GT78-VN", "Retroid Pocket Duo Lite", "", "5")) {
            assertNull(other, SpeakerEq.handheld(other))
            assertFalse(other, SpeakerEq.offered(other))
            assertFalse(other, SpeakerEq.wanted(true, other)) // a switch left on from another handheld's backup does nothing
        }
        assertNull(SpeakerEq.handheld(null))
        assertFalse(SpeakerEq.offered(null))
    }

    @Test fun gate_offUnlessSwitchedOn() {
        assertFalse(SpeakerEq.wanted(false, "Retroid Pocket Flip2"))
        assertFalse(SpeakerEq.wanted(false, "Retroid Pocket 5"))
        assertTrue(SpeakerEq.wanted(true, "Retroid Pocket Flip2"))
        assertTrue(SpeakerEq.wanted(true, "Retroid Pocket 5"))
        // The state and the saved answer both start off; the wizard shows the switch only where it is offered.
        val vm = src("ui/MainViewModel.kt")
        assertTrue(vm.contains("val speakerEq: Boolean = false,"))
        assertTrue(vm.contains("prefs.getBoolean(\"speaker_eq\", false)"))
        assertTrue(vm.contains("SpeakerEq.wanted(s.speakerEq, Build.MODEL)"))
        assertTrue(src("ui/WizardScreen.kt").contains("if (state.speakerEqOffered && state.fromScratch) SwitchRow(stringResource(R.string.ui_better_speaker_sound_jamesdsp)"))
        // 22 Dec 2026 (translations): the words are in strings.xml.
        assertTrue(listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText().contains(">Better speaker sound (JamesDSP)<"))
    }

    @Test fun warning_saysDelayQuieterSpeakersAndReboot() {
        val w = SpeakerEq.WARNING
        for (part in listOf("70 ms", "delay", "quieter", "built-in speakers", "reboot", "start at boot")) assertTrue(part, w.contains(part, ignoreCase = true))
    }

    // ---- The list entry: from GitHub like the other apps, never ticked by the list itself ----

    @Test fun listEntry_isAGitHubReleaseAndNotOnTheGoldenList() {
        val a = AppDownloader().parseApps(SpeakerEq.LIST_ENTRY).single()
        assertEquals(SpeakerEq.PACKAGE, a.id)
        assertEquals("https://github.com/kokoko3k/jdsp4rp5.app", a.url)
        assertEquals("GitHub", a.source)
        assertTrue(a.settings.getString("about").contains("70 ms"))
        assertFalse(a.settings.getBoolean("includePrereleases"))
        // Ticked-by-default apps come from the built-in list: it isn't there.
        assertTrue(AppDownloader().parseApps(asset("golden-card-obtainium.json")).none { it.id == SpeakerEq.PACKAGE })
        // Listed only where offered, and a pack or card entry with its id is dropped everywhere else.
        val vm = src("ui/MainViewModel.kt")
        assertTrue(vm.contains("if (!com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.offered(Build.MODEL)) emptyList()"))
        // 76y: the two-screen apps' filter and list were added to the same line, so it is checked in two parts.
        assertTrue(vm.contains("it.id != com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.PACKAGE "))
        assertTrue(vm.contains(") + speakerEq"))
    }

    @Test fun manifest_hasItsEntry() {
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps")
        val e = (0 until apps.length()).map { apps.getJSONObject(it) }.single { it.getString("package") == SpeakerEq.PACKAGE }
        assertEquals(SpeakerEq.NAME, e.getString("name"))
        assertTrue(e.getBoolean("byHandIfFails")) // a part that can't be done is a by-hand line, never red
        assertEquals("1.0", e.getJSONArray("provenVersions").getString(0)) // Jdsp4rp5 release 0.3 calls itself 1.0
        assertEquals("setup", e.getJSONArray("byHandLines").getJSONObject(0).getString("when"))
        assertTrue(src("data/TapScripts.kt").contains("RAOFFLINEPROXY_SETUP, SPEAKER_EQ_SETUP, DAIJISHO_SETUP"))
    }

    // ---- The equalizer string per handheld ----

    @Test fun eq_isTheReadmeStringOfThatHandheld() {
        assertEquals("GraphicEQ: 347 0; 450 -4.5; 500 -8 ; 600 -4.5; 1015 -17.5; 1500 -13; 2300 -8; 4000 -8.5; 6000 -13.5; 7000 -16.5; 8500 -22.5; 11000 -12; 12000 -4; 16000 0;", Handheld.FLIP2.eq)
        assertEquals("GraphicEQ: 480 0; 600 -5; 700 -16; 1000 -18; 1200 -10; 1670 -10; 2160 -18; 2800 -18; 3800 -28; 5000 -7; 7000 0;", Handheld.RP5.eq)
        assertEquals(14, SpeakerEq.nodes(Handheld.FLIP2.eq).size)
        assertEquals(11, SpeakerEq.nodes(Handheld.RP5.eq).size)
        assertEquals("347" to "0", SpeakerEq.nodes(Handheld.FLIP2.eq).first())
        assertEquals("500" to "-8", SpeakerEq.nodes(Handheld.FLIP2.eq)[2]) // the README's "500 -8 ;"
        assertEquals("3800" to "-28", SpeakerEq.nodes(Handheld.RP5.eq)[8])
        assertTrue(Handheld.FLIP2.preset != Handheld.RP5.preset)
    }

    @Test fun eq_flip2FileIsWhatJamesDspSavedAfterTheStringWasTypedIn() {
        // JamesDSP's own dsp_graphiceq.xml, from the preset it saved once the README string had been entered by hand.
        assertEquals(text("by_hand_dsp_graphiceq.xml"), SpeakerEq.graphicEqXml(Handheld.FLIP2.eq))
        assertEquals(text("by_hand_dsp_output_control.xml"), SpeakerEq.outputControlXml())
        assertTrue(SpeakerEq.graphicEqXml(Handheld.RP5.eq).contains("<string name=\"geq_nodes\">GraphicEQ: 480 0; 600 -5; 700 -16; 1000 -18; 1200 -10; 1670 -10; 2160 -18; 2800 -18; 3800 -28; 5000 -7; 7000 0; </string>"))
        // Same keys as JamesDSP's metadata; no Liveprog script inside ours.
        assertEquals(text("by_hand_metadata").lines().map { it.substringBefore('=') }, SpeakerEq.METADATA.lines().map { it.substringBefore('=') })
        assertTrue(SpeakerEq.METADATA.contains("liveprog_included=false"))
    }

    /** Reads a tar back: name -> bytes, checking each header's checksum. */
    private fun untar(b: ByteArray): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        var at = 0
        while (at + 512 <= b.size && b[at].toInt() != 0) {
            val h = b.copyOfRange(at, at + 512)
            fun str(from: Int, len: Int) = String(h, from, len, Charsets.US_ASCII).substringBefore('\u0000').trim()
            val size = str(124, 12).toInt(8)
            val sum = (0 until 512).sumOf { if (it in 148 until 156) 32 else h[it].toInt() and 0xff }
            assertEquals("checksum of ${str(0, 100)}", sum, str(148, 8).toInt(8))
            out[str(0, 100)] = b.copyOfRange(at + 512, at + 512 + size)
            at += 512 + (size + 511) / 512 * 512
        }
        return out
    }

    @Test fun preset_isATarOfTheTwoSettingsFilesAndMetadata() {
        for (h in Handheld.entries) {
            val tar = SpeakerEq.presetTar(h)
            assertEquals(0, tar.size % 512)
            val files = untar(tar)
            // Only the limiter/gain and equalizer files: JamesDSP copies just what a preset holds, so other effects are untouched.
            assertEquals(listOf("dsp_output_control.xml", "dsp_graphiceq.xml", "metadata"), files.keys.toList())
            assertEquals(SpeakerEq.outputControlXml(), String(files.getValue("dsp_output_control.xml")))
            assertEquals(SpeakerEq.graphicEqXml(h.eq), String(files.getValue("dsp_graphiceq.xml")))
            assertEquals(SpeakerEq.METADATA, String(files.getValue("metadata")))
            assertEquals("/sdcard/Android/data/james.dsp/files/Presets/${h.preset}.tar", SpeakerEq.presetPath(h))
        }
        // The reader above also reads JamesDSP's own preset (same layout), and the two shared files match ours byte for byte.
        val theirs = untar(res("crawl_flip2_by_hand.tar").readBytes())
        val ours = untar(SpeakerEq.presetTar(Handheld.FLIP2))
        assertEquals(String(theirs.getValue("dsp_output_control.xml")), String(ours.getValue("dsp_output_control.xml")))
        assertEquals(String(theirs.getValue("dsp_graphiceq.xml")), String(ours.getValue("dsp_graphiceq.xml")))
    }

    // ---- Reading JamesDSP's page back ----

    @Test fun read_valuesSwitchAndNodeCountFromTheFlip2Pages() {
        // Fresh install, top of the page: threshold and release show; Post gain's title shows but its value is below the fold.
        val top = SpeakerEq.read(seen("02_main_top.xml"))
        assertEquals("-0.10dB", top.threshold); assertEquals("60.00ms", top.release); assertNull(top.postGain); assertNull(top.eqOn)
        assertFalse(top.complete)
        // After the three values were set by hand; "Limiter threshold"'s title is cut by the top edge there (9 px of it left),
        // so its value is the one just above the next row's title, "Limiter release".
        val set = SpeakerEq.read(seen("12_postgain_15_set.xml"))
        assertEquals("500.00ms", set.release); assertEquals("15.00dB", set.postGain); assertEquals("-0.10dB", set.threshold)
        // The equalizer row: off on a fresh install, on with 14 nodes after the Flip 2 string.
        assertEquals(false, SpeakerEq.read(seen("13_main_scroll_1.xml")).eqOn)
        val eq = SpeakerEq.read(seen("20_main_geq_set.xml"))
        assertEquals(true, eq.eqOn); assertEquals(14, eq.nodes)
        // Pages added up as the script scrolls.
        val all = top.plus(set).plus(eq)
        assertTrue(all.complete)
        assertTrue(SpeakerEq.asWanted(all, Handheld.FLIP2))
        assertFalse(SpeakerEq.asWanted(all, Handheld.RP5)) // 14 nodes is not the Pocket 5's 11
        assertFalse(SpeakerEq.asWanted(top, Handheld.FLIP2))
    }

    @Test fun read_aRowCutByTheTopEdgeIsReadFromTheRowBelowIt() {
        fun title(s: String, top: Int) = SpeakerEq.Seen(s, "james.dsp:id/title", top, top + 49)
        fun value(s: String, top: Int) = SpeakerEq.Seen(s, "james.dsp:id/seekbar_value", top, top + 49)
        // Flip 2, RGF's first run (17:14:08 "post gain ?"): one whole page down, Post gain's value shows but its title is gone.
        val pageTwo = listOf(value("15.00dB", 232), title("Dynamic range compander", 402), title("Dynamic bass boost", 559), title("Arbitrary response equalizer", 873),
            SpeakerEq.Seen("", "james.dsp:id/switchWidget", 843, 951, true))
        val r = SpeakerEq.read(pageTwo)
        assertEquals("15.00dB", r.postGain); assertNull(r.release); assertNull(r.threshold); assertEquals(true, r.eqOn)
        // A value with another title between it and the next row's title belongs to that other row: not taken.
        assertNull(SpeakerEq.read(listOf(value("9.00dB", 232), title("Some other row", 300), title("Dynamic range compander", 402))).postGain)
        // The next row's title alone (its value's row scrolled off) gives nothing.
        assertNull(SpeakerEq.read(listOf(title("Dynamic range compander", 250))).postGain)
        // The top page: Post gain's own title shows with no value under it, and nothing is taken from the row above.
        val top = SpeakerEq.read(seen("02_main_top.xml"))
        assertNull(top.postGain); assertEquals("60.00ms", top.release)
    }

    @Test fun read_aDifferentPresetIsNotTakenForOurs() {
        // The test preset loaded from a file pushed into Presets (release 123, gain 7, the Pocket 5 string: 11 nodes).
        val r = SpeakerEq.read(seen("38_after_tap_test_preset.xml")).plus(SpeakerEq.read(seen("39_test_preset_loaded_scrolled.xml")))
        assertEquals("123.00ms", r.release); assertEquals(11, r.nodes); assertEquals(true, r.eqOn)
        assertFalse(SpeakerEq.asWanted(r, Handheld.FLIP2))
        assertFalse(SpeakerEq.asWanted(r.copy(postGain = "7.00dB", threshold = "-0.10dB"), Handheld.RP5)) // right nodes, wrong limiter and gain
        assertTrue(SpeakerEq.asWanted(r.copy(release = "500.00ms", postGain = "15.00dB", threshold = "-0.10dB"), Handheld.RP5))
        assertFalse(SpeakerEq.asWanted(SpeakerEq.Reading("-0.10dB", "500.00ms", "15.00dB", false, null), Handheld.FLIP2)) // equalizer off
    }

    // ---- What the shell reads ----

    @Test fun mounts_beforeAndAfterEnableJdsp() {
        assertFalse(SpeakerEq.mounted(""))
        assertFalse(SpeakerEq.mounted("tmpfs on /dev type tmpfs (rw,seclabel)\n/dev/block/dm-8 on /vendor type ext4 (ro,seclabel,relatime)"))
        val after = text("03_after_enable_state.txt")
        assertTrue(SpeakerEq.mounted(after))
        assertTrue(SpeakerEq.libraryLoaded(after))
        assertFalse(SpeakerEq.libraryLoaded(text("00_before_audio_state.txt")))
        // The library folder alone is not enough.
        assertFalse(SpeakerEq.mounted(after.lines().filterNot { it.contains("audio_effects.xml") }.joinToString("\n")))
    }

    @Test fun effect_processingOffAndAbsent() {
        val on = text("35_audio_flinger_after_restart.txt")
        assertEquals(Effect.PROCESSING, SpeakerEq.effect(on))
        assertEquals("0", SpeakerEq.effectSession(on)) // session 0 = every sound (Legacy mode)
        assertEquals(Effect.OFF, SpeakerEq.effect(text("40_audio_flinger_power_off.txt")))        // its power button off: Enabled "n"
        assertEquals(Effect.ABSENT, SpeakerEq.effect(text("30_audio_flinger_after_setup.txt")))   // library loaded, effect in no chain
        assertNull(SpeakerEq.effectSession(text("30_audio_flinger_after_setup.txt")))
        assertEquals(Effect.ABSENT, SpeakerEq.effect(""))
        // Another effect being enabled is not JamesDSP processing.
        val other = "\t\tSession State Registered Enabled Suspended:\n\t\t00000   002   y          y       n\n\t\tDescriptor:\n\t\t- name: Dynamics Processing\n"
        assertEquals(Effect.ABSENT, SpeakerEq.effect(other))
        assertEquals(Effect.PROCESSING, SpeakerEq.effect(text("40_audio_flinger_power_off.txt") + "\n" + on)) // enabled on any output counts
    }

    @Test fun backgroundBox_isAndroidsOwnAndOnlyDenyIsPressed() {
        // Flip 2, Legacy mode off (run 4, 17:28: "JamesDSP didn't open again"): Android Settings' box sat over JamesDSP.
        val nodes = Regex("<node ([^>]*?)/?>").findAll(text("53_legacy_off_test_dialog.xml"))
            .map { m -> Regex("([\\w-]+)=\"([^\"]*)\"").findAll(m.groupValues[1]).associate { it.groupValues[1] to it.groupValues[2] } }
            .filter { it["package"] == SpeakerEq.SETTINGS_PKG }.toList()
        assertTrue(nodes.any { Regex(SpeakerEq.BACKGROUND_BOX, RegexOption.IGNORE_CASE).containsMatchIn(it["text"].orEmpty()) })
        assertTrue(nodes.any { Regex("^Deny$", RegexOption.IGNORE_CASE).matches(it["text"].orEmpty()) && it["resource-id"] == "android:id/button2" })
        assertFalse(Regex(SpeakerEq.BACKGROUND_BOX).containsMatchIn("Let app always run in background"))
        val t = src("data/TapScripts.kt")
        assertTrue(t.contains("TapHelper.press(\"^Deny$\", exact = true, pkg = SpeakerEq.SETTINGS_PKG, scroll = false)"))
    }

    // ---- The script's own rules, read from the source ----

    @Test fun script_neverStopsTheTwoAppsAndNeverPressesTheDangerousButtons() {
        val t = src("data/TapScripts.kt")
        // Left running: a stopped app gets no boot signal, and JamesDSP only processes while it runs.
        assertTrue(t.contains("Step.Do { keepRunning += SpeakerEq.PACKAGE; keepRunning += SpeakerEq.JAMESDSP; null }"))
        val body = t.substringAfter("// ---- test 74q: JamesDSP speaker EQ").substringBefore("val OBTAINIUM_SETUP")
        val acts = body.lines().filter { l -> listOf("press(", "pressId(", "tapAt(", "setSwitch(", "ShizukuShell.run(", "sh(\"").any { l.contains(it) } && !l.trimStart().startsWith("//") && !l.trimStart().startsWith("*") }
        assertTrue(acts.size > 10)
        for (never in listOf("Disable JDSP", "Reset to defaults", "update_notice", "New update", "Tap here to download", "ALLOW", "pm clear", "pm uninstall", "reboot"))
            assertTrue(never, acts.none { it.contains(never) })
        // Its marker is never trusted: every run reads the state again (a reboot can undo it).
        assertFalse(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.trustsMarker(SpeakerEq.PACKAGE))
    }
}
