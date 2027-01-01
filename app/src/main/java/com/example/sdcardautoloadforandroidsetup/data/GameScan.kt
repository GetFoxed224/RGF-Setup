package com.example.sdcardautoloadforandroidsetup.data

import java.io.File
import java.io.RandomAccessFile

/**
 * 29 Dec (owner: "it should be able to scan the games folders and full file structure and know where all the games are before
 * we even start"): games in a folder whose name doesn't say which console they are for (the owner's "Secret console/GAMES",
 * 100+ Switch games that Eden was never given). The whole storage is looked through and folders are told by the FILES in them.
 *
 * [RomFolders.findIn] uses the answer only when the console's own folder is missing or holds no game, so a working
 * "Roms/<console>" is never swapped away. Nothing is moved, renamed or made. Only the result kept in memory is read by the
 * lookups: they never start a walk themselves.
 */
object GameScan {
    /** One console's games found by their files: the [dir] to give an emulator and how many games are under it. */
    data class Found(val dir: File, val games: Int)

    data class Result(val found: Map<String, Found>, val complete: Boolean, val folders: Int, val ms: Long)

    /** File types only one console uses. Types several use (.iso, .chd, .zip, .bin, .cue, .pkg, .md...) are never guessed from the name. */
    private val BY_EXT: Map<String, String> = mapOf(
        "nsp" to "switch", "xci" to "switch", "nsz" to "switch", "xcz" to "switch",
        "3ds" to "n3ds", "cia" to "n3ds", "cci" to "n3ds",
        "nds" to "nds", "gba" to "gba", "gbc" to "gbc", "gb" to "gb",
        "z64" to "n64", "n64" to "n64", "v64" to "n64", "sfc" to "snes", "smc" to "snes", "nes" to "nes",
        "wua" to "wiiu", "wux" to "wiiu", "wud" to "wiiu", "wbfs" to "wii", "gcm" to "gc", "gdi" to "dreamcast")

    /** Disc images several consoles share: the disc itself says which one ([discSystem]). */
    private val DISC_EXT = setOf("iso", "rvz")

    /** Android's own folders, front ends' artwork and emulators' own trees: no games of the owner's in them. */
    private val SKIP = setOf("apps", "android", "downloaded_media", "retroarch", "lost+found", "dcim", "pictures", "movies", "music", "autosetup",
        "documents", "es-de", "rgf artwork", "gamelists", "media", "saves", "states", "screenshots", "thumbnails", "covers", "cocoon", "retrohrai", "pantas", "pegasus",
        "daijisho", "bios", "notifications", "ringtones", "alarms", "podcasts", "audiobooks", "recordings", "system volume information")

    /** Files that make a folder named for a console a games folder (never cheats, shaders or artwork folders named the same). */
    private val GAME_FILES = BY_EXT.keys + DISC_EXT + setOf("chd", "cue", "cso", "ciso", "gcz", "pbp", "m3u", "zip", "7z", "cdi", "vpk", "pkg", "xbe", "xex", "wad")

    private const val MAX_DEPTH = 7
    private const val DISCS_READ_PER_FOLDER = 4

    /** The last look per storage root. */
    private val results = java.util.concurrent.ConcurrentHashMap<String, Result>()

    fun result(root: String): Result? = results[root.trimEnd('/', '\\')]
    fun forget() { results.clear(); ownGames.clear() }

    /** Whether a console's own named folder holds a game, asked once per folder and look. */
    private val ownGames = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    internal fun hasGames(dir: File, system: String): Boolean = ownGames.getOrPut(system + "|" + dir.path) {
        try { if (system == "switch") Build72cRules.switchGameCount(dir) > 0 else RomFolders.gameCount(dir) > 0 } catch (_: Exception) { true }
    }

    /** The folder to use for [system] on [root]: [named] (its own) when it holds a game, else the one found by its files, else [named]. */
    fun orFound(root: String, system: String, named: File?): File? {
        val f = folder(root, system) ?: return named
        return if (named != null && hasGames(named, system)) named else f
    }

    /** The folder with [system]'s games on [root] found by its files, or null (also when the storage hasn't been looked through). */
    fun folder(root: String, system: String): File? = result(root)?.found?.get(system)?.dir?.takeIf { it.isDirectory }

    /**
     * Looks through [root] now and keeps the answer. A look cut off by [limitMs] never replaces a complete one.
     * Returns the answer in use.
     */
    @Synchronized
    fun look(root: File, limitMs: Long = 20_000, maxAgeMs: Long = 0): Result {
        val key = root.path.trimEnd('/', '\\')
        val old = results[key]
        if (old != null && maxAgeMs > 0 && System.currentTimeMillis() - (lookedAt[key] ?: 0L) < maxAgeMs) return old
        val new = scan(root, System.currentTimeMillis() + limitMs)
        lookedAt[key] = System.currentTimeMillis()
        ownGames.clear()
        if (!new.complete && old != null && old.complete) return old
        results[key] = new
        return new
    }

