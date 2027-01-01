package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.view.InputDevice
import androidx.core.net.toUri
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Looks at what a run left behind: saved folder permissions, settings files, crash records. Only reads.
 * NOT_SET is given only where the sign is known to be there after a good set up; anything doubtful is UNKNOWN.
 */
object PostChecks {

    enum class Verdict { OK, NOT_SET, UNKNOWN }

    data class Check(val verdict: Verdict, val detail: String)

    /** A folder an app may use for good: the volume ("9C33-6BBD" or "primary") and the path inside it. */
    private data class Grant(val volume: String, val path: String) {
        override fun toString() = "$volume:$path"
    }

    private fun ok(detail: String) = Check(Verdict.OK, detail)
    private fun notSet(detail: String) = Check(Verdict.NOT_SET, detail)
    private fun unknown(detail: String) = Check(Verdict.UNKNOWN, detail)

    // ---------------- Folder permissions ----------------

    private const val CACHE_MS = 4_000L
    private var cachedAt = 0L
    private var cached: Map<String, List<Grant>>? = null

    /** Makes the next check read the folder permissions again (they are otherwise reused for a few seconds). */
    @Synchronized
    fun invalidate() { cached = null }

    /** Package -> its saved folders, or null if the list couldn't be read. */
    @Synchronized
    private fun allGrants(): Map<String, List<Grant>>? {
        val old = cached
        if (old != null && SystemClock.elapsedRealtime() - cachedAt < CACHE_MS) return old
        val text = try {
            // Android 13 ignores a package name here and lists every app.
            ShizukuShell.run("dumpsys activity permissions").takeIf { it.ok }?.text
        } catch (_: Exception) { null }
        if (text == null || listOf("UriPermission{", "URI PERMISSIONS", "(nothing)").none { it in text }) return null
        val fresh = parseGrants(text)
        cached = fresh
        cachedAt = SystemClock.elapsedRealtime()
        return fresh
    }

    private val TARGET = Regex("\\btargetPkg=(\\S+)")
    private val PERSISTED = Regex("\\bpersisted=0x([0-9a-fA-F]+)")
    private val CONTENT = Regex("content://\\S+")

    private fun parseGrants(text: String): Map<String, List<Grant>> {
        val out = mutableMapOf<String, MutableList<Grant>>()
        for (block in text.split("UriPermission{").drop(1)) {
            val pkg = TARGET.find(block)?.groupValues?.get(1) ?: continue
            val kept = PERSISTED.find(block)?.groupValues?.get(1)?.any { it != '0' } == true
            if (!kept) continue
            val uri = CONTENT.find(block.lineSequence().first())?.value?.trimEnd('}') ?: continue
            val grant = treeOf(uri) ?: continue
            val list = out.getOrPut(pkg) { mutableListOf() }
            if (grant !in list) list += grant
        }
        return out
    }

    /** "content://com.android.externalstorage.documents/tree/9C33-6BBD%3ARoms%2FPsx" -> 9C33-6BBD, Roms/Psx. */
    private fun treeOf(text: String): Grant? {
        val uri = text.toUri()
        if (uri.authority?.substringAfter('@') != "com.android.externalstorage.documents") return null
        val parts = uri.pathSegments
        if (parts.size < 2 || parts[0] != "tree" || ':' !in parts[1]) return null
        return Grant(parts[1].substringBefore(':'), parts[1].substringAfter(':').trim('/'))
    }

    /** The folders [pkg] holds saved access to, as "volume:path" (empty if none, or if they can't be read). */
    fun uriGrants(pkg: String): List<String> = allGrants()?.get(pkg).orEmpty().map { it.toString() }

    /** [folder] as a [Grant] would name it: /storage/(volume)/... or /storage/emulated/(user)/... */
    private fun place(folder: File): Grant {
        val p = folder.absolutePath.trim('/').split('/')
        return if (p.size >= 3 && p[1] == "emulated") Grant("primary", p.drop(3).joinToString("/"))
        else Grant(p.getOrElse(1) { "" }, p.drop(2).joinToString("/"))
    }

    /** True if this grant is [folder] or a folder above it. */
    private fun Grant.covers(folder: Grant): Boolean =
        volume.equals(folder.volume, true) && (path.isEmpty() || path.equals(folder.path, true) || folder.path.startsWith("$path/", true))

    /**
     * Whether [pkg] holds [system]'s games folder. [seen]: this app is known to keep its folder this way (seen on
     * a handheld after a good set up), so having none means it isn't set.
     */
    private fun games(pkg: String, cardRoot: File, system: String, seen: Boolean): Check {
        val folder = RomFolders.find(cardRoot.absolutePath, system)
            ?: return unknown("the card has no $system games folder")
        val all = allGrants() ?: return unknown("couldn't read the folder permissions")
        val mine = all[pkg].orEmpty()
        val want = place(folder)
        // Fix 12: the folder RGF Setup chose first; a same-named folder elsewhere (another storage) only as "it uses <that>".
        val hit = mine.firstOrNull { it.covers(want) }
        val same = if (hit != null) emptyList() else mine.filter { RomFolders.matches(it.path.substringAfterLast('/'), system) }
        val elsewhere = same.firstOrNull { OldCard.inserted(it.volume) } ?: same.firstOrNull()
        // 26 Dec (RG 55G1, ARMSX2 after a card change): a folder on a card that isn't inserted gives the app no games at all.
        if (elsewhere != null && !OldCard.inserted(elsewhere.volume)) return "it uses $elsewhere, ${OldCard.WORDS}; this card's is ${want.path}".let {
            if (seen || pkg in OldCard.READDS) notSet(it) else unknown(it) }
        if (elsewhere != null) return unknown("it uses $elsewhere, not ${want.path} on the storage chosen for it")
        // An empty games folder that is set counts as done (owner item 7c): add games there later.
        if (hit != null) return if (GamesFolder.state(exists = true, reachable = true, set = true, games = RomFolders.gameCount(folder)) == GamesFolder.State.EMPTY)
            ok(GamesFolder.emptyLine(GamesFolder.label(system, folder.name), folder.absolutePath)) else ok("games folder: $hit")
        val others = mine.filter { !BiosFolders.isBiosName(it.path.substringAfterLast('/')) }
        return when {
            others.isNotEmpty() -> unknown("it uses other folders (${others.joinToString()})")
            seen -> notSet("no access to the games folder ${want.path}")
            else -> unknown("no saved access to ${want.path} (this app may keep its folder another way)")
        }
    }

