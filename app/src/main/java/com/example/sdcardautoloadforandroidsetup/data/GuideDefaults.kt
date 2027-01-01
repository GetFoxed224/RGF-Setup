package com.example.sdcardautoloadforandroidsetup.data

import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import java.io.File

/**
 * Test 74n (GAP_FIX_PLAN.md M1 to M4): settings from the Retro Game Corps Duo guide that can be set by file. Every key here
 * was found by changing that one setting by hand on a Retroid Pocket Duo (2 Dec 2026) and comparing the app's file before and
 * after (copies in GoldenCardBuild/maps/<package>/settings and src/test/resources/guide):
 *
 * - PPSSPP 1.20.4, PSP/SYSTEM/controls.ini [ControlMapping]: "Save State", "Load State", "Exit App"; a chord is
 *   "<device>-<key>:<device>-<key>" (Select first). ppsspp.ini [Control] AllowMappingCombos = True.
 * - Dolphin 2609b, Config/Dolphin.ini [Core] EnableSaveStates = True; Config/GFX.ini [Settings] WaitForShadersBeforeStarting = True.
 * - Azahar 2127.1, config/config.ini [Renderer] async_shader_compilation = true, disable_right_eye_render = true (an empty
 *   value is "never set"; both read as off in the app when empty, whatever the file's own comment says).
 * - Cemu 0.5.2, settings.xml <custom_driver_path> = a folder in files/customDrivers holding meta.json and the driver's .so;
 *   controllerProfiles/controller0.xml type "Wii U GamePad" as Cemu's own "Setup all inputs" writes it; axis range 130 % is
 *   "<range>1.3</range>". Its hotkeys are in no file the shell can reach (set by hand).
 *
 * Rules: an app is closed before its file is changed, the file is backed up first, a value the user set is never replaced,
 * and every write is read back. No Eden key is here, and nothing per game.
 */
object GuideDefaults {
    const val PPSSPP = "org.ppsspp.ppsspp"
    /** Test 74s (owner, 2 Dec 2026: "Yes, add Gold"): PPSSPP Gold gets the same Select hotkeys in its own PSP folder. */
    const val PPSSPP_GOLD = "org.ppsspp.ppssppgold"

    /**
     * Test 74s: which app each PSP/SYSTEM/ppsspp.ini belongs to for the hotkeys. StandaloneLook.ppssppInis names the card's
     * main PSP folder PPSSPP's; when only Gold is installed, that folder is Gold's.
     */
    fun ppssppOwners(inis: List<Pair<String, File>>, installed: (String) -> Boolean): Map<String, List<File>> =
        inis.map { (p, f) -> (if (p == PPSSPP && !installed(PPSSPP) && installed(PPSSPP_GOLD)) PPSSPP_GOLD else p) to f }
            .groupBy({ it.first }, { it.second })
    const val DOLPHIN = "org.dolphinemu.dolphinemu"
    const val CEMU = "info.cemu.cemu"
    val CEMU_FAMILY = listOf(CEMU to "Cemu", DualScreenApps.WATERMELONU to "WatermelonU")

    /** The result part of M1 to M3 (one row per app), and Cemu's driver part (the one its by-hand line looks at). */
    const val PART = "guide settings"
    const val TURNIP = "Turnip"

    // ---------- pure rules (unit-tested on the PC) ----------

    private const val BOM = "\uFEFF"

    /** PPSSPP writes its ini files with a byte-order mark, which hides the first section from a plain line reader. */
    private fun <T> noBom(text: String, block: (String) -> T): Pair<Boolean, T> = text.startsWith(BOM).let { it to block(text.removePrefix(BOM)) }

    /** [StandaloneLook.getKey] for a file that may start with a byte-order mark. */
    fun iniGet(text: String, section: String, key: String): String? = StandaloneLook.getKey(text.removePrefix(BOM), section, key)

