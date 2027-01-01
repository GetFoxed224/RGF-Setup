package com.example.sdcardautoloadforandroidsetup.data

/**
 * Pantas (com.host4.grymax, "Pantas Launcher", free on Google Play; owner 31 Dec 2026): a front end for phones and tablets. It
 * starts games in RetroArch with a core and a settings file of its own choosing:
 *  - a core that isn't installed is a black screen (moto g57: MAME asked for mame2003, RetroArch had mame2003_plus);
 *  - its settings files (internal Pantas/config/RetroArch*.cfg) use RetroArch/system for BIOS and RetroArch/saves for saves, so the
 *    BIOS and saves RGF Setup keeps on the card were never seen from Pantas.
 * Read from Pantas 3.2.9's own list (assets/db/SimulatorGame.db, table cores, is_default = 1) and its settings files.
 */
object PantasRules {
    const val PACKAGE = "com.host4.grymax"
    const val CONFIG = "Pantas/config"

    /** Every RetroArch core Pantas 3.2.9 starts a system with by default. The ones RGF Setup didn't already install come to about 14 MB. */
    val CORES: List<String> = listOf("nestopia", "gearsystem", "mednafen_pce_fast", "mame2003", "genesis_plus_gx", "gambatte", "fbneo", "snes9x",
        "pcsx_rearmed", "yabause", "mupen64plus_next_gles3", "fbalpha2012", "flycast", "mednafen_ngp", "mednafen_wswan", "mgba", "ppsspp")

    /** The settings Pantas's files take over from RetroArch's own: where BIOS files, saves and save states are. Never the sign-in. */
    val LINKED = listOf("system_directory", "savefile_directory", "savestate_directory", "sort_savefiles_enable", "sort_savestates_enable",
        "sort_savefiles_by_content_enable", "sort_savestates_by_content_enable")

    fun isConfig(name: String) = Regex("RetroArch.*\\.cfg", RegexOption.IGNORE_CASE).matches(name)

    fun value(cfg: String, key: String): String? = Regex("(?m)^" + Regex.escape(key) + "[ \\t]*=[ \\t]*\"([^\"\\r\\n]*)\"").find(cfg)?.groupValues?.get(1)

    /** [pantas] (one of its settings files) with [LINKED] as in [retroArch]'s own file. A folder counts only as a full path; everything else in it stays. */
    fun link(pantas: String, retroArch: String): String {
        var out = pantas
        for (key in LINKED) {
            val want = value(retroArch, key) ?: continue
            if (key.endsWith("_directory") && !want.startsWith("/")) continue
            if (value(out, key) == want) continue
            val line = "$key = \"$want\""
            val old = Regex("(?m)^" + Regex.escape(key) + "[ \\t]*=[^\\r\\n]*")
            out = if (old.containsMatchIn(out)) old.replace(out, Regex.escapeReplacement(line)) else out.trimEnd('\n') + "\n$line\n"
        }
        return out
    }

    fun linked(pantas: String, retroArch: String) = link(pantas, retroArch) == pantas
}