    /** 360 Bones keeps its games folder as a path (all-files access): [seen] is what its own Settings page showed. */
    internal fun bones(cardRoot: File, seen: String?): Check {
        val want = RomFolders.find(cardRoot.absolutePath, "xbox360") ?: return unknown("the card has no xbox360 games folder")
        return when {
            seen == null -> unknown("its games folder wasn't seen (it keeps it inside the app)")
            seen.trimEnd('/').equals(want.absolutePath.trimEnd('/'), ignoreCase = true) -> if (RomFolders.gameCount(want) == 0) ok(GamesFolder.emptyLine(GamesFolder.label("xbox360", want.name), want.absolutePath)) else ok("games folder: $seen")
            else -> unknown("it uses $seen, not ${want.absolutePath}")
        }
    }

    /**
     * Whether [pkg] holds saved access to [system]'s games folder (the same test as the controls check), read fresh.
     * Null when it can't be told (no such folder, permissions unreadable): callers then leave things as they are.
     */
    fun holdsGamesFolder(pkg: String, cardRoot: String, system: String): Boolean? {
        val folder = RomFolders.find(cardRoot, system) ?: return null
        invalidate()
        val all = allGrants() ?: return null
        val mine = all[pkg].orEmpty()
        val want = place(folder)
        // 72q (Thor 72o: Roms/ps2 held, Roms/roms/ps2 wanted, passed by its name alone): a same-named folder counts only in the
        // same parent folder (another name for the system there), never elsewhere on the card.
        return mine.any { it.covers(want) } || mine.any { it.volume.equals(want.volume, true) &&
            it.path.substringBeforeLast('/', "").equals(want.path.substringBeforeLast('/', ""), true) && RomFolders.matches(it.path.substringAfterLast('/'), system) }
    }

    /** 26 Dec: [pkg]'s games folders for these [systems] are all on cards that aren't inserted, and it holds none on this storage. */
    fun oldCardOnly(pkg: String, cardRoot: String, systems: List<String>): Boolean = try {
        systems.none { RomFolders.find(cardRoot, it) != null && holdsGamesFolder(pkg, cardRoot, it) != false } &&
            OldCard.allGone(allGrants()?.get(pkg).orEmpty().filter { g -> systems.any { RomFolders.matches(g.path.substringAfterLast('/'), it) } }.map { it.toString() })
    } catch (_: Exception) { false }

    /** Whether [pkg] may open [folder] by a folder permission; null = couldn't be read. */
    fun mayOpen(pkg: String, folder: File): Boolean? { invalidate(); val all = allGrants() ?: return null; return all[pkg].orEmpty().any { it.covers(place(folder)) } }

    /** 31 Dec: [pkg] holds a games folder that moved with [GamesLift] and nothing yet that covers its new place. */
    fun movedAway(pkg: String, cardRoot: String): Boolean = try {
        GamesLift.moved(File(cardRoot))?.let { m ->
            invalidate()
            val mine = allGrants()?.get(pkg).orEmpty()
            mine.any { g -> val now = OldCard.pathOf(g.toString())?.let { GamesLift.nowAt(it, m) }; now != null && mine.none { it.covers(place(File(now))) } }
        } == true
    } catch (_: Exception) { false }

    /** 72q: the folders [pkg] holds by a tree grant now, as "storage id:path" ("75D7-DC5F:Roms/roms/ps2"), or null when unreadable. */
    fun treeGrantsOf(pkg: String): List<String>? {
        invalidate()
        return allGrants()?.get(pkg).orEmpty().map { it.toString() }
    }

    /** A front end that takes the card's whole ROM folder, or its system folders. */
    private fun romsRootOf(pkg: String, cardRoot: File): Check {
        val roms = RomFolders.romsRoot(cardRoot.absolutePath) ?: return unknown("the card has no Roms folder")
        val all = allGrants() ?: return unknown("couldn't read the folder permissions")
        val want = place(roms)
        // Build 72b item 20 (Rotate 72a: RetroHrai "games folder: ROMs/Art"): a folder inside the games folder counts only when
        // it can hold games; an artwork, media, backup or bios folder never does.
        // 72q (Thor 72o: NeoStation "checked" holding Roms while the games are in Roms/roms): the front end's folder must BE the
        // games root (or a games folder inside it), not a folder above it; a different folder on that storage is said, not passed.
        val mine = all[pkg].orEmpty()
        val hit = mine.firstOrNull { it.volume.equals(want.volume, true) && (it.path.isEmpty() || it.path.equals(want.path, true)) } // the whole storage, or the root itself
            ?: mine.firstOrNull { want.covers(it) && !Build72bRules.notGamesFolder(it.path.substringAfterLast('/')) }
        val other = mine.firstOrNull { it.volume.equals(want.volume, true) }
        return when {
            hit != null -> ok("games folder: $hit")
            other != null -> notSet("it uses $other, not ${want}")
            else -> unknown("no saved access to ${want.path} (this app may keep its folder another way)")
        }
    }

    private fun holds(pkg: String, folder: File): Boolean {
        val want = place(folder)
        return allGrants()?.get(pkg).orEmpty().any { it.covers(want) }
    }

    // ---------------- Files ----------------

    private const val NOT_THERE = "gc-not-there"

    /** The text of [file], or null if it isn't there. Throws if that can't be told (no shell). */
    private fun read(access: StorageAccess, file: File): String? {
        if (!access.needsShizuku(file)) return if (file.isFile) file.readText() else null
        val q = ShizukuShell.q(file.absolutePath)
        val r = ShizukuShell.run("if [ -f $q ]; then cat $q; else echo $NOT_THERE; fi")
        if (!r.ok) throw IOException("couldn't read ${file.name}")
        return r.text.takeIf { it.trim() != NOT_THERE }
    }

