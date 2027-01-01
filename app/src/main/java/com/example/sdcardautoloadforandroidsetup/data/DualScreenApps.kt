package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 76y (owner, 7 Dec 2026, PLAN_1.0.3_NOTES.md section 2): four apps made for handhelds with two screens. They are listed
 * (never ticked by the list itself) only on a handheld with a second screen (AYN Thor, Retroid Pocket Duo, Anbernic RG DS...).
 *
 * Crawled on the AYN Thor (Android 13) on 7 Dec 2026: GoldenCardBuild/maps/<package>/crawl-thor-7dec.
 * - GBA DS 1.8 (kyannon/gba-ds): drawn by the app (SDL, nothing readable). Settings by file: `GBA DS/gba-ds.cfg` on internal
 *   storage, `key = value` lines (its wiki, Settings.md: rom_dir). Its first start asks for a language unless
 *   `language_asked = 1` is in `GBA DS/states/prefs.cfg`. MEASURED n=1: with both written it opened straight on its game list
 *   from the card's gba folder (74 games).
 * - Retro DS 1.1.1 (iosue-iulianus/retro-ds): GBA DS's sibling (SNES and PS1). `RetroDS/retrods.cfg`: rom_dir (SNES) and
 *   rom_dir_psx (its src/config.c). PS1 needs scph5501.bin in `RetroDS/bios` (src/system.c), copied by the BIOS step.
 *   MEASURED n=1: its list showed the card's 3 supported SNES games.
 * - GBA Duo 1.0.6 (khumam/gba-duo): ordinary Android screens; Add ROM folder > ROM folders page > Add ROM folder > Android's
 *   folder picker. No All files access asked. MEASURED n=1: 787 games after the card's gba folder was picked.
 * - Cemu Plus 0.4.1 (danielcamilo1/cemu-plus): a Cemu fork with its own package (installs beside Cemu, never over it), with a
 *   first-start wizard (Let's start > Your games > Choose your games folder > Android's folder picker > ...).
 */
object DualScreenApps {
    const val GBA_DS = "io.github.kyannon.gbads"
    const val GBA_DUO = "com.khumam.gbaduo"
    const val RETRO_DS = "io.github.iosue_iulianus.retrods"
    const val CEMU_PLUS = "info.cemu.cemuplus"
    /** 29 Dec: SeedlessDS too (in the pack's next release; listed by RGF until then and after). */
    val PACKAGES = listOf(GBA_DS, GBA_DUO, RETRO_DS, CEMU_PLUS, PackExtras.SEEDLESS)
    /** 76y24 (owner, 11 Dec): the apps shown under "Dual-screen apps": these four plus PokeDaisy (it comes from the RJNY pack, so it is not in [PACKAGES], which RGF adds to the list itself). */
    /** 76y47 (owner, 17 Dec): Eden Duo (Switch on two screens, from the pack) is listed with them too. */
    const val EDEN_DUO = "dev.igawa6.edenduo"
    /** 76y99zu (28 Dec): Cemu's dual-screen fork, formerly "Cemu (DS)" under Cemu's own package; now its own app, from the pack. */
    const val WATERMELONU = "info.cemu.cemu.watermelonu"
    val SECTION_PACKAGES = PACKAGES + "com.pokedaisy.app" + EDEN_DUO + WATERMELONU

    /** GBA DS's and Retro DS's own folders on internal storage, and their settings files. */
    const val GBA_DS_DIR = "GBA DS"
    const val GBA_DS_CFG = "GBA DS/gba-ds.cfg"
    const val GBA_DS_PREFS = "GBA DS/states/prefs.cfg"
    const val RETRO_DS_DIR = "RetroDS"
    const val RETRO_DS_CFG = "RetroDS/retrods.cfg"
    const val RETRO_DS_PREFS = "RetroDS/states/prefs.cfg"

    /** Handhelds with two built-in screens (the same names [com.example.sdcardautoloadforandroidsetup.ui.MainViewModel] uses). */
    private val TWO_SCREEN_MODELS = Regex("""(?i)\b(Thor|RG ?DS|Pocket DS|Pocket Duo)\b""")

    /** 76y17 (owner, 7 Dec 2026): listed on every handheld, with or without a second screen right now. Keep it true. */
    const val ALWAYS_LISTED = true

    /** A handheld with a second screen now: a known model, or Android shows two screens or more (no longer decides the listing). */
    fun offered(model: String?, screens: Int): Boolean = screens >= 2 || TWO_SCREEN_MODELS.containsMatchIn(model.orEmpty())

    /** Shown in the app list (what it plays). */
    val PLAYS = mapOf(
        GBA_DS to "Game Boy Advance with a map on the second screen",
        GBA_DUO to "Game Boy Advance, Game Boy Color and Game Boy with a helper screen",
        RETRO_DS to "SNES and PS1 with maps and menus on the second screen",
        CEMU_PLUS to "Wii U, with the GamePad on the second screen",
        PackExtras.SEEDLESS to "DS (two screens)"
    )

    /** Where each one's games are (the systems' folders made for it, and what it is given). */
    val SYSTEMS = mapOf(GBA_DS to listOf("gba"), GBA_DUO to listOf("gba"), RETRO_DS to listOf("snes", "psx"), CEMU_PLUS to listOf("wiiu"), PackExtras.SEEDLESS to listOf("nds"))

    // ---- "key = value" files (GBA DS and Retro DS read the same format) ----

    private fun keyLine(key: String) = Regex("""^\s*${Regex.escape(key)}\s*=\s*(.*?)\s*$""")

