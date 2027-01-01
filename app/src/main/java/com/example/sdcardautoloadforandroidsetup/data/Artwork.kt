package com.example.sdcardautoloadforandroidsetup.data

import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream

/*
 * Game artwork, after Set Up and apart from it. The names of every picture in libretro's thumbnail collection come with
 * the app (assets/artwork, made by tools/artindex.js), so finding each game's pictures needs no lookups: only the
 * pictures themselves are downloaded, many at once. Saved where ES-DE keeps its media; nothing already there is replaced.
 */

/** A kind of picture: libretro's folder, its letter in the lists, and ES-DE's media folder. */
enum class ArtType(val letter: Char, val remote: String, val esde: String, val label: String, val typicalBytes: Long) {
    COVER('B', "Named_Boxarts", "covers", "Box art", 500_000),
    SCREEN('S', "Named_Snaps", "screenshots", "Game screens", 16_000),
    TITLE('T', "Named_Titles", "titlescreens", "Title screens", 16_000),
    LOGO('L', "Named_Logos", "marquees", "Logos", 50_000)
}

/** One game on the card: [rel] is its path below the system's folder without the extension, [stem] its name. */
class ArtGame(val rel: String, val stem: String)

/** A picture to fetch and where it goes (without extension). */
class ArtJob(val type: ArtType, val repo: String, val branch: String, val name: String, val dest: File)

object ArtSystems {
    /** System key (as in [RomFolders]) -> libretro collections, the best first. Keys without one aren't covered. */
    val REPOS: Map<String, List<String>> = mapOf(
        "psx" to listOf("Sony_-_PlayStation"), "ps2" to listOf("Sony_-_PlayStation_2"), "ps3" to listOf("Sony_-_PlayStation_3"),
        "psp" to listOf("Sony_-_PlayStation_Portable"), "psvita" to listOf("Sony_-_PlayStation_Vita"),
        "wiiu" to listOf("Nintendo_-_Wii_U"), "wii" to listOf("Nintendo_-_Wii"), "gc" to listOf("Nintendo_-_GameCube"),
        "n64" to listOf("Nintendo_-_Nintendo_64"), "nds" to listOf("Nintendo_-_Nintendo_DS"), "n3ds" to listOf("Nintendo_-_Nintendo_3DS"),
        "snes" to listOf("Nintendo_-_Super_Nintendo_Entertainment_System", "Nintendo_-_Satellaview"),
        "nes" to listOf("Nintendo_-_Nintendo_Entertainment_System", "Nintendo_-_Family_Computer_Disk_System"),
        "fds" to listOf("Nintendo_-_Family_Computer_Disk_System"), "satellaview" to listOf("Nintendo_-_Satellaview"),
        "gba" to listOf("Nintendo_-_Game_Boy_Advance"), "gbc" to listOf("Nintendo_-_Game_Boy_Color", "Nintendo_-_Game_Boy"),
        "gb" to listOf("Nintendo_-_Game_Boy", "Nintendo_-_Game_Boy_Color"),
        "genesis" to listOf("Sega_-_Mega_Drive_-_Genesis"), "segacd" to listOf("Sega_-_Mega-CD_-_Sega_CD"), "sega32x" to listOf("Sega_-_32X"),
        "mastersystem" to listOf("Sega_-_Master_System_-_Mark_III"), "gamegear" to listOf("Sega_-_Game_Gear"), "sg1000" to listOf("Sega_-_SG-1000"),
        "saturn" to listOf("Sega_-_Saturn"), "dreamcast" to listOf("Sega_-_Dreamcast"),
        "naomi" to listOf("Sega_-_Naomi", "Sega_-_Naomi_2", "MAME"), "naomi2" to listOf("Sega_-_Naomi_2", "MAME"), "atomiswave" to listOf("Atomiswave", "MAME"),
        "pcengine" to listOf("NEC_-_PC_Engine_-_TurboGrafx_16", "NEC_-_PC_Engine_SuperGrafx"), "supergrafx" to listOf("NEC_-_PC_Engine_SuperGrafx"),
        "pcenginecd" to listOf("NEC_-_PC_Engine_CD_-_TurboGrafx-CD"), "pcfx" to listOf("NEC_-_PC-FX"), "pc98" to listOf("NEC_-_PC-98"),
        "neogeo" to listOf("FBNeo_-_Arcade_Games", "SNK_-_Neo_Geo", "MAME"), "neogeocd" to listOf("SNK_-_Neo_Geo_CD"),
        "ngp" to listOf("SNK_-_Neo_Geo_Pocket", "SNK_-_Neo_Geo_Pocket_Color"), "ngpc" to listOf("SNK_-_Neo_Geo_Pocket_Color", "SNK_-_Neo_Geo_Pocket"),
        "arcade" to listOf("FBNeo_-_Arcade_Games", "MAME"), "mame" to listOf("MAME", "FBNeo_-_Arcade_Games"),
        "cps1" to listOf("FBNeo_-_Arcade_Games", "MAME"), "cps2" to listOf("FBNeo_-_Arcade_Games", "MAME"), "cps3" to listOf("FBNeo_-_Arcade_Games", "MAME"),
        "virtualboy" to listOf("Nintendo_-_Virtual_Boy"), "wonderswan" to listOf("Bandai_-_WonderSwan", "Bandai_-_WonderSwan_Color"),
        "wonderswancolor" to listOf("Bandai_-_WonderSwan_Color", "Bandai_-_WonderSwan"),
        "atari2600" to listOf("Atari_-_2600"), "atari5200" to listOf("Atari_-_5200"), "atari7800" to listOf("Atari_-_7800"), "lynx" to listOf("Atari_-_Lynx"),
        "jaguar" to listOf("Atari_-_Jaguar"), "atarist" to listOf("Atari_-_ST"), "c64" to listOf("Commodore_-_64"), "amiga" to listOf("Commodore_-_Amiga"),
        "msx" to listOf("Microsoft_-_MSX", "Microsoft_-_MSX2"), "msx2" to listOf("Microsoft_-_MSX2", "Microsoft_-_MSX"),
        "intellivision" to listOf("Mattel_-_Intellivision"), "colecovision" to listOf("Coleco_-_ColecoVision"), "vectrex" to listOf("GCE_-_Vectrex"),
        "odyssey2" to listOf("Magnavox_-_Odyssey2"), "gameandwatch" to listOf("Handheld_Electronic_Game"), "pokemini" to listOf("Nintendo_-_Pokemon_Mini"),
        "supervision" to listOf("Watara_-_Supervision"), "dos" to listOf("DOS"), "scummvm" to listOf("ScummVM"), "zxspectrum" to listOf("Sinclair_-_ZX_Spectrum"),
        "amstradcpc" to listOf("Amstrad_-_CPC"), "x68000" to listOf("Sharp_-_X68000"), "xbox" to listOf("Microsoft_-_Xbox"), "xbox360" to listOf("Microsoft_-_Xbox_360"),
        "3do" to listOf("The_3DO_Company_-_3DO"), "cdimono1" to listOf("Philips_-_CD-i")
    )

