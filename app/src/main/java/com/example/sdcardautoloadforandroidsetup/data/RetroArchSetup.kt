package com.example.sdcardautoloadforandroidsetup.data

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Sets RetroArch up without the user touching it, the way its Online Updater would:
 * downloads the libretro asset packs (menu assets, core info, controller profiles, cheats,
 * databases, overlays, GLSL shaders) into shared storage, then points retroarch.cfg at them,
 * at the card's ROM folder, and at save/state folders (on the card if chosen).
 *
 * Cores are not handled here: Android only lets RetroArch load cores from its private folder,
 * which needs RetroArch's own Core Downloader.
 */
class RetroArchSetup(private val access: StorageAccess, private val downloader: AppDownloader) {
    /** This handheld's chip names (SOC model, board, hardware), for chip-keyed settings. */
    private fun chipCodes(): List<String> = DeviceInfo.chipCodes()

    companion object {
        const val PACKAGE = "com.retroarch.aarch64"
        const val CFG = "Android/data/$PACKAGE/files/retroarch.cfg"
        private const val BUILDBOT = "https://buildbot.libretro.com/assets/frontend/"

        /** The BIOS files RetroArch's usual cores look for, by name. */
        internal val CORE_BIOS = Regex("""(?i)(scph.*\.bin|ps-.*\.bin|psxonpsp660\.bin|sega_101\.bin|mpr-.*|saturn_bios\.bin|bios_CD_[EUJ]\.bin|syscard[123].*\.pce|gexpress\.pce|gba_bios\.bin|gbc?_bios\.bin|bios[79]\.bin|firmware\.bin|disksys\.rom|neogeo\.zip|lynxboot\.img|kick.*\.(rom|a500|a600|a1200|a4000|cdtv|cd32|cd32\.ext)|amiga-(os|ext)-.*\.rom|rom\.key|(5200|7800.*)\.(rom|bin)|coleco.*\.rom|panafz.*\.bin|3do_.*)""")
        /** Asset pack -> folder under internal RetroArch/ and the retroarch.cfg key that points at it. */
        val PACKS = listOf(
            Triple("assets", "assets", "assets_directory"),
            Triple("info", "info", "libretro_info_path"),
            Triple("autoconfig", "autoconfig", "joypad_autoconfig_dir"),
            Triple("cheats", "cheats", "cheat_database_path"),
            Triple("database-rdb", "database/rdb", "content_database_path"),
            Triple("database-cursors", "database/cursors", "cursor_directory"),
            Triple("overlays", "overlays", "overlay_directory"),
            Triple("shaders_glsl", "shaders", "video_shader_dir")
        )
        /** 76x7: libretro's slang shader pack (54 MB), for the vulkan and glcore drivers. */
        val SLANG_PACK = Triple("shaders_slang", "shaders_slang", "video_shader_dir")

        /**
         * 76x7: the slang preset with the same look as a GLSL one (names checked in libretro/slang-shaders, 7 Dec 2026:
         * all ten exist; only zfast_crt_geo is spelled zfast-crt-geo there).
         */
        fun slangName(glslp: String): String = glslp.replace("zfast_crt_geo", "zfast-crt-geo").removeSuffix(".glslp") + ".slangp"

        // ---- Template from Retro Game Corps' RetroArch Starter Guide (updated Mar 2025) and
        // Android Emulation Starter Guide (updated Feb 2026). Setting names and values checked
        // against RetroArch's source and a real retroarch.cfg (RetroArch 1.22.2), 22 Nov 2026.

        /** Global settings (retroarch.cfg). */
        val GUIDE_GLOBALS = linkedMapOf(
            "menu_driver" to "xmb",                       // guide author's preferred menu
            "aspect_ratio_index" to "22",                 // "Core Provided"
            "video_scale_integer" to "false",
            "quit_press_twice" to "false",                // Confirm Quit off
            "input_menu_toggle_gamepad_combo" to "7",     // hold Start (2 seconds) opens the menu
            "savestate_auto_save" to "true",              // auto save state on exit...
            "savestate_auto_load" to "true",              // ...and load it on launch
            "rewind_enable" to "false",                   // only per core (see overrides)
            "run_ahead_enabled" to "false",
            "input_overlay_hide_when_gamepad_connected" to "true",
            "network_on_demand_thumbnails" to "true",
            "content_show_explore" to "false",
            "content_show_favorites" to "false",
            "content_show_images" to "false",
            "content_show_music" to "false",
            "content_show_netplay" to "false"
        )

        /**
         * Hotkey -> RetroPad button it's bound to (always held with Hotkey Enable = Select).
         * Start quits RetroArch rather than closing the game, because ES-DE is the frontend.
         */
        val GUIDE_HOTKEYS = linkedMapOf(
            "enable_hotkey" to "select",
            "toggle_fast_forward" to "r2",
            "rewind" to "l2",
            "load_state" to "l",
            "save_state" to "r",
            "fps_toggle" to "y",
            "reset" to "b",
            "exit_emulator" to "start",
            "menu_toggle" to "x",
            "runahead_toggle" to "up"
        )

        /** Hotkeys the owner wants left unbound (volume: never needed on a handheld). */
        val GUIDE_UNBOUND = listOf("volume_up", "volume_down")

        /**
         * Cores to install per system, for the core-install step (not built yet). The first one is
         * the default; the rest are installed but only used when needed (owner: Beetle Saturn by
         * default, YabaSanshiro downloaded too). From the Retro Game Corps lists.
         */
        val GUIDE_CORES = linkedMapOf(
            "arcade" to listOf("fbneo", "mame2003_plus"),
            "neogeo" to listOf("fbneo"),
            "amiga" to listOf("puae"),
            "dos" to listOf("dosbox_pure"),
            "pcengine" to listOf("mednafen_pce"),
            "gb" to listOf("gambatte"),
            "gbc" to listOf("gambatte"),
            "gba" to listOf("mgba"),
            "virtualboy" to listOf("mednafen_vb"),
            "nds" to listOf("melonds"),
            "nes" to listOf("nestopia"),
            "snes" to listOf("snes9x"),
            "n64" to listOf("parallel_n64", "mupen64plus_next_gles3"),
            "scummvm" to listOf("scummvm"),
            "genesis" to listOf("genesis_plus_gx"),
            "mastersystem" to listOf("genesis_plus_gx"),
            "segacd" to listOf("genesis_plus_gx"),
            "sega32x" to listOf("picodrive"),
            "saturn" to listOf("mednafen_saturn", "yabasanshiro"),
            "dreamcast" to listOf("flycast"),
            "psx" to listOf("mednafen_psx_hw", "swanstation")
        )

        /** Cheat folders of systems none of [GUIDE_CORES] plays (about 7,500 files). */
        private val NO_CORE_CHEATS = listOf("Sinclair - ", "Sony - PlayStation Portable", "Microsoft - MSX", "Atari - ", "Coleco - ", "Amstrad - ",
            "Bandai - ", "Mattel - ", "SNK - Neo Geo Pocket", "Thomson - ", "TIC-80", "PrBoom", "Wolfenstein", "PuzzleScript", "ChaiLove")

        private val LIGHT = mapOf("rewind_enable" to "true", "run_ahead_enabled" to "true")

        /** Core name (folder under config/) -> settings for that core only. */
        val GUIDE_CORE_OVERRIDES = linkedMapOf(
            "Nestopia" to LIGHT,
            "Snes9x" to LIGHT,
            "Gambatte" to LIGHT,
            "Genesis Plus GX" to LIGHT,
            "Beetle PCE Fast" to LIGHT,
            "Beetle PCE" to LIGHT,
            "YabaSanshiro" to mapOf("savestate_auto_save" to "false", "savestate_auto_load" to "false"),
            "Mupen64Plus-Next" to mapOf("input_poll_type_behavior" to "0"), // early polling
            "ParaLLEl N64" to mapOf("input_poll_type_behavior" to "0")
        )
    }

