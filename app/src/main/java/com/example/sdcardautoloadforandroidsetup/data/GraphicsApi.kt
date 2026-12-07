package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * 76x7 (owner rule, 7 Dec 2026): Snapdragon 865 and stronger use Vulkan; every other chip uses OpenGL
 * ([DeviceInfo.vulkanStandard]). Set Up switches each emulator between its OpenGL and Vulkan values; any other backend
 * (Software, Null, Direct3D) is left alone.
 *
 * Per emulator (keys and defaults READ from source, 7 Dec 2026):
 *  - PPSSPP / Gold: ppsspp.ini [Graphics] `GraphicsBackend`, "0 (OPENGL)" / "3 (VULKAN)". Android default Vulkan, except a
 *    blacklist (Core/Config.cpp DefaultGPUBackend).
 *  - Dolphin: Config/Dolphin.ini [Core] `GFXBackend` "OGL" / "Vulkan". Android default OpenGL (VideoBackendBase.cpp).
 *  - Azahar: config.ini [Renderer] `graphics_api` 1 OpenGL, 2 Vulkan (0 Software); empty = Vulkan on Android (common/settings.h).
 *  - Flycast: emu.cfg [config] `pvr.rend` 0 OpenGL / 4 Vulkan, 3 / 5 with per-pixel sorting (Build72bRules, MainViewModel).
 *  - RetroArch: retroarch.cfg `video_driver` "gl" / "vulkan" (RetroArchSetup).
 *  - DuckStation and NetherSX2: GPU Renderer row by taps (TapScripts.setRenderer, RendererRules). The two NetherSX2-Turnip
 *    builds stay Vulkan on every chip: their Turnip driver only works with Vulkan.
 *  - Not changed: Eden, Vita3K and Gopher64 (Vulkan only), ARMSX1/2/3 (renderer kept in the app's own preferences and written
 *    over the ini at boot), melonDS and Mupen64Plus FZ (no Vulkan).
 */
object GraphicsApi {
    fun name(vulkan: Boolean) = if (vulkan) "Vulkan" else "OpenGL"

    /** ppsspp.ini with the standard backend; null = nothing to change (already it, another backend, or no [Graphics] yet). */
    fun ppsspp(text: String, vulkan: Boolean): String? {
        if (text.lines().none { it.trim() == "[Graphics]" }) return null
        val cur = StandaloneLook.getKey(text, "Graphics", "GraphicsBackend")?.trim().orEmpty()
        val want = if (vulkan) "3 (VULKAN)" else "0 (OPENGL)"
        if (cur.isNotEmpty() && (cur.take(1) == want.take(1) || cur.take(1) !in setOf("0", "3"))) return null
        return StandaloneLook.setKey(text, "Graphics", "GraphicsBackend", want)
    }

    /** Dolphin.ini with the standard GFXBackend; null = already it or another backend. */
    fun dolphin(text: String, vulkan: Boolean): String? {
        val cur = StandaloneLook.getKey(text, "Core", "GFXBackend")?.trim().orEmpty()
        val want = if (vulkan) "Vulkan" else "OGL"
        if (cur.equals(want, true) || (cur.isNotEmpty() && !cur.equals("OGL", true) && !cur.equals("Vulkan", true))) return null
        return StandaloneLook.setKey(text, "Core", "GFXBackend", want)
    }

    /** Azahar config.ini with the standard graphics_api; null = already it (empty counts as Vulkan) or Software. */
    fun azahar(text: String, vulkan: Boolean): String? {
        val cur = StandaloneLook.getKey(text, "Renderer", "graphics_api")?.trim().orEmpty().ifEmpty { "2" }
        val want = if (vulkan) "2" else "1"
        if (cur == want || cur !in setOf("1", "2")) return null
        return StandaloneLook.setKey(text, "Renderer", "graphics_api", want)
    }

    /** Flycast pvr.rend for the standard API, keeping its sorting choice (0 <-> 4, 3 <-> 5); null = another value, left alone. */
    fun flycastRend(cur: String?, vulkan: Boolean): String? = when (cur?.trim().orEmpty()) {
        "", "0", "4" -> if (vulkan) "4" else "0"
        "3", "5" -> if (vulkan) "5" else "3"
        else -> null
    }

    /** Sets the standard backend in PPSSPP, Dolphin and Azahar where installed. Returns how many files were changed. */
    fun apply(
        vulkan: Boolean,
        sdRoot: File,
        access: StorageAccess,
        installed: (String) -> Boolean,
        backup: (File) -> Boolean,
        log: (String, Boolean) -> Unit
    ): Int {
        val api = name(vulkan)
        var changed = 0
        fun edit(pkg: String, name: String, file: File, plan: (String, Boolean) -> String?) {
            if (!installed(pkg)) return
            try {
                if (!access.exists(file)) return
                if (plan(String(access.readBytes(file)), vulkan) == null) { log("$name: graphics already $api (the standard on this chip), or a choice other than OpenGL/Vulkan, kept", false); return }
                // The app may save its settings on the way out, so stop it and read again.
                ShizukuShell.run("am force-stop $pkg")
                val new = plan(String(access.readBytes(file)), vulkan) ?: return
                if (!backup(file)) { log("$name: couldn't back up ${file.name}, so its graphics were left as they were", true); return }
                access.writeBytes(file, new.toByteArray())
                if (plan(String(access.readBytes(file)), vulkan) != null) { log("$name: graphics set to $api didn't read back", true); return }
                changed++
                log("$name: graphics set to $api (the standard on this chip, read back)", false)
            } catch (e: Exception) {
                log("$name: couldn't set $api (${e.localizedMessage})", true)
            }
        }
        for ((pkg, ini) in StandaloneLook.ppssppInis(sdRoot, installed))
            edit(pkg, if (pkg == "org.ppsspp.ppsspp") "PPSSPP" else "PPSSPP Gold", ini, ::ppsspp)
        edit("org.dolphinemu.dolphinemu", "Dolphin", access.resolve("Android/data/org.dolphinemu.dolphinemu/files/Config/Dolphin.ini"), ::dolphin)
        StandaloneLook.azaharConfig(sdRoot, access)?.let { edit("org.azahar_emu.azahar", "Azahar", it, ::azahar) }
        return changed
    }
}