    /** The value of [key] in a `key = value` text (lines starting with # are comments), or null. */
    fun getKey(text: String?, key: String): String? = text.orEmpty().lines().firstNotNullOfOrNull { l ->
        if (l.trimStart().startsWith("#")) null else keyLine(key).find(l)?.groupValues?.get(1)
    }

    /** [text] with [key] set to [value]: the line is changed where it is, else added at the end. Every other line is kept. */
    fun setKey(text: String?, key: String, value: String): String {
        val lines = text.orEmpty().lines().let { if (it.lastOrNull() == "") it.dropLast(1) else it }
        val i = lines.indexOfFirst { !it.trimStart().startsWith("#") && keyLine(key).matches(it) }
        val out = if (i >= 0) lines.toMutableList().also { it[i] = "$key = $value" } else lines + "$key = $value"
        return out.joinToString("\n") + "\n"
    }

    /** What a settings file change would be: the new text, or null when there is nothing to do, with why. */
    data class Change(val text: String?, val why: String)

    /**
     * GBA DS's gba-ds.cfg: rom_dir = the games folder. Left as it is when rom_dir already names a folder that is there
     * ([exists]): the user (or an earlier run) chose it.
     */
    fun gbaDsCfg(existing: String?, romDir: String, exists: (String) -> Boolean): Change {
        val now = getKey(existing, "rom_dir")
        if (now == romDir) return Change(null, "its games folder is already $romDir")
        if (!now.isNullOrBlank() && now.split(':').any { exists(it) }) return Change(null, "it already has a games folder ($now)")
        val base = if (existing.isNullOrBlank()) "# RGF Setup: games folder\n" else existing
        return Change(setKey(base, "rom_dir", romDir), "games folder $romDir")
    }

    /** GBA DS's states/prefs.cfg: language_asked = 1, so its first start doesn't stop on the language page (Automatic stays). */
    fun gbaDsPrefs(existing: String?): Change =
        if (getKey(existing, "language_asked") != null) Change(null, "its language was already chosen")
        else Change(setKey(existing, "language_asked", "1"), "language page skipped (Automatic: the handheld's language)")

    /** Retro DS 2.0's states/prefs.cfg: setup_done = 1, so its first start opens on the game list, not on its 10-page setup (Settings > System > Setup runs it again). */
    fun retroDsPrefs(existing: String?): Change =
        if (getKey(existing, "setup_done") == "1") Change(null, "its own setup was already done")
        else Change(setKey(existing, "setup_done", "1"), "its own setup pages skipped")

    /** Retro DS's retrods.cfg: rom_dir (SNES) and rom_dir_psx (PS1), each only when not set to a folder that is there. */
    fun retroDsCfg(existing: String?, snes: String?, psx: String?, exists: (String) -> Boolean): Change {
        var text: String? = existing
        val did = mutableListOf<String>()
        val kept = mutableListOf<String>()
        for ((key, dir, label) in listOf(Triple("rom_dir", snes, "SNES"), Triple("rom_dir_psx", psx, "PS1"))) {
            if (dir == null) continue
            val now = getKey(text, key)
            when {
                now == dir -> kept += "$label already $dir"
                !now.isNullOrBlank() && exists(now) -> kept += "$label kept ($now)"
                else -> { text = setKey(if (text.isNullOrBlank()) "# RGF Setup: games folders\n" else text, key, dir); did += "$label $dir" }
            }
        }
        return if (did.isEmpty()) Change(null, kept.joinToString("; ").ifEmpty { "no SNES or PS1 folder on the card" })
        else Change(text, "games folders: " + did.joinToString("; ") + if (kept.isEmpty()) "" else " (" + kept.joinToString("; ") + ")")
    }

    // ---- Obtainium list entries (listed on two-screen handhelds only; never on the golden list) ----

    private fun entry(id: String, repo: String, author: String, name: String, about: String) =
        """{"id":"$id","url":"https://github.com/$repo","author":"$author","name":"$name","preferredApkIndex":0,"additionalSettings":"{\"includePrereleases\":false,\"fallbackToOlderReleases\":true,\"apkFilterRegEx\":\"\\\\.apk$\",\"invertAPKFilter\":false,\"autoApkFilterByArch\":true,\"about\":\"$about\"}","categories":["Emulator"],"allowIdChange":false,"overrideSource":"GitHub"}"""

    val LIST_ENTRY: String = """{"apps":[""" + listOf(
        entry(GBA_DS, "kyannon/gba-ds", "kyannon", "GBA DS", "Two screens: Game Boy Advance with the game's map on the second screen"),
        entry(GBA_DUO, "khumam/gba-duo", "khumam", "GBA Duo", "Two screens: GBA, GBC and GB with a helper screen (stats, maps) on the second screen"),
        entry(RETRO_DS, "iosue-iulianus/retro-ds", "iosue-iulianus", "Retro DS", "Two screens: SNES and PS1 with live maps and menus on the second screen (not a DS emulator)"),
        entry(CEMU_PLUS, "danielcamilo1/cemu-plus", "danielcamilo1", "Cemu Plus", "Two screens: Wii U (Cemu fork) with the GamePad on the second screen; installs beside Cemu"),
        entry(PackExtras.SEEDLESS, "SapphireRhodonite/SeedlessDS", "SapphireRhodonite", "SeedlessDS", "Two screens: Nintendo DS, made for speed; works on one screen too")
    ).joinToString(",") + "]}"
}
