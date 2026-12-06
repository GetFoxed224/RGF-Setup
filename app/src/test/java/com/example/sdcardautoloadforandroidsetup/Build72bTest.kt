package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72bRules
import com.example.sdcardautoloadforandroidsetup.data.CoreRules
import com.example.sdcardautoloadforandroidsetup.data.EsdeAltRules
import com.example.sdcardautoloadforandroidsetup.data.PageTables
import com.example.sdcardautoloadforandroidsetup.data.RetroArchSetup
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Build 72b (GoldenCardBuild/BUILD72B_FIXES.md items 1-22). Replays: the buildbot core listing (28 Nov 2026), ES-DE 3.5.0's
 * own es_systems.xml (from devicefiles/ES-DE_3.5.0-65.apk), and crawl dumps from GoldenCardBuild/maps (Vita3K 4447 Portal,
 * iiSU 0.1.6.1 Rotate), all in app/src/test/resources.
 */
class Build72bTest {

    private fun res(name: String): File = listOf(File("src/test/resources/$name"), File("app/src/test/resources/$name")).first { it.isFile }
    private fun asset(name: String): String = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }.readText()
    private fun src(): File = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }

    /** Screen texts of a uiautomator dump (text, else content-desc), as TapHelper reads them. */
    private fun texts(f: File): List<String> = Regex("<node [^>]*>").findAll(f.readText()).mapNotNull { m ->
        fun a(k: String) = Regex(" $k=\"([^\"]*)\"").find(m.value)?.groupValues?.get(1).orEmpty()
        a("text").ifBlank { a("content-desc") }.replace("&amp;", "&").takeIf { it.isNotBlank() }
    }.toList()

    // ---- Item 1: no "Xemu" reaches the UI ----

    @Test fun item1_manifestAndListNamesHaveNoXemu() {
        val manifestNames = Regex("\"name\"\\s*:\\s*\"([^\"]*)\"").findAll(asset("manifest.json")).map { it.groupValues[1] }.toList()
        assertTrue(manifestNames.contains("X1 Box"))
        assertTrue(manifestNames.none { it.contains("xemu", true) })
        val ob = asset("golden-card-obtainium.json")
        // The list's names and "about" texts (the url is the upstream project and never shown).
        val shown = Regex("\"name\"\\s*:\\s*\"([^\"]*)\"").findAll(ob).map { it.groupValues[1] }.toList() +
            Regex("\\\\\"(?:about|appName)\\\\\":\\\\\"([^\\\\]*)").findAll(ob).map { it.groupValues[1] }.toList()
        assertTrue(shown.joinToString(), shown.none { it.contains("xemu", true) })
    }

    @Test fun item1_packNameReplacedByManifestName() {
        assertEquals("X1 Box", Build72bRules.userName("com.izzy2lost.x1box", "Xemu Android", "X1 Box"))
        assertNull(Build72bRules.userName("org.es_de.frontend", "ES-DE (paid: choose your own APK)", "ES-DE", keep = true))
        assertNull(Build72bRules.userName("com.izzy2lost.x1box", "X1 Box", "X1 Box"))
        assertNull(Build72bRules.userName("some.app", "Some App", null))
        assertEquals("Original Xbox emulator (X1 Box and hakuX cores)", Build72bRules.scrub("Original Xbox emulator (xemu and hakuX cores)"))
        assertEquals("X1 Box", Build72bRules.scrub("Xemu Android"))
    }

    @Test fun item1_noXemuLiteralInUserCode() {
        // Every Kotlin string that could reach the user: a "Xemu" literal is only allowed in comments and in scrub()'s own pattern.
        val hits = src().walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                val code = line.substringBefore("//").trim()
                if (code.startsWith("*") || code.startsWith("/*")) null
                else Regex("\"[^\"]*(?<!ms)xemu[^\"]*\"", RegexOption.IGNORE_CASE) /* 76p: not MSX.emu's package com.explusalpha.MsxEmu */.find(code)?.let { "${f.name}:${i + 1}" }
            }
        }.filterNot { it.startsWith("Build72bRules.kt") }.toList()
        assertTrue(hits.joinToString(), hits.isEmpty())
    }

    // ---- Item 2: the user's untick wins ----

    @Test fun item2_cardNeverReticksUnticked() {
        assertNull(Build72bRules.cardPick(listOf("emu.x360mobile.com"), setOf("emu.x360mobile.com")))
        assertEquals("emu.x360mobile.com", Build72bRules.cardPick(listOf("xendroid.compose", "emu.x360mobile.com"), setOf("xendroid.compose")))
        assertEquals("xendroid.compose", Build72bRules.cardPick(listOf("xendroid.compose", "emu.x360mobile.com"), emptySet()))
    }

    // ---- Items 3 / 3b: cores ----

    @Test fun item3_everyCoreNameIsOnTheBuildbot() {
        val listed = CoreRules.parseListing(res("buildbot-arm64-listing.html").readText())
        assertTrue("listing parsed: ${listed.size}", listed.size > 200)
        val all = (RetroArchSetup.GUIDE_CORES.values.flatten() + CoreRules.SYSTEM_CORES.values).distinct()
        val missing = all.filter { CoreRules.zipName(it) !in listed }
        assertTrue("not on the buildbot: $missing", missing.isEmpty())
        assertFalse("fake08 isn't built for Android arm64", "fake08_libretro_android.so.zip" in listed)
        assertEquals("retro8", CoreRules.SYSTEM_CORES["pico8"])
        assertEquals(CoreRules.Listed("2026-11-27 05:48", 1479), listed["stella_libretro_android.so.zip"])
    }

    @Test fun item3_coresOnlyForSystemsWithGames() {
        val guide = RetroArchSetup.GUIDE_CORES.values.flatten().distinct()
        assertEquals(guide, CoreRules.coresFor(emptySet()))
        val some = CoreRules.coresFor(setOf("atari2600", "ngp", "ngpc", "pico8", "psx", "3do"))
        assertEquals(guide + listOf("stella", "mednafen_ngp", "opera", "retro8"), some)
        // Every item 3 system is a RomFolders system, so its games can be found.
        assertTrue(CoreRules.SYSTEM_CORES.keys.all { it in RomFolders.ALIASES.keys })
        assertEquals("odyssey2", RomFolders.systemOf("videopac"))
        assertEquals("pc98", RomFolders.systemOf("PC-98"))
    }

    @Test fun item3_systemsWithGamesFromAFakeCard() {
        val card = kotlin.io.path.createTempDirectory("card72b").toFile()
        try {
            File(card, "Roms/atari2600").mkdirs(); File(card, "Roms/atari2600/pitfall.a26").writeText("x")
            File(card, "Roms/pcfx").mkdirs() // no games: no core
            File(card, "Roms/CPS2").mkdirs(); File(card, "Roms/CPS2/sfa3.zip").writeText("x")
            val s = CoreRules.systemsWithGames(card.absolutePath)
            assertTrue(s.toString(), "atari2600" in s && "cps2" in s && "pcfx" !in s)
            val c = CoreRules.coresFor(s)
            assertTrue("stella" in c && "mednafen_pcfx" !in c && "fbneo" in c)
        } finally { card.deleteRecursively() }
    }

    @Test fun item3_oldCoreRules() {
        val l = CoreRules.Listed("2026-11-27 05:48", 1479)
        val server = CoreRules.dateMs(l.date)
        assertTrue(server > 0)
        assertTrue("server newer than the installed file", CoreRules.needsUpdate(server - 2 * 86_400_000L, l, null))
        assertFalse("installed after the server's build", CoreRules.needsUpdate(server + 60_000L, l, 1479))
        assertTrue("size changed since RGF installed it", CoreRules.needsUpdate(server + 60_000L, l, 1400))
        assertFalse("not listed = left alone", CoreRules.needsUpdate(1L, null, 5))
        assertFalse("unknown date, no record", CoreRules.needsUpdate(0L, l, null))
        assertEquals(mapOf("fbneo" to 9000L, "stella" to 1479L), CoreRules.readSizes(CoreRules.writeSizes(mapOf("fbneo" to 9000L, "stella" to 1479L))))
        assertEquals(listOf("opera"), CoreRules.missing(listOf("stella", "opera"), setOf("stella_libretro_android.so")))
    }

    // ---- Items 3c / 3d: ES-DE alternative emulators (ES-DE 3.5.0's own es_systems.xml) ----

    @Test fun item3c_labelsFromEsdesOwnFile() {
        val xml = res("esde-3.5.0-es_systems.xml").readText()
        for (s in listOf("cps1", "cps2", "cps3")) assertEquals("FinalBurn Neo", EsdeAltRules.choose(EsdeAltRules.labelsFor(xml, s), EsdeAltRules.WANTED.getValue(s).first))
        assertEquals("Eden (Standalone)", EsdeAltRules.choose(EsdeAltRules.labelsFor(xml, "switch"), EsdeAltRules.WANTED.getValue("switch").first))
        assertEquals("hakuX (Standalone)", EsdeAltRules.choose(EsdeAltRules.labelsFor(xml, "xbox"), EsdeAltRules.WANTED.getValue("xbox").first))
        // X360 Mobile has no entry in ES-DE 3.5.0: nothing is chosen (the run logs it).
        assertNull(EsdeAltRules.choose(EsdeAltRules.labelsFor(xml, "xbox360"), EsdeAltRules.WANTED.getValue("xbox360").first))
        assertTrue(EsdeAltRules.labelsFor(xml, "xbox360").contains("XenDroid (Standalone)"))
        // Never Eden Nightly (or any other build).
        assertTrue(EsdeAltRules.WANTED.getValue("switch").first.none { it.contains("Nightly") })
        assertEquals("dev.eden.eden_emulator", EsdeAltRules.WANTED.getValue("switch").second)
    }

    @Test fun item3c_gamelistWrittenLikeEsdeAndReadBack() {
        val fresh = EsdeAltRules.withAlt(null, "FinalBurn Neo")
        assertEquals("FinalBurn Neo", EsdeAltRules.altOf(fresh))
        assertTrue(fresh.startsWith("<?xml version=\"1.0\"?>\n<alternativeEmulator>\n\t<label>FinalBurn Neo</label>\n</alternativeEmulator>\n<gameList>"))
        val user = "<?xml version=\"1.0\"?>\n<gameList>\n\t<game>\n\t\t<path>./sfa3.zip</path>\n\t\t<name>Street Fighter Alpha 3</name>\n\t\t<favorite>true</favorite>\n\t</game>\n</gameList>\n"
        val set = EsdeAltRules.withAlt(user, "FinalBurn Neo")
        assertEquals("FinalBurn Neo", EsdeAltRules.altOf(set))
        assertTrue(EsdeAltRules.keptRest(user, set))
        assertTrue(set.contains("<favorite>true</favorite>"))
        assertTrue(set.indexOf("<alternativeEmulator>") < set.indexOf("<gameList>"))
        val changed = EsdeAltRules.withAlt(set, "MAME 2003-Plus")
        assertEquals("MAME 2003-Plus", EsdeAltRules.altOf(changed))
        assertEquals(1, Regex("<alternativeEmulator>").findAll(changed).count())
        assertTrue(EsdeAltRules.keptRest(user, changed))
        assertNull(EsdeAltRules.altOf(user))
    }

    // ---- Item 7: ES-DE tick ----

    @Test fun item7_installedEsdeTickedWithoutFile() {
        assertFalse(Build72bRules.esdeNeedsFile(isEsde = true, alreadyTicked = false, installed = true, apkChosen = false))
        assertTrue(Build72bRules.esdeNeedsFile(isEsde = true, alreadyTicked = false, installed = false, apkChosen = false))
        assertFalse(Build72bRules.esdeNeedsFile(isEsde = true, alreadyTicked = false, installed = false, apkChosen = true))
        assertFalse(Build72bRules.esdeNeedsFile(isEsde = true, alreadyTicked = true, installed = false, apkChosen = false))
        assertFalse(Build72bRules.esdeNeedsFile(isEsde = false, alreadyTicked = false, installed = false, apkChosen = false))
    }

    // ---- Items 8 / 19: iiSU already onboarded (Rotate crawl dumps) ----

    @Test fun item8_iisuHomeIsNotAnOnboardingPage() {
        fun onboarding(f: File) = texts(f).let { t -> PageTables.IISU.values.any { re -> Regex(re, RegexOption.IGNORE_CASE).let { r -> t.any { r.containsMatchIn(it) } } } }
        assertTrue(onboarding(res("crawl/iisu-0.1.6.1-rotate-01-p01.xml")))
        assertFalse(onboarding(res("crawl/iisu-0.1.6.1-rotate-19-home.xml")))
        assertEquals("walk", Build72bRules.iisuStart(onboarding = true, waitedMs = 1_000))
        assertEquals("wait", Build72bRules.iisuStart(onboarding = false, waitedMs = 5_000))
        assertEquals("done", Build72bRules.iisuStart(onboarding = false, waitedMs = 20_000))
    }

    // ---- Items 9 / 10: low-memory kill ----

    @Test fun item9_killedRunAndClosingTheLastApp() {
        assertTrue(Build72bRules.wasKilled(Build72bRules.KILLED, runInProgress = true))
        assertFalse(Build72bRules.wasKilled(Build72bRules.KILLED, runInProgress = false))
        assertFalse(Build72bRules.wasKilled("you pressed Stop", runInProgress = true))
        assertFalse(Build72bRules.wasKilled("", runInProgress = true))
        assertEquals("com.neogamelab.neostation", Build72bRules.toClose("com.neogamelab.neostation", "com.iisulauncher", emptySet()))
        assertNull(Build72bRules.toClose("com.armsx3", "com.iisulauncher", setOf("com.armsx3"))) // parked: its compile goes on
        assertNull(Build72bRules.toClose("com.iisulauncher", "com.iisulauncher", emptySet()))
        assertNull(Build72bRules.toClose(null, "com.iisulauncher", emptySet()))
    }

    @Test fun item10_stoppedRunBuildsItsTodo() {
        // runCascade calls buildTodo for a stopped run; buildTodo is the one place the list is made.
        val vm = File(src(), "com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("if (stopped.isNotEmpty() && _uiState.value.todo.isEmpty()) try {"))
        assertEquals(2, Regex("buildTodo\\(sdRoot, ").findAll(vm).count())
    }

    // ---- Item 11: picked lines keep the storage id ----

    @Test fun item11_pickedKeepsStorageId() {
        val line = "  picked 9C33-6BBD:Roms and the card 9C33-6BBD"
        val out = Build72bRules.restorePicked(Build72bRules.protectPicked(line).replace(Regex("(?i)\\b[0-9a-f]{4}-[0-9a-f]{4}\\b"), "(card)"))
        assertEquals("  picked 9C33-6BBD:Roms and the card (card)", out)
        assertEquals("picked primary:Roms/Switch", Build72bRules.restorePicked(Build72bRules.protectPicked("picked primary:Roms/Switch")))
    }

    // ---- Item 13: the two NetherSX2-Turnip builds log under their own names ----

    @Test fun item13_turnipBuildsHaveTheirOwnNames() {
        val ts = File(src(), "com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertFalse(ts.contains("\"NetherSX2-Turnip\""))
        assertFalse(ts.contains("\"NetherSX2-Turnip (Classic)\""))
        assertTrue(ts.contains("\"NetherSX2-Turnip 4248 controls\"") && ts.contains("\"NetherSX2-Turnip Classic 3668 controls\""))
        for (f in listOf("ResolutionScale.kt", "StandaloneLook.kt")) {
            val t = File(src(), "com/example/sdcardautoloadforandroidsetup/data/$f").readText()
            assertTrue(f, t.contains("\"NetherSX2-Turnip 4248\"") && t.contains("\"NetherSX2-Turnip Classic 3668\""))
        }
    }

    // ---- Item 14: APKs too new for this Android ----

    @Test fun item14_minSdk() {
        assertEquals("needs Android 12L or newer (this handheld has Android 12)", Build72bRules.tooOld(32, 31))
        assertNull(Build72bRules.tooOld(31, 31))
        assertNull(Build72bRules.tooOld(0, 29))
        assertNull(Build72bRules.tooOld(24, 33))
    }

    // ---- Item 15: Vita3K library with no firmware (Portal 4447 dumps) ----

    @Test fun item15_vitaLibraryIsNotTheWizard() {
        val wizard = texts(res("crawl/vita3k-4447-portal-02-install-firmware.xml"))
        val library = texts(res("crawl/vita3k-4447-portal-05-open-library-no-fw.xml"))
        fun shows(t: List<String>, re: String) = Regex(re, RegexOption.IGNORE_CASE).let { r -> t.any { r.containsMatchIn(it) } }
        // Both have "Install Firmware": only the library has "Firmware Required", so the wizard route is guarded by it.
        assertTrue(shows(library, "^Install Firmware$") && shows(library, "Firmware Required"))
        assertTrue(shows(wizard, "^Install Firmware$") && !shows(wizard, "Firmware Required"))
        // The library route's own rows match.
        assertTrue(shows(library, "^Missing components|Firmware Required"))
        assertTrue(shows(library, "^\\W*Main Firmware|Missing components:.*Main Firmware"))
        assertTrue(shows(library, "^\\W*Font|Missing components:.*Font"))
    }

    // ---- Item 23: Flycast Vulkan (the Portal's real emu.cfg) ----

    @Test fun item23_flycastVulkanRoundTrip() {
        val cfg = res("flycast-2.7-portal-emu.cfg").readText()
        assertEquals("0", Build72bRules.flycastRenderer(cfg))
        val out = Build72bRules.flycastVulkan(cfg)!!
        assertEquals("4", Build72bRules.flycastRenderer(out))
        // Only that one line changes.
        assertEquals(cfg.lines().size, out.lines().size)
        assertEquals(1, cfg.lines().zip(out.lines()).count { (a, b) -> a != b })
        assertTrue(out.contains("Dreamcast.ContentPath = content://"))
        assertEquals("[config]\npvr.rend = 4\nx = 1", Build72bRules.flycastVulkan("[config]\nx = 1"))
        assertNull(Build72bRules.flycastVulkan("[audio]\nbackend = auto"))
    }

    // ---- Item 20: never an artwork folder as the games folder ----

    @Test fun item20_notGamesFolders() {
        for (n in listOf("Art", "art", "Media", "Backup", "Config", "Guides", "Logs", "Saves", "Wallpapers", "bios", "downloaded_media"))
            assertTrue(n, Build72bRules.notGamesFolder(n))
        for (n in listOf("ROMs", "psx", "atari2600", "Arcade")) assertFalse(n, Build72bRules.notGamesFolder(n))
    }
}