    /** Folder names [RomFolders] doesn't list. */
    private val MORE = mapOf("jaguar" to listOf("jaguar", "atarijaguar"), "supergrafx" to listOf("supergrafx", "sgfx"), "colecovision" to listOf("colecovision", "coleco"),
        "cdimono1" to listOf("cdimono1", "cdi"), "amstradcpc" to listOf("amstradcpc", "cpc"), "atarist" to listOf("atarist"), "odyssey2" to listOf("odyssey2", "videopac"),
        "satellaview" to listOf("satellaview", "bsx"), "genesis" to listOf("megadrivejp"), "segacd" to listOf("megacdjp"), "saturn" to listOf("saturnjp"), "sega32x" to listOf("sega32xjp", "sega32xna"),
        "neogeocd" to listOf("neogeocdjp"), "amiga" to listOf("amiga600", "amiga1200", "amigacd32"), "msx2" to listOf("msx2"), "3do" to listOf("3do"))

    /** ES-DE's own system names whose media folder differs from our key. */
    private val ESDE = setOf("megadrive", "genesis", "sfc", "snes", "snesna", "famicom", "nes", "tg16", "pcengine", "tg-cd", "pcenginecd", "megacd", "segacd",
        "fbneo", "fba", "sg-1000", "arcade", "mame", "megadrivejp", "megacdjp", "saturnjp", "sega32xjp", "sega32xna", "neogeocdjp", "amiga600", "amiga1200", "amigacd32", "cdtv", "atarilynx", "atarijaguar", "n3ds", "gc", "psx", "zxspectrum", "msx1", "msx", "sega32x", "pc", "dos", "naomi", "naomi2", "cdimono1", "videopac", "odyssey2")
    /** Where ES-DE's name for a system isn't ours. */
    private val ESDE_FOR = mapOf("lynx" to "atarilynx", "jaguar" to "atarijaguar")

