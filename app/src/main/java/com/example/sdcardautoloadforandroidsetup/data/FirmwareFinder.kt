package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Finds keys and firmware anywhere on the card by name, so the user can point each emulator
 * at them wherever they already keep them (e.g. Switch/prod.keys, bios/Ps3/PS3UPDAT.PUP).
 *
 * Manual steps in the manifest use `{{FOUND:<key>}}` placeholders, filled in by [fill].
 */
object FirmwareFinder {

    /** Placeholder key -> how to recognise the file. */
    private val RULES: List<Pair<String, (File) -> Boolean>> = listOf(
        "prod.keys" to { f -> f.isFile && f.name.equals("prod.keys", true) },
        "title.keys" to { f -> f.isFile && f.name.equals("title.keys", true) },
        "switch_firmware" to ::isSwitchFirmware,
        "PS3UPDAT.PUP" to { f -> f.isFile && f.name.equals("PS3UPDAT.PUP", true) },
        "PSVUPDAT.PUP" to { f -> f.isFile && f.name.equals("PSVUPDAT.PUP", true) },
        "PSP2UPDAT.PUP" to { f -> f.isFile && f.name.equals("PSP2UPDAT.PUP", true) },
        // 1.0.1 (owner, 1 Dec): the user's own PICO-8 Raspberry Pi zip (pico-8_0.2.7a6_raspi.zip), picked in the PICO-8 app.
        PICO8_ZIP to { f -> f.isFile && Regex("(?i)^pico-?8_.*_raspi\\.zip$").matches(f.name) },
        LOSSLESS to { f -> f.isFile && f.name.equals(LOSSLESS, true) && isLossless(f) }
    )

    /**
     * 31 Dec 2026 (owner): Lossless.dll from the user's own copy of Lossless Scaling (Steam), for frame generation (LSFG). Chosen once,
     * given to every ticked emulator that can use it. RGF Setup never supplies or downloads it, and never turns frame generation on.
     */
    const val LOSSLESS = "Lossless.dll"

    /** A Windows library of a believable size (3.x is about 6 MB): not an empty file, a text file or the small LosslessScaling.dll. */
    fun isLossless(f: File): Boolean = try {
        f.length() in 1_000_000L..64_000_000L && f.inputStream().use { it.read() == 'M'.code && it.read() == 'Z'.code }
    } catch (_: Exception) { false }

    /** The PICO-8 Raspberry Pi zip's key. */
    const val PICO8_ZIP = "pico-8_raspi.zip"

    private val VERSION = Regex("""(?<!\d)(\d{1,2})\.(\d{1,2})\.(\d{1,2})(?!\d)""")

    /** The version in a file name ("Firmware 22.5.0.zip"), or null. */
    fun versionOf(name: String): List<Int>? = VERSION.find(name)?.destructured?.toList()?.map { it.toInt() }

    /** A zip or folder of .nca files, named for firmware or for its version ("22.5.0.zip"). */
    fun isSwitchFirmware(f: File): Boolean {
        if (!f.name.contains("firmware", true) && versionOf(f.name) == null) return false
        if (f.isDirectory) return f.listFiles()?.any { it.extension.equals("nca", true) } == true
        return f.isFile && f.extension.equals("zip", true) && zipHasNca(f)
    }

    private fun zipHasNca(f: File): Boolean = try {
        java.util.zip.ZipFile(f).use { z -> z.entries().asSequence().any { it.name.endsWith(".nca", true) } }
    } catch (_: Exception) { false }

    /** Newest version first; names without one last (a stable sort, so the order found is kept). */
    fun newestFirst(files: List<File>): List<File> = files.sortedWith { a, b ->
        val x = versionOf(a.name); val y = versionOf(b.name)
        when {
            x == null && y == null -> 0
            x == null -> 1
            y == null -> -1
            else -> (0..2).map { y[it].compareTo(x[it]) }.firstOrNull { it != 0 } ?: 0
        }
    }

