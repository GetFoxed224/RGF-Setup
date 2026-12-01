package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Installs RetroArch cores without RetroArch's Core Downloader.
 *
 * Android won't let RetroArch load cores from shared storage (it's mounted noexec), so cores
 * must go in RetroArch's private folder (/data/user/0/com.retroarch.aarch64/cores). RetroArch
 * shares that folder through its own documents provider ("com.retroarch.aarch64.documents").
 * After the user allows our app access to it once (Android's folder picker), we can write
 * cores there. Cores come from the same server RetroArch's Core Downloader uses.
 */
class RetroArchCores(private val context: Context, private val downloader: AppDownloader) {

    companion object {
        const val AUTHORITY = "com.retroarch.aarch64.documents"
        const val CORES_URL = "https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/"
    }

    class Result(val installed: Int, val alreadyThere: Int, val failed: Int, val updated: Int = 0, val sizes: Map<String, Long> = emptyMap())

    /** True if [tree] is a folder in RetroArch's own storage that we still have access to. */
    fun hasAccess(tree: Uri?): Boolean =
        tree != null && tree.authority == AUTHORITY &&
            context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }

    /** Build 72b item 3: the buildbot's core listing (zip name -> date, size), or null when it can't be read (nothing is updated then). */
    fun listing(): Map<String, CoreRules.Listed>? =
        try { CoreRules.parseListing(downloader.fetchText(CORES_URL)).takeIf { it.isNotEmpty() } } catch (_: Exception) { null }

    /**
     * Installs [cores] that are missing. Build 72b item 3: with [listed] (the buildbot listing), an installed core is
     * downloaded again when the server's file is newer than the installed .so, or a different size from the one RGF Setup
     * installed last time ([sizes]: core -> KB). The result's sizes are what to remember for next time.
     */
    fun install(
        tree: Uri,
        cores: List<String>,
        workDir: File,
        log: (String, Boolean) -> Unit,
        status: (String) -> Unit,
        listed: Map<String, CoreRules.Listed>? = null,
        sizes: Map<String, Long> = emptyMap()
    ): Result {
        val resolver = context.contentResolver
        val rootDoc = DocumentsContract.getTreeDocumentId(tree)
        val coresDoc = findOrCreateDir(tree, rootDoc, "cores")
            ?: throw IllegalStateException("couldn't open RetroArch's cores folder")
        val children = listChildrenDated(tree, coresDoc)
        val old = if (listed == null) emptySet() else cores.filter { c ->
            val have = children[CoreRules.soName(c)] ?: return@filter false
            CoreRules.needsUpdate(have.second, listed[CoreRules.zipName(c)], sizes[c])
        }.toSet()
        val present = children.keys - old.map { CoreRules.soName(it) }.toSet()
        val newSizes = sizes.toMutableMap()

        var installed = 0; var there = 0; var failed = 0; var updated = 0
        workDir.mkdirs()
        val pool = java.util.concurrent.Executors.newFixedThreadPool(6) { r -> Thread(r, "ra-cores").apply { isDaemon = true } }
        val fetched = cores.map { CoreRules.soName(it) }.filter { it !in present }.associateWith { so ->
            val zip = File(workDir, "$so.zip")
            pool.submit(java.util.concurrent.Callable { downloader.downloadWithRetry("$CORES_URL$so.zip", zip); zip })
        }
        pool.shutdown()
        for ((i, core) in cores.withIndex()) {
            val soName = CoreRules.soName(core)
            if (soName in present) { there++; continue }
            val zip = File(workDir, "$soName.zip")
            try {
                status("RetroArch core $core (${i + 1}/${cores.size})")
                try { fetched.getValue(soName).get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause as? Exception ?: e }
                // An old core is written over in place (same document); a new one is a new file.
                val doc = children[soName]?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it.first) }
                    ?: DocumentsContract.createDocument(
                        resolver, DocumentsContract.buildDocumentUriUsingTree(tree, coresDoc),
                        "application/octet-stream", soName
                    ) ?: throw IllegalStateException("RetroArch didn't allow a new file")
                ZipInputStream(zip.inputStream().buffered()).use { zin ->
                    var e = zin.nextEntry
                    while (e != null && !e.name.endsWith(".so")) e = zin.nextEntry
                    if (e == null) throw IllegalStateException("no core inside the download")
                    (resolver.openOutputStream(doc, "wt") ?: throw IllegalStateException("couldn't write"))
                        .use { out -> zin.copyTo(out) }
                }
                listed?.get(CoreRules.zipName(core))?.let { newSizes[core] = it.kb }
                if (core in old) { updated++; log("RetroArch: updated core $core (newer on the server)", false) }
                else { installed++; log("RetroArch: installed core $core", false) }
            } catch (e: Exception) {
                failed++
                log("RetroArch: couldn't install core $core (${e.localizedMessage})", true)
            } finally {
                zip.delete()
            }
        }
        // Cores already up to date: their listed size is remembered too, so a later change of size counts as an update.
        if (listed != null) {
            for (c in cores) if (c !in newSizes && CoreRules.soName(c) in children) listed[CoreRules.zipName(c)]?.let { newSizes[c] = it.kb }
            log("RetroArch cores: $updated updated", false)
        } else log("RetroArch cores: the server's list couldn't be read, so installed cores weren't checked for updates", false)
        return Result(installed, there, failed, updated, newSizes)
    }

    /** name -> (document id, last modified ms) of each child of [parentDoc]. */
    private fun listChildrenDated(tree: Uri, parentDoc: String): Map<String, Pair<String, Long>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDoc)
        val out = mutableMapOf<String, Pair<String, Long>>()
        context.contentResolver.query(
            uri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED),
            null, null, null
        )?.use { c -> while (c.moveToNext()) out[c.getString(0)] = c.getString(1) to (if (c.isNull(2)) 0L else c.getLong(2)) }
        return out
    }

    /** (display name, document id) of each child of [parentDoc]. */
    private fun listChildren(tree: Uri, parentDoc: String): List<Pair<String, String>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDoc)
        val out = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(
            uri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID),
            null, null, null
        )?.use { c -> while (c.moveToNext()) out += c.getString(0) to c.getString(1) }
        return out
    }

    private fun findOrCreateDir(tree: Uri, parentDoc: String, name: String): String? {
        listChildren(tree, parentDoc).firstOrNull { it.first == name }?.let { return it.second }
        val created = DocumentsContract.createDocument(
            context.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, parentDoc),
            DocumentsContract.Document.MIME_TYPE_DIR, name
        ) ?: return null
        return DocumentsContract.getDocumentId(created)
    }
}
