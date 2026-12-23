package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * GammaOS fork (owner, 30 Nov 2026: "set up by files only"). GammaOS's nano mode has no accessibility service, so nothing can
 * read or press app screens; these recipes set apps up by writing their own settings as root and handing them their folders
 * with [RootGrant] (no picker). Each one was mapped by doing the app's first run by hand on the Duo Lite and comparing files.
 */
object GammaFiles {

    /** Apps with a files-only recipe here: their screen scripts are skipped on GammaOS. */
    val HANDLED = setOf("rip.moth.cocoonshell", "org.azahar_emu.azahar", TapScripts.AZAHAR_RF, TapScripts.AZAHAR_PLUS, "aenu.aps3e", "com.nanodata.armsx", "com.armsx2", "info.cemu.cemu",
        "org.dolphinemu.dolphinemu", "com.github.stenzek.duckstation", "dev.eden.eden_emulator",
        "org.citra.emu", "com.rfandango.haku_x", "me.magnum.melonds", "me.magnum.melondualds",
        "xyz.aethersx2.android", "xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip", "com.izzy2lost.x1box", "xendroid.compose", "org.es_de.frontend", "dev.cannoli.scorza", "com.neogamelab.neostation") // hakuX: hakux(). Citra MMJ: all its settings are in the shared citra-emu/config/config-mmj.ini (citraSettings)

    /**
     * Apps with no files recipe whose by-hand steps on GammaOS are mapped (pressed through by hand on the Duo Lite). RetroHrai
     * 0.6.0 (1 Dec 2026): its last page writes its own system detection (platforms, folders, emulators, games) into its database,
     * so RGF can't do it through files without copying its detection (closed source); RGF makes the card's RetroHrai folder.
     */
    val BY_HAND_STEPS = mapOf(
        "com.retrohrai.launcher" to "open RetroHrai: Set up RetroHrai!, Choose artwork folder, the SD card's RetroHrai folder, Use this folder; " +
            "Skip; Skip; Grant access to ROMs, Use this folder (again for each ROMs folder it lists); Use these folders; " +
            "wait for its scan (about 4 minutes on a full card); Select all; Add selected"
    )

    /** HANDLED apps whose Turnip choice is made by their recipe; the others still get the by-hand Turnip line (Fable review 2 L12). */
    val TURNIP_BY_FILES = setOf("info.cemu.cemu", "com.rfandango.haku_x")

    /** Is there an accessibility service (screen reading)? GammaOS's nano mode has none ("Can't find service: accessibility"). */
    fun screenReading(): Boolean = try {
        !ShizukuShell.run("service check accessibility").text.contains("not found")
    } catch (_: Exception) { true }

    /** [waiting]: not done but not a failure either (aPS3e with no unpacked firmware yet: it asks for it itself). */
    class Result(val done: Boolean, val note: String, val waiting: Boolean = false)

    private fun sh(cmd: String) = ShizukuShell.run(cmd)
    private fun q(s: String) = ShizukuShell.q(s)

    /** "pkg/cls" of the app's launcher activity, or null. */
    fun launcher(pkg: String): String? = sh("cmd package resolve-activity --brief -c android.intent.category.LAUNCHER ${q(pkg)}")
        .text.lines().map { it.trim() }.lastOrNull { it.startsWith("$pkg/") }

    /**
     * Azahar and Azahar RF (identical settings; mapped from Azahar RF 249b6c58e's first run, 30 Nov): the wizard writes
     * shared_prefs `FirstApplicationLaunch=false`, `CITRA_DIRECTORY` (user folder: the card's Azahar folder, owner rule),
     * `game_path` and `game_paths` (the card's 3DS folder) and Android keeps a persisted grant for both folders. Done here
     * without the wizard. A user folder already chosen is left as it is. Azahar RF's own Turnip is its default driver already
     * (Options > GPU Driver Manager showed "Turnip for Azahar v15"); GammaOS's Turnip is copied into the user folder's
     * gpu_drivers so it can be picked there, never selected.
     */
    fun azahar(pkg: String, apk: String, card: File, gamesDir: File?, gammaTurnip: File?): Result {
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return if (setUpAlready("/data/data/$pkg/shared_prefs/${pkg}_preferences.xml", Regex("name=\"CITRA_DIRECTORY\"")))
            Result(true, "already set up: left as it is") else Result(false, "no 3DS games folder found")
        val dataRoot = "/data/data/$pkg"
        val prefs = "$dataRoot/shared_prefs/${pkg}_preferences.xml"
        val uid = sh("stat -c %u ${q(dataRoot)}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        sh("am force-stop ${q(pkg)}")
        val userDir = File(card, "Azahar")
        sh("mkdir -p ${q(userDir.absolutePath)}")
        val vol = RootGrant.volumeId(card)
        val userUri = RootGrant.treeUri(vol, "Azahar")
        val gamesUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
        var old = sh("cat ${q(prefs)} 2>/dev/null").text
        val notes = mutableListOf<String>()
        if (Regex("name=\"CITRA_DIRECTORY\"").containsMatchIn(old)) notes += "its user folder was already chosen: left as it is"
        else {
            // Folders first: handing one over opens the app for a moment, so its settings are written after, with it closed.
            // (RootGrant takes it off GammaOS's Dual-Stack list for those seconds.)
            for ((what, uri) in listOf("user folder" to userUri, "games folder" to gamesUri))
                RootGrant.grant(apk, pkg, launcher, uri)?.let { return Result(false, "couldn't hand it its $what: $it") }
            sh("am force-stop ${q(pkg)}")
            old = sh("cat ${q(prefs)} 2>/dev/null").text
            val add = mapOf(
                "CITRA_DIRECTORY" to "<string name=\"CITRA_DIRECTORY\">${xmlText(userUri)}</string>",
                "game_path" to "<string name=\"game_path\">${xmlText(gamesUri)}</string>",
                "game_paths" to "<string name=\"game_paths\">${xmlText("[\"$gamesUri\"]")}</string>"
            ) + (if (old.contains("name=\"FirstApplicationLaunch\"")) emptyMap() else mapOf("FirstApplicationLaunch" to "<boolean name=\"FirstApplicationLaunch\" value=\"false\" />"))
            putPrefs(pkg, "${pkg}_preferences.xml", add)?.let { return Result(false, "couldn't write its settings: $it") }
            notes += "user folder card Azahar, games ${gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/')}"
        }
        // Read back: the settings file and both folder grants.
        val back = sh("cat ${q(prefs)}").text
        if (!back.contains("CITRA_DIRECTORY")) return Result(false, "its settings didn't read back")
        if (!grantedTo(pkg, userUri) || !grantedTo(pkg, gamesUri)) notes += "folder grants not read back"
        sh("am force-stop ${q(pkg)}")
        // Touch buttons off (1 Dec, owner's rule for handhelds): its in-game "Show Controller Overlay" is the default prefs'
        // EmulationMenuSettings_ShowOverlay (found in Azahar 2127.1's code). Only if never set, so a user's choice stays.
        // 2 Dec (owner, Duo Lite): also when its user folder was already chosen; still only when never set.
        if (!back.contains("name=\"EmulationMenuSettings_ShowOverlay\"")) {
            if (putPrefs(pkg, "${pkg}_preferences.xml", mapOf("EmulationMenuSettings_ShowOverlay" to
                    "<boolean name=\"EmulationMenuSettings_ShowOverlay\" value=\"false\" />")) == null) notes += "touch buttons off"
        } else if (back.contains("name=\"EmulationMenuSettings_ShowOverlay\" value=\"false\"")) notes += "touch buttons already off"
        if (gammaTurnip != null && gammaTurnip.isFile) {
            val dest = File(userDir, "gpu_drivers/${gammaTurnip.name}")
            sh("mkdir -p ${q(dest.parent!!)} && [ -f ${q(dest.absolutePath)} ] || cp ${q(gammaTurnip.absolutePath)} ${q(dest.absolutePath)}")
            notes += "GammaOS Turnip available in its driver list (its own driver stays selected)"
        }
        return Result(true, notes.joinToString("; "))
    }

    /**
     * Adds [entries] (name -> one XML line) to a shared_prefs file as root, replacing entries of the same name, owned by the app.
     * The app must be closed. Returns null when written and read back, else why not. [remove]: names taken out as well.
     */
    fun putPrefs(pkg: String, file: String, entries: Map<String, String>, remove: Set<String> = emptySet()): String? {
        val dataRoot = "/data/data/$pkg"
        val dir = "$dataRoot/shared_prefs"
        val path = "$dir/$file"
        val uid = sh("stat -c %u ${q(dataRoot)}").text.trim().toIntOrNull() ?: return "its data folder isn't there"
        // Fable review 1 (1 Dec): Android restores a left-over X.xml.bak over X.xml on the app's next start (its write was cut
        // short), which would drop what RGF writes; adopt the .bak first, as Android itself would.
        sh("[ -f ${q("$path.bak")} ] && mv -f ${q("$path.bak")} ${q(path)}")
        val exists = sh("[ -f ${q(path)} ] && echo yes").text.contains("yes")
        var old = if (exists) sh("cat ${q(path)}").text else ""
        if (exists && !old.contains("<map")) return "its settings file couldn't be read, so it was left as it is"
        if (exists) sh("[ -f ${q("$path.rgf-backup")} ] || cp -p ${q(path)} ${q("$path.rgf-backup")}") // the app's own file, kept once
        // One entry per name: <tag name="X" .../> or <tag name="X">...</tag> (same tag, so a <set> keeps its own end).
        for (name in entries.keys + remove) old = old.replace(Regex("\\n?\\s*<([a-z]+) name=\"${Regex.escape(name)}\"(?:[^>]*/>|[^>]*>[\\s\\S]*?</\\1>)"), "")
        val add = entries.values.joinToString("\n", postfix = "\n") { "    $it" }
        val body = if (old.contains("</map>")) old.replace(Regex("<map\\s*/>"), "<map></map>").replace("</map>", add + "</map>")
            else "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n$add</map>\n"
        // Written next to it, owned and labelled, then moved over it: a cut-short write never leaves half a file.
        val tmp = "$path.rgfpart"
        val w = ShizukuShell.run("mkdir -p ${q(dir)} && chown $uid:$uid ${q(dir)} && cat > ${q(tmp)} && chown $uid:$uid ${q(tmp)} && chmod 660 ${q(tmp)} && " +
            "(restorecon ${q(dir)} ${q(tmp)} 2>/dev/null || true) && mv -f ${q(tmp)} ${q(path)}", body.byteInputStream())
        if (!w.ok) { sh("rm -f ${q(tmp)}"); return "its settings couldn't be written (${w.err.take(100)})" }
        val back = sh("cat ${q(path)}").text
        val owner = sh("stat -c %u ${q(path)}").text.trim().toIntOrNull()
        return if (owner == uid && entries.keys.all { back.contains("name=\"$it\"") } && remove.none { back.contains("name=\"$it\"") }) null else "its settings didn't read back"
    }