    /**
     * RG DS check (1 Dec): the card held an old 19.0.1 prod.keys (master keys up to 0x12) beside a newer one (up to 0x15), and
     * RGF took the first found, so Eden couldn't list games needing key generation 0x15. Keys are now ranked: the highest
     * master_key_XX first, then the newest version in the file's path; title.keys: the biggest file first.
     */
    fun masterKeyLevel(text: String): Int =
        Regex("""(?im)^\s*master_key_([0-9a-f]{2})\s*=\s*[0-9a-f]{32}""").findAll(text).maxOfOrNull { it.groupValues[1].toInt(16) } ?: -1

    fun pathVersion(f: File): List<Int> = generateSequence(f) { it.parentFile }.mapNotNull { versionOf(it.name) }.firstOrNull() ?: listOf(-1, -1, -1)

    fun bestKeysFirst(files: List<File>, level: (File) -> Int = { k -> try { masterKeyLevel(k.readText()) } catch (_: Exception) { -1 } }): List<File> {
        val lv = files.associateWith(level)
        return files.sortedWith(compareByDescending<File> { lv[it] ?: -1 }
            .thenComparator { a, b -> val x = pathVersion(a); val y = pathVersion(b); (0..2).map { y[it].compareTo(x[it]) }.firstOrNull { it != 0 } ?: 0 })
    }

    private fun ranked(k: String, v: List<File>): List<File> = when (k) {
        "switch_firmware" -> newestFirst(v)
        "prod.keys" -> bestKeysFirst(v)
        "title.keys" -> v.sortedByDescending { it.length() }
        LOSSLESS -> v.sortedByDescending { hasReadyShaders(it) } // one the emulators can use first
        else -> v
    }

    /** Said for a Lossless.dll without the shaders the emulators read (3.3): when it is picked, and when it is the only one. */
    const val LOSSLESS_OLD = "this app can't use your version of Lossless.dll yet. Try version 3.2.2"

    /**
     * The emulators that read Lossless.dll from their own data folder (files/lossless/Lossless.dll; read from their source, 31 Dec 2026),
     * package to name. The Eden family has it only in newer builds: their config.ini then has a frame_gen line ([losslessReady]).
     */
    val LOSSLESS_BY_FILE: Map<String, String> = linkedMapOf("dev.eden.eden_emulator" to "Eden", PackExtras.EDEN_NIGHTLY to "Eden Nightly",
        "dev.igawa6.edenduo" to "Eden Duo", "dev.lemon.lemon_emulator" to "Lemon", DualScreenApps.CEMU_PLUS to "Cemu Plus")

    /** They keep it inside the app: the user picks it there, told once. */
    val LOSSLESS_BY_HAND: List<String> = listOf("com.armsx2", PackExtras.ARMSX2_NIGHTLY, "com.armsx3")

    /** Whether this build of [pkg] can use the file: Cemu Plus always, the Eden family when [config] (its config.ini) knows frame_gen. */
    fun losslessReady(pkg: String, config: String): Boolean =
        pkg == DualScreenApps.CEMU_PLUS || Regex("(?m)^frame_gen(\\\\default)?=").containsMatchIn(config)

    /**
     * Whether [f] holds the ready-made (SPIR-V) frame generation shaders that [LOSSLESS_BY_FILE]'s emulators read: resources 329 to 351
     * (280 to 302, plus 49; from their source). Lossless Scaling 3.3 (Dec 2026) has none of them, and Eden Nightly 6411ced and
     * Cemu Plus 0.4.1 turned that file down on the Thor. 360 Bones 1.2 says "Ready" to it but then can't start frame generation ("shader 304
     * is not what's expected"; Duo, 1 Jan 2027). With 3.2.2 it does: Need for Speed went from 30 to 60.
     */
    fun hasReadyShaders(f: File): Boolean = try {
        java.io.RandomAccessFile(f, "r").use { r ->
            fun u16(at: Long): Int { r.seek(at); val a = r.read(); val b = r.read(); return if (a < 0 || b < 0) 0 else a or (b shl 8) }
            fun u32(at: Long): Long = u16(at).toLong() or (u16(at + 2).toLong() shl 16)
            val pe = u32(60); val sections = u16(pe + 6); val opt = pe + 24; val table = opt + u16(pe + 20)
            fun place(rva: Long): Long {
                for (i in 0 until minOf(sections, 96)) { val s = table + 40L * i; val start = u32(s + 12); if (rva >= start && rva < start + u32(s + 8)) return rva - start + u32(s + 20) }
                return -1
            }
            val base = place(u32(opt + (if (u16(opt) == 0x20B) 112 else 96) + 16))
            fun entries(at: Long): List<Pair<Long, Long>> = (0 until minOf(u16(at + 12) + u16(at + 14), 4096)).map { u32(at + 16 + 8L * it) to (u32(at + 20 + 8L * it) and 0x7fffffff) }
            val data = if (base < 0) null else entries(base).firstOrNull { it.first == 10L }?.let { entries(base + it.second).toMap() }
            data != null && (329L..351L).all { id ->
                val leaf = data[id]?.let { entries(base + it).firstOrNull()?.second }
                val at = if (leaf == null) -1 else place(u32(base + leaf))
                at >= 0 && u32(at) == 0x07230203L
            }
        }
    } catch (_: Exception) { false }