    /** [StandaloneLook.setKey] for a file that may start with a byte-order mark (kept). */
    fun iniSet(text: String, section: String, key: String, value: String): String {
        val (bom, out) = noBom(text) { StandaloneLook.setKey(it, section, key, value) }
        return if (bom) BOM + out else out
    }

    /** PPSSPP's hotkeys: the action, and the PSP button held with Select. */
    val PPSSPP_HOTKEYS: List<Pair<String, String>> = listOf("Save State" to "R", "Load State" to "L", "Exit App" to "Start")

    /** The first single-key binding of [button] ("10-109" from "Select = 10-109,1-66"); a chord or nothing is null. */
    fun ppssppBinding(controls: String, button: String): String? =
        iniGet(controls, "ControlMapping", button)?.split(',')?.map { it.trim() }?.firstOrNull { Regex("^\\d+-\\d+$").matches(it) }

    class Edit(val text: String, val set: List<Pair<String, String>>)

    /**
     * controls.ini with the Select chords added for the hotkeys that have no line yet, built from the file's own Select, Start,
     * L and R bindings (so it follows the pad PPSSPP mapped). Null = nothing to add: no [ControlMapping], no Select binding,
     * or every hotkey already has a line (the user's own mapping, or an empty one they cleared, is left as it is).
     */
    fun ppssppHotkeys(controls: String): Edit? {
        val (bom, edit) = noBom(controls) { body ->
            if (body.lines().none { it.trim() == "[ControlMapping]" }) return@noBom null
            val select = ppssppBinding(body, "Select") ?: return@noBom null
            var out = body
            val set = mutableListOf<Pair<String, String>>()
            for ((action, button) in PPSSPP_HOTKEYS) {
                if (StandaloneLook.getKey(out, "ControlMapping", action) != null) continue
                val other = ppssppBinding(body, button) ?: continue
                if (other == select) continue
                out = addToSection(out, "ControlMapping", action, "$select:$other")
                set += action to "$select:$other"
            }
            if (set.isEmpty()) null else Edit(out, set)
        }
        return edit?.let { Edit(if (bom) BOM + it.text else it.text, it.set) }
    }

