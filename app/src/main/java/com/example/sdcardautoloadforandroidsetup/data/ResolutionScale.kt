package com.example.sdcardautoloadforandroidsetup.data

import android.os.Build
import java.io.File
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties
import kotlin.math.ceil

/**
 * Sets how sharply the standalone emulators draw (internal resolution) from the chip's [DeviceInfo] tier
 * and the screen. Eden is never touched (the owner sets its resolution himself).
 *
 * Highest multiplier per tier; the screen cap below always applies on top. Conservative: a tier holds
 * chips of quite different strength, and a sharp picture is worth less than a steady one.
 *
 *  system (native)          T1 T2 T3 T4  why
 *  PSP (480x272)             1  2  3  6  light; fill rate only
 *  Dreamcast (640x480)       1  2  2  4  light, but transparent-layer sorting grows with pixels
 *  3DS (400x240)             1  1  2  4  moderate GPU work; the CPU is the limit on weak chips
 *  GameCube/Wii (640x528)    1  1  2  3  tier 3 plays these at 1x to 2x
 *  PS2 (640x448)             1  1  1  3  most fill-hungry (overdraw, blending); tier 3 Mali chips have little room
 *  N64, RetroArch (320x240)  -  -  3  4  the core's own default is already 640x480 (2x), so tiers 1-2 stay there
 *
 * Screen cap: the smallest whole multiplier whose picture fills the screen in the direction that fills
 * first (so a 16:9 PSP picture on a 4:3 screen is capped by width). A gap under 0.15x is not worth a
 * whole step: GameCube on 1080 lines (2.05x) stops at 2x.
 *
 * A value is only changed when it is absent, still the emulator's default, or exactly what Golden Card last
 * wrote there (AutoSetup/resolution-scale.properties on the card; kept per handheld model for files not on
 * the card). Every other value is the user's own.
 *
 * Keys, checked in source on 24 Nov 2026:
 *  - PPSSPP / Gold, ppsspp.ini [Graphics] `InternalResolution`, int: 0 Auto, 1 to 10. Android default: 2 when the
 *    longest screen side is at least 1000 px, else 1 (`DefaultInternalResolution`).
 *    https://github.com/hrydgard/ppsspp/blob/master/Core/Config.cpp
 *  - Dolphin, Config/GFX.ini [Settings] `InternalResolution`, int: 0 auto, 1 native (default); the Android menu offers
 *    1 to 6. The old `EFBScale` (Dolphin 5.0) numbers its values differently, so a file with only that is left alone.
 *    https://github.com/dolphin-emu/dolphin/blob/master/Source/Core/Core/Config/GraphicsSettings.cpp
 *    https://github.com/dolphin-emu/dolphin/blob/master/Source/Android/app/src/main/java/org/dolphinemu/dolphinemu/features/settings/model/IntSetting.kt
 *  - Flycast, emu.cfg [config] `rend.Resolution`, int lines, default 480; the menu offers 480 x 0.5, 1, 1.5, 2, 2.5, 3, 4 to 9.
 *    https://github.com/flyinghead/flycast/blob/master/core/cfg/option.cpp
 *    https://github.com/flyinghead/flycast/blob/master/core/ui/settings_video.cpp
 *  - PCSX2, [EmuCore/GS] `upscale_multiplier`, float, default 1 (whole numbers are written, so older int builds read them).
 *    NetherSX2 is a closed PCSX2 fork: only an ini that already has the key is changed.
 *    https://github.com/PCSX2/pcsx2/blob/master/pcsx2/Pcsx2Config.cpp
 *    https://github.com/PCSX2/pcsx2/blob/master/pcsx2/Config.h
 *  - Azahar, config/config.ini [Renderer] `resolution_factor`, int: 0 auto, 1 native (default) to 18; empty = default.
 *    https://github.com/azahar-emu/azahar/blob/master/src/common/settings.h
 *    https://github.com/azahar-emu/azahar/blob/master/src/android/app/src/main/jni/default_ini.h
 *    https://github.com/azahar-emu/azahar/blob/master/src/android/app/src/main/java/org/citra/citra_emu/features/settings/model/IntSetting.kt
 *  - RetroArch cores, config/<Core>/<Core>.opt, only when it doesn't exist (RetroArch adds the other options itself,
 *    runloop.c `runloop_init_core_options_path`): Flycast `reicast_internal_resolution` ("640x480" default, "1280x960",
 *    "1920x1440", "2560x1920") and Mupen64Plus-Next `mupen64plus-EnableNativeResFactor` ("0" off, the default, to "8";
 *    GLideN64 only, which is the default plugin). A core with a shader preset is left alone: CRT and LCD shaders
 *    draw their lines from the original resolution. RetroArch has no global internal resolution.
 *    https://github.com/libretro/RetroArch/blob/master/runloop.c
 *    https://github.com/flyinghead/flycast/blob/master/shell/libretro/libretro_core_options.h
 *    https://github.com/libretro/mupen64plus-libretro-nx/blob/develop/libretro/libretro_core_options.h
 *
 * Left out: ARMSX2 (its app keeps the resolution in its own preferences and pushes it over the ini at boot:
 * platforms/android/.../AutoTuneStore.kt and native-lib.cpp `renderUpscalemultiplier`), Beetle PSX HW
 * (`beetle_psx_hw_internal_resolution` exists, but with the gl driver on GLES the core falls back to its software
 * renderer, where upscaling is very costly), ParaLLEl N64 (depends on the graphics plugin), DuckStation and
 * MelonDS (settings in app-private storage), Citra MMJ (unverified).
 */
