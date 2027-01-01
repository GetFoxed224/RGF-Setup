package com.example.sdcardautoloadforandroidsetup.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Build 72c (GoldenCardBuild/BUILD72C_FIXES.md): pure rules, unit-tested on the PC with recorded files
 * (app/src/test/resources/b72c).
 */
object Build72cRules {

    // ---- Item 1: Obtainium import file ----

    /**
     * An entry Obtainium 1.7.5 can import: it needs at least an id and a url (a bare {"id": pkg} entry, as the paid apps had,
     * fails the whole import with "type 'Null' is not a subtype of type 'String'":
     * maps/dev.imranr.obtainium/OBTAINIUM_CRAWL_1.7.5.md, BLOCKING FINDING).
     */
    fun importable(raw: JSONObject): Boolean =
        raw.optString("id").isNotBlank() && raw.optString("url").isNotBlank() && raw.optString("name").isNotBlank()

    /** [json] (an Obtainium export) without the entries Obtainium can't import. */
    fun dropBareEntries(json: String): String {
        val o = JSONObject(json)
        val apps = o.optJSONArray("apps") ?: return json
        val kept = JSONArray()
        for (i in 0 until apps.length()) apps.optJSONObject(i)?.takeIf { importable(it) }?.let { kept.put(it) }
        o.put("apps", kept)
        return o.toString(1)
    }

    /** [json] without its unimportable entries, or null when it has none (or isn't an Obtainium list): nothing to rewrite. */
    fun cleanedList(json: String): String? = try {
        val apps = JSONObject(json).optJSONArray("apps")
        if (apps == null || (0 until apps.length()).all { apps.optJSONObject(it)?.let(::importable) == true }) null else dropBareEntries(json)
    } catch (_: Exception) { null }

    /** How many apps Obtainium lists, from the names in its files/app_data folder (one JSON per app); null = not readable. */
    fun obtainiumAppCount(names: List<String>?): Int? = names?.count { it.trim().endsWith(".json", true) }

    /**
     * Build 72i rule (Vita3K config.yml 644, Pegasus 2770 folders, Redream 644 cfg): of the folders the shell just made, the ones
     * opened to 2777: never the app's own Android/data|obb|media/<pkg> or <pkg>/files (Android or the app own and fix those).
     */
    fun dirsToOpen(made: List<String>): List<String> = made.filter { d ->
        !Regex("/Android/(data|obb|media)(/[^/]+(/files)?)?/?$").containsMatchIn(d.replace('\\', '/'))
    }

    /**
     * A page's tab strip (DuckStation App Settings: HorizontalScrollView 0,176-1240,272 on the Classic): a HorizontalScrollView, or
     * a scroller wider than half the screen and shorter than a sixth of it, in the top third of the screen.
     */
    fun isTabStrip(cls: String, width: Int, height: Int, top: Int, screenW: Int, screenH: Int): Boolean =
        top < screenH / 3 && height in 1 until screenH / 6 + 1 && (cls.endsWith("HorizontalScrollView") || width > screenW / 2)

    // ---- CL-classic: two-pane Settings on wide screens; "not scanned yet" ----

    /** The centre x of Settings' left list when it is the narrow rail of a two-pane layout (right edge < half the screen), else null. */
    fun clRailX(left: Int, right: Int, screenWidth: Int): Int? = if (right in 1 until screenWidth / 2) (left + right) / 2 else null

    /** Library's games line for [folder]: false = "N games · not scanned yet", true = scanned, null = the folder line isn't shown. */
    fun clScanned(texts: List<String>, folder: String): Boolean? {
        val re = Regex(clFolderRegex(folder))
        val at = texts.indexOfFirst { re.containsMatchIn(it.trim()) && !it.trim().startsWith("Remove ") && !it.trim().startsWith("Don't use ") }
        if (at < 0) return null
        val line = texts.drop(at + 1).take(3).firstOrNull { Regex("^\\d+ games?\\b").containsMatchIn(it.trim()) } ?: return null
        return !line.contains("not scanned yet", true)
    }

    /**
     * Console Launcher 8.10 scan dialog (Classic 28 Nov, crawl-2.0.0-beta.8.10-classic 22): "Finished generating platforms."
     * then "Platforms: 13" and "Games: 52" on their own lines -> (13, 52); anything else (the "Found platform: ..." lines while it
     * works) -> null.
     */
    fun clScanResult(text: String): Pair<Int, Int>? {
        if (!text.contains("Finished generating platforms", true)) return null
        val p = Regex("Platforms:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val g = Regex("Games:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        return p to g
    }

    // ---- 72j: the wizard's app list, changed by hand, is exactly what runs ----

    /** A wizard list closed with any tick changed (None, All, My list, or one row) makes its ticks exact. */
    fun picksBecomeExact(changed: Collection<String>): Boolean = changed.isNotEmpty()

    /** System cards may tick an app by themselves, and Obtainium is added, only while the list hasn't been changed by hand. */
    fun cardPicksAllowed(exact: Boolean): Boolean = !exact

    /** With exact ticks: every package RGF knows ([known]) that isn't ticked ([tickedPkgs], front ends included) is left alone. */
    fun exactOff(known: Collection<String>, tickedPkgs: Collection<String>): Set<String> = known.toSet() - tickedPkgs.toSet()

    // ---- Done markers vs pm clear (Classic 72g: iiSU "already done" after a clear) ----

    /** The app's own data folders a pm clear removes (relative to internal storage). */
    fun stateCandidates(pkg: String): List<String> = listOf("Android/data/$pkg/files", "Android/media/$pkg")
    // ---- next: Cocoon artwork link by the official route (behind manifest "artLinkAuto"; main keeps the by-hand line) ----

    /** A row ending in the bottom 12 % of the screen (Rotate 72n: Save & resync at y 620-695 of 720) is moved up before its press. */
    fun nearBottomEdge(bottom: Int, screenHeight: Int): Boolean = screenHeight > 0 && bottom > screenHeight - screenHeight * 12 / 100

    /** Save & resync took no effect: no "Synced!" and no scrape batch 25 s after the first press (pressed again once). */
    fun resyncLost(batches: Int, sincePressMs: Long, presses: Int): Boolean = presses == 1 && batches == 0 && sincePressMs >= 25_000L

    /**
     * The folder Cocoon links as its "ES-DE folder" (cocoon-shell.com/wiki/es-de-migration; hand proof crawl-3.12-rotate 31-35:
     * the card's ES-DE folder): the folder that holds downloaded_media (and the gamelists): ES-DE's own folder when the pictures
     * are in ES-DE/downloaded_media, else the artwork root RGF wrote the gamelists into. Null when the pictures aren't in a folder
     * called downloaded_media (nothing to link).
     */
    fun cocoonLinkFolder(mediaDir: java.io.File): java.io.File? = mediaDir.takeIf { it.name.equals("downloaded_media", true) }?.parentFile


    // ---- 72q (Thor 72o): the folder picker walks by list rows and proves where it is by the whole path ----

    /**
     * Which of the picker's folder rows ([rows]: their texts, in order) is [name]: its exact name (case and all); with
     * [exactOnly] false and no exact row, the one row equal ignoring case, only when exactly one is (never a guess between two).
     */
    fun folderRowIndex(rows: List<String>, name: String, exactOnly: Boolean): Int? {
        val want = name.trim() // 30 Dec (RG 47G1's card): a folder really called "Xbox " (a space at its end)
        rows.indexOfFirst { it.trim() == want }.takeIf { it >= 0 }?.let { return it }
        if (exactOnly) return null
        val ci = rows.withIndex().filter { it.value.trim().equals(want, true) }
        return ci.singleOrNull()?.index
    }

    /** The picker's path bar ([bar]: storage, then folders) is exactly [path] below the storage, case-sensitive. */
    fun pathBarIs(bar: List<String>, path: List<String>): Boolean = bar.drop(1).map { it.trim() } == path.map { it.trim() }

    /** A folder as a tree grant names it: "primary:Roms/ps2" (internal) or "75D7-DC5F:Roms/roms/ps2" (a card). */
    fun treeId(root: String, path: List<String>): String {
        val r = root.trimEnd('/')
        val vol = if (r == "/storage/emulated/0" || r.startsWith("/storage/emulated/")) "primary" else r.substringAfterLast('/')
        return "$vol:" + path.joinToString("/")
    }

    /**
     * The folder an app holds instead of [want] ("storage:path"), or null: null when it holds [want] itself (case ignored, as
     * Android's storage does) or nothing of that name; a same-named folder elsewhere is returned (Thor 72o: Roms/ps2 for
     * Roms/roms/ps2, Roms for Roms/roms).
     */
    fun grantMismatch(want: String, held: List<String>): String? {
        // 72q (Pegasus-launch RP6: Mupen held Roms/N64 for the folder n64 and its emulation process was refused): a tree grant
        // matches by its exact path, case and all (the storage id itself may differ in case).
        fun same(a: String, b: String) = a.substringBefore(':').equals(b.substringBefore(':'), true) &&
            a.substringAfter(':').trimEnd('/') == b.substringAfter(':').trimEnd('/')
        if (held.any { same(it, want) }) return null
        val name = want.trimEnd('/').substringAfterLast('/').substringAfterLast(':')
        return held.firstOrNull { it.trimEnd('/').substringAfterLast('/').substringAfterLast(':').equals(name, true) }
    }

    /** A folder's absolute path as a tree grant names it ("/storage/9C33-6BBD/Roms/n64" -> "9C33-6BBD:Roms/n64"). */
    fun treeIdOf(absolutePath: String): String {
        val p = absolutePath.trimEnd('/')
        val m = Regex("^/storage/emulated/\\d+/?(.*)$").find(p)
        return if (m != null) "primary:" + m.groupValues[1] else Regex("^/storage/([^/]+)/?(.*)$").find(p)?.let { "${it.groupValues[1]}:${it.groupValues[2]}" } ?: p
    }

    /**
     * 72q (Pegasus-launch, RP6): the collection folders ([dirs], absolute) Pegasus holds no exact folder grant for, given its
     * grants ([held], "storage:path"; null = unreadable: then all are missing). A parent grant doesn't count (tree URIs match exactly).
     */
    fun pegasusMissingGrants(dirs: List<String>, held: List<String>?): List<String> = dirs.distinct().filter { d ->
        val want = treeIdOf(d)
        held.orEmpty().none { it.substringBefore(':').equals(want.substringBefore(':'), true) && it.substringAfter(':').trimEnd('/') == want.substringAfter(':') }
    }

    /** The by-hand line for Pegasus' folder access, naming the folders (its own route, proven on the RP6). */
    fun pegasusGrantLine(folders: List<String>): String =
        "In Pegasus: Start > Settings > Accessible Android directories > + > pick each games folder (" + folders.joinToString(", ") +
            ") > Use this folder > Allow. Without it Pegasus can't start games from those folders"

    /** 72q (Thor 72o, proven): apps whose start puts their real page on another screen; moved to the main screen. */
    val MOVE_TO_MAIN_SCREEN = setOf("com.k2.consolelauncher", "jr.brian.home")

    /**
     * `am stack list`: the RootTask ids holding [pkg] on a screen other than the main one ("RootTask id=548 ... displayId=4",
     * then its "taskId=548: com.k2.consolelauncher/.MainActivity ..." line).
     */
    fun rootTasksOffMain(dump: String, pkg: String): List<Int> {
        val out = mutableListOf<Int>()
        var id: Int? = null; var display: Int? = null
        for (line in dump.lines()) {
            Regex("RootTask id=(\\d+).*?displayId=(\\d+)").find(line)?.let { m -> id = m.groupValues[1].toInt(); display = m.groupValues[2].toInt() }
            val root = id; val d = display
            if (root != null && d != null && d != 0 && Regex("taskId=\\d+: " + Regex.escape(pkg) + "/").containsMatchIn(line) && root !in out) out += root
        }
        return out
    }

    /** 72q (Mupen/YabaSanshiro RP6): the Play licence line, only for an app whose "Buy game to continue" page was seen. */
    fun playWallLine(app: String): String = "$app: Google Play asks to buy it on this handheld. Open the Play Store, sign in with the " +
        "Google account that bought $app, and install or update it from there (don't press Buy if you already own it). Then do its steps below"

    /** 72q (YabaSanshiro RP6): what to do before its first start (replaces 72o's "open it once (press START)" line). */
    const val YABA_FIRST_OPEN = "open it yourself first (if Google Play asks to buy it, sign in to Play with the account that bought it and " +
        "install or update it from Play, without pressing Buy), press START on its first page, then run Set Up again"

    /** 72p: ES-DE's theme is proven when es_settings reads back as set ([settingsAsSet]) and its folder is in ES-DE's themes. */
    fun themeProven(settingsAsSet: Boolean, folderThere: Boolean): Boolean = settingsAsSet && folderThere

    // ---- 72p (Flip 2 proof): Dolphin for Handheld's games folders, one entry per folder ----

    /**
     * A folder Android's picker gave as a tree URI ("content://com.android.externalstorage.documents/tree/primary%3AROMs%2Fgc")
     * as a plain path ("/storage/emulated/0/ROMs/gc"; a card's id "3837-6662" -> "/storage/3837-6662"), else null.
     */
    fun treePath(uri: String): String? {
        val m = Regex("^content://com\\.android\\.externalstorage\\.documents/tree/([^/]+)$").find(uri.trim()) ?: return null
        val id = java.net.URLDecoder.decode(m.groupValues[1].replace("+", "%2B"), "UTF-8")
        val vol = id.substringBefore(':'); val rest = id.substringAfter(':', "")
        val root = if (vol.equals("primary", true)) "/storage/emulated/0" else "/storage/$vol"
        return (root + "/" + rest).trimEnd('/')
    }

    /** Two ISOPath entries are the same folder (a tree URI and its plain path, or the same path with another case/slash). */
    fun sameFolder(a: String, b: String): Boolean {
        fun key(p: String) = (treePath(p) ?: p.trim()).trimEnd('/').lowercase()
        return key(a) == key(b)
    }

    /**
     * Dolphin's games folders: the old ones in their order, then [add], each folder once; where a folder is listed both as a tree
     * URI and as a plain path, the plain path is kept (proven: plain paths work with its legacy storage access).
     */
    fun dolphinIsoPaths(old: List<String>, add: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (p in old + add) {
            val i = out.indexOfFirst { sameFolder(it, p) }
            if (i < 0) out += p else if (out[i].startsWith("content://") && !p.startsWith("content://")) out[i] = p
        }
        return out
    }

    /** [text] without the keys of [section] whose names match [key] (Dolphin's old ISOPathN before the list is written again). */
    fun dropIniKeys(text: String, section: String, key: Regex): String {
        var inSec = false
        return text.lines().filter { line ->
            val t = line.trim()
            if (t.startsWith("[") && t.endsWith("]")) { inSec = t.substring(1, t.length - 1) == section; true }
            else !(inSec && t.indexOf('=') > 0 && key.matches(t.substring(0, t.indexOf('=')).trim()))
        }.joinToString("\n")
    }

    // ---- 72p (Flip 2 72o): files and games the handheld doesn't have are said plainly, never red ----

    /** "<what> wasn't found on this handheld (looked in <places>): add it to <where>, then run Set Up again". */
    fun missingLine(what: String, where: String, lookedIn: String): String =
        "$what wasn't found on this handheld (looked in $lookedIn): add it to $where, then run Set Up again"

    /** A skip line that waits for the user to add something (games, BIOS, firmware): info, To do by hand, never red. */
    fun waitsForUser(text: String): Boolean = text.contains("then run Set Up again")

    /**
     * Every storage RGF looks through for BIOS, keys and firmware: internal storage and every mounted removable volume, whatever
     * storage the games are on (Flip 2 72o: the card's PS2 BIOS and Vita PUPs were missed with the games on internal storage).
     */
    fun storageRoots(internal: java.io.File, removable: List<java.io.File>): List<java.io.File> =
        (listOf(internal) + removable).distinctBy { it.absolutePath.trimEnd('/') }

    /** Build 72o (review H6): what to do when Android turns Wireless debugging off during a run. */
    const val WD_OFF_STEPS = "Android switched it off. Turn it back on: Settings > System > Developer options > Wireless debugging > On " +
        "(stay on the same Wi-Fi). Then come back here: Set Up connects again by itself and carries on where it was."

    // ---- 72o demotions (owner-approved release plan; review H2): routes that never passed inside RGF go by hand ----

    /** melonDS "DS BIOS directory already set, left as it is" (72h MEL): no RGF pass line, so off; the folder is picked again. */
    const val MEL_SKIP = false

    /** Redream's Lite-mode screen route (REDREAM_LITE): by hand; its redream.cfg write stays. */
    const val REDREAM_LITE_DEMOTED = true

    /** Cocoon's ES-DE link on the Artwork page: by hand, the official route (cocoon-shell.com/wiki/es-de-migration). */
    const val COCOON_ART_BY_HAND = "By hand: in Cocoon open Settings > Library & Data > ES-DE Integration, choose this artwork folder " +
        "as the ES-DE folder, review the platform matches, choose which one wins, then start the sync"

    // ---- 72o (review C4, H7): screen scripts only on proven versions and English handhelds ----

    private fun normVersion(v: String): String = v.trim().lowercase().removePrefix("v")

    /**
     * The installed [versionName] is one a script was proven on: equal to a listed one, or that one plus a build suffix
     * ("0.1-8969" proves "0.1-8969-g611bb8fb4"; "3.1" never proves "3.11"). An empty list = no data: the steps run as before.
     * An unreadable version with a list is not proven.
     */
    fun versionProven(versionName: String, proven: List<String>): Boolean {
        if (proven.isEmpty()) return true
        val v = normVersion(versionName)
        if (v.isEmpty()) return false
        return proven.map(::normVersion).any { p -> v == p || listOf('-', '+', '_', ' ').any { c -> v.startsWith(p + c) } }
    }

    fun newerVersionLine(app: String, version: String): String =
        "this version of $app (${version.ifEmpty { "unknown" }}) is newer than RGF Setup knows"

    /** The leading dotted number of a version ("v2.0.0-beta.8.10" -> [2, 0, 0], "3.0.294 (beta)-pro" -> [3, 0, 294]), or null. */
    fun versionNumbers(v: String): List<Int>? =
        Regex("\\d+(\\.\\d+)*").find(v.trim().lowercase().removePrefix("v"))?.value?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.isNotEmpty() }

