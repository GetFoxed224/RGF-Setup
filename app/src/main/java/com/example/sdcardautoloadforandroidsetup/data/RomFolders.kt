package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Which folder on a card holds which system's games. Cards name them differently: the golden card
 * ("psx", "n3ds", "gc"), ES-DE ("megadrive", "tg-cd", "famicom"), and stock handheld firmware such as
 * Konkr/Anbernic ("PS", "SFC", "FC", "MD", "DC", "PCE", "GG"). Matching ignores case and "-", "_", " ".
 * When several folders match one system (e.g. "arcade" empty and "fbneo" full), the fullest wins.
 */
object RomFolders {

    /** System key (the golden card's own folder name) -> every folder name used for it. */
    val ALIASES: Map<String, List<String>> = linkedMapOf(
        "psx" to listOf("psx", "ps1", "ps", "playstation", "psone", "playstation1"),
        "ps2" to listOf("ps2", "playstation2"),
        "ps3" to listOf("ps3", "playstation3"),
        "ps4" to listOf("ps4", "playstation4"),
        "ps5" to listOf("ps5", "playstation5"),
        "psp" to listOf("psp", "playstationportable"),
        "psvita" to listOf("psvita", "vita", "psv", "playstationvita"),
        "switch" to listOf("switch", "ns", "nsw", "nintendoswitch", "Nintendo Switch", "nswitch"),
        "wiiu" to listOf("wiiu"),
        "wii" to listOf("wii", "wiiware"),
        "gc" to listOf("gc", "gamecube", "ngc"),
        "n64" to listOf("n64", "nintendo64"),
        "nds" to listOf("nds", "ds", "nintendods"),
        "n3ds" to listOf("n3ds", "3ds", "nintendo3ds"),
        "snes" to listOf("snes", "sfc", "superfamicom", "snesna", "supernintendo", "supernintendoentertainmentsystem"),
        "nes" to listOf("nes", "fc", "famicom", "nintendoentertainmentsystem"),
        "fds" to listOf("fds", "famicomdisksystem"),
        "gba" to listOf("gba", "gbadvance", "gameboyadvance"),
        "gbc" to listOf("gbc", "gameboycolor", "gameboycolour"),
        "gb" to listOf("gb", "gameboy"),
        "genesis" to listOf("genesis", "megadrive", "md", "megadrivejp"),
        "segacd" to listOf("segacd", "megacd", "mdcd", "megacdjp"),
        "sega32x" to listOf("sega32x", "32x"),
        "mastersystem" to listOf("mastersystem", "sms", "ms", "mark3"),
        "gamegear" to listOf("gamegear", "gg"),
        "sg1000" to listOf("sg1000"),
        "saturn" to listOf("saturn", "ss", "saturnjp"),
        "dreamcast" to listOf("dreamcast", "dc", "dreamcastjp"),
        "naomi" to listOf("naomi"),
        "naomi2" to listOf("naomi2"),
        "atomiswave" to listOf("atomiswave"),
        "pcengine" to listOf("pcengine", "pce", "tg16", "turbografx16"),
        "pcenginecd" to listOf("pcenginecd", "pcecd", "tgcd", "turbografxcd"),
        "supergrafx" to listOf("supergrafx", "sgx"),
        "neogeo" to listOf("neogeo"),
        "neogeocd" to listOf("neogeocd", "neocd", "neogeocdjp"),
        "ngp" to listOf("ngp"),
        "ngpc" to listOf("ngpc"),
        "arcade" to listOf("arcade", "fbneo", "fba", "finalburn"),
        "mame" to listOf("mame", "mame2003plus", "mame2003", "mame2010"),
        "cps1" to listOf("cps1"),
        "cps2" to listOf("cps2"),
        "cps3" to listOf("cps3"),
        "virtualboy" to listOf("virtualboy", "vb"),
        "wonderswan" to listOf("wonderswan", "ws"),
        "wonderswancolor" to listOf("wonderswancolor", "wsc"),
        "atari2600" to listOf("atari2600", "a2600"),
        "atari5200" to listOf("atari5200", "a5200"),
        "atari7800" to listOf("atari7800", "a7800"),
        "lynx" to listOf("lynx", "atarilynx"),
        "jaguar" to listOf("jaguar", "atarijaguar"),
        "colecovision" to listOf("colecovision", "coleco"),
        "3do" to listOf("3do"),
        "pico8" to listOf("pico8"),
        "c64" to listOf("c64", "commodore64"),
        "amiga" to listOf("amiga"),
        "msx" to listOf("msx", "msx1"),
        "intellivision" to listOf("intellivision", "intv"),
        "vectrex" to listOf("vectrex"),
        "gameandwatch" to listOf("gameandwatch", "gw"),
        "pokemini" to listOf("pokemini"),
        "dos" to listOf("dos", "pcdos"),
        // Build 72b item 3: systems that get a RetroArch core when they have games.
        "odyssey2" to listOf("odyssey2", "videopac"),
        "pc88" to listOf("pc88", "pc8801"),
        "pc98" to listOf("pc98", "pc9801"),
        "pcfx" to listOf("pcfx"),
        "scummvm" to listOf("scummvm"),
        "zxspectrum" to listOf("zxspectrum", "zxs", "zx"),
        "x68000" to listOf("x68000"),
        "xbox" to listOf("xbox"),
        "xbox360" to listOf("xbox360"),
        "windows" to listOf("windows", "pc")
    )

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Alias (normalised) -> its system. Built once from [ALIASES]. */
    private val BY_ALIAS: Map<String, String> by lazy {
        val m = HashMap<String, String>()
        for ((k, names) in ALIASES) for (n in names) m.putIfAbsent(norm(n), k)
        m
    }

