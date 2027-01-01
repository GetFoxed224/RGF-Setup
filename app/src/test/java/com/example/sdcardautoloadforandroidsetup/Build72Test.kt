package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.ByHandRules
import com.example.sdcardautoloadforandroidsetup.data.FileEdits
import com.example.sdcardautoloadforandroidsetup.data.PageTables
import com.example.sdcardautoloadforandroidsetup.data.PickRules
import com.example.sdcardautoloadforandroidsetup.data.PickerRead
import com.example.sdcardautoloadforandroidsetup.data.RendererRules
import com.example.sdcardautoloadforandroidsetup.data.WindowRules
import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Build 72 (BUILD72_SPEC 23): replays the real crawl dumps (copied from GoldenCardBuild\maps into
 * app/src/test/resources/crawl, file names keep their crawl names) through every rule this build adds or changes.
 */
class Build72Test {
    // ---------------- dump reading ----------------

    private data class Node(val text: String, val id: String, val pkg: String, val l: Int, val t: Int, val r: Int, val b: Int, val checked: Boolean)

    private fun unXml(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&apos;", "'").replace("&#10;", "\n").replace("&lt;", "<").replace("&gt;", ">")

    /** Every node with a text or description, in tree order (as TapHelper.screen reads them: label = text, else description). */
    private fun nodes(f: File): List<Node> = Regex("<node [^>]*>").findAll(f.readText()).mapNotNull { m ->
        val n = m.value
        fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(n)?.groupValues?.get(1).orEmpty()
        val label = unXml(a("text")).ifBlank { unXml(a("content-desc")) }
        if (label.isBlank()) return@mapNotNull null
        val bb = Regex("\\[(-?\\d+),(-?\\d+)]\\[(-?\\d+),(-?\\d+)]").find(a("bounds"))?.groupValues?.drop(1)?.map { it.toInt() } ?: listOf(0, 0, 0, 0)
        Node(label, a("resource-id"), a("package"), bb[0], bb[1], bb[2], bb[3], a("checked") == "true")
    }.toList()

    private fun res(path: String): File = File(javaClass.classLoader!!.getResource("crawl/$path")!!.toURI())
    private fun dir(path: String): List<File> = res(path).listFiles()!!.filter { it.name.endsWith(".xml") }.sortedBy { it.name }
    private fun boxes(f: File, pkgPart: String = "documentsui") = nodes(f).filter { it.pkg.contains(pkgPart) }.map { PickRules.Box(it.text, it.id, it.l, it.t, it.r, it.b) }

    // ---------------- 23.1 Vulkan: DuckStation, NetherSX2, NetherSX2-Turnip 4248, Classic 3668 ----------------

    private val vkApps = mapOf(
        "com.github.stenzek.duckstation" to "Automatic",
        "xyz.aethersx2.android" to "OpenGL",
        "xyz.aethersx2.tturnip" to "Vulkan",
        "xyz.aethersx2.cturnip" to "Vulkan")

    @Test fun vulkanPagesRecognisedFromEveryDump() {
        for (pkg in vkApps.keys) for (f in dir("vulkan/$pkg")) {
            val texts = nodes(f).filter { it.pkg == pkg }.map { it.text.trim() }
            assertEquals("$pkg ${f.name}", listOf(f.name.substringBefore("__")), PageTables.pagesOf(PageTables.VULKAN, texts))
        }
    }

    @Test fun vulkanRowEntryAndReadBack() {
        for ((pkg, start) in vkApps) {
            val target = RendererRules.target(pkg)!!
            fun rows(name: String) = nodes(dir("vulkan/$pkg").first { it.name.contains(name) }).filter { it.pkg == pkg }.map { it.text to it.id }
            assertEquals("$pkg before", start, RendererRules.value(rows("90-vk-before")))
            // The dialog: its own title is not the row, the entry is exactly the target (never "Hardware (OpenGL)" or "Software").
            assertNull(RendererRules.value(rows("91-vk-dialog")))
            assertTrue(RendererRules.dialogOpen(rows("91-vk-dialog")))
            assertFalse(RendererRules.dialogOpen(rows("90-vk-before")))
            assertEquals(target, RendererRules.entry(rows("91-vk-dialog"), pkg))
            assertEquals("$pkg after (the proof)", target, RendererRules.value(rows("92-vk-after")))
        }
        assertEquals("Hardware (Vulkan)", RendererRules.target("com.github.stenzek.duckstation"))
        assertEquals("Vulkan", RendererRules.target("xyz.aethersx2.android"))
        assertNull(RendererRules.target("com.armsx2")) // not in the owner's list
    }

    @Test fun turnipBuildsAreAlreadyVulkanSoTheDialogIsSkipped() {
        for (pkg in listOf("xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip")) {
            val rows = nodes(dir("vulkan/$pkg").first { it.name.contains("90-vk-before") }).filter { it.pkg == pkg }.map { it.text to it.id }
            assertEquals(RendererRules.target(pkg), RendererRules.value(rows))
        }
    }

    @Test fun vulkanStepsAreInAllFourControlsScripts() {
        val src = source("data/TapScripts.kt")
        assertTrue(Regex("""addGames\(pad, "psx", "PlayStation", "DuckStation"\) \+[^\n]*\n[^\n]*fabAdd[^\n]*\n\s*vulkanSteps\("DuckStation"\)""").containsMatchIn(src))
        assertEquals(3, Regex("netherGames\\(pad, \"NetherSX2[^\"]*\"\\) \\+ vulkanSteps\\(").findAll(src).count())
    }

    // ---------------- 23.2 Picker ----------------

    @Test fun pickerReadsWhereItOpened() {
        for (f in dir("picker").filter { it.name.contains("__") })
            assertEquals(f.name, f.name.substringBefore("__"), PickerRead.place(boxes(f)))
    }

    @Test fun drawerRowNotTheBreadcrumb() {
        // Rotate, Daijisho 09-roots: "SanDisk SD card" is both the breadcrumb (top 120) and the drawer row (top 249).
        val items = boxes(dir("picker").first { it.name.startsWith("folder__") })
        assertTrue(items.count { it.text == "SanDisk SD card" } >= 2)
        val row = PickerRead.drawerRow(items, "SanDisk SD card")!!
        assertEquals(249, row.top)
        assertFalse(row.viewId.endsWith("breadcrumb_text"))
        // The breadcrumb still says the card: the arrival check passes there, and fails for internal storage.
        assertTrue(PickerRead.onStorage(items, "SanDisk SD card"))
        assertFalse(PickerRead.onStorage(items, "RG Rotate"))
    }

    @Test fun unknownCardLabelIsTheOnlyOtherStorage() {
        val rotate = boxes(dir("picker").first { it.name.startsWith("root__") })
        assertEquals("SanDisk SD card", PickerRead.cardRow(rotate, listOf("RG Rotate"))?.text)
        // Files behind the drawer (RP6: "tap", "PaidAPKs") are never drawer rows.
        val rp6 = boxes(dir("picker").first { it.name.startsWith("rp6-") })
        val rows = PickerRead.drawerRows(rp6).map { it.text }
        assertTrue(rows.contains("Retroid Pocket 6"))
        assertFalse(rows.contains("tap") || rows.contains("PaidAPKs"))
    }

    @Test fun arrivalCheckFailsCleanlyWhenTheBreadcrumbIsElsewhere() {
        // Rotate, Cocoon 11-roots: the picker is on internal storage ("RG Rotate"), not the card.
        val items = boxes(dir("picker").first { it.name.startsWith("root__") })
        assertFalse(PickerRead.onStorage(items, "SanDisk SD card"))
        assertEquals("RG Rotate", PickRules.firstCrumb(items))
    }

    @Test fun downloadsArrival() {
        assertTrue(PickerRead.inDownloads(boxes(dir("picker").first { it.name.startsWith("downloads__") })))
        assertFalse(PickerRead.inDownloads(boxes(dir("picker").first { it.name.startsWith("recent__") })))
        assertEquals("picked primary:ROMs/psx", PickerRead.proof(true, "0", listOf("ROMs", "psx")))
        assertEquals("picked 9C33-6BBD:Roms/Switch", PickerRead.proof(false, "9C33-6BBD", listOf("Roms", "Switch")))
    }

    // ---------------- 23.4 Dead steps (the coverage tool's list, BUILD72_SPEC 4) ----------------

    private fun source(rel: String): String =
        listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$rel"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$rel")).first { it.isFile }.readText()

    @Test fun deadStepsAreGone() {
        val src = source("data/TapScripts.kt")
        for (gone in listOf("Step.IfShown(\"^Custom folder$\"", "Step.Find(\"Custom folder\")", "Step.IfShown(\"Turnip driver is recommended\"",
            "Step.IfShown(\"^Welcome\", listOf(Step.Press(\"Get started|Next\"", "Step.WaitGone(\"^Add a platform$\"", "Game folder properties\", 8_000",
            "val GOPHER64_SETUP", "val AZAHAR_OVERLAY", /* ARMSX1_RA is back in 76x4 (ARMSX1 0.7.0 has the page) */ "Step.WaitFor(\"^Overlay Options$\""))
            assertFalse("still in TapScripts.kt: $gone", src.contains(gone))
        assertTrue(src.contains("val EXTRAS = emptyList<Script>()"))
        // 76x4: ARMSX1 0.7.0 has a RetroAchievements page again, so ARMSX1_RA is back in RA_LOGINS (gated by version).
        assertTrue(Regex("val RA_LOGINS = listOf\\([^)]*ARMSX1_RA").containsMatchIn(src))
        assertFalse(Regex("val SETUP = [^\\n]*GOPHER64").containsMatchIn(src))
        // melonDS and Nightly: no "Enable RetroAchievements" switch; only WatermelonDS passes one.
        assertEquals(1, Regex("Step.SetSwitch\\(\"Enable RetroAchievements\", true, absentOk = true\\)").findAll(src).count())
        // aPS3e: Key Mappers rows are never tapped.
        assertFalse(src.contains("Step.Press(\"L3:.*\""))
        assertFalse(src.contains("Step.Press(\"Key Mappers\""))
    }

    // ---------------- 23.5 by-hand data ----------------

    private data class Line(val whenShown: String, val text: String)
    private data class App(val name: String, val packageName: String, val byHand: Boolean, val manual: List<String>, val byHandLines: List<Line>)
    private data class Manifest(val apps: List<App>)

    /** manifest.json read the way AppManifest.parse reads it (byHandText for a by-hand app, else manual), without org.json. */
    @Suppress("UNCHECKED_CAST")
    private fun manifest(): Manifest {
        val f = listOf(File("src/main/assets/manifest.json"), File("app/src/main/assets/manifest.json")).first { it.isFile }
        val root = MiniJson.parse(f.readText()) as Map<String, Any?>
        return Manifest((root["apps"] as List<Map<String, Any?>>).map { a ->
            val byHand = a["byHand"] == true
            val text = (a["byHandText"] as? List<String>).orEmpty()
            App(a["name"] as String, a["package"] as String, byHand, if (byHand && text.isNotEmpty()) text else (a["manual"] as? List<String>).orEmpty(),
                (a["byHandLines"] as? List<Map<String, Any?>>).orEmpty().map { Line(it["when"] as? String ?: "always", it["text"] as? String ?: "") })
        })
    }

    @Test fun byHandAppsHaveStepsAndLinesHaveText() {
        val m = manifest()
        val byHand = m.apps.filter { it.byHand }.map { it.packageName }.toSet()
        for (p in listOf("org.mupen64plusae.v3.fzurita.pro", "emu.x360mobile.com", // Play! left out: automatic since build 72c P9 (Build72cTest); YabaSanshiro: automatic since 76x7 (by hand only if it fails)
           
            "org.scummvm.scummvm", "io.github.gopher64.gopher64", /* PICO-8: set up since 1.0.1 */ "app.gamenative", "gamehub.lite", // Swiff, RPCSX firmware: automatic since 72g
            "org.force9.starboard", "com.nendo.argosy")) // Console Launcher, Pegasus: automatic since 72c routes #1, #3
            assertTrue("$p is by hand", p in byHand)
        for (a in m.apps.filter { it.byHand }) {
            assertTrue("${a.name} has steps", a.manual.isNotEmpty() && a.manual.all { it.isNotBlank() })
            assertTrue("${a.name}: at most six steps", a.manual.size <= 6)
        }
        for (a in m.apps) for (l in a.byHandLines) assertTrue("${a.name} line", l.text.isNotBlank() && l.whenShown.isNotBlank())
        assertTrue(m.apps.first { it.packageName == "org.azahar_emu.azahar" }.byHandLines.any { (it.whenShown == "always" || it.whenShown == "ownControls") && it.text.contains("Overlay Options") })
    }

    @Test fun byHandRowNeverRedAndLinesShownByTheirRule() {
        val failed = RunResult("YabaSanshiro 2 Pro", "org.devmiyax.yabasanshioro2.pro", "setup", RunStatus.FAILED, "x")
        assertEquals(RunStatus.SKIPPED, ByHandRules.soften(failed, byHand = true).status)
        assertEquals(RunStatus.FAILED, ByHandRules.soften(failed, byHand = false).status)
        assertEquals(RunStatus.FAILED, ByHandRules.soften(failed.copy(part = "install"), byHand = true).status) // a failed install is still said
        val done = listOf(RunResult("Eden", "e", "setup", RunStatus.DONE))
        assertTrue(ByHandRules.shown("always", "e", done, false, false, false))
        assertFalse(ByHandRules.shown("setup", "e", done, false, false, false))
        assertTrue(ByHandRules.shown("setup", "e", emptyList(), false, false, false))
        assertFalse(ByHandRules.shown("ra", "e", done, false, false, false))
        assertTrue(ByHandRules.shown("ra", "e", done, true, false, false))
        assertFalse(ByHandRules.shown("twoScreens", "e", done, false, false, false))
        assertFalse(ByHandRules.shown("Turnip", "e", done, false, false, false)) // no Turnip zip, no Turnip line
        assertTrue(ByHandRules.shown("Turnip", "e", done, false, false, true))
        assertTrue(ByHandRules.shown("unproven:deepscan", "e", done, false, false, false, setOf("e:deepscan")))
        assertFalse(ByHandRules.shown("unproven:deepscan", "e", done, false, false, false, emptySet()))
    }

    // ---------------- 23.6 Names ----------------

    @Test fun noUserFacingXemu() {
        for (a in manifest().apps) assertFalse(a.name, a.name.contains("xemu", true))
        assertEquals("X1 Box", manifest().apps.first { it.packageName == "com.izzy2lost.x1box" }.name)
        assertEquals("", ByHandRules.fileNote("X1 Box", "xemu-1.3.3.apk"))
        assertEquals(" (Dolphin-2609b.apk)", ByHandRules.fileNote("Dolphin", "Dolphin-2609b.apk"))
    }

    // ---------------- 23.7 File writers (round trip on the crawl copies) ----------------

    private fun changed(a: String, b: String): List<Pair<String, String>> {
        val x = a.split("\n"); val y = b.split("\n")
        assertEquals("line count", x.size, y.size)
        return x.indices.filter { x[it] != y[it] }.map { x[it] to y[it] }
    }

    @Test fun edenDeepScanChangesExactlyItsTwoLines() {
        val pre = res("files/eden-config.pre-clear.ini").readText()  // size=0: nothing listed, so nothing written
        assertEquals(0, FileEdits.edenDeepScan(pre).second)
        assertEquals(pre, FileEdits.edenDeepScan(pre).first)
        val wizard = res("files/eden-config.after-wizard.ini").readText()
        assertTrue(FileEdits.edenDeepScanOn(wizard))
        val off = wizard.replace("Paths\\gamedirs\\1\\deep_scan=true", "Paths\\gamedirs\\1\\deep_scan=false")
            .replace("Paths\\gamedirs\\1\\deep_scan\\default=false", "Paths\\gamedirs\\1\\deep_scan\\default=true")
        assertFalse(FileEdits.edenDeepScanOn(off))
        val (on, n) = FileEdits.edenDeepScan(off)
        assertEquals(1, n)
        assertEquals(wizard, on) // byte for byte what Eden itself writes with the box ticked
        assertEquals(2, changed(off, on).size)
    }

    @Test fun edenDriverChangesOnlyTheGpuDriverLines() {
        val wizard = res("files/eden-config.after-wizard.ini").readText()
        val path = "/storage/emulated/0/Android/data/dev.eden.eden_emulator/files/gpu_drivers/turnip_mrpurple_T30-toasted.adpkg.zip"
        val out = FileEdits.edenDriver(wizard, path)
        val diff = changed(wizard, out)
        assertEquals(listOf("driver_path\\default=true" to "driver_path\\default=false", "driver_path=" to "driver_path=$path"), diff)
        assertFalse(out.contains("serial_battery=4") || out.contains("eden_token=q")) // never written (and scrubbed in the copy)
    }

    @Test fun aps3eTwoLineReplace() {
        val fin = res("files/aps3e-config.final.yml").readText()
        val lib = "/data/user/0/aenu.aps3e/aps3e/aps3e/driver/turnip_mrpurple_T30-toasted.adpkg/vulkan.purple.so"
        val out = FileEdits.aps3eDriver(fin, lib)!!
        val diff = changed(fin, out)
        assertEquals(2, diff.size)
        // The two lines read exactly as aPS3e itself wrote them with the driver on (config.pre-clear.yml lines 141-142).
        val pre = res("files/aps3e-config.pre-clear.yml").readText().split("\n")
        assertEquals(pre[140], out.split("\n")[140])
        assertEquals(pre[141], out.split("\n")[141])
        assertNull(FileEdits.aps3eDriver("Video:\n  Renderer: Vulkan\n", lib))
    }

    // ---------------- 23.8 Window handler ----------------

    private fun seen(f: File) = nodes(f).map { WindowRules.Seen(it.text.trim(), it.pkg) }

    @Test fun windowsGetTheirAnswer() {
        fun act(name: String, app: String?) = WindowRules.decide(seen(dir("windows").first { it.name.startsWith(name + "__") }), app)
        assertEquals("OK", act("xendroid", "xendroid.compose")?.button)
        assertEquals("LATER", act("neostation", "com.neogamelab.neostation")?.button) // owner, 17 Dec: No to every update
        act("playwall", "org.devmiyax.yabasanshioro2.pro")!!.let { assertNull("the Play wall is never pressed", it.button); assertEquals(WindowRules.PLAY, it.inPkg) }
        assertEquals("Wait", act("notresponding", "com.armsx3")?.button)
        act("openwith", "info.cemu.cemu")!!.let { assertNull(it.button); assertEquals("Open with", it.window) }
        // Nothing to answer on an ordinary page, and an app's own update box is only answered while that app runs.
        assertNull(WindowRules.decide(seen(dir("vulkan/xyz.aethersx2.android").first()), "xyz.aethersx2.android"))
        assertNull(act("xendroid", "com.armsx3"))
    }

    // ---------------- Eden (owner rule) ----------------

    @Test fun eden72NeverTouchesTheOwnersBuilds() {
        val src = source("data/TapScripts.kt")
        val eden = src.substringAfter("internal fun edenConfig(").substringBefore("private const val EDEN_PKG")
        assertFalse(eden.contains("dev.eden.nx2") || eden.contains("dev.eden.rgf"))
        assertNotNull(Regex("am force-stop \\\$pkg").find(eden))
        // 76y56: the package is handed in; only Eden, Eden Duo, Lemon and Eden Nightly ever are.
        val given = Regex("= eden(?:Family|Turnip)\\(([A-Za-z_.]+),").findAll(src).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("EDEN_PKG", "DualScreenApps.EDEN_DUO", "LEMON_PKG", "PackExtras.EDEN_NIGHTLY"), given)
        assertEquals("dev.eden.eden_emulator.nightly", com.example.sdcardautoloadforandroidsetup.data.PackExtras.EDEN_NIGHTLY) // the public nightly, not one of the owner's
    }

    // ---------------- Gate replays for the other apps changed in build 72 ----------------

    @Test fun azaharDriverCardSelectedFromTheCrawl() {
        val rows = rowsWithRadios(res("apps/azahar-gpu-08-after-zip-pick.xml"))
        assertEquals(listOf("System GPU driver", "Turnip Duo v5.1"), com.example.sdcardautoloadforandroidsetup.data.DriverRules.cards(rows).map { it.second })
        assertEquals("Turnip Duo v5.1", com.example.sdcardautoloadforandroidsetup.data.DriverRules.selected(rows))
        assertNull(com.example.sdcardautoloadforandroidsetup.data.DriverRules.toSelect(rows)) // already on: nothing pressed
        // Only System checked: the one installed card is the one to press.
        val sysOn = rows.map { if (it.viewId.endsWith(":id/radio_button")) it.copy(checked = !(it.checked ?: false)) else it }
        assertNull(com.example.sdcardautoloadforandroidsetup.data.DriverRules.selected(sysOn))
        assertNotNull(com.example.sdcardautoloadforandroidsetup.data.DriverRules.toSelect(sysOn))
    }

    /** Rows as TapHelper.screen reads them in build 72: a label, or clickable, or an :id/radio_button. */
    private fun rowsWithRadios(f: File): List<com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row> =
        Regex("<node [^>]*>").findAll(f.readText()).mapNotNull { m ->
            val n = m.value
            fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(n)?.groupValues?.get(1).orEmpty()
            val label = unXml(a("text")).ifBlank { unXml(a("content-desc")) }
            val id = a("resource-id")
            if (label.isBlank() && a("clickable") != "true" && !(a("checkable") == "true" && id.endsWith(":id/radio_button"))) null
            else com.example.sdcardautoloadforandroidsetup.data.DriverRules.Row(label, id, if (a("checkable") == "true") a("checked") == "true" else null)
        }.toList()

    @Test fun edenDeepScanBoxFromTheCrawl() {
        val n = nodes(res("apps/eden-17-p04-after.xml"))
        assertTrue(n.any { it.text == "Add game folder" && it.id.endsWith(":id/alertTitle") })
        val raw = res("apps/eden-17-p04-after.xml").readText()
        // The CheckBox the script presses (by id), on the right of its label; unticked when the box opens.
        assertTrue(Regex("resource-id=\"dev.eden.eden_emulator:id/deep_scan_switch\" class=\"android.widget.CheckBox\"[^>]*checkable=\"true\" checked=\"false\"").containsMatchIn(raw))
    }

    @Test fun cemuGamePathsRowFromTheCrawl() {
        val after = nodes(res("apps/cemu-10-after-allow.xml")).map { it.text }
        val before = nodes(res("apps/cemu-05-addpath.xml")).map { it.text }
        val row = Regex("^content://", RegexOption.IGNORE_CASE)
        assertTrue(after.contains("Game paths") && after.any { row.containsMatchIn(it) })
        assertTrue(before.contains("Game paths") && before.none { row.containsMatchIn(it) })
    }

    /** Every dump of [pkg]'s crawl folders in GoldenCardBuild\maps (skipped on a PC without them). */
    private fun crawlTexts(pkg: String, mapsToo: Boolean = true): List<String> {
        val dir = File(System.getProperty("user.home") + "/GoldenCardBuild/maps/$pkg")
        org.junit.Assume.assumeTrue("maps not on this PC", dir.isDirectory)
        // Crawl folders only; "_discarded…" folders are not evidence (as in tools\coverage\report.js).
        val walk = dir.walkTopDown().onEnter { !it.name.startsWith("_") }.filter { it.isFile }.toList()
        // The crawl dumps, and the settings maps' labels (*.map.json), as the coverage tool reads them.
        val dumps = walk.filter { it.name.endsWith(".xml") && it.path.contains("crawl-") }.flatMap { nodes(it).map { n -> n.text.trim() } }
        // Only the maps' "pages" (never their stored rgfCoverage patterns, which quote the script itself).
        val maps = walk.filter { it.name.endsWith(".map.json") }.flatMap { m -> strings((MiniJson.parse(m.readText()) as? Map<*, *>)?.get("pages")) }
        return if (mapsToo) dumps + maps else dumps
    }

    private fun strings(o: Any?): List<String> = when (o) {
        is String -> listOf(o)
        is List<*> -> o.flatMap { strings(it) }
        is Map<*, *> -> o.values.flatMap { strings(it) }
        else -> emptyList()
    }

    @Test fun removedStepsMatchNothingInTheCrawls() {
        fun none(pkg: String, re: String) { val r = Regex(re, RegexOption.IGNORE_CASE); assertFalse("$pkg: $re", crawlTexts(pkg).any { r.containsMatchIn(it) }) }
        fun some(pkg: String, re: String) { val r = Regex(re, RegexOption.IGNORE_CASE); assertTrue("$pkg: $re", crawlTexts(pkg).any { r.containsMatchIn(it) }) }
        // The wizard pages (the dumps): no "Custom folder" row on 2.9.7 or ARMSX1 0.3.6. (The 2.9.7 settings map has the words elsewhere.)
        // Build 72c: the Flip 2 B crawl of ARMSX2 2.9.7 (maps/com.armsx2/ARMSX2_CRAWL_2.9.7_flip2b.md, 03-app-data-folder-scrolled)
        // DOES show a "Custom folder" row after scrolling (the RP6 crawl did not): there, and not used by the script.
        some("com.armsx2", "^Custom folder$"); assertFalse(crawlTexts("com.nanodata.armsx", mapsToo = false).any { it == "Custom folder" })
        some("com.armsx3", "^Custom folder$") // there, and not used
        // ARMSX1 0.3.6: its drawer lists "RetroAchievements" (crawl-0.3.6-rg557/ARMSX1_CRAWL_0.3.6.md) but that page was never
        // mapped, so the old script stays removed and the by-hand line sends the user there.
        some("com.nanodata.armsx", "^RetroAchievements$")
        none("me.magnum.melonds", "^Enable RetroAchievements$"); none("me.magnum.melonds.nightly", "^Enable RetroAchievements$")
        some("me.magnum.melondualds", "^Enable RetroAchievements$")
        none("com.rfandango.haku_x", "Turnip driver is recommended")
        none("dev.eden.eden_emulator", "^Welcome"); some("dev.eden.eden_emulator", "^Grant Permissions$")
        none("com.magneticchen.daijishou", "^Add a platform$")
        some("org.azahar_emu.azahar", "^GPU Driver Manager$")
        none("org.dolphinemu.handheld", "GPU Driver")
    }
}
