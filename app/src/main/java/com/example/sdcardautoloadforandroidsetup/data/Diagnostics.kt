package com.example.sdcardautoloadforandroidsetup.data

import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 1.0.1 (REMOTE_TRIAGE_TOOLKIT section 5, item 1): the pure parts of "Export diagnostics": the zip's name, its summary.txt and
 * the zip itself. Every entry goes through [Redact.text]. Replayed in Release101DiagTest.
 */
object Diagnostics {
    fun zipName(now: Date = Date()): String = "RGF-diagnostics-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(now) + ".zip"

    /** Overlay apps seen taking the front from an emulator (Build72cRules.focusedPkg: the Odin's game assistant). */
    val OVERLAYS_KNOWN = mapOf("com.odin.gameassistant" to "AYN game assistant")

    /** Other makers' game bars and screen tools, by package name only: a hint for whoever reads the log, not a verdict. */
    private val OVERLAY_HINT = Regex("(?i)game.?assist|game.?space|game.?bar|game.?mode|game.?turbo|game.?tool|game.?center|pixel.?refresh|floating|side.?bar|screen.?record")

    /** Of [installed] package names, the known overlays and those whose name suggests one, sorted, one line each. */
    fun overlays(installed: Collection<String>): List<String> = installed.distinct().sorted().mapNotNull { p ->
        OVERLAYS_KNOWN[p]?.let { "$p ($it)" } ?: p.takeIf { OVERLAY_HINT.containsMatchIn(it) }?.let { "$it (name suggests an overlay)" }
    }

    data class Storage(val path: String, val freeBytes: Long, val totalBytes: Long)
    data class AppVersion(val name: String, val pkg: String, val version: String?)

    data class Summary(
        val rgfVersion: String, val maker: String, val model: String, val device: String, val product: String,
        val android: String, val sdk: Int, val buildDisplay: String, val fingerprint: String, val securityPatch: String,
        val gpu: String, val displays: List<String>, val storages: List<Storage>, val apps: List<AppVersion>,
        val overlays: List<String>, val accessibility: List<String>,
    )

    private fun gb(b: Long) = String.format(Locale.US, "%.1f GB", b / (1024.0 * 1024 * 1024))

    /** summary.txt, before redaction. */
    fun summaryText(s: Summary, now: Date = Date()): String = buildString {
        appendLine("RGF Setup diagnostics, " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(now))
        appendLine("RGF Setup version: ${s.rgfVersion}")
        appendLine("Maker and model: ${s.maker} ${s.model}")
        appendLine("Device: ${s.device} | product ${s.product}")
        appendLine("Android: ${s.android} (sdk ${s.sdk}) | security patch ${s.securityPatch.ifBlank { "?" }}")
        appendLine("Build: ${s.buildDisplay}")
        appendLine("Build fingerprint: ${s.fingerprint}")
        appendLine("GPU: ${s.gpu.ifBlank { "not read" }}")
        appendLine("Displays: ${s.displays.size}")
        s.displays.forEach { appendLine("  $it") }
        appendLine("Free space:")
        s.storages.forEach { appendLine("  ${it.path}: ${gb(it.freeBytes)} free of ${gb(it.totalBytes)}") }
        appendLine("Apps on RGF Setup's list (${s.apps.count { it.version != null }} of ${s.apps.size} installed):")
        s.apps.sortedBy { it.name.lowercase() }.forEach { appendLine("  ${it.name} (${it.pkg}): ${it.version?.ifBlank { "installed, no version name" } ?: "not installed"}") }
        appendLine("Overlay apps present: " + if (s.overlays.isEmpty()) "none found" else "")
        s.overlays.forEach { appendLine("  $it") }
        appendLine("Accessibility services switched on: " + if (s.accessibility.isEmpty()) "none" else "")
        s.accessibility.forEach { appendLine("  $it") }
    }

    /** Writes [entries] (name to text) as a zip to [out]; every text is redacted with [known] on the way in. Closes [out]. */
    fun zip(out: OutputStream, entries: List<Pair<String, String>>, known: Redact.Known = Redact.known) {
        ZipOutputStream(out).use { z ->
            val used = HashSet<String>()
            for ((name, text) in entries) {
                var n = name; var i = 2
                while (!used.add(n)) n = name.substringBeforeLast('.') + "-" + (i++) + "." + name.substringAfterLast('.')
                z.putNextEntry(ZipEntry(n))
                z.write(Redact.text(text, known).toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
        }
    }
}