    /** Folder then file: each belongs to the app ([owners] = the app's own folder, the folder, the file) or is open to all ([modes], as in 2777 and 666). */
    fun appCanRead(modes: List<String>, owners: List<String>): Boolean {
        if (modes.size != 2 || owners.size != 3) return false
        fun others(i: Int, need: Int) = ((modes[i].last() - '0') and need) == need
        return (owners[1] == owners[0] || others(0, 5)) && (owners[2] == owners[0] || others(1, 4))
    }

    /** The emulators RGF Setup gives Lossless.dll to. */
    val LOSSLESS_APPS: List<String> = LOSSLESS_BY_FILE.keys.toList() + TapScripts.BONES

    /** Which keys and firmware each emulator uses (package -> keys of [LABELS]). */
    val NEEDS: Map<String, List<String>> = mapOf(
        "dev.eden.eden_emulator" to listOf("prod.keys", "title.keys", "switch_firmware"),
        PackExtras.EDEN_NIGHTLY to listOf("prod.keys", "title.keys", "switch_firmware"),
        "dev.igawa6.edenduo" to listOf("prod.keys", "title.keys", "switch_firmware"), "dev.lemon.lemon_emulator" to listOf("prod.keys", "title.keys", "switch_firmware"),
        "org.citron.citron_emu" to listOf("prod.keys", "title.keys", "switch_firmware"),
        "dev.nxnative.android.peanuts" to listOf("prod.keys", "switch_firmware"), // 76y23 (owner, 11 Dec): the same keys and firmware the user confirmed for Eden, asked once
        "org.vita3k.emulator" to listOf("PSVUPDAT.PUP", "PSP2UPDAT.PUP"),
        "aenu.aps3e" to listOf("PS3UPDAT.PUP"), "net.rpcsx" to listOf("PS3UPDAT.PUP"), // 72c: RPCSX firmware route
        "com.armsx3" to listOf("PS3UPDAT.PUP"),
        "io.wip.pico8" to listOf(PICO8_ZIP)
    ).let { m -> m + LOSSLESS_APPS.associateWith { m[it].orEmpty() + LOSSLESS } }

    /**
     * Why [f] can't be used for [key], or null. Owner (test 68): keys and firmware are taken from anywhere (the card,
     * internal Download or bios, a file the user picks); a PS3/Vita file that isn't on the card is copied to the card's
     * bios folder before an emulator's picker needs it ([toCard]), never moved.
     */
    @Suppress("UNUSED_PARAMETER")
    fun problem(key: String, f: File, sdRoot: File?): String? = when {
        !f.exists() -> "that file can't be read"
        key == "switch_firmware" -> if (f.isDirectory || f.extension.equals("zip", true) && zipHasNca(f)) null else "that isn't a Switch firmware zip"
        key.endsWith(".keys") -> if (f.extension.equals("keys", true)) null else "that isn't a .keys file"
        key == LOSSLESS -> if (!isLossless(f)) "that isn't Lossless.dll from Lossless Scaling" else if (!hasReadyShaders(f)) LOSSLESS_OLD else null // RG 47G1, 1 Jan 2027: 3.3 was taken, then skipped without a word
        key == PICO8_ZIP -> if (f.extension.equals("zip", true)) null else "that isn't the PICO-8 Raspberry Pi zip"
        !f.extension.equals("pup", true) -> "that isn't a .PUP file"
        else -> null
    }

