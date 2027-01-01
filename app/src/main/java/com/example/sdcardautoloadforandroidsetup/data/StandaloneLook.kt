package com.example.sdcardautoloadforandroidsetup.data

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The wizard's look-and-feel choice ([RetroArchSetup.Look.effectiveShape]) applied to the standalone
 * emulators, the way [RetroArchSetup] does it for RetroArch. Only the screen shape is changed:
 * shaders and fast forward stay as each emulator has them (their filters and hotkey layouts differ
 * too much to map safely).
 *
 * INHERIT changes nothing at all. Rule for "original shape": an emulator's value is only put back to its default
 * when it is currently the stretch value, so a user's own choice (16:9 widescreen, a custom ratio)
 * is never overwritten. "Stretch" sets the stretch value.
 *
 * Keys checked against each emulator's source (24 Nov 2026):
 *  - PPSSPP / PPSSPP Gold, PSP/SYSTEM/ppsspp.ini: `DisplayStretch` (bool) in [DisplayLayout.Landscape];
 *    older versions keep it in [Graphics] (Core/Config.cpp, `displayLayoutSettings`, read from [Graphics]
 *    as a fallback). https://github.com/hrydgard/ppsspp/blob/master/Core/Config.cpp
 *  - Dolphin, Config/GFX.ini [Settings] `AspectRatio`: AspectMode Auto = 0, ForceWide = 1, ForceStandard = 2,
 *    Stretch = 3 (Source/Core/Core/Config/GraphicsSettings.cpp, Source/Core/VideoCommon/VideoConfig.h).
 *  - Flycast, emu.cfg [config] `rend.ScreenStretching` (int percent, default 100: horizontal stretch)
 *    (core/cfg/option.cpp). Stretch = the screen's width over 4:3, so a 4:3 handheld stays at 100.
 *  - PCSX2-based (NetherSX2 builds, ARMSX2), [EmuCore/GS] `AspectRatio` = "Stretch" or "Auto 4:3/3:2"
 *    (pcsx2/Pcsx2Config.cpp `AspectRatioNames`). NetherSX2 is closed source (an AetherSX2/PCSX2 fork), so
 *    it is only changed when its ini already has that key.
 *  - Azahar, config/config.ini in its user folder (the card's Azahar folder, else Android/data) [Layout] `aspect_ratio`: 0 Default ... 5 Stretch
 *    (src/android/app/src/main/jni/default_ini.h). Citra MMJ is an older fork: skipped.
 * Skipped: DuckStation and MelonDS/WatermelonDS (settings in app-private storage), Citra MMJ (unverified
 * format), and fast forward in every standalone.
 */
object StandaloneLook {

    private const val PPSSPP = "org.ppsspp.ppsspp"
    private const val PPSSPP_GOLD = "org.ppsspp.ppssppgold"
    private const val AZAHAR = "org.azahar_emu.azahar"

    fun apply(
        sdRoot: File,
        look: RetroArchSetup.Look,
        access: StorageAccess,
        installed: (String) -> Boolean,
        log: (String, Boolean) -> Unit
    ): Int {
        val shape = look.effectiveShape
        if (shape == RetroArchSetup.Shape.INHERIT) return 0
        val stretch = shape == RetroArchSetup.Shape.STRETCH
        val backup = File(sdRoot, "AutoSetup/backups/" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + "/look")
        var changed = 0
        val stopped = mutableSetOf<String>()

        /** Reads [file], applies [change], writes it back if different (stopping [pkg] and backing up first). */
        fun edit(pkg: String, name: String, file: File, change: (String) -> String?) {
            if (!installed(pkg)) return
            try {
                if (!access.exists(file)) return
                val old = String(access.readBytes(file))
                val new = change(old) ?: return
                if (new == old) return
                if (stopped.add(pkg)) ShizukuShell.run("am force-stop $pkg")
                // Each file's own folder, so two files of one app never share a backup. No backup, no change.
                val b = File(backup, "$pkg/" + (file.parent ?: "").trim('/').replace('/', '_') + "/" + file.name)
                b.parentFile?.mkdirs(); b.writeText(old)
                access.writeBytes(file, new.toByteArray())
                changed++
                log("$name: screen shape set to ${if (stretch) "stretch to fill" else "original"}", false)
            } catch (e: Exception) {
                log("$name: couldn't change the screen shape (${e.localizedMessage})", true)
            }
        }

        for ((pkg, ini) in ppssppInis(sdRoot, installed)) {
            edit(pkg, if (pkg == PPSSPP) "PPSSPP" else "PPSSPP Gold", ini) { text ->
                val section = listOf("DisplayLayout.Landscape", "Graphics").firstOrNull { getKey(text, it, "DisplayStretch") != null }
                    ?: return@edit null
                val cur = getKey(text, section, "DisplayStretch")
                when {
                    stretch -> setKey(text, section, "DisplayStretch", "True")
                    cur.equals("True", true) -> setKey(text, section, "DisplayStretch", "False")
                    else -> null
                }
            }
        }

        // Dolphin (GameCube and Wii).
        for ((p, n) in PackExtras.DOLPHINS) edit(p, n, access.resolve("Android/data/$p/files/Config/GFX.ini")) { text ->
            val cur = getKey(text, "Settings", "AspectRatio")
            when {
                stretch -> setKey(text, "Settings", "AspectRatio", "3")
                cur == "3" -> setKey(text, "Settings", "AspectRatio", "0")
                else -> null
            }
        }

        // Flycast (Dreamcast): horizontal stretch only matters on screens wider than 4:3.
        val dm = MainScreen.size()
        val wide = maxOf(dm.width, dm.height).toDouble() / minOf(dm.width, dm.height).coerceAtLeast(1)
        val fill = (100 * wide / (4.0 / 3.0)).toInt().coerceIn(100, 250).toString()
        for (cfg in listOf(access.resolve("Android/data/com.flycast.emulator/files/emu.cfg"), File(sdRoot, "Flycast/emu.cfg"))) {
            edit("com.flycast.emulator", "Flycast", cfg) { text ->
                if (!Regex("(?m)^\\[config]").containsMatchIn(text)) return@edit null
                val cur = getKey(text, "config", "rend.ScreenStretching")
                when {
                    stretch -> if (fill == "100" && cur == null) null else setKey(text, "config", "rend.ScreenStretching", fill)
                    cur != null && cur != "100" && cur == fill -> setKey(text, "config", "rend.ScreenStretching", "100")
                    else -> null
                }
            }
        }

        // PCSX2-based PS2 emulators: only an ini that already has the key (format confirmed for that build).
        val ps2 = listOf(
            Triple("com.armsx2", "ARMSX2", File(sdRoot, "ARMSX2/PCSX2-Android.ini")),
            Triple("xyz.aethersx2.android", "NetherSX2", access.resolve("Android/data/xyz.aethersx2.android/files/inis/PCSX2-Android.ini")),
            Triple("xyz.aethersx2.cturnip", "NetherSX2-Turnip Classic 3668", access.resolve("Android/data/xyz.aethersx2.cturnip/files/inis/PCSX2-Android.ini")),
            Triple("xyz.aethersx2.tturnip", "NetherSX2-Turnip 4248", access.resolve("Android/data/xyz.aethersx2.tturnip/files/inis/PCSX2-Android.ini"))
        )
        for ((pkg, name, ini) in ps2) edit(pkg, name, ini) { text ->
            val cur = getKey(text, "EmuCore/GS", "AspectRatio") ?: return@edit null
            when {
                stretch -> setKey(text, "EmuCore/GS", "AspectRatio", "Stretch")
                cur.equals("Stretch", true) -> setKey(text, "EmuCore/GS", "AspectRatio", "Auto 4:3/3:2")
                else -> null
            }
        }

        // Azahar (3DS).
        val azahar = azaharConfig(sdRoot, access)
        if (azahar != null) edit(AZAHAR, "Azahar", azahar) { text ->
            if (!Regex("(?m)^\\[Layout]").containsMatchIn(text)) return@edit null
            val cur = getKey(text, "Layout", "aspect_ratio")
            when {
                stretch -> setKey(text, "Layout", "aspect_ratio", "5")
                cur == "5" -> setKey(text, "Layout", "aspect_ratio", "0")
                else -> null
            }
        }

        if (installed("com.github.stenzek.duckstation") || installed("me.magnum.melonds"))
            log("Screen shape: DuckStation and MelonDS keep their settings private, so set those in the apps", false)
        return changed
    }

    /** PPSSPP and PPSSPP Gold: every PSP/SYSTEM/ppsspp.ini on the card, with its app (same search as the RetroAchievements step). */
    internal fun ppssppInis(sdRoot: File, installed: (String) -> Boolean): List<Pair<String, File>> {
        val pspDirs = (listOf(AppHome.dir(sdRoot, "PSP")) + (sdRoot.listFiles().orEmpty().filter { it.isDirectory } +
            listOfNotNull(RomFolders.romsRoot(sdRoot.absolutePath)).flatMap { it.listFiles().orEmpty().filter { d -> d.isDirectory } })
            .map { File(it, "PSP") }).distinctBy { it.absolutePath.lowercase() }
            .filter { File(it, "SYSTEM/ppsspp.ini").isFile }
        val mainPath = AppHome.dir(sdRoot, "PSP").absolutePath
        val hasMain = pspDirs.any { it.absolutePath.equals(mainPath, ignoreCase = true) }
        // A second PSP folder is another handheld's unless PPSSPP Gold is here or it's the only one.
        return pspDirs.filter { !hasMain || it.absolutePath.equals(mainPath, ignoreCase = true) || installed(PPSSPP_GOLD) }.map { psp ->
            val main = psp.absolutePath.equals(AppHome.dir(sdRoot, "PSP").absolutePath, ignoreCase = true)
            val pkg = if (main || !installed(PPSSPP_GOLD)) PPSSPP else PPSSPP_GOLD
            pkg to File(psp, "SYSTEM/ppsspp.ini")
        }
    }

    /** Azahar's config.ini: Golden Card makes the card's Azahar folder its user folder, so that one first; null if neither exists. */
    internal fun azaharConfig(sdRoot: File, access: StorageAccess): File? =
        listOf(File(AppHome.dir(sdRoot, "Azahar"), "config/config.ini"), access.resolve("Android/data/$AZAHAR/files/config/config.ini"))
            .firstOrNull { try { access.exists(it) } catch (_: Exception) { false } }

    /** The value of [key] in [section] ("key = value" lines), or null if it isn't there. */
    internal fun getKey(text: String, section: String, key: String): String? {
        var inSec = false
        for (line in text.lines()) {
            val t = line.trim()
            if (t.startsWith("[") && t.endsWith("]")) { inSec = t.substring(1, t.length - 1) == section; continue }
            if (!inSec) continue
            val i = t.indexOf('=')
            if (i > 0 && t.substring(0, i).trim() == key) return t.substring(i + 1).trim()
        }
        return null
    }

    /** Sets [key] = [value] in [section]: replaced in place, else added at the section's start, else a new section. */
    internal fun setKey(text: String, section: String, key: String, value: String): String {
        val lines = text.lines().toMutableList()
        var start = -1
        var inSec = false
        for ((n, line) in lines.withIndex()) {
            val t = line.trim()
            if (t.startsWith("[") && t.endsWith("]")) {
                inSec = t.substring(1, t.length - 1) == section
                if (inSec && start < 0) start = n
                continue
            }
            if (!inSec) continue
            val i = t.indexOf('=')
            if (i > 0 && t.substring(0, i).trim() == key) { lines[n] = "$key = $value"; return lines.joinToString("\n") }
        }
        if (start >= 0) { lines.add(start + 1, "$key = $value"); return lines.joinToString("\n") }
        return text.trimEnd() + "\n\n[$section]\n$key = $value\n"
    }
}