    private fun hasFiles(access: StorageAccess, dir: File): Boolean {
        if (!access.needsShizuku(dir)) return dir.list()?.isNotEmpty() == true
        val q = ShizukuShell.q(dir.absolutePath)
        val r = ShizukuShell.run("if [ -d $q ]; then ls -A $q; else echo $NOT_THERE; fi")
        if (!r.ok) throw IOException("couldn't look in ${dir.name}")
        return r.text.isNotBlank() && r.text.trim() != NOT_THERE
    }

    /** The app has all-files access (appops MANAGE_EXTERNAL_STORAGE allow). */
    private fun allFilesAllowed(pkg: String): Boolean = try { String(ShizukuShell.run("appops get " + ShizukuShell.q(pkg) + " MANAGE_EXTERNAL_STORAGE").out).contains("allow") } catch (_: Exception) { false }

    private fun hasPad(): Boolean = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }
        .any { !it.isVirtual && (it.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD }

    // ---------------- Per app ----------------

    /**
     * What can be seen of [pkg]'s set up (games folder, data folder, controls file). Never throws.
     * [asked]: how many platforms Daijisho was given (0 = not known).
     * [context] and [retroArchTree] (the saved RetroArch folder): needed to look at RetroArch's cores.
     */
    fun check(
        pkg: String,
        cardRoot: File,
        access: StorageAccess,
        asked: Int = 0,
        context: Context? = null,
        retroArchTree: Uri? = null
    ): Check = try {
        when (pkg) {
            "com.github.stenzek.duckstation" -> games(pkg, cardRoot, "psx", seen = true)
            "xyz.aethersx2.android", "xyz.aethersx2.cturnip", "xyz.aethersx2.tturnip", "com.virtualapplications.play" -> games(pkg, cardRoot, "ps2", seen = true)
            "com.rfandango.haku_x" -> games(pkg, cardRoot, "xbox", seen = true)
            "com.izzy2lost.x1box" -> x1box(pkg, cardRoot, access)
            TapScripts.BONES -> bones(cardRoot, TapScripts.bonesFolder)
            "emu.x360mobile.com" -> games(pkg, cardRoot, "xbox360", seen = false)
            "aenu.aps3e" -> aps3e(pkg, cardRoot)
            "dev.eden.eden_emulator", "dev.igawa6.edenduo", "dev.lemon.lemon_emulator", PackExtras.EDEN_NIGHTLY -> eden(pkg, cardRoot)
            "me.magnum.melonds", "me.magnum.melonds.nightly" -> melon(pkg, cardRoot, seen = true)
            "me.magnum.melondualds" -> melon(pkg, cardRoot, seen = false)
            "com.neogamelab.neostation", "com.retrohrai.launcher", "fyi.slot.konkr", "com.zneko.launcher", PantasRules.PACKAGE -> romsRootOf(pkg, cardRoot)
            "com.pokedaisy.app" -> games(pkg, cardRoot, "gba", seen = true) // 76y23: gb, gbc and gba folders are added; gba is checked
            "com.joeysretro.joey64" -> games(pkg, cardRoot, "n64", seen = true) // 76y23 (Thor): its n64 folder grant
            "dev.nxnative.android.peanuts" -> ok("games folder added (it keeps it with all-files access, not a folder grant; Thor 76y24: its library listed the games)") // 76y24
            // Build 72c CL-72f: with all-files access Console Launcher keeps its games folder as a path (no folder grant to look
            // at): its Library count, read by the script, is the proof; only the picker route has a grant to check.
            "com.k2.consolelauncher" -> if (allFilesAllowed(pkg)) unknown("its games folder is kept as a path (all-files access); its Library count is in the log") else romsRootOf(pkg, cardRoot)
            "rip.moth.cocoonshell" -> cocoon(cardRoot)
            "com.radikal.gamelauncher" -> beacon()
            "com.magneticchen.daijishou" -> daijisho(pkg, cardRoot, asked)
            PackExtras.SEEDLESS -> games(pkg, cardRoot, "nds", seen = true)
            PackExtras.ARMSX2_NIGHTLY -> armsx(pkg, cardRoot, "ARMSX2 Nightly", "PCSX2-Android.ini", "ps2")
            "org.dolphinemu.dolphinemu", PackExtras.DOLPHIN_CS -> dolphin(pkg, cardRoot, access)
            "com.flycast.emulator" -> flycast(pkg, cardRoot, access)
            "org.ppsspp.ppsspp" -> ppsspp(pkg, cardRoot, access)
            "org.azahar_emu.azahar", "io.github.rfandango.azahar", "io.github.lime3ds.android", "io.github.azaharplus.android" -> azahar(pkg, cardRoot) // Azahar RF (1.0.1) uses the same card Azahar folder
            "com.armsx2" -> armsx(pkg, cardRoot, "ARMSX2", "PCSX2-Android.ini", "ps2")
            "com.nanodata.armsx" -> armsx(pkg, cardRoot, "ARMSX1", "armsx2-settings.json", "psx")
            "com.armsx3" -> armsx3(cardRoot, access)
            "org.vita3k.emulator" -> vita3k(pkg, cardRoot, access)
            "org.es_de.frontend" -> esde(cardRoot, access)
            "dev.cannoli.scorza" -> cannoli(cardRoot)
            "org.citra.emu" -> citraMmj(access)
            "info.cemu.cemu", DualScreenApps.WATERMELONU -> cemu(pkg, access)
            // 76y: the two-screen apps (DualScreenApps). GBA Duo and Cemu Plus hold their folder by Android's picker grant;
            // GBA DS and Retro DS keep it in their own settings file.
            DualScreenApps.GBA_DUO -> games(pkg, cardRoot, "gba", seen = true)
            DualScreenApps.CEMU_PLUS -> games(pkg, cardRoot, "wiiu", seen = true)
            DualScreenApps.GBA_DS -> DualScreenApps.getKey(read(access, access.resolve(DualScreenApps.GBA_DS_CFG)), "rom_dir")
                ?.let { ok("games folder $it (gba-ds.cfg)") } ?: notSet("no games folder in GBA DS/gba-ds.cfg")
            DualScreenApps.RETRO_DS -> read(access, access.resolve(DualScreenApps.RETRO_DS_CFG)).let { t ->
                val snes = DualScreenApps.getKey(t, "rom_dir"); val psx = DualScreenApps.getKey(t, "rom_dir_psx")
                if (snes == null && psx == null) notSet("no games folder in RetroDS/retrods.cfg") else ok("SNES ${snes ?: "-"}, PS1 ${psx ?: "-"} (retrods.cfg)")
            }
            RetroArchSetup.PACKAGE -> retroArch(cardRoot, access, context, retroArchTree)
            "com.raofflineproxy" -> raOfflineProxy()
            SpeakerEq.PACKAGE -> speakerEq()
            // 1.0.1 (Odin, 1 Dec 22:43): PICO-8 started from the user's zip = its own data/log.txt in Documents/pico8.
            "io.wip.pico8" -> if (java.io.File(RomFolders.INTERNAL, "Documents/pico8/data/log.txt").isFile) ok("PICO-8 started from your zip (its data folder is there)")
                else notSet("PICO-8 hasn't started yet (no Documents/pico8/data)")
            "dev.imranr.obtainium" -> obtainium(access)
            // Build 72c P10: redream.cfg read back (games folder and the controller on port A).
            "io.recompiled.redream" -> read(access, access.resolve("Android/data/io.recompiled.redream/files/redream.cfg")).let { t ->
                when {
                    t == null -> notSet("no redream.cfg")
                    Build72cRules.redreamGamedir(t) == null -> notSet("redream.cfg has no games folder (gamedir is empty)")
                    !Build72cRules.redreamCfgOk(t) -> unknown("games folder set, but port0 isn't the controller")
                    else -> ok("Lite mode, games folder set, controller on port A (redream.cfg read back)")
                }
            }
            "io.github.gopher64.gopher64" -> unknown("can't be checked: its screen and settings are private")
            else -> unknown("can't be checked")
        }
    } catch (e: Exception) {
        unknown("couldn't check (${e.localizedMessage ?: e.javaClass.simpleName})")
    }

    /**
     * Beacon keeps its platforms in its private Room database (app.db: game_platform, game). Readable only with root (GammaOS
     * Magisk, X55 3 Dec: 21 platforms, 7746 games; here the Retroid / AYN root service); elsewhere not checked.
     */
    private fun beacon(): Check {
        val db = "/data/data/com.radikal.gamelauncher/databases/app.db"
        val out = try { ShizukuShell.run("sqlite3 $db \"select (select count(*) from game_platform) || ' ' || (select count(*) from game)\"").text.trim() } catch (_: Exception) { "" }
        val n = out.split(" ").mapNotNull { it.trim().toIntOrNull() }
        return if (n.size == 2 && n[0] > 0) ok("${n[0]} platforms, ${n[1]} games in its library") else unknown("its platforms are kept in its private database")
    }

    /** Cocoon FE writes its last library scan to its data folder (the card's Cocoon folder): "Games found: 4694". */
    private fun cocoon(cardRoot: File): Check {
        val log = File(AppHome.dir(cardRoot, "Cocoon"), "scan_debug.log")
        if (!log.isFile) return unknown("its scan log isn't in the card's Cocoon folder")
        val n = Regex("Games found: (\\d+)").findAll(try { log.readText() } catch (_: Exception) { "" }).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
        return when {
            n == null -> unknown("it hasn't finished a scan yet")
            n > 0 -> ok("$n games in its library")
            // No games on the card at all: set up, nothing to find yet (owner item 7c).
            RomFolders.romsRoot(cardRoot.absolutePath)?.listFiles().orEmpty().none { RomFolders.gameCount(it) > 0 } ->
                ok(GamesFolder.emptyLine("your", RomFolders.romsRoot(cardRoot.absolutePath)?.absolutePath.orEmpty()) + ", then rescan in Cocoon")
            else -> notSet("its library is empty")
        }
    }

    /**
     * Build 72c item 1: Obtainium keeps one JSON per app in files/app_data (maps/dev.imranr.obtainium/OBTAINIUM_CRAWL_1.7.5.md:
     * 71 files after the import). More than Obtainium itself = the import worked; unreadable = not checked (never "done").
     */
    private fun obtainium(access: StorageAccess): Check {
        val dir = access.resolve("Android/data/dev.imranr.obtainium/files/app_data")
        val names: List<String>? = try {
            if (!access.needsShizuku(dir)) dir.list()?.toList()
            else {
                val q = ShizukuShell.q(dir.absolutePath)
                val r = ShizukuShell.run("if [ -d $q ]; then ls -A $q; else echo $NOT_THERE; fi")
                if (!r.ok) null else if (r.text.trim() == NOT_THERE) emptyList() else r.text.lines().filter { it.isNotBlank() }
            }
        } catch (_: Exception) { null }
        val n = Build72cRules.obtainiumAppCount(names) ?: return unknown("not checked: Obtainium's app list can't be read on this handheld")
        return if (n > 1) ok("$n apps in its list (read back)") else notSet("its list holds only Obtainium itself: the import didn't add the apps")
    }

    /**
     * test 74q: the speaker EQ, from what the shell can read: Jdsp4rp5's sound files mounted, JamesDSP's library loaded by
     * Android's sound service, and its effect enabled in a sound chain. JamesDSP's own values are private (read on its page by
     * the script). Not mounted after a reboot = start at boot was off, or the firmware changed.
     */
    private fun speakerEq(): Check {
        val mounts = ShizukuShell.run("mount").text
        val flinger = ShizukuShell.run("dumpsys media.audio_flinger").text
        if (flinger.isBlank()) return unknown("Android's sound service couldn't be read")
        if (!SpeakerEq.mounted(mounts) || !SpeakerEq.libraryLoaded(flinger)) return notSet("JamesDSP's sound files aren't mounted (open Jdsp4rp5 and press Enable JDSP)")
        return when (SpeakerEq.effect(flinger)) {
            SpeakerEq.Effect.PROCESSING -> ok("JamesDSP is processing sound (effect enabled on audio session ${SpeakerEq.effectSession(flinger) ?: "?"}, read back from Android's sound service)")
            SpeakerEq.Effect.OFF -> notSet("JamesDSP's effect is there but switched off (its power button)")
            SpeakerEq.Effect.ABSENT -> notSet("JamesDSP's effect is in no sound chain (open JamesDSP; cog > Audio processing > Legacy mode on)")
        }
    }

    /** RAOfflineProxy's own status (its documented automation API, read only). Starting it is left to the user. */
    private fun raOfflineProxy(): Check {
        val r = ShizukuShell.run("content call --uri content://com.raofflineproxy.config --method status")
        val json = r.text.substringAfter("status=", "").substringBeforeLast("}]").trim()
        if (!r.ok || !json.startsWith("{")) return unknown("installed; its status couldn't be read")
        val s = JSONObject(json)
        val pending = s.optJSONObject("pendingAwards")?.optInt("count") ?: 0
        val state = if (s.optBoolean("running")) "proxy running on ${s.optString("host")}" else "proxy stopped: press Start proxy in it when you want offline achievements"
        return ok(state + if (pending > 0) "; $pending achievements waiting to be sent" else "")
    }

    private fun eden(pkg: String, cardRoot: File): Check {
        val c = games(pkg, cardRoot, "switch", seen = true)
        return if (c.verdict == Verdict.OK) unknown("${c.detail}; whether games start can't be checked") else c
    }

    private fun melon(pkg: String, cardRoot: File, seen: Boolean): Check {
        val games = games(pkg, cardRoot, "nds", seen)
        if (!Build75uRules.melonChecksBios(pkg)) return games // 75u: MelonDS works without BIOS; its games folder is the whole check
        val bios = BiosFolders.dir(cardRoot) ?: return games // build 71 (M1)
        if (games.verdict == Verdict.NOT_SET || allGrants() == null || holds(pkg, bios)) return games
        val detail = "no access to the card's ${bios.name} folder; ${games.detail}"
        return if (seen) notSet(detail) else unknown(detail)
    }

    private fun daijisho(pkg: String, cardRoot: File, asked: Int): Check {
        val roms = RomFolders.romsRoot(cardRoot.absolutePath) ?: return unknown("the card has no Roms folder")
        val all = allGrants() ?: return unknown("couldn't read the folder permissions")
        // Run 69 (fix 12): systems whose games are on internal storage (Portal: c64, ps3, windows) are added from there,
        // so the folders under internal Roms count too.
        val wants = listOfNotNull(roms, if (RomFolders.chosenRoots.isEmpty() || RomFolders.isInternal(cardRoot.absolutePath)) null
            else RomFolders.romsRoot(RomFolders.INTERNAL)).map { place(it) }.distinct()
        val n = all[pkg].orEmpty().count { g -> wants.any { w -> w.covers(g) && g.path.length > w.path.length } }
        return when {
            n == 0 -> unknown("no saved system folders seen")
            asked > n -> notSet("$n of $asked system folders added")
            else -> ok("$n system folder(s) added")
        }
    }

    private fun dolphin(pkg: String, cardRoot: File, access: StorageAccess): Check {
        val dir = access.resolve("Android/data/$pkg/files/Config")
        val ini = read(access, File(dir, "Dolphin.ini"))
        val listed = ini?.let { StandaloneLook.getKey(it, "General", "ISOPath0") }.orEmpty().isNotBlank()
        // 72q (Thor 72o: Dolphin "done" holding the empty top-level Roms/gc and Roms/wii, the games in Roms/roms/gc|wii): a
        // library on this storage must list the very gc/wii folders, compared as whole paths, not by their last name.
        val isoPaths = ini?.lines().orEmpty().filter { Regex("^ISOPath\\d+\\s*=").containsMatchIn(it.trim()) }.map { it.substringAfter('=').trim() }
        val onThis = isoPaths.filter { it.contains(cardRoot.name) || it.contains("primary") || it.startsWith(cardRoot.absolutePath) }
        val gc = RomFolders.find(cardRoot.absolutePath, "gc")
        if (gc != null && onThis.isNotEmpty() && onThis.none { Build72cRules.sameFolder(it, gc.absolutePath) })
            return notSet("its library lists " + onThis.joinToString { Build72cRules.treePath(it) ?: it } + ", not ${gc.absolutePath}")
        val folder = if (listed) ok("games folder set") else games(pkg, cardRoot, "gc", seen = true)
        if (folder.verdict != Verdict.OK) return folder
        val wii = RomFolders.find(cardRoot.absolutePath, "wii")
        if (wii != null && onThis.isNotEmpty() && onThis.none { Build72cRules.sameFolder(it, wii.absolutePath) }) return notSet("the card's ${wii.name} folder isn't in its library")
        val pad = read(access, File(dir, "GCPadNew.ini")).orEmpty().substringAfter("[GCPad1]", "").substringBefore("\n[")
        if (hasPad() && !Regex("(?m)^Buttons/A\\s*=\\s*\\S").containsMatchIn(pad)) return notSet("${folder.detail}, but no GameCube buttons are mapped")
        return ok(folder.detail)
    }

    private fun flycast(pkg: String, cardRoot: File, access: StorageAccess): Check {
        val texts = listOf(access.resolve("Android/data/$pkg/files/emu.cfg"), File(cardRoot, "Flycast/emu.cfg")).mapNotNull { read(access, it) }
        val path = Regex("(?m)^Dreamcast\\.ContentPath[ \\t]*=[ \\t]*\\S")
        return when {
            texts.any { path.containsMatchIn(it) } && texts.all { OldCard.allGone(OldCard.listed(it, "Dreamcast.ContentPath")) || !path.containsMatchIn(it) } ->
                notSet("its games folder is ${OldCard.WORDS}")
            texts.any { path.containsMatchIn(it) } -> ok("games folder set")
            RomFolders.find(cardRoot.absolutePath, "dreamcast") == null -> unknown("the card has no dreamcast games folder")
            texts.isEmpty() -> games(pkg, cardRoot, "dreamcast", seen = false)
            else -> notSet("no games folder in its settings")
        }
    }

    private fun ppsspp(pkg: String, cardRoot: File, access: StorageAccess): Check {
        val text = read(access, File(AppHome.dir(cardRoot, "PSP"), "SYSTEM/ppsspp.ini"))
        return when {
            text == null && allGrants() == null -> unknown("no PSP/SYSTEM/ppsspp.ini on the card, and couldn't read the folder permissions")
            text == null && (access.resolve("PSP/SYSTEM/ppsspp.ini").isFile || uriGrants(pkg).isNotEmpty()) ->
                unknown("its settings aren't in the card's PSP folder")
            text == null -> notSet("no PSP/SYSTEM/ppsspp.ini on the card")
            else -> ok("data folder on the card")
        }
    }

    private fun azahar(pkg: String, cardRoot: File): Check {
        val dir = AppHome.dir(cardRoot, "Azahar")
        val data = File(dir, "config/config.ini").isFile || holds(pkg, dir)
        val games = games(pkg, cardRoot, "n3ds", seen = true)
        return when {
            data && games.verdict == Verdict.UNKNOWN -> unknown("data folder on the card; ${games.detail}")
            data || games.verdict != Verdict.OK -> games
            else -> unknown("${games.detail}; its data folder isn't the card's Azahar folder")
        }
    }

    private fun armsx(pkg: String, cardRoot: File, folder: String, settings: String, system: String): Check {
        val file = File(cardRoot, folder).walkTopDown().maxDepth(2).firstOrNull { it.isFile && it.name.equals(settings, true) }
            // 1.7.x with "SD Card" chosen: its data is in the card's Android/data/<pkg>/files (Duo, 27 Nov).
            ?: if (TapScripts.cardPathThere(cardRoot.absolutePath, "Android/data/$pkg/files/**/$settings")) File(cardRoot, "Android/data/$pkg/files/$settings") else null
        val mine = uriGrants(pkg)
        val games = games(pkg, cardRoot, system, seen = false)
        return when {
            file != null && games.verdict == Verdict.OK -> ok("$folder/$settings on the card; ${games.detail}")
            // The file alone may be from an earlier install of the app.
            file != null -> unknown("$folder/$settings on the card; ${games.detail}")
            // Build 72 (BUILD72_SPEC 4): the data folder is left at "Internal", the default (ARMSX2_CRAWL_2.9.7_rp6.md,
            // ARMSX1_CRAWL_0.3.6_rp6.md), so its settings file in its own folder is the normal case: done when its games are.
            !RomFolders.isInternal(cardRoot.absolutePath) && TapScripts.cardPathThere(RomFolders.INTERNAL, "Android/data/$pkg/files/**/$settings") ->
                if (games.verdict == Verdict.OK) ok("$settings in its own folder (Internal); ${games.detail}")
                else unknown("$settings in its own folder (Internal); ${games.detail}")
            mine.isNotEmpty() -> unknown("no $settings in the card's $folder folder; it uses ${mine.joinToString()}")
            allGrants() == null -> unknown("no $settings in the card's $folder folder, and couldn't read the folder permissions")
            else -> notSet("no $settings in the card's $folder folder, and no folder access")
        }
    }

    /**
     * Run 69 (fix 4): aPS3e's PS3 firmware itself, not only its games folder. True: a dev_flash folder with files is in
     * its Android/data folder (card or internal); false: its folder is there but no such dev_flash; null: can't be told.
     * The exact place inside its folder isn't fixed here (not yet seen on a handheld), so up to 5 levels are looked through.
     */
    fun aps3eFirmware(cardRoot: File): Boolean? = try {
        var anyFolder = false
        var found = false
        for (base in listOf("/storage/emulated/0/Android/data/aenu.aps3e", File(cardRoot, "Android/data/aenu.aps3e").absolutePath)) {
            val q = ShizukuShell.q(base)
            val r = ShizukuShell.run("if [ -d $q ]; then find $q -maxdepth 5 -type d -name dev_flash 2>/dev/null; echo $NOT_THERE-end; else echo $NOT_THERE; fi")
            if (!r.ok) continue
            val t = r.text.trim()
            if (t == NOT_THERE) continue
            anyFolder = true
            for (d in t.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith(NOT_THERE) }) {
                val l = ShizukuShell.run("ls -A ${ShizukuShell.q(d)}")
                if (l.ok && l.text.isNotBlank()) { found = true; break }
            }
            if (found) break
        }
        if (found) true else if (anyFolder) false else null
    } catch (_: Exception) { null }

    /** Fix 4: the answer for aPS3e from the firmware ([fw], see [aps3eFirmware]), whether a PUP is there, and the games folder. */
    fun aps3eVerdict(fw: Boolean?, pupFound: Boolean, games: Check): Check = when {
        fw == true && games.verdict == Verdict.OK -> ok("PS3 firmware installed; ${games.detail}")
        fw == true -> unknown("PS3 firmware installed; ${games.detail}")
        fw == false && pupFound -> notSet("PS3 firmware isn't installed")
        fw == false -> unknown("no PS3UPDAT.PUP found, so no PS3 firmware; ${games.detail}")
        else -> unknown("its PS3 firmware couldn't be checked; ${games.detail}")
    }


    /**
     * X1 Box (build 71, from X1BOX_CRAWL_1.3.3.md): its games folder is an Android folder grant (checked like hakuX); its
     * other settings are private. The MCPX and flash files it copies when they are picked (files/x1box/mcpx.bin, flash.bin)
     * are the only file proof; unreadable = "set, not checked". The hard disk is optional and never checked.
     */
    private fun x1box(pkg: String, cardRoot: File, access: StorageAccess): Check {
        val games = games(pkg, cardRoot, "xbox", seen = true)
        if (games.verdict != Verdict.OK) return games
        val dir = access.resolve("Android/data/$pkg/files/x1box")
        val bios = try {
            val names = if (!access.needsShizuku(dir)) dir.list()?.toList().orEmpty()
                else ShizukuShell.run("ls -A ${ShizukuShell.q(dir.absolutePath)} 2>/dev/null").text.lines().map { it.trim() }
            when {
                "mcpx.bin" in names && "flash.bin" in names -> "MCPX and flash BIOS copied into X1 Box"
                else -> "no BIOS in X1 Box (its hakuX core needs none)"
            }
        } catch (_: Exception) { "BIOS set, not checked" }
        return ok("${games.detail}; $bios")
    }
    private fun aps3e(pkg: String, cardRoot: File): Check {
        val games = games(pkg, cardRoot, "ps3", seen = false)
        val pup = try { "PS3UPDAT.PUP" in FirmwareFinder.scan(cardRoot) } catch (_: Exception) { false }
        return aps3eVerdict(aps3eFirmware(cardRoot), pup, games)
    }

    fun hasArmsx3Firmware(cardRoot: File, access: StorageAccess): Boolean = try {
        hasFiles(access, File(cardRoot, "ARMSX3/config/dev_flash")) || hasFiles(access, File(cardRoot, "Android/data/com.armsx3/files/config/dev_flash")) || hasFiles(access, access.resolve("Android/data/com.armsx3/files/config/dev_flash"))
    } catch (_: Exception) { false }

    private fun armsx3(cardRoot: File, access: StorageAccess): Check = when {
        hasFiles(access, File(cardRoot, "ARMSX3/config/dev_flash")) -> ok("PS3 firmware in the card's ARMSX3 folder")
        hasFiles(access, File(cardRoot, "Android/data/com.armsx3/files/config/dev_flash")) -> ok("PS3 firmware installed, its data on the card (Android/data/com.armsx3)")
        hasFiles(access, access.resolve("Android/data/com.armsx3/files/config/dev_flash")) -> ok("PS3 firmware installed, its data in its own folder (Internal, the default: build 72)")
        "PS3UPDAT.PUP" !in FirmwareFinder.scan(cardRoot) -> unknown("no PS3UPDAT.PUP on the card, so no PS3 firmware")
        else -> notSet("PS3 firmware isn't in the card's ARMSX3 folder")
    }

    private fun vita3k(pkg: String, cardRoot: File, access: StorageAccess): Check {
        val text = read(access, access.resolve("Android/data/$pkg/files/config.yml")) ?: return unknown("no config.yml yet")
        val path = Regex("(?m)^pref-path:[ \\t]*(.*)$").find(text)?.groupValues?.get(1)?.trim()?.trim('"', '\'').orEmpty()
        if (path.isBlank()) return unknown("its data folder isn't in config.yml")
        val dir = File(path)
        val missing = listOf("vs0" to "PSVUPDAT.PUP", "sa0" to "PSP2UPDAT.PUP").filter { !hasFiles(access, File(dir, it.first)) }
        if (missing.isNotEmpty()) {
            val found = FirmwareFinder.scan(cardRoot)
            val names = missing.joinToString { it.first }
            return if (missing.any { it.second in found }) notSet("firmware not installed ($names missing)")
            else unknown("$names missing, and the card has no firmware file for it")
        }
        val games = RomFolders.find(cardRoot.absolutePath, "psvita")
        val none = games != null && games.list().orEmpty().any { !it.startsWith(".") } && File(dir, "ux0/app").list().orEmpty().isEmpty()
        return if (place(cardRoot).covers(place(dir))) ok("firmware installed, data on the card" +
            if (none) "; no game installed yet: Vita games are added inside Vita3K (Install App), not from a folder" else "")
        else unknown("firmware installed, but its data is in $path")
    }

    private fun esde(cardRoot: File, access: StorageAccess): Check {
        val dir = TapScripts.esdeDataDir(cardRoot.absolutePath)
        if (dir == null) {
            return if (access.resolve("ES-DE/settings/es_settings.xml").isFile) unknown("its data is on internal storage, not the card")
            else notSet("no ES-DE/settings/es_settings.xml on the card")
        }
        val roms = Regex("name=\"ROMDirectory\"\\s+value=\"([^\"]*)\"")
            .find(File(dir, "settings/es_settings.xml").readText())?.groupValues?.get(1).orEmpty()
        return if (roms.isBlank()) unknown("settings on the card; its games folder is kept inside the app") else ok("settings on the card; ROM folder $roms")
    }

    private fun cannoli(cardRoot: File): Check {
        val file = File(cardRoot, "Cannoli/Config/settings.json")
        if (!file.isFile) {
            return if (File(cardRoot, "Cannoli").isDirectory) unknown("its card folder is there, but no settings yet")
            else notSet("no Cannoli folder on the card")
        }
        val roms = JSONObject(file.readText()).optString("rom_directory")
        return when {
            roms.isNotEmpty() -> File(roms).let { d -> if (d.isDirectory && d.listFiles().orEmpty().none { (it.isFile && !it.name.startsWith(".")) || (it.isDirectory && RomFolders.gameCount(it) > 0) }) ok(GamesFolder.emptyLine("your", roms)) else ok("ROM folder $roms") }
            TapScripts.cannoliRoms -> notSet("its ROM folder isn't set")
            else -> ok("set up without a ROM folder")
        }
    }

    /** 72s (Thor 72r 5): when the script being checked started (clock time); 0 = unknown. A settings file older than it wasn't written now. */
    @Volatile var checkSince = 0L
    private const val INTERNAL_ROOT = "/storage/emulated/0"

    private fun citraMmj(access: StorageAccess): Check {
        // 72s (Thor 72r 5: "games folder: /storage;/storage/emulated/0/ROMs/3ds;" read from a file dated before the run): only
        // a file written during this script counts.
        val f = java.io.File(INTERNAL_ROOT, "citra-emu/config/config-mmj.ini")
        if (Build72cRules.staleSettings(f.lastModified(), checkSince)) return unknown("its settings file is from before this run, so its games folder isn't checked")
        val text = read(access, access.resolve("citra-emu/config/config-mmj.ini")) ?: return unknown("no config-mmj.ini yet")
        val path = StandaloneLook.getKey(text, "Core", "game_storage_path").orEmpty()
        return if (path.isBlank()) unknown("no games folder seen in its settings") else if (path.trim(';', '/') == "storage") ok("games folder set") else ok("games folder: $path")
    }

    private fun cemu(pkg: String, access: StorageAccess): Check = when {
        OldCard.allGone(OldCard.cemuPaths(read(access, access.resolve("Android/data/$pkg/files/settings.xml")).orEmpty())) -> notSet("its games folder is ${OldCard.WORDS}")
        read(access, access.resolve("Android/data/$pkg/files/settings.xml"))?.contains("<Entry>") == true &&
            read(access, access.resolve("Android/data/$pkg/files/controllerProfiles/controller0.xml")) != null -> ok("games folder and controls set")
        read(access, access.resolve("Android/data/$pkg/files/controllerProfiles/controller0.xml")) != null -> ok("controls set")
        hasPad() -> notSet("no controls file")
        else -> unknown("no controller found, so no controls were written")
    }

    private fun retroArch(cardRoot: File, access: StorageAccess, context: Context?, tree: Uri?): Check {
        // Build 72b item 4 (RG557: retroarch.cfg is private there): unreadable = "set, not checked", never an error.
        val text = try { read(access, access.resolve(RetroArchSetup.CFG)) } catch (_: Exception) { return unknown("set, not checked (retroarch.cfg can't be read on this handheld)") }
            ?: return notSet("no retroarch.cfg")
        fun value(key: String) = Regex("(?m)^" + Regex.escape(key) + "\\s*=\\s*\"([^\"]*)\"").find(text)?.groupValues?.get(1).orEmpty()
        val roms = RomFolders.romsRoot(cardRoot.absolutePath)
        if (roms != null && !value("rgui_browser_directory").trimEnd('/').equals(roms.absolutePath, true))
            return notSet("its games folder isn't ${roms.absolutePath}")
        val unset = listOf("savefile_directory", "savestate_directory", "system_directory").filter { value(it).isBlank() || value(it) == "default" }
        if (unset.isNotEmpty()) return notSet("not set: ${unset.joinToString()}")
        if (context == null || tree == null || tree.authority != RetroArchCores.AUTHORITY ||
            context.contentResolver.persistedUriPermissions.none { it.uri == tree && it.isReadPermission })
            return unknown("folders set; cores not checked (RetroArch's folder isn't allowed)")
        val have = coreFiles(context, tree) ?: return unknown("folders set; couldn't list the cores")
        // Build 72b item 3: the cores needed for the systems with games (plus the guide group) are the ones checked.
        val missing = CoreRules.missing(CoreRules.coresFor(CoreRules.systemsWithGames(cardRoot.absolutePath)), have)
        return if (missing.isEmpty()) ok("folders set, ${have.size} core(s) installed") else notSet("cores missing: ${missing.joinToString()}")
    }

    /** The .so files in RetroArch's cores folder; null if they couldn't be listed. */
    private fun coreFiles(context: Context, tree: Uri): Set<String>? {
        fun children(doc: String): List<Pair<String, String>>? = context.contentResolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(tree, doc),
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID),
            null, null, null
        )?.use { c ->
            val rows = mutableListOf<Pair<String, String>>()
            while (c.moveToNext()) rows += c.getString(0) to c.getString(1)
            rows
        }
        val top = children(DocumentsContract.getTreeDocumentId(tree)) ?: return null
        val cores = top.firstOrNull { it.first == "cores" } ?: return emptySet()
        return children(cores.second)?.map { it.first }?.filter { it.endsWith(".so") }?.toSet()
    }

    // ---------------- Crashes ----------------

    private val EXIT_PACKAGE = Regex("^\\s*package:\\s*(\\S+)")
    private val EXIT_TIME = Regex("\\btimestamp=(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3})")
    private val EXIT_REASON = Regex("\\breason=(\\d+)(?:\\s+\\((.*?)\\)(?=\\s+\\w+=|\\s*$))?")
    private val EXIT_IMPORTANCE = Regex("\\bimportance=(\\d+)")

    private const val LOW_MEMORY = 3
    /** Out of memory, crash, native crash, not responding, failed to start. */
    private val BAD_EXITS = setOf(LOW_MEMORY, 4, 5, 6, 7)

    private class Exit(val pkg: String?, val time: Long) {
        var reason = 0
        var name = ""
        var importance = 0
    }

    /**
     * Why [pkg] last ended badly since [sinceMs] (clock time), like "APP CRASH(NATIVE) at 20:30:44", or null if it
     * didn't or that can't be told (Android 10, no shell). Out of memory only counts while the app was in use:
     * Android closes unused background apps that way all the time.
     */
    fun crashedSince(pkg: String, sinceMs: Long): String? = try {
        val r = ShizukuShell.run("dumpsys activity exit-info ${ShizukuShell.q(pkg)}")
        val bad = if (!r.ok) null else parseExits(r.text).filter {
            (it.pkg == null || it.pkg == pkg) && it.time >= sinceMs && it.reason in BAD_EXITS &&
                (it.reason != LOW_MEMORY || it.importance <= 200)
        }.maxByOrNull { it.time }
        bad?.let { "${it.name.ifBlank { "reason ${it.reason}" }} at ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(it.time))}" }
    } catch (_: Exception) { null }

    private fun parseExits(text: String): List<Exit> {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val out = mutableListOf<Exit>()
        var pkg: String? = null
        for (line in text.lineSequence()) {
            val header = EXIT_PACKAGE.find(line)
            if (header != null) pkg = header.groupValues[1]
            val time = EXIT_TIME.find(line)
            if (time != null) out += Exit(pkg, stamp.parse(time.groupValues[1])?.time ?: 0L)
            val exit = out.lastOrNull() ?: continue
            val reason = EXIT_REASON.find(line)
            if (reason != null) {
                exit.reason = reason.groupValues[1].toIntOrNull() ?: 0
                exit.name = reason.groupValues[2]
            }
            val importance = EXIT_IMPORTANCE.find(line)
            if (importance != null) exit.importance = importance.groupValues[1].toIntOrNull() ?: 0
        }
        return out
    }
}
