package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72b item 3 / 3b (owner-approved): which RetroArch cores RGF Setup installs, and when an installed one is old.
 * Pure rules, unit-tested against a saved copy of the buildbot listing (app/src/test/resources/buildbot-arm64-listing.html,
 * fetched 28 Nov 2026 from https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/; every core name below is in it).
 *
 * - Always: the Retro Game Corps guide group ([RetroArchSetup.GUIDE_CORES]).
 * - On top: a core for each system below that has games in the games folder (card, or internal storage where chosen).
 * - Old cores: downloaded again when the server's file is newer than the installed .so, or its size differs from the one
 *   RGF Setup installed last time.
 */
object CoreRules {

    /** One core's line in the buildbot listing: its date ("yyyy-MM-dd HH:mm", the server's clock) and size in KB. */
    data class Listed(val date: String, val kb: Long)

    /**
     * System (RomFolders key) -> core, added only when that system has games. Names checked on the buildbot listing
     * (28 Nov 2026). pico8: retro8 is there for Android arm64; FAKE-08 isn't. cps1/2/3: FinalBurn Neo (item 3c).
     */
    val SYSTEM_CORES: Map<String, String> = linkedMapOf(
        "atari2600" to "stella",
        "atari5200" to "a5200",
        "atari7800" to "prosystem",
        "lynx" to "handy",
        "ngp" to "mednafen_ngp",
        "ngpc" to "mednafen_ngp",
        "wonderswan" to "mednafen_wswan",
        "wonderswancolor" to "mednafen_wswan",
        "vectrex" to "vecx",
        "odyssey2" to "o2em",
        "pc88" to "quasi88",
        "pc98" to "np2kai",
        "pcfx" to "mednafen_pcfx",
        "3do" to "opera",
        "pico8" to "retro8",
        "cps1" to "fbneo",
        "cps2" to "fbneo",
        "cps3" to "fbneo"
    )

    fun soName(core: String) = "${core}_libretro_android.so"
    fun zipName(core: String) = "${core}_libretro_android.so.zip"

    /** The guide group first, then the cores for [systemsWithGames], each once. */
    fun coresFor(systemsWithGames: Collection<String>): List<String> =
        (RetroArchSetup.GUIDE_CORES.values.flatten() + SYSTEM_CORES.filterKeys { it in systemsWithGames }.values).distinct()

    /** Systems with at least one game, wherever their games are taken from ([RomFolders.find]). */
    fun systemsWithGames(cardRoot: String): Set<String> =
        RomFolders.ALIASES.keys.filter { s -> try { RomFolders.gameCount(RomFolders.find(cardRoot, s)) > 0 } catch (_: Exception) { false } }.toSet()

    private val ROW = Regex("""href="[^"]*/([a-z0-9_]+_libretro_android\.so\.zip)">[^<]*</a></td><td class="fb-d">([0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2})</td><td class="fb-s">([0-9]+) KB</td>""")

    /** The buildbot (h5ai) listing page -> zip name -> its date and size. */
    fun parseListing(html: String): Map<String, Listed> =
        ROW.findAll(html).associate { m -> m.groupValues[1] to Listed(m.groupValues[2], m.groupValues[3].toLong()) }

    /** The listing's date as ms since 1970 (UTC), or 0 when it can't be read. */
    fun dateMs(date: String): Long = try {
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.parse(date)?.time ?: 0L
    } catch (_: Exception) { 0L }

    /**
     * True when an installed core should be downloaded again: the server's file is newer than the installed one
     * ([installedMs], with an hour's margin for clocks; 0 = unknown, no date test), or its size differs from the size
     * RGF Setup installed last time ([recordedKb], null = not installed by RGF Setup, no size test). Not listed = left alone.
     */
    fun needsUpdate(installedMs: Long, listed: Listed?, recordedKb: Long?): Boolean {
        if (listed == null) return false
        val server = dateMs(listed.date)
        if (installedMs > 0 && server > 0 && server > installedMs + 3_600_000L) return true
        return recordedKb != null && recordedKb != listed.kb
    }

    /** Sizes remembered between runs ("core=kb,core=kb"). */
    fun readSizes(text: String?): Map<String, Long> = text.orEmpty().split(',').mapNotNull { p ->
        val k = p.substringBefore('=', ""); val v = p.substringAfter('=', "").toLongOrNull()
        if (k.isNotBlank() && v != null) k to v else null
    }.toMap()

    fun writeSizes(sizes: Map<String, Long>): String = sizes.entries.joinToString(",") { "${it.key}=${it.value}" }

    /** Cores among [needed] that aren't in [have] (file names in RetroArch's cores folder): for the check after the run. */
    fun missing(needed: List<String>, have: Set<String>): List<String> = needed.filter { soName(it) !in have }
}