    private val lookedAt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** The walk itself (pure: nothing kept). */
    fun scan(root: File, deadlineMs: Long = Long.MAX_VALUE): Result {
        val t0 = System.currentTimeMillis()
        val hits = HashMap<String, HashMap<File, Int>>() // console -> folder -> games directly in it
        var folders = 0
        var complete = true
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(root to 0)
        while (queue.isNotEmpty()) {
            if (System.currentTimeMillis() > deadlineMs) { complete = false; break }
            val (dir, depth) = queue.removeFirst()
            folders++
            var discs = 0
            for (f in dir.listFiles().orEmpty()) {
                if (RomFolders.hidden(f.name)) continue
                val ext = f.name.substringAfterLast('.', "").lowercase()
                // A known file type is a file: no need to ask the card (slow with thousands of games).
                val system = BY_EXT[ext]
                if (system != null && f.isFile) {
                    if (isGame(f.name, system)) hits.getOrPut(system) { HashMap() }.merge(dir, 1, Int::plus)
                } else if (ext in DISC_EXT && f.isFile) {
                    if (discs++ < DISCS_READ_PER_FOLDER) discSystem(f)?.let { s -> hits.getOrPut(s) { HashMap() }.merge(dir, 1, Int::plus) }
                } else if (depth < MAX_DEPTH && !skipped(f.name) && f.isDirectory) {
                    // A folder named for a console, wherever it is: counted, not walked (it can hold thousands of games).
                    val named = RomFolders.systemOf(f.name)
                    if (named == null) queue.add(f to depth + 1)
                    else f.list().orEmpty().count { counts(it, named) }
                        .takeIf { it > 0 }?.let { n -> hits.getOrPut(named) { HashMap() }.merge(f, n, Int::plus) }
                }
            }
        }
        val found = LinkedHashMap<String, Found>()
        for ((s, byDir) in hits) best(root, byDir)?.let { found[s] = it }
        return Result(found, complete, folders, System.currentTimeMillis() - t0)
    }

    /** Whether a file in a folder named for [system] is a game: Switch by its own types only (Thor: "Switch/Firmware.22.5.0.zip" is none). */
    private fun counts(name: String, system: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return !RomFolders.hidden(name) && (if (system == "switch") BY_EXT[ext] == system else ext in GAME_FILES) && isGame(name, system)
    }

    private fun skipped(name: String): Boolean = name.lowercase() in SKIP || RomFolders.isAppFolder(name) || BiosFolders.isBiosName(name)

    /** Updates and DLC alone aren't games (Eden lists nothing for them). */
    private fun isGame(name: String, system: String): Boolean = system != "switch" || Build72cRules.switchKind(name) == Build72cRules.SwitchKind.GAME

    /**
     * The one folder to give an emulator: the lowest folder holding at least 8 in 10 of the games (games in folders of their own
     * are given as the folder above them), else the folder with the most games directly in it. Never the top of the storage or
     * its Download folder: Android doesn't let an app be given those.
     */
    internal fun best(root: File, byDir: Map<File, Int>): Found? {
        val total = byDir.values.sum()
        val under = HashMap<File, Int>()
        for ((dir, n) in byDir) {
            var d: File? = dir
            while (d != null && d != root) { under.merge(d, n, Int::plus); d = d.parentFile }
        }
        fun allowed(d: File) = d != root && !(d.parentFile == root && d.name.equals("Download", true))
        fun depth(d: File) = generateSequence(d) { it.parentFile }.count()
        // Never a whole games folder (one with folders named for consoles in it) for one console, unless its games lie loose in it.
        fun wholeSet(d: File) = d !in byDir && (RomFolders.isRomsName(d.name) || d.listFiles().orEmpty().any { it.isDirectory && RomFolders.systemOf(it.name) != null })
        val main = under.filter { (d, n) -> allowed(d) && n * 10 >= total * 8 }.keys.sortedByDescending { depth(it) }.firstOrNull { !wholeSet(it) }
        val dir = main ?: byDir.filterKeys { allowed(it) }.maxByOrNull { it.value }?.key ?: return null
        return Found(dir, under[dir] ?: 0)
    }

    /** Which console a disc image is for, read from the disc: GameCube, Wii, PSP, PS2 or Xbox. Null when it can't be told. */
    internal fun discSystem(f: File): String? = try {
        RandomAccessFile(f, "r").use { r ->
            fun at(pos: Long, n: Int): ByteArray? = if (r.length() < pos + n) null else ByteArray(n).also { r.seek(pos); r.readFully(it) }
            fun text(pos: Long, n: Int) = at(pos, n)?.toString(Charsets.ISO_8859_1).orEmpty()
            fun word(pos: Long) = at(pos, 4)?.fold(0L) { a, b -> (a shl 8) or (b.toLong() and 0xFF) } ?: 0L
            // .rvz keeps the disc's first 128 bytes at 0x58; .iso starts with them.
            val head = if (text(0, 3) == "RVZ") 0x58L else 0L
            when {
                word(head + 0x18) == 0x5D1C9EA3L -> "wii"
                word(head + 0x1C) == 0xC2339F3DL -> "gc"
                head != 0L -> null
                text(0x8008, 8) == "PSP GAME" -> "psp"
                // PS1 discs say PLAYSTATION too, but are never bigger than a CD.
                text(0x8008, 11) == "PLAYSTATION" && r.length() > 900_000_000L -> "ps2"
                text(0x10000, 20) == "MICROSOFT*XBOX*MEDIA" -> "xbox"
                else -> null
            }
        }
    } catch (_: Exception) { null }

    /** The log's lines for [root]: every console whose games were found by their files, and whether RGF uses that folder. */
    fun logLines(root: String): List<String> {
        val r = result(root) ?: return emptyList()
        return r.found.entries.sortedBy { it.key }.mapNotNull { (s, f) ->
            val used = RomFolders.findIn(root, s)
            if (used?.absolutePath == f.dir.absolutePath) { if (RomFolders.findNamed(root, s)?.absolutePath == f.dir.absolutePath) null
                else "games by file type: $s ${f.games} in ${f.dir.absolutePath} (used: there are none in its own folder)" }
            else "games by file type: $s ${f.games} in ${f.dir.absolutePath} (not used: ${used?.absolutePath} has games)"
        } + ("games by file type: ${r.folders} folders looked through on $root in ${r.ms} ms" + if (r.complete) "" else ", stopped by the time limit")
    }
}