    /** Each entry here is one game, so its files aren't looked through. */
    val ONE_PER_ENTRY = setOf("ps3", "wiiu", "xbox360", "psvita", "scummvm", "dos", "windows")

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    private val byName: Map<String, String> = buildMap {
        for ((k, names) in RomFolders.ALIASES) for (n in names) put(norm(n), k)
        for ((k, names) in MORE) for (n in names) putIfAbsent(norm(n), k)
        for (k in REPOS.keys) putIfAbsent(norm(k), k)
    }

    fun keyFor(folder: String): String? = byName[norm(folder)]

    fun mediaName(folder: String, key: String): String = folder.lowercase().let { if (it in ESDE || it == key) ESDE_FOR[it] ?: it else ESDE_FOR[key] ?: key }
}

/** The artwork folder made when there is none to fill: laid out as an ES-DE folder, so ES-DE and NeoStation read it as it is. */
object ArtFolder {
    /** 76w (owner, 6 Dec): "Game Artwork", laid out like ES-DE (downloaded_media + gamelists); only when ES-DE isn't there. */
    const val NAME = "Game Artwork"
    /** Before 76w: an existing one with pictures is still used (nothing downloaded twice). */
    const val OLD_NAME = "RGF Artwork"
    const val MEDIA = "downloaded_media"

    fun media(cardRoot: File) = File(cardRoot, "$NAME/$MEDIA")

    /** The artwork root on [cardRoot] that holds pictures already (new name first, then the old one), or null. */
    fun existing(cardRoot: File): File? = listOf(NAME, OLD_NAME).map { File(cardRoot, it) }.firstOrNull { hasPictures(File(it, MEDIA)) }

    /**
     * Where pictures go in a folder the user [chose]: its downloaded_media, as in an ES-DE folder (RetroHrai and NeoStation
     * find nothing without that layer), unless it is such a folder itself or already has pictures in it.
     */
    fun inside(chosen: File): File = when {
        chosen.name.equals(MEDIA, true) -> chosen
        File(chosen, MEDIA).isDirectory -> File(chosen, MEDIA)
        hasPictures(chosen) -> chosen
        else -> File(chosen, MEDIA)
    }

    /** Makes it ("gamelists" beside the pictures is how NeoStation knows an ES-DE folder) and says what it is for. */
    fun make(root: File) {
        File(root, "gamelists").mkdirs()
        File(root, MEDIA).mkdirs()
        val note = File(root, "READ ME.txt")
        if (!note.exists()) note.writeText("Game pictures from RGF Setup, laid out like ES-DE's own media folder: $MEDIA/<system>/covers, screenshots, titlescreens, marquees (logos).\n\n" +
            "Leave it here and point ES-DE at $MEDIA (RGF Setup does that: Game artwork > Connect your front ends),\n" +
            "or copy what is inside $MEDIA into ES-DE's own $MEDIA folder and let the folders merge. Don't replace that folder: it may hold videos and pictures you already have.\n\n" +
            "Pictures belong to games by file name, so a game that is renamed needs its picture fetched again.\n")
    }

    fun hasPictures(dir: File): Boolean = try { dir.walkTopDown().maxDepth(4).any { it.isFile && it.extension.lowercase() in ArtFetcher.EXTENSIONS } } catch (_: Exception) { false }

    /** Our system key -> Cannoli's folder in its Art folder (its own list, 1.9.1). */
    val CANNOLI: Map<String, String> = mapOf("psx" to "PS", "ps2" to "PS2", "ps3" to "PS3", "psp" to "PSP", "psvita" to "PSVITA", "switch" to "NSW", "wiiu" to "WIIU", "wii" to "WII",
        "gc" to "GC", "n64" to "N64", "nds" to "NDS", "n3ds" to "3DS", "snes" to "SNES", "nes" to "NES", "fds" to "FDS", "gba" to "GBA", "gbc" to "GBC", "gb" to "GB", "genesis" to "MD",
        "segacd" to "SEGACD", "sega32x" to "32X", "mastersystem" to "SMS", "gamegear" to "GG", "sg1000" to "SG1000", "saturn" to "SATURN", "dreamcast" to "DC", "pcengine" to "PCE",
        "supergrafx" to "SUPERGRAFX", "pcfx" to "PCFX", "neogeo" to "NEOGEO", "ngp" to "NGP", "ngpc" to "NGPC", "arcade" to "FBN", "mame" to "MAME", "virtualboy" to "VIRTUALBOY",
        "wonderswan" to "WS", "wonderswancolor" to "WSC", "atari2600" to "ATARI2600", "atari5200" to "ATARI5200", "atari7800" to "ATARI7800", "lynx" to "LYNX", "jaguar" to "JAGUAR",
        "intellivision" to "INTELLIVISION", "colecovision" to "COLECOVISION", "vectrex" to "VECTREX", "pokemini" to "POKEMINI", "dos" to "DOS", "scummvm" to "SCUMMVM", "amiga" to "AMIGA", "windows" to "PC")