    class Result(val packsUpdated: Int, val packsFailed: Int, val settingsChanged: Int)

    /**
     * Screen shape. [INHERIT] (the owner's default for new choices, 24 Nov 2026) leaves each emulator's own
     * setting exactly as it is; [ORIGINAL] is the game's own shape; [STRETCH] fills the screen.
     */
    enum class Shape(val label: String) {
        INHERIT("Leave as it is"),
        ORIGINAL("Original shape"),
        STRETCH("Stretch to fill")
    }

    /**
     * The shader looks to choose from, light to heavy: [crtPreset] goes on TV-console cores, [lcdPreset] on
     * handheld ones (paths inside the glsl shader pack, RetroArch/shaders). [minTier] is the lowest
     * [DeviceInfo] tier it is recommended for; a lower chip may still pick it.
     *
     * Every preset was checked to exist in https://github.com/libretro/glsl-shaders (24 Nov 2026); all are
     * single-pass. The tiers come from reading the shader code, not from measuring. What a shader costs per frame:
     *  - output pixels: the pass runs once per screen pixel, so 1080p costs 2.25x 720p, whatever the console;
     *  - texture reads per pixel (memory bandwidth, the weak spot of small Mali GPUs);
     *  - pow() and sin() per pixel (gamma and filter maths, in highp on GLES);
     *  - extra passes: each adds another render target (why crt-royale and guest-dr-venom are not offered).
     * zfast_crt, zfast_crt_geo: a read or so, no pow. crt-easymode, crt-aperture: several reads, gamma pow, sin.
     * crt-lottes: a wide filter plus bloom, 20 or more reads with pow (its author calls it unoptimized).
     */
    enum class ShaderSet(val label: String, val crtPreset: String?, val lcdPreset: String?, val minTier: Int) {
        NONE("No shaders", null, null, 1),
        /** Exactly what `shaders = true` has always written. */
        LIGHT("Light scanlines", "crt/zfast-crt.glslp", "handheld/lcd3x.glslp", 1),
        CURVED("Curved CRT", "crt/zfast_crt_geo.glslp", "handheld/lcd1x.glslp", 2),
        SHARP("Sharp CRT", "crt/crt-easymode.glslp", "handheld/zfast-lcd.glslp", 3),
        APERTURE("Trinitron-style (aperture grille)", "crt/crt-aperture.glslp", "handheld/lcd-grid-v2.glslp", 3),
        ARCADE("Arcade monitor (heavy)", "crt/crt-lottes.glslp", "handheld/lcd-grid-v2.glslp", 4);