object ResolutionScale {

    /** A system's native picture and its highest multiplier per tier (first = tier 1). */
    private class Sys(val w: Int, val h: Int, val byTier: List<Int>)

    private val PSP = Sys(480, 272, listOf(1, 2, 3, 6))
    private val DREAMCAST = Sys(640, 480, listOf(1, 2, 2, 4))
    private val N3DS = Sys(400, 240, listOf(1, 1, 2, 4))
    private val GAMECUBE = Sys(640, 528, listOf(1, 1, 2, 3))
    private val PS2 = Sys(640, 448, listOf(1, 1, 1, 3))
    private val N64 = Sys(320, 240, listOf(2, 2, 3, 4))

    private fun scale(s: Sys, tier: Int, shortPx: Int, longPx: Int): Int {
        val fits = minOf(shortPx.toDouble() / s.h, longPx.toDouble() / s.w)
        val cap = ceil(fits - 0.15).toInt().coerceAtLeast(1)
        return minOf(s.byTier[tier.coerceIn(1, 4) - 1], cap)
    }

    /**
     * @param tier the [DeviceInfo] tier (the user's corrected one if they changed it).
     * @param screenHeightPx with [screenWidthPx], the physical screen in either order.
     * @param installed installed and allowed to change.
     * @param backup copies the file somewhere safe under a unique name; false = it isn't changed.
     *
     * Run it after [RetroArchSetup.apply] (it skips cores that have a shader). Returns how many settings were changed.
     */
    fun apply(
        tier: Int,
        screenHeightPx: Int,
        screenWidthPx: Int,
        sdRoot: File,
        access: StorageAccess,
        installed: (String) -> Boolean,
        backup: (File) -> Boolean,
        log: (String, Boolean) -> Unit
    ): Int {
        val shortPx = minOf(screenHeightPx, screenWidthPx)
        val longPx = maxOf(screenHeightPx, screenWidthPx)
        if (shortPx <= 0) { log("Resolution: screen size unknown, so nothing was changed", true); return 0 }
        fun want(s: Sys): Int = scale(s, tier, shortPx, longPx)

        // What Golden Card wrote before.
        val recordFile = File(sdRoot, "AutoSetup/resolution-scale.properties")
        val record = Properties()
        try { if (recordFile.isFile) record.load(StringReader(recordFile.readText())) } catch (_: Exception) {}
        fun recordKey(file: File, key: String): String {
            val root = sdRoot.absolutePath.trimEnd('/') + "/"
            val where = if (file.absolutePath.startsWith(root)) "card:" + file.absolutePath.removePrefix(root)
                else Build.MODEL.orEmpty() + ":" + file.absolutePath
            return "$where|$key"
        }
        fun remember(file: File, key: String, value: String) {
            record.setProperty(recordKey(file, key), value)
            try {
                val w = StringWriter()
                record.store(w, "Written by RGF Setup")
                recordFile.parentFile?.mkdirs()
                recordFile.writeText(w.toString())
            } catch (_: Exception) {}
        }

        /** Same number ("1" and "1.0"), or the same text. */
        fun same(a: String, b: String): Boolean {
            val x = a.toDoubleOrNull()
            return if (x != null) x == b.toDoubleOrNull() else a == b
        }

        var changed = 0

        /**
         * Sets [key] in [section] to [value] when the current value is absent, [default] or Golden Card's own.
         * [needSection] / [needKey]: only in a file that already has the section / the key.
         */
        fun edit(
            pkg: String, name: String, file: File, section: String, key: String, value: String, default: String, times: Int,
            needSection: Boolean, needKey: Boolean, skip: (String) -> Boolean
        ) {
            if (!installed(pkg)) return
            try {
                if (!access.exists(file)) return
                var keptOwn = false
                fun plan(text: String): String? {
                    if (skip(text)) return null
                    if (needSection && text.lines().none { it.trim() == "[$section]" }) return null
                    val raw = StandaloneLook.getKey(text, section, key)
                    if (raw == null && needKey) return null
                    val cur = raw.orEmpty().trim('"').ifEmpty { default }
                    if (same(cur, value)) return null
                    val own = record.getProperty(recordKey(file, key))
                    if (!same(cur, default) && (own == null || !same(cur, own))) { keptOwn = true; return null }
                    return StandaloneLook.setKey(text, section, key, value)
                }
                if (plan(String(access.readBytes(file))) == null) {
                    if (keptOwn) log("$name: kept your own resolution setting", false)
                    return
                }
                // The app may save its settings on the way out, so stop it and read again.
                ShizukuShell.run("am force-stop $pkg")
                val new = plan(String(access.readBytes(file))) ?: return
                if (!backup(file)) { log("$name: couldn't back up ${file.name}, so its resolution was left as it was", true); return }
                access.writeBytes(file, new.toByteArray())
                remember(file, key, value)
                changed++
                log("$name: resolution set to ${times}x for this chip and screen", false)
            } catch (e: Exception) {
                log("$name: couldn't set the resolution (${e.localizedMessage})", true)
            }
        }

        val never: (String) -> Boolean = { false }

        // PPSSPP and PPSSPP Gold.
        val psp = want(PSP)
        val pspDefault = if (longPx >= 1000) "2" else "1"
        for ((pkg, ini) in StandaloneLook.ppssppInis(sdRoot, installed))
            edit(pkg, if (pkg == "org.ppsspp.ppsspp") "PPSSPP" else "PPSSPP Gold", ini,
                "Graphics", "InternalResolution", psp.toString(), pspDefault, psp, true, false, never)

        // Dolphin.
        val gc = want(GAMECUBE)
        for ((p, n) in PackExtras.DOLPHINS) edit(p, n, access.resolve("Android/data/$p/files/Config/GFX.ini"),
            "Settings", "InternalResolution", gc.toString(), "1", gc, false, false) { text ->
            StandaloneLook.getKey(text, "Settings", "EFBScale") != null && StandaloneLook.getKey(text, "Settings", "InternalResolution") == null
        }

        // Flycast (both places its emu.cfg can be).
        val dc = want(DREAMCAST)
        for (cfg in listOf(access.resolve("Android/data/com.flycast.emulator/files/emu.cfg"), File(sdRoot, "Flycast/emu.cfg")))
            edit("com.flycast.emulator", "Flycast", cfg, "config", "rend.Resolution", (480 * dc).toString(), "480", dc, true, false, never)

        // NetherSX2 builds.
        val ps2 = want(PS2)
        for ((pkg, name) in listOf("xyz.aethersx2.android" to "NetherSX2", "xyz.aethersx2.cturnip" to "NetherSX2-Turnip Classic 3668",
            "xyz.aethersx2.tturnip" to "NetherSX2-Turnip 4248"))
            edit(pkg, name, access.resolve("Android/data/$pkg/files/inis/PCSX2-Android.ini"),
                "EmuCore/GS", "upscale_multiplier", ps2.toString(), "1", ps2, true, true, never)

        // Azahar.
        val n3ds = want(N3DS)
        val azahar = StandaloneLook.azaharConfig(sdRoot, access)
        if (azahar != null) edit("org.azahar_emu.azahar", "Azahar", azahar,
            "Renderer", "resolution_factor", n3ds.toString(), "1", n3ds, true, false, never)

        // RetroArch cores: a new per-core options file only.
        try {
            if (installed(RetroArchSetup.PACKAGE)) changed += retroArchOptions(dc, want(N64), access, log)
        } catch (e: Exception) {
            log("RetroArch: couldn't set core resolutions (${e.localizedMessage})", true)
        }
        return changed
    }

