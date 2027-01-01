package com.example.sdcardautoloadforandroidsetup.data

/** Apps listed from the owner's own APK or the Play Store (paid), and the Extras apps: every one has an icon in assets/icons. */
object OwnApps {
    /** Beacon Game Launcher (NERDS TAKE OVER): a paid front end sold on the Play Store (about 3 dollars). */
    const val BEACON = "com.radikal.gamelauncher"

    /** Paid apps sold on the Play Store: never downloaded by RGF Setup (owner, 27 Nov). */
    val PLAY_PAID = setOf("org.ppsspp.ppssppgold", "org.mupen64plusae.v3.fzurita.pro", "io.recompiled.redream", "org.devmiyax.yabasanshioro2.pro", BEACON, DRASTIC)

    /**
     * 76y99zu (28 Dec): free apps only the Play Store has. DuckStation left the RJNY pack at its developer's wish and the old
     * mirror is gone (404), so RGF 1.0.4 couldn't install it. Never downloaded: the user is taken to its store page.
     */
    val PLAY_FREE = setOf("com.github.stenzek.duckstation", PantasRules.PACKAGE)

    /** Every app that is installed (and kept up to date) from the Play Store, paid or free. */
    val FROM_PLAY: Set<String> get() = PLAY_PAID + PLAY_FREE
    const val PLAY_FREE_ABOUT = "Free app: install it from the Play Store; RGF Setup sets it up once it is installed"

    /** 76n (owner, 5 Dec): DraStic DS (paid, Play Store only, no public repo). DigiBit Play: free front end from Chris Production's
     * Patreon (free tier); not on the Play Store (its store page is a 404, 7 Dec 2026). */
    const val DRASTIC = "com.dsemu.drastic"
    const val DIGIBITPLAY = "com.chrisproduction.digibitplay"
    /** 76o: Retroid Launcher, Retroid's own front end (system app): listed only where it is installed. */
    const val RETROID_LAUNCHER = "com.retroidpocket.gamelauncher"

    /**
     * 76p (owner, 5 Dec): the explusalpha "EX" emulators Anbernic preinstalls (vendor apps, 1.5.58 on the RG 55G1). Listed only
     * where installed. Package -> (name shown, RGF system key). PCE.emu's package really is com.PceEmu.
     */
    val EX_APPS: Map<String, Pair<String, String>> = linkedMapOf(
        "com.explusalpha.GbaEmu" to ("GBA.emu" to "gba"), "com.explusalpha.GbcEmu" to ("GBC.emu" to "gbc"),
        "com.explusalpha.MdEmu" to ("MD.emu" to "genesis"), "com.explusalpha.MsxEmu" to ("MSX.emu" to "msx"),
        "com.explusalpha.NeoEmu" to ("NEO.emu" to "neogeo"), "com.explusalpha.NesEmu" to ("NES.emu" to "nes"),
        "com.explusalpha.NgpEmu" to ("NGP.emu" to "ngp"), "com.PceEmu" to ("PCE.emu" to "pcengine"),
        "com.explusalpha.Snes9xPlus" to ("Snes9x EX+" to "snes")
    )

    /** Emulators and front ends installed only from the owner's own APK (paid or other sources): package -> name shown. */
    val OWN_APK_APPS = EX_APPS.map { (p, v) -> p to v.first } + listOf(
        "org.ppsspp.ppssppgold" to "PPSSPP Gold", "org.mupen64plusae.v3.fzurita.pro" to "Mupen64Plus FZ Pro", "io.recompiled.redream" to "Redream Premium",
        "org.dolphinemu.handheld" to "Dolphin for Handheld", "org.devmiyax.yabasanshioro2.pro" to "YabaSanshiro 2 Pro",
        BEACON to "Beacon Game Launcher (paid)", DRASTIC to "DraStic DS (paid)", DIGIBITPLAY to "DigiBit Play", RETROID_LAUNCHER to "Retroid Launcher", RgHome.PACKAGE to "RG Home",
        "com.virtualapplications.play" to "Play!") // 76y99zu: left the RJNY pack (28 Dec), so listed only where it is installed

    /** 76x7 (owner, 7 Dec): own-APK apps RGF Setup sets up that are always in the app list, installed or not. */
    val ALWAYS_LISTED = setOf(DIGIBITPLAY)

    /** Where to get [DIGIBITPLAY] when it isn't installed. */
    const val DIGIBIT_WHERE = "get it free from Chris Production's Patreon (free tier) and install it"

    /** The icon keys of the Extras page (the app's own icon, or the project's logo when it has none). */
    val EXTRAS_ICONS = listOf("recompa", "games.portallauncher.app", "org.emunix.unipatcher")

    const val POLAR = "dev.polar.android"

    /**
     * 75n (owner, 4 Dec): experimental PlayStation emulators from GitHub releases. Listed in the app list but never ticked by default
     * (they are not on the golden list). [system] is the ES-DE games folder, [repo] the project, [apk] what the release's APK is
     * called, [about] the text shown under the name. Credit: Bachata S4 by JICA98 (GPL-2.0-or-later, built on shadPS4);
     * CapyPS5 by Ghael-V (GPL-2.0-only, built on KytyPS5).
     */
    data class Experimental(val pkg: String, val name: String, val repo: String, val author: String, val system: String, val systemName: String, val about: String,
        val adrenoOnly: Boolean = false)

    val EXPERIMENTAL = listOf(
        Experimental("com.bachatas4.android.github", "Bachata S4", "JICA98/Bachata-S4", "JICA98", "ps4", "PS4",
            "PlayStation 4 emulator (experimental, ARM64, needs a strong Vulkan GPU). By JICA98, built on shadPS4"),
        Experimental("org.capyps5.emulator", "CapyPS5", "Ghael-V/CapyPS5", "Ghael-V", "ps5", "PS5",
            "PlayStation 5 emulator (beta, ARM64, Adreno 8 Elite tested). By Ghael-V, built on KytyPS5"),
        // 76y70 (owner, 17 Dec): Polar, not in the RJNY pack. Android 13+, Snapdragon only, 12 GB RAM (its own guide). Not crawled yet.
        Experimental(POLAR, "Polar", "hidayat077/Polar", "hidayat077", "switch", "Switch",
            "Plays a set list of Switch and Switch 2 games (experimental, needs Android 13, a Snapdragon chip and 12 GB of memory). By hidayat077, built on Banana Native and nxnative",
            adrenoOnly = true)
    )

    /** The list rows for [EXPERIMENTAL] as raw Obtainium-style JSON (GitHub source, the APK picked by CPU architecture). */
    fun experimentalRaw(e: Experimental): org.json.JSONObject = org.json.JSONObject()
        .put("id", e.pkg).put("url", "https://github.com/${e.repo}").put("author", e.author).put("name", e.name)
        .put("additionalSettings", org.json.JSONObject().put("autoApkFilterByArch", true).put("includePrereleases", false)
            .put("fallbackToOlderReleases", true).put("about", e.about).toString())
        .put("categories", org.json.JSONArray().put("Emulator")).put("overrideSource", "GitHub")
}