        companion object {
            /** The set to preselect for a chip: light unless the chip has room to spare. */
            fun defaultFor(tier: Int): ShaderSet = when {
                tier >= 4 -> APERTURE
                tier == 3 -> SHARP
                else -> LIGHT
            }
        }
    }

    /**
     * The wizard's look-and-feel choices: [stretch] fills the screen instead of the original shape,
     * [shaders] puts an LCD shader on handheld systems and a CRT one on TV consoles, [fastForward] keeps
     * Select + R2 as fast forward (false unbinds it).
     *
     * [shape] and [shaderSet] replace the two older booleans when given; null (older callers) means
     * [stretch] -> STRETCH/ORIGINAL and [shaders] -> LIGHT/NONE, as before. Read [effectiveShape] and
     * [effectiveShaders], never the raw fields.
     */
    data class Look(
        val stretch: Boolean = false,
        val shaders: Boolean = true,
        val fastForward: Boolean = true,
        val shape: Shape? = null,
        val shaderSet: ShaderSet? = null
    ) {
        val effectiveShape: Shape get() = shape ?: if (stretch) Shape.STRETCH else Shape.ORIGINAL
        val effectiveShaders: ShaderSet get() = shaderSet ?: if (shaders) ShaderSet.LIGHT else ShaderSet.NONE
    }

    /** True on chips where Vulkan is the standard (owner rule, 76x7: Snapdragon 865 and stronger). */
    private val vulkanChip: Boolean get() = DeviceInfo.vulkanStandard(chipCodes())

    /** The asset packs for this chip: on a Vulkan chip the slang shader pack (Vulkan can't load GLSL presets) instead of GLSL. */
    fun packs(vulkan: Boolean = vulkanChip): List<Triple<String, String, String>> =
        if (!vulkan) PACKS else PACKS.map { if (it.first == "shaders_glsl") SLANG_PACK else it }

    /** Cores of handheld systems (LCD shader) and of TV consoles (CRT shader), by RetroArch's core folder name. */
    private val LCD_CORES = listOf("Gambatte", "mGBA", "Beetle VB", "Beetle Lynx", "Beetle WonderSwan", "Beetle NeoPop", "Handy", "Gearboy", "SameBoy", "VBA-M", "PokeMini")
    private val CRT_CORES = listOf("Nestopia", "Snes9x", "Genesis Plus GX", "PicoDrive", "Beetle PCE Fast", "Beetle PCE", "FinalBurn Neo",
        "MAME 2003-Plus", "Beetle PSX HW", "SwanStation", "Beetle Saturn", "YabaSanshiro", "Flycast", "Mupen64Plus-Next", "ParaLLEl N64", "Stella", "ProSystem")

    /**
     * Per-core shader presets (config/<Core>/<Core>.glslp) pointing at the shader pack, so each system
     * gets its own look. [ShaderSet.NONE] removes the presets Golden Card wrote. A preset is only replaced or
     * removed when its whole text is one Golden Card writes (any set's), so the owner's own is never touched.
     * Returns files changed.
     */
    private fun writeShaderPresets(configDir: File, shaderDir: File, set: ShaderSet, slang: Boolean = false): Int {
        fun name(p: String) = if (slang) slangName(p) else p
        fun text(preset: String) = "#reference \"${File(shaderDir, name(preset)).absolutePath}\"\n"
        val own = ShaderSet.values().flatMap { listOfNotNull(it.crtPreset, it.lcdPreset) }.map { text(it) }.toSet()
        var n = 0
        for ((cores, preset) in listOf(LCD_CORES to set.lcdPreset, CRT_CORES to set.crtPreset)) for (core in cores) {
            val f = File(File(configDir, core), if (slang) "$core.slangp" else "$core.glslp")
            try {
                val old = if (f.exists()) f.readText() else null
                if (old != null && old !in own) continue // the owner's own preset: never replaced or removed
                if (preset == null) {
                    if (old != null && f.delete()) n++
                } else if (old != text(preset) && File(shaderDir, name(preset)).isFile) {
                    f.parentFile?.mkdirs(); f.writeText(text(preset)); n++
                }
            } catch (_: Exception) {}
        }
        return n
    }

    /** A game controller connected to the handheld (from Android's InputManager). */
    data class Controller(val name: String, val vendorId: Int, val productId: Int)

    /**
     * Finds RetroArch's autoconfig profile for a connected controller (by vendor/product id, then
     * by name) and returns its file name and `key = value` pairs. Its button codes say which
     * physical button is RetroPad A, B, Select and so on, so hotkeys land on the right buttons.
     */
    internal fun findControllerProfile(autoconfig: File, controllers: List<Controller>): Pair<String, Map<String, String>>? {
        val files = File(autoconfig, "android").listFiles { f -> f.isFile && f.name.endsWith(".cfg") }.orEmpty()
        val parsed = files.map { it.name to parseCfg(it.readText()) }
        for (c in controllers) {
            parsed.firstOrNull { (_, m) ->
                m["input_vendor_id"] == c.vendorId.toString() && m["input_product_id"] == c.productId.toString()
            }?.let { return it }
            parsed.firstOrNull { (_, m) -> m["input_device"].equals(c.name, ignoreCase = true) }?.let { return it }
        }
        return null
    }