    /** Maker names: left out of a folder name only when another word is left ("Sony PlayStation", "Sega Saturn"). */
    private val MAKERS = setOf("sony", "sega", "nintendo", "microsoft", "nec", "snk", "atari", "bandai")
    /** Filler words: "PS1 Games", "Saturn ROMs", "PS2 ISOs", "The …". */
    private val FILLERS = setOf("games", "game", "roms", "rom", "isos", "iso", "the")

    /**
     * Run 69 (fix 9): which system a folder name stands for, or null. First the whole name (case, spaces, "-" and "_"
     * ignored) against every alias; else by words: the name is split on anything that isn't a letter or digit and
     * compared with the maker names left out, then also with the filler words left out ("Nintendo - Game Boy Advance"
     * = gba, "PS1 Games" = psx). A name that could be two systems is taken as neither.
     */
    fun systemOf(folderName: String): String? {
        BY_ALIAS[norm(folderName)]?.let { return it }
        val words = folderName.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        if (words.size < 2) return null
        val noMakers = words.filterNot { it in MAKERS }
        val noFillers = noMakers.filterNot { it in FILLERS }
        val hits = listOf(noMakers, noFillers).filter { it.isNotEmpty() }.mapNotNull { BY_ALIAS[it.joinToString("")] }.toSet()
        return hits.singleOrNull()
    }

    /** Build 72c: dot-files and dot-folders (".nomedia", made by apps such as aPS3e) are never games or system folders. */
    fun hidden(name: String): Boolean = name.startsWith(".")

    /** The visible files in [dir] (no dot-files): what is handed to an app as a game. */
    fun gameFiles(dir: File?): List<File> = dir?.listFiles().orEmpty().filter { it.isFile && !hidden(it.name) }

    /** True if a folder named [folderName] holds [system]'s games (see [systemOf]). */
    fun matches(folderName: String, system: String): Boolean {
        if (hidden(folderName)) return false // build 72c: a dot-folder (".ps3") is never a system folder
        val s = systemOf(folderName)
        if (s != null) return s == system
        // A system not in ALIASES is matched by its own name only.
        return system !in ALIASES && norm(folderName) == norm(system)
    }

