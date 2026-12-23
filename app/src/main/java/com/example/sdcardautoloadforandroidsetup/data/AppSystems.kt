package com.example.sdcardautoloadforandroidsetup.data

/**
 * What each app plays or does, in a beginner's words, for the Apps tab ("Azahar" alone doesn't say 3DS).
 * Icons for apps that aren't installed are in assets/icons/<package>.png (96 px): taken from the app on an RG557
 * (as Android draws it) or from the app's own GitHub repo, 26 Nov 2026. Only used to show which app is which.
 */
object AppSystems {
    private val PLAYS = mapOf(
        "aenu.aps3e" to "PlayStation 3",
        "com.armsx3" to "PlayStation 3",
        "com.nanodata.armsx" to "PlayStation",
        "com.github.stenzek.duckstation" to "PlayStation",
        "com.armsx2" to "PlayStation 2",
        "xyz.aethersx2.android" to "PlayStation 2",
        "xyz.aethersx2.tturnip" to "PlayStation 2",
        "xyz.aethersx2.cturnip" to "PlayStation 2",
        "org.ppsspp.ppsspp" to "PSP",
        "org.ppsspp.ppssppgold" to "PSP",
        "io.recompiled.redream" to "Dreamcast",
        "org.vita3k.emulator" to "PS Vita",
        "org.azahar_emu.azahar" to "3DS",
        "io.github.rfandango.azahar" to "3DS", // Azahar RF (1.0.1, owner)
        "io.github.azaharplus.android" to "3DS", // AzaharPlus (coexist build, owner 22 Dec 2026)
        "io.github.lime3ds.android" to "3DS", // Azahar 2123.x under its old Lime3DS id (75p)
        "org.citra.emu" to "3DS",
        "me.magnum.melonds" to "DS",
        "me.magnum.melondualds" to "DS (two screens)",
        "info.cemu.cemu" to "Wii U",
        "org.dolphinemu.dolphinemu" to "GameCube & Wii",
        "dev.eden.eden_emulator" to "Switch",
        "dev.igawa6.edenduo" to "Switch (two screens)",
        "dev.lemon.lemon_emulator" to "Switch",
        "io.github.gopher64.gopher64" to "Nintendo 64",
        "org.mupen64plusae.v3.fzurita.pro" to "Nintendo 64",
        "com.flycast.emulator" to "Dreamcast & arcade",
        "com.rfandango.haku_x" to "Xbox",
        "com.izzy2lost.x1box" to "Xbox",
        "emu.x360mobile.com" to "Xbox 360",
        "xendroid.compose" to "Xbox 360",
        "com.xgdtool.android" to "Converts Xbox / Xbox 360 games (tool)",
        "com.retroarch.aarch64" to "Retro systems: NES to PS1, arcade",
        "app.gamenative" to "PC games (Steam)",
        "com.droiddeck.launcher" to "PC games",
        "org.es_de.frontend" to "Game launcher",
        "com.neogamelab.neostation" to "Game launcher",
        "com.magneticchen.daijishou" to "Game launcher",
        "com.retrohrai.launcher" to "Game launcher",
        "dev.cannoli.scorza" to "Game launcher",
        "dev.imranr.obtainium" to "Keeps your apps up to date",
        // The rest of the Obtainium Emulation Pack (install only).
        "me.magnum.melonds.nightly" to "DS (test builds)",
        "com.virtualapplications.play" to "PlayStation 2",
        "net.rpcsx" to "PlayStation 3",
        "com.bachatas4.android.github" to "PlayStation 4 (experimental)",
        "org.capyps5.emulator" to "PlayStation 5 (experimental)",
        "com.joeysretro.joey64" to "Nintendo 64",
        "com.pokedaisy.app" to "Game Boy Pokémon (with a companion screen)",
        "dev.nxnative.android.peanuts" to "Switch (your own games, built to run natively)",
        "dev.polar.android" to "Switch and Switch 2 (experimental)",
        "org.citron.citron_emu" to "Switch",
        "com.izzy2lost.x1box" to "Xbox",
        "org.scummvm.scummvm" to "Classic PC adventure games",
        "com.winlator" to "PC games (Windows)",
        "com.winlator.cmod" to "PC games (Windows)",
        "com.winlator.ludashi" to "PC games (Windows)",
        "gamehub.lite" to "PC games",
        "io.wip.pico8" to "PICO-8",
        "com.limelight" to "Streams games from your PC",
        "com.limelight.noir" to "Streams games from your PC",
        "org.pegasus_frontend.android" to "Game launcher",
        "com.nendo.argosy" to "Game launcher (RomM)",
        "rip.moth.cocoonshell" to "Game launcher",
        "com.iisulauncher" to "Game launcher",
        "fyi.slot.konkr" to "Game launcher (cartridges)",
        "com.radikal.gamelauncher" to "Game launcher",
        "com.chrisproduction.digibitplay" to "Game launcher",
        "com.retroidpocket.gamelauncher" to "Game launcher",
        "com.anbernic.home" to "Game launcher",
        "com.explusalpha.GbaEmu" to "Game Boy Advance", "com.explusalpha.GbcEmu" to "Game Boy / Game Boy Color",
        "com.explusalpha.MdEmu" to "Mega Drive / Genesis, Master System", "com.explusalpha.MsxEmu" to "MSX",
        "com.explusalpha.NeoEmu" to "Neo Geo", "com.explusalpha.NesEmu" to "NES", "com.explusalpha.NgpEmu" to "Neo Geo Pocket",
        "com.PceEmu" to "PC Engine", "com.explusalpha.Snes9xPlus" to "SNES",
        "com.k2.consolelauncher" to "Game launcher",
        "jr.brian.home" to "Game launcher",
        "pup.app.mimir" to "Game launcher",
        "org.force9.starboard" to "Game launcher",
        "com.esde.companion" to "ES-DE helper",
        "com.quantumsoul.esde_android" to "Puts Android apps in ES-DE",
        "com.github.catfriend1.syncthingfork" to "Syncs your saves between devices",
        "com.raofflineproxy" to "RetroAchievements offline",
        SpeakerEq.PACKAGE to "Better speaker sound (Retroid Pocket 5 / Flip 2)",
        "it.ottaviomiele.chd" to "Shrinks disc games (CHD)",
        "de.langerhans.odintools" to "Odin handheld settings",
        "com.moonbench.bifrost" to "Handheld tweaks",
        "com.producdevity.emureadylite" to "Emulator settings guide",
        "app.nanostack.pixelguide" to "Pixel art guide",
        "local.nova.diagnostic" to "Screen check",
        "com.med.sleepmanager" to "Sleep settings",
        "xyz.blacksheep.mjolnir" to "Handheld tool",
        "com.kei.pulse" to "Handheld performance tool",
        "games.portallauncher.app" to "Native ports of console and PC games",
        "recompa" to "Native ports of classic games",
        "org.emunix.unipatcher" to "Applies game patches"
    )

    /** What [pkg] plays ("" = not known). */
    fun plays(pkg: String): String = PLAYS[pkg] ?: DualScreenApps.PLAYS[pkg].orEmpty()

    /** The name shown for an app: "Cemu (DS)" reads like Nintendo DS to a beginner (it's the dual-screen build of the Wii U emulator). */
    fun shownName(pkg: String, name: String): String = if (pkg == "info.cemu.cemu") "Cemu" else name
}
