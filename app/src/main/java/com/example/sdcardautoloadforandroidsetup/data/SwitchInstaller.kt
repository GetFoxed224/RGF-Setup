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
        val PACKAGES = listOf("dev.eden.eden_emulator", "dev.igawa6.edenduo", "dev.lemon.lemon_emulator", "org.citron.citron_emu")
    }

    /** Returns how many files were written. Skips anything already in place. */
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

        // Keys.
        for (name in listOf("prod.keys", "title.keys")) {
            val src = found[name] ?: continue
            val dest = File(user, "keys/$name")
            if (access.size(dest) == src.length()) continue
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
        if (existing > 0) {
            log("$appName: already has firmware ($existing files), left as it is", false)
            return written
        }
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
        log("$appName: installed firmware from ${fw.name} ($n files)", false)
        return written + n
    }
}