    /**
     * The card's ROM folder ("Roms", "ROMs", "roms"...), or null. Build 71 (Thor, run 70: 43 system folders "empty"): when the
     * top folder's system folders hold no games and a nested one (Roms/roms, ROMs/ROMs) does, the nested one is the games folder.
     */
    fun romsRoot(cardRoot: String): File? {
        // "Your folders" (M16): a games folder the user confirmed on this storage wins (full path, any depth).
        confirmed[cardRoot.trimEnd('/')]?.let { File(it) }?.takeIf { it.isDirectory }?.let { return it }
        // 72u (Thor 72t ANR: resolve walked a 10k-game nested card ~160 times): one look per storage, kept until forgetDeeper().
        rootCache[cardRoot.trimEnd('/')]?.let { return it }
        val top = File(cardRoot).listFiles()?.firstOrNull { it.isDirectory && isRomsName(it.name) }
            ?: return if (DEEP_SEARCH) deeperRoot(cardRoot) else null // 72s S3; off for 1.0.0 (72u, REVIEW_FABLE_29NOV.md)
        return (nestedOf(top) ?: top).also { rootCache[cardRoot.trimEnd('/')] = it }
    }

    /** 72u: the 72s deep search (games folder below the storage's top) is off for 1.0.0: romsRoot is as in 72q. */
    @Volatile var DEEP_SEARCH = false

    /** 72u: romsRoot's answer per storage (only found folders are kept: a Roms made later is still seen). */
    private val rootCache = java.util.concurrent.ConcurrentHashMap<String, File>()

    /** 72s (S3): [deepSearch]'s answer per storage, kept until [forgetDeeper] (each run, each Your folders refresh). */
    private val deeper = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<File>>()

    fun forgetDeeper() { deeper.clear(); rootCache.clear() }

    private fun deeperRoot(cardRoot: String): File? =
        deeper.getOrPut(cardRoot.trimEnd('/')) { java.util.Optional.ofNullable(try { deepSearch(File(cardRoot)) } catch (_: Exception) { null }) }.orElse(null)

    /** Folders the deep search never goes into (Android's own, artwork, RetroArch's tree, hidden ones). */
    private val NOT_SEARCHED = setOf("android", "downloaded_media", "retroarch", "lost+found", "dcim", "pictures", "movies", "music", "autosetup",
        // Front ends' and RGF's own trees hold folders named per system (gamelists/snes, media/nes): never a games folder.
        "es-de", "rgf artwork", "gamelists", "media", "saves", "states", "screenshots", "thumbnails", "covers", "cocoon", "retrohrai",
        "pegasus", "daijisho", "bios", "notifications", "ringtones", "alarms", "podcasts", "audiobooks", "recordings")

    /**
     * 72s (S3, PROBLEM_LOG.md "Odin 3 Xendroid-only test"): a games folder not at the top of the storage: up to [maxDepth] levels
     * down, a folder holding 3 or more recognised system folders ([systemOf]). One with games wins at the first depth that has
     * one; else the first such folder found. At most [perDepth] folders are looked at on each level, so it stays cheap.
     */
    fun deepSearch(root: File, maxDepth: Int = 3, perDepth: Int = 400): File? {
        var level = listOf(root)
        var firstEmpty: File? = null
        for (depth in 1..maxDepth) {
            val next = level.asSequence().flatMap { d -> d.listFiles().orEmpty().asSequence() }
                .filter { it.isDirectory && !hidden(it.name) && it.name.lowercase() !in NOT_SEARCHED }
                .take(perDepth).toList()
            if (next.isEmpty()) break
            var empty: File? = null
            for (d in next) {
                val systems = d.listFiles().orEmpty().count { it.isDirectory && !BiosFolders.isBiosName(it.name) && systemOf(it.name) != null }
                if (systems < 3) continue
                if (anyGamesIn(d)) return d
                if (empty == null) empty = d
            }
            if (firstEmpty == null) firstEmpty = empty
            level = next
        }
        return firstEmpty
    }