    /** Internal storage, also looked through (Portal test 61: the PUP files were only in Download). Tests may change it. */
    @Volatile var internalRoots: List<File> = listOf(File("/storage/emulated/0"))

    /** Keys whose file an emulator picks inside its own picker, from the card. */
    val PICKED_ON_CARD = setOf("PS3UPDAT.PUP", "PSVUPDAT.PUP", "PSP2UPDAT.PUP", PICO8_ZIP, LOSSLESS)

    /** Why the last [toCard] made no copy, when it was the card's free space (else null). */
    @Volatile var lastProblem: String? = null

    /**
     * [f] as a file on the card at [sdRoot]: itself if it is already there, else a copy in the card's bios folder (same
     * name; an existing file of the same size is reused, a different one is never overwritten: then bios/RGF-firmware).
     * The original is never moved or deleted. Null if the copy couldn't be made.
     */
    fun toCard(f: File, sdRoot: File, copy: (File, File) -> Boolean = { a, b -> try { a.copyTo(b, overwrite = false); true } catch (_: Exception) { false } }): File? {
        lastProblem = null
        if (f.absolutePath.startsWith(sdRoot.absolutePath.trimEnd('/') + "/")) return f
        // Build 71 (M1): into the card's BIOS folder wherever it is kept (bios, Roms/bios…).
        val bios = BiosFolders.dirOn(sdRoot) ?: BiosFolders.child(sdRoot, "bios") ?: File(sdRoot, "bios")
        for (dir in listOf(bios, File(bios, "RGF-firmware"))) {
            val t = File(dir, f.name)
            if (t.isFile && t.length() == f.length()) return t
            if (t.exists()) continue
            dir.mkdirs()
            // Owner, 27 Nov (final 69): low space said plainly. 0 = the size couldn't be read (left to the copy itself).
            val free = try { dir.usableSpace } catch (_: Exception) { 0L }
            if (free in 1 until f.length() + 10_000_000) { lastProblem = GamesFolder.noSpace("the card", free, f.length() + 10_000_000); return null }
            // Review finding 17: a temp name of RGF Setup's own, so a user's "<name>.part" is never deleted.
            val part = File(dir, f.name + ".rgfpart")
            part.delete()
            if (copy(f, part) && part.length() == f.length() && part.renameTo(t)) return t
            part.delete()
            return null
        }
        return null
    }