    /**
     * A standard Android-gamepad autoconfig for a pad RetroArch has no profile for. RetroPad uses
     * Nintendo positions: B = south (Android BUTTON_A 96), A = east (97), Y = west (BUTTON_X 99),
     * X = north (100); shoulders 102-105, sticks 106-107, Start 108, Select 109; D-pad as hat 0.
     */
    private fun writeGenericProfile(dir: File, c: Controller, log: (String, Boolean) -> Unit): Pair<String, Map<String, String>>? {
        val m = linkedMapOf(
            "input_driver" to "android", "input_device" to c.name,
            "input_vendor_id" to c.vendorId.toString(), "input_product_id" to c.productId.toString(),
            "input_b_btn" to "96", "input_a_btn" to "97", "input_y_btn" to "99", "input_x_btn" to "100",
            "input_l_btn" to "102", "input_r_btn" to "103", "input_l2_btn" to "104", "input_r2_btn" to "105",
            "input_l3_btn" to "106", "input_r3_btn" to "107", "input_start_btn" to "108", "input_select_btn" to "109",
            "input_up_btn" to "h0up", "input_down_btn" to "h0down", "input_left_btn" to "h0left", "input_right_btn" to "h0right",
            "input_l_x_plus_axis" to "+0", "input_l_x_minus_axis" to "-0", "input_l_y_plus_axis" to "+1", "input_l_y_minus_axis" to "-1",
            "input_r_x_plus_axis" to "+2", "input_r_x_minus_axis" to "-2", "input_r_y_plus_axis" to "+3", "input_r_y_minus_axis" to "-3"
        )
        val name = c.name.replace(Regex("[^A-Za-z0-9 _-]"), "").ifBlank { "Handheld" } + ".cfg"
        return try {
            access.writeBytes(File(dir, name), m.entries.joinToString("\n", postfix = "\n") { "${it.key} = \"${it.value}\"" }.toByteArray())
            log("RetroArch: no profile existed for ${c.name}, so RGF Setup wrote a standard one (autoconfig/android/$name)", false)
            name to m
        } catch (e: Exception) { log("RetroArch: couldn't write a controller profile (${e.localizedMessage})", true); null }
    }