    /** Games folders the user confirmed on the "Your folders" rows: storage root -> folder (full path). Set before a run. */
    @Volatile var confirmed: Map<String, String> = emptyMap()

    /** True for a folder named like a games folder ("Roms", "ROMs", "roms"). The one place that name is compared. */
    fun isRomsName(name: String): Boolean = name.equals("roms", true)

    /**
     * [top]'s nested "roms" folder when it, not [top], holds the games (Thor: Roms/roms/<system>), else null.
     * Test 72a (Rotate: ROMs/ with 800-game folders AND ROMs/Roms/ with a second set of empty system folders): this used to
     * count every game on both levels on each call, and gamesOn() called it ~66 times per storage, so the refresh never
     * finished. Now: the top wins as soon as ONE of its system folders has a game (stops there); only when the top has none
     * is the nested set looked at, one level only (its own "roms" is never followed), stopping at its first game.
     */
    fun nestedOf(top: File): File? {
        val nested = top.listFiles()?.firstOrNull { it.isDirectory && isRomsName(it.name) } ?: return null
        if (!anyGamesIn(top)) return if (anyGamesIn(nested)) nested else null
        // 76r (G2, 6 Dec: ROMs/Pico8 held 1 "game", ROMs/Roms held 2,000+): when both levels have games, the one with more wins.
        // Counted once per storage (romsRoot keeps the answer).
        return if (gamesIn(nested) > gamesIn(top)) nested else null
    }

    /** True as soon as one system folder directly under [roms] has a game ([roms]'s own "roms" and "bios" left out). */
    fun anyGamesIn(roms: File): Boolean = roms.listFiles().orEmpty().asSequence()
        .filter { it.isDirectory && !isRomsName(it.name) && !BiosFolders.isBiosName(it.name) && systemOf(it.name) != null }
        .any { gameCount(it) > 0 }

    /** Games in the system folders directly under a Roms folder (its own nested "roms" and "bios" left out). */
    fun gamesIn(roms: File): Int = roms.listFiles().orEmpty()
        .filter { it.isDirectory && !isRomsName(it.name) && !BiosFolders.isBiosName(it.name) && systemOf(it.name) != null }
        .sumOf { gameCount(it) }

    /** Internal storage's top folder: games can be there as well as on the card. */
    const val INTERNAL = "/storage/emulated/0"

    /**
     * System -> the storage root its games are taken from, when that isn't the card. Set before a run from the
     * wizard's choices ([resolve]); everything that looks for a system's folder through [find] follows it.
     */
    @Volatile var chosenRoots: Map<String, String> = emptyMap()

    /** The folder holding [system]'s games: in the place chosen for it ([chosenRoots]), else on the card. */
    fun find(cardRoot: String, system: String): File? {
        // Build 72c C12: this run's folder map first (the exact name on disk, made empty when it was missing).
        FolderMap.current[system]?.dir?.takeIf { it.isDirectory }?.let { return it }
        chosenRoots[system]?.takeIf { it != cardRoot }?.let { r -> findIn(r, system)?.let { return it } }
        return findIn(cardRoot, system)
    }

    /** True for a path on internal storage. */
    fun isInternal(path: String) = path.startsWith("/storage/emulated/") || path.startsWith("/sdcard") || path.startsWith("/data/media")

