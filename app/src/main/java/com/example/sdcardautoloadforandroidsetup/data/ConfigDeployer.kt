package com.example.sdcardautoloadforandroidsetup.data

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves and restores emulator settings.
 *
 * Capture: copies each app's settings files from this handheld onto the card, under
 *   /AutoSetup/configs/<device profile>/<app id>/<path relative to internal storage>
 * Apply: copies them back onto a new handheld, backing up anything it replaces.
 *
 * Text files have the SD card path swapped for {{SD}} (and the card's ID for {{SDID}},
 * internal storage for {{INTERNAL}}) when captured, and swapped back when applied.
 */
class ConfigDeployer {

    companion object {
        const val DEFAULT_PROFILE = "default"
        private val TEXT_EXTENSIONS = setOf(
            "cfg", "ini", "xml", "json", "yml", "yaml", "txt", "conf", "toml", "properties",
            "opt", "rmp", "slangp", "glslp", "lpl", "csv"
        )
        private const val MAX_TEXT_BYTES = 2 * 1024 * 1024
    }

    private fun configsRoot(sdRoot: File) = File(sdRoot, "AutoSetup/configs")

    /** Which saved profile to use for this handheld: its own, else "default". */
    fun profileFor(sdRoot: File, appId: String, deviceProfile: String): String? {
        val own = File(configsRoot(sdRoot), "$deviceProfile/$appId")
        if (own.isDirectory && own.walkTopDown().any { it.isFile }) return deviceProfile
        val def = File(configsRoot(sdRoot), "$DEFAULT_PROFILE/$appId")
        if (def.isDirectory && def.walkTopDown().any { it.isFile }) return DEFAULT_PROFILE
        return null
    }

    fun hasSavedSettings(sdRoot: File, appId: String, deviceProfile: String): Boolean =
        profileFor(sdRoot, appId, deviceProfile) != null

    // ---------- Capture (this handheld -> card) ----------

    fun capture(
        app: AppEntry,
        sdRoot: File,
        manifest: AppManifest,
        deviceProfile: String,
        access: StorageAccess,
        onLog: (String, Boolean) -> Unit
    ): Int {
        if (app.configs.isEmpty()) return 0
        val outDir = File(configsRoot(sdRoot), "$deviceProfile/${app.id}")
        val staged = mutableListOf<Pair<String, ByteArray>>()   // rel path from internal root -> bytes
        var skippedUnreachable = false

        for (configRel in app.configs) {
            val src = access.resolve(configRel)
            if (!access.canReach(src)) { skippedUnreachable = true; continue }
            if (!access.exists(src)) continue
            val baseRel = configRel.trim('/')
            if (access.isDirectory(src)) {
                for ((rel, size) in access.listFilesRecursive(src)) {
                    if (size > manifest.maxCaptureFileBytes) continue
                    if (isExcluded(rel, manifest.captureExclude)) continue
                    try {
                        staged += "$baseRel/$rel" to access.readBytes(File(src, rel))
                    } catch (e: Exception) {
                        onLog("${app.name}: couldn't read $rel: ${e.localizedMessage}", true)
                    }
                }
            } else {
                try {
                    staged += baseRel to access.readBytes(src)
                } catch (e: Exception) {
                    onLog("${app.name}: couldn't read $baseRel: ${e.localizedMessage}", true)
                }
            }
        }

        if (skippedUnreachable) onLog("${app.name}: some settings need Shizuku and were skipped", true)
        if (staged.isEmpty()) {
            onLog("${app.name}: no settings found to save (open it once and set it up first)", false)
            return 0
        }

        // Replace the previous capture for this app so stale files don't linger.
        outDir.deleteRecursively()
        val tokens = tokensFor(sdRoot, access)
        for ((rel, bytes) in staged) {
            val dest = File(outDir, rel)
            dest.parentFile?.mkdirs()
            dest.writeBytes(if (isText(rel, bytes)) templatize(bytes, tokens) else bytes)
        }
        onLog("${app.name}: saved ${staged.size} settings file(s) for $deviceProfile", false)
        return staged.size
    }