    /**
     * Run 69 (fix 2): on a handheld with no card the emulators' file pickers can only reach the file through their
     * "Downloads" entry, so it must be directly in [internalRoot]/Download: itself if it is there, else a copy (same-size
     * file reused, a different file of that name never overwritten, .rgfpart then rename, original kept). Null if not.
     */
    @Suppress("UsableSpace") // a plain check of the room left before a copy, as in toCard
    fun toDownload(f: File, internalRoot: File, copy: (File, File) -> Boolean = { a, b -> try { a.copyTo(b, overwrite = false); true } catch (_: Exception) { false } }): File? {
        lastProblem = null
        val dl = internalRoot.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("Download", true) } ?: File(internalRoot, "Download")
        if (f.parentFile?.absolutePath.equals(dl.absolutePath, true)) return f
        val t = File(dl, f.name)
        if (t.isFile && t.length() == f.length()) return t
        if (t.exists()) { lastProblem = "a different ${f.name} is already in Download (left as it is)"; return null }
        dl.mkdirs()
        val free = try { dl.usableSpace } catch (_: Exception) { 0L }
        if (free in 1 until f.length() + 10_000_000) { lastProblem = GamesFolder.noSpace("internal storage", free, f.length() + 10_000_000); return null }
        val part = File(dl, f.name + ".rgfpart")
        part.delete()
        if (copy(f, part) && part.length() == f.length() && part.renameTo(t)) return t
        part.delete()
        return null
    }

    /** Big folders that never hold keys or firmware, skipped to keep the scan quick. */
    private val MEDIA = setOf("dcim", "pictures", "movies", "music", "podcasts", "ringtones", "alarms", "notifications", "audiobooks", "recordings")
    private val KEY_FOLDER = Regex("(?i)keys|firmware")
    private val SKIP = setOf("roms", "es-de", "retroarch", "android", "lost.dir", "system volume information")

    /** Labels shown in the app, in order. */
    val LABELS = linkedMapOf(
        "prod.keys" to "Switch keys (prod.keys)",
        "title.keys" to "Switch title keys (title.keys, optional)",
        "switch_firmware" to "Switch firmware (zip or folder)",
        "PS3UPDAT.PUP" to "PS3 firmware (PS3UPDAT.PUP)",
        "PSVUPDAT.PUP" to "Vita firmware (PSVUPDAT.PUP)",
        "PSP2UPDAT.PUP" to "Vita fonts (PSP2UPDAT.PUP)",
        PICO8_ZIP to "PICO-8 (pico-8_..._raspi.zip)",
        LOSSLESS to "Lossless.dll (frame generation, optional)"
    )

    /** [overrides]: files the user chose in the app (key -> path); they win over what the scan finds. */
    fun scan(sdRoot: File, overrides: Map<String, String> = emptyMap()): Map<String, File> = scan(all(sdRoot), overrides, null)

    /**
     * [known]: the files that were there when the user chose (key -> paths). 29 Dec: a choice made before newer keys or firmware were
     * added gives way to them, so an old pick never holds an emulator back. null = a choice always wins.
     */
    fun scan(all: Map<String, List<File>>, overrides: Map<String, String>, known: Map<String, Set<String>>?): Map<String, File> {
        val found = linkedMapOf<String, File>()
        for ((k, p) in overrides) {
            val pick = File(p).takeIf { it.exists() } ?: continue
            val best = all[k]?.firstOrNull()
            if (k == LOSSLESS && best != null && !hasReadyShaders(pick) && hasReadyShaders(best)) continue // an old pick of 3.3
            if (known == null || best == null || !SwitchMatch.givesWay(k, pick, best, known[k].orEmpty(), all["prod.keys"].orEmpty())) found[k] = pick
        }
        for ((k, files) in all) if (k !in found) files.firstOrNull()?.let { found[k] = it }
        return found
    }

    /** Every match on the card first, then internal storage (Download, bios...), for each key. */
    fun all(sdRoot: File): Map<String, List<File>> {
        val out = linkedMapOf<String, MutableList<File>>()
        for ((k, v) in allIn(sdRoot, 4)) out.getOrPut(k) { mutableListOf() } += v
        for (r in internalRoots) {
            if (r.absolutePath.trimEnd('/') == sdRoot.absolutePath.trimEnd('/')) continue
            for ((k, v) in allIn(r, 3)) out.getOrPut(k) { mutableListOf() }.addAll(v.filter { it !in out[k].orEmpty() })
        }
        return matched(out)
    }

    /** Each kind best first; Switch firmware by what the best keys can open (29 Dec, [SwitchMatch]), not by its name. */
    private fun matched(found: Map<String, List<File>>): Map<String, List<File>> {
        val r = found.mapValues { (k, v) -> ranked(k, v) }
        val fw = r["switch_firmware"] ?: return r
        return r + ("switch_firmware" to SwitchMatch.rankFirmware(fw, r["prod.keys"].orEmpty()))
    }

    /** Build 71 (M16): the keys and firmware inside one confirmed folder (two levels deep), the first of each kind. */
    fun inFolder(dir: File): Map<String, File> = allIn(dir, 2).mapNotNull { (k, v) -> v.firstOrNull()?.let { k to it } }.toMap()

    /**
     * 76x7f: true for a folder inside Roms that the user made (a capital, a space: "Secret console", "Firmware package") or one
     * named for keys/firmware/Switch, false for a system folder (ES-DE names: short, lowercase, no spaces: psx, xbox360, sega32x).
     */
    fun userFolderInRoms(name: String): Boolean =
        Regex("(?i)key|firmware|switch").containsMatchIn(name) || !Regex("^[a-z0-9_+.\\-]+$").matches(name)

    /** Every match under [sdRoot] for each key: Switch firmware newest first, the rest in the order found. */
    private fun allIn(sdRoot: File, maxDepth: Int): Map<String, List<File>> {
        val found = linkedMapOf<String, MutableList<File>>()
        fun walk(dir: File, depth: Int, limit: Int = maxDepth) {
            val kids = dir.listFiles() ?: return
            for (f in kids) {
                for ((key, match) in RULES) {
                    if (match(f)) found.getOrPut(key) { mutableListOf() }.add(f)
                }
                // 29 Dec (Odin 3 Portal: the newest keys were in ROMs/Secret console/Firmware package/20.3.0/ProdKeys.../, one level too deep,
                // so older ones were suggested): a folder named for keys or firmware is looked through further down, never past maxDepth + 3.
                val down = if (KEY_FOLDER.containsMatchIn(f.name)) maxOf(limit, minOf(depth + 4, maxDepth + 3)) else limit
                if (f.isDirectory && depth < down && f.name.lowercase() !in SKIP && f.name.lowercase() !in MEDIA) walk(f, depth + 1, down)
                // Review finding 18: a skipped Roms folder still has its bios child looked through, two levels deep
                // (Konkr: /storage/emulated/0/Roms/bios/Ps3/PS3UPDAT.PUP).
                else if (f.isDirectory && RomFolders.isRomsName(f.name)) {
                    // 76x7f (Odin 3 Portal 7 Dec: the owner keeps them in ROMs/Secret console/Firmware package/, never seen, so Eden
                    // got no keys): a folder in Roms that isn't a system folder (system folders are short lowercase names: psx,
                    // xbox360) or that is named for keys/firmware is looked through like any other folder.
                    // The nested games folder (ROMs/Roms on the Odin) is never walked: it holds the games.
                    if (depth + 1 < maxDepth) f.listFiles()?.filter { it.isDirectory && !RomFolders.isRomsName(it.name) &&
                        !BiosFolders.isBiosName(it.name) && userFolderInRoms(it.name) }?.forEach { u ->
                        walk(u, depth + 2, if (KEY_FOLDER.containsMatchIn(u.name)) maxOf(limit, minOf(depth + 5, maxDepth + 3)) else limit) }
                    // 30 Dec (RG 47G1): PS3UPDAT.PUP and the Vita files were in ROMs/Roms/bios, the BIOS folder RGF Setup itself uses there, and
                    // were "not found". Only that nested games folder's own bios folder is looked in, not its games.
                    val nested = f.listFiles()?.filter { it.isDirectory && RomFolders.isRomsName(it.name) }.orEmpty()
                    (listOf(f) + nested).flatMap { it.listFiles().orEmpty().toList() }.filter { it.isDirectory && BiosFolders.isBiosName(it.name) }.forEach { b ->
                        for (g in b.listFiles().orEmpty()) {
                            for ((key, match) in RULES) if (match(g)) found.getOrPut(key) { mutableListOf() }.add(g)
                            if (g.isDirectory) for (h in g.listFiles().orEmpty()) for ((key, match) in RULES) if (match(h)) found.getOrPut(key) { mutableListOf() }.add(h)
                        }
                    }
                }
            }
        }
        walk(sdRoot, 0)
        return matched(found)
    }

    // Braces escaped: Android's regex engine (ICU) rejects a bare "}".
    private val PLACEHOLDER = Regex("""\{\{FOUND:([^\}]+)\}\}""")

    /** Replaces `{{FOUND:key}}` with where that file is, or says it wasn't found on the card. */
    fun fill(text: String, found: Map<String, File>): String =
        PLACEHOLDER.replace(text) { m ->
            found[m.groupValues[1]]?.absolutePath ?: "${m.groupValues[1]} (not found yet: copy it anywhere on the card or into Download)"
        }
}
