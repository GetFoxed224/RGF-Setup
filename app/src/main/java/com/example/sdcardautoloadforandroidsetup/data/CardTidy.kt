package com.example.sdcardautoloadforandroidsetup.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Optional "tidy the card". Only files lying directly in Roms/ ever move:
 *  - single-file games (types that belong to one system) go into their system's folder, with their
 *    saves (same name, .sav/.srm/.state...) beside them;
 *  - BIOS files proved by checksum (or by the manifest's name pattern and exact size) go into BIOS/.
 * Files already in BIOS/ stay put: MelonDS, WatermelonDS and ARMSX read that folder itself.
 * Nothing is ever replaced. Moves are written to AutoSetup/tidy-log.json (paths relative to the card)
 * before they happen, so [undo] can put each file back.
 */
object CardTidy {

    data class Move(val from: File, val to: File)
    data class Plan(val roms: List<Move>, val bios: List<Move>)

    /**
     * File extension -> system key (RomFolders' names). Only types used by one system and complete in one
     * file: not .gdi/.cue (tracks), .wbfs (can be split), .md (README.md) or .pbp (PS1 or PSP).
     */
    private val EXT = mapOf(
        "gba" to "gba", "gbc" to "gbc", "gb" to "gb", "nes" to "nes", "sfc" to "snes", "smc" to "snes",
        "n64" to "n64", "z64" to "n64", "v64" to "n64", "nds" to "nds", "3ds" to "n3ds", "cci" to "n3ds", "cia" to "n3ds",
        "gen" to "genesis", "smd" to "genesis", "sms" to "mastersystem", "gg" to "gamegear",
        "32x" to "sega32x", "pce" to "pcengine", "ngp" to "ngp", "ngc" to "ngpc", "ws" to "wonderswan", "wsc" to "wonderswancolor",
        "vb" to "virtualboy", "lnx" to "lynx", "a26" to "atari2600", "a78" to "atari7800",
        "wua" to "wiiu", "wux" to "wiiu", "nsp" to "switch", "xci" to "switch", "cdi" to "dreamcast", "min" to "pokemini"
    )

    /** Files that belong to the game of the same name. */
    private val SIDECAR = Regex("(?i)(sav|srm|rtc|dsv|state\\w*|st\\d|auto)")

    private fun biosDir(card: File): File =
        BiosFolders.child(card, "bios") ?: File(card, "BIOS") // build 71: through the BIOS door

    private fun logFile(card: File) = File(card, "AutoSetup/tidy-log.json")

    private fun md5(f: File): String {
        val d = java.security.MessageDigest.getInstance("MD5")
        f.inputStream().use { s ->
            val b = ByteArray(64 * 1024)
            while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isBios(f: File, manifest: AppManifest): Boolean {
        if (f.length() > 16L * 1024 * 1024) return false
        val rules = manifest.bios.values.flatMap { it.files }
        if (rules.any { r -> r.regex?.matches(f.name) == true && r.size != null && r.size == f.length() }) return true
        val named = rules.filter { it.name.equals(f.name, true) && it.md5 != null }
        return named.isNotEmpty() && md5(f).let { h -> named.any { it.md5 == h } }
    }

    fun plan(card: File, manifest: AppManifest): Plan {
        val romsRoot = RomFolders.romsRoot(card.absolutePath) ?: return Plan(emptyList(), emptyList())
        val loose = romsRoot.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }.orEmpty()
        // A playlist or disc sheet lying in Roms names files that must stay beside it.
        val listed = loose.filter { it.extension.lowercase() in setOf("m3u", "cue", "gdi") && it.length() < 256 * 1024 }
            .joinToString("\n") { try { it.readText() } catch (_: Exception) { "" } }.lowercase()
        val free = loose.filter { it.name.lowercase() !in listed }
        val claimed = mutableSetOf<String>()
        fun claim(f: File, dir: File): Move? =
            Move(f, File(dir, f.name)).takeIf { !it.to.exists() && claimed.add(it.to.absolutePath.lowercase()) }

        val bdir = biosDir(card)
        val bios = free.filter { isBios(it, manifest) }.mapNotNull { claim(it, bdir) }
        val biosFrom = bios.map { it.from }.toSet()
        val roms = mutableListOf<Move>()
        for (f in free.filter { it !in biosFrom }) {
            val sys = EXT[f.extension.lowercase()] ?: continue
            val dir = RomFolders.findNamed(card.absolutePath, sys) ?: File(romsRoot, sys)
            // The game and its saves move together or not at all.
            val side = free.filter {
                it != f && it.name.startsWith(f.nameWithoutExtension + ".") && SIDECAR.matches(it.extension)
            }
            if ((side + f).any { File(dir, it.name).exists() }) continue
            val game = claim(f, dir) ?: continue
            roms.add(game)
            side.forEach { s -> claim(s, dir)?.let { roms.add(it) } }
        }
        return Plan(roms, bios)
    }

    /** The log's moves; null if the log exists but can't be read. */
    private fun readLog(card: File): JSONArray? {
        val f = logFile(card)
        if (!f.isFile) return JSONArray()
        return try { JSONArray(f.readText()) } catch (_: Exception) { null }
    }

    private fun writeLog(card: File, arr: JSONArray) {
        val f = logFile(card)
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "tidy-log.part")
        java.io.FileOutputStream(tmp).use { it.write(arr.toString(1).toByteArray()); it.fd.sync() }
        if (!tmp.renameTo(f)) throw java.io.IOException("couldn't write the undo list")
    }

    /** Moves the files, logging them first. Returns how many moved. */
    fun apply(card: File, moves: List<Move>, log: (String, Boolean) -> Unit): Int {
        if (moves.isEmpty()) return 0
        val arr = readLog(card)
        if (arr == null) { log("Tidy: the undo list on the card can't be read, so nothing was moved", true); return 0 }
        try {
            for (m in moves) arr.put(JSONObject().put("from", m.from.relativeTo(card).path).put("to", m.to.relativeTo(card).path))
            writeLog(card, arr)
        } catch (e: Exception) {
            log("Tidy: couldn't save the undo list (${e.localizedMessage}), so nothing was moved", true); return 0
        }
        var n = 0
        for (m in moves) {
            m.to.parentFile?.mkdirs()
            if (!m.to.exists() && m.from.renameTo(m.to)) n++ else log("Tidy: left ${m.from.name} where it was", true)
        }
        log("Tidy: moved $n of ${moves.size} file(s). Undo is on the Tidy page", false)
        return n
    }

    fun canUndo(card: File): Boolean = logFile(card).isFile

    /** Puts every logged file back where it was (newest first). Files that can't go back stay on the list. */
    fun undo(card: File, log: (String, Boolean) -> Unit): Int {
        val arr = readLog(card)
        if (arr == null) { log("Tidy: the undo list on the card can't be read", true); return 0 }
        var n = 0
        val left = mutableListOf<JSONObject>()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.getJSONObject(i)
            val from = File(card, o.getString("from"))
            val to = File(card, o.getString("to"))
            if (!to.isFile) continue // never moved, or the user has moved it since
            if (!from.exists() && to.renameTo(from)) n++ else left.add(0, o)
        }
        try {
            if (left.isEmpty()) logFile(card).delete() else writeLog(card, JSONArray(left as Collection<*>))
        } catch (e: Exception) { log("Tidy: couldn't update the undo list (${e.localizedMessage})", true) }
        log("Tidy: put $n file(s) back" + (if (left.isEmpty()) "" else ", ${left.size} couldn't go back"), left.isNotEmpty())
        return n
    }
}