    /** The pictures Cannoli doesn't have yet (from, to): it wants Art/SYSTEM/<game's file name>, with no folders below that. */
    fun forCannoli(media: File, art: File, systems: Map<String, String>): List<Pair<File, File>> {
        val out = ArrayList<Pair<File, File>>()
        for ((mediaName, key) in systems) {
            val tag = CANNOLI[key] ?: continue
            val covers = File(media, "$mediaName/covers").takeIf { it.isDirectory } ?: continue
            val to = File(art, tag)
            val there = to.list().orEmpty().map { it.substringBeforeLast('.').lowercase() }.toHashSet()
            for (f in covers.walkTopDown()) if (f.isFile && f.extension.lowercase() in ArtFetcher.EXTENSIONS && there.add(f.nameWithoutExtension.lowercase())) out += f to File(to, f.name)
        }
        return out
    }
}

/** Finds the games in one system's folder. */
object ArtScan {
    private val NOT_GAMES = setOf("txt", "xml", "dat", "nfo", "pdf", "png", "jpg", "jpeg", "webp", "gif", "bmp", "mp4", "mkv", "avi", "mp3", "ogg", "wav", "flac",
        "srm", "sav", "state", "bak", "db", "ini", "cfg", "json", "html", "htm", "url", "sbi", "md5", "sfv", "log", "cht", "keys", "part", "tmp", "sub", "ips", "bps", "ups",
        "xdelta", "ppf", "dsv", "auto", "lnk", "nomedia", "opt", "doc", "docx", "rtf", "bat", "ds_store", "apk",
        "eep", "mpk", "fla", "sra", "nvmem", "nvmem2", "nv", "hi", "qcow2", "lst", "mcr", "mcd", "ps2", "gci", "rtc", "oops", "cue~", "dsk~", "rgfpart")
    private val NOT_DIRS = Regex("(?i)^(\\..*|media|images?|videos?|manuals?|saves?|states?|bios|textures?|downloaded_.*|snaps?|box.?art|covers?|screenshots?|titles?|logos?|marquees?|cheats?|artwork|clrmamepro|diff|hi|nvram|samples|memcards?|savedata|ppsspp_state|xbox-emulator-files|firmware|mods|music|updates?|dlcs?|system volume information)$")

    private val GAME_DIRS = setOf("m3u", "cue", "chd", "gdi", "ps3", "ccd")
    private val PARTS = setOf("bin", "img", "raw", "iso", "mdf", "wav")