    /**
     * The storage root [dir] is on (/storage/emulated/0 or /storage/XXXX-XXXX). Build 71: read from the path, so a nested
     * games folder (…/Roms/roms/<system>) still gives the storage, not "two folders up". Other paths: two folders up.
     */
    fun rootOf(dir: File): String {
        val p = dir.path.replace('\\', '/')
        val parts = p.split('/')
        if (p.startsWith("/storage/emulated/") && parts.size >= 4) return parts.take(4).joinToString("/")
        if (p.startsWith("/storage/") && parts.size >= 3) return parts.take(3).joinToString("/")
        return dir.parentFile?.parentFile?.absolutePath.orEmpty()
    }

    /** [dir]'s folder names from its storage root down ([rootOf]): what a folder picker walks through. */
    fun relPath(dir: File): List<String> {
        val root = rootOf(dir)
        val p = if (root.startsWith("/storage/")) dir.path.replace('\\', '/') else dir.absolutePath
        return p.removePrefix(root).split('/', '\\').filter { it.isNotEmpty() }.ifEmpty { listOf(dir.name) }
    }

    private val NOT_GAMES = setOf("systeminfo.txt", "gamelist.xml", "metadata.txt", "_info.txt", "noload.txt", "desktop.ini", "thumbs.db")

    /** Roughly how many games (files or game folders) a system folder holds: what the wizard shows. */
    fun gameCount(dir: File?): Int = dir?.list()?.count { !it.startsWith(".") && it.lowercase() !in NOT_GAMES } ?: 0

    /** Every known system with games under [root]: system -> game count (owner item 7a, the Welcome page's storage line). */
    fun gamesOn(root: String): Map<String, Int> = gamesOn(root, Long.MAX_VALUE)

    /**
     * Test 72a: [gamesOn] with a time limit. The games folder is found once and listed once (not once per system); each
     * system's folder is then counted until [deadlineMs] (System.currentTimeMillis()) passes, and what was counted so far
     * is returned. Depth: the games folder's direct children only.
     */
    fun gamesOn(root: String, deadlineMs: Long): Map<String, Int> {
        val dirs = romsRoot(root)?.listFiles()?.filter { it.isDirectory } ?: return emptyMap()
        val out = LinkedHashMap<String, Int>()
        for (s in ALIASES.keys) {
            if (System.currentTimeMillis() > deadlineMs) break
            val n = gameCount(pick(dirs.filter { matches(it.name, s) }, s))
            if (n > 0) out[s] = n
        }
        return out
    }

    /**
     * Systems among [systems] to ask about: system, internal count, card count. 76y (owner, 7 Dec, Odin 3 Portal: Eden's
     * Switch went to internal Roms/Switch without a question, the card's Switch folder holding only ES-DE's systeminfo.txt):
     * games on internal storage and the system's folder on the card too, even with no games counted in it, is a conflict
     * the owner answers. Games only on the card (an empty internal folder) is not asked: the card is used.
     */
    fun inBoth(cardRoot: String, systems: Collection<String>): List<Triple<String, Int, Int>> =
        if (cardRoot.isBlank() || isInternal(cardRoot)) emptyList() else systems.mapNotNull { s ->
            val i = gameCount(findIn(INTERNAL_FOR_TESTS, s))
            val onCard = findIn(cardRoot, s)
            if (i > 0 && onCard != null) Triple(s, i, gameCount(onCard)) else null
        }

    /**
     * Where each system's games are taken from (only those not on the card): [picks] (system -> true = internal) where
     * both places have games (unanswered: the fuller one); games in one place only come from there; none anywhere = the card.
     */
    /**
     * 72t (RP6 72s: Azahar's and Daijishō's 3DS went to internal Roms/3ds with the card's Roms confirmed): [picks] are only this
     * run's answers (saved ones from earlier runs are never applied silently). With a confirmed games folder on the card
     * ([confirmedOnCard]) every system comes from the card unless this run chose internal for it: no file-count guess.
     */
    fun resolve(cardRoot: String, picks: Map<String, Boolean>, confirmedOnCard: Boolean = false, confirmedInternal: Boolean = false): Map<String, String> =
        if (cardRoot.isBlank() || isInternal(cardRoot)) emptyMap() else ALIASES.keys.mapNotNull { s ->
            val i = gameCount(findIn(INTERNAL_FOR_TESTS, s))
            val onCard = findIn(cardRoot, s)
            // 72u: a confirmed folder on internal storage likewise: internal wins unless this run chose the card. No count guess either way.
            // 76y7 (owner, 7 Dec: "if it detects a conflict, it should ask me"): the system's folder on the card too, with no answer
            // this run, stays on the card. No "fuller wins" guess: only the owner's answer sends it to internal storage.
            val inside = if (i == 0) false else if (confirmedOnCard) picks[s] == true else if (confirmedInternal) picks[s] != false else if (onCard != null) picks[s] == true else true
            if (inside) s to INTERNAL_FOR_TESTS else null
        }.toMap()

