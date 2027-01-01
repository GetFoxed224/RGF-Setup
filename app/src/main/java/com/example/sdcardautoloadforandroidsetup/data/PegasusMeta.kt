package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72c route #3 (AUTOMATION_QUEUE.md "Pegasus", file route proven on the Rotate, alpha16-82): Pegasus reads every
 * *.metadata.pegasus.txt in <its config>/metafiles/, and a collection there can point at any folder (directories:) with its game
 * extensions and a launch command. RGF writes ONE file, rgf.metadata.pegasus.txt, before Pegasus is opened (chmod 666), and
 * nothing in the games folders. Extensions: fixed lists per system (maps/org.pegasus_frontend.android/crawl-alpha16-82-rotate/
 * gen.js ALLOW: every extension found would pick up saves). Launch lines: ES-DE 3.5.0's own Android commands converted for
 * Pegasus (the same file's launch blocks, each resolved to its emulator by `cmd package resolve-activity`, 25/25), for the
 * emulator RGF set up for that system, else RetroArch with a core RGF installs.
 */
object PegasusMeta {
    const val PKG = "org.pegasus_frontend.android"
    const val DIR = "Android/data/$PKG/files/pegasus-frontend"
    const val FILE = "rgf.metadata.pegasus.txt"

    /** One emulator start: its ES-DE label, package and the am start arguments after "-n <component>". */
    data class Launch(val label: String, val pkg: String, val component: String, val args: List<String>)

    private const val RA = "com.retroarch.aarch64"
    private const val RA_ACTIVITY = "com.retroarch.browser.retroactivity.RetroActivityFuture"

    fun retroArch(label: String, core: String) = Launch(label, RA, "$RA/$RA_ACTIVITY", listOf(
        "-e CONFIGFILE /storage/emulated/0/Android/data/$RA/files/retroarch.cfg",
        "-e LIBRETRO /data/data/$RA/cores/${CoreRules.soName(core)}",
        "-e ROM \"{file.path}\""))

    /** Standalone emulators per RGF system key, in ES-DE 3.5.0's order (from the proven file). */
    val STANDALONE: Map<String, List<Launch>> = mapOf(
        "n3ds" to listOf(Launch("Azahar (Standalone)", "org.azahar_emu.azahar", "org.azahar_emu.azahar/org.citra.citra_emu.activities.EmulationActivity",
            listOf("--activity-clear-task", "--activity-clear-top", "-d \"{file.documenturi}\""))),
        "dreamcast" to listOf(Launch("Flycast (Standalone)", "com.flycast.emulator", "com.flycast.emulator/com.flycast.emulator.MainActivity",
            listOf("-a android.intent.action.VIEW", "-d \"{file.documenturi}\""))),
        "atomiswave" to listOf(Launch("Flycast (Standalone)", "com.flycast.emulator", "com.flycast.emulator/com.flycast.emulator.MainActivity",
            listOf("-a android.intent.action.VIEW", "-d \"{file.documenturi}\""))),
        "gc" to listOf(dolphin()), "wii" to listOf(dolphin()),
        "n64" to listOf(Launch("M64Plus FZ (Standalone)", "org.mupen64plusae.v3.fzurita.pro", "org.mupen64plusae.v3.fzurita.pro/paulscode.android.mupen64plusae.SplashActivity",
            listOf("-a android.intent.action.VIEW", "-d \"{file.documenturi}\""))),
        "nds" to listOf(Launch("melonDS (Standalone)", "me.magnum.melonds", "me.magnum.melonds/me.magnum.melonds.ui.emulator.EmulatorActivity",
            listOf("-a me.magnum.melonds.LAUNCH_ROM", "-e uri \"{file.documenturi}\""))),
        "pico8" to listOf(Launch("PICO-8 (Standalone)", "io.wip.pico8", "io.wip.pico8/com.godot.game.GodotAppLauncher", listOf("-d \"{file.documenturi}\""))),
        "ps2" to listOf(Launch("NetherSX2 (Standalone)", "xyz.aethersx2.android", "xyz.aethersx2.android/xyz.aethersx2.android.EmulationActivity",
            listOf("--activity-clear-task", "--activity-clear-top", "-a android.intent.action.MAIN", "-e bootPath \"{file.documenturi}\""))),
        "psp" to listOf(Launch("PPSSPP (Standalone)", "org.ppsspp.ppsspp", "org.ppsspp.ppsspp/org.ppsspp.ppsspp.PpssppActivity",
            listOf("-a android.intent.action.VIEW", "-c android.intent.category.DEFAULT", "-d \"{file.documenturi}\""))),
        "psx" to listOf(Launch("DuckStation (Standalone)", "com.github.stenzek.duckstation", "com.github.stenzek.duckstation/com.github.stenzek.duckstation.EmulationActivity",
            listOf("--activity-clear-task", "--activity-clear-top", "--ez resumeState false", "-e bootPath \"{file.documenturi}\""))),
        "wiiu" to listOf(Launch("Cemu (Standalone)", "info.cemu.cemu", "info.cemu.cemu/info.cemu.cemu.emulation.EmulationActivity", listOf("-d \"{file.documenturi}\"")))
    )

    private fun dolphin() = Launch("Dolphin (Standalone)", "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu/org.dolphinemu.dolphinemu.ui.main.TvMainActivity",
        listOf("-a android.intent.action.MAIN", "-c android.intent.category.LEANBACK_LAUNCHER", "-e AutoStartFile \"{file.documenturi}\""))

    /** RetroArch core per system (ES-DE 3.5.0's default label), used when no standalone is set up. */
    val CORES: Map<String, Pair<String, String>> = linkedMapOf(
        "cps1" to ("FinalBurn Neo" to "fbneo"), "cps2" to ("FinalBurn Neo" to "fbneo"), "cps3" to ("FinalBurn Neo" to "fbneo"),
        "arcade" to ("FinalBurn Neo" to "fbneo"), "neogeo" to ("FinalBurn Neo" to "fbneo"), "mame" to ("MAME 2003-Plus" to "mame2003_plus"),
        "gb" to ("Gambatte" to "gambatte"), "gbc" to ("Gambatte" to "gambatte"), "gba" to ("mGBA" to "mgba"),
        "nes" to ("Nestopia UE" to "nestopia"), "snes" to ("Snes9x - Current" to "snes9x"),
        "lynx" to ("Handy" to "handy"), "virtualboy" to ("Beetle VB" to "mednafen_vb"), "saturn" to ("Beetle Saturn" to "mednafen_saturn"),
        "genesis" to ("Genesis Plus GX" to "genesis_plus_gx"), "mastersystem" to ("Genesis Plus GX" to "genesis_plus_gx"), "segacd" to ("Genesis Plus GX" to "genesis_plus_gx"),
        "sega32x" to ("PicoDrive" to "picodrive"), "pcengine" to ("Beetle PCE" to "mednafen_pce"),
        "n64" to ("Mupen64Plus-Next" to "mupen64plus_next_gles3"), "nds" to ("melonDS" to "melonds"), "dreamcast" to ("Flycast" to "flycast"),
        "atari2600" to ("Stella" to "stella"), "atari5200" to ("a5200" to "a5200"), "atari7800" to ("ProSystem" to "prosystem"),
        "ngp" to ("Beetle NeoPop" to "mednafen_ngp"), "ngpc" to ("Beetle NeoPop" to "mednafen_ngp"),
        "wonderswan" to ("Beetle Cygne" to "mednafen_wswan"), "wonderswancolor" to ("Beetle Cygne" to "mednafen_wswan"),
        "amiga" to ("PUAE" to "puae")
    )

    /** Game extensions per system (gen.js ALLOW; PSX without bin: cue+bin would list twice). */
    val EXTENSIONS: Map<String, String> = mapOf(
        "n3ds" to "3ds cci cia cxi 3dsx app", "lynx" to "lnx o zip 7z", "atomiswave" to "zip 7z chd", "cps1" to "zip 7z", "cps2" to "zip 7z", "cps3" to "zip 7z",
        "dreamcast" to "chd cdi gdi cue m3u zip 7z", "arcade" to "zip 7z", "gb" to "gb zip 7z", "gba" to "gba zip 7z", "gbc" to "gbc gb zip 7z",
        "gc" to "rvz iso gcm ciso gcz wbfs nkit.iso", "mame" to "zip 7z chd", "n64" to "n64 z64 v64 zip 7z", "nds" to "nds zip 7z", "nes" to "nes fds unf unif zip 7z",
        "neogeo" to "zip 7z", "pico8" to "p8 png", "ps2" to "iso chd cso bin gz elf isz", "psp" to "iso cso pbp chd", "psx" to "pbp chd cue m3u iso img ccd",
        "saturn" to "chd cue iso m3u zip 7z", "snes" to "sfc smc fig swc bs zip 7z", "virtualboy" to "vb vboy zip 7z", "wii" to "rvz iso wbfs wia gcz ciso",
        "wiiu" to "wua wud wux rpx", "genesis" to "md gen bin smd zip 7z", "segacd" to "chd cue iso m3u", "pcengine" to "pce zip 7z", "mastersystem" to "sms zip 7z",
        "gamegear" to "gg zip 7z", "ngp" to "ngp zip 7z", "ngpc" to "ngc zip 7z", "wonderswan" to "ws zip 7z", "wonderswancolor" to "wsc zip 7z",
        "sega32x" to "32x zip 7z", "atari2600" to "a26 bin zip 7z", "atari5200" to "a52 bin zip 7z", "atari7800" to "a78 bin zip 7z",
        "amiga" to "adf adz dms fdi ipf hdf hdz lha m3u cue ccd chd iso mds nrg rp9 uae zip 7z"
    )

    val NAMES: Map<String, String> = mapOf("n3ds" to "Nintendo 3DS", "lynx" to "Atari Lynx", "atomiswave" to "Atomiswave", "cps1" to "Capcom Play System",
        "cps2" to "Capcom Play System II", "cps3" to "Capcom Play System III", "dreamcast" to "Sega Dreamcast", "arcade" to "FinalBurn Neo", "gb" to "Game Boy",
        "gba" to "Game Boy Advance", "gbc" to "Game Boy Color", "gc" to "Nintendo GameCube", "mame" to "MAME", "n64" to "Nintendo 64", "nds" to "Nintendo DS",
        "nes" to "Nintendo Entertainment System", "pico8" to "PICO-8", "ps2" to "PlayStation 2", "psp" to "PlayStation Portable", "psx" to "PlayStation",
        "saturn" to "Sega Saturn", "snes" to "Super Nintendo", "virtualboy" to "Virtual Boy", "wii" to "Nintendo Wii", "wiiu" to "Nintendo Wii U",
        "genesis" to "Sega Genesis", "segacd" to "Sega CD", "pcengine" to "TurboGrafx-16", "mastersystem" to "Sega Master System", "gamegear" to "Game Gear",
        "neogeo" to "Neo Geo", "ngp" to "Neo Geo Pocket", "ngpc" to "Neo Geo Pocket Color", "wonderswan" to "WonderSwan", "wonderswancolor" to "WonderSwan Color",
        "sega32x" to "Sega 32X", "atari2600" to "Atari 2600", "atari5200" to "Atari 5200", "atari7800" to "Atari 7800", "amiga" to "Commodore Amiga")

    /** ES-DE's short names (Pegasus themes use them for logos). */
    private val SHORT = mapOf("n3ds" to "3ds", "lynx" to "atarilynx", "pico8" to "pico-8", "arcade" to "fbneo")

    /**
     * The start for [system]: the first standalone that is installed and not failed this run ([usable]), else RetroArch with
     * its core when RetroArch is usable and RGF installs that core ([cores]); null = no way to start its games (not listed).
     */
    fun launchFor(system: String, usable: (String) -> Boolean, cores: Set<String>): Launch? {
        STANDALONE[system].orEmpty().firstOrNull { usable(it.pkg) }?.let { return it }
        val (label, core) = CORES[system] ?: return null
        return if (usable(RA) && core in cores) retroArch(label, core) else null
    }

    /** One collection: [system] (RGF key), [dir] its games folder (absolute, the name as on disk). */
    data class Collection(val system: String, val dir: String, val launch: Launch)

    fun block(c: Collection): String = buildString {
        append("\ncollection: ").append(NAMES[c.system] ?: c.system).append('\n')
        append("shortname: ").append(SHORT[c.system] ?: c.system).append('\n')
        append("extensions: ").append((EXTENSIONS[c.system] ?: "zip 7z").split(' ').joinToString(", ")).append('\n')
        append("directories: ").append(c.dir).append('\n')
        append("# ").append(c.launch.label).append(" (from ES-DE 3.5.0 es_systems.xml)\n")
        append("launch: am start\n  -n ").append(c.launch.component).append('\n')
        c.launch.args.forEach { append("  ").append(it).append('\n') }
    }

    fun file(collections: List<Collection>): String =
        "# Written by RGF Setup: one collection per system folder in the games folder.\n" + collections.sortedBy { (NAMES[it.system] ?: it.system).lowercase() }.joinToString("") { block(it) }

    /** lastrun.log says Pegasus read RGF's file (and finished its search). */
    fun readByPegasus(log: String): Boolean = log.contains("Pegasus Metafiles: Found") && log.contains(FILE) && log.contains("Finished searching")

    /** A warning or error line in lastrun.log about RGF's file. */
    fun complaint(log: String): String? = log.lines().firstOrNull { (it.contains("[w]") || it.contains("[e]")) && it.contains(FILE) }?.trim()

    /** "Pegasus: 25 systems listed (launch lines for DuckStation: psx; ...)". */
    // 72q (Pegasus-launch, RP6): the launch line each system uses, not a claim that games start (that needs Pegasus' folder grants).
    fun resultLine(collections: List<Collection>): String = "Pegasus: ${collections.size} systems listed (launch lines for " +
        collections.groupBy { it.launch.label.removeSuffix(" (Standalone)") }.entries.joinToString("; ") { (l, cs) -> "$l: " + cs.joinToString(", ") { SHORT[it.system] ?: it.system } } + ")"
}