    /** [stop] is looked at between folders. */
    fun games(dir: File, key: String, stop: () -> Boolean = { false }): List<ArtGame> {
        val out = LinkedHashMap<String, ArtGame>()
        fun add(rel: String) {
            val last = rel.substringAfterLast('/')
            // Title/EBOOT.PBP is called after its folder; "Game.nkit" is Game.
            val name = if (last.equals("eboot", true) && '/' in rel) rel.substringBeforeLast('/').substringAfterLast('/') else last.replace(Regex("(?i)\\.(nkit|xiso)$"), "")
            out.putIfAbsent(rel.lowercase(), ArtGame(rel, name))
        }
        fun stem(name: String) = name.substringBeforeLast('.').ifEmpty { name }
        fun walk(d: File, prefix: String, depth: Int) {
            if (stop()) return
            val all = d.listFiles() ?: return
            val ext = all.filter { it.isFile }.groupBy { it.extension.lowercase() }
            // A disc's tracks belong to its .cue; a .bin or .iso with no such file is a game of its own.
            val sheets = listOf("cue", "ccd", "gdi", "mds").flatMap { e -> ext[e].orEmpty().map { it.nameWithoutExtension.lowercase() } }
            val gdi = "gdi" in ext
            for (f in all.sortedBy { it.name.lowercase() }) {
                val name = f.name
                if (name.startsWith(".") || name.startsWith("$")) continue
                if (f.isDirectory) {
                    if (NOT_DIRS.matches(name)) continue
                    // "Game.m3u" as a folder is one game to ES-DE.
                    if (f.extension.lowercase() in GAME_DIRS) add(prefix + stem(name))
                    else if (key in ArtSystems.ONE_PER_ENTRY) add(prefix + if (name.substringAfterLast('.', "").length in 2..8 && ' ' !in name.substringAfterLast('.')) stem(name) else name)
                    else if (depth < 3) walk(f, "$prefix$name/", depth + 1)
                    continue
                }
                val e = f.extension.lowercase()
                if (e.isEmpty() && key !in ArtSystems.ONE_PER_ENTRY || e in NOT_GAMES || e.startsWith("state")) continue
                if (e in PARTS && sheets.isNotEmpty() && (gdi || stem(name).lowercase().let { s -> sheets.any { s.startsWith(it) } })) continue
                // Text files that call themselves markdown: a Mega Drive game is never that small a name.
                if (e == "md" && (key != "genesis" || stem(name).lowercase() in setOf("readme", "changelog", "license"))) continue
                add(prefix + stem(name))
            }
        }
        walk(dir, "", 0)
        return out.values.toList()
    }
}

/** libretro's names for one collection, and which picture each has. */
class ArtIndex(val repo: String, val branch: String, private val names: Array<String>, private val marks: Array<String>, private val codes: Map<String, String>) {

    private val byFull = HashMap<String, Int>(names.size * 2)
    private val byTitle = HashMap<String, MutableList<Int>>(names.size * 2)

    init {
        names.forEachIndexed { i, n ->
            byFull.putIfAbsent(ArtNames.full(n), i)
            for (t in ArtNames.titles(n)) byTitle.getOrPut(t) { ArrayList(2) }.let { if (it.lastOrNull() != i) it.add(i) }
        }
    }

    /** The picture's own file name for row [i], or null if it has none of this kind. */
    private fun picture(i: Int, type: ArtType): String? {
        for (m in marks[i].split('\t')) {
            val letters = m.substringBefore('=')
            if (type.letter in letters) return if ('=' in m) m.substringAfter('=') else names[i]
        }
        return null
    }

    /** The rows that are this game, the best first. Never a guess: the whole title has to agree. */
    fun rows(stem: String): List<Int> {
        val out = LinkedHashSet<Int>()
        fun look(name: String) {
            byFull[ArtNames.full(name)]?.let(out::add)
            for (t in ArtNames.titles(name)) byTitle[t]?.sortedBy { ArtNames.distance(name, names[it]) }?.let(out::addAll)
        }
        codes[stem.lowercase()]?.let(::look)
        for (n in ArtNames.spellings(stem)) { if (out.isNotEmpty()) break; look(n) }
        return out.toList()
    }

    fun find(stem: String, type: ArtType): String? = rows(stem).firstNotNullOfOrNull { picture(it, type) }

    /** Like [find] for several kinds at once. */
    fun findAll(stem: String, types: Collection<ArtType>): Map<ArtType, String> {
        val r = rows(stem)
        return types.mapNotNull { t -> r.firstNotNullOfOrNull { picture(it, t) }?.let { t to it } }.toMap()
    }