    private fun xmlText(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")

    const val ARMSX1 = "com.nanodata.armsx"

    /**
     * ARMSX1 0.3.6 (mapped on the Duo Lite, 1 Dec, from its own five-page wizard): shared_prefs ARMSX2.xml gets
     * `setupComplete` true, `romsDirs` = a JSON list with the tree URI of the card's psx folder (plus a kept grant), `bios` = the
     * path of one BIOS file in its own Android/data files/bios (RGF's BIOS step copies the card's PS1 BIOS there), and
     * `touch.visibilityMode` 0 (on-screen controls Never, the owner's choice for handhelds; 11 = Auto). App data stays Internal
     * (the wizard's default). An ARMSX1 already set up (setupComplete) is left as it is.
     */
    fun armsx1(apk: String, gamesDir: File?): Result = armsx(apk, ARMSX1, "PS1", gamesDir,
        listOf("scph5501.bin", "scph1001.bin", "scph7001.bin", "dtlh3000.bin", "scph5500.bin", "scph5502.bin"), "scph5501.bin")

    const val ARMSX2 = "com.armsx2"

    /** ARMSX2 2.9.7 (Duo Lite, 1 Dec): the same seven-page wizard and the same four settings as ARMSX1 (its prefs file is also
     *  ARMSX2.xml); the Performance and GPU driver pages are left at their defaults (off, and its own driver not downloaded). */
    fun armsx2(apk: String, gamesDir: File?): Result {
        val r = armsx(apk, ARMSX2, "PS2", gamesDir,
            listOf("scph39001.bin", "scph70012.bin", "scph77001.bin", "scph90001.bin", "scph30004r.bin", "scph50004.bin"), "scph39001.bin")
        if (!r.done || r.note.startsWith("already set up")) return r // a set-up ARMSX2 isn't opened again (Fable review 1)
        // Its PCSX2-Android.ini (where RGF's RetroAchievements step signs it in) is only made once it has started past its wizard.
        // Any copy counts (internal, or the card's Android/data when its data folder is on the card).
        val ini = "/data/media/0/Android/data/$ARMSX2/files/PCSX2-Android.ini"
        if (sh("[ -f ${q(ini)} ] && echo yes || find /storage -maxdepth 6 -path '*/Android/data/$ARMSX2/files/*' -name PCSX2-Android.ini 2>/dev/null | head -1").text.isNotBlank()) return r
        val launcher = launcher(ARMSX2) ?: return r
        MainScreen.start("-n ${q(launcher)}")
        val made = (1..30).any { Thread.sleep(1_000); sh("[ -f ${q(ini)} ] && echo yes").text.contains("yes") }
        Thread.sleep(1_500)
        sh("am force-stop ${q(ARMSX2)}")
        return if (made) r else Result(true, r.note + "; its settings file wasn't made yet (open it once for RetroAchievements)")
    }

    /**
     * ARMSX2 offers its own Turnip driver on the first open unless its wizard's GPU driver page was passed: that page stores
     * `driver.offerSettledVersion` = its versionCode (1797 for 2.9.7). Passing the page without downloading keeps the system
     * driver (RGF's rule), so the same key is written. ARMSX1 has no such page (no key).
     */
    private fun driverSettled(pkg: String): Map<String, String> {
        if (pkg != ARMSX2) return emptyMap()
        val code = Regex("versionCode=(\\d+)").find(sh("dumpsys package ${q(pkg)}").text)?.groupValues?.get(1) ?: return emptyMap()
        return mapOf("driver.offerSettledVersion" to "<int name=\"driver.offerSettledVersion\" value=\"$code\" />")
    }

    /** The ARMSX family's wizard result (see [armsx1]): one BIOS from [prefer] (else any .bin in its own files/bios). */
    fun armsx(apk: String, pkg: String, system: String, gamesDir: File?, prefer: List<String>, example: String): Result {
        val file = "ARMSX2.xml"
        sh("am force-stop ${q(pkg)}")
        // Already set up is checked first (Fable review 1): it's left as it is even if RGF finds no games folder.
        val old = sh("cat ${q("/data/data/$pkg/shared_prefs/$file")} 2>/dev/null").text
        if (old.contains("name=\"setupComplete\" value=\"true\"")) return Result(true, "already set up: left as it is")
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return Result(false, "no $system games folder found")
        val biosDir = "/data/media/0/Android/data/$pkg/files/bios"
        val files = sh("ls ${q(biosDir)} 2>/dev/null").text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        // A US BIOS first (what its own wizard picked), then any.
        val bios = prefer.firstNotNullOfOrNull { want -> files.firstOrNull { it.equals(want, ignoreCase = true) } }
            ?: files.firstOrNull { it.endsWith(".bin", ignoreCase = true) }
            ?: return Result(false, "no $system BIOS in its folder (put $example or another $system BIOS on the card)")
        val gamesUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
        RootGrant.grant(apk, pkg, launcher, gamesUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
        sh("am force-stop ${q(pkg)}")
        // A games folder, BIOS or controls choice the user already made is kept (only missing keys are added).
        putPrefs(pkg, file, (mapOf(
            "setupComplete" to "<boolean name=\"setupComplete\" value=\"true\" />",
            "romsDirs" to "<string name=\"romsDirs\">${xmlText("[\"$gamesUri\"]")}</string>",
            "bios" to "<string name=\"bios\">${xmlText("/storage/emulated/0/Android/data/$pkg/files/bios/$bios")}</string>",
            "touch.visibilityMode" to "<int name=\"touch.visibilityMode\" value=\"0\" />"
        ) + driverSettled(pkg)).filterKeys { k -> k == "setupComplete" || !old.contains("name=\"$k\"") })?.let { return Result(false, it) }
        val notes = mutableListOf("games " + gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/'), "BIOS $bios")
        notes += if (old.contains("name=\"touch.visibilityMode\"")) "on-screen controls: its own choice kept" else "on-screen controls off"
        if (!grantedTo(pkg, gamesUri)) notes += "games folder grant not read back"
        return Result(true, notes.joinToString("; "))
    }

    const val CEMU = "info.cemu.cemu"

    /**
     * Cemu 0.5.2 (sapphirerhodonite's Android build, mapped on the Duo Lite, 1 Dec; no first-run wizard). Its Android/data
     * files/settings.xml (root <content>) holds `<GamePaths><Entry>` = the games folder's document URI (tree + /document/, plus
     * a kept grant) and `custom_driver_path` = a folder in files/customDrivers holding meta.json + the driver .so (from its
     * source, CustomDriversViewModel; set by file with Cemu closed, it opens with that driver chosen). Its controls file is
     * written by RGF's controls step. GammaOS's own Turnip (/system/etc/azahar-nano/gpu_drivers) is copied into its driver list
     * and chosen only when [useTurnip] (RGF's GPU driver choice isn't the handheld's own) and no driver was chosen yet. Games
     * folders already listed are left as they are.
     */
    fun cemu(apk: String, gamesDir: File?, useTurnip: Boolean): Result {
        val pkg = CEMU
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return if (setUpAlready("/data/media/0/Android/data/$pkg/files/settings.xml", Regex("<GamePaths>\\s*<Entry>")))
            Result(true, "already set up: left as it is") else Result(false, "no Wii U games folder found")
        val uid = sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        val files = "/data/media/0/Android/data/$pkg/files"
        val xml = "$files/settings.xml"
        val notes = mutableListOf<String>()
        sh("am force-stop ${q(pkg)}")
        val exists = sh("[ -f ${q(xml)} ] && echo yes").text.contains("yes")
        var text = if (exists) sh("cat ${q(xml)}").text else ""
        if (exists && !text.contains("<content")) return Result(false, "its settings.xml couldn't be read, so it was left as it is")
        val rel = gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath)
        val treeUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), rel)
        var changed = false
        val firstSetup = !Regex("<GamePaths>\\s*<Entry>").containsMatchIn(text)
        if (!firstSetup) notes += "games folder already listed: left as it is"
        else {
            RootGrant.grant(apk, pkg, launcher, treeUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            sh("am force-stop ${q(pkg)}")
            val reread = sh("[ -f ${q(xml)} ] && cat ${q(xml)}").text
            if (reread.isNotBlank() && !reread.contains("<content")) return Result(false, "its settings.xml couldn't be read after the hand-over, so it was left as it is")
            if (exists && reread.isBlank()) return Result(false, "its settings.xml read back empty after the hand-over, so it was left as it is")
            text = reread
            val docUri = treeUri + "/document/" + treeUri.substringAfter("/tree/")
            val block = "<GamePaths>\n        <Entry>${xmlText(docUri)}</Entry>\n    </GamePaths>"
            text = when {
                Regex("<GamePaths\\s*/>").containsMatchIn(text) -> text.replace(Regex("<GamePaths\\s*/>"), block)
                Regex("<GamePaths>\\s*</GamePaths>").containsMatchIn(text) -> text.replace(Regex("<GamePaths>\\s*</GamePaths>"), block)
                text.contains("</content>") -> text.replace("</content>", "    $block\n</content>")
                else -> "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<content>\n    $block\n</content>\n"
            }
            changed = true
            notes += "games " + rel.trim('/')
            if (!grantedTo(pkg, treeUri)) notes += "games folder grant not read back"
        }
        // GammaOS's own Turnip build for this chip, in its driver list (and chosen when RGF's driver choice says Turnip).
        val src = sh("ls -d /system/etc/azahar-nano/gpu_drivers/*turnip* 2>/dev/null | head -1").text.trim()
        if (src.isNotEmpty() && sh("[ -f ${q("$src/meta.json")} ] && echo yes").text.contains("yes")) {
            val ver = Regex("\"packageVersion\"\\s*:\\s*\"([A-Za-z0-9._-]+)\"").find(sh("cat ${q("$src/meta.json")}").text)?.groupValues?.get(1) ?: "build"
            val dir = "$files/customDrivers/rgf-gammaos-turnip-$ver"
            if (!sh("[ -f ${q("$dir/meta.json")} ] && echo yes").text.contains("yes")) {
                val c = sh("mkdir -p ${q("$files/customDrivers")} && rm -rf ${q("$dir.rgfpart")} && cp -r ${q(src)} ${q("$dir.rgfpart")} && " +
                    "chown -hR $uid:1078 ${q("$files/customDrivers")} && find ${q("$files/customDrivers")} -type d -exec chmod 2770 {} + && " +
                    "find ${q("$files/customDrivers")} -type f -exec chmod 660 {} + && mv ${q("$dir.rgfpart")} ${q(dir)} && echo ok")
                if (!c.text.contains("ok")) { sh("rm -rf ${q("$dir.rgfpart")}"); notes += "GammaOS Turnip couldn't be added to its driver list" }
                else notes += "GammaOS Turnip in its driver list"
            }
            val chosen = Regex("<custom_driver_path>([^<]*)</custom_driver_path>").find(text)?.groupValues?.get(1).orEmpty()
            if (useTurnip && firstSetup && chosen.isEmpty() && sh("[ -f ${q("$dir/meta.json")} ] && echo yes").text.contains("yes")) {
                val path = "/storage/emulated/0/Android/data/$pkg/files/customDrivers/${dir.substringAfterLast('/')}"
                val tag = Regex("<custom_driver_path\\s*/>|<custom_driver_path>[^<]*</custom_driver_path>")
                text = if (tag.containsMatchIn(text)) text.replace(tag, "<custom_driver_path>${xmlText(path)}</custom_driver_path>")
                    else if (text.contains("</content>")) text.replace("</content>", "    <custom_driver_path>${xmlText(path)}</custom_driver_path>\n</content>")
                    else "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<content>\n    <custom_driver_path>${xmlText(path)}</custom_driver_path>\n</content>\n"
                changed = true
                notes += "GammaOS Turnip chosen"
            } else if (chosen.isNotEmpty()) notes += "its own driver choice kept"
        }
        if (changed) {
            if (exists) sh("[ -f ${q("$xml.rgf-backup")} ] || cp -p ${q(xml)} ${q("$xml.rgf-backup")}")
            val w = ShizukuShell.run("mkdir -p ${q(files)} && chown $uid:1078 ${q(files)} && chmod 2770 ${q(files)} && cat > ${q("$xml.rgfpart")} && chown $uid:1078 ${q("$xml.rgfpart")} && chmod 660 ${q("$xml.rgfpart")} && mv -f ${q("$xml.rgfpart")} ${q(xml)}",
                text.byteInputStream())
            if (!w.ok) { sh("rm -f ${q("$xml.rgfpart")}"); return Result(false, "its settings.xml couldn't be written (${w.err.take(80)})") }
        }
        return Result(true, notes.joinToString("; "))
    }

    const val HAKUX = "com.rfandango.haku_x"

