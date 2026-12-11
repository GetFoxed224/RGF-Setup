package com.example.sdcardautoloadforandroidsetup.data

import android.os.Environment
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * File operations on internal storage paths. Paths under Android/data or Android/obb go
 * through Shizuku (normal apps can't reach them); everything else uses plain file access.
 */
class StorageAccess {

    val internalRoot: File = Environment.getExternalStorageDirectory()

    fun resolve(relativePath: String): File = File(internalRoot, relativePath.trimStart('/'))

    fun needsShizuku(path: File): Boolean {
        val p = path.absolutePath
        return p.contains("/Android/data/") || p.endsWith("/Android/data") ||
            p.contains("/Android/obb/") || p.endsWith("/Android/obb")
    }

    /** True if this path can be reached right now (Shizuku running, or not needed). */
    fun canReach(path: File): Boolean = !needsShizuku(path) || ShizukuShell.isReady

    fun exists(path: File): Boolean =
        if (needsShizuku(path)) ShizukuShell.run("[ -e ${ShizukuShell.q(path.absolutePath)} ]").ok
        else path.exists()

    fun isDirectory(path: File): Boolean =
        if (needsShizuku(path)) ShizukuShell.run("[ -d ${ShizukuShell.q(path.absolutePath)} ]").ok
        else path.isDirectory

    fun write(dest: File, input: InputStream) {
        // GammaOS fork (owner rule): never write into the own folder of an app GammaOS installed.
        GammaOs.protectedOwner(dest.absolutePath)?.let { input.close(); throw GammaOs.Protected(it) }
        if (needsShizuku(dest)) {
            val parent = dest.parentFile?.absolutePath ?: "/"
            val made = missingDirs(parent)
            val r = ShizukuShell.run(
                "mkdir -p ${ShizukuShell.q(parent)} && cat > ${ShizukuShell.q(dest.absolutePath)}",
                input
            )
            if (!r.ok) throw IOException("Write failed for ${dest.absolutePath}: ${r.err}")
            makeAppWritable(dest, made)
        } else {
            dest.parentFile?.mkdirs()
            input.use { inp -> dest.outputStream().use { inp.copyTo(it) } }
        }
    }

    /** The folders above (and including) [dir] that don't exist yet, deepest first (one shell call). */
    fun missingDirs(dir: String): List<String> = try {
        ShizukuShell.run("d=${ShizukuShell.q(dir)}; while [ ! -d \"\$d\" ] && [ \"\$d\" != / ]; do echo \"\$d\"; d=\$(dirname \"\$d\"); done")
            .text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    } catch (_: Exception) { emptyList() }

    /**
     * Build 72c (Vita3K: a shell-written config.yml at 644 -> "Failed to initialise config"; Pegasus: shell-made 2770 folders it
     * couldn't open; Redream: a 644 redream.cfg it couldn't save): a file the shell wrote into another app's folder is made 666,
     * and the folders the shell made for it 2777, except the app's own Android/data|obb|media/<pkg> and <pkg>/files (Android or the
     * app own those). Never fails a write.
     */
    fun makeAppWritable(file: File?, madeDirs: List<String>) {
        try {
            val dirs = Build72cRules.dirsToOpen(madeDirs)
            val cmd = listOfNotNull(file?.let { "chmod 666 ${ShizukuShell.q(it.absolutePath)}" }) + dirs.map { "chmod 2777 ${ShizukuShell.q(it)}" }
            if (cmd.isNotEmpty()) ShizukuShell.run(cmd.joinToString("; ") + "; true")
        } catch (_: Exception) {}
    }

    /** `mkdir -p` [dir] through the shell, the folders it makes opened for the app (see [makeAppWritable]). */
    fun mkdirsForApp(dir: File) {
        val made = missingDirs(dir.absolutePath)
        ShizukuShell.run("mkdir -p ${ShizukuShell.q(dir.absolutePath)}")
        makeAppWritable(null, made)
    }

    /** A whole tree the shell copied or moved into an app's folder: folders 2777, files 666. */
    fun openTree(dir: File) {
        try {
            val q = ShizukuShell.q(dir.absolutePath)
            ShizukuShell.run("find $q -type d -exec chmod 2777 {} + ; find $q -type f -exec chmod 666 {} + ; true")
        } catch (_: Exception) {}
    }

    /**
     * A card write can fail once (EIO on close, Retroid Pocket Duo, 25 Nov) and work a moment later: one more try.
     * Test 74w (RP4 Pro, exFAT card, 3 Dec): RGF's own write of an existing card file kept failing with "close failed: EPERM",
     * while the same write through the shell worked. So the second try goes through the shell when it is connected.
     */
    fun writeBytes(dest: File, bytes: ByteArray) = try { write(dest, ByteArrayInputStream(bytes)) } catch (e: IOException) {
        Thread.sleep(2_000)
        if (!needsShizuku(dest) && ShizukuShell.isReady) writeByShell(dest, bytes) else write(dest, ByteArrayInputStream(bytes))
    }

    /** Writes [dest] through the shell (`cat >`), read back by size. */
    fun writeByShell(dest: File, bytes: ByteArray) {
        val parent = dest.parentFile?.absolutePath ?: "/"
        val r = ShizukuShell.run("mkdir -p ${ShizukuShell.q(parent)} && cat > ${ShizukuShell.q(dest.absolutePath)}", ByteArrayInputStream(bytes))
        if (!r.ok) throw IOException("Write failed for ${dest.absolutePath}: ${r.err}")
        val size = ShizukuShell.run("stat -c %s ${ShizukuShell.q(dest.absolutePath)}").text.trim().toLongOrNull()
        if (size != bytes.size.toLong()) throw IOException("Write of ${dest.absolutePath} didn't read back (${size ?: "?"} of ${bytes.size} bytes)")
    }

    fun copyFrom(src: File, dest: File) = write(dest, src.inputStream())

    /** A settings file only its own app may read: seen on the RG557's built-in RetroArch and Dolphin, set up by Anbernic (26 Nov). */
    class LockedSettings(val path: File) : IOException("this handheld's own copy keeps its settings private, so they were left as they are: set them by hand if you want")

    fun readBytes(path: File): ByteArray =
        if (needsShizuku(path)) {
            val r = ShizukuShell.run("cat ${ShizukuShell.q(path.absolutePath)}")
            if (!r.ok) throw if (r.err.contains("Permission denied")) LockedSettings(path) else IOException("Read failed for ${path.absolutePath}: ${r.err}")
            r.out
        } else path.readBytes()

    fun size(path: File): Long =
        if (needsShizuku(path)) {
            ShizukuShell.run("stat -c %s ${ShizukuShell.q(path.absolutePath)}").text.trim().toLongOrNull() ?: -1L
        } else if (path.exists()) path.length() else -1L

    /** Every file under [dir], as (path relative to dir, size in bytes). */
    fun listFilesRecursive(dir: File): List<Pair<String, Long>> =
        if (needsShizuku(dir)) {
            val r = ShizukuShell.run(
                "cd ${ShizukuShell.q(dir.absolutePath)} && find . -type f -exec stat -c '%s|%n' {} +"
            )
            if (!r.ok) emptyList()
            else r.text.lines().mapNotNull { line ->
                val i = line.indexOf('|')
                if (i <= 0) null
                else line.substring(i + 1).removePrefix("./") to (line.substring(0, i).toLongOrNull() ?: 0L)
            }
        } else {
            if (!dir.isDirectory) emptyList()
            else dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).path to it.length() }.toList()
        }
}