    companion object {
        /** [open] gives an asset's bytes, or null if there is none. */
        fun load(repo: String, open: (String) -> InputStream?): ArtIndex? = load(repo, null, open)

        /** [games]: only the rows any of these could be are kept (a list can have 119,000, the card a few hundred games). */
        fun load(repo: String, games: Collection<String>?, open: (String) -> InputStream?): ArtIndex? {
            fun lines(name: String): BufferedReader? = open(name)?.let { GZIPInputStream(it).bufferedReader() }
            val names = ArrayList<String>(); val marks = ArrayList<String>()
            val codes = HashMap<String, String>()
            lines("$repo.codes.bin")?.use { r -> r.forEachLine { l -> val t = l.indexOf('\t'); if (t > 0) codes[l.substring(0, t)] = l.substring(t + 1) } }
            val want = games?.let { g ->
                val keys = HashSet<String>(g.size * 4)
                for (s in g) for (n in ArtNames.spellings(s) + listOfNotNull(codes[s.lowercase()])) { keys += ArtNames.full(n); keys += ArtNames.titles(n) }
                keys
            }
            var branch = "master"
            lines("$repo.bin")?.use { r ->
                branch = r.readLine().split('\t')[1]
                val lines = r.readLines()
                fun wanted(l: String): Boolean {
                    val t = l.indexOf('\t')
                    if (t <= 0) return false
                    val n = l.substring(0, t)
                    return want == null || ArtNames.full(n) in want || ArtNames.titles(n).any { it in want }
                }
                // On all cores: the longest list took half a minute on one.
                for (l in if (want == null) lines.filter(::wanted) else lines.parallelStream().filter(::wanted).collect(java.util.stream.Collectors.toList())) {
                    val t = l.indexOf('\t')
                    names.add(l.substring(0, t)); marks.add(l.substring(t + 1))
                }
            } ?: return null
            return ArtIndex(repo, branch, names.toTypedArray(), marks.toTypedArray(), codes)
        }
    }
}

/** How two spellings of a game's name are compared. */
object ArtNames {
    private val TAG = Regex("[\\(\\[\\{][^\\)\\]\\}]*[\\)\\]\\}]")
    private val ROMAN = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "xi" to "11", "xii" to "12", "xiii" to "13", "xiv" to "14", "xv" to "15")
    private val ARTICLE = setOf("the", "a", "an")
    private val MARKS = Regex("\\p{Mn}+")
    private val UNFINISHED = Regex("(?i)\\b(beta|proto|prototype|demo|sample|kiosk|pirate|unl|hack|aftermarket|bootleg|program|debug|alt)\\b")
    private val REGIONS = listOf("usa", "world", "europe", "australia", "japan")
    private val SHORT = mapOf("u" to "usa", "us" to "usa", "e" to "europe", "eu" to "europe", "j" to "japan", "jp" to "japan", "w" to "world", "ue" to "usa", "ju" to "usa", "jue" to "world", "jpn" to "japan", "eur" to "europe", "en" to "usa")

    private fun fold(s: String): String {
        val plain = if (s.all { it.code < 128 }) s else Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "")
        return plain.lowercase()
    }

    /** The whole name, tags too, without case, punctuation and spaces. */
    fun full(name: String): String {
        val f = fold(name)
        val b = StringBuilder(f.length)
        for (c in f) if (c.isLetterOrDigit()) b.append(c)
        return b.toString()
    }

    /** The lower-case words: apostrophes and full stops join, "&" is "and", anything else parts them. */
    private fun split(s: String): List<String> {
        val out = ArrayList<String>(8)
        val b = StringBuilder()
        fun end() { if (b.isNotEmpty()) { out += b.toString(); b.setLength(0) } }
        for (c in fold(s)) when {
            c.isLetterOrDigit() -> b.append(c)
            c == '\'' || c == '\u2019' || c == '.' -> {}
            c == '&' -> { end(); out += "and" }
            else -> end()
        }
        end()
        return out
    }

    /** [name] without its (tags) and [tags]. */
    private fun bare(name: String): String {
        val b = StringBuilder(name.length)
        var depth = 0
        for (c in name) when {
            c == '(' || c == '[' || c == '{' -> depth++
            (c == ')' || c == ']' || c == '}') && depth > 0 -> { depth--; b.append(' ') }
            depth == 0 -> b.append(c)
        }
        // A bracket that never closes is part of the title.
        return if (depth == 0) b.toString() else name
    }

    private fun words(s: String): String = split(s).let { w ->
        // "Legend of Zelda, The" and "The Legend of Zelda" are one title; so are "and" and "&" (libretro's "_").
        w.filter { it !in ARTICLE && it != "and" }.ifEmpty { w }.joinToString("") { ROMAN[it] ?: it }
    }

    /** The title in every form it may be looked up by: without tags, and each half of "One ~ Two". */
    fun titles(name: String): List<String> {
        val bare = bare(name).trim()
        val whole = words(bare)
        if (whole.isEmpty()) return emptyList()
        if (" ~ " !in bare && " _ " !in bare && " / " !in bare) return listOf(whole)
        // Two words at least: "Crash" must not be found in "Rush & Crash".
        val halves = bare.split(" ~ ", " _ ", " / ").filter { it.trim().contains(' ') }.map(::words).filter { it.length > 3 }
        return (listOf(whole) + halves).distinct()
    }

    /** "0123 - Game" (numbered sets), without the number. */
    private val NUMBERED = Regex("^\\d{3,4}\\s*[-_.]\\s*(.+)$")
    private val TAIL = Regex("(?i)[\\s_]*[-,]?[\\s_]*(\\bv\\d+(\\.\\d+)+\\b.*|[\\s_(]\\(?(disc|disk|cd|side|part)[\\s_]*[0-9a-d]\\b.*)$")
    private val V = Regex("\\b5\\b"); private val X = Regex("\\b10\\b")

    /** The ways to look [name] up, the surest first; a later one only counts if the ones before found nothing. */
    fun spellings(name: String): List<String> {
        val spaced = name.replace('_', ' ')
        val first = listOfNotNull(name, NUMBERED.find(spaced)?.groupValues?.get(1))
        val cut = (first + spaced).map { it.replace(TAIL, "").trim() }.filter { it.length > 2 }
        val roman = (first + spaced + cut).map { it.replace(V, "V").replace(X, "X") }
        return (first + cut + roman).distinct()
    }

    private fun tags(name: String): Set<String> = TAG.findAll(name).flatMap { it.value.drop(1).dropLast(1).lowercase().split(',', ' ') }
        .map { it.trim() }.filter { it.isNotEmpty() }.map { SHORT[it] ?: it }.toSet()

    /** How far apart two names of the same title are: the file's own region and version first, finished games before others. */
    fun distance(file: String, candidate: String): Int {
        val f = tags(file); val c = tags(candidate)
        var d = 0
        val fr = REGIONS.filter { it in f }; val cr = REGIONS.filter { it in c }
        if (fr.isNotEmpty() && fr.none { it in cr }) d += 40
        if (!UNFINISHED.containsMatchIn(file) && TAG.findAll(candidate).any { UNFINISHED.containsMatchIn(it.value) }) d += 200
        if (words(bare(file)) != words(bare(candidate))) d += 20
        d += cr.minOfOrNull { REGIONS.indexOf(it) } ?: 3
        d += 2 * (c - f).size.coerceAtMost(5)
        return d
    }
}

