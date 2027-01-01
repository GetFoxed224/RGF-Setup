package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Amiga through RetroArch's PUAE core (27 Dec 2026; names and MD5s from libretro's PUAE page and core info). The core reads the
 * Kickstart files straight from the system folder, by name: BiosDeployer finds the user's own by content ("bios" > "amiga" in
 * manifest.json) and puts them there under those names. Its Automatic model: floppies = A500, hard drive/WHDLoad = A1200, CD = CD32.
 */
object AmigaRules {
    const val SET = "amiga"
    const val TODO = "Amiga games need your own Kickstart files in the BIOS folder: kick34005.A500 for floppy games, kick40068.A1200 for hard drive games, kick40060.CD32 and kick40060.CD32.ext for CD32 games. Without them many Amiga games won't start."

    /** RetroArch's own options file for the PUAE core, under its config folder. Only written when it doesn't exist. */
    const val OPTIONS_FILE = "PUAE/PUAE.opt"

    /**
     * 28 Dec 2026, measured on a Flip 2 (Snapdragon 865): with the core's Android default ("normal") Street Rod 1 and 2 stop in the intro
     * and Worms: The Director's Cut crashes RetroArch. "compatible" and "exact" (the core's PC default) both cure all three; "exact" took up to
     * half of one CPU core there, "compatible" about half of that in Street Rod 2, so the weaker chips (tier 1 and 2) get "compatible".
     */
    fun accuracy(tier: Int): String = if (tier >= 3) "exact" else "compatible"

    fun options(tier: Int): String = "puae_cpu_compatibility = \"${accuracy(tier)}\"\n"

    private val FLOPPY = setOf("adf", "adz", "dms", "fdi", "ipf", "zip", "7z", "rp9", "uae")
    private val HARD_DRIVE = setOf("lha", "slave", "hdf", "hdz")
    private val CD = setOf("cue", "ccd", "chd", "iso", "mds", "nrg")

    /** Every Amiga folder beside the one RGF uses: ES-DE keeps amiga, amiga600, amiga1200, amigacd32 and cdtv apart. */
    fun folders(used: File?): List<File> =
        used?.parentFile?.listFiles().orEmpty().filter { it.isDirectory && RomFolders.matches(it.name, SET) }

    /** True when [dirs] have games whose Kickstart isn't among [have] (the names put in the BIOS folder). */
    fun kickstartMissing(dirs: List<File>, have: Set<String>): Boolean {
        val exts = dirs.flatMap { d -> d.walkTopDown().maxDepth(3).filter { it.isFile && !RomFolders.hidden(it.name) }.take(20_000).map { it.extension.lowercase() } }.toSet()
        fun has(vararg n: String) = n.any { it in have }
        val a500 = has("kick34005.A500", "amiga-os-130.rom")
        val a1200 = has("kick40068.A1200", "amiga-os-310-a1200.rom")
        val cd32 = has("kick40060.CD32", "amiga-os-310-cd32.rom")
        val hard = exts.any { it in HARD_DRIVE }
        return ((hard || exts.any { it in FLOPPY }) && !a500) || (hard && !a1200) || (exts.any { it in CD } && !cd32)
    }
}
