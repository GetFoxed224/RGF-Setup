package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import com.example.sdcardautoloadforandroidsetup.data.ByHandRules
import com.example.sdcardautoloadforandroidsetup.data.PickerRules
import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Build 72c (GoldenCardBuild/BUILD72C_FIXES.md). Replays: the golden-card-obtainium.json that Obtainium 1.7.5 refused on the Duo
 * (maps/dev.imranr.obtainium/crawl-1.7.5-duo/settings), Eden's config.ini from the Duo (maps/dev.eden.eden_emulator/overlay-duo)
 * and ES-DE 3.5.0's es_settings.xml from the Rotate crawl, all in app/src/test/resources/b72c; the run 72b log lines.
 */
class Build72cTest {

    private fun res(name: String): File = listOf(File("src/test/resources/b72c/$name"), File("app/src/test/resources/b72c/$name")).first { it.isFile }
    private fun asset(name: String): String = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }.readText()

    // ---- A1: Obtainium import file ----

    @Test fun obtainium_bareEntriesDroppedFromTheRefusedFile() {
        val refused = res("golden-card-obtainium.json").readText()
        val all = JSONObject(refused).getJSONArray("apps")
        val bare = (0 until all.length()).map { all.getJSONObject(it) }.filter { !Build72cRules.importable(it) }.map { it.getString("id") }.toSet()
        assertEquals(setOf("org.dolphinemu.handheld", "org.mupen64plusae.v3.fzurita.pro", "org.ppsspp.ppssppgold", "io.recompiled.redream",
            "org.devmiyax.yabasanshioro2.pro"), bare)
        val fixed = JSONObject(Build72cRules.dropBareEntries(refused)).getJSONArray("apps")
        assertEquals(all.length() - 5, fixed.length()) // 70 apps: what Obtainium imported from the hand-fixed copy on the Duo
        assertEquals(70, fixed.length())
    }

    @Test fun obtainium_generatorSkipsOwnApkEntries() {
        val d = AppDownloader()
        val good = d.parseApps(res("golden-card-obtainium.json").readText()) // bare entries passed over, never a parse failure
        assertEquals(70, good.size)
        val own = com.example.sdcardautoloadforandroidsetup.data.ObtainiumApp("io.recompiled.redream", "Redream Premium", "", "LOCAL", JSONObject(), JSONObject().put("id", "io.recompiled.redream"))
        val out = JSONObject(d.importFileFor(asset("golden-card-obtainium.json"), emptySet(), good + own)).getJSONArray("apps")
        assertEquals(69, out.length()) // 76y99zu: without DuckStation too (only on the Play Store now, so Obtainium can't update it)
        assertTrue((0 until out.length()).none { out.getJSONObject(it).getString("id") == "com.github.stenzek.duckstation" })
        assertTrue((0 until out.length()).all { Build72cRules.importable(out.getJSONObject(it)) })
    }

    @Test fun obtainium_staleCardListIsRewrittenClean() {
        // RG557 72c proof: the 72b card copy still held the id-only Redream entry. Same shape as the refused Duo file.
        val stale = res("golden-card-obtainium.json").readText()
        val fixed = Build72cRules.cleanedList(stale)!!
        val apps = JSONObject(fixed).getJSONArray("apps")
        assertEquals(70, apps.length())
        assertTrue((0 until apps.length()).none { apps.getJSONObject(it).getString("id") == "io.recompiled.redream" })
        assertTrue(JSONObject(fixed).has("settings")) // its settings kept
        // A clean list (the fixed one, or the bundled one) is left as it is; not a list = left alone.
        assertNull(Build72cRules.cleanedList(fixed))
        assertNull(Build72cRules.cleanedList(asset("golden-card-obtainium.json")))
        assertNull(Build72cRules.cleanedList("not json"))
        // Called wherever RGF writes the Obtainium files.
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.substringAfter("private fun placeObtainiumPack(): Boolean {").take(200).contains("cleanOldObtainiumLists()"))
        assertTrue(vm.contains("cleanOldObtainiumLists() // build 72c: a run that keeps the old list"))
    }

    @Test fun p10_redreamTemplate() {
        val t = asset(Build72cRules.REDREAM_TEMPLATE)
        assertTrue(Build72cRules.redreamCfgOk(t))
        val lines = t.lines().filter { it.isNotBlank() }
        assertTrue("gamedir=" in lines); assertTrue("profile0=" in lines)
        assertTrue("port0=dev:0,desc:auto,type:controller" in lines)
        // Same keys as the real Redream 1.2.12 files read on the handhelds (skipped on a PC without the maps).
        val dir = File(System.getProperty("user.home") + "/GoldenCardBuild/maps/io.recompiled.redream/cfg-samples")
        org.junit.Assume.assumeTrue("maps not on this PC", dir.isDirectory)
        assertEquals(File(dir, "rgf-minimal-redream.cfg").readText(), t) // the proven file, unchanged
        fun keys(s: String) = s.lines().filter { it.contains('=') }.map { it.substringBefore('=') }.toSet()
        for (n in listOf("rotate-redream.cfg", "rg557-redream.cfg", "flip2b-redream.cfg")) assertEquals(n, keys(File(dir, n).readText()), keys(t))
        // A real file with the touch pad on port 0 doesn't pass the read-back.
        assertFalse(Build72cRules.redreamCfgOk("gamedir=\nport0=dev:-1,desc:touchpad,type:controller_touch\n".replace("type:controller_touch", "type:touch")))
        // Written before Redream's first start (after permissions, Redream is installOnly so never launched by RGF), and in paidDefaults.
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("attempt(\"Redream Premium\", \"io.recompiled.redream\", \"settings file\") { redreamCfgIfMissing() }"))
        assertFalse(vm.contains("Redream: open it once, then run this again"))
    }

    @Test fun continue_reusesTheFirstAnswers() {
        assertTrue(Build72cRules.continueReusesAnswers(answersKept = true, lastRunCut = false))
        assertTrue(Build72cRules.continueReusesAnswers(answersKept = false, lastRunCut = true)) // force-stopped run (RP6 72c)
        assertFalse(Build72cRules.continueReusesAnswers(answersKept = false, lastRunCut = false))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        // continueRun takes the kept-answers path (no askRaThen) whenever the rule says so...
        val cont = vm.substringAfter("fun continueRun() {").substringBefore("private fun continueRunNow()")
        assertTrue(cont.indexOf("continueReusesAnswers(") in 0 until cont.indexOf("askRaThen("))
        assertTrue(cont.contains("prefs.getBoolean(\"run_in_progress\", false)"))
        // ...and a run started without the questions still keeps its answers for its Continue.
        assertTrue(vm.contains("if (raAskOff) { keepAnswers(); start(); return }"))
    }

    @Test fun obtainium_countIsAReadBack() {
        assertNull(Build72cRules.obtainiumAppCount(null))
        assertEquals(1, Build72cRules.obtainiumAppCount(listOf("dev.imranr.obtainium.json")))
        assertEquals(2, Build72cRules.obtainiumAppCount(listOf("dev.imranr.obtainium.json", "net.rpcsx.json", "x.tmp")))
    }

    // ---- A2/C: manifest data (Redream, Cannoli, iiSU by hand; byHandIfFails apps) ----

    @Test fun manifest_redreamByHandAndSectionCUntouched() {
        val m = JSONObject(asset("manifest.json"))
        assertTrue(m.getInt("version") >= 38) // 40: test 76x4 notes; 39: test 76x2 DigiBit; 38: test 75p (Bachata/CapyPS5/Azahar-older entries must replace the card copy); 37: test 75j Beacon entry; 36: test 74q speaker EQ entry (Retroid Pocket 5 / Flip 2 opt-in); 35: test 74n guide lines (Azahar right eye undo, Cemu driver + hotkeys); 34: 1.0.1 PICO-8 set up, Azahar RF; // 18: Premium lines gone; 19/25: Mupen Play wall; 20: Console Launcher; 21: Pegasus; 22: Gopher64/ScummVM; 23: Swiff; 24: RPCSX; 26: provenVersions (72o); 27: ES-DE theme line "when": "theme" (72p); 28: Mupen/Yaba by-hand text without the Play line (72q); 29: Xendroid install-only (72r); 30: Xendroid's 72q setup back (72s); 31: XGDTool install-only (72s); 32: X1 Box BIOS by-hand line (72s); 33: Azahar repair line (72t)
        val apps = m.getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("id") }
        val redream = apps.getValue("redream")
        assertTrue(redream.optBoolean("byHand"))
        // Owner (28 Nov, P10): Lite mode by default, Premium only by the user's choice.
        assertEquals(listOf("Redream is set up in Lite mode. To upgrade, open Redream and choose Upgrade to Premium."),
            redream.getJSONArray("byHandText").let { a -> (0 until a.length()).map { a.getString(it) } })
        assertEquals(RunStatus.SKIPPED, ByHandRules.soften(RunResult("Redream Premium", "io.recompiled.redream", "setup", RunStatus.FAILED), true).status)
        // Owner (28 Nov): section C apps are NOT demoted in this step (proven fixes come one by one in PROBLEM_LOG.md).
        for (id in listOf("cannoli", "iisu", "esde", "armsx3", "retrohrai", "vita3k", "azahar")) {
            assertFalse(id, apps.getValue(id).optBoolean("byHand"))
            assertFalse(id, apps.getValue(id).optBoolean("byHandIfFails"))
        }
    }

    // ---- A3: PPSSPP Gold INSTALL_FAILED_OLDER_SDK (Rotate 72b log line 47) ----

    @Test fun olderSdk_fromTheRotateLine() {
        val err = "Failure [INSTALL_FAILED_OLDER_SDK: Requires newer sdk version #32 (current version is #31)]"
        assertEquals(32, Build72cRules.olderSdk(err))
        assertNull(Build72cRules.olderSdk("Failure [INSTALL_FAILED_INVALID_APK]"))
        assertEquals("needs Android 12L or newer (this handheld has Android 12)",
            com.example.sdcardautoloadforandroidsetup.data.Build72bRules.tooOld(Build72cRules.olderSdk(err)!!, 31))
    }

    // ---- A4: GitHub's hourly limit (Classic/RP6/Rotate 72b: "GitHub's hourly limit reached") ----

    @Test fun rateLimit_neverRed() {
        assertTrue(Build72cRules.rateLimited(AppDownloader.RateLimited().message))
        assertTrue(Build72cRules.rateLimited("GitHub's hourly limit reached"))
        assertFalse(Build72cRules.rateLimited("HTTP 404"))
        assertTrue(Build72cRules.rateLimitTodo("Cocoon FE").contains("Run Set Up again in an hour"))
    }

    // ---- A5: live log across a relaunch (RP6 72b) ----

    @Test fun liveLog_appendsAfterACutRun() {
        assertTrue(Build72cRules.appendLiveLog(fileExists = true, lastRunCut = true, continuing = false))
        assertTrue(Build72cRules.appendLiveLog(fileExists = true, lastRunCut = false, continuing = true))
        assertFalse(Build72cRules.appendLiveLog(fileExists = true, lastRunCut = false, continuing = false))
        assertFalse(Build72cRules.appendLiveLog(fileExists = false, lastRunCut = true, continuing = true))
        assertTrue(Build72cRules.continuedMarker("test 72c", "2026-11-28 12:00").startsWith("=== continued"))
    }

    // ---- A6: an app cut by a Wireless debugging drop (RP6 72b: "ARMSX3 setup: stopped (Wireless debugging disconnected)") ----

    @Test fun cutByDrop_fromTheRp6Line() {
        assertTrue(Build72cRules.cutByDrop("Wireless debugging disconnected"))
        assertTrue(Build72cRules.cutByDrop("the tap helper ended"))
        assertFalse(Build72cRules.cutByDrop("\"^SETTINGS$\" didn't appear"))
        assertFalse(Build72cRules.cutByDrop(null))
    }

    // ---- B: touch overlay off ----

    @Test fun eden_overlayOffRoundTripOnTheDuoFile() {
        val ini = res("eden-overlay-duo-config.ini").readText()
        assertFalse(Build72cRules.edenOverlayIsOff(ini))
        val out = Build72cRules.edenOverlayOff(ini)
        assertTrue(Build72cRules.edenOverlayIsOff(out))
        assertTrue(out.contains("show_input_overlay\\default=false\n") || out.contains("show_input_overlay\\default=false\r\n"))
        // Only the two lines changed, everything else byte for byte, and nothing outside [Overlay].
        val a = ini.lines(); val b = out.lines()
        assertEquals(a.size, b.size)
        val changed = a.indices.filter { a[it] != b[it] }.map { b[it] }.toSet()
        assertEquals(setOf("show_input_overlay=false", "show_input_overlay\\default=false"), changed)
        assertEquals(out, Build72cRules.edenOverlayOff(out)) // a second run changes nothing
        // A file with no [Overlay] section gets one.
        val fresh = Build72cRules.edenOverlayOff("[UI]\nfoo=1\n")
        assertTrue(Build72cRules.edenOverlayIsOff(fresh))
        assertTrue(fresh.startsWith("[UI]\nfoo=1\n[Overlay]"))
    }

    @Test fun esde_overlayOffRoundTripOnTheRotateFile() {
        val xml = res("es_settings.xml").readText()
        assertFalse(Build72cRules.esdeOverlayIsOff(xml))
        val out = Build72cRules.esdeOverlayOff(xml)
        assertTrue(Build72cRules.esdeOverlayIsOff(out))
        assertTrue(out.contains("<int name=\"InputTouchOverlayFadeTime\" value=\"6\" />")) // its partners kept
        assertEquals(xml.lines().size, out.lines().size)
        assertEquals(1, xml.lines().indices.count { xml.lines()[it] != out.lines()[it] })
        assertTrue(Build72cRules.esdeOverlayIsOff(Build72cRules.esdeOverlayOff("<?xml version=\"1.0\"?>\n<bool name=\"X\" value=\"true\" />\n")))
    }

    @Test fun overlay_byHandLinesOnlyWherePathKnown() {
        val m = JSONObject(asset("manifest.json"))
        val apps = m.getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("id") }
        fun lines(id: String) = apps.getValue(id).optJSONArray("byHandLines")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("text") } }.orEmpty() +
            apps.getValue(id).optJSONArray("byHandText")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        for (id in listOf("armsx1", "armsx2", "armsx3", "vita3k", "flycast", "play")) assertTrue(id, lines(id).any { it.startsWith("Turn off on-screen controls") })
        assertTrue(lines("azahar").any { it.contains("Show Controller Overlay") })
        // Unknown on/off row: no invented line.
        for (id in listOf("dolphinhandheld", "mupen64plusfz")) assertTrue(id, lines(id).none { it.startsWith("Turn off on-screen controls") })
    }

    // ---- RP6 item 4: My list never ticks install-only / PC-emulation apps ----

    @Test fun myList_neverTicksPcApps() {
        val rows = listOf(PickerRules.Row("a", true, true), PickerRules.Row("app.gamenative", true, true, neverAuto = true),
            PickerRules.Row("emu.x360mobile.com", true, true, neverAuto = true))
        assertEquals(setOf("a"), PickerRules.preset("golden", rows, emptySet()) { false })
        assertTrue(PickerRules.NEVER_AUTO_TICK.containsAll(listOf("app.gamenative", "com.droiddeck.launcher", "emu.x360mobile.com")))
        assertNotNull(PickerRules.preset("all", rows, emptySet()) { false }.find { it == "app.gamenative" }) // All still means all
    }

    // ---- P1 Cannoli (PROBLEM_LOG.md P1; dumps from maps/dev.cannoli.scorza/investigate-72b, Rotate + RG557) ----

    /** Screen texts of a uiautomator dump (text, else content-desc), as TapHelper reads them. */
    private fun texts(name: String): List<String> = Regex("<node [^>]*>").findAll(res("cannoli/$name").readText()).map { m ->
        fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
        a("text").ifBlank { a("content-desc") }.replace("&amp;", "&")
    }.toList()

    @Test fun p1_eachCannoliKeyIsSeenToArrive() {
        val fresh = texts("10-fresh-launch.xml")       // focus on Storage access: footer "B QUIT" only
        val notSel = texts("30-right1.xml")            // Location, Right once: "Not selected", footer L/R CHANGE
        val internal = texts("31-right2.xml")          // Right twice: "Internal Storage"
        val card = texts("32-right3.xml")              // Right three times: back on the card
        val main = texts("11-after-continue.xml")      // after A: the main page
        assertTrue(Build72cRules.pageMoved(fresh, notSel))
        assertTrue(Build72cRules.pageMoved(notSel, internal))
        assertTrue(Build72cRules.pageMoved(internal, card))
        assertTrue(Build72cRules.pageMoved(card, main))
        // A key that didn't arrive (the 72b blackbox: same page), or a page that couldn't be read, is never "moved".
        assertFalse(Build72cRules.pageMoved(fresh, texts("10-fresh-launch.xml")))
        assertFalse(Build72cRules.pageMoved(fresh, emptyList()))
        // The card label the script waits for, and the guard before A.
        val label = Regex("^" + Regex.escape("SanDisk SD card") + "$", RegexOption.IGNORE_CASE)
        assertTrue(card.any { label.matches(it) }); assertTrue(fresh.any { label.matches(it) })
        assertFalse(internal.any { label.matches(it) }); assertFalse(notSel.any { label.matches(it) })
        assertTrue(notSel.contains("Not selected"))
        // After CONTINUE: ^SETTINGS$ (Rotate) and the RG557's own first page (no wizard with no card) both show it.
        assertTrue(main.contains("SETTINGS")); assertTrue(texts("20-rg557-fresh-launch.xml").contains("SETTINGS"))
        assertTrue(fresh.contains("Permissions and Storage")); assertTrue(fresh.contains("Granted"))
    }

    @Test fun p1_sendeventFailureIsNeverSilent() {
        assertEquals("sendevent: /dev/input/event3: Permission denied",
            Build72cRules.sendeventProblem(0, "", "sendevent: /dev/input/event3: Permission denied"))
        assertNotNull(Build72cRules.sendeventProblem(1, "", ""))
        assertNull(Build72cRules.sendeventProblem(0, "", ""))
    }

    @Test fun p1_cannoliScriptUsesCheckedKeysNotBlindPadButtons() {
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val body = src.substringAfter("val CANNOLI_SETUP = Script(").substringBefore("@Volatile var acceptTerms")
        assertFalse(body.contains("Step.PadButton("))
        for (k in listOf("keyChecked(CANNOLI, 20, 545", "keyChecked(CANNOLI, 22, 547", "keyChecked(CANNOLI, 96, 304", "^Not selected$")) assertTrue(k, body.contains(k))
        // The PadButton executor checks sendevent's result now.
        assertTrue(src.substringAfter("is Step.PadButton -> {").substringBefore("is Step.WaitCardPath").contains("sendPad("))
    }

    // ---- P2 iiSU (PROBLEM_LOG.md P2; dumps from maps/com.iisulauncher/investigate-72b, Rotate) ----

    private fun iisu(name: String): List<String> = Regex("<node [^>]*>").findAll(res("iisu/$name").readText()).map { m ->
        Regex(" text=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
    }.filter { it.isNotBlank() }.toList()

    private fun page(texts: List<String>): String? = com.example.sdcardautoloadforandroidsetup.data.PageTables.IISU.entries
        .firstOrNull { (_, re) -> Regex(re, RegexOption.IGNORE_CASE).let { r -> texts.any { r.containsMatchIn(it) } } }?.key

    @Test fun p2_iisuStoragePageIsR1Only() {
        // The pages as the walker sees them: 05 storage, 06 games (after the bad tap), 08 assets with 0 groups (the skip),
        // 07 consoles and 08 finished on the fixed route.
        assertEquals("storage", page(iisu("05-r1.xml")))
        assertEquals("games", page(iisu("06-tap-internal.xml")))
        assertEquals("assets", page(iisu("07-r1-from-storage.xml")))
        assertTrue(iisu("07-r1-from-storage.xml").contains("0 / 0 console groups"))
        assertEquals("consoles", page(iisu("24-consoles.xml")))
        assertTrue(iisu("26-indexing-finished.xml").any { it.startsWith("Indexing finished") })
        // The script's storage answer is R1 only: no press on the card (a tap there acts as Next).
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val script = src.substringAfter("val IISU_SETUP = Script(").substringBefore("const val IISU = ")
        assertTrue(script.contains("PageTables.IISU.getValue(\"storage\") to next,"))
        assertFalse(script.contains("^Internal storage$"))
    }

    @Test fun p2_iisuAllSetCountAfterScrollingUp() {
        assertNull(Build72cRules.iisuConsoles(iisu("28-allset.xml")))        // 720x720: opens past the Library card
        assertEquals(24, Build72cRules.iisuConsoles(iisu("30-allset-swipe.xml"))) // after the scroll: "24 consoles"
        assertEquals(0, Build72cRules.iisuConsoles(listOf("0 consoles")))
        assertEquals(1, Build72cRules.iisuConsoles(listOf("1 console")))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val proof = src.substringAfter("private fun iisuProof(folder: String): String? {").substringBefore("    /**")
        assertTrue(proof.contains("if (n == null) { TapHelper.scrollAllToStart(IISU"))
    }

    // ---- P10 part 2 Redream Lite mode (PROBLEM_LOG.md "P10 Redream: confirmed on handhelds"; RP6 screenshots) ----

    private fun band(name: String): Boolean {
        val img = javax.imageio.ImageIO.read(res("redream/$name"))
        return Build72cRules.redreamBlueBand(img.width, img.height) { x, y -> img.getRGB(x, y) }
    }

    @Test fun p10_liteFocusIsSeenBeforeA() {
        assertTrue(band("rp6-after-cfg.png"))           // licence page, focus on UPGRADE TO PREMIUM
        assertTrue(band("rp6-sendevent-down.png"))      // a Down that didn't arrive: still UPGRADE, so no A
        assertFalse(band("rp6-hat-down.png"))           // hat Down: focus on CONTINUE IN LITE MODE, A allowed
        // The Classic (1080x1240): no licence screenshot exists yet; its library page has no blue band (not the licence page,
        // so nothing would be pressed). A synthetic Classic-shaped licence page with the button lower and narrower still counts.
        assertFalse(band("classic-games-listed.png"))
        val w = 1080; val h = 1240
        val synthetic = { x: Int, y: Int -> if (y in 1100..1160 && x in 300..800) 0x4555A0 else 0x101018 }
        assertTrue(Build72cRules.redreamBlueBand(w, h, pixel = synthetic))
        assertFalse(Build72cRules.redreamBlueBand(w, h) { x, y -> if (y in 1100..1160 && x in 500..600) 0x4555A0 else 0x101018 }) // logo-sized: no
        assertFalse(Build72cRules.blueFill(0x000000)); assertFalse(Build72cRules.blueFill(0x101018)); assertTrue(Build72cRules.blueFill(0x4555A0))
    }

    @Test fun p10_gamedirReadBackAndByHandLine() {
        val rp6 = "gamedir=content://com.android.externalstorage.documents/tree/9C33-6BBD%3ARoms%2Fdreamcast;\nport0=dev:0,desc:auto,type:controller\n"
        assertEquals("content://com.android.externalstorage.documents/tree/9C33-6BBD%3ARoms%2Fdreamcast;", Build72cRules.redreamGamedir(rp6))
        assertTrue(Build72cRules.redreamCfgOk(rp6))
        assertNull(Build72cRules.redreamGamedir(asset(Build72cRules.REDREAM_TEMPLATE))) // the template's gamedir= is empty
        assertFalse(Build72cRules.redreamNeedsByHandLine("CHECKED", ""))
        assertFalse(Build72cRules.redreamNeedsByHandLine("SKIPPED", "it already has a games folder"))
        assertTrue(Build72cRules.redreamNeedsByHandLine("SKIPPED", "by hand in this version (see To do by hand): D-pad Down couldn't be sent to the controller (Permission denied)"))
        assertTrue(Build72cRules.redreamNeedsByHandLine(null, null))
        assertEquals("Redream is set up in Lite mode: open Redream, choose Continue in Lite mode (D-pad Down, A), then Library > Add Directory > your dreamcast folder > Use this folder > Allow. To upgrade later, choose Upgrade to Premium.",
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.REDREAM_BY_HAND)
        // The route as proven: never UPGRADE, A only after the focus check, a clean exit, chmod 666 after writing the file.
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val lite = taps.substringAfter("private fun redreamLiteMode(): String? {").substringBefore("    /** gamedir is only saved")
        assertTrue(lite.indexOf("if (after) return") in 0 until lite.indexOf("A on Continue in Lite mode"))
        assertTrue(lite.contains("redreamBlueBand("))
        assertTrue(taps.substringAfter("private fun redreamCleanExit()").substringBefore("    /**").contains("A on EXIT"))
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.substringAfter("private fun redreamCfgIfMissing(): String? {").substringBefore("    /**").contains("chmod 666"))
        assertTrue(vm.contains("runTapScripts(listOf(taps.REDREAM_LITE), controls = false, force = true, part = \"setup\")"))
    }

    // ---- C12 folder map (PROBLEM_LOG.md C12): folder lists as the 72b/72c logs and maps show them ----

    private fun storage(vararg folders: String, roms: String = "Roms"): File {
        val root = java.nio.file.Files.createTempDirectory("c12").toFile()
        folders.forEach { File(root, "$roms/$it").mkdirs() }
        return root
    }

    @Test fun c12_folderMapUsesTheNameOnDiskAndMakesOnlyWhatIsMissing() {
        val fm = com.example.sdcardautoloadforandroidsetup.data.FolderMap
        val rf = com.example.sdcardautoloadforandroidsetup.data.RomFolders
        try {
            // RP6: card Roms/dreamcast + n3ds (1 game), internal Roms/3ds (16 games, chosen for n3ds); no ps3 anywhere.
            val rp6Card = storage("dreamcast", "n3ds", "psx")
            val rp6Internal = storage("3ds")
            rf.chosenRoots = mapOf("n3ds" to rp6Internal.path)
            val m = fm.build(rp6Card.path, fm.systemsFor(listOf("org.azahar_emu.azahar", "io.recompiled.redream", "com.armsx3", "com.github.stenzek.duckstation")), create = true)
            assertEquals("3ds", m.getValue("n3ds").dir.name); assertEquals(rp6Internal.path, m.getValue("n3ds").dir.parentFile!!.parent)
            assertFalse(m.getValue("n3ds").made)
            assertEquals("dreamcast", m.getValue("dreamcast").dir.name)
            assertTrue(m.getValue("ps3").made); assertTrue(File(rp6Card, "Roms/ps3").isDirectory) // made empty, under its main name
            assertFalse(File(rp6Card, "Roms/3ds").exists()) // never a second folder beside an existing alias
            // RomFolders.find reads the map first: every picker and file write gets the exact name.
            fm.current = m
            assertEquals(File(rp6Internal, "Roms/3ds").path, rf.find(rp6Card.path, "n3ds")!!.path)
            assertTrue(fm.logLine(m).startsWith("folder map: dreamcast = "))
            assertTrue(fm.logLine(m).contains("ps3 = ") && fm.logLine(m).contains("(made)"))
            assertEquals(listOf("ps3: made Roms/ps3, empty"), fm.madeWords(m))
            fm.current = emptyMap(); rf.chosenRoots = emptyMap()

            // Konkr Pocket Advance: ROMs/Dreamcast (capital D) is used as it is, never a second "dreamcast".
            val konkr = storage("Dreamcast", "PS2", roms = "ROMs")
            val k = fm.build(konkr.path, setOf("dreamcast", "ps2"), create = true)
            assertEquals("Dreamcast", k.getValue("dreamcast").dir.name); assertEquals("PS2", k.getValue("ps2").dir.name)
            assertEquals(2, File(konkr, "ROMs").list()!!.size)

            // Classic: ROMs/n3ds; Rotate: ROMs with ps3 missing -> preview says "will make", nothing made until Start.
            val classic = storage("n3ds", roms = "ROMs")
            assertEquals("n3ds", fm.build(classic.path, setOf("n3ds"), create = true).getValue("n3ds").dir.name)
            val rotate = storage("psx", "ps2", "n3ds", roms = "ROMs")
            val preview = fm.build(rotate.path, setOf("ps3", "psx"), create = false)
            assertEquals(listOf("ps3: will make ROMs/ps3, empty"), fm.madeWords(preview, "will make"))
            assertFalse(File(rotate, "ROMs/ps3").exists())
            // A storage with no games folder at all gets "Roms/<system>" at Start.
            val bare = java.nio.file.Files.createTempDirectory("c12").toFile()
            assertTrue(File(bare, "Roms/ps3").let { fm.build(bare.path, setOf("ps3"), create = true); it.isDirectory })
            // The names a listing gives win as they are (PS1: psx before ps1).
            assertEquals("PS1", fm.existingName(listOf("PS1", "Games"), "psx"))
            assertEquals("psx", fm.existingName(listOf("ps1", "psx"), "psx"))
            assertNull(fm.existingName(listOf("ps2"), "ps3"))
        } finally { fm.current = emptyMap(); rf.chosenRoots = emptyMap() }
    }

    // ---- P4 ES-DE (PROBLEM_LOG.md P4; dumps from maps/org.es_de.frontend/investigate-72b, Rotate Android 12) ----

    @Test fun p4_esdeButtonsAreTappedAndReadsAreFreshBelowAndroid14() {
        fun texts(n: String) = Regex("<node [^>]*>").findAll(res("esde/$n").readText()).map { m -> Regex(" text=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty() }.toList()
        // Each label the script taps is on its page in the fresh dumps.
        for ((dump, label) in listOf("01-welcome.xml" to "Begin setup", "02-after-begin.xml" to "Already granted", "03-after-granted.xml" to "Select directory",
                "10-games-page.xml" to "Select directory", "26-run2-create.xml" to "Skip", "27-run2-complete.xml" to "I understand"))
            assertTrue("$dump: $label", texts(dump).contains(label))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val esde = taps.substringAfter("val ES_DE_SETUP = Script(").substringBefore("val PPSSPP_SETUP")
        assertFalse(esde.contains("Step.Press(")); assertFalse(esde.contains("TapHelper.press("))
        for (l in listOf("^Begin setup$", "^Already granted$", "^Skip$", "^I understand$", "^Select directory$")) assertTrue(l, esde.contains("tapLabel(\"$l\"") || esde.contains("\"$l\""))
        // The reader: every child read goes through kid() (refreshed below Android 14), roots refreshed too.
        val helper = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapHelperService.kt").readText()
        assertEquals(1, Regex.escape("getChild(").toRegex().findAll(helper).count()) // only inside kid()
        assertTrue(helper.contains("android.os.Build.VERSION.SDK_INT < 34") && helper.contains("n.refresh()"))
        assertTrue(helper.substringAfter("private fun roots()").substringBefore("internal val refreshEveryRead").contains(".mapNotNull(::fresh)"))
    }

    // ---- P5 ARMSX3 browser path / P7 RetroHrai resumed wizard (PROBLEM_LOG.md P5-P8, Rotate 72b) ----

    @Test fun p5_armsx3BrowserPathAcceptsStorageItself() {
        // Run 2 read "Install PS3 firmware | /storage | Cancel ..." after ".." from the card: a place, not "closed".
        for (p in listOf("/storage", "/storage/3837-6662", "/storage/emulated/0/Download", "/sdcard", "/sdcard/Download"))
            assertTrue(p, Build72cRules.armsxBrowserPath(p))
        for (t in listOf("Install PS3 firmware", "Cancel", "/storagefoo", "storage", "Internal", "/storage x")) assertFalse(t, Build72cRules.armsxBrowserPath(t))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // 75x: the read is fresh (Android 14), still the same path rule
        assertTrue(taps.contains("fun path(): String? = texts().firstOrNull { Build72cRules.armsxBrowserPath(it) }"))
    }

    @Test fun p7_retroHraiResumesAtItsStep() {
        val step2 = listOf("Step 2 of 4 — Artwork", "Choose an artwork folder", "Found existing folder:", "/storage/3837-6662/RetroHrai", "Grant access to this folder")
        val step1 = listOf("Step 1 of 4 — Welcome", "Let’s set up RetroHrai!", "Set up RetroHrai!")
        fun shows(re: String, t: List<String>) = Regex(re, RegexOption.IGNORE_CASE).let { r -> t.any { r.containsMatchIn(it) } }
        val first = "Set up RetroHrai!?|^Step [2-4] of 4|^All Games$|^Collections$|^Favorites$"
        assertTrue(shows(first, step2)); assertTrue(shows(first, step1))
        assertFalse(shows("Set up RetroHrai!?", step2)) // the welcome press is skipped on a resumed wizard
        assertTrue(shows("Choose (an )?artwork folder|Grant access to this folder", step2))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val RETROHRAI_SETUP = Script(").substringBefore("Step.WaitFor(\"Use these folders")
        assertTrue(s.contains("Step.WaitFor(\"Set up RetroHrai!?|^Step [2-4] of 4|\" + lib, 20_000)"))
        assertTrue(s.contains("Step.IfShown(\"Set up RetroHrai!?\", listOf("))
    }

    // ---- Redream 72c (RP6): picked, but gamedir empty: redream.log order decides ----

    @Test fun p10_redreamLogOrder() {
        val cfg = "/storage/emulated/0/Android/data/io.recompiled.redream/files/redream.cfg"
        val add = "[INFO]  LIB      add directory content://com.android.externalstorage.documents/tree/9C33-6BBD%3ARoms%2Fdreamcast"
        // What the RP6 72c run left: written, read, folder added, no later write (no clean exit).
        val rp6 = listOf("[INFO]           write $cfg", "[INFO]           read $cfg", add).joinToString("\n")
        assertEquals(2, Build72cRules.redreamAddedAt(rp6, "dreamcast"))
        assertFalse(Build72cRules.redreamSavedAfterAdd(rp6, "dreamcast"))
        // After a clean exit: a write follows the add line.
        assertTrue(Build72cRules.redreamSavedAfterAdd("$rp6\n[INFO]           write $cfg", "dreamcast"))
        // Konkr-style folder name (ROMs/Dreamcast) and no add at all.
        assertEquals(0, Build72cRules.redreamAddedAt("[INFO]  LIB  add directory content://x/tree/9C33-6BBD%3AROMs%2FDreamcast", "Dreamcast"))
        assertEquals(-1, Build72cRules.redreamAddedAt("[INFO]           read $cfg", "dreamcast"))
        assertFalse(Build72cRules.redreamSavedAfterAdd("[INFO]           write $cfg", "dreamcast")) // a write before any add doesn't count
        // The script waits for the add, exits, then waits for the write, before reading gamedir back.
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val REDREAM_LITE = Script(").substringBefore("const val REDREAM_BY_HAND")
        val a = s.indexOf("redreamWaitLog(dc.name, saved = false"); val e = s.indexOf("redreamCleanExit()"); val w = s.indexOf("redreamWaitLog(dc.name, saved = true"); val g = s.lastIndexOf("if (redreamHasGamedir())")
        assertTrue(a in 0 until e); assertTrue(e < w); assertTrue(w < g)
        // No more Premium lines anywhere in the by-hand data.
        assertFalse(asset("manifest.json").contains("confirm Premium"))
    }

    // ---- C12: folders are made under RGF's standard names (manifest romFolders / ES-DE names) ----

    @Test fun c12_madeNamesAreTheStandardNames() {
        val std = JSONObject(asset("manifest.json")).getJSONArray("romFolders").let { a -> (0 until a.length()).map { a.getString(it) } }.toSet() + com.example.sdcardautoloadforandroidsetup.data.RomFolders.ALIASES.keys // the alias list's canonical names (ES-DE's)
        val systems = com.example.sdcardautoloadforandroidsetup.data.RomFolders.PACKAGE_SYSTEMS.values.flatten().toSet()
        // Every system an app needs has a standard folder name RGF creates (the alias list's canonical key).
        assertTrue((systems - std).toString(), std.containsAll(systems))
        val fm = com.example.sdcardautoloadforandroidsetup.data.FolderMap
        val empty = java.nio.file.Files.createTempDirectory("c12std").toFile().also { File(it, "ROMs").mkdirs() }
        val made = fm.build(empty.path, systems, create = true)
        assertTrue(made.values.all { it.made && it.dir.name == it.system && it.dir.parentFile!!.name == "ROMs" }) // inside the existing games folder
        assertTrue(fm.systemsFor(listOf("com.virtualapplications.play")).contains("ps2"))
    }

    // ---- P3 Azahar: the RP6 picker calls the SD card "disk" (maps/org.azahar_emu.azahar/investigate-72b/02-roots) ----

    @Test fun p3_cardLabelNeverStandsForInternal() {
        val defaults = listOf("Internal shared storage", "Internal storage", "Disk")
        val rp6 = Build72cRules.internalRootNames(listOf("Retroid Pocket 6"), defaults, cardLabel = "disk", cardInside = false)
        assertTrue(rp6.contains("Retroid Pocket 6")); assertFalse(rp6.any { it.equals("disk", true) })
        // A handheld whose card has another name keeps "Disk" for internal; a card-less handheld (cardInside) keeps everything.
        assertTrue(Build72cRules.internalRootNames(emptyList(), defaults, "SanDisk SD card", false).contains("Disk"))
        assertTrue(Build72cRules.internalRootNames(listOf("RG557"), defaults, "RG557", cardInside = true).contains("RG557"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // 72p; 72v: the same internalRootNames call now sits inside Build72cRules.pickerRootNames (Build72vTest).
        assertTrue(taps.contains("rootNames = Build72cRules.pickerRootNames(root, lastPad?.cardRoot.orEmpty(), internalLabels, INTERNAL_NAMES, cardLabel, removableLabels, volumeLabels)"))
    }

    // ---- P9 Play! (maps/com.virtualapplications.play/investigate-72b, Rotate) ----

    @Test fun p9_playProofAndMenuGuard() {
        val re = Regex(Build72cRules.playListedRegex("Ps2"))
        assertTrue(re.containsMatchIn("3837-6662%3AROMs%2FPs2%2FBatman%20-%20Vengeance%20(USA)%20(En%2CFr).iso"))
        assertTrue(re.containsMatchIn("primary%3ARoms%2Fps2%2FGame.chd"))
        assertFalse(re.containsMatchIn("Games - Unsorted")); assertFalse(re.containsMatchIn("3837-6662%3AROMs%2Fpsx%2FGame.chd"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val PLAY_SETUP = Script(").substringBefore("private const val PLAY = ")
        // Add Folder is tapped only inside the fresh "Menu" check; nothing else taps a row; never a press on a library line.
        val guard = s.indexOf("if (!TapHelper.sees(\"^Menu$\", PLAY))"); val tap = s.indexOf("tapLabel(\"^Add Folder$\", PLAY)")
        assertTrue(guard in 0 until tap)
        assertEquals(1, Regex.escape("tapLabel(\"^Add Folder$\"").toRegex().findAll(s).count())
        assertTrue(s.contains("permissions = listOf(\"READ_EXTERNAL_STORAGE\", \"WRITE_EXTERNAL_STORAGE\")"))
        assertTrue(taps.contains("IISU_SETUP, PLAY_SETUP"))
        val play = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "play" }
        assertFalse(play.optBoolean("byHand")) // automatic now; its by-hand lines stay as the fallback
        assertEquals("setup", play.getJSONArray("byHandLines").getJSONObject(0).getString("when"))
    }

    // ---- 72e: P10b Redream Allow + exit, C13 Play wall, C14 storage ids ----

    @Test fun p10b_redreamAllowAndSafeExit() {
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(taps.contains("val REDREAM_LITE = Script(\"Redream Lite mode\", REDREAM, grantLabel = \"redream\","))
        val s = taps.substringAfter("val REDREAM_LITE = Script(").substringBefore("const val REDREAM_BY_HAND")
        val pick = s.indexOf("pickIn(dc)"); val allow = s.indexOf("redreamAllow(dc.name)"); val added = s.indexOf("redreamWaitLog(dc.name, saved = false")
        assertTrue(pick in 0 until allow); assertTrue(allow < added)
        // Exit: Up TWICE (one Up sits on the new folder row, whose A removes it), Right x4, A.
        val exit = taps.substringAfter("private fun redreamCleanExit(): String? {").substringBefore("\n    }")
        assertTrue(exit.contains("repeat(2) { redreamKey(3, 17,")); assertTrue(exit.contains("repeat(Build72cRules.REDREAM_EXIT_RIGHTS)"))
        assertEquals(4, Build72cRules.REDREAM_EXIT_RIGHTS)
        // A script that gives up: the old picture is deleted first, and a picker / Allow box left open is cancelled (never ALLOW).
        val bb = taps.substringAfter("private fun blackBox(").substringBefore("/** When the last step started")
        assertTrue(bb.contains(".png\").delete()")); assertTrue(bb.contains("closeLeftoverPicker()"))
        val close = taps.substringAfter("private fun closeLeftoverPicker() {").substringBefore("\n    }\n")
        assertTrue(close.contains("^Cancel$")); assertFalse(close.contains("Allow"))
    }

    @Test fun c13_playWallIsAnInfoLineWithItsAppName() {
        assertEquals("Mupen64Plus FZ Pro", Build72cRules.appWord("org.mupen64plusae.v3.fzurita.pro"))
        assertEquals("Open Mupen64Plus FZ Pro once; if Google Play asks, sign in with the account that bought it", Build72cRules.playWallByHand("Mupen64Plus FZ Pro"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val h = taps.substringAfter("private fun handleWindow(pkg: String): Boolean {").substringBefore("\n    }")
        assertTrue(h.contains("problem = false")); assertFalse(h.contains("problem = act.window"))
        val mupen = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "mupen64plusfz" }
        assertTrue(mupen.getJSONArray("byHandText").getString(0).startsWith("Mupen64Plus FZ Pro: open it and set it up")) // 72q: the Play line only when the wall was seen
        assertFalse(mupen.getJSONArray("byHandText").getString(0).contains("Google Play"))
    }

    @Test fun c14_folderPlacesKeepTheirStorageId() {
        fun scrub(t: String) = com.example.sdcardautoloadforandroidsetup.data.Build72bRules.let { r -> r.restorePicked(r.protectPicked(t).replace(Regex("(?i)\\b[0-9a-f]{4}-[0-9a-f]{4}\\b"), "(card)")) }
        // RP6 72d lines (before the scrub):
        assertEquals("X1 Box: Xbox BIOS found (/storage/9C33-6BBD/bios/mcpx_1.0.bin, /storage/9C33-6BBD/bios/Complex_4627.bin)",
            scrub("X1 Box: Xbox BIOS found (/storage/9C33-6BBD/bios/mcpx_1.0.bin, /storage/9C33-6BBD/bios/Complex_4627.bin)"))
        assertEquals("DuckStation controls: mapped to Retroid Pocket Controller (games folder: 9C33-6BBD:Roms/psx)",
            scrub("DuckStation controls: mapped to Retroid Pocket Controller (games folder: 9C33-6BBD:Roms/psx)"))
        assertEquals("folder map: dreamcast = 9C33-6BBD:Roms/dreamcast, n3ds = primary:Roms/3ds", scrub("folder map: dreamcast = 9C33-6BBD:Roms/dreamcast, n3ds = primary:Roms/3ds"))
        assertEquals("storage /storage/9C33-6BBD: games /storage/9C33-6BBD/Roms (18 games)", scrub("storage /storage/9C33-6BBD: games /storage/9C33-6BBD/Roms (18 games)"))
        // The card's title stays hidden.
        assertEquals("=== SET UP FROM SCRATCH on SD Card ((card)) as X ===", scrub("=== SET UP FROM SCRATCH on SD Card (9C33-6BBD) as X ==="))
    }

    // ---- 72f: C16 low space, C18 one Redream line, F3 artwork folder, F4 Daijisho, F5 NeoStation ----

    @Test fun c16_lowSpaceIsNeverRed() {
        // Rotate 72d run 2 line, and Android's own wording.
        assertTrue(Build72cRules.lowSpace("Not enough space on internal storage: 754 MB free, 438 MB needed"))
        assertTrue(Build72cRules.lowSpace("Failure [INSTALL_FAILED_INSUFFICIENT_STORAGE]"))
        assertFalse(Build72cRules.lowSpace("Failure [INSTALL_FAILED_INVALID_APK]")); assertFalse(Build72cRules.lowSpace(null))
        val line = Build72cRules.installNoSpace(754_000_000, 219_000_000)
        assertTrue(line, line.startsWith("Not enough space on internal storage: Android refused the install with 754 MB free"))
        assertTrue(line.contains("plus its own reserve")); assertTrue(Build72cRules.lowSpace(line))
        assertTrue(Build72cRules.lowSpaceTodo("Cocoon FE").startsWith("Free some space"))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertEquals(3, Regex.escape("Build72cRules.lowSpace(").toRegex().findAll(vm).count()) // downloaded, own APKs, download/exception
        assertTrue(vm.contains("Build72cRules.installNoSpace(free, size)"))
    }

    @Test fun c18_redreamHasOneByHandLine() {
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("!(it.byHand && it.packageName in ownLine)"))
        val one = com.example.sdcardautoloadforandroidsetup.data.TapScripts.REDREAM_BY_HAND
        assertTrue(one.startsWith("Redream is set up in Lite mode")); assertTrue(one.contains("Continue in Lite mode")); assertTrue(one.contains("Upgrade to Premium"))
    }

    @Test fun f3f4f5_smallLines() {
        assertEquals("/storage/9C33-6BBD/RGF Artwork", Build72cRules.artFolderShown("/storage/9C33-6BBD/RGF Artwork", "/x"))
        assertEquals("/storage/9C33-6BBD/ES-DE/downloaded_media", Build72cRules.artFolderShown("", "/storage/9C33-6BBD/ES-DE/downloaded_media"))
        assertEquals("ES-DE's artwork folder on the card (default)", Build72cRules.artFolderShown("", ""))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        assertTrue(src.resolve("com/example/sdcardautoloadforandroidsetup/ui/ArtworkScreen.kt").readText().contains("Build72cRules.artFolderShown(state.mediaFolder, art.dest)"))
        assertEquals("Daijishō: no games yet for: Arcade (MAME), Neo Geo, Sega CD (add games, then run Set Up again)",
            Build72cRules.daijishoEmpty(listOf("Arcade (MAME)", "Neo Geo", "Sega CD", "Neo Geo")))
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertFalse(taps.contains("empty.forEach { note(\"Daijisho: \$it"))
        assertEquals("NeoStation is reading the pictures; they appear in a minute or two", Build72cRules.NEOSTATION_READING)
        assertTrue(src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText().contains("Build72cRules.NEOSTATION_READING"))
    }

    // ---- Route #1 Console Launcher (AUTOMATION_QUEUE.md; dumps from maps/com.k2.consolelauncher, Rotate 8.9 + RP6 8.10) ----

    private fun cl(name: String): List<Pair<String, Int>> = Regex("<node [^>]*>").findAll(res("cl/$name").readText()).mapNotNull { m ->
        fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
        val t = a("text").ifBlank { a("content-desc") }.replace("&amp;", "&").replace("&apos;", "'")
        val top = Regex("bounds=\"\\[\\d+,(\\d+)\\]").find(m.value)?.groupValues?.get(1)?.toInt() ?: 0
        if (t.isBlank()) null else t to top
    }.toList()

    @Test fun cl_routeReplaysOnTheCrawl() {
        // First page: "Not right now" is there (never Set as default).
        val launch = cl("30-B-launch.xml").map { it.first }
        assertTrue(launch.contains("Make Console Launcher your home screen")); assertTrue(launch.contains("Not right now")); assertTrue(launch.contains("Set as default"))
        // Updates page: "Skip" twice (card button and footer chip): the TOPMOST is the card button.
        val skips = cl("31-B-after-keyA.xml").filter { it.first == "Skip" }
        assertTrue(skips.size >= 2); assertEquals(skips.minOf { it.second }, skips.first().second)
        // After the picker: "3837-6662 › ROMs" matches the folder line.
        assertTrue(cl("42-B-after-allow.xml").any { Regex(Build72cRules.clFolderRegex("ROMs")).containsMatchIn(it.first) })
        // All-files suggestions: only the non-games ones are taken out.
        val sugg = cl("06-where-games-state4-switch-removed.xml").map { it.first }
        assertFalse(sugg.filter { Build72cRules.clDropThis(it, "ROMs") }.any { it.endsWith("› ROMs") })
        assertTrue(sugg.any { Build72cRules.clDropThis(it, "ROMs") && it.contains("DolphinForHandheld") })
        // Proof line on the Library page.
        assertEquals(24 to 3470, cl("58-B-library-scroll1.xml").firstNotNullOf { Build72cRules.clCounts(it.first) })
        assertNull(Build72cRules.clCounts("3497 games · not scanned yet"))
        // Re-run: Home texts; 8.10's ES-DE art page has a Skip.
        assertTrue(cl("18-home.xml").any { Regex("^Android Games$|App Settings dock action").containsMatchIn(it.first) })
        val art = cl("810-esde-art.xml").map { it.first }
        assertTrue(art.contains("Bring your ES-DE art across")); assertTrue(art.contains("Skip"))
        assertTrue(Build72cRules.clHomeChooser("com.google.android.permissioncontroller", "x")); assertTrue(Build72cRules.clHomeChooser("android", "Default home app"))
        assertFalse(Build72cRules.clHomeChooser("com.k2.consolelauncher", "Skip"))
    }

    @Test fun cl_scriptNeverPressesTheTraps() {
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val CONSOLE_LAUNCHER_SETUP = Script(").substringBefore("private const val CL = ")
        for (never in listOf("Set as default", "^Log in", "^Sign in", "^Update$", "^Import$", "Give access")) assertFalse(never, s.contains("clTap(\"$never"))
        assertFalse(s.contains("Step.Press(")) // every press is clTap: page check first, topmost match, home-chooser trap after
        val tap = taps.substringAfter("private fun clTapOnce(regex: String, page: String): String? {").substringBefore("\n    }")
        assertTrue(tap.indexOf("TapHelper.sees(page, CL)") in 0 until tap.indexOf("TapHelper.tapAt("))
        assertTrue(tap.contains("minByOrNull { it.bounds.top }")); assertTrue(tap.contains("clHomeTrap()"))
        assertTrue(taps.contains("IISU_SETUP, PLAY_SETUP, CONSOLE_LAUNCHER_SETUP"))
        val app = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "consolelauncher" }
        assertFalse(app.optBoolean("byHand")); assertEquals("setup", app.getJSONArray("byHandLines").getJSONObject(0).getString("when"))
        assertTrue(app.getJSONArray("byHandLines").getJSONObject(0).getString("text").contains("never Set as default"))
    }

    // ---- Route #2 iiSU artwork link: the gamelist writer (merge + paths) and iiSU's status ----

    @Test fun f1_gamelistWriterPathsAndMerge() {
        val g = com.example.sdcardautoloadforandroidsetup.data.Gamelists
        // Paths: a game with a picture is listed ES-DE style ("./<file>"), any case, folder games and sub-folders too.
        val roms = listOf("Tetris (World).zip", "sub/Kirby (USA).gb", "Game.m3u", "No Picture.zip", "notes.txt")
        val pics = setOf("tetris (world)", "sub/Kirby (USA)", "Game")
        assertEquals(listOf("Game.m3u", "sub/Kirby (USA).gb", "Tetris (World).zip"), g.withPictures(roms, pics))
        val fresh = g.merge(null, listOf("A & B (USA).zip"))!!
        assertTrue(fresh.startsWith("<?xml version=\"1.0\"?>\n<gameList>\n"))
        assertTrue(fresh.contains("<path>./A &amp; B (USA).zip</path>")); assertTrue(fresh.contains("<name>A &amp; B (USA)</name>"))
        assertTrue(fresh.trimEnd().endsWith("</gameList>"))
        assertNull(g.merge(null, emptyList()))
        // Merge with the proven Classic file: existing entries kept byte for byte, only new ones added before </gameList>.
        val classic = res("iisuart/gb-gamelist.xml").readText()
        assertNull(g.merge(classic, listOf("Adventure Island (USA, Europe).zip", "Arcade Classic No. 1 - Asteroids & Missile Command (USA, Europe) (SGB Enhanced).zip")))
        val merged = g.merge(classic, listOf("Adventure Island (USA, Europe).zip", "Zelda (USA).gb"))!!
        assertTrue(merged.startsWith(classic.substring(0, classic.lastIndexOf("</gameList>"))))
        assertEquals(1, Regex.escape("<path>./Zelda (USA).gb</path>").toRegex().findAll(merged).count())
        assertEquals(1, Regex.escape("<path>./Adventure Island (USA, Europe).zip</path>").toRegex().findAll(merged).count())
        assertTrue(merged.trimEnd().endsWith("</gameList>"))
        // ES-DE's own file with its alternativeEmulator block: kept; a file that doesn't close its gameList is left alone.
        val esde = "<?xml version=\"1.0\"?>\n<alternativeEmulator>\n\t<label>FinalBurn Neo</label>\n</alternativeEmulator>\n<gameList>\n\t<game>\n\t\t<path>./sf2.zip</path>\n\t\t<name>Street Fighter II</name>\n\t\t<rating>0.9</rating>\n\t</game>\n</gameList>\n"
        val m2 = g.merge(esde, listOf("sf2.zip", "mslug.zip"))!!
        assertTrue(m2.contains("<label>FinalBurn Neo</label>")); assertTrue(m2.contains("<rating>0.9</rating>")); assertTrue(m2.contains("<path>./mslug.zip</path>"))
        assertEquals(1, Regex.escape("<path>./sf2.zip</path>").toRegex().findAll(m2).count())
        assertNull(g.merge("<gameList><game><path>./x.zip</path>", listOf("y.zip")))
        // The files on disk: games and pictures found by relative path without extension.
        val tmp = java.nio.file.Files.createTempDirectory("gl").toFile()
        File(tmp, "roms/sub").mkdirs(); File(tmp, "roms/Tetris (World).zip").writeText("x"); File(tmp, "roms/sub/Kirby (USA).gb").writeText("x"); File(tmp, "roms/.hidden").writeText("x")
        File(tmp, "media/covers/sub").mkdirs(); File(tmp, "media/covers/Tetris (World).png").writeText("x"); File(tmp, "media/covers/sub/Kirby (USA).jpg").writeText("x")
        assertEquals(listOf("sub/Kirby (USA).gb", "Tetris (World).zip"), g.withPictures(g.romFiles(File(tmp, "roms")), g.pictureStems(File(tmp, "media"))))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("writeArtGamelists(sd, dest)")); assertTrue(vm.substringAfter("private fun writeArtGamelists(").substringBefore("\n    }").contains("g.merge(if (xml.isFile) xml.readText() else null, list)"))
    }

    @Test fun f1_iisuStatusOnTheClassicDumps() {
        fun texts(n: String) = Regex("<node [^>]*>").findAll(res("iisuart/$n").readText()).map { m -> Regex(" text=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty().replace("&#10;", "\n") }.filter { it.isNotBlank() }.toList()
        assertEquals("Linked: /storage/emulated/0/RGF Artwork (ES-DE Fully Linked)", Build72cRules.iisuArtStatus(texts("40-after-reload.xml")))
        assertEquals("", Build72cRules.iisuArtStatus(texts("70-status-no-gamelists.xml"))) // no gamelists = a failure with its reason
        assertTrue(Build72cRules.iisuArtStatus(texts("81-rerun-reload.xml"))!!.contains("Synced 50/77 ROMs from ES-DE"))
        assertNull(Build72cRules.iisuArtStatus(listOf("Reload ES-DE folder")))
        assertEquals("", Build72cRules.iisuArtStatus(listOf("Synced 0/77 ROMs from ES-DE")))
        // Re-run: already linked to the artwork root (with or without its second line) = Reload only.
        val linked = Regex(Build72cRules.iisuLinkedRegex("RGF Artwork"), RegexOption.IGNORE_CASE)
        assertTrue(texts("80-rerun-esde-meta.xml").any { linked.containsMatchIn(it) })
        assertTrue(texts("81-rerun-reload.xml").any { linked.containsMatchIn(it) })
        assertFalse(linked.containsMatchIn("Linked: /storage/emulated/0/RGF Artwork Old"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("fun iisuArt(root: java.io.File)").substringBefore("private fun iisuArtProof")
        assertFalse(s.contains("Clear all downloaded media")); assertFalse(s.contains("tapLabel(\"^Unlink"))
    }

    // ---- Route #3 Pegasus: the metafile writer and the launch table, against the file proven on the Rotate ----

    private fun pegBlocks(text: String): Map<String, String> = text.split(Regex("\n(?=collection: )")).filter { it.startsWith("collection: ") || it.contains("\ncollection: ") }
        .map { it.substringAfter("collection: ").let { b -> "collection: $b" } }
        .associateBy { Regex("(?m)^shortname: (\\S+)").find(it)!!.groupValues[1] }

    @Test fun pegasus_launchTableMatchesTheProvenFile() {
        val pm = com.example.sdcardautoloadforandroidsetup.data.PegasusMeta
        val proven = pegBlocks(res("pegasus-rotate.metadata.txt").readText())
        assertEquals(25, proven.size)
        val short = mapOf("3ds" to "n3ds", "atarilynx" to "lynx", "pico-8" to "pico8", "fbneo" to "arcade")
        val cores = com.example.sdcardautoloadforandroidsetup.data.CoreRules.coresFor(setOf("lynx", "cps1", "cps2", "cps3")).toSet()
        // The Rotate as it was: these standalones installed and set up (Redream by hand, so Flycast for Dreamcast), RetroArch for the rest.
        val installed = setOf("org.azahar_emu.azahar", "com.flycast.emulator", "org.dolphinemu.dolphinemu", "org.mupen64plusae.v3.fzurita.pro", "me.magnum.melonds",
            "io.wip.pico8", "xyz.aethersx2.android", "org.ppsspp.ppsspp", "com.github.stenzek.duckstation", "info.cemu.cemu", "com.retroarch.aarch64")
        for ((sn, block) in proven) {
            val system = short[sn] ?: sn
            val l = pm.launchFor(system, { it in installed }, cores) ?: error("no launch for $system")
            val dir = Regex("(?m)^directories: (.+)$").find(block)!!.groupValues[1]
            val ours = pm.block(com.example.sdcardautoloadforandroidsetup.data.PegasusMeta.Collection(system, dir, l))
            // Same start command, line for line (the part from "launch:"), same extensions and folder.
            assertEquals(system, block.substringAfter("launch: am start").trim(), ours.substringAfter("launch: am start").trim())
            assertEquals(system, Regex("(?m)^extensions: (.+)$").find(block)!!.groupValues[1], Regex("(?m)^extensions: (.+)$").find(ours)!!.groupValues[1])
            assertTrue(system, ours.contains("directories: $dir\n"))
        }
        // RGF's own core list covers every RetroArch line used there.
        for (c in listOf("fbneo", "gambatte", "mgba", "nestopia", "snes9x", "mame2003_plus", "handy", "mednafen_saturn", "mednafen_vb")) assertTrue(c, c in cores)
    }

    @Test fun pegasus_choosesWhatRgfSetUpAndProvesTheRead() {
        val pm = com.example.sdcardautoloadforandroidsetup.data.PegasusMeta
        // A standalone that failed this run (not usable) falls back to RetroArch when its core is installed, else no collection.
        assertEquals("com.retroarch.aarch64", pm.launchFor("nds", { it == "com.retroarch.aarch64" }, setOf("melonds"))!!.pkg)
        assertNull(pm.launchFor("nds", { it == "com.retroarch.aarch64" }, emptySet()))
        assertNull(pm.launchFor("ps3", { true }, setOf("x")))
        assertEquals("me.magnum.melonds", pm.launchFor("nds", { true }, setOf("melonds"))!!.pkg)
        val cols = listOf(com.example.sdcardautoloadforandroidsetup.data.PegasusMeta.Collection("psx", "/storage/3837-6662/ROMs/Psx", pm.STANDALONE.getValue("psx")[0]),
            com.example.sdcardautoloadforandroidsetup.data.PegasusMeta.Collection("gba", "/storage/3837-6662/ROMs/gba", pm.retroArch("mGBA", "mgba")))
        val f = pm.file(cols)
        assertTrue(f.startsWith("# Written by RGF Setup")); assertTrue(f.contains("directories: /storage/3837-6662/ROMs/Psx\n")) // the name as on disk
        assertEquals("Pegasus: 2 systems listed (launch lines for DuckStation: psx; mGBA: gba)", pm.resultLine(cols))
        val log = res("pegasus-lastrun.log").readText()
        assertTrue(pm.readByPegasus(log)); assertNull(pm.complaint(log))
        assertFalse(pm.readByPegasus("2026-11-28T17:00:00 [i] Pegasus Metafiles: Finished searching in 10ms"))
        assertEquals("[w] bad line in rgf.metadata.pegasus.txt", pm.complaint("x\n[w] bad line in rgf.metadata.pegasus.txt\n"))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val fn = vm.substringAfter("private fun pegasusMeta(sdRoot: File) {").substringBefore("\n    }\n")
        assertTrue(fn.contains("chmod 666")); assertTrue(fn.contains("resolve-activity")); assertFalse(fn.contains("tapLabel")); assertFalse(fn.contains("keyevent"))
        val app = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "pegasus" }
        assertFalse(app.optBoolean("byHand")); assertTrue(app.optBoolean("grantAllFiles"))
        assertEquals("Try one game per system in Pegasus; tell us if one doesn't start.", app.getJSONArray("byHandLines").getJSONObject(0).getString("text"))
    }

    // ---- Dot-files are never games or system folders (a 28-byte ROMs/ps3/.nomedia was handed to RPCSX as a game) ----

    @Test fun dotFilesAreNeverGames() {
        val rf = com.example.sdcardautoloadforandroidsetup.data.RomFolders
        val root = java.nio.file.Files.createTempDirectory("dot").toFile()
        val ps3 = File(root, "ROMs/ps3").apply { mkdirs() }
        File(ps3, ".nomedia").writeText("x".repeat(28)); File(ps3, "Game.iso").writeText("x"); File(root, "ROMs/.ps3").mkdirs()
        assertTrue(rf.hidden(".nomedia")); assertFalse(rf.hidden("Game.iso"))
        assertEquals(listOf("Game.iso"), rf.gameFiles(ps3).map { it.name })
        assertEquals(1, rf.gameCount(ps3))
        assertFalse(rf.matches(".ps3", "ps3")); assertTrue(rf.matches("ps3", "ps3"))
        assertEquals("ps3", rf.findIn(root.path, "ps3")!!.name) // never the dot-folder
        val fm = com.example.sdcardautoloadforandroidsetup.data.FolderMap
        assertNull(fm.existingName(listOf(".ps3"), "ps3"))
        val g = com.example.sdcardautoloadforandroidsetup.data.Gamelists
        assertEquals(listOf("Game.iso"), g.romFiles(ps3))
        assertEquals(listOf("Game"), com.example.sdcardautoloadforandroidsetup.data.ArtScan.games(ps3, "ps3").map { it.stem })
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(taps.contains("gopherGame(pad: Pad): java.io.File? = RomFolders.gameFiles(")); assertTrue(taps.contains("azaharGame(pad: Pad): java.io.File? = RomFolders.gameFiles("))
    }

    @Test fun gopherAndScummvmByHandText() {
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("id") }
        assertEquals("Gopher64 has no game library: open Gopher64, press Open ROM and pick a game file in your n64 folder (it starts at once). Games you've played appear under Recent ROMs. It needs Android 13 or newer.",
            apps.getValue("gopher64").getJSONArray("byHandText").getString(0))
        val s = apps.getValue("scummvm")
        assertTrue(s.optBoolean("byHand")); assertTrue(s.optBoolean("grantAllFiles"))
        assertEquals("Open ScummVM > OK > Add Game > double-tap <Add a new folder> > your scummvm folder > Use this folder > Allow > Mass Add > Yes > Choose > OK", s.getJSONArray("byHandText").getString(0))
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.FolderMap.systemsFor(listOf("org.scummvm.scummvm")).contains("scummvm")) // its folder is made
    }

    // ---- 72g: CL-72f (Console Launcher 8.10, Rotate) and Pegasus-72f ----

    private fun cl810(name: String): List<Pair<String, Int>> = Regex("<node [^>]*>").findAll(res("cl810/$name").readText()).mapNotNull { m ->
        fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
        val t = a("text").ifBlank { a("content-desc") }.replace("&amp;", "&").replace("&apos;", "'")
        val b = Regex("bounds=\"\\[\\d+,(\\d+)\\]\\[\\d+,(\\d+)\\]").find(m.value)
        if (t.isBlank() || b == null) null else t to (b.groupValues[1].toInt() + b.groupValues[2].toInt()) / 2
    }.toList()

    @Test fun cl72f_libraryProofAndSuggestionList() {
        // Proof from Library's GAME FOLDERS line (first run 18 and re-run 22): 3497 games, no press needed.
        assertEquals(3497, Build72cRules.clFolderGames(cl810("18-library-page.xml").map { it.first }, "ROMs"))
        assertEquals(3497, Build72cRules.clFolderGames(cl810("22-rerun-library.xml").map { it.first }, "ROMs"))
        assertNull(Build72cRules.clFolderGames(cl810("19-library-count.xml").map { it.first }, "ROMs")) // scrolled past it: not read = not checked
        assertNull(Build72cRules.clFolderGames(listOf("Remove SD card › ROMs", "12 games"), "ROMs"))
        // Suggestions: only the first is in view at 720 px; further down after scrolling; the games folder is never taken out.
        val first = cl810("06-where-games.xml")
        val top = first.first { it.first == "Found on this device" }.second; val bottom = first.filter { it.first == "Next" }.minOf { it.second }
        assertTrue(first.filter { Build72cRules.clDropThis(it.first, "ROMs") && Build72cRules.inBand(it.second, top, bottom) }.isEmpty()) // must scroll
        val later = cl810("06-where-games-scroll5.xml").filter { Build72cRules.clDropThis(it.first, "ROMs") }.map { it.first }
        assertTrue(later.any { it.contains("mmjr-revamp/Wii") || it.contains("RetroArch/info") })
        assertFalse(cl810("06-where-games-scroll3.xml").any { Build72cRules.clDropThis(it.first, "ROMs") && it.first.endsWith("› ROMs") })
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val CONSOLE_LAUNCHER_SETUP = Script(").substringBefore("private const val CL = ")
        assertFalse(s.contains("Step.Find(")) // Find presses the row it finds
        assertFalse(s.contains("already set up (it opens on its Home)"))
        assertTrue(s.indexOf("Step.Do { clProof(clName) }") > s.lastIndexOf("Step.WaitFor(home, 15_000)"))
        val keep = taps.substringAfter("private fun clKeepOnly(").substringBefore("\n    }\n")
        assertTrue(keep.contains("MainScreen.input(\"swipe")); assertTrue(keep.contains("Build72cRules.inBand("))
        val proof = taps.substringAfter("private fun clProof(folder: String): String? {").substringBefore("\n    }\n")
        assertTrue(proof.contains("return null.also")) // not read = not checked, never "done"
    }

    @Test fun pegasus72f_componentsAndFolderModes() {
        for (l in res("pegasus-72f-resolve-brief.txt").readLines().filter { it.contains(" => ") }) {
            val (asked, got) = l.split(" => ").map { it.trim() }
            assertTrue(l, Build72cRules.sameComponent(got, asked))
        }
        assertFalse(Build72cRules.sameComponent("com.a/.X", "com.b/com.a.X")); assertFalse(Build72cRules.sameComponent("", "a/b"))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val fn = vm.substringAfter("private fun pegasusMeta(sdRoot: File) {").substringBefore("\n    }\n")
        assertTrue(fn.contains("chmod 2777")); assertTrue(fn.contains("Build72cRules.sameComponent("))
        assertTrue(fn.contains("not listed (no emulator here)")); assertFalse(fn.contains("didn't resolve to that app\", true)")) // never red for an installed app
        assertTrue(fn.indexOf("chmod 2777") < fn.indexOf("access.writeBytes(file"))
    }

    // ---- Route: Swiff first-run pages (maps/io.navivani.swiff/crawl-1.4.1-rotate; only Swiff's own nodes kept in the copies) ----

    @Test fun swiff_routeReplaysAndNeverPressesTheTraps() {
        fun t(n: String) = Regex("<node [^>]*>").findAll(res("swiff/$n").readText()).map { m ->
            fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
            a("text").ifBlank { a("content-desc") } }.filter { it.isNotBlank() }.toList()
        assertTrue(t("01-launch.xml").containsAll(listOf("Welcome to", "Next")))
        for ((n, title) in listOf("02-after-Next.xml" to "Extra permissions", "03-after-Next.xml" to "Flashpoint database", "04-after-Next.xml" to "Newgrounds integration",
                "05-after-Next.xml" to "Join our community")) { assertTrue(n, t(n).contains(title)); assertTrue(n, t(n).contains("Next")) }
        assertTrue(t("06-after-Next.xml").containsAll(listOf("Discover features", "Finish")))
        assertTrue(t("07-after-Finish.xml").containsAll(listOf("Thank you for using Swiff!", "Close")))
        assertTrue(t("11-rerun.xml").contains("Thank you for using Swiff!")) // every start
        assertTrue(t("08-home.xml").any { it.startsWith("Initialize the Flashpoint database") })
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val SWIFF_SETUP = Script(").substringBefore("private const val SWIFF = ")
        for (never in listOf("Share", "Ko-Fi", "Login with Newgrounds", "Download the metadata", "Discord", "Ask for tip")) assertFalse(never, s.contains("pageTap(SWIFF, \"^$never"))
        assertFalse(s.contains("Step.Press(")); assertTrue(taps.contains("CONSOLE_LAUNCHER_SETUP, SWIFF_SETUP"))
        val app = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "swiff" }
        assertFalse(app.optBoolean("byHand"))
        assertEquals("Download the Flashpoint database in Swiff only if you want it.", app.getJSONArray("byHandLines").getJSONObject(0).getString("text"))
    }

    // ---- C17 Eden: "No files were found" with no Switch games is an info line ----

    @Test fun c17_edenNoGamesIsNotAnError() {
        val root = java.nio.file.Files.createTempDirectory("c17").toFile()
        val sw = File(root, "ROMs/Switch").apply { mkdirs() }
        File(sw, ".nomedia").writeText("x"); File(sw, "keys.txt").writeText("x"); File(sw, "firmware.zip").writeText("x")
        assertEquals(0, Build72cRules.switchGameCount(sw)) // the Rotate: keys/firmware only
        File(sw, "sub").mkdirs(); File(sw, "sub/Game [0100].nsp").writeText("x"); File(sw, "Other.XCI").writeText("x")
        File(sw, ".hidden").mkdirs(); File(sw, ".hidden/Ghost.nsp").writeText("x")
        assertEquals(2, Build72cRules.switchGameCount(sw)) // recursive, any case, dot-folders skipped
        assertEquals(0, Build72cRules.switchGameCount(null))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val c = taps.substringAfter("Build 72c C17").substringBefore("else if (deepScan)")
        assertTrue(c.contains("if (n == 0) note(\"\$app: no Switch games in \$where yet\", problem = false)"))
        assertTrue(c.contains("dir?.absolutePath")) // a /storage/<id>/ path: the storage id stays in the logs
        assertEquals("Eden: no Switch games in /storage/9C33-6BBD/Roms/Switch yet",
            com.example.sdcardautoloadforandroidsetup.data.Build72bRules.let { r -> r.restorePicked(r.protectPicked("Eden: no Switch games in /storage/9C33-6BBD/Roms/Switch yet").replace(Regex("(?i)\\b[0-9a-f]{4}-[0-9a-f]{4}\\b"), "(card)")) })
    }

    // ---- RPCSX firmware: fw.json, the compile notification, a compile cut short ----

    @Test fun rpcsx_firmwareAndCompile() {
        assertEquals("4.92", Build72cRules.rpcsxFirmware("{\"version\":\"4.92\",\"status\":\"Installed\"}"))
        assertNull(Build72cRules.rpcsxFirmware("{\"version\":\"4.92\",\"status\":\"Installing\"}")); assertNull(Build72cRules.rpcsxFirmware(""))
        val dump = "NotificationRecord(0x1: pkg=com.other ...)\n  android.text=Something\nNotificationRecord(0x2: pkg=net.rpcsx user=UserHandle{0} id=1)\n" +
            "      android.title=String (Firmware Installation)\n      android.text=String (Progress: file 68 of 142, module 77 of 85 (6m remaining))\n"
        assertEquals("Progress: file 68 of 142, module 77 of 85 (6m remaining)", Build72cRules.rpcsxProgress(dump))
        assertEquals("", Build72cRules.rpcsxProgress("NotificationRecord(0x1: pkg=com.other)\n  android.text=String (Progress: file 1 of 2)"))
        // The proven complete log: 168 modules and the unmount lines; a cut compile has fewer and no unmount.
        val full = File(System.getProperty("user.home") + "/GoldenCardBuild/maps/net.rpcsx/crawl-20250425-classic/settings/RPCSX.passB-complete.log")
        if (full.isFile) { val t = full.readText(); assertEquals(168, Build72cRules.rpcsxCompiled(t)); assertFalse(Build72cRules.rpcsxCompileCut("", t)) }
        val cut = (1..40).joinToString("\n") { "PPU: LLVM: Compiled module m$it.obj" }
        assertTrue(Build72cRules.rpcsxCompileCut("", cut)); assertFalse(Build72cRules.rpcsxCompileCut("Progress: file 3 of 142", cut))
        assertFalse(Build72cRules.rpcsxCompileCut("", ""))
        assertTrue(Build72cRules.rpcsxStillPreparing("Progress: file 68 of 142").contains("leave it open"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // Never force-stopped while compiling: at the next app, at its own end, and when opened again.
        assertTrue(taps.contains("keepOpen + keepRunning")); assertTrue(taps.contains("if (script.packageName !in keepRunning) ShizukuShell.run(\"am force-stop"))
        assertTrue(taps.contains("if (!(script.packageName == RPCSX && rpcsxNotification().isNotEmpty()))"))
        assertTrue(taps.contains("SWIFF_SETUP, RPCSX_FIRMWARE)"))
        val app = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("id") == "rpcsx" }
        assertFalse(app.optBoolean("byHand")); assertTrue(app.getJSONArray("byHandLines").getJSONObject(0).getString("text").startsWith("RPCSX games: RPCSX copies each PS3 game"))
    }

    // ---- C13 Mupen64Plus FZ Pro: Google Play's buy page is checked first; nothing pressed (Classic crawl, Play nodes only) ----

    @Test fun c13_mupenPlayWallFirst() {
        fun t(n: String) = Regex("<node [^>]*>").findAll(res("mupen/$n").readText()).map { m ->
            fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
            a("text").ifBlank { a("content-desc") } }.filter { it.isNotBlank() }.toList()
        val focus = "  mCurrentFocus=Window{1 u0 com.android.vending/com.google.android.finsky.activities.MainActivity}"
        assertTrue(Build72cRules.playWall(focus, t("01-launch.xml")))
        assertFalse(Build72cRules.playWall("  mCurrentFocus=Window{1 u0 org.mupen64plusae.v3.fzurita.pro/paulscode.android.mupen64plusae.GalleryActivity}", t("01-launch.xml")))
        assertFalse(Build72cRules.playWall(focus, listOf("Top charts", "Kids")))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("fun mupenDefaults(pkg: String, shortSide: Int) = Script(").substringBefore("@Volatile var mupenSet").let { it }
        val body = taps.substringAfter("fun mupenDefaults(pkg: String, shortSide: Int)").substringBefore("val YABA_SETUP")
        assertTrue(body.indexOf("playWallCheck(pkg, ") in 0 until body.indexOf("page(\"Settings\", \"Input\")"))
        val wall = taps.substringAfter("private fun playWallCheck(pkg: String, app: String): String? {").substringBefore("\n    }\n")
        assertFalse(wall.contains("press(")); assertFalse(wall.contains("tapAt(")); assertFalse(wall.contains("Buy game\", ")) // never Buy
        assertTrue(wall.contains("am force-stop \$pkg")); assertTrue(wall.contains("problem = false"))
    }

    // ---- F2 Cocoon ES-DE link, C16 pre-check, melonDS BIOS row (Cocoon 3.11 Rotate dumps, melonDS Duo dumps; own nodes only) ----

    private fun own(path: String) = Regex("<node [^>]*>").findAll(res(path).readText()).map { m ->
        fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
        a("text").ifBlank { a("content-desc") }.replace("&amp;", "&") }.filter { it.isNotBlank() }.toList()

    @Test fun f2_cocoonEsdeLink() {
        assertTrue(own("cocoon/35-start-menu.xml").contains("Cocoon Settings"))
        assertTrue(own("cocoon/37-settings-list.xml").contains("Library & data"))
        assertTrue(own("cocoon/38-library-data.xml").contains("ES-DE Integration"))
        val box = own("cocoon/39-esde-integration.xml")
        assertTrue(box.count { it == "ES-DE Folder" } >= 2); assertTrue(box.contains("Not Selected")) // heading + row: the row is the lower one
        assertTrue(own("cocoon/45-esde-s4.xml").contains("Folder selected: ES-DE")); assertTrue(own("cocoon/45-esde-s4.xml").contains("Save & Resync"))
        assertEquals(332, own("cocoon/46-resync.xml").firstNotNullOf { Build72cRules.cocoonSynced(it) })
        assertNull(Build72cRules.cocoonSynced("Save & Resync"))
        assertEquals(173, Build72cRules.cocoonScrapeGames("[x] mutation.complete operation=apply-game-scrape-batch command=a games=12\n[y] mutation.complete operation=apply-game-scrape-batch command=b games=173\n"))
        assertNull(Build72cRules.cocoonScrapeGames("nothing"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("fun cocoonArt(root: java.io.File)").substringBefore("private const val COCOON = ")
        for (never in listOf("Unlink", "Clear Downloaded Media", "Update", "Import Metadata Only")) assertFalse(never, s.contains("\"^$never"))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("ArtFront(COCOON_PKG, \"Cocoon\""))
    }

    @Test fun c16_spaceBeforeInstall_and_melonBiosRow() {
        val mb = 1024L * 1024
        assertFalse(Build72cRules.spaceForInstall(754_000_000L, 219_000_000L)) // the Rotate's refusal
        assertTrue(Build72cRules.spaceForInstall(1_241_000_000L, 218_000_000L)) // proven install afterwards
        assertTrue(Build72cRules.spaceForInstall(500 * mb + 2 * 10 * mb, 10 * mb))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val inst = vm.substringAfter("private suspend fun installApk(apk: ApkInfo, shizuku: Boolean): String? {").substringBefore("val inPhase = installPhase")
        assertTrue(inst.contains("Build72cRules.spaceForInstall(free, size, data)")); assertTrue(inst.contains("Build72cRules.installNoSpace(free, size, data)"))
        assertEquals("/storage/emulated/0/ROMs/bios", Build72cRules.melonBiosValue(own("melon/bios-set.xml")))
        assertEquals("Not set", Build72cRules.melonBiosValue(own("melon/bios-not-set.xml")))
        assertTrue(Build72cRules.melonBiosSet("/storage/emulated/0/ROMs/bios")); assertFalse(Build72cRules.melonBiosSet("Not set")); assertFalse(Build72cRules.melonBiosSet(null))
    }

    // ---- 72g Classic: RPCSX killed at "file 0 of 142"; done markers vs pm clear ----

    @Test fun rpcsx72g_neverPreparedFromFwJsonAlone() {
        val starting = "·! 0:00:01 {rpcsx} Compiling PPU Modules... file 0 of 142"
        assertTrue(Build72cRules.rpcsxCompileStarted("", starting)); assertFalse(Build72cRules.rpcsxCompileDone("", starting))
        assertTrue(Build72cRules.rpcsxCompileCut("", starting)) // a re-run that finds this (no notification): re-pick the PUP
        assertFalse(Build72cRules.rpcsxCompileDone("Progress: file 3 of 142", (1..168).joinToString("\n") { "Compiled module m$it" }))
        assertTrue(Build72cRules.rpcsxCompileDone("", (1..168).joinToString("\n") { "Compiled module m$it" }))
        assertFalse(Build72cRules.rpcsxCompileStarted("", ""))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val st = taps.substringAfter("private fun rpcsxState(): String? {").substringBefore("\n    }\n")
        assertTrue(st.trimStart().startsWith("keepRunning += RPCSX")) // never force-stopped after the firmware step
        assertTrue(st.indexOf("rpcsxCompileDone(progress, log) -> note(\"RPCSX: firmware \$ver installed and prepared") > 0)
        assertFalse(st.contains("installed and prepared (fw.json read back)"))
        val s = taps.substringAfter("val RPCSX_FIRMWARE = Script(").substringBefore("private const val RPCSX = ")
        assertTrue(s.contains("if (!rpcsxJustInstalled && Build72cRules.rpcsxCompileCut("))
    }

    @Test fun doneMarkersNeedTheAppsData() {
        assertEquals(listOf("Android/data/com.iisulauncher/files", "Android/media/com.iisulauncher"), Build72cRules.stateCandidates("com.iisulauncher"))
        assertTrue(Build72cRules.stateKept(setOf("Android/media/com.iisulauncher"), setOf("Android/media/com.iisulauncher", "x")))
        assertFalse(Build72cRules.stateKept(setOf("Android/media/com.iisulauncher"), emptySet())) // pm clear removed it: set up again
        assertTrue(Build72cRules.stateKept(emptySet(), emptySet()))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("prefs.getLong(doneKey, -1L) == inst && appStateKept(pkg, doneKey)"))
        assertTrue(vm.contains(".putStringSet(\"state_\$doneKey\", appStatePaths(pkg))"))
    }

    // ---- CL-classic: two-pane Settings (Classic 1240x1080, 8.9) and "not scanned yet" ----

    @Test fun clClassic_railAndScan() {
        fun nodes(n: String) = Regex("<node [^>]*>").findAll(res("clclassic/$n").readText()).mapNotNull { m ->
            fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
            val b = Regex("bounds=\"\\[(\\d+),\\d+\\]\\[(\\d+),\\d+\\]").find(m.value) ?: return@mapNotNull null
            Triple(a("text").ifBlank { a("content-desc") }, b.groupValues[1].toInt(), b.groupValues[2].toInt()) }.filter { it.first.isNotBlank() }.toList()
        val settings = nodes("02-settings.xml")
        assertFalse(settings.any { it.first == "Library" }) // below the rail's fold
        val general = settings.first { it.first == "General" }
        assertEquals(104, Build72cRules.clRailX(general.second, general.third, 1240)) // the investigator's swipe x
        assertNull(Build72cRules.clRailX(0, 700, 720)) // one full-width list (Rotate): the row finder as before
        assertTrue(nodes("04-swipe-rail.xml").any { it.first == "Library" })
        val lib = nodes("05-library.xml").map { it.first }
        assertEquals(false, Build72cRules.clScanned(lib, "ROMs")) // "52 games · not scanned yet"
        assertEquals(52, Build72cRules.clFolderGames(lib, "ROMs"))
        assertEquals(true, Build72cRules.clScanned(listOf("Internal storage › ROMs", "52 games"), "ROMs"))
        assertNull(Build72cRules.clScanned(listOf("Library"), "ROMs"))
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val s = taps.substringAfter("val CONSOLE_LAUNCHER_SETUP = Script(").substringBefore("private const val CL = ")
        assertTrue(s.indexOf("clFindLibrary()") in 0 until s.indexOf("clTap(\"^Library$\", \"^Settings$\")"))
        assertTrue(s.indexOf("clScan(clName)") in 0 until s.indexOf("clProof(clName)"))
    }

    // ---- DuckStation on the Classic (1240 px): the App Settings tab strip is scrolled to reach "Game List" ----

    @Test fun duckstation_tabStripOnWideScreens() {
        fun nodes(n: String) = Regex("<node [^>]*>").findAll(res("duck/$n").readText()).map { m ->
            fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
            val b = Regex("bounds=\"\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]").find(m.value)!!.groupValues.drop(1).map { it.toInt() }
            Triple(a("text"), a("class"), b) to (a("scrollable") == "true") }.toList()
        val first = nodes("04-app-settings.xml")
        assertFalse(first.any { it.first.first == "Game List" }) // not on screen, not in the tree
        val strips = first.filter { (t, scroll) -> scroll && Build72cRules.isTabStrip(t.second, t.third[2] - t.third[0], t.third[3] - t.third[1], t.third[1], 1240, 1080) }
        assertEquals(listOf("android.widget.HorizontalScrollView"), strips.map { it.first.second }) // never the pages below it
        assertTrue(nodes("06-tabs-swiped2.xml").any { it.first.first == "Game List" }) // after two strip swipes
        val helper = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapHelperService.kt").readText()
        val tab = helper.substringAfter("fun pressTab(label: String, pkg: String? = null): Boolean {").substringBefore("private fun tabStrip(")
        assertTrue(tab.contains("val scroller = bar ?: tabStrip(pkg) ?: return false")); assertTrue(tab.contains("swipe"))
    }

    // ---- Rotate 72g: by-hand fallback lines only when the automatic setup didn't finish ----

    @Test fun byHandFallbackOnlyWhenNotFinished() {
        val ok = RunResult("Swiff", "io.navivani.swiff", "setup", RunStatus.CHECKED)
        assertFalse(ByHandRules.shown("setup", "io.navivani.swiff", listOf(ok), false, false, false))
        for (st in listOf(RunStatus.SKIPPED, RunStatus.FAILED, RunStatus.NOT_CHECKED))
            assertTrue(st.name, ByHandRules.shown("setup", "io.navivani.swiff", listOf(ok.copy(status = st)), false, false, false))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("RunStatus.valueOf(r72.partStatus(check?.verdict?.name,") && vm.contains("pkg in taps.proven, notes, pkg == GOPHER64))")) // 72o
        assertTrue(vm.contains("TapScripts.proven.clear()"))
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        for (p in listOf("proven += SWIFF", "proven += CL", "proven += RPCSX")) assertTrue(p, taps.contains(p))
        // Each app that moved to automatic keeps its fallback as a "setup" line (hidden once that part is checked or done).
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("id") }
        for (id in listOf("swiff", "consolelauncher", "pegasus", "play", "rpcsx")) {
            val lines = apps.getValue(id).getJSONArray("byHandLines").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
            assertTrue(id, lines.any { it.getString("when") == "setup" })
        }
    }

    @Test fun shellWritesEndUpWritableByTheApp() {
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        // Folders the shell made, deepest first (as missingDirs lists them): the app's own Android/data/<pkg>(/files) stay as Android made them.
        val made = listOf(
            "/storage/emulated/0/Android/data/org.vita3k.emulator/files/vita3k/config",
            "/storage/emulated/0/Android/data/org.vita3k.emulator/files/vita3k",
            "/storage/emulated/0/Android/data/org.vita3k.emulator/files",
            "/storage/emulated/0/Android/data/org.vita3k.emulator",
            "/storage/emulated/0/Android/obb/x.y",
            "/storage/emulated/0/Android/media/x.y/files/",
            "/storage/emulated/0/Android/data",
            "/storage/emulated/0/pegasus-frontend/metafiles",
            "/storage/emulated/0/pegasus-frontend",
            "/sdcard/Vita3K")
        assertEquals(listOf(
            "/storage/emulated/0/Android/data/org.vita3k.emulator/files/vita3k/config",
            "/storage/emulated/0/Android/data/org.vita3k.emulator/files/vita3k",
            "/storage/emulated/0/pegasus-frontend/metafiles",
            "/storage/emulated/0/pegasus-frontend",
            "/sdcard/Vita3K"), r.dirsToOpen(made))
        assertEquals(emptyList<String>(), r.dirsToOpen(emptyList()))
        // Every shell write path opens what it writes: StorageAccess.write (cfg/ini/yml/json/keys/metafiles/gamelists), mkdirs, ES-DE theme, firmware copies.
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val sa = src.resolve("com/example/sdcardautoloadforandroidsetup/data/StorageAccess.kt").readText()
        assertTrue(sa.contains("val made = missingDirs(parent)") && sa.contains("makeAppWritable(dest, made)"))
        assertTrue(sa.contains("chmod 666") && sa.contains("chmod 2777") && sa.contains("-type f -exec chmod 666"))
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("access.mkdirsForApp(themes)") && vm.contains("access.openTree(target)"))
        assertEquals(2, Regex("""cp \$\{ShizukuShell\.q\(a\.absolutePath\)\} \$\{ShizukuShell\.q\(b\.absolutePath\)\} && \{ chmod 666""").findAll(vm).count())
        assertTrue(vm.contains("access.mkdirsForApp(cfg.parentFile!!)") && vm.contains("access.mkdirsForApp(file.parentFile!!)"))
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(taps.contains("mkdirsForApp(java.io.File(\"/sdcard/Android/data/\$pkg/files/yabause/bios\"))"))
        // No other direct shell mkdir into an app's folder is left (RGF's own Download/tap crawl folder is the one exception).
        val bare = Regex("""ShizukuShell\.run\("mkdir -p [^"]*"\)""").findAll(vm + taps).map { it.value }.toList()
        assertEquals(listOf("ShizukuShell.run(\"mkdir -p \$dir\")"), bare)
    }

    @Test fun cl810Classic_scanProof() {
        // Classic, 8.10 (crawl-2.0.0-beta.8.10-classic): Library "not scanned yet" > Scan now > "Finished generating platforms" > OK > scanned.
        fun texts(n: String) = Regex(" text=\"([^\"]*)\"").findAll(res("cl810classic/$n").readText())
            .map { it.groupValues[1].replace("&#10;", "\n").replace("&quot;", "\"").replace("&amp;", "&").trim() }.filter { it.isNotEmpty() }.toList()
        val before = texts("21-library.xml")
        assertEquals(false, Build72cRules.clScanned(before, "ROMs")) // the only case Scan now is pressed
        assertTrue(before.contains("Scan now"))
        assertNull(before.firstNotNullOfOrNull { Build72cRules.clScanResult(it) })
        val box = texts("22-scan.xml")
        assertTrue(box.contains("Creating Platforms") && box.contains("OK"))
        assertEquals(13 to 52, box.firstNotNullOfOrNull { Build72cRules.clScanResult(it) })
        assertNull(Build72cRules.clScanResult("Found platform: Sony PSP/psp"))
        val after = texts("23-library-after-scan.xml")
        assertEquals(true, Build72cRules.clScanned(after, "ROMs")) // "52 games · scanned 0 minutes ago": a re-run never presses it again
        assertEquals(52, Build72cRules.clFolderGames(after, "ROMs"))
        // 8.10's wizard shows the picked storage as "Picked / primary › ROMs": the folder check still matches it.
        val picked = texts("12-picked.xml")
        assertTrue(picked.contains("Picked") && picked.any { Regex(Build72cRules.clFolderRegex("ROMs")).containsMatchIn(it) })
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText().substringAfter("private fun clScan(").substringBefore("\n    }")
        assertTrue(taps.contains("clTap(\"^OK\$\", \"^Creating Platforms\$\")") && taps.contains("Finished generating platforms. Platforms: "))
        assertTrue(taps.indexOf("clScanned(texts(), folder) != false) return null") < taps.indexOf("Scan now"))
    }

    @Test fun doneMarkersNeedTheAppsOwnProof() {
        val r = Build72cRules
        // Classic 72i after pm clear, markers from older builds (no folders recorded):
        assertEquals(false, r.dataProof("net.rpcsx", "tapdone_net.rpcsx", "", emptyList(), emptyList(), true)) // no fw.json
        assertEquals(true, r.dataProof("net.rpcsx", "tapdone_net.rpcsx", "{\"version\":\"4.92\",\"status\":\"Installed\"}", emptyList(), emptyList(), true))
        assertEquals(false, r.dataProof("com.iisulauncher", "tapdone_com.iisulauncher", null, emptyList(), emptyList(), true)) // empty files
        val duckCleared = listOf("bios") // only the BIOS RGF copied back
        assertEquals(false, r.dataProof("com.github.stenzek.duckstation", "ctldone_com.github.stenzek.duckstation", null, duckCleared, emptyList(), true))
        assertEquals(false, r.dataProof("com.github.stenzek.duckstation", "covers_com.github.stenzek.duckstation", null, listOf("bios/", "covers", ".rgf-setup-done"), emptyList(), true))
        // Set up: DuckStation's own playtime.dat beside the bios/covers (Konkr 8969 crawl).
        assertEquals(true, r.dataProof("com.github.stenzek.duckstation", "ctldone_com.github.stenzek.duckstation", null, listOf("bios", "covers", "playtime.dat"), emptyList(), true))
        assertEquals(true, r.dataProof("com.iisulauncher", "tapdone_com.iisulauncher", null, emptyList(), listOf("library.db"), true))
        // An app that keeps nothing where RGF can read it: the marker alone decides (as before).
        assertNull(r.dataProof("io.navivani.swiff", "tapdone_io.navivani.swiff", null, emptyList(), emptyList(), false))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val kept = vm.substringAfter("private fun appStateKept(").substringBefore("\n    }")
        // Every marker, old or new, goes through the proof; a sentinel left with a marker must still be there.
        assertFalse(kept.contains("?: return true"))
        assertTrue(kept.contains("r.dataProof(") && kept.contains("if (proof == false) return cleared()") && kept.contains("return if (here && seen.grant != false) true else cleared()"))
        assertTrue(vm.contains("prefs.getLong(doneKey, -1L) == inst && appStateKept(pkg, doneKey)"))
        assertTrue(vm.contains("if (leaveDoneSentinel(pkg, doneKey)) edit.putBoolean(\"partsentinel_\$doneKey\", true)"))
    }

    @Test fun everyPartMarkerHasItsOwnProof() {
        val r = Build72cRules
        // One sentinel per part (Classic 72j: covers' check wrote the shared one, then failed controls read it as done).
        val duck = "com.github.stenzek.duckstation"
        assertEquals(".rgf-done-tapdone", r.sentinelName("tapdone_$duck", duck))
        assertEquals(".rgf-done-ctldone", r.sentinelName("ctldone_$duck", duck))
        assertEquals(".rgf-done-covers", r.sentinelName("covers_$duck", duck))
        assertEquals(setOf(3), setOf(listOf("tapdone_", "ctldone_", "covers_").map { r.sentinelName(it + duck, duck) }.toSet().size))
        // Console Launcher keeps nothing RGF can read: its marker is never trusted, its script re-reads the Library line.
        assertFalse(r.trustsMarker("com.k2.consolelauncher")); assertTrue(r.trustsMarker(duck))
        // RPCSX's second run says what it has.
        val fw = "{\"version\":\"4.92\",\"status\":\"Installed\"}"
        val log = (1..168).joinToString("\n") { "Compiled module $it" }
        assertEquals("RPCSX firmware 4.92 installed and prepared (168 modules)", r.rpcsxDoneLine(fw, log, ""))
        assertEquals("RPCSX firmware 4.92 installed; it is still preparing it (Progress: file 8 of 142)", r.rpcsxDoneLine(fw, "", "Progress: file 8 of 142"))
        assertEquals("RPCSX firmware 4.92 installed (its log shows 21 of 168 modules prepared)", r.rpcsxDoneLine(fw, log.lines().take(21).joinToString("\n"), ""))
        assertNull(r.rpcsxDoneLine("", log, ""))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val kept = vm.substringAfter("private fun appStateKept(").substringBefore("\n    }")
        // A cleared marker is dropped at once; old markers are judged on the data as first read this run (cache cleared per run).
        assertTrue(kept.contains(".remove(doneKey)") && kept.contains("legacyEntries(pkg)"))
        assertFalse(kept.contains("leaveDoneSentinel(")) // never written by a check, only by a part that succeeded
        assertTrue(vm.contains("legacyEntriesSeen.clear()"))
        assertTrue(vm.contains("Build72cRules.trustsMarker(pkg) &&"))
        assertTrue(vm.contains("addLog(rpcsxLine ?: \"\${s.name}: already done for this install\")"))
        // The sentinel is written only inside the success branch (err == null), with the marker.
        val ok = vm.substringAfter("} else if (err == null) {").substringBefore("result(name, pkg, part, status, r72.partText(")
        assertTrue(ok.contains("leaveDoneSentinel(pkg, doneKey)"))
        assertEquals(1, vm.split("leaveDoneSentinel(pkg, doneKey)").size - 1)
    }

    @Test fun wizardNonePlusTicksIsExactlyWhatRuns() {
        val r = Build72cRules
        // Classic 72i: None, then 5 apps + 2 front ends ticked; 16 ran (installed apps of systems that were on, card picks, Obtainium).
        val known = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("package") } }
        val ticked = listOf("com.github.stenzek.duckstation", "org.mupen64plusae.v3.fzurita.pro", "net.rpcsx", "org.devmiyax.yabasanshioro2.pro",
            "com.retroarch.aarch64", "com.k2.consolelauncher", "com.iisulauncher")
        assertTrue(r.picksBecomeExact(listOf("dev.imranr.obtainium"))) // None changed the list
        assertFalse(r.picksBecomeExact(emptyList())) // opened and closed unchanged: the cards' picks stay
        assertFalse(r.cardPicksAllowed(true)); assertTrue(r.cardPicksAllowed(false))
        val off = r.exactOff(known, ticked)
        for (p in listOf("com.nendo.argosy", "com.nanodata.armsx", "org.dolphinemu.handheld", "io.github.gopher64.gopher64", "org.pegasus_frontend.android",
                "io.wip.pico8", "com.virtualapplications.play", "org.scummvm.scummvm", "io.navivani.swiff", "dev.imranr.obtainium"))
            assertTrue(p, p in off)
        assertTrue(ticked.none { it in off })
        assertEquals(ticked.filter { it in known }.toSet(), known.toSet() - off) // the run's scope = the ticks, nothing else
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val choice = vm.substringAfter("private fun wizardChoice(").substringBefore("\n    }")
        assertTrue(choice.contains("r72.cardPicksAllowed(exact) && ids.none { it in sel }"))
        assertTrue(choice.contains("if (r72.cardPicksAllowed(exact)) byPkg[AppDownloader.OBTAINIUM_PACKAGE]"))
        assertTrue(choice.contains("if (exact) off += r72.exactOff("))
        assertTrue(vm.contains("putBoolean(PICKS_EXACT, true)") && vm.contains(".putBoolean(PICKS_EXACT, false)"))
        // wizardPlan adds installed apps only when they aren't off: with exact ticks every other app is off.
        assertTrue(vm.contains("a.packageName !in names && a.packageName !in c.off && installed(a.packageName)"))
    }

    @Test fun rpcsxRotatePickOrderAndSpace() {
        val r = Build72cRules
        // Download's top first, internal bios next, the card's ~340-file bios walk last; nothing found = nothing to try.
        assertEquals(listOf("download", "internal", "card"), r.pupPickOrder(true, true, true))
        assertEquals(listOf("card"), r.pupPickOrder(false, false, true))
        assertEquals(listOf("internal", "card"), r.pupPickOrder(false, true, true))
        assertEquals(emptyList<String>(), r.pupPickOrder(false, false, false))
        // Space: RPCSX's ~207 MB of data after its compile counts in the install pre-check.
        val mb = 1_000_000L
        assertEquals(207 * mb, r.setupDataBytes("net.rpcsx")); assertEquals(0L, r.setupDataBytes("org.ppsspp.ppsspp")); assertEquals(0L, r.setupDataBytes(null))
        assertTrue(r.spaceForInstall(900 * mb, 100 * mb)) // 500 reserve + 2 x 100 APK = 700
        assertFalse(r.spaceForInstall(900 * mb, 100 * mb, 207 * mb)) // + 207 MB of RPCSX data = 907 > 900
        assertTrue(r.installNoSpace(900 * mb, 100 * mb, 207 * mb).contains("about 407 MB for this app and the data it makes"))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val rp = taps.substringAfter("val RPCSX_FIRMWARE = Script(").substringBefore("\n    }")
        assertFalse(rp.contains("Step.PickFile(")); assertEquals(2, rp.split("Step.Do { rpcsxPickPup() }").size - 1)
        assertTrue(taps.contains("private fun rpcsxPickPup(): String? = pickPupFirst(\"PS3UPDAT.PUP\", \"RPCSX\")"))
        val pick = taps.substringAfter("private fun pickPupFirst(name: String, app: String): String? {").substringBefore("\n    }")
        assertFalse(pick.contains("\"Search")) // the picker's Search is never pressed
        assertTrue(pick.contains("Build72cRules.pupPickOrder(inDl, inBios != null"))
    }

    @Test fun vita4454Rotate() {
        fun nodes(n: String) = Regex("<node [^>]*>").findAll(res("vita4454rotate/$n").readText()).mapNotNull { m ->
            val t = Regex(" text=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
            val b = Regex("""bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]""").find(m.value) ?: return@mapNotNull null
            Triple(t, b.groupValues[2].toInt(), b.groupValues[4].toInt()) }.toList()
        // 720 px: the cards' box is a short ScrollView (y 150-528); the swipe starts inside it (70 % -> 30 % of its height).
        val box = Regex("""scrollable="true"[^>]*bounds="\[\d+,(\d+)\]\[\d+,(\d+)\]""").find(res("vita4454rotate/05-box-swipe3.xml").readText())!!
        val top = box.groupValues[1].toInt(); val bottom = box.groupValues[2].toInt()
        assertEquals(150 to 528, top to bottom)
        val from = top + (bottom - top) * 0.70; val to = top + (bottom - top) * 0.30
        assertTrue(from in 200.0..500.0 && to in 150.0..from)
        // 4454's "Select Firmware Language" row sits between Main Firmware and its Install; it is no card heading.
        val t = nodes("05-box-swipe3.xml").map { it.first }.filter { it.isNotEmpty() }
        val main = t.indexOf("Main Firmware"); val font = t.indexOf("Font Package")
        assertTrue(t.subList(main, font).contains("Select Firmware Language") && t.subList(main, font).contains("Install"))
        assertFalse(Regex("^(Pre-Install Package|Main Firmware|Font Package)$").matches("Select Firmware Language"))
        // After a clear with the firmware already in its data folder: both pills read Installed, so Open Library is enough.
        val pills = nodes("19-restored-pills2.xml").map { it.first }
        assertTrue(pills.count { Regex("[^A-Za-z]*Installed.*").matches(it) } >= 1)
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vita = taps.substringAfter("private fun vitaPart(").substringBefore("val APS3E_FIRMWARE")
        assertFalse(vita.contains("Step.PickFile(")); assertEquals(2, vita.split("pickPupFirst(key, \"Vita3K\")").size - 1)
        assertTrue(vita.substringAfter("Step.Press(\"Open Library\"").contains("Step.IfShown(\"^Update Available\$\", listOf(Step.Press(\"Cancel\""))
    }

    @Test fun duckStationAfterPmClear() {
        fun texts(n: String) = Regex(""" text="([^"]*)"""").findAll(res("duckclear/$n").readText()).map { it.groupValues[1] }.filter { it.isNotEmpty() }.toList()
        fun sees(n: String, re: String) = texts(n).any { Regex(re, RegexOption.IGNORE_CASE).containsMatchIn(it) }
        // Every wait/press of DUCK_FIRST_RUN matches its page in the Classic clear route (01-12).
        assertTrue(sees("01-welcome.xml", "Welcome to DuckStation") && sees("01-welcome.xml", "^Next$"))
        assertFalse(sees("01-welcome.xml", "Navigate up|^All Games$")) // the wizard, not the game list
        assertTrue(sees("02-settings.xml", "^GPU Renderer$") && sees("02-settings.xml", "^Automatic$"))
        assertTrue(sees("03-renderer-dialog.xml", """^Hardware \(Vulkan\)$""") && sees("03-renderer-dialog.xml", "^Cancel$"))
        assertTrue(sees("04-renderer-set.xml", """^Hardware \(Vulkan\)$""") && !sees("04-renderer-set.xml", "^Cancel$")) // read back
        assertTrue(sees("05-import-bios.xml", "^Import BIOS$") && sees("05-import-bios.xml", "^Next$"))
        assertTrue(sees("06-game-dirs.xml", "^Game Directories$") && res("duckclear/06-game-dirs.xml").readText().contains(":id/fab"))
        assertTrue(sees("09-dir-added.xml", "content://") && sees("09-dir-added.xml", "ROMs%2Fpsx"))
        assertTrue(sees("10-next-page.xml", "^Achievements$") && sees("10-next-page.xml", "^Next$"))
        assertTrue(sees("11-complete.xml", "^Setup Complete$") && sees("11-complete.xml", "^Finish$"))
        assertTrue(sees("12-all-games.xml", "^All Games$"))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val first = taps.substringAfter("private val DUCK_FIRST_RUN = listOf(").substringBefore("\n    )")
        assertFalse(first.contains("LOGIN") && first.contains("Press(\"LOGIN")); assertFalse(first.contains("SetText"))
        assertTrue(first.contains("Step.PickRomFolder(\"psx\")") && first.contains("Step.PressId(\":id/fab\")"))
        assertTrue(taps.contains("DUCK_FIRST_RUN + addGames(pad, \"psx\""))
        assertTrue(taps.contains("stenzekRaLogin(\"DuckStation\", \"com.github.stenzek.duckstation\", DUCK_FIRST_RUN)"))
        assertTrue(taps.contains("\"psx-covers\", DUCK_FIRST_RUN)"))
        // Proof: DuckStation's saved psx grant decides (its files folder says nothing).
        val r = Build72cRules
        val duck = "com.github.stenzek.duckstation"
        assertEquals(false, r.dataProof(duck, "ctldone_$duck", null, listOf("bios", "playtime.dat"), emptyList(), true, grantHeld = false))
        assertEquals(true, r.dataProof(duck, "ctldone_$duck", null, emptyList(), emptyList(), true, grantHeld = true))
        // Only apps whose settings live only in Android/data count their files folder (Azahar's azahar-emu, RetroArch's own folder don't).
        assertTrue(r.onlyAndroidData(duck, listOf("Android/data/$duck/files")))
        assertFalse(r.onlyAndroidData("org.azahar_emu.azahar", listOf("azahar-emu/config", "Android/data/org.azahar_emu.azahar/files/config")))
        assertFalse(r.onlyAndroidData("x", emptyList()))
        // A cleared app is opened once again (its first-launch marker is reset, and a missing files folder is seen as cleared).
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains(".remove(\"launched_\$pkg\")"))
        val nfl = vm.substringAfter("private fun needsFirstLaunch(a: AppEntry): Boolean {").substringBefore("\n    }")
        assertTrue(nfl.contains("Build72cRules.onlyAndroidData(a.packageName, a.configs)") && nfl.contains("if (cleared) clearedThisRun += a.packageName"))
    }

    @Test fun build72l() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        fun texts(n: String) = Regex(""" text="([^"]*)"""").findAll(res(n).readText()).map { it.groupValues[1].replace("&amp;", "&") }.filter { it.isNotEmpty() }.toList()

        // Engine rule: a branch read right after a page match keeps reading for up to 2 s (Cocoon 3.12 Data folder race).
        assertEquals(0L, r.branchSettleLeft(0L, 5_000L))
        assertEquals(1_900L, r.branchSettleLeft(10_000L, 10_100L)) // the 72j trace: subtitle read 100 ms after the title
        assertEquals(0L, r.branchSettleLeft(10_000L, 12_500L))
        assertTrue(taps.contains("is Step.IfShown -> if (settledSees(") && taps.contains("is Step.IfNotShown -> if (!settledSees("))
        // Cocoon Data folder: its state is waited for before the branch.
        val data = taps.substringAfter("Step.IfShown(\"^Data folder\$\", listOf(").substringBefore("Step.PickFolder(listOf(\"Cocoon\"))")
        assertTrue(data.indexOf("Step.WaitFor(\"No folder chosen yet|^OK\$\", 10_000") in 0 until data.indexOf("Step.IfShown(\"No folder chosen yet\""))
        assertTrue(texts("cocoon312/05-data-folder.xml").contains("No folder chosen yet"))
        // Proof: "Imported N games!" + scan_debug.log's last Root URI / Found N platform dirs.
        assertEquals(3846, r.cocoonImported("Imported 3846 games!")); assertNull(r.cocoonImported("Scanning your games... 12 games imported"))
        assertEquals("content://com.android.externalstorage.documents/tree/primary%3AROMs" to 1, r.cocoonScanLog(res("cocoon312/scan_debug.log").readText()))
        assertNull(r.cocoonScanLog("nothing"))
        // F2 on 3.12: the labels, ignoring case, against its dumps.
        fun any(n: String, re: String) = texts("cocoon312/$n").any { Regex(re).containsMatchIn(it) }
        assertTrue(any("26-start-menu.xml", "(?i)^Cocoon settings$") && any("26-start-menu.xml", "(?i)^(Cocoon settings|Apps|Manage presets|Edit grid)$"))
        assertTrue(any("28-library-data-s2.xml", "(?i)^ES-DE (Integration|linking)$"))
        assertTrue(any("35-synced.xml", "(?i)^ES-DE integration$") && any("35-synced.xml", "(?i)^Save & resync$") && any("35-synced.xml", "Synced!"))
        assertTrue(Regex("(?i)^ES-DE (Integration|linking)$").matches("ES-DE Integration")) // 3.11 too
        val art = taps.substringAfter("fun cocoonArt(").substringBefore("private const val COCOON")
        assertTrue(art.contains("Step.Seek(\"(?i)^Cocoon settings\$\"") && !art.contains("Unlink"))

        // (1) Every part of a cleared app re-runs; old markers are judged on the snapshot taken before the app's scripts ran.
        val kept = vm.substringAfter("private fun appStateKept(").substringBefore("\n    }")
        assertTrue(kept.contains("if (pkg in clearedThisRun) return cleared()") && kept.contains("clearedThisRun += pkg"))
        assertTrue(kept.contains("seen.grant") && !kept.contains("duckGrant(pkg)"))
        assertTrue(vm.contains("legacyEntries(pkg) // 72l: the app's data and grant as they were before this script opens it"))
        assertTrue(vm.contains("legacyEntriesSeen.clear(); clearedThisRun.clear()"))
        // (2) RPCSX: grep the newest log; the Classic's complete log reads as 168 modules, prepared.
        val log = res("rpcsx-classic-complete.grep.log").readText()
        assertTrue(log.lines().all { it.isEmpty() || Regex(r.RPCSX_LOG_LINES).containsMatchIn(it) })
        assertEquals("RPCSX firmware 4.92 installed and prepared (168 modules)", r.rpcsxDoneLine("{\"version\":\"4.92\",\"status\":\"Installed\"}", log, ""))
        assertTrue(r.rpcsxCompileDone("", log) && !r.rpcsxCompileCut("", log))
        assertTrue(taps.contains("\$base/files/cache/RPCSX.log \$base/cache/RPCSX.log") && taps.contains("grep -E '\${Build72cRules.RPCSX_LOG_LINES}'"))
        assertFalse(vm.contains("cat /sdcard/Android/data/\$RPCSX_PKG/cache/RPCSX.log"))
        // (3) "Update to default settings?" never lists an app the exact picks leave alone.
        val paid = listOf("org.ppsspp.ppssppgold", "org.mupen64plusae.v3.fzurita.pro", "io.recompiled.redream")
        assertEquals(listOf("io.recompiled.redream"), r.paidAskList(paid, setOf("org.ppsspp.ppssppgold", "org.mupen64plusae.v3.fzurita.pro")) { true })
        assertEquals(emptyList<String>(), r.paidAskList(paid, emptySet()) { false })
        assertTrue(vm.substringAfter("private fun paidPreApps(): List<String> {").substringBefore("\n    }").contains("val off = preStartOff()"))
        // 72m (Classic 72l: the terms box named YabaSanshiro 2 Pro with only DuckStation + RPCSX ticked): the same scope.
        assertTrue(vm.substringAfter("private fun termsApps(): List<String> {").substringBefore("\n    }").contains("val off = preStartOff()"))
        assertTrue(vm.substringAfter("private fun preStartOff(): Set<String> =").substringBefore("\n\n").contains("wizardChoiceNow().off"))
        assertEquals(emptyList<String>(), r.paidAskList(listOf("org.devmiyax.yabasanshioro2.pro"), setOf("org.devmiyax.yabasanshioro2.pro")) { true })
        // Every question before Start names only apps in the run's scope: owned apps and own APKs already take the wizard's ids.
        assertTrue(vm.contains("askOwnApksThen({ wizardChoiceNow().ids })"))
    }

    @Test fun cocoon72lResumeAndImport() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // (1) The import is never parked; it is waited for in front.
        val rom = taps.substringAfter("Step.IfShown(\"^ROM folder\$\", listOf(").substringBefore("Step.IfShown(\"^Pick your game players\$\"")
        assertFalse(rom.contains("Step.Park("))
        assertTrue(rom.contains("Step.Do { cocoonAwaitImport(roms) }") && rom.indexOf("cocoonPickAt = ") < rom.indexOf("tap(\"^Select directory\$\")"))
        // (2) Its own files say the import finished after the pick (crawl-3.12-rotate: games=1 at 02:33:23).
        val db = res("cocoon312/cocoon-database-log.txt").readText()
        assertEquals(1, r.cocoonInitialScanDone(db, "2026-11-28 02:33:00"))
        assertEquals(1, r.cocoonInitialScanDone(db, ""))
        assertNull(r.cocoonInitialScanDone(db, "2026-11-28 02:34:00")) // an earlier run's import isn't this one
        assertNull(r.cocoonInitialScanDone("", ""))
        assertEquals("2026-11-28 21:54:48", r.logStamp(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).parse("2026-11-28 21:54:48")!!.time))
        val wait = taps.substringAfter("private fun cocoonAwaitImport(").substringBefore("\n    }")
        assertTrue(wait.contains("600_000L") && wait.contains("No directory selected") && wait.contains("Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms))"))
        // (3) A parked app is brought back (its task), and a new page over the old one is seen in dumpsys and logged.
        val dump = listOf(
            "  * Task{e3c4 #400 type=standard A=10231:rip.moth.cocoonshell U=0 visible=true}",
            "    * Hist  #1: ActivityRecord{9a1 u0 rip.moth.cocoonshell/.onboarding.OnboardingV2Activity t400}",
            "    * Hist  #0: ActivityRecord{7b2 u0 rip.moth.cocoonshell/.onboarding.OnboardingV2Activity t400}",
            "  * Task{11 #12 type=home A=10010:com.android.launcher3 U=0}",
            "    * Hist  #0: ActivityRecord{55 u0 com.android.launcher3/.uioverlay.QuickstepLauncher t12}").joinToString("\n")
        assertEquals(2, r.histCount(dump, "rip.moth.cocoonshell")); assertEquals(1, r.histCount(dump, "com.android.launcher3"))
        assertEquals("rip.moth.cocoonshell/.onboarding.OnboardingV2Activity", r.topActivityOf(dump, "rip.moth.cocoonshell"))
        assertNull(r.topActivityOf(dump, "net.rpcsx"))
        assertTrue(r.newPageMade(1, 2)); assertFalse(r.newPageMade(1, 1)); assertFalse(r.newPageMade(0, 1))
        val back = taps.substringAfter("private fun bringBack(pkg: String): Boolean {").substringBefore("\n    }")
        assertTrue(back.indexOf("-f 0x10020000") in 0 until back.indexOf("-f 0x10200000") && back.contains("freshPageApps.add(pkg)"))
        val resume = taps.substringAfter("fun resume(p: Parked, stayInFront: Boolean = false): String? {").substringBefore("\n    }")
        assertTrue(resume.contains("if (!bringBack(pkg))") && !resume.contains("MainScreen.start(\"-n \$launcher\")"))
        // Blackbox: this run's only (old files removed at the app's first script of a run; resume failures write one too).
        assertTrue(taps.substringAfter("    fun run(script: Script, pad: Pad): String? {").substringBefore("\n    }").contains("freshBlackbox(script.packageName, pad.cardRoot)"))
        assertTrue(resume.contains("freshBlackbox(pkg, p.pad.cardRoot)") && resume.contains("blackBox(p.script, p.pad, why)"))
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("TapScripts.blackboxThisRun.clear()"))
    }

    @Test fun cocoonF2FileProofAndBlackboxFolder() {
        val r = Build72cRules
        // Rotate 72m: 12 batches between 22:39:41 and 22:39:51 after the press (173 + 11 x 200 = 2373 games); later ones too.
        val log = res("cocoon312/rotate72m-scrape.log").readText()
        assertEquals(12 to 2373, r.cocoonScrapeSince(log.lines().filter { it < "[2026-11-28 22:40" }.joinToString("\n"), "2026-11-28 22:39:40"))
        assertEquals(0 to 0, r.cocoonScrapeSince(log, "2026-11-28 22:46:00")) // nothing after a later press
        assertEquals(14, r.cocoonScrapeSince(log, "").first)
        assertFalse(r.batchesSettled(1_000L, 15_999L)); assertTrue(r.batchesSettled(1_000L, 16_000L))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val art = taps.substringAfter("fun cocoonArt(").substringBefore("private const val COCOON")
        assertTrue(art.contains("Step.Do { cocoonResyncPress(dlg) }") && art.contains("Step.Do { cocoonArtAwait(pad.cardRoot) }"))
        assertTrue(taps.substringAfter("private fun cocoonResyncPress(").substringBefore("\n    }").contains("cocoonResyncAt = Build72cRules.logStamp("))
        assertFalse(art.contains("Step.WaitFor(\"Synced!\""))
        val wait = taps.substringAfter("private fun cocoonArtAwait(").substringBefore("\n    }")
        assertTrue(wait.contains("return cocoonArtProof(cardRoot)") && wait.contains("Build72cRules.cocoonScrapeSince(log.readText(), cocoonResyncAt)"))
        // Blackbox: every app a run opens leaves this run's file (also when it passed); earlier runs' files move to previous/.
        val ok = taps.substringAfter("private fun okTrace(script: Script, pad: Pad) {").substringBefore("\n    }")
        assertFalse(ok.contains("KEEP_OK_TRACE"))
        val dir = java.nio.file.Files.createTempDirectory("bb").toFile()
        val bb = File(dir, "AutoSetup/blackbox").apply { mkdirs() }
        File(bb, "previous").mkdirs(); File(bb, "previous/older.txt").writeText("x")
        File(bb, "rip.moth.cocoonshell.txt").writeText("72j")
        r.rotateBlackbox(bb)
        assertTrue(taps.contains("Build72cRules.rotateBlackbox(java.io.File(cardRoot, \"AutoSetup/blackbox\"))"))
        assertFalse(File(bb, "rip.moth.cocoonshell.txt").exists())
        assertTrue(File(bb, "previous/rip.moth.cocoonshell.txt").isFile); assertFalse(File(bb, "previous/older.txt").exists())
        dir.deleteRecursively()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("TapScripts.newBlackboxRun(it)"))
    }

    @Test fun release72o() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()

        // H4: one status from one rule; the Rotate 72m rows that contradicted themselves.
        assertEquals("NOT_CHECKED", r.partStatus("UNKNOWN", true, listOf("RPCSX: firmware 4.92 installed; it is still preparing it (Progress: file 0 of 142, module 0 of 8)")))
        assertEquals("CHECKED", r.partStatus("UNKNOWN", false, listOf("Console Launcher: games folder ROMs, 3497 games (read back)")))
        assertEquals("NOT_CHECKED", r.partStatus("UNKNOWN", false, listOf("Swiff: first-run pages done (Home reached)")))
        assertEquals("CHECKED", r.partStatus("OK", false, emptyList())); assertEquals("FAILED", r.partStatus("NOT_SET", true, emptyList()))
        assertEquals("DONE", r.partStatus(null, false, emptyList())); assertEquals("NOT_CHECKED", r.partStatus(null, false, emptyList(), neverChecked = true))
        val cl = r.partText("CHECKED", listOf("its games folder is kept as a path (all-files access); its Library count is in the log"),
            listOf("Console Launcher: its Library page didn't show the games folder ROMs, so it isn't checked", "Console Launcher: games folder ROMs, 3497 games (read back)"))
        assertTrue(cl.none { it.contains("isn't checked") || it.contains("can't be checked") } && cl.any { it.contains("3497 games") })
        val rp = r.partText("NOT_CHECKED", listOf("can't be checked"), listOf("RPCSX: firmware 4.92 installed; it is still preparing it (Progress: file 0 of 142)"))
        assertEquals("installed, still preparing", rp.first()); assertFalse(rp.contains("can't be checked"))
        // H3: the marker only for CHECKED or DONE (no check at all); never for not checked, skipped or failed.
        assertTrue(r.marksDone("CHECKED") && r.marksDone("DONE"))
        for (s in listOf("NOT_CHECKED", "SKIPPED", "FAILED", "LEFT_ALONE")) assertFalse(s, r.marksDone(s))
        assertTrue(vm.contains("if ((r72.marksDone(status.name) || s.blind) && !missing"))
        assertTrue(vm.indexOf("val status = if (crash != null) RunStatus.FAILED else RunStatus.valueOf(r72.partStatus(") < vm.indexOf("if ((r72.marksDone(status.name)"))
        // H4 on Results: "Set up and checked" lists only checked parts (and the install); other done parts say "done, not checked".
        val ws = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/WizardScreen.kt").readText()
        assertTrue(ws.contains("checked += row(seen + installs)") && ws.contains("\"done, not checked\""))

        // C4: the version gate (manifest provenVersions), from crawls and RGF runs.
        assertTrue(r.versionProven("0.1-8969-g611bb8fb4", listOf("0.1-8969-g611bb8fb4")))
        assertTrue(r.versionProven("v2.0.0-beta.8.10", listOf("v2.0.0-beta.8.9", "v2.0.0-beta.8.10")))
        assertFalse(r.versionProven("v2.0.0-beta.8.11", listOf("v2.0.0-beta.8.9", "v2.0.0-beta.8.10")))
        assertFalse(r.versionProven("3.13", listOf("3.11", "3.12"))); assertFalse(r.versionProven("3.1", listOf("3.11")))
        assertTrue(r.versionProven("0.6.6+1c45825e5.11658", listOf("0.6.6"))) // X360 Mobile's build suffix
        assertTrue(r.versionProven("anything", emptyList())) // no data: as before (logged)
        assertFalse(r.versionProven("", listOf("1.0")))
        assertEquals("this version of Cocoon FE (3.13) is newer than RGF Setup knows", r.newerVersionLine("Cocoon FE", "3.13"))
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("package") }
        fun pv(p: String) = apps.getValue(p).optJSONArray("provenVersions")!!.let { a -> (0 until a.length()).map { a.getString(it) } }
        assertEquals(listOf("3.11", "3.12", "3.13"), pv("rip.moth.cocoonshell")) // 3.13 proven on the Odin 3 Portal, 21 Dec (76y79); assertTrue("1.7.3" in pv("com.armsx3")); assertTrue("1.3.4" in pv("com.izzy2lost.x1box"))
        assertTrue(pv("com.k2.consolelauncher").contains("v2.0.0-beta.8.10")); assertEquals(listOf("0.2.1"), pv("org.vita3k.emulator"))
        assertTrue(listOf("0.1-8969-g611bb8fb4", "0.1-8974-g1efe969f7").all { it in pv("com.github.stenzek.duckstation") })
        // Every app with a screen script has its list (com.raofflineproxy: no crawl, runs as before and is logged).
        val scripted = Regex("Script\\(\"[^\"]+\", \"([a-z0-9_.]+)\"").findAll(taps).map { it.groupValues[1] }.toSet() - "com.raofflineproxy"
        for (p in scripted) assertTrue(p, (apps[p]?.optJSONArray("provenVersions")?.length() ?: 0) > 0)
        val gate = vm.substringAfter("private fun screenGate(pkg: String, name: String, blind: Boolean = false): String? {").substringBefore("\n    }")
        assertTrue(gate.contains("r.versionProven(v, proven)") && gate.contains("versionLogged.add(pkg)") && gate.contains("r.englishSystem(lang)"))
        assertTrue(vm.indexOf("screenGate(pkg, name, s.blind)?.let { why ->") in 0 until vm.indexOf("if (s.ownInstallOnly && !force && prefs.getLong(\"gcinstall_\$pkg\""))
        assertTrue(vm.contains("screenGate(script.packageName, nameOf(script.packageName))?.let { return \"by hand: "))
        // H7: English only for screen scripts; file writes still run (they are outside the scripts).
        assertTrue(r.englishSystem("en") && !r.englishSystem("zh") && !r.englishSystem("de"))
        assertTrue(r.NOT_ENGLISH_TODO.contains("wrote their settings files") && r.NOT_ENGLISH_TODO.contains("Settings > System > Languages"))
        // H6: the Wireless debugging card says the exact taps; buttons to Developer options and Wireless debugging.
        assertTrue(r.WD_OFF_STEPS.contains("Settings > System > Developer options > Wireless debugging > On"))
        // 22 Dec 2026 (translations): the button text is in strings.xml.
        assertTrue(ws.contains("Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {} }) { Text(stringResource(R.string.ui_open_developer_options)) }"))
        assertTrue(listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText().contains("<string name=\"ui_open_developer_options\">Open Developer options</string>"))
        // Demotions: Redream Lite mode and Cocoon's art link by hand; melonDS's unproven skip off.
        assertTrue(r.REDREAM_LITE_DEMOTED && !r.MEL_SKIP)
        val lite = vm.substringAfter("private fun redreamLiteMode() {").substringBefore("\n    }")
        assertTrue(lite.indexOf("REDREAM_LITE_DEMOTED") < lite.indexOf("runTapScripts(listOf(taps.REDREAM_LITE)") && lite.contains("taps.REDREAM_BY_HAND"))
        assertTrue(vm.contains("ArtFront(COCOON_PKG, \"Cocoon\", com.example.sdcardautoloadforandroidsetup.data.Build72cRules.COCOON_ART_BY_HAND, byHand = true)"))
        assertTrue(r.COCOON_ART_BY_HAND.contains("Settings > Library & Data > ES-DE Integration"))
        // RPCSX: its compile shows little for ~10 min; its notification and log are progress, and a log written lately isn't "cut".
        val log = res("rpcsx-classic-complete.grep.log").readText().lines().take(30).joinToString("\n")
        assertTrue(r.rpcsxCompileCut("", log)) // as before (no age known)
        assertFalse(r.rpcsxCompileCut("", log, 5 * 60_000L)); assertTrue(r.rpcsxCompileCut("", log, 13 * 60_000L))
        assertTrue(taps.contains("if (pkg != RPCSX) screen else listOf(screen, rpcsxNotification(), \"modules \""))
    }

    @Test fun flip2RunFixes72p() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        // (1) Flip 2: no card chosen, the card is "disk" in the picker: never a name for internal storage.
        val defaults = listOf("Internal shared storage", "Internal storage", "Disk")
        val labels = listOf("Retroid Pocket Flip2", "Internal storage")
        assertTrue("Disk" in r.internalRootNames(labels, defaults, "Retroid Pocket Flip2", cardInside = true)) // the 72o trap
        assertFalse("Disk" in r.internalRootNames(labels, defaults, "Retroid Pocket Flip2", cardInside = true, removable = listOf("disk")))
        assertTrue("Retroid Pocket Flip2" in r.internalRootNames(labels, defaults, "Retroid Pocket Flip2", cardInside = true, removable = listOf("disk")))
        assertEquals(listOf("Internal storage"), r.notRemovable(listOf("disk", "Internal storage", "SD card"), listOf("Disk", "SD card")))
        assertTrue(taps.contains("removableLabels = pad.removableLabels") && vm.contains("removableLabels = removableLabels(), volumeLabels = volumeLabels()")) // 72v: + volumeLabels (76w: + noPad)
        // (2) Every storage for BIOS/firmware, the games storage first; "wasn't found on this handheld (looked in ...)".
        assertEquals(listOf(File("/storage/emulated/0"), File("/storage/903C-CFC6")), r.storageRoots(File("/storage/emulated/0"), listOf(File("/storage/903C-CFC6"), File("/storage/emulated/0/"))))
        val line = r.missingLine("PS3UPDAT.PUP (the PS3 firmware)", "your bios folder", "/storage/903C-CFC6/bios, /storage/emulated/0/Download")
        assertEquals("PS3UPDAT.PUP (the PS3 firmware) wasn't found on this handheld (looked in /storage/903C-CFC6/bios, /storage/emulated/0/Download): add it to your bios folder, then run Set Up again", line)
        assertTrue(r.waitsForUser(line) && !r.waitsForUser("its picker didn't open"))
        assertFalse(taps.contains("isn't on the card, so that part was left out"))
        assertTrue(vm.contains("BiosFolders.internalRoots = roots") && vm.contains("FirmwareFinder.internalRoots = roots"))
        // (3) melonDS: the button itself is waited for when its empty list shows; a WaitFor match starts the settle window too.
        val melon = taps.substringAfter("private fun melonds(").substringBefore("val MELONDS_SETUP")
        assertTrue(melon.indexOf("Step.IfShown(\"No ROMs found\", listOf(Step.WaitFor(\"(?i)^SET ROM DIRECTORY\$\", 10_000, optional = true)))") in 0 until melon.indexOf("Step.IfShown(\"(?i)^SET ROM DIRECTORY\$\""))
        assertTrue(taps.contains("} else pageMatchedAt = System.currentTimeMillis() // 72p"))
        // (4) Empty library: skips with what to add (never red), Dolphin's "No compatible files" answered with OK.
        for (s in listOf("val APS3E_FIRMWARE", "val ARMSX3_SETUP", "val RPCSX_FIRMWARE")) assertTrue(s, taps.substringAfter(s).substringBefore("{ _ ->").substringBefore("{ pad ->").contains("needsFile(it, \"PS3UPDAT.PUP\""))
        assertTrue(taps.contains("skip = { needsBios(it, ps2 = false) }") && taps.contains("skip = { needsBios(it, ps2 = true) }"))
        assertTrue(taps.contains("NO_ROMS else needsGames(RomFolders.frontEndRoot(it.cardRoot)) }) { pad ->"))
        assertTrue(taps.contains("noFolder(it, \"ps2\", \"PS2\") ?: needsGames(RomFolders.find(it.cardRoot, \"ps2\"))"))
        assertTrue(taps.contains("private const val NO_COMPATIBLE = \"No compatible files were found\"") && taps.contains("Step.IfShown(NO_COMPATIBLE, listOf(Step.Press(\"^OK\$\""))
        assertTrue(vm.contains("!empty && !needsSomething && !noGame && !skipped.contains(\"already has a games folder\")"))
        assertTrue(vm.contains("wasn't found on this handheld|Games folder empty: "))
        // RP6 72o run 2: a compile finished before is read from the log as it was before RGF opened RPCSX.
        assertTrue(taps.contains("skip = { rpcsxLogBefore = rpcsxLogLines(); rpcsxLogAgeBefore = rpcsxLogAgeMs();"))
        assertTrue(taps.contains("Build72cRules.rpcsxCompileDone(\"\", rpcsxLogBefore)) log = rpcsxLogBefore"))
        val full = res("rpcsx-classic-complete.grep.log").readText()
        assertTrue(r.rpcsxCompileDone("", full) && !r.rpcsxCompileDone("", ""))
    }

    @Test fun dolphinHandheldOneEntryPerFolder() {
        val r = Build72cRules
        // Flip 2 proof (maps/org.dolphinemu.handheld/proof-1.2.1-flip2b): both entries for ROMs/gc -> the game listed twice.
        val tree = "content://com.android.externalstorage.documents/tree/primary%3AROMs%2Fgc"
        assertEquals("/storage/emulated/0/ROMs/gc", r.treePath(tree))
        assertEquals("/storage/3837-6662/ROMs/Wii Games", r.treePath("content://com.android.externalstorage.documents/tree/3837-6662%3AROMs%2FWii%20Games"))
        assertNull(r.treePath("/storage/emulated/0/ROMs/gc"))
        assertTrue(r.sameFolder(tree, "/storage/emulated/0/ROMs/gc/")); assertFalse(r.sameFolder(tree, "/storage/emulated/0/ROMs/wii"))
        // The plain path kept, in the old entry's place; other folders kept; the card's missing folder added once.
        assertEquals(listOf("/storage/emulated/0/ROMs/gc", "/storage/emulated/0/ROMs/wii"),
            r.dolphinIsoPaths(listOf(tree, "/storage/emulated/0/ROMs/gc"), listOf("/storage/emulated/0/ROMs/gc", "/storage/emulated/0/ROMs/wii")))
        assertEquals(listOf("/storage/emulated/0/ROMs/gc"), r.dolphinIsoPaths(listOf(tree), listOf("/storage/emulated/0/ROMs/gc")))
        assertEquals(listOf("/my/games"), r.dolphinIsoPaths(listOf("/my/games"), emptyList())) // the user's own folder stays
        // Renumbering: the old ISOPathN keys go before the list is written again (no ISOPath1 left over).
        val ini = "[General]\nISOPaths = 2\nISOPath0 = $tree\nISOPath1 = /storage/emulated/0/ROMs/gc\nRecursiveISOPaths = True\n[Android]\nInputA_0 = x"
        val dropped = r.dropIniKeys(ini, "General", Regex("^ISOPath\\d+$"))
        assertFalse(dropped.contains("ISOPath0") || dropped.contains("ISOPath1"))
        assertTrue(dropped.contains("ISOPaths = 2") && dropped.contains("RecursiveISOPaths = True") && dropped.contains("InputA_0 = x"))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("val merged = r72.dolphinIsoPaths(paths, dirs.map { it.absolutePath })") && vm.contains("if (backPaths != merged) return"))
    }

    @Test fun esdeThemeByHandLineOnlyWhenNotFinished() {
        // Flip 2 72o: "done: ES-DE theme (Art Book Next)" and the by-hand "Theme: menu > UI Settings > Theme downloader." together.
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val esde = apps.first { it.getString("package") == "org.es_de.frontend" }
        val line = esde.getJSONArray("byHandLines").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("text").startsWith("Theme:") }
        assertEquals("theme", line.getString("when"))
        val pkg = "org.es_de.frontend"
        assertFalse(ByHandRules.shown("theme", pkg, listOf(RunResult("ES-DE", pkg, "theme", RunStatus.CHECKED, "Art Book Next")), false, false, false))
        assertTrue(ByHandRules.shown("theme", pkg, listOf(RunResult("ES-DE", pkg, "theme", RunStatus.NOT_CHECKED, "Art Book Next")), false, false, false))
        assertTrue(ByHandRules.shown("theme", pkg, listOf(RunResult("ES-DE", pkg, "theme", RunStatus.SKIPPED, "download failed")), false, false, false))
        assertTrue(Build72cRules.themeProven(true, true)); assertFalse(Build72cRules.themeProven(true, false)); assertFalse(Build72cRules.themeProven(false, true))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("result(name, ESDE_ID, \"theme\", if (proven) RunStatus.CHECKED else RunStatus.NOT_CHECKED,"))
    }

    @Test fun rg557RunFixes72q() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val helper = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapHelperService.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        // (1) Fresh reads in every wait and branch on every Android version.
        val wait = helper.substringAfter("fun waitFor(regex: String, timeoutMs: Long = 10_000, pkg: String? = null): Boolean {").substringBefore("\n    }")
        assertTrue(wait.indexOf("freshen()") in 0 until wait.indexOf("if (sees(regex, pkg)) return true"))
        val settled = taps.substringAfter("private fun settledSees(regex: String, pkg: String?): Boolean {").substringBefore("\n    }")
        assertTrue(settled.indexOf("TapHelper.freshen()") < settled.indexOf("if (TapHelper.sees(regex, pkg)) return true"))
        assertTrue(taps.contains("while (TapHelper.freshen().let { TapHelper.sees(s.regex, pkg) }) {"))
        // ES-DE: one tap, fresh reads; again only while its page still shows; a picker already open = the data-directory picker.
        assertTrue(r.tapAgain(1, false) && r.tapAgain(2, true) && !r.tapAgain(2, false))
        val esde = taps.substringAfter("Step.IfShown(\"^Storage permission\$\", listOf(").substringBefore("Step.IfShown(\"^Application data directory\$\"")
        assertTrue(esde.contains("Build72cRules.tapAgain(i, TapHelper.sees(\"^Storage permission\$\", es))") && esde.contains("Step.PickFolder(dataDir)"))
        // (2) An open navigation drawer is scrolled first (DuckStation's game list behind it was scrolled 8 times).
        assertTrue(r.isDrawerList("com.github.stenzek.duckstation:id/design_navigation_view"))
        assertFalse(r.isDrawerList("com.github.stenzek.duckstation:id/game_list_view"))
        assertTrue(helper.contains("val (drawers, others) = scrollables.partition { Build72cRules.isDrawerList(") && helper.contains("(drawers + others.asReversed())"))
        assertTrue(helper.contains("verticalLists(pkg).firstOrNull { Build72cRules.isDrawerList(it.viewIdResourceName.orEmpty()) }?.let { return it }"))
        // (3) RetroHrai: its scan page waited for, then out, then its library; a resumed Step 4 at start too.
        val scan = taps.substringAfter("private val RETROHRAI_SCAN = listOf(").substringBefore("\n    )")
        assertTrue(scan.indexOf("Step.WaitFor(\"Building your library|^All Games\$\", 20_000") < scan.indexOf("Step.WaitGone(\"Building your library\", 1_800_000)"))
        assertTrue(scan.indexOf("Step.WaitGone(") < scan.indexOf("Step.WaitFor(\"^All Games\$\", 60_000"))
        assertTrue(taps.contains("Step.IfShown(\"^Step 4 of 4|Building your library\", RETROHRAI_SCAN"))
        // (4) RPCSX's own download failing: Retry once, else an info line (never red).
        assertTrue(r.waitsForUser(r.RPCSX_DOWNLOAD_LATER))
        val dl = taps.substringAfter("private fun rpcsxDownloadFailed(): String? {").substringBefore("\n    }")
        assertTrue(dl.contains("tapLabel(\"^Retry\$\", RPCSX)") && dl.contains("lastSkipped = Build72cRules.RPCSX_DOWNLOAD_LATER") && dl.contains("return NEXT"))
        assertEquals(1, Regex("tapLabel\\(\"\\^Retry").findAll(dl).count())
        // (5) Version gate wording compares versions.
        assertEquals(listOf(3, 0, 294), r.versionNumbers("3.0.294 (beta)-pro")); assertEquals(listOf(2, 0, 0), r.versionNumbers("v2.0.0-beta.8.10"))
        assertTrue(r.versionLine("Mupen64Plus FZ Pro", "3.0.294 (beta)-pro", listOf("3.0.332")).contains("is older than the one RGF Setup knows (3.0.332)"))
        assertTrue(r.versionLine("Cocoon FE", "3.13", listOf("3.11", "3.12")).contains("is newer than RGF Setup knows"))
        assertTrue(r.versionLine("DuckStation", "0.1-8970-gabc", listOf("0.1-8969-g611bb8fb4", "0.1-8974-g1efe969f7")).contains("isn't one RGF Setup has tested"))
        assertTrue(r.versionLine("Eden", "2a8b9cd", listOf("1f6734c")).contains("isn't one RGF Setup has tested") || r.versionLine("Eden", "2a8b9cd", listOf("1f6734c")).contains("newer"))
        assertTrue(vm.contains("val line = r.versionLine(name, v, proven)"))
    }

    @Test fun thorPickerFixes72q() {
        val r = Build72cRules
        // (1) Rows only, exact case first: inside "Roms" the row "roms" (never the "Roms" path bar, which isn't a row).
        assertEquals(1, r.folderRowIndex(listOf("3do", "roms", "atari2600"), "roms", exactOnly = true))
        assertNull(r.folderRowIndex(listOf("3do", "Roms"), "roms", exactOnly = true))
        assertEquals(1, r.folderRowIndex(listOf("3do", "Roms"), "roms", exactOnly = false)) // the only one, ignoring case
        assertNull(r.folderRowIndex(listOf("ROMS", "Roms"), "roms", exactOnly = false)) // two: never a guess
        assertEquals(2, r.folderRowIndex(listOf("ROMS", "Roms", "roms"), "roms", exactOnly = false))
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.PickerRead.isFolderRow("android:id/title"))
        assertFalse(com.example.sdcardautoloadforandroidsetup.data.PickerRead.isFolderRow("com.android.documentsui:id/breadcrumb_text"))
        // (2)(3) Arrival = the whole path bar (Thor: "Samsung SD card > Roms > ps2" is not Roms/roms/ps2).
        assertFalse(r.pathBarIs(listOf("Samsung SD card", "Roms", "ps2"), listOf("Roms", "roms", "ps2")))
        assertTrue(r.pathBarIs(listOf("Samsung SD card", "Roms", "roms", "ps2"), listOf("Roms", "roms", "ps2")))
        assertFalse(r.pathBarIs(listOf("Samsung SD card", "Roms", "Roms", "ps2"), listOf("Roms", "roms", "ps2"))) // case counts
        // (3)(4) The folder the app really holds (thor-perms.txt): Play! Roms/ps2, iiSU/NeoStation Roms, Dolphin Roms/gc + Roms/wii.
        assertEquals("75D7-DC5F:Roms/roms/ps2", r.treeId("/storage/75D7-DC5F", listOf("Roms", "roms", "ps2")))
        assertEquals("primary:ROMs/psx", r.treeId("/storage/emulated/0", listOf("ROMs", "psx")))
        assertEquals("75D7-DC5F:Roms/ps2", r.grantMismatch("75D7-DC5F:Roms/roms/ps2", listOf("75D7-DC5F:Roms/ps2")))
        assertEquals("75D7-DC5F:Roms", r.grantMismatch("75D7-DC5F:Roms/roms", listOf("75D7-DC5F:Roms", "75D7-DC5F:ES-DE")))
        assertEquals("75D7-DC5F:Roms/gc", r.grantMismatch("75D7-DC5F:Roms/roms/gc", listOf("75D7-DC5F:Roms/wii", "75D7-DC5F:Roms/gc")))
        assertNull(r.grantMismatch("75D7-DC5F:Roms/roms/ps2", listOf("75D7-DC5F:Roms/ps2", "75D7-DC5F:roms/ROMS/ps2".replace("roms/ROMS", "Roms/roms"))))
        assertNull(r.grantMismatch("primary:ROMs/psx", emptyList())) // no grant at all: not judged here
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val post = src.resolve("com/example/sdcardautoloadforandroidsetup/data/PostChecks.kt").readText()
        val open = taps.substringAfter("private fun openFoldersHeld(names: List<String>): String? {").substringBefore("\n    }")
        assertTrue(open.contains("pressFolderRow(name)") && !open.contains("TapHelper.press(Regex.escape(name)"))
        val came = taps.substringAfter("private fun cameTo(").substringBefore("\n    }")
        assertFalse(came.contains("> 12_000) return true")); assertTrue(came.contains("c.last().text.trim() == name"))
        assertTrue(taps.contains("Build72cRules.pathBarIs(bar, path)") && taps.contains("picksWanted += Build72cRules.treeId("))
        assertTrue(taps.contains("?: pickGrantProblem(script.packageName)"))
        // Front ends must hold the games root itself; Dolphin's library compared as whole paths; a name alone needs the same parent.
        assertTrue(post.contains("other != null -> notSet(\"it uses \$other, not \${want}\")"))
        assertTrue(post.contains("onThis.none { Build72cRules.sameFolder(it, gc.absolutePath) }") && post.contains("onThis.none { Build72cRules.sameFolder(it, wii.absolutePath) }"))
        assertTrue(post.contains("it.path.substringBeforeLast('/', \"\").equals(want.path.substringBeforeLast('/', \"\"), true)"))
        // Console Launcher on two screens: its task on screen 4 moved to the main screen.
        val stacks = listOf(
            "RootTask id=547 bounds=[0,0][1920,1080] displayId=0 userId=0",
            "  taskId=547: com.k2.consolelauncher/.MainActivity bounds=[0,0][1920,1080] userId=0 visible=true",
            "RootTask id=548 bounds=[0,0][1240,1080] displayId=4 userId=0",
            "  taskId=548: com.k2.consolelauncher/.MainActivity bounds=[0,0][1240,1080] userId=0 visible=true",
            "RootTask id=12 bounds=[0,0][1240,1080] displayId=4 userId=0",
            "  taskId=12: com.odin.dualscreen.assistant/.MainActivity bounds=[0,0][1240,1080] userId=0 visible=true").joinToString("\n")
        assertEquals(listOf(548), r.rootTasksOffMain(stacks, "com.k2.consolelauncher"))
        assertEquals(emptyList<Int>(), r.rootTasksOffMain(stacks, "com.iisulauncher"))
        assertEquals(setOf("com.k2.consolelauncher", "jr.brian.home"), r.MOVE_TO_MAIN_SCREEN) // 76y60: Jarngreipr (RG DDS, by hand 17 Dec)
        assertTrue(taps.contains("for (id in off) ShizukuShell.run(\"am display move-stack \$id 0\")"))
    }

    @Test fun pegasusHonestAndCaseExact72q() {
        val r = Build72cRules
        // Pegasus-launch (RP6): {file.documenturi} needs an exact grant per collection folder; a parent grant doesn't count.
        assertEquals("9C33-6BBD:Roms/n64", r.treeIdOf("/storage/9C33-6BBD/Roms/n64"))
        assertEquals("primary:Roms/3ds", r.treeIdOf("/storage/emulated/0/Roms/3ds"))
        val dirs = listOf("/storage/emulated/0/Roms/3ds", "/storage/9C33-6BBD/Roms/n64", "/storage/9C33-6BBD/Roms/Gc")
        assertEquals(dirs, r.pegasusMissingGrants(dirs, listOf("primary:Roms", "9C33-6BBD:Roms")))
        assertEquals(listOf("/storage/9C33-6BBD/Roms/n64"), r.pegasusMissingGrants(dirs, listOf("primary:Roms/3ds", "9C33-6BBD:Roms/Gc", "9C33-6BBD:Roms/N64")))
        assertEquals(emptyList<String>(), r.pegasusMissingGrants(dirs, listOf("primary:Roms/3ds", "9C33-6BBD:Roms/n64", "9C33-6BBD:Roms/Gc")))
        assertEquals(dirs, r.pegasusMissingGrants(dirs, null))
        assertTrue(r.pegasusGrantLine(listOf("3ds", "n64")).startsWith("In Pegasus: Start > Settings > Accessible Android directories > + > pick each games folder (3ds, n64)"))
        // Mupen held Roms/N64 for n64: a grant differing only in case is not the folder (its emulation process was refused).
        assertEquals("9C33-6BBD:Roms/N64", r.grantMismatch("9C33-6BBD:Roms/n64", listOf("9C33-6BBD:Roms/N64")))
        assertNull(r.grantMismatch("9C33-6BBD:Roms/n64", listOf("9c33-6bbd:Roms/n64")))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val peg = src.resolve("com/example/sdcardautoloadforandroidsetup/data/PegasusMeta.kt").readText()
        assertFalse(peg.contains("games start with")); assertTrue(peg.contains("systems listed (launch lines for "))
        assertTrue(vm.contains("val missing = r72.pegasusMissingGrants(cols.map { it.dir }, held)") && vm.contains("r72.pegasusGrantLine(missing.map"))
    }
    // ---- 72q: Mupen defaults + YabaSanshiro Play wall (RP6 run) ----
    @Test fun mupenYabaPlayWall72q() {
        val taps = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val wall = taps.substringAfter("private fun playWallCheck(pkg: String, app: String): String? {").substringBefore("\n    }\n")
        assertTrue(wall.contains("unproven += \"\$pkg:playwall\""))
        val yaba = taps.substringAfter("private fun yabaSetup(").substringBefore("fun mupenResolution(")
        assertTrue(yaba.contains("playWallCheck(pkg, \"YabaSanshiro 2 Pro\")"))
        assertTrue(yaba.contains("Build72cRules.YABA_FIRST_OPEN"))
        assertFalse(taps.contains("open it once (press START)"))
        val vm = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
            .resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("Build72cRules.playWallLine(it.name)")); assertTrue(vm.contains("TapScripts.unproven.clear()"))
        assertTrue(Build72cRules.playWallLine("YabaSanshiro 2 Pro").startsWith("YabaSanshiro 2 Pro: Google Play asks to buy it on this handheld"))
        assertTrue(Build72cRules.playWallLine("X").contains("don't press Buy"))
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        assertEquals("YabaSanshiro 2 Pro: open it, press START on its first page, and in its settings choose your saturn games folder. Your Saturn BIOS is already in your bios folder.",
            apps.first { it.getString("package") == "org.devmiyax.yabasanshioro2.pro" }.getJSONArray("byHandText").getString(0))
        // Mupen: list scrolled to its start before Find, choice read back, menu opened only when it is closed
        val mupen = taps.substringAfter("fun mupenDefaults(pkg: String, shortSide: Int)").substringBefore("val YABA_SETUP")
        assertTrue(mupen.contains("TapHelper.scrollAllToStart(pkg, 12)")); assertTrue(mupen.contains("Regex.escape(choice), 5_000"))
        assertTrue(mupen.contains("Step.IfNotShown(\"^Settings\$|^Profiles\$|^Display\$|^Input\$\""))
    }
    @Test fun nextCocoonOfficialRoute() {
        val r = Build72cRules
        // The folder linked is the one holding downloaded_media (ES-DE's own in the hand proof, else the artwork root).
        assertEquals(File("/storage/X/ES-DE"), r.cocoonLinkFolder(File("/storage/X/ES-DE/downloaded_media")))
        assertEquals(File("/storage/X/RGF Artwork"), r.cocoonLinkFolder(File("/storage/X/RGF Artwork/downloaded_media")))
        assertNull(r.cocoonLinkFolder(File("/storage/X/Pictures")))
        // Rotate 72n: Save & resync at y 620-695 of 720 (the bottom edge) is moved up before its press; nothing after 25 s = once more.
        assertTrue(r.nearBottomEdge(695, 720)); assertFalse(r.nearBottomEdge(500, 720))
        assertTrue(r.resyncLost(0, 25_000L, 1)); assertFalse(r.resyncLost(3, 25_000L, 1)); assertFalse(r.resyncLost(0, 24_000L, 1)); assertFalse(r.resyncLost(0, 60_000L, 2))
        // The 72n screen: "Prioritize ES-DE" is a switch with no readable state (left alone), Save & resync on the bottom edge.
        val f2 = File(listOf(File("../../GoldenCardBuild"), File("../../../GoldenCardBuild"), File(System.getProperty("user.home") + "/GoldenCardBuild")).first { it.isDirectory },
            "maps/rip.moth.cocoonshell/crawl-3.11-rotate-f2/45-esde-s1.xml")
        if (f2.isFile) {
            val node = Regex("<node [^>]*text=\"Prioritize ES-DE\"[^>]*>").find(f2.readText())!!.value
            assertTrue(node.contains("checkable=\"false\""))
        }
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val art = taps.substringAfter("fun cocoonArt(").substringBefore("private const val COCOON")
        assertFalse(art.contains("Prioritize")); assertFalse(Regex("Press\\(\"(?i)Unlink|pageTap\\(COCOON, \"[^\"]*Unlink").containsMatchIn(art))
        val press = taps.substringAfter("private fun cocoonResyncPress(").substringBefore("\n    }")
        assertTrue(press.contains("Build72cRules.nearBottomEdge(row.bounds.bottom, h)") && press.contains("Thread.sleep(1_500)"))
        // Behind the manifest flag: off, so the by-hand line (main's) shows until it is proven in RGF.
        val cocoon = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("package") == "rip.moth.cocoonshell" }
        assertTrue(cocoon.getBoolean("artLinkAuto")) // 72r: proven in RGF on the Flip 2 (Cocoon-72p); pending a second handheld
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("if (manifest.apps.any { it.packageName == COCOON_PKG && it.artLinkAuto })"))
        assertTrue(vm.contains("TapScripts.cocoonArt(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.cocoonLinkFolder(dest)"))
    }
    // ---- 72r: Konkr-72o (Xendroid scan crash, iiSU All Set restart, Vita3K already installed), Cocoon-72p ----
    @Test fun konkrCocoonFixes72r() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        // Xendroid: 72r's install-only demotion is undone in 72s (odin3Fixes72s); the 72r undo code never ships.
        assertFalse(taps.contains("xendroidUndoFolder"))
        // 74r (owner 2 Dec): the only data clear is Daijishō's, in its dead-path stop.
        assertEquals(listOf("\$DJ_PKG"), Regex("""ShizukuShell\.run\("pm clear ([^"]*)"""").findAll(taps).map { it.groupValues[1] }.toList())
        // iiSU (Konkr-72o ib3.xml / ia.xml texts): Detected Consoles lists consoles; Asset Prep's count; never red.
        val ib3 = listOf("07 Consoles", "07", "Detected Consoles", "Atari Lynx", "atarilynx", "RetroArch", "Bios", "Bios", "Capcom Play System I", "cps1",
            "RetroArch", "Capcom Play System II", "cps2", "RetroArch", "Capcom Play System III", "cps3", "RetroArch", "FinalBurn Neo", "fbneo", "RetroArch")
        assertEquals(5, r.iisuDetected(ib3))
        assertEquals(0, r.iisuDetected(listOf("10 All Set", "10", "All Set", "Standard", "System theme", "0 consoles", "Roms", "0")))
        assertEquals("0 / 30 console groups", r.iisuIndexing(listOf("08 Asset Prep", "Indexing ROMs", "0 / 30 console groups", "Folders", "waiting")))
        assertTrue(r.iisuStillIndexing("0 / 30 console groups").contains("still preparing"))
        assertEquals("NOT_CHECKED", r.partStatus(null, false, listOf(r.iisuStillIndexing(null))))
        assertTrue(taps.contains("n == 0 && iisuOpenedOnAllSet -> iisuRecheck(folder)"))
        // Vita3K: already Installed cards say so, with its data folder.
        assertEquals("/storage/9C33-6BBD/Vita3K", r.vitaPrefPath("pref-path: /storage/9C33-6BBD/Vita3K/\nother: 1\n"))
        assertEquals("Vita3K: Main Firmware and Font Package already installed (in /storage/9C33-6BBD/Vita3K), nothing picked",
            r.vitaAlreadyLine(listOf("Main Firmware", "Font Package"), "/storage/9C33-6BBD/Vita3K"))
        // Cocoon: the platform download is never parked; the relaunched page's Continue counts; never Update.
        val cocoon = taps.substringAfter("val COCOON_SETUP = Script(").substringBefore("const val COCOON_PLATFORMS_DONE")
        assertFalse(cocoon.contains("Step.Park(")); assertTrue(cocoon.contains("tap(\"^(Finish|Continue)\$\")"))
        val done = Regex(com.example.sdcardautoloadforandroidsetup.data.TapScripts.COCOON_PLATFORMS_DONE)
        assertTrue(done.containsMatchIn("You already have 115 platforms")); assertTrue(done.containsMatchIn("Finish")); assertFalse(done.containsMatchIn("Downloading… 13 / 115"))
        assertTrue(Regex(com.example.sdcardautoloadforandroidsetup.data.TapScripts.COCOON_UPDATE_BOX).matches("Cocoon 3.12 is out"))
        assertFalse(Regex("tapLabel\\(\"\\^?Update").containsMatchIn(cocoon))
        // Questions before Start: only what applies to the picked apps; the sheet's own app starts ticked.
        assertFalse(r.raAskApplies(setOf("rip.moth.cocoonshell"))); assertTrue(r.raAskApplies(null)); assertTrue(r.raAskApplies(setOf("com.flycast.emulator")))
        assertTrue(r.inScope("x", null)); assertFalse(r.inScope("org.devmiyax.yabasanshioro2.pro", setOf("rip.moth.cocoonshell")))
        assertTrue(vm.contains("sheetPick = if (only) emptySet() else setOf(pkgForId(id))"))
        assertTrue(vm.contains("val ticked = ownedTicked + sheetPick"))
        assertTrue(vm.contains("private fun beforeStartScope(): Set<String>? = askScope ?:")) // 72s: askScope first, then the picker's picks
    }
    // ---- 72r: Thor-72q (picker long lists and bottom bar, Console Launcher screen, RetroHrai root, Daijishō stray path) ----
    @Test fun thorPickerFixes72r() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // 1: Roms/roms holds 69 folders; wii/wiiu/xbox are rows 66-68 (about 6 rows a page): 8 pages weren't enough.
        assertTrue(r.PICKER_MAX_PAGES * 6 >= 69)
        val row = taps.substringAfter("private fun pressFolderRow(name: String): Boolean {").substringBefore("\n    }\n")
        assertTrue(row.contains("until Build72cRules.PICKER_MAX_PAGES")); assertFalse(row.contains("0..8"))
        assertTrue(row.indexOf("TapHelper.scrollAllToStart(PICKER, 30)") < row.indexOf("for (page in"))
        assertFalse(row.contains("if (!exactCase) { TapHelper.scrollAllToStart"))
        // 2: Thor p1/p3: the bar from y 912; a row at 917-950 is under it. Clicked by accessibility first, tapped only clear of the bar.
        assertFalse(r.clearOfBar(950, 912)); assertTrue(r.clearOfBar(900, 912))
        assertEquals(912, r.pickerBarTop(912, 1080, 369)); assertEquals(910, r.pickerBarTop(null, 1080, 369))
        assertTrue(row.indexOf("TapHelper.clickRow(") < row.indexOf("TapHelper.tapAt("))
        assertTrue(taps.contains("val stray = try { found && !fileWalk && strayPick() }"))
        // 3: Console Launcher moved back to the main screen before each wait and in allowedThen, not only at launch.
        assertTrue(taps.contains("if (pkg in Build72cRules.MOVE_TO_MAIN_SCREEN && (s is Step.WaitFor || s is Step.IfShown || s is Step.IfNotShown))"))
        assertTrue(taps.substringAfter("private fun allowedThen(").substringBefore("\n    }\n").contains("moveToMainScreen(pkg"))
        // 4: RetroHrai: 72s (thor72rFixes72s) keeps its own detected row (72q route) and walks to the games root only when it isn't one.
        val rh = taps.substringAfter("val RETROHRAI_SETUP = Script(").substringBefore("private val RETROHRAI_SCAN")
        assertTrue(rh.contains("Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms))"))
        // Daijishō (perms72q.txt: a stray Roms/roms path for Atari 7800): other saved paths are clicked off, then read back.
        val want = listOf(Regex("(?!.*primary).*" + Regex.escape("roms/atari7800") + "$"))
        assertTrue(r.strayPath("/tree/75D7-DC5F:Roms/roms", want)); assertFalse(r.strayPath("/tree/75D7-DC5F:Roms/roms/atari7800", want))
        assertFalse(r.strayPath("Synchronization paths (Click to remove)", want))
        val dj = taps.substringAfter("val DAIJISHO_SETUP = Script(").substringBefore("private const val DJ_PKG")
        assertTrue(!dj.contains("daijishoDropStray") && dj.indexOf("daijishoNoteExtra(wanted, short)") < dj.indexOf("PressId(\"android:id/button3\")"))
        assertTrue(dj.indexOf("daijishoPathsCheck(wanted, short)") > dj.indexOf("pickIn(d)"))
        val shell = src.resolve("com/example/sdcardautoloadforandroidsetup/data/ShellTap.kt").readText()
        assertTrue(shell.contains("\"clickRow\" -> t.clickRow("))
    }
    // ---- 72r: RP6-72q (PPSSPP picker already inside, stray bar pick vs auto-Allow, melonDS anchor, Mupen restart, memory) ----
    @Test fun rp6Fixes72r() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val helper = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapHelperService.kt").readText()
        // 1: "disk > PSP" when PSP is wanted = already there; PSP inside PSP or the storage alone is not.
        assertTrue(r.alreadyIn(listOf("disk", "PSP"), listOf("PSP"))); assertFalse(r.alreadyIn(listOf("disk"), listOf("PSP")))
        assertFalse(r.alreadyIn(listOf("disk", "Roms", "psp"), listOf("PSP"))); assertFalse(r.alreadyIn(listOf("disk", "psp"), listOf("PSP")))
        val pick = taps.substringAfter("private fun pickFolderWalk(").substringBefore("\n    /**")
        assertTrue(pick.contains("if (!already && !(hopped && openFolders(path.drop(1)) == null))"))
        assertTrue(vm.contains("if (s.blind && !force && err != null && taps.pickerReached) prefs.edit().remove(\"blindtried_\$pkg\").apply()"))
        // 2-4: no auto-Allow while a walk opens folders; a closed picker after a row press is a stray pick.
        assertTrue(helper.contains("if (holdAllow) return"))
        assertTrue(taps.contains("TapHelper.holdAllow = true\n        try { return openFoldersHeld(names) } finally { TapHelper.holdAllow = false }"))
        assertTrue(taps.contains("catch (_: StrayPick)"))
        // melonDS: its button only, never "Search ROMs".
        assertFalse(Regex("(?i)^SET ROM DIRECTORY$").containsMatchIn("Search ROMs")); assertTrue(Regex("(?i)^SET ROM DIRECTORY$").containsMatchIn("Set ROM directory"))
        assertFalse(taps.contains("\"(?i)SET ROM DIRECTORY\""))
        // 5: Mupen starts again between parts (RP6 ok.txt: two 15 s WaitFor timeouts after Back).
        val mupen = taps.substringAfter("fun mupenDefaults(pkg: String, shortSide: Int)").substringBefore("val YABA_SETUP")
        assertTrue(mupen.contains("val back = listOf(Step.Do { mupenRestart(pkg) })")); assertFalse(mupen.contains("Step.GamepadKey(4), Step.Pause(1_500)"))
        // 6: background apps closed before a heavy emulator, never a parked or compiling one.
        assertEquals(listOf("org.ppsspp.ppsspp", "com.iisulauncher"), r.toFreeBefore(listOf("org.ppsspp.ppsspp", "net.rpcsx", "com.iisulauncher", "com.github.stenzek.duckstation"),
            "com.github.stenzek.duckstation", setOf("net.rpcsx")))
        assertTrue("com.github.stenzek.duckstation" in r.HEAVY_APPS && "xyz.aethersx2.android" in r.HEAVY_APPS && "org.dolphinemu.dolphinemu" in r.HEAVY_APPS)
        assertTrue(vm.contains("TapScripts.openedThisRun.clear()"))
    }
    // ---- 72s: PROBLEM_LOG.md "29 Nov: Odin 3 Xendroid-only test" (Xendroid back in, S1-S4) ----
    @Test fun odin3Fixes72s() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        // 1: Xendroid's 72q setup is back in the run (not install-only); a crash after its scan names a game file.
        val xen = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("package") == "xendroid.compose" }
        assertFalse(xen.optBoolean("installOnly")); assertFalse(xen.optBoolean("byHand"))
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.TapScripts.SETUP.any { it.packageName == "xendroid.compose" })
        assertTrue(r.XENDROID_CRASH_LINE.contains("a game file there may be one it can't read"))
        assertTrue(vm.contains("if (crash != null) xendroidCrashTodo(pkg)"))
        // 2 (S1): the Odin 3 Xendroid-only run listed PPSSPP Gold and Mupen64Plus FZ Pro: only this run's apps, none = no box.
        val paid = listOf("org.ppsspp.ppssppgold", "org.mupen64plusae.v3.fzurita.pro", "io.recompiled.redream")
        val installed = setOf("org.ppsspp.ppssppgold", "org.mupen64plusae.v3.fzurita.pro")
        assertEquals(emptyList<String>(), r.paidAskList(paid, emptySet()) { r.inScope(it, setOf("xendroid.compose")) && it in installed })
        assertEquals(listOf("org.ppsspp.ppssppgold"), r.paidAskList(paid, emptySet()) { r.inScope(it, setOf("org.ppsspp.ppssppgold", "xendroid.compose")) && it in installed })
        assertEquals(installed.toList(), r.paidAskList(paid, emptySet()) { r.inScope(it, null) && it in installed }) // a whole run: as before
        assertEquals(2, Regex("Build72cRules.inScope\\(it, beforeStartScope\\(\\)\\)").findAll(vm).count())
        assertTrue(vm.contains("if (st.pickerOnly && st.pickerSelected.isNotEmpty()) st.pickerSelected.map(::pkgForId).toSet() else null"))
        // 3 (S2): a picker-only run asks about its folders before it starts.
        val confirm = vm.substringAfter("private fun confirmPickerNow() {").substringBefore("\n    }\n")
        assertTrue(confirm.indexOf("askFoldersThen") in 0 until confirm.indexOf("wizardPage = WIZARD_RUN_PAGE"))
        // 4 (S3): a games folder below the top of the storage, with 3+ system folders; one with games wins; artwork trees skipped.
        val root = java.nio.file.Files.createTempDirectory("rgf72s").toFile()
        try {
            fun mk(path: String, file: String? = null) { File(root, path).mkdirs(); if (file != null) File(root, "$path/$file").writeText("x") }
            mk("ES-DE/gamelists/snes", "gamelist.xml"); mk("ES-DE/gamelists/nes", "gamelist.xml"); mk("ES-DE/gamelists/gba", "gamelist.xml")
            mk("Android/data/x/psx"); mk(".hidden/snes"); mk(".hidden/nes"); mk(".hidden/gba")
            assertNull(com.example.sdcardautoloadforandroidsetup.data.RomFolders.deepSearch(root))
            mk("Games/snes"); mk("Games/nes"); mk("Games/gba") // empty system folders: a fallback only
            assertEquals(File(root, "Games"), com.example.sdcardautoloadforandroidsetup.data.RomFolders.deepSearch(root))
            mk("Emulation/ROMs/psx", "game.chd"); mk("Emulation/ROMs/ps2"); mk("Emulation/ROMs/xbox360")
            assertEquals(File(root, "Emulation/ROMs"), com.example.sdcardautoloadforandroidsetup.data.RomFolders.deepSearch(root)) // has games, deeper
            mk("Emulation/two") // fewer than 3 systems: never
            assertEquals("found inside Emulation/ROMs, not at the top of the storage", r.foundHow("${root}/Emulation/ROMs", root.path, null))
            assertEquals("", r.foundHow("${root}/Roms", root.path, null)); assertEquals("", r.foundHow("${root}/Roms/roms", root.path, null))
            assertEquals("your choice", r.foundHow("${root}/Emulation/ROMs", root.path, "${root}/Emulation/ROMs"))
        } finally { root.deleteRecursively() }
        val rf = src.resolve("com/example/sdcardautoloadforandroidsetup/data/RomFolders.kt").readText()
        val rr = rf.substringAfter("fun romsRoot(cardRoot: String): File? {").substringBefore("var DEEP_SEARCH") // romsRoot + foundWithoutPick
        assertTrue(rr.indexOf("confirmed[") < rr.indexOf("deeperRoot(cardRoot)")) // the confirmed folder still wins
        // 5 (S4): a picker-only run makes only its apps' systems' folders (Odin 3: 20 made for a Xendroid-only run).
        val all = listOf("arcade", "dreamcast", "mame", "naomi", "nds", "pcengine", "saturn", "switch", "xbox360", "psx")
        assertEquals(listOf("xbox360"), r.foldersToMake(all, com.example.sdcardautoloadforandroidsetup.data.FolderMap.systemsFor(listOf("xendroid.compose"))))
        assertEquals(all, r.foldersToMake(all, null))
        assertTrue(vm.contains("onlyPackages?.takeIf { _uiState.value.pickerOnly }?.let { com.example.sdcardautoloadforandroidsetup.data.FolderMap.systemsFor(it) }"))
    }
    // ---- 72s: XGDTool, install-only (owner, 29 Nov; github.com/Ashnar2602/XGDTool v1.4.4, applicationId com.xgdtool.android) ----
    @Test fun xgdToolInstallOnly72s() {
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val x = apps.first { it.getString("package") == "com.xgdtool.android" }
        assertTrue(x.getBoolean("installOnly"))
        val line = x.getJSONArray("byHandText").getString(0)
        assertTrue(line.contains("RGF Setup installs it") && line.contains("ISO, XISO, CSO, ZAR or a game folder") && line.contains("All files access") &&
            line.contains("RGF Setup never converts anything for you"))
        val pack = JSONObject(asset("golden-card-obtainium.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val o = pack.first { it.getString("id") == "com.xgdtool.android" }
        assertEquals("https://github.com/Ashnar2602/XGDTool", o.getString("url")); assertEquals("GitHub", o.getString("overrideSource"))
        assertEquals("^XGDTool-Android", JSONObject(o.getString("additionalSettings")).getString("apkFilterRegEx"))
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.TapScripts.SETUP.none { it.packageName == "com.xgdtool.android" }) // no screen script
        assertTrue(com.example.sdcardautoloadforandroidsetup.data.TapScripts.CONTROLS.none { it.packageName == "com.xgdtool.android" })
    }
    // ---- 72s: Thor 72r (PROBLEM_LOG.md "Thor 72r"; logs/thor-inv72r) ----
    @Test fun thor72rFixes72s() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // 1 (protected: aPS3e's PS3UPDAT.PUP file pick, passing on every run up to 72q): a FILE picker never gets the stray guard,
        // and "closed" is only an empty documentsui (fq3: the path bar scrolled out of view after the bios press, picker still open).
        val open = taps.substringAfter("private fun openFoldersHeld(names: List<String>): String? {").substringBefore("\n    }\n")
        assertTrue(open.contains("found && !fileWalk && strayPick()"))
        assertTrue(taps.substringAfter("private fun pickFolderWalk(path: List<String>, file: String? = null, root: String? = null): String? {").trimStart().startsWith("fileWalk = file != null"))
        val stray = taps.substringAfter("private fun strayPick(): Boolean {").substringBefore("\n    }\n")
        assertFalse(stray.contains("crumbs().isEmpty()")); assertTrue(stray.contains("Build72cRules.pickerGone(TapHelper.screen(PICKER).size)"))
        assertTrue(stray.contains("TapHelper.press(\"^Cancel$\", exact = true, pkg = PICKER, scroll = false)")) // the folder-picker Allow-box guard stays
        assertTrue(r.pickerGone(0)); assertFalse(r.pickerGone(7))
        val aps3e = taps.substringAfter("val APS3E_FIRMWARE = Script(").substringBefore("\n    }\n")
        assertTrue(aps3e.contains("Step.PickFile(\"PS3UPDAT.PUP\")"))
        // 2 (protected: RetroHrai's 72q route on plain ROMs, 9 handhelds): its own detected row = Grant x3 exactly as 72q; only
        // a games root that isn't a detected row (Thor Roms/roms) takes "Choose a different folder" and the X on "Needs access".
        assertTrue(r.retrohraiRootDetected(listOf("/storage/emulated/0/ROMs", "/storage/9C33-6BBD/ROMs"), "/storage/9C33-6BBD/ROMs"))
        assertTrue(r.retrohraiRootDetected(listOf("/storage/emulated/0/roms/"), "/storage/emulated/0/ROMs"))
        assertFalse(r.retrohraiRootDetected(listOf("/storage/emulated/0/ROMs", "/storage/75D7-DC5F/ROMs"), "/storage/75D7-DC5F/Roms/roms"))
        val rh = taps.substringAfter("val RETROHRAI_SETUP = Script(").substringBefore("private val RETROHRAI_SCAN")
        assertTrue(rh.contains("if (other == null || Build72cRules.retrohraiRootDetected(rows, roms!!.absolutePath)) runSteps(grant + grant + grant, \"com.retrohrai.launcher\")"))
        val grant = rh.substringAfter("val grant = listOf(").substringBefore("\n        )\n")
        assertTrue(grant.contains("Step.Press(\"Use this folder\", inPkg = PICKER, scroll = false)")) // the 72q grant, unchanged
        assertTrue(rh.contains("Step.Press(\"^Choose a different folder$\", exact = true, scroll = false)") && rh.contains("retrohraiDropNeedsAccess()"))
        // 3: Console Launcher's "75D7-DC5F › Roms/roms" (nested) and "SD card › ROMs" (flat) both match; a wizard reopened mid-way finishes.
        val nested = Regex(r.clFolderRegex(r.clFolderName(listOf("Roms", "roms"))))
        assertTrue(nested.containsMatchIn("75D7-DC5F › Roms/roms")); assertFalse(nested.containsMatchIn("75D7-DC5F › Roms"))
        val flat = Regex(r.clFolderRegex(r.clFolderName(listOf("ROMs"))))
        assertTrue(flat.containsMatchIn("SD card › ROMs") && flat.containsMatchIn("(card) › ROMs") && flat.containsMatchIn("Internal storage › ROMs"))
        val cl = taps.substringAfter("val CONSOLE_LAUNCHER_SETUP = Script(").substringBefore("private const val CL =")
        assertTrue(cl.contains("Step.WaitFor(\"^Make Console Launcher your home screen$|\$home|\$where|^Update available$\", 30_000)") && cl.contains("Step.IfShown(where, rest),"))
        // 4/5: Daijishō: only the chosen storage's folder; its line whole and case-exact.
        val dirs = taps.substringAfter("private fun daijishoDirs(cardRoot: String, system: String): List<java.io.File> =").substringBefore("\n\n")
        assertFalse(dirs.contains("RomFolders.INTERNAL")); assertTrue(dirs.contains("RomFolders.find(cardRoot, system)"))
        val card = Regex(r.daijishoPathRegex(r.treeIdOf("/storage/75D7-DC5F/Roms/roms/xbox360")))
        assertTrue(card.matches("/tree/75D7-DC5F:Roms/roms/xbox360")); assertFalse(card.matches("/tree/primary:ROMs/Xbox360")); assertFalse(card.matches("/tree/75D7-DC5F:Roms/Xbox360"))
        val inside = Regex(r.daijishoPathRegex(r.treeIdOf("/storage/emulated/0/ROMs/Xbox360")))
        assertTrue(inside.matches("/tree/primary:ROMs/Xbox360")); assertFalse(inside.matches("/tree/primary:ROMs/xbox360"))
        // Citra's line from a file older than the script isn't read as this run's.
        assertTrue(r.staleSettings(1_000L, 100_000L)); assertFalse(r.staleSettings(99_500L, 100_000L)); assertFalse(r.staleSettings(1_000L, 0L))
        // 6: RGF in front: the live window list, never the LAST ANR snapshot (dumpsys-window-rgf-front.txt: line 872 vs 1423).
        val dump = listOf(File("../../GoldenCardBuild"), File("../../../GoldenCardBuild"), File(System.getProperty("user.home") + "/GoldenCardBuild")).first { it.isDirectory }
            .resolve("logs/thor-inv72r/dumpsys-window-rgf-front.txt")
        if (dump.isFile) {
            val t = dump.readText()
            assertTrue(r.frontIs(t, "com.retrogodfox.rgfsetup", false)); assertFalse(r.frontIs(t, "com.neogamelab.neostation", false))
        }
        val synth = "WINDOW MANAGER LAST ANR (dumpsys window lastanr)\n  mTopFocusedDisplayId=0\nWINDOW MANAGER DISPLAY CONTENTS (dumpsys window displays)\n  Display: mDisplayId=0\n  mCurrentFocus=Window{1 u0 com.old/.A}\n" +
            "WINDOW MANAGER DISPLAY CONTENTS (dumpsys window displays)\n  Display: mDisplayId=0\n  mCurrentFocus=Window{2 u0 com.retrogodfox.rgfsetup/.M}\nWINDOW MANAGER WINDOWS (dumpsys window windows)\n  mTopFocusedDisplayId=0\n"
        assertTrue(r.frontIs(synth, "com.retrogodfox.rgfsetup", false)); assertFalse(r.frontIs(synth, "com.old", false))
        assertTrue(taps.contains("Build72cRules.frontIs(String(ShizukuShell.run(\"dumpsys window\").out), pkg, orPicker, mainDisplay.toString())")) // gammaos: + GammaOS main screen (RG DS, 2 Dec)
    }
    // ---- 72s: RP6 72r (PROBLEM_LOG.md "RP6 72r") ----
    @Test fun rp6Fixes72s() {
        val r = Build72cRules
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        // 1: Cocoon's Home (investigate-72r-rp6 01): X | Y | R1 | 8:36 AM, then 8:37, 8:38: nothing there is progress.
        fun progress(texts: List<String>) = texts.filter { r.progressWorthy(it) }.joinToString(" | ")
        val home1 = listOf("X", "Y", "R1", "8:37 AM"); val home2 = listOf("X", "Y", "R1", "8:38 AM")
        assertEquals("", progress(home1)); assertEquals(progress(home1), progress(home2)) // the clock ticking is not a change
        assertFalse(r.progressWorthy("20:15")); assertFalse(r.progressWorthy("L2")); assertFalse(r.progressWorthy("A"))
        assertTrue(r.progressWorthy("Downloading… 13 / 115")); assertTrue(r.progressWorthy("45%")); assertTrue(r.progressWorthy("file 12 of 142"))
        assertFalse(r.waitMayBeLong(true, 60_000)); assertFalse(r.waitMayBeLong(true, 59_000)); assertTrue(r.waitMayBeLong(false, 300_000))
        assertTrue(r.waitMayBeLong(true, 90_000)) // Obtainium's optional 90 s import wait keeps its old behaviour
        val cocoon = taps.substringAfter("val COCOON_SETUP = Script(").substringBefore("const val COCOON_PLATFORMS_DONE")
        assertTrue(cocoon.contains("Step.WaitFor(pages, 59_000, optional = true)"))
        assertTrue(taps.contains("is Step.WaitFor -> if (!waitFor(s.regex, s.timeoutMs, pkg, mayBeLong = Build72cRules.waitMayBeLong(s.optional, s.timeoutMs))"))
        assertTrue(taps.substringAfter("internal fun progressText(pkg: String): String = try {").substringBefore("} catch").contains("Build72cRules.progressWorthy(t)"))
        // 2: a file past the press's scrolling is found with the picker's Search; X1 Box's set-up proof is its own screen.
        assertEquals("mcpx_1.0.bin", r.searchText("mcpx_1.0.bin")); assertEquals("Complex_4627.bin", r.searchText("Complex_4627.bin"))
        assertEquals("", r.searchText("a b;rm")) // never typed into a shell when it isn't a plain name
        assertTrue(taps.contains("if (!found && pickerSearch(file)) return null"))
        val search = taps.substringAfter("private fun pickerSearch(file: String): Boolean {").substringBefore("\n    }\n")
        assertTrue(search.contains(":id/option_menu_search") && search.contains("keyevent 66"))
        assertTrue("com.izzy2lost.x1box" in r.STATE_BY_SCREEN); assertTrue(vm.contains("if (pkg in r.STATE_BY_SCREEN) return false"))
        assertTrue(vm.indexOf("if (pkg in r.STATE_BY_SCREEN) return false") < vm.indexOf("prefs.getStringSet(\"state_\$doneKey\", null)?.let { saved -> if (!r.stateKept(saved, appStatePaths(pkg))) return cleared() }"))
        // 3: blackbox pictures straight to file; force-stop (only apps this run opened, never parked) before heavy emulators.
        val box = taps.substringAfter("private fun blackBox(script: Script, pad: Pad, err: String) {").substringBefore("\n    }\n")
        assertTrue(box.contains("MainScreen.screenshotTo(")); assertFalse(box.contains("compress("))
        assertTrue(taps.contains("ShizukuShell.run(\"am force-stop \$p\")")); assertFalse(taps.contains("am kill-all"))
        assertTrue(vm.contains("takeLast(300)"))
        // 4: Connect writes the gamelists first; an unfinished RetroHrai is "by hand", never red.
        val connect = vm.substringAfter("fun connectArt() {").substringBefore("for (f in todo)")
        assertTrue(connect.contains("writeArtGamelists(sd, dest)"))
        val rh = taps.substringAfter("fun retroHraiArt(root: List<String>) = Script(").substringBefore("Step.WaitGone(\"Building your library\"")
        assertTrue(rh.contains("lastSkipped = Build72cRules.RETROHRAI_NOT_SET_UP; NEXT"))
        assertTrue(vm.contains("if (err == null) return taps.lastSkipped.takeIf { it.isNotEmpty() }?.let { \"by hand: \$it\" } ?: done"))
    }
    // ---- 72s: X1 Box BIOS (owner, 29 Nov): recognised by content = set; else only the BIOS step by hand, never red ----
    @Test fun x1BoxUnrecognisedBiosByHand72s() {
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val x1 = taps.substringAfter("val X1BOX_SETUP = Script(").substringBefore("\n    }\n")
        // Not both recognised (another flash BIOS version, or none): an info note and the by-hand tag, then the games folder as always.
        val skip = x1.substringAfter("Step.IfShown(X1BOX_WIZARD, (if (!bios) listOf(Step.Do {").substringBefore("}) else listOf(")
        assertTrue(skip.contains("unproven += \"\$X1BOX:bios\"") && skip.contains("problem = false"))
        assertFalse(skip.contains("return@Do \"")) // no error: the setup isn't red
        assertTrue(x1.indexOf("toGames,") > x1.indexOf("(if (!bios)")) // the games folder step follows either way
        assertTrue(x1.contains("Step.PickFile(X1_MCPX)") && x1.contains("Step.PickFile(X1_FLASH)")) // picked by the real file name found
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val m = apps.first { it.getString("package") == "com.izzy2lost.x1box" }
        assertFalse(m.optBoolean("installOnly")); assertFalse(m.optBoolean("byHand"))
        val line = m.getJSONArray("byHandLines").getJSONObject(0)
        assertEquals("unproven:bios", line.getString("when"))
        assertEquals("X1 Box: pick your own MCPX boot ROM and flash BIOS in X1 Box's settings (RGF didn't recognise yours)", line.getString("text"))
        val pkg = "com.izzy2lost.x1box"
        assertTrue(ByHandRules.shown("unproven:bios", pkg, emptyList(), false, false, false, setOf("$pkg:bios")))
        assertFalse(ByHandRules.shown("unproven:bios", pkg, emptyList(), false, false, false, emptySet())) // recognised and set: no line
    }
    // ---- 72t: RP6 72s protected check (PROBLEM_LOG.md "RP6 72s") ----
    @Test fun rp6ProtectedFixes72t() {
        val rf = com.example.sdcardautoloadforandroidsetup.data.RomFolders
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // 1: the RP6 layout: internal Roms/3ds with Majora's Mask (more files), the card's Roms/n3ds with one game.
        val root = java.nio.file.Files.createTempDirectory("rgf72t").toFile()
        val saved = rf.INTERNAL_FOR_TESTS
        try {
            val card = File(root, "card"); val inside = File(root, "internal")
            File(card, "Roms/n3ds").mkdirs(); File(card, "Roms/n3ds/Crosswords Plus (USA).cci").writeText("x")
            File(inside, "Roms/3ds").mkdirs(); for (n in listOf("mm3d.3ds", "update.cia", "a.zip")) File(inside, "Roms/3ds/$n").writeText("x")
            rf.INTERNAL_FOR_TESTS = inside.absolutePath
            // Before 72t: a stale saved pick (n3ds=internal) or the file count sent 3DS to internal. 76y7 (owner, 7 Dec): no answer
            // this run = the card; the file count no longer decides (the question asks instead).
            assertEquals(emptyMap<String, String>(), rf.resolve(card.absolutePath, emptyMap()).filterKeys { it == "n3ds" })
            assertEquals(mapOf("n3ds" to inside.absolutePath), rf.resolve(card.absolutePath, mapOf("n3ds" to true)).filterKeys { it == "n3ds" })
            // 72t: the card's games folder confirmed (S2 "Use this" or Your folders): the card for every system ...
            assertEquals(emptyMap<String, String>(), rf.resolve(card.absolutePath, emptyMap(), confirmedOnCard = true).filterKeys { it == "n3ds" })
            // ... unless THIS run's Systems page chose internal for it.
            assertEquals(mapOf("n3ds" to inside.absolutePath), rf.resolve(card.absolutePath, mapOf("n3ds" to true), confirmedOnCard = true).filterKeys { it == "n3ds" })
        } finally { rf.INTERNAL_FOR_TESTS = saved; root.deleteRecursively() }
        val apply = vm.substringAfter("private fun applyRomPlaces() {").substringBefore("\n    }\n")
        assertTrue(apply.contains("RomFolders.resolve(card, romPlacesThisRun, confirmedOnCard = onCard,")); assertFalse(apply.contains("romPicks()"))
        assertTrue(vm.contains("runGamesFolder = ask?.games?.takeIf { it.isNotBlank() }"))
        val az = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.first { it.getString("package") == "org.azahar_emu.azahar" }
        assertTrue(az.getJSONArray("byHandLines").let { a -> (0 until a.length()).any { a.getJSONObject(it).getString("text").contains("Select applications folder") } })
        // 2: a cleared app's one blind try goes with its data; Try again always passes the guard.
        val cleared = vm.substringAfter("fun cleared(): Boolean {").substringBefore("return false")
        assertTrue(cleared.contains(".remove(\"blindtried_\$pkg\")") && cleared.contains(".remove(\"tapdone_\$pkg\")"))
        val retry = vm.substringAfter("fun retryApp(pkg: String) {").substringBefore("\n    }\n")
        assertTrue(retry.indexOf("prefs.edit().remove(\"blindtried_\$pkg\").apply()") in 0 until retry.indexOf("startCascadeNow("))
        // 3: Console Launcher's late "Update available" box: Later, then Home, wherever Home is waited for.
        val cl = taps.substringAfter("val CONSOLE_LAUNCHER_SETUP = Script(").substringBefore("private const val CL =")
        assertTrue(cl.contains("Step.WaitFor(\"\$home|^Update available\$\", 20_000)") && cl.contains("clTap(\"^Later\$\", \"^Update available\$\")"))
        assertEquals(2, Regex("\\*toHome\\.toTypedArray\\(\\)").findAll(cl).count())
        assertFalse(Regex("clTap\\(\"\\^Update").containsMatchIn(cl)) // never Update
    }
    // ---- 72t: Console Launcher Home in both layouts (Thor 72s, logs/thor-cl-home) ----
    @Test fun clHomeBothLayouts72t() {
        val r = Build72cRules
        val home = Regex(r.CL_HOME); val grid = Regex(r.CL_GRID)
        // List layout (Rotate/RP6): unchanged route, App Settings dock action.
        val list = listOf("Android Games", "An icon that represents the App Settings dock action.")
        assertTrue(list.any { home.containsMatchIn(it) }); assertFalse(list.any { grid.containsMatchIn(it) })
        // Grid layout (Thor's second-screen copy, h2-windows.xml): CL's own content-descs.
        val f = listOf(File("../../GoldenCardBuild"), File("../../../GoldenCardBuild"), File(System.getProperty("user.home") + "/GoldenCardBuild")).first { it.isDirectory }
            .resolve("logs/thor-cl-home/h2-windows.xml")
        val gridTexts = if (f.isFile) Regex("<node [^>]*>").findAll(f.readText()).filter { it.value.contains("package=\"com.k2.consolelauncher\"") }
            .map { m ->
                val text = Regex(" text=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
                text.ifBlank { Regex(" content-desc=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty() }
            }
            .filter { it.isNotBlank() }.toList() else listOf("Profile", "App Drawer", "Icon layout", "The icon of the Android Games shortcut.")
        assertTrue(gridTexts.any { home.containsMatchIn(it) }); assertTrue(gridTexts.any { grid.containsMatchIn(it) })
        assertFalse(gridTexts.any { it.contains("App Settings dock action") }); assertTrue(gridTexts.contains("Profile"))
        // AYN's panel "Settings" is never Home (only CL's own nodes are read, and "Settings" isn't a Home marker).
        assertFalse(home.containsMatchIn("Settings"))
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val open = taps.substringAfter("private fun clOpenSettings(home: String): String? {").substringBefore("\n    }\n")
        assertTrue(open.indexOf("App Settings dock action") < open.indexOf("clTap(\"^Profile$\", home)"))
        assertTrue(open.contains("clTap(\"^Settings$\", \"^Profile$\")"))
        val cl = taps.substringAfter("val CONSOLE_LAUNCHER_SETUP = Script(").substringBefore("private const val CL =")
        assertTrue(cl.contains("val home = Build72cRules.CL_HOME") && cl.contains("Step.Do { clOpenSettings(home) }"))
        assertTrue(cl.contains("Step.WaitFor(\"^Make Console Launcher your home screen\$|\$home|\$where|^Update available\$\", 30_000)")) // 75q: the update box can be the first thing up
    }
    // ---- 72u (REVIEW_FABLE_29NOV.md): ANR fix, run folder kept for Continue/Try again, PPSSPP reset only on cleared data, deep search off ----
    @Test fun frozenMainFixes72u() {
        val r = Build72cRules
        val rf = com.example.sdcardautoloadforandroidsetup.data.RomFolders
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val vm = src.resolve("com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val taps = src.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        // ANR (Thor 72t trace: folderAskAnswer > applyRomPlaces > resolve > ... > listFiles on main): "Use this" walks off main.
        val answer = vm.substringAfter("fun folderAskAnswer(answer: String) {").substringBefore("\n    }\n")
        val use = answer.substringAfter("if (answer == \"use\" && start != null) {")
        // 1.0.0: the walk and the per-system question's look both run inside runScope.launch.
        assertTrue(use.indexOf("runScope.launch {\n                val asks = try { applyRomPlaces(); onlyRomAsks() }") >= 0)
        assertFalse(Regex("\\n\\s*applyRomPlaces\\(\\)\\n").containsMatchIn(use)) // never a bare call on the main thread
        assertTrue(vm.substringAfter("fun scanArt() {").substringBefore("val sd =").contains("Looper.getMainLooper()) { runScope.launch { scanArt() }; return }"))
        assertTrue(vm.contains("fun exportLogThen(then: (File) -> Unit) {\n        viewModelScope.launch(Dispatchers.IO) {"))
        assertTrue(vm.contains("lookingAtGames = true"))
        assertTrue(r.ownAnrText("RGF Setup isn't responding")); assertTrue(r.ownAnrText("RGF Setup isn’t responding")); assertFalse(r.ownAnrText("NeoStation isn't responding"))
        assertTrue(taps.contains("ownAnrWait() // 72u"))
        val act = src.resolve("com/example/sdcardautoloadforandroidsetup/MainActivity.kt").readText()
        assertTrue(act.contains("if (BuildConfig.DEBUG) android.os.StrictMode.setThreadPolicy("))
        // One look per storage per run (found folders cached; cleared at run start and when a folder is confirmed).
        val rr = src.resolve("com/example/sdcardautoloadforandroidsetup/data/RomFolders.kt").readText().substringAfter("fun romsRoot(cardRoot: String): File? {").substringBefore("var DEEP_SEARCH") // romsRoot + foundWithoutPick
        assertTrue(rr.contains("rootCache[cardRoot.trimEnd('/')]?.let { return it }"))
        assertTrue(vm.contains("TapScripts.openedThisRun.clear(); RomFolders.forgetDeeper()"))
        // Deep search off for 1.0.0: a games folder below the storage's top isn't taken by itself (S2's Change still is).
        assertFalse(rf.DEEP_SEARCH)
        val root = java.nio.file.Files.createTempDirectory("rgf72u").toFile()
        try {
            for (s in listOf("psx", "ps2", "snes")) File(root, "Emulation/ROMs/$s").mkdirs()
            File(root, "Emulation/ROMs/psx/a.chd").writeText("x")
            rf.forgetDeeper()
            assertNull(rf.romsRoot(root.absolutePath))
            File(root, "Roms/psx").mkdirs(); rf.forgetDeeper()
            assertEquals(File(root, "Roms"), rf.romsRoot(root.absolutePath)) // 72q's top-level Roms
        } finally { root.deleteRecursively(); rf.forgetDeeper() }
        // The run's games folder and Systems answers persist for Continue and Try again; a new run's questions reset them.
        assertTrue(vm.contains("get() = prefs.getStringSet(RUN_ROM_PLACES, null)") && vm.contains("get() = prefs.getString(RUN_GAMES_FOLDER, null)"))
        assertTrue(vm.substringAfter("fun systemsNext(next: Int) {").substringBefore("viewModelScope").contains("romPlacesThisRun = emptyMap(); runGamesFolder = null"))
        assertTrue(vm.substringAfter("private fun askFoldersThen(start: () -> Unit) {").substringBefore("runScope.launch").contains("romPlacesThisRun = emptyMap(); runGamesFolder = null"))
        val retry = vm.substringAfter("fun retryApp(pkg: String) {").substringBefore("\n    }\n")
        assertFalse(retry.contains("runGamesFolder =") || retry.contains("romPlacesThisRun ="))
        val apply = vm.substringAfter("private fun applyRomPlaces() {").substringBefore("\n    }\n")
        assertTrue(apply.contains("?: runGamesFolder") && apply.contains("RomFolders.resolve(card, romPlacesThisRun, confirmedOnCard = onCard,"))
        assertFalse(apply.contains("romPicks()")) // saved rom_places never applied by themselves
        // PPSSPP: the one try is void only when its mark in the app's own data folder is known to be gone (a pm clear).
        assertTrue(r.blindDataCleared(false)); assertFalse(r.blindDataCleared(true)); assertFalse(r.blindDataCleared(null))
        val guard = vm.substringAfter("if (s.blind && !force) {\n                // Only-mode").substringBefore("\n            }\n")
        assertTrue(guard.contains("Build72cRules.blindDataCleared(blindMarkThere(pkg))") && guard.contains("'s settings were reset, so it is set up again"))
        assertTrue(guard.indexOf("blindDataCleared") < guard.indexOf("result(name, pkg, part, RunStatus.FAILED, \"tried once already;"))
        assertFalse(vm.contains("blindRunsAgain") || vm.contains("already tried once for this install, set it by hand"))
        assertTrue(vm.contains("touch /sdcard/Android/data/\$pkg/files/\" + com.example.sdcardautoloadforandroidsetup.data.Build72cRules.BLIND_TRY_MARK"))
    }
}