/** Downloads pictures, many at once. */
class ArtFetcher(private val threads: Int = 16, private val stop: () -> Boolean, private val shrink: ((ArtJob, ByteArray) -> Pair<ByteArray, String>)?) {

    class Progress(val done: Int, val total: Int, val got: Int, val failed: Int, val bytes: Long, val label: String)

    val already = AtomicInteger(); val got = AtomicInteger(); val failed = AtomicInteger(); val missing = AtomicInteger(); val bytes = AtomicLong(); val written = AtomicLong()
    private val mirrorUntil = AtomicLong()
    private val inARow = AtomicInteger()
    private val unsaved = AtomicInteger()
    @Volatile var whyStopped: String = ""
        private set
    /** Names in the lists that gave no picture (libretro's names, not the user's). */
    val gone: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    val errors: MutableMap<String, Int> = java.util.concurrent.ConcurrentHashMap()

    /** Blocks until all are done, the user stops it, or the connection is gone. */
    fun run(jobs: List<ArtJob>, label: (ArtJob) -> String, progress: (Progress) -> Unit) {
        val next = AtomicInteger()
        val pool = List(threads.coerceAtMost(jobs.size.coerceAtLeast(1))) {
            Thread {
                while (!stop() && whyStopped.isEmpty()) {
                    val i = next.getAndIncrement()
                    if (i >= jobs.size) break
                    val j = jobs[i]
                    try { one(j) } catch (e: Throwable) {
                        if (stop()) break // cut short by the user, not a failure
                        failed.incrementAndGet()
                        errors.merge(e.message?.take(60) ?: e.javaClass.simpleName, 1, Int::plus)
                        if (inARow.incrementAndGet() >= 60) whyStopped = "60 downloads failed in a row (${e.message ?: e.javaClass.simpleName}). Check the Wi-Fi, then press Get again: it carries on where it stopped"
                    }
                    if (i % 5 == 0 || i == jobs.size - 1) progress(Progress(already.get() + got.get() + failed.get() + missing.get(), jobs.size, got.get(), failed.get(), bytes.get(), label(j)))
                }
            }.apply { name = "art-$it"; isDaemon = true; start() }
        }
        pool.forEach { it.join() }
    }

