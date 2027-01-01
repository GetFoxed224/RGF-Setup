package com.example.sdcardautoloadforandroidsetup.data

import com.example.sdcardautoloadforandroidsetup.model.BiosStatus
import java.io.File
import java.security.MessageDigest

/**
 * Finds BIOS files on the card by content (MD5) or name, reports what's missing,
 * and copies each emulator only the BIOS files it needs, under the name it expects.
 */
class BiosDeployer {

    /** A BIOS file on the card and the name it should be saved as. */
    data class Match(val file: File, val targetName: String)

    data class ScanResult(
        val matches: Map<String, List<Match>>,   // BIOS set id -> matched files
        val report: List<BiosStatus>
    )

    companion object {
        /** The card's own BIOS folder ("bios", "BIOS"...) if it holds any files, else null. RetroArch reads it in place. */
        fun cardBiosDir(sdRoot: File): File? = BiosFolders.dirOn(sdRoot) // build 71 (M1): bios, Roms/bios, Roms/roms/bios…
    }

    private val maxBiosBytes = 64L * 1024 * 1024

    /** The folders the last [scan] looked through (for the log and the "Check BIOS files" row). */
    @Volatile var lastSearched: List<String> = emptyList()

    fun scan(sdCardRoot: File, manifest: AppManifest): ScanResult {
        // Build 71 (RUN70 M1): every storage and nested place (bios, Roms/bios, Roms/roms/bios, Download…), not only <card>/BIOS.
        val candidates = BiosFolders.candidates(sdCardRoot, maxBiosBytes)
        lastSearched = BiosFolders.all(sdCardRoot).map { it.absolutePath } + BiosFolders.downloads(sdCardRoot).map { it.absolutePath }

        val md5Cache = HashMap<String, String>()
        fun md5(f: File): String = md5Cache.getOrPut(f.absolutePath) { md5Of(f) }

        val matches = mutableMapOf<String, List<Match>>()
        val report = mutableListOf<BiosStatus>()

        for (set in manifest.bios.values) {
            val found = mutableListOf<Match>()
            val missing = mutableListOf<String>()
            for (rule in set.files) {
                val hit = findMatch(rule, candidates, ::md5)
                if (hit != null) found += Match(hit, rule.name ?: hit.name) else missing += rule.label
            }
            matches[set.id] = found
            val satisfied = if (set.anyOf) found.isNotEmpty() else missing.isEmpty()
            report += BiosStatus(
                setId = set.id,
                name = set.name,
                required = set.required,
                satisfied = satisfied,
                found = found.map { if (it.file.name == it.targetName) it.targetName else "${it.file.name} → ${it.targetName}" },
                missing = if (set.anyOf && satisfied) emptyList() else missing.distinct()
            )
        }
        return ScanResult(matches, report.sortedWith(compareBy({ !it.required }, { it.name })))
    }

    private fun findMatch(rule: BiosFileRule, files: List<File>, md5: (File) -> String): File? {
        // 1. Exact content match (most reliable, survives renamed files).
        if (rule.md5 != null) {
            val sizeHint = rule.size
            files.firstOrNull { (sizeHint == null || it.length() == sizeHint) && md5(it) == rule.md5 }?.let { return it }
        }
        // 2. Name match.
        if (rule.name != null) {
            files.firstOrNull { it.name.equals(rule.name, ignoreCase = true) }?.let { return it }
        }
        // 3. Pattern + size (e.g. "any 4 MB .bin" for PS2).
        if (rule.regex != null) {
            files.firstOrNull { rule.regex.matches(it.name) && (rule.size == null || it.length() == rule.size) }
                ?.let { return it }
        }
        return null
    }