    /** Internal storage for [resolve] (a unit test points it at a folder of its own). */
    @Volatile internal var INTERNAL_FOR_TESTS: String = INTERNAL

    /** For a front end that takes one Roms folder: the place most systems' games come from (the card when tied). */
    fun frontEndRoot(cardRoot: String): File? {
        val inside = chosenRoots.size
        val card = ALIASES.keys.count { it !in chosenRoots && gameCount(findIn(cardRoot, it)) > 0 }
        return if (inside > card) romsRoot(INTERNAL) ?: romsRoot(cardRoot) else romsRoot(cardRoot)
    }

    /** The folder under [root]'s Roms holding [system]'s games (the fullest match), or null. */
    fun findIn(cardRoot: String, system: String): File? {
        val dirs = romsRoot(cardRoot)?.listFiles()?.filter { it.isDirectory && matches(it.name, system) } ?: return null
        return pick(dirs, system)
    }

    /** Which of [dirs] (all [system]'s folders) holds its games. */
    private fun pick(dirs: List<File>, system: String): File? {
        // Owner, 27 Nov: PS1 games come from "psx", else "ps1" (case ignored), even if another alias is fuller; only then the others.
        PREFERRED[system]?.forEach { want -> dirs.firstOrNull { norm(it.name) == want }?.let { return it } }
        return if (dirs.size <= 1) dirs.firstOrNull() else dirs.maxByOrNull { it.list()?.size ?: 0 }
    }

    /** Folder names that win over the fullest match, in this order. */
    private val PREFERRED: Map<String, List<String>> = mapOf("psx" to listOf("psx", "ps1"))

    /** Regex matching a shown path that ends in [system]'s folder under any of its names ("…/Roms/PS"). */
    fun pathRegex(system: String): String =
        "(?i)Roms/(" + (ALIASES[system] ?: listOf(system)).joinToString("|") { Regex.escape(it) } + ")$"

    /** [pathRegex], plus the real folder's name on [cardRoot] (fix 9: "Sony PlayStation" isn't an alias, it is a word match). */
    fun pathRegex(cardRoot: String, system: String): String {
        val real = if (cardRoot.isBlank()) null else find(cardRoot, system)?.name
        val names = ((ALIASES[system] ?: listOf(system)) + listOfNotNull(real)).distinct()
        return "(?i)Roms/(" + names.joinToString("|") { Regex.escape(it) } + ")$"
    }

