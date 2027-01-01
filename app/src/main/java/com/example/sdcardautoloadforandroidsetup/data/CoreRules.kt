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
        "cps3" to "fbneo",
        // Test 76w8 (owner 7 Dec 2026, RP Nova core test): ES-DE starts MAME with "MAME - Current" (mamearcade, 61 MB
        // download). Without it a MAME game from ES-DE is a black screen. The owner chose this core over MAME 2003-Plus.
        "mame" to "mamearcade",
        // ES-DE's "Handheld Electronic (GW)" (0.1 MB); its default "Multi (MESS)" is 62 MB, so ES-DE is pointed at GW instead.
        "gameandwatch" to "gw"
    )

    /**
     * Test 76w8: cores bigger than this (download KB) are not added just because ES-DE asks for them; they are logged.
     * [BIG_OK] are the ones the owner said yes to.
     */
    const val ESDE_MAX_KB = 20_000L
    val BIG_OK: Set<String> = setOf("mamearcade")

    /** Test 76w8: (ES-DE system name, its games folder name under the games root) for each system in an es_systems.xml text. */
    fun esdeSystems(esSystems: String): List<Pair<String, String>> =
        Regex("(?s)<system>(.*?)</system>").findAll(esSystems).mapNotNull { m ->
            val b = m.groupValues[1]
            val name = Regex("<name>\\s*([^<]+?)\\s*</name>").find(b)?.groupValues?.get(1) ?: return@mapNotNull null
            val folder = Regex("<path>\\s*%ROMPATH%/([^<]+?)\\s*</path>").find(b)?.groupValues?.get(1) ?: return@mapNotNull null
            name to folder
        }.toList()

    /**
     * Test 76w8: the RetroArch core ES-DE starts for [system]: the command labelled [alt] (ES-DE's alternative emulator), else
     * its first command. Null when that command is not a RetroArch core (a standalone app) or the system isn't in [esSystems].
     */
    fun esdeCore(esSystems: String, system: String, alt: String?): String? {
        val block = Regex("(?s)<system>(.*?)</system>").findAll(esSystems).map { it.groupValues[1] }
            .firstOrNull { Regex("<name>\\s*" + Regex.escape(system) + "\\s*</name>").containsMatchIn(it) } ?: return null
        val cmds = Regex("(?s)<command\\s+label=\"([^\"]*)\"\\s*>(.*?)</command>").findAll(block)
            .map { unescape(it.groupValues[1]) to it.groupValues[2] }.toList()
        val cmd = (alt?.let { a -> cmds.firstOrNull { it.first.equals(a, ignoreCase = true) } } ?: cmds.firstOrNull())?.second ?: return null
        return Regex("cores/([a-z0-9_]+)_libretro_android\\.so").find(cmd)?.groupValues?.get(1)
    }

    /** Test 76w8: may a core ES-DE asks for be added automatically? Yes when it's small enough or the owner said yes. */
    fun mayAutoAdd(core: String, listed: Map<String, Listed>?): Boolean =
        core in BIG_OK || (listed?.get(zipName(core))?.kb ?: Long.MAX_VALUE) <= ESDE_MAX_KB

    private fun unescape(s: String) = s.replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    fun soName(core: String) = "${core}_libretro_android.so"
    fun zipName(core: String) = "${core}_libretro_android.so.zip"

    /** 31 Dec 2026: cores a ticked or installed front end starts games with itself ([PantasRules.CORES]); empty without one. */
    @Volatile var frontEndCores: List<String> = emptyList()

    /** The guide group first, then the cores for [systemsWithGames], then [frontEndCores], each once. */
    fun coresFor(systemsWithGames: Collection<String>): List<String> =
        (RetroArchSetup.GUIDE_CORES.values.flatten() + SYSTEM_CORES.filterKeys { it in systemsWithGames }.values + frontEndCores).distinct()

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