    /** RetroArch's config folder, or null when its options are the user's own arrangement (or RetroArch was never set up). */
    private fun coreOptionsDir(access: StorageAccess): File? {
        val cfg = access.resolve(RetroArchSetup.CFG)
        if (!access.exists(cfg)) return null
        // One shared options file, or options kept elsewhere: the user's own arrangement, left alone.
        val text = String(access.readBytes(cfg))
        fun value(key: String): String =
            Regex("(?m)^\\s*" + Regex.escape(key) + "\\s*=\\s*\"([^\"]*)\"").find(text)?.groupValues?.get(1).orEmpty()
        if (value("global_core_options") == "true" || value("core_options_path").isNotEmpty()) return null
        if (access.exists(File(cfg.parentFile, "retroarch-core-options.cfg"))) return null
        val configDir = access.resolve("RetroArch/config")
        val dir = value("rgui_config_directory")
        if (dir.isNotEmpty() && dir != "default" && File(dir).absolutePath != configDir.absolutePath) return null
        return configDir
    }

    /** Amiga: how exactly RetroArch's core works ([AmigaRules.accuracy]). A new options file only; true = written. */
    fun amigaAccuracy(tier: Int, access: StorageAccess): Boolean {
        val f = File(coreOptionsDir(access) ?: return false, AmigaRules.OPTIONS_FILE)
        if (access.exists(f)) return false
        access.writeBytes(f, AmigaRules.options(tier).toByteArray())
        return true
    }

    private fun retroArchOptions(dc: Int, n64: Int, access: StorageAccess, log: (String, Boolean) -> Unit): Int {
        val configDir = coreOptionsDir(access) ?: return 0
        val options = mutableListOf<Triple<String, String, String>>()
        if (dc > 1) options += Triple("Flycast", "reicast_internal_resolution", "${640 * dc}x${480 * dc}")
        if (n64 > 2) options += Triple("Mupen64Plus-Next", "mupen64plus-EnableNativeResFactor", n64.toString())
        var n = 0
        for ((core, key, v) in options) {
            val f = File(configDir, "$core/$core.opt")
            if (access.exists(f) || access.exists(File(configDir, "$core/$core.glslp")) || access.exists(File(configDir, "$core/$core.slangp"))) continue
            access.writeBytes(f, "$key = \"$v\"\n".toByteArray())
            n++
            log("RetroArch: $core resolution set ($v)", false)
        }
        return n
    }
}
