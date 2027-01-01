package com.example.sdcardautoloadforandroidsetup.data

import java.io.File
import java.util.zip.ZipInputStream

/**
 * Installs Switch keys and firmware into Yuzu-based emulators (Eden, Citron) the way their own
 * "Install keys" / "Install firmware" do: keys go to <user>/keys/, and the firmware's .nca files
 * go to <user>/nand/system/Contents/registered/. <user> is the app's Android/data/<pkg>/files
 * folder, reached through Shizuku.
 */
class SwitchInstaller(private val access: StorageAccess) {

    companion object {
        val PACKAGES = listOf("dev.eden.eden_emulator", "dev.igawa6.edenduo", "dev.lemon.lemon_emulator", PackExtras.EDEN_NIGHTLY, "org.citron.citron_emu")
    }

    /** 29 Dec: the emulators whose keys are older than their firmware after [install] (said under To do). */
    val keysTooOld = linkedSetOf<String>()

    /** The start of every firmware file in [dir], read in one go. */
    private fun heads(dir: File): Sequence<ByteArray> {
        val out = ShizukuShell.run("cd ${ShizukuShell.q(dir.absolutePath)} && find . -type f -size +2 | while read -r f; do head -c ${SwitchMatch.HEAD} \"\$f\"; done").out
        return (0 until out.size / SwitchMatch.HEAD).asSequence().map { out.copyOfRange(it * SwitchMatch.HEAD, (it + 1) * SwitchMatch.HEAD) }
    }

    private fun installedText(f: File): String = try { if (access.size(f) > 0) String(access.readBytes(f)) else "" } catch (_: Exception) { "" }

    /**
     * Returns how many files were written. Keys and firmware already in the emulator are only ever replaced by newer ones that
     * belong together (owner, 29 Dec); the old firmware goes only after the new one is in and read back.
     */
    fun install(
        packageName: String,
        appName: String,
        found: Map<String, File>,
        workDir: File,
        log: (String, Boolean) -> Unit,
        status: (String) -> Unit
    ): Int {
        val user = access.resolve("Android/data/$packageName/files")
        if (!access.isDirectory(user)) {
            log("$appName: its folder isn't there yet (open it once), so keys and firmware were skipped", true)
            return 0
        }
        var written = 0
        keysTooOld -= packageName

        // Keys.
        for (name in listOf("prod.keys", "title.keys")) {
            val src = found[name] ?: continue
            val dest = File(user, "keys/$name")
            val size = access.size(dest)
            if (name == "prod.keys" && size > 0) {
                val mine = try { src.readText() } catch (_: Exception) { "" }
                val has = installedText(dest)
                if (mine == has) continue
                if (FirmwareFinder.masterKeyLevel(has) > FirmwareFinder.masterKeyLevel(mine)) { log("$appName: its keys are newer than ${src.path}, left as they are", false); continue }
            } else if (size >= src.length()) continue // title.keys: never swapped for a shorter list
            access.copyFrom(src, dest)
            written++
            log("$appName: installed $name", false)
        }
        if (found["prod.keys"] == null) log(Build75sRules.KEYS_WARN.replace("%s", appName), false)

        // Firmware.
        val fw = found["switch_firmware"]
        if (fw == null) {
            log(Build75sRules.FIRMWARE_WARN.replace("%s", appName), false)
            return written
        }
        val registered = File(user, "nand/system/Contents/registered")
        val existing = access.listFilesRecursive(registered).count { it.first.endsWith(".nca", true) }
        val keyText = installedText(File(user, "keys/prod.keys")).ifEmpty { try { found["prod.keys"]?.readText().orEmpty() } catch (_: Exception) { "" } }
        val level = FirmwareFinder.masterKeyLevel(keyText)
        val hk = SwitchMatch.headerKey(keyText)
        val mine = hk?.let { SwitchMatch.infoOf(fw, it) }
        val has = if (existing > 0 && hk != null) SwitchMatch.info(heads(registered), hk) else null
        val act = SwitchMatch.decide(existing, mine, has, level)
        val inUse = if (act == SwitchMatch.Act.INSTALL || act == SwitchMatch.Act.UPDATE) mine else has
        if (level >= 0 && inUse != null && inUse.needs > level || act == SwitchMatch.Act.KEYS_TOO_OLD) {
            keysTooOld += packageName
            log("WARN $appName: ${if (act == SwitchMatch.Act.KEYS_TOO_OLD) fw.name else "its firmware"} needs newer prod.keys than the ones found", false)
        }
        if (act == SwitchMatch.Act.KEEP || act == SwitchMatch.Act.KEYS_TOO_OLD) {
            log("$appName: already has firmware ($existing files), left as it is" + (if (act == SwitchMatch.Act.KEEP && mine != null && has != null) ": it's as new as ${fw.name}" else ""), false)
            return written
        }
        // Next to the old one until every file is in: a stop or a full storage in between leaves the emulator as it was.
        val target = if (act == SwitchMatch.Act.UPDATE) File(registered.parentFile, "registered.rgf-new") else registered
        if (target != registered) ShizukuShell.run("rm -rf ${ShizukuShell.q(target.absolutePath)}")
        val n = try { copyFirmware(fw, target, workDir, appName, status) } catch (e: Exception) {
            if (target != registered) ShizukuShell.run("rm -rf ${ShizukuShell.q(target.absolutePath)}")
            throw e
        }
        if (target != registered) {
            val got = SwitchMatch.info(heads(target), hk!!)
            val new = ShizukuShell.q(target.absolutePath); val now = ShizukuShell.q(registered.absolutePath); val old = ShizukuShell.q(registered.absolutePath + ".rgf-old")
            if (got != mine) { ShizukuShell.run("rm -rf $new"); log("$appName: the newer firmware didn't read back whole, so the old one stays", true); return written }
            // Closed first: an open emulator keeps the old files' list.
            val r = ShizukuShell.run("am force-stop $packageName; rm -rf $old; mv $now $old && { mv $new $now || { mv $old $now; false; }; } && rm -rf $old")
            if (!r.ok) { ShizukuShell.run("rm -rf $new"); log("$appName: the newer firmware couldn't be put in (${r.err.trim()}), so the old one stays", true); return written }
            log("$appName: firmware updated from ${fw.name} ($n files, matches its keys)", false)
        } else log("$appName: installed firmware from ${fw.name} ($n files)", false)
        return written + n
    }

    /** Every .nca of [fw] (a zip or a folder) into [registered]; how many. */
    private fun copyFirmware(fw: File, registered: File, workDir: File, appName: String, status: (String) -> Unit): Int {
        var n = 0
        if (fw.isDirectory) {
            val ncas = fw.listFiles { f -> f.isFile && f.extension.equals("nca", true) }.orEmpty()
            for (f in ncas) {
                status("$appName firmware: ${++n}/${ncas.size}")
                access.copyFrom(f, File(registered, f.name))
            }
        } else {
            workDir.mkdirs()
            val tmp = File(workDir, "fw-part.nca")
            ZipInputStream(fw.inputStream().buffered()).use { zin ->
                while (true) {
                    val e = zin.nextEntry ?: break
                    val name = e.name.substringAfterLast('/')
                    if (e.isDirectory || !name.endsWith(".nca", true)) continue
                    status("$appName firmware: ${++n} files")
                    // Through a temp file: the Shizuku write closes the stream it's given.
                    tmp.outputStream().use { zin.copyTo(it) }
                    access.copyFrom(tmp, File(registered, name))
                }
            }
            tmp.delete()
        }
        return n
    }
}
