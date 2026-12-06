package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Build 71 (RUN70 M1): the one place that says where BIOS files are. Run 70: the BIOS was found on the RP6 and Konkr
 * Advance (`<card>/bios`) but "Missing" on the Flip 2 (`/sdcard/ROMs/bios`) and the Rotate (`<card>/ROMs/bios`), because
 * only the top `BIOS` folder was read. Now every storage (the card first, then internal storage) and the usual nested
 * places are looked through, the same way firmware is found, and each emulator that takes a folder gets the folder that
 * really holds its files.
 */
object BiosFolders {

    /** Internal storage, also looked through after the card. Tests may change it. */
    @Volatile var internalRoots: List<File> = listOf(File("/storage/emulated/0"))

    /** A BIOS folder the user confirmed ("Your folders"), full path; wins over the search when it exists. */
    @Volatile var confirmed: String? = null

    /** Where BIOS folders are kept, from a storage root (each name matched ignoring case). */
    val PLACES: List<List<String>> = listOf(
        listOf("bios"),
        listOf("roms", "bios"),
        listOf("roms", "roms", "bios"),
        listOf("emulation", "bios"),
        listOf("AutoSetup", "bios")
    )

    /** True for a folder named like a BIOS folder ("bios", "BIOS"). The one place that name is compared. */
    fun isBiosName(name: String): Boolean = name.equals("bios", true)

    /** [dir]'s child folder named [name], ignoring case, or null. */
    fun child(dir: File, name: String): File? =
        dir.listFiles()?.firstOrNull { it.isDirectory && it.name.equals(name, true) }

    private fun at(root: File, names: List<String>): File? {
        var d: File = root
        for (n in names) d = child(d, n) ?: return null
        return d
    }

    /** True if [dir] holds any file (one level of subfolders deep as well: bios/ps2/…). */
    fun hasFiles(dir: File): Boolean =
        dir.walkTopDown().maxDepth(3).any { it.isFile && !it.name.startsWith(".") && it.length() > 0 }

    /** The storage roots looked through, the card ([sdRoot]) first. */
    fun roots(sdRoot: File): List<File> =
        (listOf(sdRoot) + internalRoots).distinctBy { it.absolutePath.trimEnd('/') }

    /** Every BIOS folder that exists on the card, then on internal storage, in [PLACES] order (the confirmed one first). */
    fun all(sdRoot: File): List<File> {
        val out = mutableListOf<File>()
        confirmed?.let { File(it) }?.takeIf { it.isDirectory }?.let { out += it }
        for (r in roots(sdRoot)) for (p in PLACES) at(r, p)?.let { out += it }
        return out.distinctBy { it.absolutePath.lowercase().trimEnd('/') }
    }

    /** Download folders on every storage: BIOS files are often left there (only the files directly in it are read). */
    fun downloads(sdRoot: File): List<File> =
        roots(sdRoot).mapNotNull { child(it, "Download") }

    /** The BIOS folder to use: the first of [all] that holds files, or null. */
    fun dir(sdRoot: File): File? = all(sdRoot).firstOrNull { hasFiles(it) }

    /** The BIOS folder on [root] only (RetroArch reads the card's in place), the first that holds files, or null. */
    fun dirOn(root: File): File? {
        confirmed?.let { File(it) }?.takeIf { it.isDirectory && it.absolutePath.startsWith(root.absolutePath.trimEnd('/') + "/") && hasFiles(it) }?.let { return it }
        return PLACES.mapNotNull { at(root, it) }.firstOrNull { hasFiles(it) }
    }

    /** Every file that could be a BIOS (at most [maxBytes]), from [all] (3 levels deep) and the Download folders (top only). */
    fun candidates(sdRoot: File, maxBytes: Long = 64L * 1024 * 1024): List<File> {
        val inFolders = all(sdRoot).flatMap { d -> d.walkTopDown().maxDepth(3).filter { it.isFile && it.length() in 1..maxBytes }.toList() }
        // Download is read at its top only, and only files small enough to be a BIOS (16 MB), so a big Download stays quick.
        val inDownload = downloads(sdRoot).flatMap { d -> d.listFiles().orEmpty().filter { it.isFile && it.length() in 1..(16L * 1024 * 1024) } }
        return (inFolders + inDownload).distinctBy { it.absolutePath.lowercase() }
    }

    /** The folder holding the first file [match] accepts, searched like [candidates]; else [dir]. */
    fun folderHolding(sdRoot: File, match: (File) -> Boolean): File? =
        shallowestFirst(candidates(sdRoot)).firstOrNull(match)?.parentFile ?: dir(sdRoot)

    /** Test 74w (RP4 Pro): a match in a BIOS folder itself wins over one in a subfolder (bios/ before bios/neocd/). */
    fun shallowestFirst(files: List<File>): List<File> = files.withIndex()
        .sortedWith(compareBy({ it.value.absolutePath.count { c -> c == '/' } }, { it.index })).map { it.value }

    /** 72v (REVIEW_FABLE_29NOV_FLIP2 Fix B): true only if a file [match] accepts exists (no [dir] fallback, unlike [folderHolding]). */
    fun holds(sdRoot: File, match: (File) -> Boolean): Boolean = candidates(sdRoot).any(match)

    /** A PS2 BIOS image: a 4 MB .bin/.rom (SCPH-…). */
    fun isPs2Bios(f: File): Boolean = f.length() == 4L * 1024 * 1024 && f.extension.lowercase() in setOf("bin", "rom")

    /**
     * A PS1 BIOS image: a 512 KB .bin named like one (SCPH-…, PSXONPSP660…, DTL-H…, ps1/psx…, OpenBIOS).
     * Test 74w (RP4 Pro, 3 Dec): size alone also matched the Neo Geo CD BIOS in bios/neocd/, so ARMSX1 was given that folder
     * and said "No recognized PS1 BIOS files were found".
     */
    fun isPs1Bios(f: File): Boolean = f.length() == 512L * 1024 && f.extension.lowercase() == "bin" && PS1_NAME.containsMatchIn(f.name)
    private val PS1_NAME = Regex("(?i)scph|psx|ps1|dtl-?h|openbios")
}