    private fun one(j: ArtJob) {
        if (exists(j.dest)) { already.incrementAndGet(); return }
        val b = fetch(j) ?: run { missing.incrementAndGet(); if (gone.size < 20) gone += "${j.repo}/${j.type.remote}/${j.name}"; return }
        bytes.addAndGet(b.size.toLong())
        val (data, ext) = shrink?.invoke(j, b) ?: (b to "png")
        val out = File(j.dest.path + ".$ext")
        out.parentFile?.mkdirs()
        // Not named after the game: a long name with more on the end may be too long to save.
        val part = File(out.parentFile, Thread.currentThread().name + PART)
        try {
            part.writeBytes(data)
            if (out.exists()) return
            if (!part.renameTo(out)) throw java.io.IOException("couldn't save a picture")
        } catch (e: java.io.IOException) {
            if (e.message?.contains("ENOSPC") == true || e.message?.contains("No space") == true) whyStopped = "the card is full"
            else if (unsaved.incrementAndGet() >= 8) whyStopped = "pictures can't be saved to ${j.dest.parentFile?.parentFile?.parent}. Check the card"
            throw e
        } finally { if (part.exists()) part.delete() }
        inARow.set(0)
        unsaved.set(0)
        written.addAndGet(data.size.toLong())
        got.incrementAndGet()
    }

    /** The picture's bytes, or null if it isn't there any more. */
    private fun fetch(j: ArtJob, pointed: Boolean = false): ByteArray? {
        var last: Exception? = null
        for (attempt in 0 until 4) {
            if (stop()) throw java.io.IOException("stopped")
            val mirror = System.currentTimeMillis() < mirrorUntil.get() || attempt == 2
            val c = URL(url(j, mirror)).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 15_000; c.readTimeout = 20_000
                c.setRequestProperty("User-Agent", "RGFSetup")
                when (val code = c.responseCode) {
                    200 -> {
                        val b = c.inputStream.use { it.readBytes() }
                        if (b.size > 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte()) return b
                        if (b.size > 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()) return b
                        // A pointer saved as text ("Klax (World).png"): the picture is under that name.
                        if (!pointed && b.size in 5..300) {
                            val to = String(b).trim().substringAfterLast('/')
                            if (to.endsWith(".png", true)) return fetch(ArtJob(j.type, j.repo, j.branch, to.dropLast(4), j.dest), true)
                        }
                        return null
                    }
                    404 -> { c.errorStream?.use { it.readBytes() }; return null }
                    429, 403 -> {
                        // Asked to slow down: use the mirror for a while, and pause.
                        c.errorStream?.use { it.readBytes() }
                        last = java.io.IOException("busy ($code)")
                        val wait = c.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: 0
                        if (!mirror) mirrorUntil.set(System.currentTimeMillis() + maxOf(10 * 60L, wait) * 1_000)
                        else Thread.sleep((wait.coerceIn(0, 60) * 1_000).coerceAtLeast(3_000L * (attempt + 1)))
                    }
                    else -> { c.errorStream?.use { it.readBytes() }; last = java.io.IOException("answer $code"); Thread.sleep(700L * (attempt + 1)) }
                }
            } catch (e: java.io.IOException) {
                last = e
                try { c.disconnect() } catch (_: Exception) {}
                Thread.sleep(700L * (attempt + 1))
            }
        }
        throw last ?: java.io.IOException("no answer")
    }

    companion object {
        private const val PART = ".rgfpart"

        /** Half-written files of a run that was cut off. Only ours ("art-3.rgfpart"). */
        fun cleanUp(dest: File) {
            try { dest.walkTopDown().filter { it.isFile && Regex("art-\\d+\\.rgfpart").matches(it.name) }.forEach { it.delete() } } catch (_: Exception) {}
        }

        val EXTENSIONS = listOf("png", "jpg", "jpeg", "webp")

        fun exists(dest: File): Boolean = EXTENSIONS.any { File(dest.path + ".$it").exists() }

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

        /** libretro's GitHub copy, or jsDelivr's mirror of it. (thumbnails.libretro.com had nothing on 26 Nov 2026.) */
        fun url(j: ArtJob, mirror: Boolean): String =
            (if (mirror) "https://cdn.jsdelivr.net/gh/libretro-thumbnails/${enc(j.repo)}@${j.branch}/" else "https://raw.githubusercontent.com/libretro-thumbnails/${enc(j.repo)}/${j.branch}/") +
                j.type.remote + "/" + enc(j.name) + ".png"
    }
}