    private fun parseCfg(text: String): Map<String, String> =
        text.lines().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i <= 0 || line.trimStart().startsWith("#")) null
            else line.substring(0, i).trim() to line.substring(i + 1).trim().trim('"')
        }.toMap()

    /**
     * Per-core settings files (RetroArch "core overrides", config/<Core>/<Core>.cfg), merged into
     * any existing ones: rewind + run-ahead on light cores, no auto save states on YabaSanshiro
     * (it crashes when closing), early input polling for the N64 cores (controls can stop
     * responding when launched from a frontend). Returns how many files were written.
     */
    private fun writeCoreOverrides(configDir: File, backupDir: File): Int {
        var n = 0
        for ((core, values) in GUIDE_CORE_OVERRIDES) {
            try {
                val f = File(File(configDir, core), "$core.cfg")
                f.parentFile?.mkdirs()
                val old = if (f.isFile) f.readText() else ""
                val (text, changed) = setKeys(old, values)
                // Review finding 9: a file that is already there (maybe the user's) is copied once before it is changed.
                if (changed > 0 && f.isFile) {
                    val bak = File(backupDir, "core-overrides/$core.cfg")
                    if (!bak.isFile) { bak.parentFile?.mkdirs(); bak.writeText(old); if (bak.readText() != old) continue }
                }
                if (changed > 0) { f.writeText(text.trimStart('\n') + if (text.endsWith("\n")) "" else "\n"); n++ }
            } catch (_: Exception) {
            }
        }
        return n
    }

    /**
     * @param savesOnCard put saves and states in <card>/RetroArch/{saves,states} (created if missing).
     * @param backupDir where the old retroarch.cfg is saved before it's changed.
     */
    fun apply(
        sdRoot: File,
        savesOnCard: Boolean,
        controllers: List<Controller>,
        /** The built-in pad has no analog sticks (D-pad only, e.g. Konkr Pocket Block). */
        dpadOnly: Boolean = false,
        workDir: File,
        backupDir: File,
        log: (String, Boolean) -> Unit,
        status: (String) -> Unit,
        /** Null = leave the screen shape, shaders and fast forward as they are. */
        look: Look? = null,
        /** The packs already being fetched ([startPacks]); null = fetch them now. */
        packs: PackFetch? = null,
        /** 75m: which key is the printed A (Nintendo: right button; Xbox: bottom button). */
        layout: ButtonLayout = ButtonLayout.NINTENDO
    ): Result {
        val base = access.resolve("RetroArch")
        val settings = linkedMapOf<String, String>()

        // 1. Asset packs (usually already under way: started at the beginning of the run).
        var updated = 0; var failed = 0
        val fetch = packs ?: startPacks(workDir)
        try {
            for ((name, folder, key) in packs()) {
                val f = fetch.results.getValue(name)
                try {
                    while (true) try {
                        if (f.get(700, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                            updated++
                            log("RetroArch: installed $name into RetroArch/$folder", false)
                        }
                        break
                    } catch (_: java.util.concurrent.TimeoutException) { status(fetch.progress()) }
                    settings[key] = File(base, folder).absolutePath
                } catch (e: java.util.concurrent.ExecutionException) {
                    failed++
                    log("RetroArch: couldn't get $name (${e.cause?.localizedMessage})", true)
                }
            }
        } finally { fetch.stop() }

        // 2. Folders: ROMs on the card, saves/states on the card or internal.
        val roms = RomFolders.romsRoot(sdRoot.path) // build 71: nested Roms/roms too
        if (roms != null) settings["rgui_browser_directory"] = roms.absolutePath
        else log("RetroArch: no ROMs folder on the card, so its file browser was left as it was", true)

        val savesRoot = if (savesOnCard) AppHome.dir(sdRoot, "RetroArch") else base
        val saves = File(savesRoot, "saves"); val states = File(savesRoot, "states")
        listOf(saves, states).forEach { d ->
            if (!d.isDirectory && !d.mkdirs()) log("RetroArch: couldn't create ${d.absolutePath}", true)
        }
        settings["savefile_directory"] = saves.absolutePath
        settings["savestate_directory"] = states.absolutePath
        // BIOS: read straight from the card's own folder; RetroArch/system only if the card has none.
        val ownSystem = File(base, "system")
        val cardBios = BiosDeployer.cardBiosDir(sdRoot)
        settings["system_directory"] = (cardBios ?: ownSystem).absolutePath

        // 2b. The Retro Game Corps template: global settings and hotkeys.
        settings.putAll(GUIDE_GLOBALS)
        // No sticks: the D-pad also acts as the left analog stick (N64, PS1 analog, 3D games).
        if (dpadOnly) { settings["input_player1_analog_dpad_mode"] = "1"; log("D-pad-only handheld: RetroArch's D-pad also works as the left stick", false) }
        for (hk in GUIDE_UNBOUND) {
            settings["input_${hk}_btn"] = "nul"; settings["input_${hk}_axis"] = "nul"
        }
        var profile = findControllerProfile(File(base, "autoconfig"), controllers)
        if (profile == null && controllers.isNotEmpty()) {
            // No RetroArch profile for this pad (e.g. the Konkr's "AYANEO Controller"): write a standard
            // Android one (Android button codes, D-pad as hat) so RetroArch maps the pad and hotkeys work.
            profile = writeGenericProfile(File(base, "autoconfig/android"), controllers.first(), log)
        }
        // 75m (owner, 3 Dec): the button layout. RetroPad A (and the hotkeys on the face buttons) follow the printed labels: the
        // profile's face buttons are swapped in the file once (backed up) when the layout is Xbox, and back when it is Nintendo.
        profile?.let { pr ->
            val adj = ButtonLayoutRules.retroProfile(pr.second, layout)
            if (adj != pr.second) {
                val f = File(base, "autoconfig/android/${pr.first}")
                try {
                    val old = String(access.readBytes(f))
                    val bak = File(backupDir, "autoconfig/${pr.first}")
                    if (!bak.exists()) { bak.parentFile?.mkdirs(); bak.writeText(old) }
                    access.writeBytes(f, ButtonLayoutRules.retroProfileText(old, layout).toByteArray())
                    log("RetroArch: controller profile ${pr.first} set to the ${layout.label} layout (face buttons: a=${adj["input_a_btn"]} b=${adj["input_b_btn"]} x=${adj["input_x_btn"]} y=${adj["input_y_btn"]}; old copy in ${backupDir.name})", false)
                    profile = pr.first to adj
                } catch (e: Exception) { log("RetroArch: couldn't set the button layout in ${pr.first} (${e.localizedMessage}); its face buttons were left as they were", true) }
            }
        }
        settings[ButtonLayoutRules.MENU_SWAP_KEY] = ButtonLayoutRules.MENU_SWAP_VALUE // the printed A confirms in the menu in both layouts
        if (profile == null) {
            log("RetroArch: no controller profile matched this handheld's controls, so hotkeys were left as they were", true)
        } else {
            log("RetroArch: using controller profile ${profile.first} for hotkeys", false)
            for ((hotkey, role) in GUIDE_HOTKEYS) {
                val btn = profile.second["input_${role}_btn"]
                val axis = profile.second["input_${role}_axis"]
                when {
                    btn != null -> { settings["input_${hotkey}_btn"] = btn; settings["input_${hotkey}_axis"] = "nul" }
                    axis != null -> { settings["input_${hotkey}_axis"] = axis; settings["input_${hotkey}_btn"] = "nul" }
                }
            }
        }
        if (look?.fastForward == false) { settings["input_toggle_fast_forward_btn"] = "nul"; settings["input_toggle_fast_forward_axis"] = "nul" }
        // 2c. The wizard's look and feel.
        val configDir = File(base, "config")
        val hasCfg = access.exists(access.resolve(CFG))
        var driver = if (!hasCfg) "" else try {
            parseCfg(String(access.readBytes(access.resolve(CFG))))["video_driver"].orEmpty()
        } catch (_: Exception) { "" }
        // 76x6 (Odin 3 Portal, 7 Dec 2026, MEASURED n=1): on the Snapdragon 8 Elite family, RetroArch's default "gl" driver
        // runs the game but draws a black picture; "vulkan" shows it. Only "gl" or unset is changed: a driver the user picked stays.
        // Outside the look-and-feel block so a one-app run does it too.
        // 76x7 (owner rule, 7 Dec 2026): Vulkan on Snapdragon 865 and stronger, OpenGL ("gl") on every other chip. Only "gl",
        // "vulkan" or unset is switched; another driver (glcore...) stays.
        val vulkan = vulkanChip
        if (vulkan && (driver == "" || driver == "gl")) {
            settings["video_driver"] = "vulkan"; driver = "vulkan"
            log("RetroArch: video driver set to Vulkan (the standard on this chip)", false)
        } else if (!vulkan && driver == "vulkan") {
            settings["video_driver"] = "gl"; driver = "gl"
            log("RetroArch: video driver set to OpenGL (the standard on this chip)", false)
        } else if (driver != "") log("RetroArch: video driver $driver (kept)", false)
        if (look != null) {
            when (look.effectiveShape) {
                Shape.STRETCH -> settings["aspect_ratio_index"] = "24"  // Full (stretch)
                Shape.ORIGINAL -> settings["aspect_ratio_index"] = "22" // Core provided
                Shape.INHERIT -> settings.remove("aspect_ratio_index")
            }
            val set = look.effectiveShaders
            // .glslp presets only load on the "gl" driver (the Android default); vulkan and glcore need slang ones (76x7: the slang
            // pack is fetched on Vulkan chips, packs()).
            val slang = driver == "vulkan" || driver == "glcore"
            val shaderDir = File(base, if (slang) SLANG_PACK.second else "shaders")
            if (set != ShaderSet.NONE && driver != "" && driver != "gl" && !slang) {
                log("RetroArch: its video driver is $driver, which can't use these shaders, so shaders were left alone", false)
            } else if (set != ShaderSet.NONE && slang && !access.exists(shaderDir)) {
                log("RetroArch: its video driver is $driver and the slang shader pack isn't there, so shaders were left alone", false)
            } else {
                settings["video_shader_enable"] = if (set != ShaderSet.NONE) "true" else "false"
                if (hasCfg) {
                    val presets = writeShaderPresets(configDir, shaderDir, set, slang)
                    if (presets > 0) log(if (set != ShaderSet.NONE) "RetroArch: ${set.label} on TV consoles, LCD shader on handheld systems ($presets core(s))"
                        else "RetroArch: removed RGF Setup's shaders ($presets core(s))", false)
                }
            }
        } else settings.remove("aspect_ratio_index")
        val overrides = writeCoreOverrides(configDir, backupDir)
        if (overrides == 0) log("RetroArch: its per-core settings were already in place", false)
        else log("RetroArch: wrote per-core settings for $overrides core(s) (rewind and run-ahead for SNES-era and older, Saturn and N64 fixes)", false)

        // 3. Write retroarch.cfg (RetroArch rewrites it when it closes, so stop it first).
        ShizukuShell.run("am force-stop $PACKAGE")
        val cfg = access.resolve(CFG)
        if (!access.exists(cfg)) {
            log("RetroArch: no retroarch.cfg yet (open RetroArch once, then run Set Up again)", true)
            return Result(updated, failed, 0)
        }
        val old = try { String(access.readBytes(cfg)) } catch (e: StorageAccess.LockedSettings) {
            // Anbernic's built-in RetroArch (RG557, 27 Nov): its own retroarch.cfg is private (rw-rw---- for its uid only), but the
            // configs Anbernic's launcher starts games with are open to everyone: files/cfg/<SYSTEM>/<core>.so/retroarch.cfg.
            val n = applyToLauncherConfigs(settings, backupDir, log)
            if (n == 0) throw e
            log("RetroArch: its own retroarch.cfg is private on this handheld (RetroArch's own menu and ES-DE use that one, so set those by hand)", false)
            return Result(updated, failed, n)
        }
        try {
            backupDir.mkdirs()
            File(backupDir, "retroarch.cfg").writeText(old)
        } catch (e: Exception) {
            log("RetroArch: couldn't back up retroarch.cfg (${e.localizedMessage}); not changing it", true)
            return Result(updated, failed, 0)
        }
        // A RetroArch that was already set up keeps its own saves, states and BIOS folders when they
        // hold files (Konkr Pocket Block, 23 Nov: saves on internal storage, 987 BIOS files in
        // /storage/emulated/0/Roms/bios). Moving them would hide saves and break cores that need BIOS.
        for ((key, what) in listOf("savefile_directory" to "saves", "savestate_directory" to "save states", "system_directory" to "BIOS (system)")) {
            val prev = Regex("(?m)^" + Regex.escape(key) + "\\s*=\\s*\"([^\"]*)\"").find(old)?.groupValues?.get(1).orEmpty()
            if (prev.isBlank() || prev == "default" || prev.startsWith(":") || prev == settings[key]) continue
            // RetroArch's default folder, holding only copies of what the card has (earlier Golden Card runs made
            // them): use the card's. Anything there that the card lacks means it stays in use.
            if (key == "system_directory" && cardBios != null && File(prev).absolutePath == ownSystem.absolutePath &&
                try { ownSystem.walkTopDown().filter { it.isFile }.all { f -> File(cardBios, f.relativeTo(ownSystem).path).let { c -> c.isFile && c.length() == f.length() } } }
                catch (_: Exception) { false }) continue
            val n = try { File(prev).walkTopDown().maxDepth(4).count { it.isFile } } catch (_: Exception) { 0 }
            if (n > 0) {
                settings[key] = prev
                log("RetroArch: kept your existing $what folder $prev ($n file(s))", false)
                if (key == "system_directory" && cardBios != null) addMissingBios(cardBios, File(prev), log)
            }
        }
        val (text, changed) = setKeys(old, settings)
        if (changed > 0) access.writeBytes(cfg, text.toByteArray())
        log("RetroArch: set $changed setting(s) in retroarch.cfg (old copy in ${backupDir.name})", false)
        return Result(updated, failed, changed)
    }

    /**
     * The per-system, per-core configs of Anbernic's launcher (Android/data/<pkg>/files/cfg/<SYSTEM>/<core>.so/retroarch.cfg,
     * world-writable): the same settings, except the saves, states and BIOS folders (Anbernic's own setup keeps its saves
     * where it put them). Each file is backed up once under [backupDir]/launcher-cfg. Returns the settings changed in all.
     */
    private fun applyToLauncherConfigs(settings: Map<String, String>, backupDir: File, log: (String, Boolean) -> Unit): Int {
        val root = access.resolve("Android/data/$PACKAGE/files/cfg")
        val found = String(ShizukuShell.run("find '${root.absolutePath}' -maxdepth 3 -name retroarch.cfg -type f").out)
            .lines().map { it.trim() }.filter { it.endsWith("/retroarch.cfg") }
        if (found.isEmpty()) return 0
        val keep = setOf("savefile_directory", "savestate_directory", "system_directory")
        // Anbernic's launcher has its own buttons and menu look (its Function-key menu): those are left as they are.
        val values = settings.filterKeys { k -> k !in keep && k != "menu_driver" && (!k.startsWith("input_") || k == "input_overlay_hide_when_gamepad_connected") && k != ButtonLayoutRules.MENU_SWAP_KEY }
        var changed = 0; var files = 0; var locked = 0
        for (path in found) {
            val f = File(path)
            try {
                val old = String(access.readBytes(f))
                val rel = f.absolutePath.removePrefix(root.absolutePath).trimStart('/')
                val bak = File(backupDir, "launcher-cfg/$rel")
                if (!bak.isFile) { bak.parentFile?.mkdirs(); bak.writeText(old) }
                val (text, n) = setKeys(old, values)
                if (n > 0) { access.writeBytes(f, text.toByteArray()); changed += n; files++ }
            } catch (_: StorageAccess.LockedSettings) { locked++ } catch (e: Exception) {
                log("RetroArch: couldn't change ${f.parentFile?.name}'s launcher settings (${e.localizedMessage})", true)
            }
        }
        if (files > 0 || locked < found.size)
            log("RetroArch: set $changed setting(s) in $files of ${found.size} launcher config(s) (Anbernic's per-system files; old copies in ${backupDir.name}/launcher-cfg)", false)
        return if (locked == found.size) 0 else maxOf(changed, 1)
    }


    /** A kept BIOS folder may hold only the cores' own files (Retroid Pocket Duo: no Saturn BIOS). Adds what it lacks from the card; never replaces a file. */
    private fun addMissingBios(card: File, dest: File, log: (String, Boolean) -> Unit) {
        try {
            var n = 0
            val have = dest.list().orEmpty().map { it.lowercase() }.toSet()
            for (f in card.listFiles().orEmpty()) {
                if (!f.isFile || f.length() > 16L * 1024 * 1024 || f.name.lowercase() in have || !CORE_BIOS.matches(f.name)) continue
                f.copyTo(File(dest, f.name), overwrite = false); n++
            }
            for (sub in listOf("dc", "np2kai", "keropi")) {
                val from = card.listFiles().orEmpty().firstOrNull { it.isDirectory && it.name.equals(sub, true) } ?: continue
                for (f in from.listFiles().orEmpty()) {
                    val to = File(File(dest, sub), f.name)
                    if (!f.isFile || f.length() > 16L * 1024 * 1024 || to.exists()) continue
                    to.parentFile?.mkdirs(); f.copyTo(to, overwrite = false); n++
                }
            }
            if (n > 0) log("RetroArch: added $n BIOS file(s) from the card that your BIOS folder didn't have", false)
        } catch (e: Exception) { log("RetroArch: couldn't add the card's BIOS files (${e.localizedMessage})", true) }
    }

    /** Asset packs being downloaded and unpacked in the background. */
    class PackFetch internal constructor(
        internal val results: Map<String, java.util.concurrent.Future<Boolean>>,
        private val pools: List<java.util.concurrent.ExecutorService>,
        private val downloaded: java.util.concurrent.atomic.AtomicLong,
        private val filesDone: java.util.concurrent.atomic.AtomicInteger,
        private val filesTotal: java.util.concurrent.atomic.AtomicInteger
    ) {
        fun progress(): String = "RetroArch files: ${downloaded.get() / (1024 * 1024)} MB downloaded" +
            (if (filesTotal.get() > 0) ", ${filesDone.get()} of ${filesTotal.get()} unpacked" else "") +
            ", ${results.values.count { it.isDone }} of ${results.size} packs done"

        /** Ends any work still going (a finished pack isn't affected; an unfinished one is fetched again next run). */
        fun stop() = pools.forEach { it.shutdownNow() }
    }

    private fun pool(n: Int, name: String) = java.util.concurrent.Executors.newFixedThreadPool(n) { r ->
        Thread(r, name).apply { isDaemon = true }
    }

    /**
     * Starts fetching every pack: all downloads at once, each unpacked by a shared group of threads. Set Up
     * starts this first, so it overlaps with installing the apps (the packs are over 40,000 small files).
     */
    fun startPacks(workDir: File): PackFetch {
        val base = access.resolve("RetroArch")
        val downloads = pool(packs().size, "ra-packs")
        val unpackers = pool(6, "ra-unpack")
        val bytes = java.util.concurrent.atomic.AtomicLong()
        val done = java.util.concurrent.atomic.AtomicInteger()
        val total = java.util.concurrent.atomic.AtomicInteger()
        val results = packs().associate { (name, folder, _) ->
            name to downloads.submit(java.util.concurrent.Callable { fetchPack(name, File(base, folder), workDir, unpackers, bytes, done, total) })
        }
        return PackFetch(results, listOf(downloads, unpackers), bytes, done, total)
    }

    /**
     * Downloads one libretro pack and unpacks it into [dest], unless the same version is already there
     * (remembered in a small marker file, written last). Returns true if it was (re)installed.
     */
    private fun fetchPack(
        name: String, dest: File, workDir: File, unpackers: java.util.concurrent.ExecutorService,
        bytes: java.util.concurrent.atomic.AtomicLong, filesDone: java.util.concurrent.atomic.AtomicInteger,
        filesTotal: java.util.concurrent.atomic.AtomicInteger
    ): Boolean {
        val url = "$BUILDBOT$name.zip"
        val version = headVersion(url)
        val marker = File(dest, ".goldencard-$name")
        if (version != null && marker.isFile && marker.readText() == version) return false

        workDir.mkdirs()
        val zip = File(workDir, "ra-pack-$name.zip")
        try {
            downloader.downloadWithRetry(url, zip) { bytes.addAndGet(it) }
            val entries = java.util.zip.ZipFile(zip).use { z -> z.entries().toList() }
                .filter { !it.isDirectory && safeEntry(it.name) && !(name == "cheats" && skipCheat(it.name)) }
            filesTotal.addAndGet(entries.size)
            // Folders first, once each; then the files, split between the threads.
            dest.mkdirs()
            entries.mapNotNull { it.name.substringBeforeLast('/', "").ifEmpty { null } }.distinct().sorted().forEach { File(dest, it).mkdirs() }
            val parts = entries.chunked((entries.size / 24).coerceIn(1, 400).coerceAtLeast(1))
            val jobs = parts.map { part ->
                unpackers.submit {
                    java.util.zip.ZipFile(zip).use { z ->
                        for (e in part) {
                            if (Thread.interrupted()) throw InterruptedException()
                            val f = File(dest, e.name)
                            z.getInputStream(z.getEntry(e.name)).use { input ->
                                // Small files in one write: each write is a round trip through Android's storage layer.
                                java.io.FileOutputStream(f).use { o -> if (e.size in 0..(2L * 1024 * 1024)) o.write(input.readBytes()) else input.copyTo(o, 1024 * 1024) }
                            }
                            filesDone.incrementAndGet()
                        }
                    }
                }
            }
            // Wait for every part, then report the first failure, so no thread still uses the zip.
            var problem: Throwable? = null
            for (j in jobs) try { j.get() } catch (e: java.util.concurrent.ExecutionException) { if (problem == null) problem = e.cause ?: e }
            problem?.let { throw it }
            if (version != null) marker.writeText(version)
            return true
        } finally {
            zip.delete()
        }
    }

    /** Never write outside the pack's folder. */
    private fun safeEntry(name: String) = !name.startsWith("/") && '\\' !in name && name.split('/').none { it == ".." }

    /** Cheats for systems RetroArch isn't used for here (no core is installed for them). */
    private fun skipCheat(name: String) = NO_CORE_CHEATS.any { name.startsWith(it) }

    private fun headVersion(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "HEAD"
        c.setRequestProperty("User-Agent", "Obtainium/1.0")
        c.connectTimeout = 15_000
        try {
            if (c.responseCode in 200..299) "${c.getHeaderField("Last-Modified")}|${c.contentLengthLong}" else null
        } finally {
            c.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    /** Sets `key = "value"` lines in a RetroArch .cfg, replacing existing ones or adding them. */
    internal fun setKeys(text: String, values: Map<String, String>): Pair<String, Int> {
        val lines = text.lines().toMutableList()
        var changed = 0
        for ((k, v) in values) {
            val newLine = "$k = \"$v\""
            val i = lines.indexOfFirst { it.trimStart().startsWith("$k ") || it.trimStart().startsWith("$k=") }
            if (i >= 0) {
                if (lines[i] != newLine) { lines[i] = newLine; changed++ }
            } else {
                val at = if (lines.isNotEmpty() && lines.last().isEmpty()) lines.size - 1 else lines.size
                lines.add(at, newLine); changed++
            }
        }
        return lines.joinToString("\n") to changed
    }
}