    /** Compares dotted numbers (missing parts count as 0). */
    fun compareVersionNumbers(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) { val c = (a.getOrElse(i) { 0 }).compareTo(b.getOrElse(i) { 0 }); if (c != 0) return c }
        return 0
    }

    /**
     * 72q (RG557 72o: Mupen64Plus FZ Pro 3.0.294 was called "newer" than 3.0.332): the version-gate line says older, newer, or
     * "a version RGF Setup hasn't tested" (between known ones, the same number with another build, or not comparable).
     */
    fun versionLine(app: String, version: String, proven: List<String>): String {
        val v = version.ifEmpty { "unknown" }
        val mine = versionNumbers(version)
        val known = proven.mapNotNull { versionNumbers(it) }
        val knows = proven.joinToString()
        return when {
            mine == null || known.isEmpty() -> "this version of $app ($v) isn't one RGF Setup has tested (it knows $knows)"
            known.all { compareVersionNumbers(mine, it) < 0 } ->
                "this version of $app ($v) is older than the one RGF Setup knows ($knows): update it and run Set Up again, or do its steps by hand"
            known.all { compareVersionNumbers(mine, it) > 0 } -> "this version of $app ($v) is newer than RGF Setup knows"
            else -> "this version of $app ($v) isn't one RGF Setup has tested (it knows $knows)"
        }
    }

    /** A version that is a commit name (Azahar RF: 097eb754f-vanilla). */
    private val COMMIT = Regex("^(?=[0-9a-f]*[a-f])(?=[0-9a-f]*\\d)[0-9a-f]{7,12}(-|$)")

    /**
     * 1.0.1 (owner, 1 Dec, Odin 3 Portal run 3: ARMSX2 3.0, Azahar 2127.1 and ARMSX3 1.7.4 were left alone only for being
     * newer): "older", "newer" or "untested" for a version that isn't proven, by the same comparison as [versionLine].
     */
    fun versionKind(version: String, proven: List<String>): String {
        val mine = versionNumbers(version)
        val known = proven.mapNotNull { versionNumbers(it) }
        return when {
            // 28 Dec: a build named by its commit (Azahar RF 097eb754f) has no order; it was called "older" for its first digits.
            mine == null || known.isEmpty() || COMMIT.containsMatchIn(version) -> "untested"
            known.all { compareVersionNumbers(mine, it) < 0 } -> "older"
            known.all { compareVersionNumbers(mine, it) > 0 } -> "newer"
            else -> "untested"
        }
    }

    /**
     * 1.0.1 (owner, 1 Dec): a version RGF Setup hasn't tested still gets its usual steps, because the setup screens rarely
     * change between versions. Each step finds its button by its text before tapping, so a changed screen stops it instead
     * of a wrong tap, and destructive buttons are never pressed. Blind scripts (key presses without reading the screen)
     * still wait for a tested version, because they can't notice a changed screen.
     * 76y99g (owner, 23 Dec: not even trying a new version "breaks confidence"): blind scripts are tried too (PPSSPP, slot.:
     * fresh installs only, and each keeps its own proof, PSP/SYSTEM or the folder grant). A step that doesn't work says
     * "new version, do by hand"; a version that changed everything is caught in our update cycles.
     */
    @Suppress("UNUSED_PARAMETER")
    fun tryUntested(blind: Boolean): Boolean = true

    /** 1.0.1 (Odin 3 Portal, ARMSX2 3.0): ARMSX2 3.0 and later sign in on their own RetroAchievements page, not by file. */
    fun armsx2SignsInInApp(version: String): Boolean = (versionNumbers(version)?.firstOrNull() ?: 0) >= 3

    /** The log line when an untested version's steps are tried. */
    fun tryingLine(app: String, version: String, proven: List<String>): String {
        val v = version.ifEmpty { "unknown" }
        return when (versionKind(version, proven)) {
            "newer" -> "$app $v is newer than RGF Setup has tested (${proven.joinToString()}): trying its usual steps"
            "older" -> "$app $v is older than RGF Setup has tested (${proven.joinToString()}): trying its usual steps"
            else -> "$app $v isn't a version RGF Setup has tested (${proven.joinToString()}): trying its usual steps"
        }
    }

    /**
     * 1.0.1 (owner, 1 Dec): what to do when an untested version's steps stop. Older: update the app to its newest version
     * and run Set Up again, unless the app can't be updated ([canUpdate] false: an app the system protects, such as
     * GammaOS's own builds), then by hand. Newer or untested: by hand.
     */
    fun untestedStopHint(app: String, version: String, proven: List<String>, canUpdate: Boolean = true): String {
        val v = version.ifEmpty { "unknown" }
        return when {
            versionKind(version, proven) == "older" && canUpdate ->
                "$app $v is older than RGF Setup has tested: update $app to its newest version, then run Set Up again"
            versionKind(version, proven) == "older" ->
                "$app $v is older than RGF Setup has tested and comes with this system, so do the rest of its steps by hand"
            // 76y50 (owner, 17 Dec): the version is in the log; it is rarely the cause, so Results doesn't blame it.
            // 76y99g (owner, 23 Dec): a newer version whose steps didn't work says so plainly.
            versionKind(version, proven) == "newer" -> "new version of $app ($v), do by hand: finish setting up $app by hand"
            else -> "finish setting up $app by hand"
        }
    }

    /** 72q (RG557 72o): RPCSX's own GitHub download failed twice: what to do (info, To do by hand; never red). */
    const val RPCSX_DOWNLOAD_LATER = "RPCSX: its own download from GitHub is waiting for GitHub's hourly limit (shared by everything on " +
        "your Wi-Fi): open RPCSX later, while online, and it finishes by itself, then run Set Up again for its firmware"

    /** 72q (RG557 72o DuckStation): an open navigation drawer's list (Material NavigationView), scrolled before any list behind it. */
    fun isDrawerList(viewId: String): Boolean = Regex(":id/(design_navigation_view|navigation_view|nav_view)$").containsMatchIn(viewId)

    /** 72q (RG557 72o ES-DE): "Already granted" is tapped the first time, and again only while a fresh read still shows its page. */
    fun tapAgain(attempt: Int, pageStillShown: Boolean): Boolean = attempt == 1 || pageStillShown

    /** The app pages are read in English only (review H7): a handheld in another language gets files only, no screen steps. */
    fun englishSystem(language: String): Boolean = language.lowercase().let { it == "en" || it.isEmpty() }

    /**
     * 1.0.1 language support (plan F1): apps proven to set up on a handheld in another language (a real Set Up with the system
     * language changed, LANGUAGE_SUPPORT_PLAN.md section 5 step 3). Only these get screen steps on a non-English handheld.
     * Empty until that run: every other app keeps today's "to do by hand".
     */
    val LANGUAGE_PROVEN: Set<String> = setOf(
        // 3 Dec 2026, test 74y, real Set Up with the system language changed (logs/lang-*): AYN Thor in Chinese (Simplified),
        // Retroid Pocket 4 Pro in Japanese, Retroid Pocket Flip 2 in Portuguese (Brazil). All Android 13.
        "org.azahar_emu.azahar",            // Thor, RP4 Pro, Flip 2
        "org.dolphinemu.dolphinemu",        // Thor, RP4 Pro, Flip 2
        "dev.eden.eden_emulator",           // Thor, RP4 Pro, Flip 2
        "com.github.stenzek.duckstation",   // Thor, Flip 2
        "com.armsx2",                       // Thor (setup), Flip 2
        "com.magneticchen.daijishou",       // RP4 Pro, Flip 2
        "org.vita3k.emulator",              // Thor
        "com.nanodata.armsx",               // RP4 Pro (ARMSX1); also RP4 Pro in Italian
        // 3 Dec 2026, test 75b: Flip 2 in Spanish, RP4 Pro in Italian (logs/lang-flip2-es, lang-rp4pro-it).
        "me.magnum.melonds",                // Flip 2 (es), RP4 Pro (it): picker and Allow box passed after the 74z fix
        // 3 Dec 2026, test 75c, RP4 Pro in Spanish, fresh installs (logs/rp4pro-final): games folder picked and read back.
        "info.cemu.cemu",                   // picked Roms/wiiu, controls and settings.xml read back
        "com.flycast.emulator",             // picked Roms/dreamcast, renderer Vulkan read back
    ) // Not yet: Citra MMJ (games folder not checked), PPSSPP (it saves its language on its first start: an English first start
      // could leave it English for good; plan F3), X1 Box (already set up).

    /** The pre-start warning on a non-English handheld (plan F12: one text). */
    fun notEnglishWarning(perAppSupported: Boolean, provenNames: List<String>): String =
        if (perAppSupported && provenNames.isNotEmpty())
            "The system language isn't English. RGF Setup shows ${provenNames.joinToString()} in English while it sets them up, then puts " +
                "them back. For the other apps it installs them and writes their settings files, but their on-screen steps go under " +
                "To do by hand. To have it all done, set the language to English (Settings > System > Languages) before Start."
        else "The system language isn't English. RGF Setup reads app screens in English only, so it will install the apps and write " +
            "their settings files, but every on-screen step goes under To do by hand. To have it all done, set the language " +
            "to English (Settings > System > Languages) before Start."

    /** Plan F1: on a non-English handheld an app's screens are read only on Android 13+, for a proven app, once it reads back English. */
    fun screensInThisLanguage(systemEnglish: Boolean, perAppSupported: Boolean, proven: Boolean, switchedOrNotNeeded: Boolean): Boolean =
        systemEnglish || (perAppSupported && proven && switchedOrNotNeeded)

    const val NOT_ENGLISH_TODO = "This handheld's language isn't English. RGF Setup installed the apps and wrote their settings files, " +
        "but it reads app screens in English only, so every app's on-screen steps are listed here to do by hand. " +
        "Or switch the system language to English (Settings > System > Languages) and run Set Up again."

    // ---- 72o (review H3/H4): one status per part from one rule; its marker only on proof; its text agrees ----

    /** A note that is a proof RGF itself read in the app ("... (read back)"). */
    private val READ_BACK = Regex("\\(read back\\)")
    private val PREPARING = Regex("(?i)still preparing")
    private val SAYS_UNCHECKED = Regex("(?i)can't be checked|isn't checked|not checked")

    /**
     * The part's status (a [com.example.sdcardautoloadforandroidsetup.model.RunStatus] name) from its post-check verdict
     * ("OK", "NOT_SET", "UNKNOWN", or null when the part has no check), whether its script read its own proof, and its notes.
     * Something still being prepared (RPCSX compiling, "file 0 of 142") is never checked.
     */
    fun partStatus(verdict: String?, proven: Boolean, notes: List<String>, neverChecked: Boolean = false): String = when {
        notes.any { PREPARING.containsMatchIn(it) } -> "NOT_CHECKED"
        verdict == "OK" -> "CHECKED"
        verdict == "NOT_SET" -> "FAILED"
        verdict == "UNKNOWN" -> if (proven || notes.any { READ_BACK.containsMatchIn(it) }) "CHECKED" else "NOT_CHECKED"
        neverChecked -> "NOT_CHECKED"
        proven -> "CHECKED"
        else -> "DONE"
    }

    /** A part is marked done for its install only when its proof was read (CHECKED) or it has no check at all (DONE). */
    fun marksDone(status: String): Boolean = status == "CHECKED" || status == "DONE"

    /**
     * The row's text, agreeing with [status]: a checked part never says "can't be checked" / "isn't checked"; a part still
     * being prepared starts with "installed, still preparing" and doesn't say "can't be checked" either.
     */
    fun partText(status: String, checks: List<String>, notes: List<String>): List<String> {
        val all = (checks + notes).filter { it.isNotEmpty() }.distinct()
        return when {
            status == "CHECKED" -> all.filterNot { SAYS_UNCHECKED.containsMatchIn(it) }
            notes.any { PREPARING.containsMatchIn(it) } -> listOf("installed, still preparing") + all.filterNot { it.contains("can't be checked") }
            else -> all
        }
    }

    // ---- 72l: branch decisions wait for their page to settle (Cocoon 3.12 Data folder, Rotate 72j) ----

    /** How long after a page match a missing branch text is still looked for. */
    const val BRANCH_SETTLE_MS = 2_000L

    /** Milliseconds left to keep reading for a branch's text after a page match at [matchedAt] (0 = decide now). */
    fun branchSettleLeft(matchedAt: Long, now: Long): Long = if (matchedAt <= 0L) 0L else maxOf(0L, matchedAt + BRANCH_SETTLE_MS - now)

    /** Cocoon's import page: "Imported 3846 games!" -> 3846. */
    fun cocoonImported(text: String): Int? = Regex("^Imported (\\d+) games!?$").find(text.trim())?.groupValues?.get(1)?.toIntOrNull()

    /** Cocoon/scan_debug.log: the last scan's root ("Root URI: ...") and "Found N platform dirs", or null. */
    fun cocoonScanLog(log: String): Pair<String, Int>? {
        val lines = log.lines()
        val at = lines.indexOfLast { it.contains("Root URI:") }
        if (at < 0) return null
        val root = lines[at].substringAfter("Root URI:").trim()
        val n = lines.drop(at).firstNotNullOfOrNull { Regex("Found (\\d+) platform dirs").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: return null
        return root to n
    }

    // ---- 72n: Cocoon's ES-DE link judged by its database log ----

    /**
     * cocoon-database-log.txt: "mutation.complete operation=apply-game-scrape-batch ... games=N" lines written at or after [after]
     * ("yyyy-MM-dd HH:mm:ss"; "" = all): (batches, games summed).
     */
    fun cocoonScrapeSince(log: String, after: String): Pair<Int, Int> {
        val lines = log.lines().filter { it.contains("mutation.complete operation=apply-game-scrape-batch") }.filter { l ->
            val at = Regex("^\\[(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d)").find(l)?.groupValues?.get(1) ?: return@filter false
            after.isEmpty() || at >= after
        }
        return lines.size to lines.sumOf { Regex("games=(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
    }

    /** Batches have stopped growing: no new one for 15 s. */
    fun batchesSettled(quietSince: Long, now: Long): Boolean = now - quietSince >= 15_000L

    /** Build 72n: blackbox files written by an earlier Set Up run move into AutoSetup/blackbox/previous (one generation kept). */
    const val BLACKBOX_PREVIOUS = "previous"

    /** Moves every file in [dir] into [dir]/previous, which first loses what it held. */
    fun rotateBlackbox(dir: java.io.File) {
        try {
            val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
            if (files.isEmpty()) return
            val prev = java.io.File(dir, BLACKBOX_PREVIOUS).apply { mkdirs() }
            prev.listFiles()?.forEach { it.delete() }
            for (f in files) if (!f.renameTo(java.io.File(prev, f.name))) f.delete()
        } catch (_: Exception) {}
    }

    // ---- 72m: Cocoon's import judged by its own files; a parked app brought back, not opened fresh ----

    /** A time as Cocoon's logs write it ("2026-11-28 21:54:48"), this handheld's clock. */
    fun logStamp(millis: Long): String = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(millis))

    /**
     * cocoon-database-log.txt: the games count of the last "mutation.complete operation=commit-initial-scan ... games=N" written
     * at or after [after] (same "yyyy-MM-dd HH:mm:ss" format; "" = any), else null.
     */
    fun cocoonInitialScanDone(log: String, after: String): Int? {
        val l = log.lines().lastOrNull { it.contains("mutation.complete operation=commit-initial-scan") } ?: return null
        val at = Regex("^\\[(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d)").find(l)?.groupValues?.get(1) ?: return null
        if (after.isNotEmpty() && at < after) return null
        return Regex("games=(\\d+)").find(l)?.groupValues?.get(1)?.toIntOrNull()
    }

    /** `dumpsys activity activities`: the activity records of [pkg] ("Hist #N: ActivityRecord{... u0 pkg/.Activity t400}"). */
    fun histCount(dump: String, pkg: String): Int = Regex("Hist\\s+#\\d+:\\s+ActivityRecord\\{[^}]*\\s" + Regex.escape(pkg) + "/").findAll(dump).count()

    /** The top (first listed) activity of [pkg] in that dump, as "pkg/.Activity", or null. */
    fun topActivityOf(dump: String, pkg: String): String? =
        Regex("Hist\\s+#\\d+:\\s+ActivityRecord\\{[^}]*\\s(" + Regex.escape(pkg) + "/[\\w.$]+)").find(dump)?.groupValues?.get(1)

    /** Re-opening made a new page: it had pages before and has more now. */
    fun newPageMade(before: Int, after: Int): Boolean = before > 0 && after > before

    /** RPCSX.log lines the rules read (fetched with grep: the log is 2+ MB). */
    const val RPCSX_LOG_LINES = "Compiled module|Compiling PPU Modules|VFS: Unmounting"

    /** "Update to default settings?" lists only apps this run may change: never one the wizard's exact picks leave alone. */
    fun paidAskList(all: Collection<String>, off: Set<String>, ok: (String) -> Boolean): List<String> = all.filter { it !in off && ok(it) }

    // ---- 72j: done markers from older builds (Classic 72i: iiSU, RPCSX, DuckStation "already done" after pm clear) ----

    /** Left in the app's own files folder when a part is marked done: pm clear deletes it with the app's data. */
    const val DONE_SENTINEL = ".rgf-setup-done"

    /**
     * Build 72k (Classic 72j: DuckStation covers' check wrote the one shared sentinel, then its failed controls read it as done):
     * one sentinel per part, ".rgf-done-<part>" ("tapdone_<pkg>" -> ".rgf-done-tapdone", "ctldone_<pkg>" -> ".rgf-done-ctldone").
     */
    fun sentinelName(doneKey: String, pkg: String): String =
        ".rgf-done-" + doneKey.removeSuffix(pkg).lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "setup" }

    /** Apps whose proof is read inside the app (no data RGF can read): their marker is never trusted; the script re-reads it. */
    // test 74q: the speaker EQ too (a reboot can undo it; its script reads everything first and changes only what is not set).
    private val REPROVE_IN_APP = setOf("com.k2.consolelauncher", SpeakerEq.PACKAGE)
    fun trustsMarker(pkg: String): Boolean = pkg !in REPROVE_IN_APP

    /**
     * RPCSX already set up (Classic 72j second run said only "already done"): what fw.json and its log show. Null when fw.json
     * doesn't say Installed (the caller keeps its own line).
     */
    fun rpcsxDoneLine(fwJson: String, log: String, progress: String): String? {
        val ver = rpcsxFirmware(fwJson) ?: return null
        val n = rpcsxCompiled(log)
        return when {
            progress.isNotEmpty() -> "RPCSX firmware $ver installed; it is still preparing it ($progress)"
            rpcsxCompileDone(progress, log) -> "RPCSX firmware $ver installed and prepared ($n modules)"
            else -> "RPCSX firmware $ver installed (its log shows $n of 168 modules prepared)"
        }
    }

    /** What RGF itself puts in an app's data folder (BIOS, keys, covers, Switch firmware, config written by file). */
    private val RGF_MADE = setOf("bios", "keys", "covers", "nand", "config")

    /** The entries of an app's data folder the app made itself (RGF's own copies and dot-files left out). */
    fun appMadeEntries(entries: List<String>): List<String> = entries.map { it.trim().trimEnd('/') }
        .filter { it.isNotEmpty() && !it.startsWith(".") && it !in RGF_MADE }

    /**
     * The app's real proof that the part marked done ([doneKey]) is still there: false = its data was cleared, true = still
     * there, null = nothing to tell (an app that keeps no data where RGF can read it: the marker alone decides, as before).
     * RPCSX's firmware: fw.json says Installed. Others that keep data in Android/data|media ([normallyHasData]): the app's own
     * files there ([filesEntries] of Android/data/<pkg>/files, [mediaEntries] of Android/media/<pkg>), not only RGF's copies
     * (DuckStation after pm clear: only the bios RGF copied; iiSU: nothing).
     */
    fun dataProof(pkg: String, doneKey: String, fwJson: String?, filesEntries: List<String>, mediaEntries: List<String>, normallyHasData: Boolean,
                  grantHeld: Boolean? = null): Boolean? {
        if (pkg == "net.rpcsx" && doneKey.startsWith("tapdone_")) return rpcsxFirmware(fwJson.orEmpty()) != null
        // 72k DuckStation: its saved access to the psx folder (its own files say nothing: only playtime.dat, 0 bytes).
        if (grantHeld != null) return grantHeld
        if (!normallyHasData) return null
        return appMadeEntries(filesEntries).isNotEmpty() || appMadeEntries(mediaEntries).isNotEmpty()
    }

    /**
     * Build 72k: an app that keeps its settings only in Android/data|media (every manifest config folder is there). Apps with
     * another folder too (Azahar/Citra "azahar-emu/config", RetroArch "RetroArch/config") may never make Android/data/<pkg>/files,
     * so its absence proves nothing for them.
     */
    fun onlyAndroidData(pkg: String, configs: List<String>): Boolean =
        configs.isNotEmpty() && configs.all { it.startsWith("Android/data/$pkg") || it.startsWith("Android/media/$pkg") }

    /** Every folder that existed when the app was marked done still exists. */
    fun stateKept(saved: Set<String>, now: Set<String>): Boolean = now.containsAll(saved)

    // ---- RPCSX compile state (Classic 72g: killed 1.9 s after "installed and prepared") ----

    /** Its compile has started: the notification shows, or its log says "Compiling PPU Modules". */
    fun rpcsxCompileStarted(progress: String, log: String): Boolean = progress.isNotEmpty() || log.contains("Compiling PPU Modules")

    /** Its compile is finished: all 168 modules in its log (then "VFS: Unmounting"), and no notification. */
    fun rpcsxCompileDone(progress: String, log: String): Boolean = progress.isEmpty() && rpcsxCompiled(log) >= 168

    /** C16 pre-check: Android's own reserve (lowBytes, 500 MB on the Rotate) plus about twice the APK must be free. */
    const val ANDROID_RESERVE = 500L * 1024 * 1024
    fun spaceForInstall(freeBytes: Long, apkBytes: Long, dataBytes: Long = 0L): Boolean = freeBytes >= ANDROID_RESERVE + 2 * apkBytes + dataBytes

    /** Build 72j: what an app fills right after its setup, beyond its APK (RPCSX Rotate: ~207 MB of data after its firmware compile). */
    fun setupDataBytes(pkg: String?): Long = when (pkg) { "net.rpcsx" -> 207_000_000L; else -> 0L }

    /**
     * Build 72j (RPCSX Rotate: the card's bios folder had ~340 files, PS3UPDAT.PUP took ~140 swipes; the picker's Search on the
     * card spun over 3 min, so it is never used): where the PUP is picked from, in order: "download" (internal Download's top),
     * "internal" (internal storage's bios folder), "card" (the card walk, last).
     */
    fun pupPickOrder(inDownload: Boolean, internalBios: Boolean, onCard: Boolean): List<String> =
        listOfNotNull("download".takeIf { inDownload }, "internal".takeIf { internalBios }, "card".takeIf { onCard })

    /** F2 Cocoon: "✓ Synced! 332 ES-DE images linked, 173 games refreshed, ..." -> 332, else null. */
    fun cocoonSynced(text: String): Int? = Regex("Synced!\\s*(\\d+) ES-DE images? linked").find(text)?.groupValues?.get(1)?.toInt()

    /** Cocoon/cocoon-database-log.txt: the last "apply-game-scrape-batch ... games=N" -> N, else null. */
    fun cocoonScrapeGames(log: String): Int? = log.lines().lastOrNull { it.contains("apply-game-scrape-batch") && Regex("games=\\d+").containsMatchIn(it) }
        ?.let { Regex("games=(\\d+)").find(it)!!.groupValues[1].toInt() }

    /** melonDS: the value under its "DS BIOS directory" row ("Not set" or the folder), null when the row isn't on screen. */
    fun melonBiosValue(texts: List<String>): String? {
        val at = texts.indexOfFirst { it.trim() == "DS BIOS directory" }
        return if (at < 0) null else texts.getOrNull(at + 1)?.trim()?.takeIf { it != "DSi BIOS directory" }
    }

    /** melonDS: its DS BIOS directory row shows a folder already (anything but "Not set"/empty). */
    fun melonBiosSet(value: String?): Boolean = value != null && value.isNotBlank() && !Regex("(?i)^not set$").matches(value.trim())

    /** C13: Google Play's licence page is in front ("Buy game to continue" / "Buy game" in com.android.vending's focused window). */
    fun playWall(focusLine: String, playTexts: List<String>): Boolean =
        focusLine.contains("com.android.vending") && playTexts.any { Regex("(?i)^Buy game( to continue)?$|buy it on Google Play").containsMatchIn(it) }

    // ---- RPCSX firmware (AUTOMATION_QUEUE.md "RPCSX"; maps/net.rpcsx/crawl-20250425-classic) ----

    /** fw.json {"version":"4.92","status":"Installed"} -> "4.92"; null unless it says Installed. */
    fun rpcsxFirmware(json: String): String? {
        if (!Regex("\"status\"\\s*:\\s*\"Installed\"").containsMatchIn(json)) return null
        return Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1)
    }

    /** From `dumpsys notification --noredact`: RPCSX's "Progress: file N of 142, ..." text, or "" when it has none. */
    fun rpcsxProgress(dump: String): String {
        val lines = dump.lines()
        val at = lines.indexOfFirst { it.contains("pkg=net.rpcsx") }
        if (at < 0) return ""
        return lines.drop(at).take(60).firstNotNullOfOrNull { l ->
            Regex("Progress: file \\d+ of \\d+.*").find(l)?.value?.trim()?.let { v ->
                // "String (Progress: ... (6m remaining))": drop the dump's own closing bracket(s), keep the text's own pair.
                var s = v
                while (s.endsWith(")") && s.count { it == ')' } > s.count { it == '(' }) s = s.dropLast(1)
                s.trimEnd(',', ' ')
            }
        }.orEmpty()
    }

    /** Modules compiled in RPCSX's log (a finished firmware compile has 168, then "VFS: Unmounting"). */
    fun rpcsxCompiled(log: String): Int = Regex("Compiled module").findAll(log).count()

    /** A compile cut short (force-stopped mid-way): no progress notification now, and its log stops before the end. */
    fun rpcsxCompileCut(progress: String, log: String, logAgeMs: Long = Long.MAX_VALUE): Boolean =
        progress.isEmpty() && !rpcsxCompileDone(progress, log) && (log.contains("Compiling PPU Modules") || rpcsxCompiled(log) > 0) && // 72g: "file 0 of 142" counts
            logAgeMs > RPCSX_QUIET_MS // 72o: a compile can show no notification change for ~10 min; a log written lately is still going

    /** Build 72o: RPCSX's compile may show nothing new for about 10 minutes; only a log quiet for longer than this is "cut short". */
    const val RPCSX_QUIET_MS = 12 * 60_000L

    fun rpcsxStillPreparing(progress: String): String =
        "RPCSX is still preparing its firmware ($progress): leave it open until its \"Firmware Installation\" notification goes"

    // ---- C17 Eden: "No files were found" is only a problem when there are Switch games ----

    private val SWITCH_EXT = setOf("nsp", "xci", "nsz", "xcz", "nca", "nro")

    /** test 74o (E2; Flip 2, 2 Dec: an update-only .nsp counted as "1 Switch game file"): what a Switch file is. */
    enum class SwitchKind { GAME, UPDATE, DLC }

    private val SWITCH_ID = Regex("(?i)(?<![0-9a-f])(01[0-9a-f]{14})(?![0-9a-f])")
    private val SWITCH_TIK = Regex("(?i)(01[0-9a-f]{14})[0-9a-f]{16}\\.tik")

    /** A title ID's kind: ends 000 = the base game, 800 = an update, anything else = DLC. */
    fun switchKindOfId(titleId: String): SwitchKind = when {
        titleId.endsWith("000") -> SwitchKind.GAME
        titleId.endsWith("800") -> SwitchKind.UPDATE
        else -> SwitchKind.DLC
    }

    /**
     * test 74o (E2): a Switch file's kind from its [name], else from its first bytes ([head], may be null).
     * 1. a 16-digit title ID in the name ("[010013C00E930800]"); 2. an "[UPD]"/"[DLC]" tag; 3. .xci/.xcz = a game;
     * 4. an .nsp/.nsz file table (PFS0) naming a ticket "<title id><16 more>.tik"; else a game, as before (no new false notes).
     */
    fun switchKind(name: String, head: ByteArray? = null): SwitchKind {
        SWITCH_ID.find(name)?.let { return switchKindOfId(it.groupValues[1]) }
        if (Regex("(?i)[\\[(](upd|update)[\\])]").containsMatchIn(name)) return SwitchKind.UPDATE
        if (Regex("(?i)[\\[(]dlc[\\])]").containsMatchIn(name)) return SwitchKind.DLC
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext == "xci" || ext == "xcz") return SwitchKind.GAME
        if (head != null && head.size > 16 && String(head, 0, 4, Charsets.ISO_8859_1) == "PFS0")
            SWITCH_TIK.find(String(head, Charsets.ISO_8859_1))?.let { return switchKindOfId(it.groupValues[1]) }
        return SwitchKind.GAME
    }

    /** The first [max] bytes of [file] (null when unreadable). */
    private fun headOf(file: java.io.File, max: Int = 65_536): ByteArray? = try {
        file.inputStream().use { s -> val b = ByteArray(max); var n = 0
            while (n < max) { val r = s.read(b, n, max - n); if (r <= 0) break; n += r }
            b.copyOf(n) }
    } catch (_: Exception) { null }

    /** Every Switch file under [dir] (any depth, dot-files and dot-folders skipped) with its kind; empty when [dir] is null. */
    fun switchFiles(dir: java.io.File?): List<Pair<java.io.File, SwitchKind>> {
        if (dir == null || !dir.isDirectory) return emptyList()
        return dir.walkTopDown().onEnter { it == dir || !RomFolders.hidden(it.name) }
            .filter { it.isFile && !RomFolders.hidden(it.name) && it.extension.lowercase() in SWITCH_EXT }
            .map { f -> f to (if (SWITCH_ID.containsMatchIn(f.name)) switchKind(f.name) else switchKind(f.name, headOf(f))) }.toList()
    }

    /** Switch base-game files under [dir] (updates and DLC are not games: Eden lists nothing for them alone); 0 when [dir] is null. */
    fun switchGameCount(dir: java.io.File?): Int = switchFiles(dir).count { it.second == SwitchKind.GAME }

    /** test 74o (E2): Eden's plain line for a folder that holds only updates/DLC ([addOns], not empty). */
    fun edenAddOnsOnly(where: String, addOns: List<Pair<String, SwitchKind>>): String {
        val kinds = addOns.map { it.second }.toSet()
        val what = when {
            addOns.size == 1 && SwitchKind.UPDATE in kinds -> "only an update file"
            addOns.size == 1 -> "only a DLC file"
            kinds == setOf(SwitchKind.UPDATE) -> "only update files"
            kinds == setOf(SwitchKind.DLC) -> "only DLC files"
            else -> "only update/DLC files"
        }
        val names = addOns.take(2).joinToString(", ") { it.first.substringBeforeLast('.') } + if (addOns.size > 2) " and ${addOns.size - 2} more" else ""
        return "Eden: $what in $where ($names); add the base game there too and Eden will list it"
    }

    // ---- Route #2 iiSU artwork link (F1) ----

    /**
     * iiSU's ES-DE Metadata status: the proof text ("Linked: /storage/emulated/0/RGF Artwork (ES-DE Fully Linked)", or
     * "Synced 50/77 ROMs from ES-DE" with 50 > 0); "" = "No ES-DE gamelists found" (or 0 synced); null = no status shown.
     */
    /** "Linked: /storage/emulated/0/RGF Artwork" (then a line break, " (ES-DE Fully Linked)" or the end) for the artwork root [name]. */
    fun iisuLinkedRegex(name: String): String = "^Linked: .*/" + Regex.escape(name) + "(\\r?\\n| \\(|$)"

    fun iisuArtStatus(texts: List<String>): String? {
        val t = texts.map { it.trim() }
        if (t.any { it.contains("No ES-DE gamelists found", true) }) return ""
        t.firstOrNull { it.contains("Fully Linked", true) }?.let { return it }
        val synced = t.firstNotNullOfOrNull { s -> Regex("Synced (\\d+)/(\\d+) ROMs", RegexOption.IGNORE_CASE).find(s)?.let { s to it.groupValues[1].toInt() } }
        return synced?.let { (s, n) -> if (n > 0) s else "" }
    }

    // ---- Route #1 Console Launcher (AUTOMATION_QUEUE.md; maps/com.k2.consolelauncher/crawl-2.0.0-beta.8.9-rotate) ----

    /** Its games-folder line: "SD card › ROMs" (all-files suggestions) or "3837-6662 › ROMs" (after the picker). */
    fun clFolderRegex(folder: String): String = "(?i)› " + Regex.escape(folder) + "$"

    /** 72s (Thor 72r 3): the name Console Launcher shows after "›" for a games folder: its whole path below the storage. */
    fun clFolderName(relPath: List<String>): String = relPath.joinToString("/")

    /** A suggestion's remove button ("Don't use Internal storage › Download") for any folder but the games folder. */
    fun clDropThis(text: String, folder: String): Boolean {
        val m = Regex("^Don't use (.+)$").find(text.trim()) ?: return false
        return !Regex(clFolderRegex(folder)).containsMatchIn(m.groupValues[1])
    }

    /** Its Library line "24 platforms · 3470 games" -> (24, 3470), else null. */
    fun clCounts(text: String): Pair<Int, Int>? = Regex("^(\\d+) platforms? · (\\d+) games?$").find(text.trim())
        ?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }

    /**
     * Library's GAME FOLDERS (8.10 crawl 18/22): the line "<label> › <games folder>" and, right after it, "3497 games · not scanned
     * yet" -> 3497; null when the folder line isn't there (or no count follows it).
     */
    fun clFolderGames(texts: List<String>, folder: String): Int? {
        val re = Regex(clFolderRegex(folder))
        val at = texts.indexOfFirst { re.containsMatchIn(it.trim()) && !it.trim().startsWith("Remove ") && !it.trim().startsWith("Don't use ") }
        if (at < 0) return null
        return texts.drop(at + 1).take(3).firstNotNullOfOrNull { Regex("^(\\d+) games?\\b").find(it.trim())?.groupValues?.get(1)?.toInt() }
    }

    /** A point inside a list's band (strictly between its header's bottom and the button below it). */
    fun inBand(y: Int, top: Int, bottom: Int): Boolean = y > top && y < bottom

    /**
     * Two activity components are the same, "pkg/.Activity" (resolve-activity --brief's short form) or "pkg/pkg.Activity"
     * (Pegasus-72f: the short form made 7 installed emulators look "not resolved").
     */
    fun sameComponent(a: String, b: String): Boolean {
        fun full(c: String): String? {
            val s = c.trim(); val slash = s.indexOf('/'); if (slash <= 0 || slash == s.length - 1) return null
            val pkg = s.substring(0, slash); val cls = s.substring(slash + 1)
            return "$pkg/" + if (cls.startsWith(".")) pkg + cls else cls
        }
        return full(a) != null && full(a) == full(b)
    }

    /** Android's "Default home app" chooser (the Set as default trap). */
    fun clHomeChooser(pkg: String, text: String): Boolean = pkg.contains("permissioncontroller") || Regex("(?i)^Default home app$").matches(text.trim())

    // ---- F4 / F5 small result lines ----

    /** Daijishō: one line for all its systems without games (72d logged one line each, 18 on the RP6). */
    fun daijishoEmpty(names: List<String>): String = "Daijishō: no games yet for: " + names.distinct().joinToString() + " (add games, then run Set Up again)"

    /** F3: the Artwork page's "Pictures go to" line: the chosen folder, else where the last download went, else the default. */
    fun artFolderShown(chosen: String, lastDest: String): String =
        chosen.ifBlank { lastDest }.ifBlank { "ES-DE's artwork folder on the card (default)" }

    /** NeoStation after Connect: its pictures appear only after its own scan (owner + coordinator, 72e F5). */
    const val NEOSTATION_READING = "NeoStation is reading the pictures; they appear in a minute or two"

    // ---- C16: too little room on the handheld: never red ----

    /** A download/install refused for space ("Not enough space on ...", Android's INSUFFICIENT_STORAGE, "No space left"). */
    fun lowSpace(err: String?): Boolean = err != null && Regex("(?i)not enough space|insufficient_storage|no space left").containsMatchIn(err)

    fun lowSpaceTodo(name: String): String = "Free some space on the handheld (internal storage), then run Set Up again: it installs $name then"

    /**
     * Android refused the install for space although the free space can look big enough (Rotate 72d: 754 MB free for a 219 MB
     * Cocoon APK): Android keeps its own reserve free and needs about twice the APK while installing. Says so plainly.
     */
    fun installNoSpace(freeBytes: Long, apkBytes: Long, dataBytes: Long = 0L): String =
        "Not enough space on internal storage: Android refused the install with ${maxOf(0L, freeBytes) / 1_000_000} MB free " +
            "(it needs about ${(2 * apkBytes + dataBytes + 999_999) / 1_000_000} MB for this app" + (if (dataBytes > 0) " and the data it makes while it is set up" else "") + " plus its own reserve)"

    /** Redream's nav bar after Up, Up from Add Directory: LIBRARY, then Right x4 = EXIT (RP6, investigate-72d 14). */
    const val REDREAM_EXIT_RIGHTS = 4

    // ---- C13: Google Play's buy page over a paid app ----

    private val APP_WORDS = mapOf(
        "org.mupen64plusae.v3.fzurita.pro" to "Mupen64Plus FZ Pro", "org.devmiyax.yabasanshioro2.pro" to "YabaSanshiro 2 Pro",
        "io.recompiled.redream" to "Redream", "org.ppsspp.ppssppgold" to "PPSSPP Gold", "org.dolphinemu.handheld" to "Dolphin for Handheld",
        "com.radikal.gamelauncher" to "Beacon Game Launcher", "com.armsx2" to "ARMSX2", "com.armsx3" to "ARMSX3", "com.nanodata.armsx" to "ARMSX1")

    /** The app's name in a log line (never the package's last word, "pro"). */
    fun appWord(pkg: String): String = APP_WORDS[pkg] ?: pkg.substringAfterLast('.')

    /** What the user does about the Play wall (owner, 28 Nov). */
    fun playWallByHand(name: String): String = "Open $name once; if Google Play asks, sign in with the account that bought it"

    // ---- P2 iiSU ----

    /** Page 10's Library card: "N consoles" (null when the card isn't on screen, as at 720x720 before scrolling up). */
    fun iisuConsoles(texts: List<String>): Int? =
        texts.firstNotNullOfOrNull { Regex("^(\\d+) consoles?$", RegexOption.IGNORE_CASE).find(it.trim())?.groupValues?.get(1)?.toIntOrNull() }

    /**
     * 72r (Konkr-72o ib3.xml): consoles on iiSU's 07 Detected Consoles page now on screen: a name followed by its short id
     * ("Atari Lynx", "atarilynx"). Only the visible cards, so "at least" this many.
     */
    fun iisuDetected(texts: List<String>): Int {
        val id = Regex("^[a-z][a-z0-9_]*$")
        val t = texts.map { it.trim() }.filter { it.isNotEmpty() }
        return (1 until t.size).count { id.matches(t[it]) && !id.matches(t[it - 1]) && t[it - 1].first().isUpperCase() && t[it - 1] != "Detected Consoles" }
    }

    /** 72r (Konkr-72o ia.xml): 08 Asset Prep's "0 / 30 console groups" (null when not on screen). */
    fun iisuIndexing(texts: List<String>): String? = texts.map { it.trim() }.firstOrNull { Regex("^\\d+ / \\d+ console groups$").matches(it) }

    /** 72r: iiSU reopened on All Set after a restart and its count reads 0 while its indexing waits: not checked, never red. */
    fun iisuStillIndexing(groups: String?): String =
        "iiSU: still preparing its library (${groups ?: "indexing"}), so its console count can't be read yet; run Set Up again later to check it"

    /** 72r (Konkr-72o item 4): Vita3K's data folder from its config.yml ("pref-path: /storage/…/Vita3K/"), or null. */
    fun vitaPrefPath(configYml: String): String? =
        Regex("(?m)^pref-path:[ \\t]*(.*)$").find(configYml)?.groupValues?.get(1)?.trim()?.trim('"', '\'')?.trimEnd('/')?.takeIf { it.isNotBlank() }

    /** "Vita3K: Main Firmware and Font Package already installed (in /storage/…/Vita3K), nothing picked". */
    fun vitaAlreadyLine(parts: List<String>, folder: String?): String =
        "Vita3K: ${parts.joinToString(" and ")} already installed" + (folder?.let { " (in $it)" } ?: "") + ", nothing picked"

    // ---- 72r (Cocoon-72p findings 2, 3): the questions before Start only for the picked apps ----

    /** The apps Set Up signs in to RetroAchievements (token or typed login; MainViewModel's RetroAchievements line). */
    val RA_PACKAGES = setOf("com.retroarch.aarch64", "com.github.stenzek.duckstation", "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold",
        "org.dolphinemu.dolphinemu", "com.flycast.emulator", "com.armsx2", "com.nanodata.armsx", "com.armsx3", "me.magnum.melonds", "me.magnum.melondualds")

    /** The RetroAchievements box is asked for a whole run ([scope] null) or when a picked app signs in to it. */
    fun raAskApplies(scope: Set<String>?): Boolean = scope == null || scope.any { it in RA_PACKAGES }

    /** A package is in this run's picks (a whole run: every package). */
    fun inScope(pkg: String, scope: Set<String>?): Boolean = scope == null || pkg in scope

    // ---- 72r (Thor-72q): picker rows past page 8 and rows under the bottom bar ----

    /** Pages a picker row search goes through before giving up (it stops earlier when the list stops moving). */
    const val PICKER_MAX_PAGES = 60

    /** The picker's bottom bar top: its button row when read, else the screen's height less 170 px at 369 dpi (Thor p1.png). */
    fun pickerBarTop(barTop: Int?, screenHeight: Int, dpi: Int): Int = barTop ?: (screenHeight - 170 * maxOf(dpi, 120) / 369)

    /** A row may be finger-tapped only when it ends above the bottom bar (Thor: rows at y 917-950 sat under a bar from 912). */
    fun clearOfBar(rowBottom: Int, barTop: Int): Boolean = rowBottom <= barTop

    /** 72r (Thor-72q): a Daijishō sync path ("/tree/75D7-DC5F:Roms/roms") that matches none of the wanted games folders. */
    /** 72s (Thor 72r 4): Daijishō's line for a folder ("/tree/primary:ROMs/Xbox360"), whole and case-exact. */
    fun daijishoPathRegex(treeId: String): String = "^/tree/" + Regex.escape(treeId) + "$"

    /** 72s (Thor 72r 5): a settings file last written before [since] (the script's start, clock ms; 0 = unknown) is old. */
    fun staleSettings(modified: Long, since: Long): Boolean = since > 0 && modified in 1 until since - 2_000

    /**
     * 72s (Thor 72r 6): `dumpsys window` from its LAST "DISPLAY CONTENTS" section on. "WINDOW MANAGER LAST ANR" comes first and
     * embeds an old snapshot of the displays (Thor: display 0 = NeoStation long after it was gone).
     */
    fun liveWindowDump(dump: String): String {
        val at = dump.lastIndexOf("WINDOW MANAGER DISPLAY CONTENTS")
        return if (at < 0) dump else dump.substring(at)
    }

    /**
     * Is [pkg] (or, with [orPicker], Android's picker) the main screen's focused window while keys go to it? Two screens list two
     * focused windows, the second screen's first (Retroid Pocket Duo): the main screen's is taken. Read from [liveWindowDump] only.
     */
    fun frontIs(dump: String, pkg: String, orPicker: Boolean, mainDisplay: String = "0"): Boolean {
        var display = ""; var first = ""; var main = ""; var keysTo = "0"
        for (line in liveWindowDump(dump).lineSequence()) {
            val t = line.trim()
            if (t.startsWith("Display: mDisplayId=")) display = t.removePrefix("Display: mDisplayId=").takeWhile { it.isDigit() }
            else if (t.startsWith("mCurrentFocus")) {
                if (first.isEmpty()) first = t
                if (display == mainDisplay && main.isEmpty()) main = t
            } else if (t.startsWith("mTopFocusedDisplayId=")) keysTo = t.substringAfter('=').takeWhile { it.isDigit() }
        }
        if (keysTo != mainDisplay) return false
        val focus = main.ifEmpty { first }
        return focus.contains(pkg) || (orPicker && focus.contains("documentsui"))
    }

    /**
     * 1.0.1 (Odin 3 Portal run 2, owner 1 Dec): what has the main screen's focus, for the log: its package, "nothing" (no focused
     * window, e.g. mid-switch), or "?" if the dump has no focus line.
     */
    fun focusedPkg(dump: String): String {
        var display = ""; var first = ""; var main = ""
        for (line in liveWindowDump(dump).lineSequence()) {
            val t = line.trim()
            if (t.startsWith("Display: mDisplayId=")) display = t.removePrefix("Display: mDisplayId=").takeWhile { it.isDigit() }
            else if (t.startsWith("mCurrentFocus")) {
                if (first.isEmpty()) first = t
                if (display == "0" && main.isEmpty()) main = t
            }
        }
        val focus = main.ifEmpty { first }.ifEmpty { return "?" }
        if (focus.endsWith("=null")) return "nothing"
        // "mCurrentFocus=Window{ca0c9a4 u0 org.ppsspp.ppsspp/org.ppsspp.ppsspp.PpssppActivity}" or "Window{14ec9da u0 com.odin.gameassistant}"
        return focus.substringAfter(" u0 ", focus).substringBefore('/').substringBefore('}').trim().ifEmpty { "?" }
    }

    /**
     * 1.0.1 (Odin 3 Portal run 2): PPSSPP's set-up stopped twice "no longer in front" while PPSSPP was open; the Odin puts its own
     * game assistant windows over a game for a moment. Before giving up, look again for up to [tries] x [gapMs] (3 s): true as soon
     * as [check] says the app is in front. Nothing is pressed while waiting, so a press can still only reach the right app.
     */
    fun stillFront(check: () -> Boolean, sleep: (Long) -> Unit, tries: Int = 7, gapMs: Long = 500): Boolean {
        repeat(tries) { i ->
            if (check()) return true
            if (i < tries - 1) sleep(gapMs)
        }
        return false
    }

    /** 72s (Thor 72r 1): the picker is gone only when documentsui shows nothing at all (never from an empty path bar). */
    fun pickerGone(pickerItems: Int): Boolean = pickerItems == 0

    /** 72s (Thor 72r 2): the games root is one of RetroHrai's detected rows ("/storage/emulated/0/ROMs"), ignoring case. */
    fun retrohraiRootDetected(rows: List<String>, root: String): Boolean = rows.any { it.trim().trimEnd('/').equals(root.trimEnd('/'), true) }

    /**
     * 72s (RP6 72r 1): a screen text that can show a job moving: it holds a digit, and isn't a clock ("8:37 AM", "20:15") or a
     * button label ("R1", "L2", "A"). Percentages stay: a download's "45%" is real progress (the battery is Android's, not the app's).
     */
    fun progressWorthy(text: String): Boolean {
        val t = text.trim()
        if (t.length !in 1..80 || t.none { it.isDigit() }) return false
        if (Regex("^\\d{1,2}:\\d{2}( ?[AaPp][Mm])?$").matches(t)) return false
        return !Regex("^[LR][1-3]$|^[ABXY]$").matches(t)
    }

    /** 72s (RP6 72r 1): a WaitFor may be kept alive by moving progress unless it is an optional page wait of a minute or less
     * (Obtainium's optional 90 s import wait keeps its old behaviour). */
    fun waitMayBeLong(optional: Boolean, timeoutMs: Long): Boolean = !optional || timeoutMs > 60_000L

    /** 72s (RP6 72r 2): what is typed in the picker's Search for [file]: its name, shell-safe (letters, digits, . _ -), else "". */
    fun searchText(file: String): String = file.takeIf { Regex("^[A-Za-z0-9._-]+$").matches(it) }.orEmpty()

    /** 72s (RP6 72r 2): apps whose Android/data is optional (made only by a pick): their own screen is the set-up proof. */
    val STATE_BY_SCREEN = setOf("com.izzy2lost.x1box")

    /** 72s (RP6 72r 4): Artwork Connect for a RetroHrai whose own setup isn't finished (info, never red). */
    const val RETROHRAI_NOT_SET_UP = "RetroHrai's own setup isn't finished yet (it shows its setup steps): finish it, then press Connect again"

    /** 72t (Thor 72s): Console Launcher's Home in either layout (list: Rotate/RP6; icon grid: Thor's second-screen copy). */
    const val CL_HOME = "^Android Games$|App Settings dock action|^App Drawer$|^Icon layout$|^The icon of the Android Games shortcut\\.$"
    /** Its grid layout (no App Settings dock action): Settings is under Profile. */
    const val CL_GRID = "^Icon layout$|^App Drawer$"

    /** 72u: left in a blind app's own data folder (Android/data/<pkg>/files) with its one try; a pm clear removes it. */
    const val BLIND_TRY_MARK = ".rgf-blind-try"

    /** 1.0.0: the folder a blind-setup app makes on its first run (PPSSPP: PSP/SYSTEM); null = no such check for [pkg]. */
    fun blindDataSub(pkg: String): String? = if (pkg == "org.ppsspp.ppsspp") "PSP/SYSTEM" else null

    /**
     * 1.0.0: looks for [sub] at the top of every storage, one folder down (for example Emulation/PSP), and in the app's own
     * data folder. Prints the first one found, then [BLIND_END] so a shell that didn't run is told apart from "none found".
     */
    fun blindDataFindCommand(pkg: String, sub: String): String =
        "for d in /storage/emulated/0 /storage/*-*; do ls -d \"\$d/$sub\" \$d/*/$sub \"\$d/Android/data/$pkg/files/$sub\"; done 2>/dev/null | head -n 1; echo $BLIND_END"

    const val BLIND_END = "RGF-END"

    /** 1.0.0: the first folder [blindDataFindCommand] printed, or null when it printed none. */
    fun blindDataFound(out: String): String? = out.lines().map { it.trim() }.firstOrNull { it.startsWith("/storage/") }

    /** 1.0.0: did the command run to its end? (false = the shell wasn't there; nothing may be pressed) */
    fun blindDataRan(out: String): Boolean = out.lines().any { it.trim() == BLIND_END }

    /** 72u: the one try is void only when its mark is known to be gone ([there] false); unknown (null) = the guard stands. */
    fun blindDataCleared(there: Boolean?): Boolean = there == false

    /** 72u: Android's "RGF Setup isn't responding" box text (any apostrophe). */
    fun ownAnrText(text: String): Boolean = Regex("(?i)^\\s*RGF Setup isn.t responding").containsMatchIn(text.trim())

    fun strayPath(path: String, wanted: List<Regex>): Boolean = path.startsWith("/tree/") && wanted.none { it.containsMatchIn(path) }

    /**
     * test 74o (D1; Flip 2, 2 Dec: Daijishō 1.5.0 ran out of memory after SYNC on a platform listing "/tree/9C33-6BBD:Roms/gba",
     * a card that wasn't in the handheld; Android had put its old library back at install): the [listed] sync paths
     * ("/tree/<storage id>:<path>") Daijishō holds no folder permission for. [grants] are PostChecks.treeGrantsOf strings
     * ("9C33-6BBD:Roms/gba"); a path is open when a grant is that folder or a folder above it.
     */
    fun deadPaths(listed: List<String>, grants: List<String>): List<String> = listed.map { it.trim() }.filter { it.startsWith("/tree/") }.filter { row ->
        val id = row.removePrefix("/tree/").trimEnd('/')
        grants.map { it.trimEnd('/') }.none { g -> g == id || id.startsWith(if (g.endsWith(":")) g else "$g/") }
    }.distinct()

    /** test 74o (D1): the stop reason (SYNC is never pressed with such a path listed). It says what to do, so no "set it by hand". */
    fun daijishoDeadLine(short: String, dead: List<String>): String =
        "$short lists ${if (dead.size == 1) "a folder" else "folders"} Daijishō can't open (${dead.take(2).joinToString(", ")}${if (dead.size > 2) " and ${dead.size - 2} more" else ""}): " +
            "its library is from another card or an older install, and pressing Sync would close Daijishō. " +
            "Clear Daijishō's data in Android Settings > Apps > Daijishō > Storage, then run Set Up again"

    /** Test 74v: shell command clearing REVIEW_REQUIRED on every permission of the (quoted) package [qPkg] that has it. */
    fun clearReviewCommand(qPkg: String): String =
        "for p in \$(dumpsys package $qPkg | grep REVIEW_REQUIRED | grep -oE '[a-z.]+permission\\.[A-Z_]+' | sort -u); " +
            "do pm clear-permission-flags $qPkg \$p review-required; done; true"

    /** Test 74r (D2a): the line when Daijishō's restored data was cleared and its setup starts again. */
    fun daijishoClearedLine(dead: List<String>): String =
        "Daijishō: its library came back from an older install and lists folders it can't open (${dead.take(2).joinToString(", ")}" +
            "${if (dead.size > 2) " and ${dead.size - 2} more" else ""}), so its app data was cleared (Daijishō keeps no game saves) and it is set up again from the start"

    /** test 74o: a stop reason that already tells the user what to do. */
    fun saysWhatToDo(reason: String): Boolean = reason.contains("then run Set Up again")

    /** 72r (RP6-72q 1): the path bar is exactly <storage> > [path] (the picker opened inside the wanted folder). */
    fun alreadyIn(bar: List<String>, path: List<String>): Boolean = path.isNotEmpty() && bar.size == path.size + 1 && pathBarIs(bar, path)

    /** 72r (RP6-72q 6): the emulators that need the most memory; background apps are closed before each. */
    val HEAVY_APPS = setOf("com.github.stenzek.duckstation", "xyz.aethersx2.android", "xyz.aethersx2.cturnip", "xyz.aethersx2.tturnip", "com.armsx2", "com.armsx3", "com.nanodata.armsx",
        PackExtras.DOLPHIN_CS, PackExtras.DOLPHIN_MMJR2, PackExtras.ARMSX2_NIGHTLY, PackExtras.EDEN_NIGHTLY,
        "org.dolphinemu.dolphinemu", "org.dolphinemu.handheld", "aenu.aps3e", "net.rpcsx", "dev.eden.eden_emulator", "dev.igawa6.edenduo", "dev.lemon.lemon_emulator", "info.cemu.cemu", DualScreenApps.WATERMELONU, "org.vita3k.emulator")

    /** The apps to close before a heavy one: opened this run, not it, never a parked or compiling one. */
    fun toFreeBefore(opened: Collection<String>, next: String, keep: Set<String>): List<String> = opened.filter { it != next && it !in keep }.distinct()

    /** 72s (PROBLEM_LOG.md "Odin 3 Xendroid-only test"): Xendroid closed itself after scanning its games folder. */
    const val XENDROID_CRASH_LINE = "Xendroid closed itself after it scanned your xbox360 folder: a game file there may be one it can't read " +
        "(on the Odin 3 one ISO did this). Move the games out and put them back one at a time to find it, then open Xendroid again"

    /** 72s (S3): how the games folder was found, for the S2 box: "", "your choice", or "found inside <path>, not at the top". */
    fun foundHow(path: String, storageRoot: String, confirmed: String?): String {
        val p = path.trimEnd('/'); val rel = p.removePrefix(storageRoot.trimEnd('/')).trim('/')
        if (confirmed != null && confirmed.trimEnd('/') == p) return "your choice"
        val parts = rel.split('/').filter { it.isNotEmpty() }
        val plain = parts.size == 1 && RomFolders.isRomsName(parts[0]) || parts.size == 2 && parts.all { RomFolders.isRomsName(it) }
        return if (plain || parts.isEmpty()) "" else "found inside $rel, not at the top of the storage"
    }

    /**
     * 72s (S4, Odin 3: a Xendroid-only run made 20 empty system folders): the system folders a run makes. A run of only the
     * picked apps ([systems] = those apps' systems) makes only theirs; a whole run ([systems] null) makes all, as before.
     */
    fun foldersToMake(all: List<String>, systems: Set<String>?): List<String> =
        if (systems == null) all else all.filter { f -> systems.any { RomFolders.matches(f, it) } }

    // ---- P10 Redream: redream.cfg before its first start ----

    /** RGF's redream.cfg (maps/io.recompiled.redream/cfg-samples/rgf-minimal-redream.cfg), in the app's assets. */
    const val REDREAM_TEMPLATE = "redream/rgf-minimal-redream.cfg"

    /** Read back: port0 is the handheld's controller (touch pad off) and the file is a full Redream config (gamedir key there). */
    fun redreamCfgOk(text: String): Boolean {
        val lines = text.lines().map { it.trim() }
        return lines.any { it.startsWith("port0=") && it.contains("type:controller") } && lines.any { it.startsWith("gamedir=") }
    }

    // ---- P3 picker: which side-menu names stand for internal storage ----

    /**
     * The names internal storage goes by in the picker's side menu: the handheld's own names ([labels], e.g. "Retroid Pocket 6"),
     * else the usual words, plus [defaults] ("Internal shared storage", "Internal storage", "Disk"). With a real card in
     * ([cardInside] false), a name equal to the card's own label is dropped (RP6: the card IS "disk"; PROBLEM_LOG.md P3).
     */
    fun internalRootNames(labels: List<String>, defaults: List<String>, cardLabel: String, cardInside: Boolean, removable: List<String> = emptyList()): List<String> =
        notRemovable((labels.ifEmpty { listOf("Internal storage", "Internal shared storage") } + defaults).distinct()
            .filter { it.isNotBlank() && (cardInside || cardLabel.isBlank() || !it.trim().equals(cardLabel.trim(), true)) }, removable)

    /**
     * 72p (Flip 2 72o: no card chosen, so no card label, and the card "disk" was taken for internal storage by the name "Disk"):
     * a mounted removable volume's picker name is never a name for internal storage, whichever storage the games are on.
     */
    fun notRemovable(names: List<String>, removable: List<String>): List<String> =
        names.filter { n -> removable.none { r -> r.isNotBlank() && r.trim().equals(n.trim(), true) } }

    /**
     * 72v (REVIEW_FABLE_29NOV_FLIP2 Fix A; Flip 2: games internal, BIOS on the card "disk"): the picker's storage names come
     * from the TARGET folder's storage [root], not from the games storage [cardRoot].
     * - [root] internal -> [internalRootNames] (as before)
     * - [root] on a card that is not the games storage -> that volume's own picker name ([volumeLabels]; else the only
     *   removable label when the games are internal); [cardLabel] kept when it agrees
     * - no [root] and the games storage internal (RG557, Classic) -> [notRemovable] list (as before)
     * - else (games on the card: RP6, Thor) -> [cardLabel] (as before)
     */
    fun pickerRootNames(root: String?, cardRoot: String, labels: List<String>, defaults: List<String>, cardLabel: String,
                        removable: List<String>, volumeLabels: Map<String, String>): List<String> {
        val inside = root != null && RomFolders.isInternal(root)
        val cardInside = RomFolders.isInternal(cardRoot)
        if (inside) return internalRootNames(labels, defaults, cardLabel, cardInside, removable)
        val r = root?.trimEnd('/')
        if (r != null && r.startsWith("/storage/") && (cardInside || r != cardRoot.trimEnd('/'))) {
            val name = volumeLabels.entries.firstOrNull { it.key.trimEnd('/') == r }?.value?.takeIf { it.isNotBlank() }
                ?: (if (cardInside) removable.filter { it.isNotBlank() }.singleOrNull() else cardLabel) ?: ""
            return if (cardLabel.isNotBlank() && name.trim().equals(cardLabel.trim(), true)) listOf(cardLabel) else listOf(name)
        }
        if (root == null && cardInside) return notRemovable(listOf(cardLabel) + labels + defaults, removable).filter { it.isNotBlank() }.distinct()
        return listOf(cardLabel)
    }

    /** 72v (Fix A): the picker is after internal storage: the target is internal, or no target is given and the games are internal. */
    fun pickerWantsInternal(root: String?, cardRoot: String): Boolean =
        (root != null && RomFolders.isInternal(root)) || (root == null && RomFolders.isInternal(cardRoot))

    // ---- P9 Play! ----

    /** A Play! library line for a game in [folder] (its raw SAF id: "3837-6662%3AROMs%2FPs2%2FBatman%20-%20...iso"). */
    fun playListedRegex(folder: String): String = "(?i)%3A.*%2F" + Regex.escape(folder) + "%2F.+"

    /**
     * Redream's own log (files/redream.log; RP6 72c): the line "LIB add directory content://...<folder>" after the picker, and
     * the index of the last one for [folder] (case ignored, the folder's name URL-encoded or not), or -1.
     */
    fun redreamAddedAt(log: String, folder: String): Int {
        val lines = log.lines()
        val f = folder.lowercase()
        return lines.indexOfLast { l -> val s = l.lowercase(); s.contains("add directory content://") && (s.trimEnd(';', ' ').endsWith(f) || s.contains("%2f$f") || s.contains("/$f")) }
    }

    /** Redream saved redream.cfg AFTER adding the folder (its clean exit writes "write .../redream.cfg"): gamedir is on disk. */
    fun redreamSavedAfterAdd(log: String, folder: String): Boolean {
        val at = redreamAddedAt(log, folder)
        if (at < 0) return false
        return log.lines().drop(at + 1).any { it.contains("write ") && it.contains("redream.cfg") }
    }

    /** ARMSX3's in-app browser path line: "/storage" itself (where ".." from a card lands), "/storage/...", "/sdcard..." (P5). */
    // 75t (AYANEO Pocket Air Mini, ARMSX3 1.7.6): folder names with spaces ("/storage/F929-FA97/Emulator APKs") are paths too.
    fun armsxBrowserPath(text: String): Boolean = Regex("^/(storage|sdcard)(/.*)?$").matches(text.trim())

    /** The by-hand Lite-mode line is shown unless the pad route set Redream up, or Redream already had its games folder. */
    fun redreamNeedsByHandLine(status: String?, note: String?): Boolean =
        !(status == "DONE" || status == "CHECKED" || note.orEmpty().contains("already has a games folder"))

    /** redream.cfg's games folder (gamedir=content://..., RP6: ".../tree/9C33-6BBD%3ARoms%2Fdreamcast;"), or null when empty. */
    fun redreamGamedir(text: String): String? = text.lines().map { it.trim() }.firstOrNull { it.startsWith("gamedir=") }
        ?.substringAfter('=')?.trim()?.takeIf { it.startsWith("content://") }

    /** The focused button's blue fill (RP6: about #4555A0); an unfocused button is near black. */
    fun blueFill(rgb: Int): Boolean {
        val r = (rgb shr 16) and 0xff; val b = rgb and 0xff
        return b >= 110 && b - r >= 40
    }

    /**
     * Layout-free check (other screen shapes, e.g. the Classic's 1080x1240, where the button may not sit at a fixed point):
     * a horizontal band of the blue fill at least [minShare] of the screen wide somewhere in the lower 55 % = the focus is on
     * UPGRADE TO PREMIUM (the only blue button; the logo's blue swirl is far narrower). Sampled every 4 rows and 6 columns.
     */
    fun redreamBlueBand(width: Int, height: Int, minShare: Double = 0.25, pixel: (Int, Int) -> Int): Boolean {
        if (width <= 0 || height <= 0) return false
        for (y in (height * 0.45).toInt() until height step 4) {
            var run = 0; var best = 0
            for (x in 0 until width step 6) {
                if (blueFill(pixel(x, y))) { run += 6; if (run > best) best = run } else run = 0
            }
            if (best >= width * minShare) return true
        }
        return false
    }

    // ---- PPSSPP Gold: INSTALL_FAILED_OLDER_SDK on an own-APK install ----

    /** The SDK an install failure says it needs ("Requires newer sdk version #32"), or null. */
    fun olderSdk(err: String?): Int? = err?.let { Regex("Requires newer sdk version #(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    // ---- GitHub's hourly limit: never red ----

    fun rateLimited(message: String?): Boolean = message != null && Regex("(?i)hourly limit|rate limit|HTTP 429").containsMatchIn(message)

    fun rateLimitTodo(name: String): String =
        "GitHub's hourly download limit was reached (it is shared by every device on your Wi-Fi), so $name wasn't installed. Run Set Up again in an hour: it installs it then"

    // ---- Live log across a relaunch ----

    /** The live log is appended to (never started again) when the last run was cut off or this is its Continue. */
    fun appendLiveLog(fileExists: Boolean, lastRunCut: Boolean, continuing: Boolean): Boolean = fileExists && (lastRunCut || continuing)

    fun continuedMarker(version: String, stamp: String): String = "=== continued: RGF Setup $version opened again, $stamp ==="

    /**
     * Continue reuses the run's first answers (RetroAchievements, your own apps, Cannoli, own APKs, terms) and asks nothing:
     * when they were kept, or when the last run was cut off (RP6 72c: force-stop + Continue asked the RetroAchievements
     * question again). A run that finished asks again next time.
     */
    fun continueReusesAnswers(answersKept: Boolean, lastRunCut: Boolean): Boolean = answersKept || lastRunCut

    // ---- Wireless debugging drop: the app it cut is tried once more ----

    /** [err] came from the connection going away (not from the app's own pages). */
    fun cutByDrop(err: String?): Boolean = err != null &&
        Regex("(?i)Wireless debugging disconnected|helper (ended|stopped|is off)|connection").containsMatchIn(err)

    // ---- P1 Cannoli: keys that must be seen to arrive ----

    /**
     * Why a sendevent run failed, or null when it went through: a non-zero exit, or "Permission denied" / "Operation not
     * permitted" / "could not open" anywhere in its output (Rotate: SELinux "avc: denied { write } ... input_device").
     */
    fun sendeventProblem(code: Int, out: String, err: String): String? {
        val said = (err + "\n" + out).lines().map { it.trim() }.firstOrNull {
            Regex("(?i)permission denied|operation not permitted|could not open|no such file|not found").containsMatchIn(it) }
        return when {
            said != null -> said
            code != 0 -> "exit code $code" + err.trim().takeIf { it.isNotEmpty() }?.let { ": $it" }.orEmpty()
            else -> null
        }
    }

    /** A key reached the app: its page texts changed (blank texts ignored). An unreadable page (empty) never counts as moved. */
    fun pageMoved(before: List<String>, after: List<String>): Boolean {
        val a = before.map { it.trim() }.filter { it.isNotEmpty() }
        val b = after.map { it.trim() }.filter { it.isNotEmpty() }
        return b.isNotEmpty() && a != b
    }

    // ---- Touch overlay off: Eden config.ini ----

    /**
     * Eden config.ini `[Overlay]`: `show_input_overlay\default=false` and `show_input_overlay=false` (both as Eden writes a changed
     * value; maps/dev.eden.eden_emulator/overlay-duo/config.ini lines 1204-1205 have both true, overlay-flip2b both false).
     * Only lines inside [Overlay] change; the section is added when missing. Everything else is kept byte for byte.
     */
    fun edenOverlayOff(text: String): String {
        val nl = if (text.contains("\r\n")) "\r\n" else "\n"
        val lines = text.split(nl).toMutableList()
        var start = lines.indexOfFirst { it.trim() == "[Overlay]" }
        if (start < 0) {
            val endsBlank = lines.isNotEmpty() && lines.last().isEmpty()
            if (endsBlank) lines.removeAt(lines.size - 1)
            lines += "[Overlay]"; start = lines.size - 1
            if (endsBlank) lines += ""
        }
        var end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        fun set(key: String, value: String) {
            val at = (start + 1 until end).firstOrNull { lines[it].startsWith("$key=") }
            if (at != null) lines[at] = "$key=$value" else { lines.add(start + 1, "$key=$value"); end++ }
        }
        set("show_input_overlay", "false")
        set("show_input_overlay\\default", "false")
        return lines.joinToString(nl)
    }

    /** Read back: [Overlay] show_input_overlay=false (and its \default partner not saying true). */
    fun edenOverlayIsOff(text: String): Boolean {
        val lines = text.lines().map { it.trim() }
        val start = lines.indexOf("[Overlay]")
        if (start < 0) return false
        val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        val sec = lines.subList(start + 1, end)
        return "show_input_overlay=false" in sec && "show_input_overlay\\default=true" !in sec
    }

    // ---- Touch overlay off: ES-DE es_settings.xml ----

    private val ESDE_OVERLAY = Regex("<bool name=\"InputTouchOverlay\" value=\"[^\"]*\"\\s*/>")

    /** es_settings.xml with `<bool name="InputTouchOverlay" value="false" />` (replaced where it is, else added). */
    fun esdeOverlayOff(xml: String): String {
        val line = "<bool name=\"InputTouchOverlay\" value=\"false\" />"
        return when {
            ESDE_OVERLAY.containsMatchIn(xml) -> xml.replace(ESDE_OVERLAY, Regex.escapeReplacement(line))
            xml.contains("</config>") -> xml.replace("</config>", "    $line\n</config>")
            else -> xml.trimEnd() + "\n" + line + "\n"
        }
    }

    fun esdeOverlayIsOff(xml: String): Boolean = Regex("<bool name=\"InputTouchOverlay\" value=\"false\"\\s*/>").containsMatchIn(xml)

    // --- test 72w ---

    /**
     * 72w (Thor gate 72v): Daijishō's box after a saved path is clicked off: "Do you want to keep records?" with REMOVE and
     * KEEP RECORDS (android:id/button1). KEEP RECORDS keeps the user's game records ("will relink if items available again").
     */
    const val DJ_KEEP_RECORDS_TITLE = "(?i)^Do you want to keep records\\?$"
    const val DJ_KEEP_RECORDS_BUTTON = "(?i)^KEEP RECORDS$"

    /** 72w: the texts on screen are Daijishō's keep-records box (its title and its KEEP RECORDS button). */
    fun daijishoKeepRecordsBox(texts: List<String>): Boolean {
        val t = texts.map { it.trim() }
        return t.any { Regex(DJ_KEEP_RECORDS_TITLE).matches(it) } && t.any { Regex(DJ_KEEP_RECORDS_BUTTON).matches(it) }
    }

    /**
     * 72w (Flip 2 gate 72v): Cocoon's ES-DE Integration box already shows [folder] as its ES-DE folder: "Folder selected:
     * <folder>", or the value right under the last "ES-DE folder" row title (crawl-3.11-rotate-f2 44: "ES-DE Folder",
     * "ES-DE Folder", "ES-DE"). Case is ignored; a blank folder never counts.
     */
    fun cocoonShowsFolder(texts: List<String>, folder: String): Boolean {
        val f = folder.trim()
        if (f.isEmpty()) return false
        val t = texts.map { it.trim() }.filter { it.isNotEmpty() }
        if (t.any { it.equals("Folder selected: $f", true) }) return true
        val row = t.indexOfLast { it.equals("ES-DE folder", true) }
        return row >= 0 && row + 1 < t.size && t[row + 1].equals(f, true)
    }

    /** 72w: an error, failure or no-access line on Cocoon's screen (then "already linked" is never taken as connected). */
    fun cocoonErrorShown(texts: List<String>): Boolean =
        texts.any { Regex("(?i)\\b(error|failed|fails|couldn'?t|could not|unable|denied|no access|not found)\\b").containsMatchIn(it) }

    /**
     * 72w: Cocoon was already linked to the same folder before Save & resync ([linkedBefore]), so a resync can have nothing
     * new to apply: no "Synced!", no scrape batch. After 60 s of that from the first press (past the second press at 25 s)
     * with no error on screen, it counts as connected. Never for a first link (linkedBefore false).
     */
    fun cocoonAlreadyLinkedOk(linkedBefore: Boolean, batches: Int, sincePressMs: Long, errorShown: Boolean): Boolean =
        linkedBefore && batches == 0 && !errorShown && sincePressMs >= 60_000L

    /**
     * 76y13 (Odin 3 Portal, Yaba Sanshiro Z Pro 3.1.3-PRO: its landscape game list has no "Games: N", only titles such as
     * "ALIEN TRILOGY" for "Alien Trilogy (USA).cue"): what YabaSanshiro's list shows of the saturn games, or null. "Games: N"
     * with N > 0, else the first screen text (4+ letters/digits) that is a game file's name without extension and brackets.
     */
    fun yabaGameSeen(screen: List<String>, files: List<String>): String? {
        screen.firstOrNull { Regex("^Games: *[1-9]").containsMatchIn(it) }?.let { return it }
        fun key(t: String) = t.lowercase().replace(Regex("\\.[a-z0-9]{1,4}$"), "").replace(Regex("[(\\[].*?[)\\]]"), "").filter { it.isLetterOrDigit() }
        val names = files.filter { !it.startsWith(".") }.map(::key).filter { it.length >= 4 }.toSet()
        return screen.firstOrNull { val k = key(it); k.length >= 4 && k in names }?.let { "\"$it\"" }
    }
}