    /**
     * hakuX 1.3.0 (mapped on the Duo Lite, 1 Dec, from its one-page "Welcome to hakuX" wizard): shared_prefs x1box_prefs.xml gets
     * `gamesFolderUri` and `gamesFolders` = the tree URI of the card's Xbox folder (plus a kept grant) and `setup_complete` true.
     * GPU drivers: its driver list is the zips in its Android/data files/gpu_drivers; the chosen one is unpacked into its private
     * files/gpu_driver (meta.json + .so) with `.hakux_package` naming the zip ("System driver" = that folder empty). GammaOS's
     * Turnip zip ([gammaTurnip], made by GammaOs.prepareTurnip) is added to the list, and chosen only when [useTurnip] and no
     * driver was chosen yet; then its "Turnip driver is recommended" note (`turnip_note_shown`) is marked as seen.
     * An app already set up (`setup_complete`) is left as it is.
     */
    fun hakux(apk: String, gamesDir: File?, gammaTurnip: File?, useTurnip: Boolean): Result {
        val pkg = HAKUX
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return if (setUpAlready("/data/data/$pkg/shared_prefs/x1box_prefs.xml", Regex("name=\"setup_complete\" value=\"true\"")))
            Result(true, "already set up: left as it is") else Result(false, "no Xbox games folder found")
        val dataRoot = "/data/data/$pkg"
        val prefsFile = "x1box_prefs.xml"
        val uid = sh("stat -c %u ${q(dataRoot)}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        sh("am force-stop ${q(pkg)}")
        val notes = mutableListOf<String>()
        val old = sh("cat ${q("$dataRoot/shared_prefs/$prefsFile")} 2>/dev/null").text
        val firstSetup = !Regex("name=\"setup_complete\" value=\"true\"").containsMatchIn(old)
        if (!firstSetup) notes += "already set up: left as it is"
        else {
            val rel = gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath)
            val treeUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), rel)
            RootGrant.grant(apk, pkg, launcher, treeUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            sh("am force-stop ${q(pkg)}")
            // As X1 Box (same code): the hand-over opens it with the folder as intent data, kept as `dvdUri` unless removed.
            val dvdLine = Regex("<string name=\"dvdUri\">[^<]*</string>").find(old)?.value
            val dvd = if (dvdLine != null) emptySet() else setOf("dvdUri")
            val keepDvd = if (dvdLine != null) mapOf("dvdUri" to dvdLine) else emptyMap()
            putPrefs(pkg, prefsFile, mapOf(
                "gamesFolderUri" to "<string name=\"gamesFolderUri\">${xmlText(treeUri)}</string>",
                "gamesFolders" to "<string name=\"gamesFolders\">${xmlText(treeUri)}</string>",
                "setup_complete" to "<boolean name=\"setup_complete\" value=\"true\" />"
            ) + keepDvd, remove = dvd)?.let { return Result(false, "couldn't write its settings: $it") }
            notes += "games " + rel.trim('/')
            if (!grantedTo(pkg, treeUri)) notes += "games folder grant not read back"
        }
        if (gammaTurnip != null && gammaTurnip.isFile) {
            val ext = "/data/media/0/Android/data/$pkg/files/gpu_drivers"
            val zip = "$ext/${gammaTurnip.name}"
            if (!sh("[ -f ${q(zip)} ] && echo yes").text.contains("yes")) {
                val c = sh("mkdir -p ${q(ext)} && cp ${q(gammaTurnip.absolutePath)} ${q("$zip.rgfpart")} && chown -h $uid:1078 ${q(ext)} ${q("$zip.rgfpart")} && " +
                    "chmod 2770 ${q(ext)} && chmod 660 ${q("$zip.rgfpart")} && mv ${q("$zip.rgfpart")} ${q(zip)} && echo ok")
                if (!c.text.contains("ok")) { sh("rm -f ${q("$zip.rgfpart")}"); notes += "GammaOS Turnip couldn't be added to its driver list" }
                else notes += "GammaOS Turnip in its driver list"
            }
            val drv = "$dataRoot/files/gpu_driver"
            val chosen = sh("ls -A ${q(drv)} 2>/dev/null").text.isNotBlank()
            val src = sh("ls -d /system/etc/azahar-nano/gpu_drivers/*turnip* 2>/dev/null | head -1").text.trim()
            if (useTurnip && firstSetup && !chosen && src.isNotEmpty() && sh("[ -f ${q(zip)} ] && [ -f ${q("$src/meta.json")} ] && echo yes").text.contains("yes")) {
                val c = ShizukuShell.run("[ -d ${q("$dataRoot/files")} ] && rm -rf ${q("$drv.rgfpart")} && mkdir -p ${q("$drv.rgfpart")} && cp ${q(src)}/* ${q("$drv.rgfpart")}/ && " +
                    "cat > ${q("$drv.rgfpart/.hakux_package")} && chown -R $uid:$uid ${q("$drv.rgfpart")} && chmod 700 ${q("$drv.rgfpart")} && " +
                    "chmod 600 ${q("$drv.rgfpart")}/* ${q("$drv.rgfpart/.hakux_package")} && (restorecon -R ${q("$drv.rgfpart")} 2>/dev/null || true) && " +
                    "rm -rf ${q(drv)} && mv ${q("$drv.rgfpart")} ${q(drv)} && echo ok", gammaTurnip.name.byteInputStream())
                if (!c.text.contains("ok")) { sh("rm -rf ${q("$drv.rgfpart")}"); notes += "GammaOS Turnip couldn't be chosen" }
                else {
                    notes += "GammaOS Turnip chosen"
                    putPrefs(pkg, prefsFile, mapOf("turnip_note_shown" to "<boolean name=\"turnip_note_shown\" value=\"true\" />"))
                }
            } else if (chosen) notes += "its own driver choice kept"
        }
        sh("am force-stop ${q(pkg)}")
        return Result(true, notes.joinToString("; "))
    }

    const val MELONDS = "me.magnum.melonds"
    const val WATERMELONDS = "me.magnum.melondualds"

    /**
     * melonDS 2.0.1 (mapped on the Duo Lite, 1 Dec; WatermelonDS is the same app under its own package): SET ROM DIRECTORY and
     * Settings > System > Custom BIOS and firmware > DS BIOS directory write the default shared_prefs (<pkg>_preferences.xml)
     * string sets `rom_search_dirs` and `bios_dir` = the folders' tree URIs (each with a kept grant). No other first-run page;
     * "Use custom BIOS and firmware" stays off (as RGF's screen script leaves it). A folder already set is left as it is.
     * Controls: melonDS maps any gamepad itself (positional), so nothing is written for them. RetroAchievements: its login is
     * the same prefs file's `ra_username` / `ra_token` (key names from its code), `ra_hardcore_enabled` the mode; written only
     * when no login is there yet.
     */
    fun melonds(pkg: String, apk: String, gamesDir: File?, biosDir: File?, ra: RetroAchievements.Login? = null, hardcore: Boolean = false): Result {
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return if (setUpAlready("/data/data/$pkg/shared_prefs/${pkg}_preferences.xml", Regex("<set name=\"rom_search_dirs\">\\s*<string>")))
            Result(true, "already set up: left as it is") else Result(false, "no DS games folder found")
        val file = "${pkg}_preferences.xml"
        val path = "/data/data/$pkg/shared_prefs/$file"
        if (sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() == null) return Result(false, "its data folder isn't there")
        sh("am force-stop ${q(pkg)}")
        val old = sh("cat ${q(path)} 2>/dev/null").text
        fun isSet(name: String) = Regex("<set name=\"$name\">\\s*<string>").containsMatchIn(old)
        fun uriOf(d: File) = RootGrant.treeUri(RootGrant.volumeId(storageRoot(d)), d.absolutePath.removePrefix(storageRoot(d).absolutePath))
        val notes = mutableListOf<String>()
        val add = linkedMapOf<String, String>()
        val wanted = mutableListOf<Pair<String, File>>()
        if (isSet("rom_search_dirs")) notes += "games folder already set: left as it is" else wanted += "rom_search_dirs" to gamesDir
        when {
            isSet("bios_dir") -> notes += "DS BIOS folder already set: left as it is"
            biosDir == null -> notes += "no DS BIOS folder found (it runs without one)"
            else -> wanted += "bios_dir" to biosDir
        }
        for ((name, dir) in wanted) {
            val uri = uriOf(dir)
            RootGrant.grant(apk, pkg, launcher, uri)?.let { return Result(false, "couldn't hand it its ${if (name == "bios_dir") "BIOS" else "games"} folder: $it") }
            add[name] = "<set name=\"$name\">\n        <string>${xmlText(uri)}</string>\n    </set>"
        }
        if (ra != null && !Regex("name=\"ra_token\"").containsMatchIn(old)) {
            add["ra_username"] = "<string name=\"ra_username\">${xmlText(ra.user)}</string>"
            add["ra_token"] = "<string name=\"ra_token\">${xmlText(ra.token)}</string>"
            add["ra_hardcore_enabled"] = "<boolean name=\"ra_hardcore_enabled\" value=\"$hardcore\" />"
            notes += "RetroAchievements signed in (${if (hardcore) "hardcore" else "softcore"})"
        }
        sh("am force-stop ${q(pkg)}")
        if (add.isNotEmpty()) putPrefs(pkg, file, add)?.let { return Result(false, "couldn't write its settings: $it") }
        for ((name, dir) in wanted) {
            val rel = dir.absolutePath.removePrefix(storageRoot(dir).absolutePath).trim('/')
            notes += (if (name == "bios_dir") "DS BIOS " else "games ") + rel
            if (!grantedTo(pkg, uriOf(dir))) notes += "$rel grant not read back"
        }
        return Result(true, notes.joinToString("; "))
    }

    const val X1BOX = "com.izzy2lost.x1box"

    /**
     * X1 Box 1.3.4 (mapped on the Duo Lite, 1 Dec): its four-page wizard ends on "Games Folder" (the boot ROM, BIOS and hard
     * disk pages are only for its optional xemu core; its default hakuX core needs none). Finish writes shared_prefs
     * x1box_prefs.xml `setup_complete` true and `gamesFolderUri` = the folder's tree URI (plus a kept grant). An app already set
     * up is left as it is; the xemu core's BIOS stays a by-hand choice.
     */
    fun x1box(apk: String, gamesDir: File?): Result {
        val pkg = X1BOX
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return if (setUpAlready("/data/data/$pkg/shared_prefs/x1box_prefs.xml", Regex("name=\"setup_complete\" value=\"true\"")))
            Result(true, "already set up: left as it is") else Result(false, "no Xbox games folder found")
        if (sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() == null) return Result(false, "its data folder isn't there")
        sh("am force-stop ${q(pkg)}")
        val old = sh("cat ${q("/data/data/$pkg/shared_prefs/x1box_prefs.xml")} 2>/dev/null").text
        if (Regex("name=\"setup_complete\" value=\"true\"").containsMatchIn(old)) return Result(true, "already set up: left as it is")
        val rel = gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath)
        val treeUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), rel)
        RootGrant.grant(apk, pkg, launcher, treeUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
        sh("am force-stop ${q(pkg)}")
        // Handing over the folder opens it with the folder as its intent data, which X1 Box keeps as a DVD (`dvdUri`); taken
        // out again unless the user had chosen one before.
        val dvdLine = Regex("<string name=\"dvdUri\">[^<]*</string>").find(old)?.value
            val dvd = if (dvdLine != null) emptySet() else setOf("dvdUri")
            val keepDvd = if (dvdLine != null) mapOf("dvdUri" to dvdLine) else emptyMap()
        putPrefs(pkg, "x1box_prefs.xml", mapOf(
            "gamesFolderUri" to "<string name=\"gamesFolderUri\">${xmlText(treeUri)}</string>",
            "setup_complete" to "<boolean name=\"setup_complete\" value=\"true\" />"
        ) + keepDvd, remove = dvd)?.let { return Result(false, "couldn't write its settings: $it") }
        val notes = mutableListOf("games " + rel.trim('/'))
        if (!grantedTo(pkg, treeUri)) notes += "games folder grant not read back"
        return Result(true, notes.joinToString("; "))
    }

    const val XENDROID = "xendroid.compose"

    /** One Jetpack DataStore Preferences entry (key -> string value) in protobuf form; entries simply follow one another. */
    fun dataStoreString(key: String, value: String): ByteArray {
        fun varint(n: Int): ByteArray { val o = java.io.ByteArrayOutputStream(); var v = n; while (v >= 0x80) { o.write((v and 0x7F) or 0x80); v = v ushr 7 }; o.write(v); return o.toByteArray() }
        fun field(tag: Int, body: ByteArray) = byteArrayOf(tag.toByte()) + varint(body.size) + body
        val v = field(0x2a, value.toByteArray()) // Value.string (field 5)
        return field(0x0a, field(0x0a, key.toByteArray()) + field(0x12, v)) // PreferenceMap.preferences entry: key 1, value 2
    }

    /**
     * Xendroid 0b11201 (mapped on the Duo Lite, 1 Dec): its "Set game folder" browser (it has All files access) stores a plain
     * path as `game_dir_path` in its Jetpack DataStore, files/datastore/xendroid_prefs.preferences_pb. Added when missing (the
     * entry is appended, which protobuf reads as one more map entry), with Xendroid closed; a folder already set is left alone.
     */
    fun xendroid(gamesDir: File?): Result {
        val pkg = XENDROID
        if (gamesDir == null) return Result(false, "no Xbox 360 games folder found")
        val uid = sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        val dir = "/data/data/$pkg/files/datastore"
        val path = "$dir/xendroid_prefs.preferences_pb"
        sh("am force-stop ${q(pkg)}")
        // The key exactly: its length byte (0x0d) then "game_dir_path", counted in the file's hex (Fable review 2 L10).
        fun keyCount() = sh("[ -f ${q(path)} ] && xxd -p ${q(path)} | tr -d '\\n' | grep -o 0d67616d655f6469725f70617468 | wc -l")
            .text.trim().toIntOrNull() ?: 0
        if (keyCount() > 0)
            return Result(true, "games folder already set: left as it is")
        val add = dataStoreString("game_dir_path", gamesDir.absolutePath)
        val w = ShizukuShell.run("mkdir -p ${q(dir)} && if [ -f ${q(path)} ]; then cp -p ${q(path)} ${q("$path.rgfpart")} && ([ -f ${q("$path.rgf-backup")} ] || cp -p ${q(path)} ${q("$path.rgf-backup")}); else : > ${q("$path.rgfpart")}; fi && " +
            "cat >> ${q("$path.rgfpart")} && chown -R $uid:$uid ${q("/data/data/$pkg/files")} && chmod 700 ${q(dir)} && chmod 600 ${q("$path.rgfpart")} && " +
            "(restorecon -R ${q("/data/data/$pkg/files")} 2>/dev/null || true) && mv -f ${q("$path.rgfpart")} ${q(path)} && echo ok", add.inputStream())
        if (!w.text.contains("ok")) { sh("rm -f ${q("$path.rgfpart")}"); return Result(false, "its settings couldn't be written (${w.err.take(80)})") }
        if (keyCount() != 1) return Result(false, "its settings didn't read back")
        return Result(true, "games " + gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/'))
    }

    const val ESDE = "org.es_de.frontend"

    /**
     * ES-DE 3.5.0 (mapped on the Duo Lite, 1 Dec 2026): its first-run pages (Begin setup, Storage permission, data directory,
     * ROMs directory, Create system directories, Setup complete) save only four strings in files/datastore/settings.preferences_pb:
     * appDataDirectoryUri, appDataDirectory, romDirectoryUri, romDirectory (tree URI + plain path each; the bytes RGF writes are
     * identical to ES-DE's own). With them and All files access, ES-DE skips its first-run pages and opens on the game list
     * (checked after pm clear). "Create system directories" is skipped: no empty folders are added to the user's games folder.
     * An ES-DE that already has a data directory is left as it is.
     */
    fun esde(dataDir: File, romsDir: File?): Result {
        val pkg = ESDE
        if (romsDir == null) return Result(false, "no games folder found")
        val uid = sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        val dir = "/data/data/$pkg/files/datastore"
        val path = "$dir/settings.preferences_pb"
        sh("am force-stop ${q(pkg)}")
        // "appDataDirectory" with its length byte (0x10), counted in the file's hex.
        fun keyCount() = sh("[ -f ${q(path)} ] && xxd -p ${q(path)} | tr -d '\\n' | grep -o 10617070446174614469726563746f7279 | wc -l")
            .text.trim().toIntOrNull() ?: 0
        if (keyCount() > 0) return Result(true, "data folder already chosen: left as it is")
        if (!dataDir.isDirectory && !sh("mkdir -p ${q(dataDir.absolutePath)} && echo ok").text.contains("ok"))
            return Result(false, "couldn't make its data folder ${dataDir.absolutePath}")
        sh("appops set ${q(pkg)} MANAGE_EXTERNAL_STORAGE allow")
        fun uri(f: File) = RootGrant.treeUri(RootGrant.volumeId(storageRoot(f)), f.absolutePath.removePrefix(storageRoot(f).absolutePath))
        val add = dataStoreString("appDataDirectoryUri", uri(dataDir)) + dataStoreString("appDataDirectory", dataDir.absolutePath) +
            dataStoreString("romDirectoryUri", uri(romsDir)) + dataStoreString("romDirectory", romsDir.absolutePath)
        val w = ShizukuShell.run("mkdir -p ${q(dir)} && if [ -f ${q(path)} ]; then cp -p ${q(path)} ${q("$path.rgfpart")} && ([ -f ${q("$path.rgf-backup")} ] || cp -p ${q(path)} ${q("$path.rgf-backup")}); else : > ${q("$path.rgfpart")}; fi && " +
            "cat >> ${q("$path.rgfpart")} && chown -R $uid:$uid ${q("/data/data/$pkg/files")} && chmod 700 ${q(dir)} && chmod 600 ${q("$path.rgfpart")} && " +
            "(restorecon -R ${q("/data/data/$pkg/files")} 2>/dev/null || true) && mv -f ${q("$path.rgfpart")} ${q(path)} && echo ok", add.inputStream())
        if (!w.text.contains("ok")) { sh("rm -f ${q("$path.rgfpart")}"); return Result(false, "its settings couldn't be written (${w.err.take(80)})") }
        if (keyCount() != 1) return Result(false, "its settings didn't read back")
        fun rel(f: File) = f.absolutePath.removePrefix(storageRoot(f).absolutePath).trim('/')
        return Result(true, "data ${rel(dataDir)}, games ${rel(romsDir)}")
    }

    const val CANNOLI = "dev.cannoli.scorza"

    /**
     * Cannoli 1.9.1 (mapped on the Duo Lite, 1 Dec 2026): its one first-run page (Permissions and Storage: Location, CONTINUE)
     * saves shared_prefs cannoli_settings.xml `sd_root` = "<storage>/Cannoli/" and `setup_completed` true; Cannoli then makes
     * its Cannoli folder (Config/settings.json, Roms/...) there on its next start. RGF opens it once for that, then, only when
     * the user said yes to the Cannoli question ([TapScripts.cannoliRoms]), points its rom_directory at the shared games
     * folder with RGF's existing step. A Cannoli already set up keeps its storage choice.
     */
    fun cannoli(cardRoot: String, useSharedRoms: Boolean): Result {
        val pkg = CANNOLI
        val prefs = "/data/data/$pkg/shared_prefs/cannoli_settings.xml"
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() == null) return Result(false, "its data folder isn't there")
        sh("am force-stop ${q(pkg)}")
        val notes = mutableListOf<String>()
        val already = setUpAlready(prefs, Regex("name=\"setup_completed\" value=\"true\""))
        if (already) notes += "already set up: its storage left as it is"
        else {
            sh("appops set ${q(pkg)} MANAGE_EXTERNAL_STORAGE allow")
            val root = cardRoot.trimEnd('/') + "/Cannoli/"
            putPrefs(pkg, "cannoli_settings.xml", mapOf(
                "sd_root" to "<string name=\"sd_root\">${xmlText(root)}</string>",
                "setup_completed" to "<boolean name=\"setup_completed\" value=\"true\" />"
            ))?.let { return Result(false, "couldn't write its settings: $it") }
            notes += "storage " + (if (cardRoot.startsWith("/storage/emulated")) "internal" else "SD card")
        }
        // Its own folder (settings.json) is made on its first start after the choice.
        val settings = TapScripts.cannoliSettings(cardRoot)
        if (!settings.isFile) {
            sh("am start -n ${q(launcher)} >/dev/null 2>&1")
            val until = System.currentTimeMillis() + 60_000
            while (!settings.isFile && System.currentTimeMillis() < until) Thread.sleep(1_000)
            Thread.sleep(3_000)
            sh("am force-stop ${q(pkg)}")
            if (!settings.isFile) return Result(false, (notes + "it didn't make its Cannoli folder in 60 seconds").joinToString("; "))
        }
        if (useSharedRoms && !TapScripts.cannoliHasRoms(cardRoot)) {
            TapScripts.setCannoliRoms(cardRoot)?.let { notes += "games folder not set: $it" }
                ?: notes.add("games folder: the shared Roms folder (rescan in Cannoli)")
            sh("am force-stop ${q(pkg)}")
        }
        return Result(true, notes.joinToString("; "))
    }

    const val COCOON = "rip.moth.cocoonshell"

    /**
     * Android's folder picker opens where an app last used it, kept per app in documentsui's lastAccess.db as a DocumentStack
     * blob. This builds that blob for [segs] under the storage [uuid] ("primary" for internal), the same bytes the picker
     * itself writes (checked byte for byte against the one it wrote for Cocoon on the Duo Lite, 2 Dec).
     */
    fun pickerStack(uuid: String, title: String, segs: List<String>): ByteArray {
        val o = java.io.ByteArrayOutputStream()
        fun hex(s: String) = s.replace(" ", "").chunked(2).forEach { o.write(it.toInt(16)) }
        fun str(s: String) { val v = s.toByteArray(); o.write(1); o.write(v.size shr 8 and 0xff); o.write(v.size and 0xff); o.write(v) }
        fun int(n: Int) { for (sh in listOf(24, 16, 8, 0)) o.write(n shr sh and 0xff) }
        val auth = "com.android.externalstorage.documents"
        hex("00000002 01 00000004 00000001 00000000")
        str("android:query-arg-display-name\nandroid:query-arg-file-size-over\nandroid:query-arg-last-modified-after\nandroid:query-arg-mime-types")
        str(auth); str(uuid); hex("0006003b 00000000"); str(title); hex("00"); str("$uuid:"); hex("ffffffffffffffff 00")
        int(segs.size + 1); hex("000000030000000100000000")
        val ids = mutableListOf("$uuid:"); var p = ""
        for (s in segs) { p = if (p.isEmpty()) s else "$p/$s"; ids += "$uuid:$p" }
        val names = listOf(uuid) + segs
        ids.forEachIndexed { k, id ->
            str(auth); str(id); str("vnd.android.document/directory"); str(names[k]); hex("0000000000000000")
            hex(if (k < ids.size - 1) "0000414c00000000000002000000000000000000030000000100000000" else "0000414c0000000000000200000000000000000001")
        }
        return o.toByteArray()
    }

    /** Points the folder picker [pkg] opens at [dir] (documentsui closed first, its DB written as root). Null when done. */
    fun pickerStartAt(pkg: String, dir: File, title: String): String? {
        val db = "/data/data/com.android.documentsui/databases/lastAccess.db"
        if (!sh("[ -f ${q(db)} ] && command -v sqlite3 >/dev/null && echo yes").text.contains("yes")) return "the picker's settings file isn't there"
        val root = storageRoot(dir)
        val segs = dir.absolutePath.removePrefix(root.absolutePath).trim('/').split('/').filter { it.isNotEmpty() }
        val blob = pickerStack(RootGrant.volumeId(root), title, segs).joinToString("") { "%02X".format(it) }
        sh("am force-stop com.android.documentsui")
        sh("sqlite3 ${q(db)} ${q("INSERT OR REPLACE INTO lastAccessed(package_name,stack,timestamp,external) VALUES('$pkg',X'$blob',${System.currentTimeMillis()},0)")}")
        return if (sh("sqlite3 -readonly ${q(db)} ${q("select hex(stack) from lastAccessed where package_name='$pkg'")}").text.trim() == blob) null
            else "the picker's start folder didn't read back"
    }

    /**
     * Cocoon FE (2 Dec, 3.12, Duo Lite): set up through its own first-run pages, driven by controller keys and checked against
     * the page it saves by name (shared_prefs/setup_progress.xml onboarding_v2_step), since GammaOS can't read the screen.
     * Cocoon drops every folder grant when it starts with its first pages unfinished, and imports games only from its ROM
     * folder page, so: its data folder (card Cocoon) is written into ui_prefs.xml before it starts (the page shows it, OK takes
     * it); both folder grants are handed over while it sits on that page (through its log viewer, whose task is removed again);
     * the picker is pointed at the games folder beforehand, so on the ROM folder page "Select directory" then Start (the
     * picker's own confirm key) chooses it; the import is waited for; then the remaining pages. Cocoon is closed at the end.
     */
    fun cocoon(apk: String, romsDir: File?, card: File, cardTitle: String): Result {
        val pkg = COCOON
        if (romsDir == null) return Result(false, "no games folder found", waiting = true)
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        val dataRoot = "/data/data/$pkg"
        val ui = "$dataRoot/shared_prefs/ui_prefs.xml"
        val progress = "$dataRoot/shared_prefs/setup_progress.xml"
        val db = "$dataRoot/databases/cocoon_db"
        if (!sh("command -v sqlite3 >/dev/null && echo yes").text.contains("yes")) return Result(false, "this handheld has no sqlite3 to check its import")
        fun count(table: String): Int = sh("T=/data/local/tmp/rgf-cocoon; mkdir -p \$T && cp ${q(db)} ${q("$db-wal")} \$T/ 2>/dev/null; " +
            "sqlite3 -readonly \$T/cocoon_db 'select count(*) from $table' 2>/dev/null; rm -rf \$T").text.trim().lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0
        fun step(): String = Regex("onboarding_v2_step\">([A-Z_]+)").find(sh("cat ${q(progress)} 2>/dev/null").text)?.groupValues?.get(1).orEmpty()
        fun done() = setUpAlready(ui, Regex("name=\"setup_completed\" value=\"true\""))
        // Keys go to the display its first-run page is on (it also opens a window on the second screen).
        fun pageDisplay(): String? {
            var d = "0"
            for (l in sh("dumpsys window").text.lines()) {
                val x = l.trim()
                if (x.startsWith("Display: mDisplayId=")) d = x.removePrefix("Display: mDisplayId=").takeWhile { it.isDigit() }
                else if (x.startsWith("mCurrentFocus") && (x.contains("OnboardingV2Activity") || x.contains("documentsui"))) return d
            }
            return null
        }
        fun keys(vararg k: Int) {
            sh("setprop sys.gammaos.nano.app_launched 1; setprop sys.gammaos.nano.show_overlay 0") // GammaOS launcher layer off
            // Its page must have the focus: another window (RGF Setup included) can come up in front, e.g. once its log viewer
            // is closed. Bringing its task back doesn't restart it.
            var d = pageDisplay()
            if (d == null) { sh("am start -n ${q(launcher)} >/dev/null 2>&1"); Thread.sleep(2_000); d = pageDisplay() ?: "0" }
            for (c in k) { sh("input -d $d keyevent $c"); Thread.sleep(600) }
        }
        fun pickerUp() = sh("dumpsys window | grep mCurrentFocus").text.contains("documentsui")
        fun closePicker() { repeat(10) { if (!pickerUp()) return; keys(4); Thread.sleep(600) } }
        sh("am force-stop ${q(pkg)}")
        sh("appops set ${q(pkg)} MANAGE_EXTERNAL_STORAGE allow")
        sh("pm grant ${q(pkg)} android.permission.POST_NOTIFICATIONS 2>/dev/null")
        if (done()) return Result(true, "already set up: left as it is" + count("rom_game_sources").let { if (it > 0) " ($it games)" else "" })
        // Its settings files are made on its first start.
        if (!sh("[ -f ${q(ui)} ] && echo yes").text.contains("yes")) {
            GammaOs.offDualStack(pkg) {
                sh("am start -n ${q(launcher)} >/dev/null 2>&1")
                val until = System.currentTimeMillis() + 90_000
                while (step().isEmpty() && System.currentTimeMillis() < until) Thread.sleep(1_500)
                sh("am force-stop ${q(pkg)}")
            }
            if (!sh("[ -f ${q(ui)} ] && echo yes").text.contains("yes")) return Result(false, "it didn't make its settings in 90 seconds")
        }
        val dataDir = File(card, "Cocoon")
        sh("mkdir -p ${q(dataDir.absolutePath)}")
        val dataUri = RootGrant.treeUri(RootGrant.volumeId(card), "Cocoon")
        val root = storageRoot(romsDir)
        val rel = romsDir.absolutePath.removePrefix(root.absolutePath).trim('/')
        val romsUri = RootGrant.treeUri(RootGrant.volumeId(root), rel)
        putPrefs(pkg, "ui_prefs.xml", mapOf("cocoon_data_directory_uri" to "<string name=\"cocoon_data_directory_uri\">${xmlText(dataUri)}</string>"))
            ?.let { return Result(false, "couldn't write its data folder: $it") }
        pickerStartAt(pkg, romsDir, if (root.absolutePath.startsWith("/storage/emulated")) "Internal storage" else cardTitle)
            ?.let { return Result(false, "couldn't point the folder picker at the games folder: $it") }
        val notes = mutableListOf("data folder card Cocoon, games $rel" + (if (root.absolutePath.startsWith("/storage/emulated")) " (internal)" else " (SD card)"))
        var problem: String? = null
        var granted = false
        GammaOs.offDualStack(pkg) {
            sh("am start -n ${q(launcher)} >/dev/null 2>&1")
            // GammaOS draws its launcher layer over a newly opened app until these are set (as when it opens one itself), and
            // that layer takes the keys.
            sh("setprop sys.gammaos.nano.app_launched 1; setprop sys.gammaos.nano.show_overlay 0")
            var until = System.currentTimeMillis() + 60_000
            while (step().isEmpty() && !done() && System.currentTimeMillis() < until) Thread.sleep(1_000)
            var last = ""; var same = 0
            val end = System.currentTimeMillis() + 25 * 60_000
            while (problem == null && System.currentTimeMillis() < end) {
                val s = step()
                if (s.isEmpty()) { if (done()) break; Thread.sleep(1_000); same++; if (same > 30) problem = "its first-run pages didn't start"; continue }
                same = if (s == last) same + 1 else 0
                last = s
                if (same > 10) { problem = "it stayed on its $s page"; break }
                when (s) {
                    "WELCOME", "DATA_DIRECTORY" -> {
                        if (s == "DATA_DIRECTORY" && !granted) {
                            // Grants now, while it runs (at its next start it would drop them again).
                            for (u in listOf(dataUri, romsUri)) {
                                sh("am start -W -n ${q("$pkg/.ui.activity.LogPodActivity")} -d ${q(u)} --grant-read-uri-permission " +
                                    "--grant-write-uri-permission --grant-persistable-uri-permission --grant-prefix-uri-permission >/dev/null 2>&1")
                                RootGrant.takeNow(apk, pkg, u)?.let { problem = "couldn't hand it the folder $u: $it" }
                                sh("for T in \$(dumpsys activity activities | grep -o 'LogPodActivity t[0-9]*' | grep -o '[0-9]*\$' | sort -u); do am stack remove \$T; done")
                                Thread.sleep(800)
                            }
                            granted = true
                            if (!grantedTo(pkg, dataUri) || !grantedTo(pkg, romsUri)) problem = "its folder grants didn't hold"
                            if (problem != null) break
                        }
                        keys(20, 96) // the folder row / language box is highlighted first: down to OK
                    }
                    "ROM_FOLDER" -> {
                        if (count("rom_game_sources") == 0) {
                            keys(96) // Select directory: the picker opens in the games folder
                            Thread.sleep(4_000)
                            if (!pickerUp()) { Thread.sleep(2_000); continue }
                            keys(108) // the picker's Start = Use this folder
                            Thread.sleep(3_000)
                            if (pickerUp()) { closePicker(); problem = "the folder picker didn't take the games folder"; break }
                            // Its import: counting, then the games (8,188 in about 3 minutes on the Duo Lite).
                            until = System.currentTimeMillis() + 20 * 60_000
                            var n = 0; var still = 0
                            while (System.currentTimeMillis() < until) {
                                Thread.sleep(10_000)
                                val c = count("rom_game_sources")
                                if (c > 0 && c == n) { if (++still >= 2) break } else still = 0
                                n = c
                            }
                            if (n == 0) { problem = "its game import didn't finish in 20 minutes"; break }
                        }
                        keys(96) // Continue
                        Thread.sleep(2_000)
                    }
                    "GAME_PLAYERS" -> { keys(*IntArray(40) { 20 }); keys(22, 96) } // past the players list to OK (keeps its picks)
                    "ORGANIZATION_MODE" -> keys(96) // Smart folders, highlighted first
                    "STORAGE_PERMISSION", "ZOOM_INTRO", "ZOOM_PICKER" -> keys(96)
                    else -> keys(100) // Y = Skip (default launcher, optimise, screen check, tracking, personalize, logins, scraping, tutorial)
                }
                Thread.sleep(2_000)
            }
            if (problem == null && !done()) problem = "it didn't reach its home screen in 25 minutes"
            closePicker()
            sh("am force-stop ${q(pkg)}")
        }
        problem?.let { return Result(false, (notes + it).joinToString("; ")) }
        val games = count("rom_game_sources")
        notes += "imported $games games"
        if (!grantedTo(pkg, dataUri) || !grantedTo(pkg, romsUri)) notes += "folder grants not read back"
        return Result(games > 0, notes.joinToString("; "), waiting = games == 0)
    }

    const val NEOSTATION = "com.neogamelab.neostation"

    /**
     * NeoStation 1.0.0-rc.2 (mapped on the Duo Lite, 1 Dec 2026). Its 8-page wizard saves everything in its own SQLite file
     * Android/data/<pkg>/files/user-data/data.sqlite (made on its first start): the games folder as a row of user_rom_folders
     * (the picker's tree URI, plus the folder grant), user_config.setup_completed = 1, and user_config.active_theme = the
     * System Art Pack's folder, whose pictures it downloads to user-data/themes/<pack>/ (pack.json + backgrounds/<system id>.webp
     * from cdn.neoassets.dev; the pack list is api.neoassets.dev/api/v1/packs, its first entry is the wizard's pick). Its user
     * data stays where the wizard suggests (internal Android/data), the ES-DE import is skipped (Artwork tab does that), and
     * its Screen Return accessibility service is never switched on. A NeoStation already set up is left as it is.
     */
    fun neostation(apk: String, romsDir: File?, cache: File): Result {
        val pkg = NEOSTATION
        if (romsDir == null) return Result(false, "no games folder found", waiting = true)
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (!sh("command -v sqlite3 >/dev/null && echo yes").text.contains("yes")) return Result(false, "this handheld has no sqlite3 to write its settings")
        val dir = "/data/media/0/Android/data/$pkg/files/user-data"
        val db = "$dir/data.sqlite"
        fun sql(s: String) = sh("sqlite3 ${q(db)} ${q(s)} 2>&1").text.trim()
        // Read-only, and only once the file is there: sqlite3 as root would otherwise make an empty root-owned file that blocks it.
        fun ready() = sh("[ -s ${q(db)} ] && sqlite3 -readonly ${q(db)} 'select count(*) from user_config where id=1' 2>/dev/null").text.trim() == "1"
        sh("am force-stop ${q(pkg)}")
        sh("appops set ${q(pkg)} MANAGE_EXTERNAL_STORAGE allow")
        // Its settings file is made on its first start.
        if (!ready()) {
            GammaOs.offDualStack(pkg) {
                sh("am start -n ${q(launcher)} >/dev/null 2>&1")
                val until = System.currentTimeMillis() + 90_000
                while (!ready() && System.currentTimeMillis() < until) Thread.sleep(1_500)
                Thread.sleep(3_000)
                sh("am force-stop ${q(pkg)}")
            }
            if (!ready()) return Result(false, "it didn't make its settings file in 90 seconds")
        }
        val uid = sh("stat -c %u ${q(dir)}").text.trim().toIntOrNull() ?: return Result(false, "its user-data folder isn't there")
        fun own(p: String) = "chown -hR $uid:1078 ${q(p)} && find ${q(p)} -type d -exec chmod 2770 {} + && find ${q(p)} -type f -exec chmod 660 {} +"
        if (sql("select setup_completed from user_config where id=1") == "1" && (sql("select count(*) from user_rom_folders").toIntOrNull() ?: 0) > 0)
            return Result(true, "already set up: left as it is")
        val root = storageRoot(romsDir)
        val rel = romsDir.absolutePath.removePrefix(root.absolutePath).trim('/')
        val uri = RootGrant.treeUri(RootGrant.volumeId(root), rel)
        val notes = mutableListOf("games " + rel + (if (root.absolutePath.startsWith("/storage/emulated")) " (internal)" else " (SD card)"))
        // A copy of its settings first (once), then the two values, written back into the file itself (no -wal left by root).
        if (!sh("[ -f ${q("$db.rgf-backup")} ] || sqlite3 ${q(db)} ${q(".backup '$db.rgf-backup'")} && echo ok").text.contains("ok"))
            return Result(false, "couldn't back up its settings")
        val w = sql("INSERT OR IGNORE INTO user_rom_folders(path) VALUES('${uri.replace("'", "''")}'); UPDATE user_config SET setup_completed=1 WHERE id=1; PRAGMA wal_checkpoint(TRUNCATE);")
        sh("chown $uid:1078 ${q(db)}* ${q("$db.rgf-backup")} 2>/dev/null; chmod 660 ${q(db)}* 2>/dev/null")
        if (sql("select setup_completed from user_config where id=1") != "1" || sql("select count(*) from user_rom_folders where path='${uri.replace("'", "''")}'") != "1")
            return Result(false, "its settings didn't read back ($w)")
        if (!grantedTo(pkg, uri)) RootGrant.grant(apk, pkg, launcher, uri)?.let { notes += "folder access not handed over ($it)" }
        // System Art Pack, as its wizard's Download does.
        if (sql("select active_theme from user_config where id=1").isEmpty()) notes += artPack(dir, uid, cache, ::sql, ::own)
        sh("am force-stop ${q(pkg)}")
        return Result(true, notes.joinToString("; "))
    }

    private fun artPack(dir: String, uid: Int, cache: File, sql: (String) -> String, own: (String) -> String): String = try {
        fun get(u: String): ByteArray? = (java.net.URL(u).openConnection() as java.net.HttpURLConnection).run {
            connectTimeout = 15_000; readTimeout = 30_000; setRequestProperty("User-Agent", "RGFSetup")
            try { if (responseCode == 200) inputStream.use { it.readBytes() } else null } finally { disconnect() }
        }
        val list = org.json.JSONObject(String(get("https://api.neoassets.dev/api/v1/packs") ?: error("pack list didn't download")))
        val pack = list.getJSONArray("themes").getJSONObject(0)
        val folder = pack.getString("folder").takeIf { Regex("[A-Za-z0-9_.-]+").matches(it) } ?: error("odd pack name")
        val ids = sql("select id from app_systems").lines().map { it.trim() }.filter { Regex("[A-Za-z0-9_.-]+").matches(it) } + "arcade"
        val tmp = File(cache, "neo-$folder").apply { deleteRecursively(); File(this, "backgrounds").mkdirs() }
        val keep = listOf("folder", "name", "author", "description", "donation_url", "version", "ai", "downloads", "systems_covered")
        File(tmp, "pack.json").writeText(org.json.JSONObject().apply { keep.forEach { k -> if (pack.has(k)) put(k, pack.get(k)) } }.toString())
        val pool = java.util.concurrent.Executors.newFixedThreadPool(8)
        val got = java.util.concurrent.atomic.AtomicInteger()
        ids.distinct().forEach { id -> pool.execute { get("https://cdn.neoassets.dev/packs/$folder/backgrounds/$id.webp")?.let { File(tmp, "backgrounds/$id.webp").writeBytes(it); got.incrementAndGet() } } }
        pool.shutdown(); pool.awaitTermination(5, java.util.concurrent.TimeUnit.MINUTES)
        if (got.get() == 0) error("no pictures downloaded")
        val dest = "$dir/themes/$folder"
        // Its themes folder is only made by its wizard's last page.
        val c = sh("mkdir -p ${q("$dir/themes")} && ${own("$dir/themes")} && rm -rf ${q("$dest.rgfpart")} && cp -r ${q(tmp.absolutePath)} ${q("$dest.rgfpart")} && [ ! -e ${q(dest)} ] && mv ${q("$dest.rgfpart")} ${q(dest)} && ${own(dest)} && echo ok").text
        tmp.deleteRecursively()
        if (!c.contains("ok")) { sh("rm -rf ${q("$dest.rgfpart")}"); error("pictures couldn't be put in place") }
        sql("UPDATE user_config SET active_theme='$folder' WHERE id=1; PRAGMA wal_checkpoint(TRUNCATE);")
        sh("chown $uid:1078 ${q("$dir/data.sqlite")}* 2>/dev/null")
        "art pack ${pack.optString("name", folder)} (${got.get()} pictures)"
    } catch (e: Exception) { "no art pack (${e.message}): choose one in its Settings" }

    const val DOLPHIN = "org.dolphinemu.dolphinemu"

    /**
     * Dolphin 2609b (mapped on the Duo Lite, 1 Dec): its games folders are Config/Dolphin.ini [General] ISOPath0..N = tree URIs
     * (each with a kept grant) and ISOPaths = the count. RGF's other Dolphin steps already set controls, touch buttons, Vulkan,
     * analytics and RetroAchievements through files. Folders already listed are left as they are.
     */
    fun dolphin(apk: String, dirs: List<File>): Result {
        val pkg = DOLPHIN
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (dirs.isEmpty()) return Result(false, "no GameCube or Wii games folder found")
        val uid = sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        val ini = "/data/media/0/Android/data/$pkg/files/Config/Dolphin.ini"
        sh("am force-stop ${q(pkg)}")
        val exists = sh("[ -f ${q(ini)} ] && echo yes").text.contains("yes")
        val old = if (exists) sh("cat ${q(ini)}").text else ""
        if (exists && old.isBlank()) return Result(false, "its Dolphin.ini couldn't be read, so it was left as it is")
        if ((StandaloneLook.getKey(old, "General", "ISOPaths")?.trim()?.toIntOrNull() ?: 0) > 0) {
            val again = dirs.mapNotNull { ungrantedOwnEntry(pkg, old, it) }
            for (u in again) RootGrant.grant(apk, pkg, launcher, u)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            if (again.isNotEmpty()) sh("am force-stop ${q(pkg)}")
            return Result(true, if (again.isEmpty()) "games folders already listed: left as they are" else "games folder access handed over again")
        }
        val uris = dirs.map { d -> RootGrant.treeUri(RootGrant.volumeId(storageRoot(d)), d.absolutePath.removePrefix(storageRoot(d).absolutePath)) }
        // The list first, then the grants: Dolphin releases grants for folders that aren't in its list when it starts (and
        // handing a grant over opens it for a moment), so granting first lost them (Duo Lite, 1 Dec).
        var text = old
        uris.forEachIndexed { i, u -> text = StandaloneLook.setKey(text, "General", "ISOPath$i", u) }
        text = StandaloneLook.setKey(text, "General", "ISOPaths", uris.size.toString())
        if (exists) sh("[ -f ${q("$ini.rgf-backup")} ] || cp -p ${q(ini)} ${q("$ini.rgf-backup")}")
        val w = ShizukuShell.run("mkdir -p ${q(File(ini).parent!!)} && chown $uid:1078 ${q(File(ini).parent!!)} && chmod 2770 ${q(File(ini).parent!!)} && cat > ${q("$ini.rgfpart")} && chown $uid:1078 ${q("$ini.rgfpart")} && chmod 660 ${q("$ini.rgfpart")} && mv -f ${q("$ini.rgfpart")} ${q(ini)}",
            text.byteInputStream())
        if (!w.ok) { sh("rm -f ${q("$ini.rgfpart")}"); return Result(false, "its Dolphin.ini couldn't be written (${w.err.take(80)})") }
        for (u in uris) RootGrant.grant(apk, pkg, launcher, u)?.let { return Result(false, "couldn't hand it its games folder: $it") }
        sh("am force-stop ${q(pkg)}")
        val notes = mutableListOf("games " + dirs.joinToString(" + ") { it.absolutePath.removePrefix(storageRoot(it).absolutePath).trim('/') })
        if (uris.any { !grantedTo(pkg, it) }) notes += "games folder grant not read back"
        return Result(true, notes.joinToString("; "))
    }

    const val DUCKSTATION = "com.github.stenzek.duckstation"

    /**
     * DuckStation's Port 1 bindings as its own Automatic Mapping makes them (seen on the Duo Lite, 1 Dec): "<InputDevice
     * descriptor>/Button<keycode>" and "<descriptor>/<+|->Axis<n>", Android's standard gamepad codes. D-pad and triggers follow
     * what the pad reports (hat axes or D-pad keys; GAS/BRAKE, R/LTRIGGER or R2/L2 buttons).
     */
    /** DuckStation / NetherSX2 list at least one games folder (an empty <set ... /> is not one; Fable review 2 L5). */
    fun hasPaths(prefs: String): Boolean = Regex("<set name=\"GameList/(?:Recursive)?Paths\">\\s*<string>").containsMatchIn(prefs)

    fun stenzekBindings(pad: android.view.InputDevice): Map<String, String> {
        val d = pad.descriptor
        fun has(axis: Int) = pad.getMotionRange(axis) != null
        fun b(code: Int) = "$d/Button$code"
        fun a(sign: Char, n: Int) = "$d/${sign}Axis$n"
        val m = linkedMapOf(
            "Cross" to b(96), "Circle" to b(97), "Square" to b(99), "Triangle" to b(100),
            "L1" to b(102), "R1" to b(103), "L3" to b(106), "R3" to b(107), "Select" to b(109), "Start" to b(108), "Analog" to b(110),
            "LLeft" to a('-', 0), "LRight" to a('+', 0), "LUp" to a('-', 1), "LDown" to a('+', 1))
        if (has(15) && has(16)) m += mapOf("Up" to a('-', 16), "Down" to a('+', 16), "Left" to a('-', 15), "Right" to a('+', 15))
        else m += mapOf("Up" to b(19), "Down" to b(20), "Left" to b(21), "Right" to b(22))
        val (rx, ry) = if (has(11) && has(14)) 11 to 14 else 12 to 13
        m += mapOf("RLeft" to a('-', rx), "RRight" to a('+', rx), "RUp" to a('-', ry), "RDown" to a('+', ry))
        m["L2"] = when { has(23) -> a('+', 23); has(17) -> a('+', 17); else -> b(104) }
        m["R2"] = when { has(22) -> a('+', 22); has(18) -> a('+', 18); else -> b(105) }
        if (pad.vibrator.hasVibrator()) m += mapOf("SmallMotor" to "$d/Vibrator0", "LargeMotor" to "$d/Vibrator1")
        return m
    }

    /**
     * DuckStation (mapped on the Duo Lite, 1 Dec; it has run its own setup on first start: Main/HasRunWizard). Everything is in its
     * default shared_prefs: games folder = <set name="GameList/RecursivePaths"> of tree URIs (plus a kept grant); controls =
     * Pad1/<button> strings ([stenzekBindings]); touch buttons off = TouchscreenController/View "none"; RetroAchievements =
     * Cheevos/Enabled, Cheevos/Username, Cheevos/Token (the token RGF's own sign-in got; never a password), Cheevos/ChallengeMode
     * for hardcore. Each only when never set, so a user's choices stay. Covers stay by hand (its downloader needs its screens).
     */
    fun duckstation(apk: String, gamesDir: File?, pad: android.view.InputDevice?, ra: RetroAchievements.Login?, hardcore: Boolean): Result {
        val pkg = DUCKSTATION
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        val file = "${pkg}_preferences.xml"
        sh("am force-stop ${q(pkg)}")
        val old = sh("cat ${q("/data/data/$pkg/shared_prefs/$file")} 2>/dev/null").text
        fun set(name: String) = old.contains("name=\"$name\"")
        val put = linkedMapOf<String, String>()
        val notes = mutableListOf<String>()
        var treeUri: String? = null
        if (hasPaths(old)) {
            treeUri = ungrantedOwnEntry(pkg, old, gamesDir)
            notes += if (treeUri != null) "games folder access handed over again" else "games folder already chosen: left as it is"
        }
        else if (gamesDir == null) notes += "no PS1 games folder found"
        else {
            treeUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
            put["GameList/RecursivePaths"] = "<set name=\"GameList/RecursivePaths\">\n        <string>${xmlText(treeUri)}</string>\n    </set>"
            notes += "games " + gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/')
        }
        if (set("Pad1/Cross")) notes += "controls already mapped: left as they are"
        else if (pad == null) notes += "no built-in gamepad found for its controls"
        else {
            for ((k, v) in stenzekBindings(pad)) put["Pad1/$k"] = "<string name=\"Pad1/$k\">${xmlText(v)}</string>"
            notes += "controls mapped to ${pad.name}"
        }
        if (!set("TouchscreenController/View")) { put["TouchscreenController/View"] = "<string name=\"TouchscreenController/View\">none</string>"; notes += "touch buttons off" }
        // Enabled/ChallengeMode are written even when present: DuckStation writes both as false defaults on its first start,
        // so "present" doesn't mean the user chose them (Fable review 2 L13, checked against its first-start prefs).
        if (ra != null && !set("Cheevos/Token")) {
            put["Cheevos/Enabled"] = "<boolean name=\"Cheevos/Enabled\" value=\"true\" />"
            put["Cheevos/Username"] = "<string name=\"Cheevos/Username\">${xmlText(ra.user)}</string>"
            put["Cheevos/Token"] = "<string name=\"Cheevos/Token\">${xmlText(ra.token)}</string>"
            put["Cheevos/LoginTimestamp"] = "<string name=\"Cheevos/LoginTimestamp\">${System.currentTimeMillis() / 1000}</string>"
            put["Cheevos/ChallengeMode"] = "<boolean name=\"Cheevos/ChallengeMode\" value=\"$hardcore\" />"
            notes += "RetroAchievements signed in (${if (hardcore) "hardcore" else "softcore"})"
        }
        if (put.isNotEmpty()) putPrefs(pkg, file, put)?.let { return Result(false, it) }
        // The list first, then the grant (as Dolphin: an app may drop grants for folders it doesn't list).
        if (treeUri != null) {
            RootGrant.grant(apk, pkg, launcher, treeUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            sh("am force-stop ${q(pkg)}")
            if (!grantedTo(pkg, treeUri)) notes += "games folder grant not read back"
        }
        // Fable review 2 L4: with no games folder (none listed, none on the card) it isn't set up: not done, not a failure.
        if (notes.contains("no PS1 games folder found")) return Result(false, notes.joinToString("; "), waiting = true)
        return Result(true, notes.joinToString("; "))
    }

    /** NetherSX2 builds: 4248, NetherSX2-Turnip 4248 and NetherSX2-Turnip Classic 3668 (one settings format). */
    val NETHERSX2 = listOf("xyz.aethersx2.android", "xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip")

    /**
     * NetherSX2 4248 (mapped on the Duo Lite, 1 Dec; the owner's own install gave the same keys). Its default shared_prefs hold
     * everything: games folder = <set name="GameList/RecursivePaths"> of tree URIs (plus a kept grant); its wizard done =
     * UI/HasRunWizard; controls = Pad1/<button>, exactly as DuckStation's Automatic Mapping writes them ([stenzekBindings], checked
     * key by key against NetherSX2's own Automatic Mapping); touch buttons off = TouchscreenController/View "none"; Vulkan =
     * EmuCore/GS/Renderer "14" (OpenGL 12, the default); RetroAchievements = Achievements/Enabled, Username, Token,
     * LoginTimestamp, ChallengeMode (key names from its code). Each only when not set yet; the renderer only on a first setup
     * (no games folder yet), so a user's later choice stays. Its BIOS is the file RGF copies into its files/bios (picked by itself).
     */
    fun nethersx2(pkg: String, apk: String, gamesDir: File?, pad: android.view.InputDevice?, ra: RetroAchievements.Login?, hardcore: Boolean): Result {
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        val file = "${pkg}_preferences.xml"
        sh("am force-stop ${q(pkg)}")
        val old = sh("cat ${q("/data/data/$pkg/shared_prefs/$file")} 2>/dev/null").text
        fun set(name: String) = old.contains("name=\"$name\"")
        val put = linkedMapOf<String, String>()
        val notes = mutableListOf<String>()
        var treeUri: String? = null
        val fresh = !hasPaths(old)
        if (!fresh) {
            treeUri = ungrantedOwnEntry(pkg, old, gamesDir)
            notes += if (treeUri != null) "games folder access handed over again" else "games folder already chosen: left as it is"
        }
        else if (gamesDir == null) notes += "no PS2 games folder found"
        else {
            treeUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
            put["GameList/RecursivePaths"] = "<set name=\"GameList/RecursivePaths\">\n        <string>${xmlText(treeUri)}</string>\n    </set>"
            notes += "games " + gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/')
        }
        if (!Regex("name=\"UI/HasRunWizard\" value=\"true\"").containsMatchIn(old)) put["UI/HasRunWizard"] = "<boolean name=\"UI/HasRunWizard\" value=\"true\" />"
        if (set("Pad1/Cross")) notes += "controls already mapped: left as they are"
        else if (pad == null) notes += "no built-in gamepad found for its controls"
        else {
            for ((k, v) in stenzekBindings(pad)) put["Pad1/$k"] = "<string name=\"Pad1/$k\">${xmlText(v)}</string>"
            if (!set("Pad1/Type")) put["Pad1/Type"] = "<string name=\"Pad1/Type\">DualShock2</string>"
            notes += "controls mapped to ${pad.name}"
        }
        // Its first start writes the default "analog_stick"; a user's own choice is anything else.
        if (!set("TouchscreenController/View") || (fresh && old.contains("name=\"TouchscreenController/View\">analog_stick<"))) {
            put["TouchscreenController/View"] = "<string name=\"TouchscreenController/View\">none</string>"; notes += "touch buttons off"
        }
        if (fresh && (!set("EmuCore/GS/Renderer") || old.contains("name=\"EmuCore/GS/Renderer\">12<"))) {
            put["EmuCore/GS/Renderer"] = "<string name=\"EmuCore/GS/Renderer\">14</string>"; notes += "renderer Vulkan"
        }
        if (ra != null && !set("Achievements/Token")) {
            put["Achievements/Enabled"] = "<boolean name=\"Achievements/Enabled\" value=\"true\" />"
            put["Achievements/Username"] = "<string name=\"Achievements/Username\">${xmlText(ra.user)}</string>"
            put["Achievements/Token"] = "<string name=\"Achievements/Token\">${xmlText(ra.token)}</string>"
            put["Achievements/LoginTimestamp"] = "<string name=\"Achievements/LoginTimestamp\">${System.currentTimeMillis() / 1000}</string>"
            put["Achievements/ChallengeMode"] = "<boolean name=\"Achievements/ChallengeMode\" value=\"$hardcore\" />"
            notes += "RetroAchievements signed in (${if (hardcore) "hardcore" else "softcore"})"
        }
        if (put.isNotEmpty()) putPrefs(pkg, file, put)?.let { return Result(false, it) }
        if (treeUri != null) {
            RootGrant.grant(apk, pkg, launcher, treeUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            sh("am force-stop ${q(pkg)}")
            if (!grantedTo(pkg, treeUri)) notes += "games folder grant not read back"
        }
        // Fable review 2 L4: with no games folder (none listed, none on the card) it isn't set up: not done, not a failure.
        if (notes.contains("no PS2 games folder found")) return Result(false, notes.joinToString("; "), waiting = true)
        return Result(true, notes.joinToString("; "))
    }

    /**
     * Sets keys in one section of a Qt-style ini (Eden's config.ini: "key=value", no spaces, "\default" partners), keeping
     * every other line as it is; the section is added at the end when missing.
     */
    fun qtIniSet(text: String, section: String, entries: Map<String, String>): String {
        val nl = if (text.contains("\r\n")) "\r\n" else "\n"
        val lines = text.split(nl).toMutableList()
        var start = lines.indexOfFirst { it.trim() == "[$section]" }
        if (start < 0) {
            while (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.size - 1)
            lines += "[$section]"; start = lines.size - 1; lines += ""
        }
        var end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        for ((k, v) in entries) {
            val at = (start + 1 until end).firstOrNull { lines[it].startsWith("$k=") }
            if (at != null) lines[at] = "$k=$v" else { lines.add(end.coerceAtMost(lines.size).let { e -> if (e > start + 1 && lines[e - 1].isEmpty()) e - 1 else e }, "$k=$v"); end++ }
        }
        return lines.joinToString(nl)
    }

    fun qtIniGet(text: String, section: String, key: String): String? {
        var inSec = false
        for (l in text.lines()) {
            val t = l.trim()
            if (t.startsWith("[") && t.endsWith("]")) { inSec = t == "[$section]"; continue }
            if (inSec && t.startsWith("$key=")) return t.substringAfter('=')
        }
        return null
    }

    /**
     * Eden's bindings for one player as its own "Auto-map a controller" writes them (Duo Lite, 1 Dec):
     * "engine:android,port:0,guid:<productId %016x><vendorId %016x>,button:<code>,display:<name> 0", axis buttons with
     * threshold 0.5 and invert +/-, sticks with axis_x/axis_y. Triggers and D-pad follow what the pad reports.
     */
    fun edenBindings(pad: android.view.InputDevice, player: Int): Map<String, String> {
        val tail = "guid:" + String.format("%016x%016x", pad.productId, pad.vendorId) + ","
        val disp = ",display:${pad.name.replace(Regex("[\",:]"), " ").trim()} 0"
        fun has(axis: Int) = pad.getMotionRange(axis) != null
        fun b(code: Int) = "\"engine:android,port:0,${tail}button:$code$disp\""
        fun ax(n: Int, inv: Char) = "\"engine:android,port:0,${tail}axis:$n,threshold:0.5,invert:$inv$disp\""
        fun stick(x: Int, y: Int) = "\"engine:android,port:0,${tail}axis_x:$x,axis_y:$y,offset_x:0,offset_y:0,invert_x:+,invert_y:-$disp\""
        val p = "player_${player}_"
        val m = linkedMapOf(
            "button_a" to b(97), "button_b" to b(96), "button_x" to b(100), "button_y" to b(99),
            "button_lstick" to b(106), "button_rstick" to b(107), "button_l" to b(102), "button_r" to b(103),
            "button_plus" to b(108), "button_minus" to b(109),
            "button_zl" to when { has(17) -> ax(17, '+'); has(23) -> ax(23, '+'); else -> b(104) },
            "button_zr" to when { has(18) -> ax(18, '+'); has(22) -> ax(22, '+'); else -> b(105) },
            "lstick" to stick(0, 1), "rstick" to if (has(11) && has(14)) stick(11, 14) else stick(12, 13))
        if (has(15) && has(16)) m += mapOf("button_dleft" to ax(15, '-'), "button_dup" to ax(16, '-'), "button_dright" to ax(15, '+'), "button_ddown" to ax(16, '+'))
        else m += mapOf("button_dleft" to b(21), "button_dup" to b(19), "button_dright" to b(22), "button_ddown" to b(20))
        val out = linkedMapOf<String, String>()
        for ((k, v) in m) { out["$p$k\\default"] = "false"; out["$p$k"] = v }
        return out
    }

    const val EDEN = "dev.eden.eden_emulator"

    /**
     * Eden 0.2.1 (mapped on the Duo Lite, 1 Dec, from its wizard and "Auto-map a controller"; RGF already installs its keys,
     * firmware and turns its overlay off). files/config/config.ini [UI] Paths\gamedirs\size + \1\path (tree URI, plus a kept
     * grant) + \1\deep_scan (RGF's Eden rule); [Controls] player_0_* and player_8_* (handheld) = [edenBindings]; shared_prefs
     * FirstApplicationLaunch false (its wizard done). Each only when not already set.
     */
    fun eden(apk: String, gamesDir: File?, pad: android.view.InputDevice?): Result {
        val pkg = EDEN
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        val uid = sh("stat -c %u ${q("/data/data/$pkg")}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        val ini = "/data/media/0/Android/data/$pkg/files/config/config.ini"
        sh("am force-stop ${q(pkg)}")
        val old = sh("cat ${q(ini)} 2>/dev/null").text
        if (!old.contains("[Controls]")) return Result(false, "its config.ini isn't there yet (open it once, then run Set Up again)")
        var text = old
        val notes = mutableListOf<String>()
        var treeUri: String? = null
        if ((qtIniGet(old, "UI", "Paths\\gamedirs\\size")?.toIntOrNull() ?: 0) > 0) {
            treeUri = ungrantedOwnEntry(pkg, old, gamesDir)
            notes += if (treeUri != null) "games folder access handed over again" else "games folder already chosen: left as it is"
        }
        else if (gamesDir == null) notes += "no Switch games folder found"
        else {
            treeUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
            text = qtIniSet(text, "UI", linkedMapOf("Paths\\gamedirs\\size" to "1", "Paths\\gamedirs\\1\\path" to "\"$treeUri\"",
                "Paths\\gamedirs\\1\\deep_scan\\default" to "false", "Paths\\gamedirs\\1\\deep_scan" to "true"))
            notes += "games " + gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/') + " (deep scan)"
        }
        val a0 = qtIniGet(old, "Controls", "player_0_button_a").orEmpty()
        if (a0.isNotEmpty() && a0 != "[empty]") notes += "controls already mapped: left as they are"
        else if (pad == null) notes += "no built-in gamepad found for its controls"
        else { text = qtIniSet(text, "Controls", edenBindings(pad, 0) + edenBindings(pad, 8)); notes += "controls mapped to ${pad.name}" }
        if (text != old) {
            sh("[ -f ${q("$ini.rgf-backup")} ] || cp -p ${q(ini)} ${q("$ini.rgf-backup")}")
            val w = ShizukuShell.run("cat > ${q("$ini.rgfpart")} && chown $uid:1078 ${q("$ini.rgfpart")} && chmod 660 ${q("$ini.rgfpart")} && mv -f ${q("$ini.rgfpart")} ${q(ini)}", text.byteInputStream())
            if (!w.ok) { sh("rm -f ${q("$ini.rgfpart")}"); return Result(false, "its config.ini couldn't be written (${w.err.take(80)})") }
        }
        if (!sh("cat ${q("/data/data/$pkg/shared_prefs/${pkg}_preferences.xml")} 2>/dev/null").text.contains("name=\"FirstApplicationLaunch\""))
            putPrefs(pkg, "${pkg}_preferences.xml", mapOf("FirstApplicationLaunch" to "<boolean name=\"FirstApplicationLaunch\" value=\"false\" />"))
                ?.let { notes += "its welcome pages couldn't be marked done ($it)" }
        if (treeUri != null) {
            RootGrant.grant(apk, pkg, launcher, treeUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            sh("am force-stop ${q(pkg)}")
            if (!grantedTo(pkg, treeUri)) notes += "games folder grant not read back"
        }
        // Fable review 2 L4: with no games folder (none listed, none on the card) it isn't set up: not done, not a failure.
        if (notes.contains("no Switch games folder found")) return Result(false, notes.joinToString("; "), waiting = true)
        return Result(true, notes.joinToString("; "))
    }

    const val APS3E = "aenu.aps3e"

    /**
     * aPS3e 2.43 (mapped on the Duo Lite, 1 Dec, from its own first run and its source, aenu1/aps3e QuickStartActivity):
     *  - games folder: shared_prefs `iso_dir` = the tree URI of the card's ps3 folder, plus a kept grant for it;
     *  - firmware: installed when `config/dev_flash/.installed` exists. Only aPS3e can unpack PS3UPDAT.PUP, so RGF keeps the
     *    unpacked dev_flash in the card's AutoSetup/firmware/ps3 once one exists (the user's own files, on their card only) and
     *    copies it into the next install;
     *  - its welcome pages are skipped once `config/default_config.yml` exists: aPS3e's own built-in config.yml (its defaults are
     *    what the welcome pages chose here: the handheld's own GPU driver, font from the firmware). Written only once the firmware
     *    is in, so without one aPS3e still opens on its firmware page.
     * A games folder already chosen, firmware already installed or settings already made are left as they are.
     */
    fun aps3e(apk: String, card: File, gamesDir: File?): Result {
        val pkg = APS3E
        val launcher = launcher(pkg) ?: return Result(false, "couldn't find its launcher activity")
        if (gamesDir == null) return if (setUpAlready("/data/data/$pkg/shared_prefs/${pkg}_preferences.xml", Regex("name=\"iso_dir\"")))
            Result(true, "already set up: left as it is") else Result(false, "no PS3 games folder found")
        val dataRoot = "/data/data/$pkg"
        val prefs = "$dataRoot/shared_prefs/${pkg}_preferences.xml"
        val uid = sh("stat -c %u ${q(dataRoot)}").text.trim().toIntOrNull() ?: return Result(false, "its data folder isn't there")
        val ext = "/data/media/0/Android/data/$pkg"
        val cfg = "$ext/files/aps3e/config"
        val saved = File(card, "AutoSetup/firmware/ps3/dev_flash").absolutePath
        val notes = mutableListOf<String>()
        sh("am force-stop ${q(pkg)}")

        // 1. Games folder.
        val gamesUri = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
        val exists = sh("[ -f ${q(prefs)} ] && echo yes").text.contains("yes")
        if (exists && sh("cat ${q(prefs)}").text.contains("name=\"iso_dir\"")) notes += "games folder already chosen: left as it is"
        else {
            RootGrant.grant(apk, pkg, launcher, gamesUri)?.let { return Result(false, "couldn't hand it its games folder: $it") }
            sh("am force-stop ${q(pkg)}")
            putPrefs(pkg, "${pkg}_preferences.xml", mapOf("iso_dir" to "<string name=\"iso_dir\">${xmlText(gamesUri)}</string>"))
                ?.let { return Result(false, "couldn't write its games folder: $it") }
            notes += "games " + gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath).trim('/')
            if (!grantedTo(pkg, gamesUri)) notes += "games folder grant not read back"
        }

        // 2. Firmware: from the card's saved copy into aPS3e, or from aPS3e to the card for next time. Copies go to a .rgfpart
        // folder first and are moved into place only when complete and only where nothing is (Fable review 1: never a delete
        // first, never a part copy that looks installed). Firmware already there is never replaced.
        fun there(p: String) = sh("[ -e ${q(p)} ] && echo yes").text.contains("yes")
        fun hasFiles(p: String) = sh("[ -d ${q(p)} ] && ls -A ${q(p)} | head -1").text.isNotBlank()
        // Android/data on /data/media: owned by the app, group ext_data_rw (1078), folders setgid (as aPS3e makes them).
        fun own(p: String) = "chown -hR $uid:1078 ${q(p)} && find ${q(p)} -type d -exec chmod 2770 {} + && find ${q(p)} -type f -exec chmod 660 {} +"
        var installed = there("$cfg/dev_flash/.installed")
        var failed: String? = null
        if (installed) {
            if (!there("$saved/.installed")) {
                if (hasFiles(saved)) notes += "the card already has an AutoSetup/firmware/ps3/dev_flash folder (not complete): left as it is"
                else {
                    val c = sh("mkdir -p ${q(File(saved).parent!!)} && rm -rf ${q("$saved.rgfpart")} && cp -r ${q("$cfg/dev_flash")} ${q("$saved.rgfpart")} && " +
                        "[ -e ${q("$saved.rgfpart/.installed")} ] && (rmdir ${q(saved)} 2>/dev/null || true) && mv ${q("$saved.rgfpart")} ${q(saved)} && [ -e ${q("$saved/.installed")} ] && echo ok")
                    if (!c.text.contains("ok")) sh("rm -rf ${q("$saved.rgfpart")}")
                    notes += if (c.text.contains("ok")) "its PS3 firmware kept on the card (AutoSetup/firmware/ps3) for the next install" else "its PS3 firmware couldn't be kept on the card"
                }
            } else notes += "PS3 firmware already installed"
        } else if (hasFiles("$cfg/dev_flash")) {
            notes += "its dev_flash folder already has files (an earlier or part install): left as it is; aPS3e asks for its firmware"
        } else if (there("$saved/.installed")) {
            val need = sh("du -sk ${q(saved)}").text.trim().substringBefore('\t').substringBefore(' ').toLongOrNull() ?: 0L
            val free = sh("df -k ${q("/data/media/0")} | tail -1").text.trim().split(Regex("\\s+")).getOrNull(3)?.toLongOrNull() ?: Long.MAX_VALUE
            if (need > 0 && free < need + 100_000) failed = "not enough room on internal storage for its PS3 firmware (${need / 1024} MB)"
            else {
                val part = "$cfg/dev_flash.rgfpart"
                val c = sh("mkdir -p ${q(cfg)} && rm -rf ${q(part)} && cp -r ${q(saved)} ${q(part)} && [ -e ${q("$part/.installed")} ] && ${own(part)} && " +
                    "(rmdir ${q("$cfg/dev_flash")} 2>/dev/null || true) && mv ${q(part)} ${q("$cfg/dev_flash")} && echo ok")
                installed = c.text.contains("ok") && there("$cfg/dev_flash/.installed")
                if (!installed) { sh("rm -rf ${q(part)}"); failed = "the card's PS3 firmware couldn't be copied in (${c.err.take(80)})" }
                else notes += "PS3 firmware copied in from the card"
            }
        } else notes += "no unpacked PS3 firmware yet: aPS3e asks for PS3UPDAT.PUP the first time it opens"
        failed?.let { return Result(false, (notes + it).joinToString("; ")) }

        // 3. Its own built-in settings as the chosen ones, so its welcome pages are done (only with firmware in).
        if (installed && !there("$cfg/default_config.yml")) {
            val base = sh("pm path ${q(pkg)}").text.lines().map { it.trim() }.firstOrNull { it.startsWith("package:") && it.endsWith("base.apk") }?.removePrefix("package:")
            val yml = try { base?.let { java.util.zip.ZipFile(it).use { z -> z.getEntry("assets/config/config.yml")?.let { e -> z.getInputStream(e).readBytes() } } } } catch (_: Exception) { null }
            if (yml == null) notes += "its built-in settings couldn't be read, so it shows its welcome pages once"
            else {
                val d = "$cfg/default_config.yml"
                val w = ShizukuShell.run("mkdir -p ${q(cfg)} && cat > ${q("$d.rgfpart")} && chown $uid:1078 ${q("$d.rgfpart")} && chmod 660 ${q("$d.rgfpart")} && " +
                    "mv -f ${q("$d.rgfpart")} ${q(d)} && ([ -e ${q("$cfg/config.yml")} ] || cp -p ${q(d)} ${q("$cfg/config.yml")})", yml.inputStream())
                if (w.ok && there(d)) notes += "welcome pages done (its own default settings)"
                else { sh("rm -f ${q("$d.rgfpart")}"); return Result(false, (notes + "its settings couldn't be written (${w.err.take(80)})").joinToString("; ")) }
            }
        }
        sh("am force-stop ${q(pkg)}")
        // Without unpacked firmware yet it isn't a failure: aPS3e asks for PS3UPDAT.PUP itself when it first opens.
        return Result(installed, notes.joinToString("; "), waiting = !installed)
    }

    /** Does [pkg] hold a persisted grant for [uri]? (dumpsys activity permissions: the URI line, then targetPkg, then persisted=0x3.) */
    /**
     * Fable review 2: a recipe writes the folder into the settings, then hands it over; if that hand-over failed, the next run
     * found its own entry and said "already chosen". The tree URI of [gamesDir] when the settings [text] list exactly it
     * (RGF's own entry) and the app holds no grant for it, so the caller hands it over again; else null.
     */
    fun ungrantedOwnEntry(pkg: String, text: String, gamesDir: File?): String? {
        if (gamesDir == null) return null
        val u = RootGrant.treeUri(RootGrant.volumeId(storageRoot(gamesDir)), gamesDir.absolutePath.removePrefix(storageRoot(gamesDir).absolutePath))
        if (!text.contains(u) && !text.contains(xmlText(u))) return null
        return if (grantedTo(pkg, u)) null else u
    }

    /**
     * Fable review 2 L3: with no games folder on the card, an app that is already set up is "left as it is" (done), not a
     * failure. True when the settings file at [path] matches [setUp].
     */
    fun setUpAlready(path: String, setUp: Regex): Boolean = setUp.containsMatchIn(sh("cat ${q(path)} 2>/dev/null").text)

    fun grantedTo(pkg: String, uri: String): Boolean {
        val lines = sh("dumpsys activity permissions").text.lines()
        return lines.indices.any { i -> lines[i].contains("UriPermission{") && lines[i].contains(uri + " ") &&
            lines.getOrNull(i + 1).orEmpty().contains("targetPkg=$pkg") && Regex("persisted=0x[1-3]").containsMatchIn(lines.getOrNull(i + 2).orEmpty()) } // aPS3e keeps read only (0x1)
    }

    /** /storage/emulated/0 or /storage/<id> that [f] is on. */
    fun storageRoot(f: File): File {
        val p = f.absolutePath
        return if (p.startsWith("/storage/emulated/0")) File("/storage/emulated/0")
        else File("/storage/" + p.removePrefix("/storage/").substringBefore('/'))
    }
}