    /** Which games folders an emulator uses (owner, 27 Nov: made for it before its setup when missing). */
    val PACKAGE_SYSTEMS: Map<String, List<String>> = mapOf(
        "com.github.stenzek.duckstation" to listOf("psx"), "com.nanodata.armsx" to listOf("psx"),
        "org.mupen64plusae.v3.fzurita" to listOf("n64"), "org.mupen64plusae.v3.fzurita.pro" to listOf("n64"), "io.github.gopher64.gopher64" to listOf("n64"),
        "org.ppsspp.ppsspp" to listOf("psp"), "org.ppsspp.ppssppgold" to listOf("psp"),
        "me.magnum.melonds" to listOf("nds"), "me.magnum.melonds.nightly" to listOf("nds"), "me.magnum.melondualds" to listOf("nds"),
        "com.flycast.emulator" to listOf("dreamcast"), "io.recompiled.redream" to listOf("dreamcast"),
        "org.azahar_emu.azahar" to listOf("n3ds"), "io.github.rfandango.azahar" to listOf("n3ds"), "io.github.azaharplus.android" to listOf("n3ds"), "io.github.lime3ds.android" to listOf("n3ds"), "org.citra.emu" to listOf("n3ds"),
        "xyz.aethersx2.android" to listOf("ps2"), "xyz.aethersx2.cturnip" to listOf("ps2"), "xyz.aethersx2.tturnip" to listOf("ps2"), "com.armsx2" to listOf("ps2"),
        "org.dolphinemu.dolphinemu" to listOf("gc", "wii"),
        "org.vita3k.emulator" to listOf("psvita"),
        "com.rfandango.haku_x" to listOf("xbox"), "com.izzy2lost.x1box" to listOf("xbox"),
        "dev.eden.eden_emulator" to listOf("switch"), "dev.igawa6.edenduo" to listOf("switch"), "dev.lemon.lemon_emulator" to listOf("switch"), "dev.nxnative.android.peanuts" to listOf("switch"), // 76y23 Peanuts Native
        "com.joeysretro.joey64" to listOf("n64"), "com.pokedaisy.app" to listOf("gb", "gbc", "gba"), // 76y23 (RJNY pack v8.2.0)
        "info.cemu.cemu" to listOf("wiiu"),
        DualScreenApps.GBA_DS to listOf("gba"), DualScreenApps.GBA_DUO to listOf("gba"), DualScreenApps.RETRO_DS to listOf("snes", "psx"), DualScreenApps.CEMU_PLUS to listOf("wiiu"), // 76y
        "aenu.aps3e" to listOf("ps3"), "com.armsx3" to listOf("ps3"), "net.rpcsx" to listOf("ps3"), "net.rpcs3" to listOf("ps3"),
        "com.bachatas4.android.github" to listOf("ps4"), "org.capyps5.emulator" to listOf("ps5"), // 75n
        "xendroid.compose" to listOf("xbox360"),
        "org.devmiyax.yabasanshioro2.pro" to listOf("saturn"), "org.uoyabause.uranus.pro" to listOf("saturn"), "org.uoyabause.android" to listOf("saturn"),
        "org.dolphinemu.handheld" to listOf("gc", "wii"), "com.virtualapplications.play" to listOf("ps2"),
        "org.scummvm.scummvm" to listOf("scummvm") // build 72c: its folder is made for the by-hand Add Game step
        // X360 Mobile left out on purpose: its setup is only given a folder that already has games.
    )

    /**
     * Makes the games folders [pkg] uses under the Roms folder of [cardRoot] (made too if there is none) when no folder for that
     * system exists under any of its names ("3ds" counts for n3ds). Never renames, moves or deletes. Returns the folders made.
     */
    fun ensureFor(pkg: String, cardRoot: String): List<File> {
        if (cardRoot.isBlank()) return emptyList()
        val systems = PACKAGE_SYSTEMS[pkg] ?: return emptyList()
        val made = mutableListOf<File>()
        for (s in systems) {
            if (find(cardRoot, s) != null) continue
            val roms = romsRoot(cardRoot) ?: File(cardRoot, "Roms").also { if (it.mkdirs()) made += it }
            if (hasFolderFor(roms, s)) continue
            val dir = File(roms, s)
            if (dir.mkdirs()) made += dir
        }
        return made
    }

    /** True if [romsDir] already has a folder for [system] under any of its names (so don't make another). */
    fun hasFolderFor(romsDir: File, system: String): Boolean =
        romsDir.listFiles()?.any { it.isDirectory && matches(it.name, system) } == true
}