    /**
     * Copies BIOS files to one app's BIOS folder(s). Returns how many files were written.
     * RetroArch uses the card's BIOS folder in place: nothing is copied to the handheld. Only a BIOS file
     * the cores couldn't find there (wrong name or subfolder) is also copied, within the card, to the place they
     * look; nothing on the card is replaced or moved.
     */
    fun deployForApp(
        app: AppEntry,
        scan: ScanResult,
        access: StorageAccess,
        onLog: (String, Boolean) -> Unit,
        sdRoot: File
    ): Int {
        if (app.biosSets.isEmpty() || app.biosDirs.isEmpty()) return 0
        var written = 0
        val onCard = if (app.packageName == RetroArchSetup.PACKAGE) cardBiosDir(sdRoot) else null
        if (onCard != null) {
            for (setId in app.biosSets) for (m in scan.matches[setId].orEmpty()) {
                val dest = File(app.biosSubdirs[setId]?.let { File(onCard, it) } ?: onCard, m.targetName)
                try {
                    if (dest.exists()) continue
                    dest.parentFile?.mkdirs()
                    m.file.copyTo(dest, overwrite = false)
                    written++
                    onLog("RetroArch: ${m.file.name} also put at ${dest.relativeTo(sdRoot).path}, where its cores look", false)
                } catch (e: Exception) {
                    onLog("RetroArch: couldn't put ${m.targetName} in the card's BIOS folder (${e.localizedMessage})", true)
                }
            }
            onLog("RetroArch: using the card's BIOS folder ${onCard.absolutePath} (nothing copied to the handheld)", false)
            return written
        }
        val locked = mutableSetOf<String>()
        for (dirRel in app.biosDirs) {
            val baseDir = access.resolve(dirRel)
            if (!access.canReach(baseDir)) {
                onLog("${app.name}: skipped $dirRel (needs Shizuku)", true)
                continue
            }
            for (setId in app.biosSets) {
                val files = scan.matches[setId].orEmpty()
                val sub = app.biosSubdirs[setId]
                val dir = if (sub != null) File(baseDir, sub) else baseDir
                for (m in files) {
                    val dest = File(dir, m.targetName)
                    if (locked.contains(dir.path)) continue
                    try {
                        if (access.size(dest) == m.file.length()) continue
                        access.copyFrom(m.file, dest)
                        written++
                    } catch (e: Exception) {
                        val msg = e.localizedMessage.orEmpty()
                        // An app that already made this folder itself may keep it writable only by
                        // itself (Flycast on the Konkr, Android 12). Leave it as it is: say so once.
                        if (msg.contains("can't create") || msg.contains("EPIPE") || msg.contains("Permission denied")) {
                            locked += dir.path
                            onLog("${app.name}: its BIOS folder can only be written by ${app.name} itself on this handheld, so its BIOS files were left for you to add in ${app.name} (it may run without them)", true)
                        } else onLog("${app.name}: couldn't copy ${m.targetName}: $msg", true)
                    }
                }
            }
        }
        if (written > 0) onLog("${app.name}: copied $written BIOS file(s)", false)
        return written
    }

    /** Copies keys/firmware files (e.g. Switch prod.keys) from /AutoSetup/keys/. */
    fun deployKeysForApp(
        app: AppEntry,
        sdCardRoot: File,
        access: StorageAccess,
        onLog: (String, Boolean) -> Unit
    ): Int {
        var written = 0
        for (k in app.keys) {
            // 1.0.1 (security review H2): no "..", absolute or drive paths in either name.
            if (!SecurityRules.safeRel(k.from) || !SecurityRules.safeRel(k.to)) { onLog("${app.name}: key path ${k.to} isn't allowed, skipped", true); continue }
            val src = File(sdCardRoot, "AutoSetup/keys/${k.from}")
            if (!src.isFile) {
                onLog("${app.name}: AutoSetup/keys/${k.from} not on the card", true)
                continue
            }
            val dest = access.resolve(k.to)
            if (!access.canReach(dest)) {
                onLog("${app.name}: skipped keys (needs Shizuku)", true)
                continue
            }
            try {
                access.copyFrom(src, dest)
                written++
            } catch (e: Exception) {
                onLog("${app.name}: couldn't copy ${src.name}: ${e.localizedMessage}", true)
            }
        }
        if (written > 0) onLog("${app.name}: copied $written key file(s)", false)
        return written
    }

    /** Copies other files an app needs (e.g. the Obtainium import file) from the card. */
    fun deployFilesForApp(
        app: AppEntry,
        sdCardRoot: File,
        access: StorageAccess,
        onLog: (String, Boolean) -> Unit
    ): Int {
        var written = 0
        for (f in app.files) {
            // 1.0.1 (security review H2): no "..", absolute or drive paths in either name.
            if (!SecurityRules.safeRel(f.from) || !SecurityRules.safeRel(f.to)) { onLog("${app.name}: file path ${f.to} isn't allowed, skipped", true); continue }
            val src = File(sdCardRoot, f.from)
            if (!src.isFile) {
                onLog("${app.name}: ${f.from} not on the card", true)
                continue
            }
            val dest = access.resolve(f.to)
            if (!access.canReach(dest)) {
                onLog("${app.name}: skipped ${f.to} (needs Shizuku)", true)
                continue
            }
            try {
                access.copyFrom(src, dest)
                written++
                onLog("${app.name}: placed ${f.to}", false)
            } catch (e: Exception) {
                onLog("${app.name}: couldn't copy ${src.name}: ${e.localizedMessage}", true)
            }
        }
        return written
    }

    private fun md5Of(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