    /** "key = value" as the last line of [section] (PPSSPP lists its hotkeys after the PSP buttons). */
    private fun addToSection(text: String, section: String, key: String, value: String): String {
        val lines = text.lines().toMutableList()
        val start = lines.indexOfFirst { it.trim() == "[$section]" }
        if (start < 0) return StandaloneLook.setKey(text, section, key, value)
        var end = (start + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size
        while (end > start + 1 && lines[end - 1].isBlank()) end--
        lines.add(end, "$key = $value")
        return lines.joinToString("\n")
    }

    /** True when one of the hotkeys in controls.ini is a chord (it only works with AllowMappingCombos on). */
    fun ppssppUsesChords(controls: String): Boolean = PPSSPP_HOTKEYS.any { iniGet(controls, "ControlMapping", it.first)?.contains(':') == true }

    /** ppsspp.ini with [Control] AllowMappingCombos = True; null when it is already on or the file has no [Control]. */
    fun ppssppCombosOn(ini: String): String? {
        if (ini.removePrefix(BOM).lines().none { it.trim() == "[Control]" }) return null
        return if (iniGet(ini, "Control", "AllowMappingCombos").equals("True", true)) null else iniSet(ini, "Control", "AllowMappingCombos", "True")
    }

    /** Dolphin.ini: save states on, where it was never set (added to the list of keys RGF sets "only where never set"). */
    val DOLPHIN_SAVE_STATES = Triple("Core", "EnableSaveStates", "True")

    /** GFX.ini with Compile Shaders Before Starting on; null when the key is already there (either way: the user's). */
    fun dolphinShaders(gfx: String): String? =
        if (StandaloneLook.getKey(gfx, "Settings", "WaitForShadersBeforeStarting") != null) null
        else StandaloneLook.setKey(gfx, "Settings", "WaitForShadersBeforeStarting", "True")

    /** Azahar's two [Renderer] switches (value "true", as the app writes them). */
    val AZAHAR_KEYS = listOf("async_shader_compilation", "disable_right_eye_render")

    /** Only on chips with room for it: tier 2 and up (the plan's gate). */
    fun azaharAllowed(tier: Int): Boolean = tier >= 2

    /** config.ini with the [Renderer] keys that are missing or empty set to true; null = no [Renderer], or nothing to set. */
    fun azaharGraphics(config: String): Edit? {
        if (config.lines().none { it.trim() == "[Renderer]" }) return null
        var out = config
        val set = mutableListOf<Pair<String, String>>()
        for (key in AZAHAR_KEYS) {
            if (!StandaloneLook.getKey(out, "Renderer", key).isNullOrEmpty()) continue
            out = StandaloneLook.setKey(out, "Renderer", key, "true")
            set += key to "true"
        }
        return if (set.isEmpty()) null else Edit(out, set)
    }

    /** The folder name RGF gives a Turnip zip in Cemu's driver list ("rgf-Turnip-Duo-v5.1"). */
    fun cemuDriverFolder(zipName: String): String =
        "rgf-" + zipName.substringAfterLast('/').replace(Regex("(?i)(\\.adpkg)?\\.zip$"), "").replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.').ifEmpty { "turnip" }

    private val CEMU_DRIVER_TAG = Regex("<custom_driver_path\\s*/>|<custom_driver_path>([^<]*)</custom_driver_path>")

    /** The driver folder chosen in Cemu's settings.xml: "" = System driver (an empty or missing tag). */
    fun cemuChosenDriver(settings: String): String = CEMU_DRIVER_TAG.find(settings)?.groupValues?.get(1).orEmpty().trim()

    /** settings.xml with [path] as the chosen driver; null when a driver is already chosen or the file isn't Cemu's. */
    fun cemuSetDriver(settings: String, path: String): String? {
        if (cemuChosenDriver(settings).isNotEmpty() || !settings.contains("<content")) return null
        val tag = "<custom_driver_path>" + path.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</custom_driver_path>"
        return when {
            CEMU_DRIVER_TAG.containsMatchIn(settings) -> CEMU_DRIVER_TAG.replaceFirst(settings, Regex.escapeReplacement(tag))
            settings.contains("</content>") -> settings.replace("</content>", "    $tag\n</content>")
            else -> null
        }
    }

    /** The driver's library file named in a Turnip zip's meta.json ("libraryName"), or null. */
    fun driverLibrary(metaJson: String): String? =
        Regex("\"libraryName\"\\s*:\\s*\"([A-Za-z0-9._+-]+\\.so)\"").find(metaJson)?.groupValues?.get(1)

    /** The driver's own name in meta.json ("Turnip Duo v5.1"), for the log. */
    fun driverName(metaJson: String): String? = Regex("\"name\"\\s*:\\s*\"([^\"]+)\"").find(metaJson)?.groupValues?.get(1)

    /** Cemu's controller template: the Wii U GamePad on a handheld with two screens (the pad's view goes to the second one). */
    fun cemuTemplate(twoScreens: Boolean): String = if (twoScreens) "controls/cemu_controller0_gamepad.xml" else "controls/cemu_controller0.xml"

    fun cemuType(twoScreens: Boolean): String = if (twoScreens) "Wii U GamePad" else "Wii U Pro Controller"

    /** Stick range in the GamePad template: 130 % on the Retroid Pocket Duo (the guide's value for its sticks), 100 % elsewhere.
     *  76y73: also the Duo Lite family (Lite 4+64, 6+128, Lite Plus; Hall sticks like the Duo; owner 21 Dec). Geekbench names them
     *  "Retroid Pocket Duo Lite" and "Retroid Pocket Duo Lite Plus" (maker Moorechip). */
    fun cemuStickRange(model: String): String = Controllers.modelKey(model).let { if (it == "retroidpocketduo" || it.startsWith("retroidpocketduolite")) "1.3" else "1" }

    /** The emulated controller type in a Cemu profile. */
    fun cemuProfileType(profile: String): String? = Regex("<type>([^<]*)</type>").find(profile)?.groupValues?.get(1)

    // ---------- the file steps ----------

    /** What the run gives the steps: its own helpers, so every rule there (backup once per run, results, log) is kept. */
    class Host(
        val access: StorageAccess,
        /** Installed and allowed to change in this run. */
        val installed: (String) -> Boolean,
        /** Backs [File] up (once per run) and returns what is in it now; null = no such file. Throws if it can't: no change then. */
        val backup: (File) -> ByteArray?,
        val log: (String, Boolean) -> Unit,
        val result: (pkg: String, part: String, status: RunStatus, note: String) -> Unit,
        val name: (String) -> String
    )

    private fun stop(pkg: String) { ShizukuShell.run("am force-stop $pkg") }

    private fun read(host: Host, file: File): String = String(host.access.readBytes(file))

    /** M1: PPSSPP's Select hotkeys (save state, load state, exit) and combo mappings on. [inis]: this app's ppsspp.ini files. */
    fun ppsspp(host: Host, pkg: String, inis: List<File>) {
        if (!host.installed(pkg)) return
        val who = host.name(pkg)
        for (ini in inis) {
            val controls = File(ini.parentFile, "controls.ini")
            if (!host.access.exists(controls)) { host.log("$who: no controls.ini yet, so its hotkeys were left (open it once, then run this again)", false); continue }
            val needKeys = ppssppHotkeys(read(host, controls)) != null
            val needCombos = ppssppCombosOn(read(host, ini)) != null && (needKeys || ppssppUsesChords(read(host, controls)))
            if (!needKeys && !needCombos) {
                val have = PPSSPP_HOTKEYS.mapNotNull { (k, _) -> iniGet(read(host, controls), "ControlMapping", k)?.let { "$k = $it" } }
                host.log("$who: hotkeys already there (${have.joinToString().ifEmpty { "none of RGF's" }}; read back)", false)
                host.result(pkg, PART, RunStatus.CHECKED, "hotkeys already there")
                continue
            }
            stop(pkg)
            // Read again now it is closed (it saves on the way out), and backed up first.
            val edit = (host.backup(controls)?.let { String(it) } ?: continue).let(::ppssppHotkeys)
            if (edit != null) host.access.writeBytes(controls, edit.text.toByteArray())
            val after = read(host, controls)
            val iniText = host.backup(ini)?.let { String(it) } ?: continue
            val combos = if (ppssppUsesChords(after)) ppssppCombosOn(iniText) else null
            if (combos != null) host.access.writeBytes(ini, combos.toByteArray())
            val back = read(host, controls)
            val keysOk = edit == null || edit.set.all { (k, v) -> iniGet(back, "ControlMapping", k) == v }
            val combosOk = !ppssppUsesChords(back) || iniGet(read(host, ini), "Control", "AllowMappingCombos").equals("True", true)
            val what = (edit?.set.orEmpty().map { "${it.first} = ${it.second}" } + listOfNotNull(if (combos != null) "AllowMappingCombos = True" else null)).joinToString()
            if (keysOk && combosOk) {
                host.log("$who: hotkeys set (Select+R save state, Select+L load state, Select+Start exit): $what (read back)", false)
                host.result(pkg, PART, RunStatus.DONE, "hotkeys: Select+R save, Select+L load, Select+Start exit")
            } else {
                host.log("$who: its hotkeys didn't read back as written", true)
                host.result(pkg, PART, RunStatus.FAILED, "hotkeys didn't read back")
            }
        }
    }

    /** M2: Dolphin's Compile Shaders Before Starting (GFX.ini). Save states go in with the Dolphin.ini keys RGF already sets. */
    fun dolphin(host: Host) {
        val pkg = DOLPHIN
        if (!host.installed(pkg)) return
        val gfx = host.access.resolve("Android/data/$pkg/files/Config/GFX.ini")
        val ini = host.access.resolve("Android/data/$pkg/files/Config/Dolphin.ini")
        try {
            // No Dolphin.ini = never opened; a locked one (a handheld's own copy) throws and is left as it is.
            if (!host.access.exists(ini)) return
            val saveStates = StandaloneLook.getKey(read(host, ini), DOLPHIN_SAVE_STATES.first, DOLPHIN_SAVE_STATES.second)
            val key = "WaitForShadersBeforeStarting"
            val now = if (host.access.exists(gfx)) read(host, gfx) else ""
            var wrote = false
            if (dolphinShaders(now) != null) {
                stop(pkg)
                val latest = if (host.access.exists(gfx)) host.backup(gfx)?.let { String(it) }.orEmpty() else ""
                dolphinShaders(latest)?.let { host.access.writeBytes(gfx, it.toByteArray()); wrote = true }
            }
            val back = StandaloneLook.getKey(read(host, gfx), "Settings", key)
            // A value that was already there is the user's (or an earlier run's): said as it is, never changed.
            val kept = if (wrote) "" else if (back == "True" && saveStates == "True") " (already set)" else " (your own settings, left as they are)"
            host.log("Dolphin: GFX.ini [Settings] $key = $back; Dolphin.ini [Core] EnableSaveStates = $saveStates (read back)$kept", back == null)
            host.result(pkg, PART, if (back == null) RunStatus.FAILED else if (wrote) RunStatus.DONE else RunStatus.CHECKED,
                "save states = ${saveStates ?: "not set (Dolphin's own default)"}, compile shaders before starting = ${back ?: "not set"}" + kept)
        } catch (e: StorageAccess.LockedSettings) {
            host.log("Dolphin: save states and shader compiling are left to you (this handheld's own copy keeps its settings private)", false)
        }
    }

    /** How to undo the one Azahar switch that can upset a game (the plan's by-hand line; also in manifest.json). */
    const val AZAHAR_UNDO = "if a 3DS game flickers, switch off Settings > Graphics > Disable Right Eye Render"

    /** M3: Azahar's asynchronous shader compilation and Disable Right Eye Render, where never set. [config]: its config.ini. */
    fun azahar(host: Host, pkg: String, config: File?, tier: Int) {
        if (!host.installed(pkg) || config == null) return
        val who = host.name(pkg)
        if (!azaharAllowed(tier)) { host.log("$who: its shader and right-eye settings are left as they are on this chip", false); return }
        fun values(t: String) = AZAHAR_KEYS.joinToString { "$it = " + StandaloneLook.getKey(t, "Renderer", it).orEmpty().ifEmpty { "(not set)" } }
        if (azaharGraphics(read(host, config)) == null) {
            host.log("$who: config.ini [Renderer] ${values(read(host, config))} (already set, read back)", false)
            host.result(pkg, PART, RunStatus.CHECKED, "already set")
            return
        }
        stop(pkg)
        val edit = (host.backup(config)?.let { String(it) } ?: return).let(::azaharGraphics) ?: return
        host.access.writeBytes(config, edit.text.toByteArray())
        val back = read(host, config)
        if (edit.set.all { (k, v) -> StandaloneLook.getKey(back, "Renderer", k) == v }) {
            host.log("$who: config.ini [Renderer] ${edit.set.joinToString { "${it.first} = ${it.second}" }} (read back); $AZAHAR_UNDO", false)
            host.result(pkg, PART, RunStatus.DONE, "asynchronous shaders on, right eye render off")
        } else {
            host.log("$who: its graphics settings didn't read back as written", true)
            host.result(pkg, PART, RunStatus.FAILED, "config.ini didn't read back")
        }
    }

    /** No driver file is ever this big; a zip that says otherwise is not unpacked. */
    private const val MAX_DRIVER_BYTES = 96L * 1024 * 1024

    /**
     * M4: the chosen Turnip zip ([zip], in Download) unpacked into Cemu's driver list and chosen in settings.xml, when Cemu is
     * still on the System driver. Cemu's own "+" does the same with a folder named by a random id.
     */
    fun cemuTurnip(host: Host, pkg: String, appName: String, zip: File) {
        if (!host.installed(pkg)) return
        val settings = host.access.resolve("Android/data/$pkg/files/settings.xml")
        if (!host.access.exists(settings)) { host.result(pkg, TURNIP, RunStatus.NOT_CHECKED, "open $appName once first"); return }
        val folder = cemuDriverFolder(zip.name)
        val dir = host.access.resolve("Android/data/$pkg/files/customDrivers/$folder")
        val chosen = cemuChosenDriver(read(host, settings))
        if (chosen.isNotEmpty() && chosen != dir.absolutePath) {
            host.log("$appName: it already has a GPU driver chosen (${chosen.substringAfterLast('/')}), left as it is", false)
            host.result(pkg, TURNIP, RunStatus.CHECKED, "its own driver choice kept")
            return
        }
        // The two files Cemu needs from the zip.
        var name = zip.name
        java.util.zip.ZipFile(zip).use { z ->
            val metaEntry = z.getEntry("meta.json") ?: throw java.io.IOException("${zip.name} has no meta.json")
            if (metaEntry.size > 1024 * 1024) throw java.io.IOException("${zip.name}: meta.json is too big")
            val meta = z.getInputStream(metaEntry).use { it.readBytes() }
            val lib = driverLibrary(String(meta)) ?: throw java.io.IOException("${zip.name}: meta.json names no driver library")
            val libEntry = z.getEntry(lib) ?: throw java.io.IOException("${zip.name} has no $lib")
            if (libEntry.size <= 0 || libEntry.size > MAX_DRIVER_BYTES) throw java.io.IOException("${zip.name}: $lib has an odd size")
            name = driverName(String(meta)) ?: zip.name
            val libFile = File(dir, lib)
            if (host.access.size(libFile) != libEntry.size) z.getInputStream(libEntry).use { host.access.write(libFile, it) }
            if (host.access.size(libFile) != libEntry.size) throw java.io.IOException("$lib didn't copy in full")
            // meta.json last: Cemu lists a folder by it, so a half-copied driver is never listed.
            val metaFile = File(dir, "meta.json")
            if (host.access.size(metaFile) != meta.size.toLong()) host.access.writeBytes(metaFile, meta)
        }
        if (chosen.isEmpty()) {
            stop(pkg)
            // Read again now it is closed (it saves when it is left), and backed up first.
            val latest = host.backup(settings)?.let { String(it) } ?: return
            val out = cemuSetDriver(latest, dir.absolutePath)
            if (out != null) host.access.writeBytes(settings, out.toByteArray())
        }
        val back = cemuChosenDriver(read(host, settings))
        if (back == dir.absolutePath) {
            host.log("$appName: GPU driver $name chosen: settings.xml custom_driver_path = customDrivers/$folder (read back; meta.json and the driver file are there)", false)
            host.result(pkg, TURNIP, RunStatus.DONE, "$appName: GPU driver $name chosen in settings.xml (read back)")
        } else if (back.isNotEmpty()) {
            host.log("$appName: it already has a GPU driver chosen (${back.substringAfterLast('/')}), left as it is", false)
            host.result(pkg, TURNIP, RunStatus.CHECKED, "its own driver choice kept")
        } else {
            host.log("$appName: its GPU driver choice didn't read back from settings.xml", true)
            host.result(pkg, TURNIP, RunStatus.FAILED, "settings.xml didn't read back")
        }
    }
}