    // ---------- Apply (card -> this handheld) ----------

    fun apply(
        app: AppEntry,
        sdRoot: File,
        deviceProfile: String,
        access: StorageAccess,
        backupStamp: String,
        onLog: (String, Boolean) -> Unit
    ): Int {
        val profile = profileFor(sdRoot, app.id, deviceProfile)
        if (profile == null) {
            onLog("${app.name}: no saved settings on the card yet", false)
            return 0
        }
        val srcDir = File(configsRoot(sdRoot), "$profile/${app.id}")
        val backupDir = File(sdRoot, "AutoSetup/backups/$backupStamp/${app.id}")
        val tokens = tokensFor(sdRoot, access)

        if (ShizukuShell.isReady) {
            // Stop the emulator so it doesn't overwrite the files on exit.
            ShizukuShell.run("am force-stop ${ShizukuShell.q(app.packageName)}")
        }

        var written = 0
        var skipped = 0
        for (file in srcDir.walkTopDown().filter { it.isFile }) {
            val rel = file.relativeTo(srcDir).path
            // 1.0.1 (security review M1): only back into this app's own settings paths, never elsewhere in internal storage.
            if (!SecurityRules.restoreAllowed(rel, app.configs)) {
                onLog("${app.name}: $rel isn't one of its settings paths, so it wasn't restored", true); continue
            }
            val dest = access.resolve(rel)
            if (!access.canReach(dest)) { skipped++; continue }
            try {
                if (access.exists(dest)) {
                    val backup = File(backupDir, rel)
                    backup.parentFile?.mkdirs()
                    backup.writeBytes(access.readBytes(dest))
                }
                val bytes = file.readBytes()
                access.writeBytes(dest, if (isText(rel, bytes)) detemplatize(bytes, tokens) else bytes)
                written++
            } catch (e: Exception) {
                onLog("${app.name}: couldn't write $rel: ${e.localizedMessage}", true)
            }
        }
        if (skipped > 0) onLog("${app.name}: $skipped file(s) need Shizuku and were skipped", true)
        onLog("${app.name}: applied $written settings file(s) from '$profile'", false)
        return written
    }

    // ---------- helpers ----------

    private fun isExcluded(rel: String, exclude: Set<String>): Boolean =
        rel.split('/').dropLast(1).any { it.lowercase() in exclude }

    private fun isText(path: String, bytes: ByteArray): Boolean {
        if (bytes.size > MAX_TEXT_BYTES) return false
        val ext = path.substringAfterLast('.', "").lowercase()
        if (ext in TEXT_EXTENSIONS) return true
        if (ext.isNotEmpty()) return false
        return bytes.take(8192).none { it == 0.toByte() }
    }

    private data class Tokens(val sdPath: String, val sdId: String, val internal: String)

    private fun tokensFor(sdRoot: File, access: StorageAccess) =
        Tokens(sdRoot.absolutePath.trimEnd('/'), sdRoot.name, access.internalRoot.absolutePath.trimEnd('/'))

    private fun templatize(bytes: ByteArray, t: Tokens): ByteArray {
        var s = String(bytes, Charsets.UTF_8)
        s = s.replace(t.sdPath, "{{SD}}")
        if (t.sdId.length >= 8 && t.sdId != "0") s = s.replace(t.sdId, "{{SDID}}")
        s = s.replace(t.internal, "{{INTERNAL}}")
        return s.toByteArray(Charsets.UTF_8)
    }

    private fun detemplatize(bytes: ByteArray, t: Tokens): ByteArray {
        val s = String(bytes, Charsets.UTF_8)
            .replace("{{SD}}", t.sdPath)
            .replace("{{SDID}}", t.sdId)
            .replace("{{INTERNAL}}", t.internal)
        return s.toByteArray(Charsets.UTF_8)
    }

    fun newBackupStamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
}
