package com.example.sdcardautoloadforandroidsetup.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 31 Dec 2026 (owner: bring "ROMs/Roms" up to just "ROMs"): when the games are one folder too deep, everything in the inner folder is moved
 * up. Only renames on the same card: nothing is copied, replaced or deleted (an emptied folder is removed). All or nothing: when two files
 * would clash it isn't offered, and when one move fails the others are put back. Every move is written to AutoSetup/games-lift.json first, so
 * it can be undone, and finished off after a power cut. Paths in it are relative to the card.
 */
object GamesLift {
    data class Move(val from: String, val to: String)
    data class Plan(val from: String, val to: String, val moves: List<Move>, val emptied: List<String>)

    /** Notes that front ends put in every folder: one of the same name is already there, so this one may stay behind. */
    private val NOTES = setOf(".nomedia", "systeminfo.txt", "noload.txt", "thumbs.db", "desktop.ini", ".ds_store")

    private fun file(card: File) = File(card, "AutoSetup/games-lift.json")
    private fun rel(card: File, f: File) = f.path.replace('\\', '/').removePrefix(card.path.replace('\\', '/')).trim('/')

    /** What would move, or null: the games aren't one folder too deep, or a file is in both places. */
    fun plan(card: File): Plan? {
        val nested = RomFolders.romsRoot(card.path) ?: return null
        val top = nested.parentFile ?: return null
        if (rel(card, nested).split('/').size != 2 || !RomFolders.isRomsName(top.name) || !RomFolders.isRomsName(nested.name)) return null
        val moves = mutableListOf<Move>(); val emptied = mutableListOf<String>()
        fun merge(from: File, to: File): Boolean {
            for (c in from.listFiles()?.sortedBy { it.name.lowercase() } ?: return false) {
                val t = File(to, c.name)
                when {
                    from == nested && RomFolders.isRomsName(c.name) -> return false
                    !t.exists() -> moves += Move(rel(card, c), rel(card, t))
                    c.isDirectory && t.isDirectory -> { if (!merge(c, t)) return false; emptied += rel(card, c) }
                    c.isFile && t.isFile && c.name.lowercase() in NOTES -> Unit
                    else -> return false
                }
            }
            return true
        }
        if (!merge(nested, top) || moves.isEmpty()) return null
        return Plan(rel(card, nested), rel(card, top), moves, emptied + rel(card, nested))
    }

    private fun write(card: File, p: Plan, state: String) {
        val f = file(card); f.parentFile?.mkdirs()
        val o = JSONObject().put("state", state).put("from", p.from).put("to", p.to)
            .put("moves", JSONArray(p.moves.map { JSONArray(listOf(it.from, it.to)) })).put("emptied", JSONArray(p.emptied))
        val tmp = File(f.parentFile, "games-lift.part")
        java.io.FileOutputStream(tmp).use { it.write(o.toString(1).toByteArray()); it.fd.sync() }
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) throw java.io.IOException("couldn't write the undo list") }
    }

    private fun read(card: File): Pair<String, Plan>? = try {
        val o = JSONObject(file(card).readText()); val m = o.getJSONArray("moves"); val e = o.getJSONArray("emptied")
        o.getString("state") to Plan(o.getString("from"), o.getString("to"), (0 until m.length()).map { m.getJSONArray(it).let { x -> Move(x.getString(0), x.getString(1)) } }, (0 until e.length()).map { e.getString(it) })
    } catch (_: Exception) { null }

    /** A list that is there but can't be read is never overwritten: it is the only way back. */
    private fun unreadable(card: File) = file(card).isFile && read(card) == null

    private fun back(card: File, p: Plan, rename: (File, File) -> Boolean): Int {
        p.emptied.asReversed().forEach { File(card, it).mkdirs() }
        var left = 0
        for (m in p.moves.asReversed()) {
            val from = File(card, m.from); val to = File(card, m.to)
            if (to.exists() && !from.exists() && !rename(to, from)) left++
        }
        return left
    }

    /** Does [p]. Null = done; else why not (everything is where it was, or the words say what isn't). */
    fun apply(card: File, p: Plan, rename: (File, File) -> Boolean = { a, b -> a.renameTo(b) }): String? {
        if (unreadable(card)) return "the undo list on the card can't be read"
        try { write(card, p, "moving") } catch (e: Exception) { return "couldn't save the undo list (${e.message})" }
        for (m in p.moves) {
            val from = File(card, m.from); val to = File(card, m.to)
            if (!to.exists() && from.exists() && rename(from, to)) continue
            val left = back(card, p, rename)
            if (left == 0) file(card).delete()
            return "${m.from} couldn't be moved" + if (left == 0) ", so everything was put back" else "; $left couldn't be put back yet (tried again next time)"
        }
        p.emptied.forEach { File(card, it).let { d -> if (d.list()?.isEmpty() == true) d.delete() } }
        return try { write(card, p, "done"); null } catch (_: Exception) { null } // "moving" with everything moved is read as done
    }

    /** After a power cut in the middle: puts everything back. True = there was something to put back. */
    fun recover(card: File, rename: (File, File) -> Boolean = { a, b -> a.renameTo(b) }): Boolean {
        val (state, p) = read(card) ?: return false
        if (state != "moving") return false
        if (p.moves.all { File(card, it.to).exists() && !File(card, it.from).exists() }) { try { write(card, p, "done") } catch (_: Exception) {}; return false }
        if (back(card, p, rename) == 0) file(card).delete()
        return true
    }

    fun canUndo(card: File): Boolean = read(card)?.let { (s, p) -> s == "done" && File(card, p.to).isDirectory } == true

    /** Puts the games back where they were. Null = done. */
    fun undo(card: File, rename: (File, File) -> Boolean = { a, b -> a.renameTo(b) }): String? {
        val (state, p) = read(card) ?: return "there is no undo list"
        if (state != "done") return "nothing to put back"
        val left = back(card, p, rename)
        if (left == 0) try { write(card, p, "undone") } catch (_: Exception) {}
        return if (left == 0) null else "$left couldn't be put back"
    }

    /** The full paths games moved (from, to) on this card, whichever handheld moved them; null = never. */
    fun moved(card: File): Pair<String, String>? = read(card)?.let { (s, p) ->
        val a = File(card, p.from).path.replace('\\', '/'); val b = File(card, p.to).path.replace('\\', '/')
        when (s) { "done" -> a to b; "undone" -> b to a; else -> null }
    }

    /** Where [path] is after the move [m]; null = it isn't one of the moved folders, or it is still where it was. */
    fun nowAt(path: String, m: Pair<String, String>, exists: (String) -> Boolean = { File(it).exists() }): String? {
        val p = path.trimEnd('/')
        if (!p.equals(m.first, true) && !p.startsWith(m.first + "/", true)) return null
        val to = m.second + p.substring(m.first.length)
        return if (!exists(p) && exists(to)) to else null
    }

    /** A settings file's [text] with the moved paths changed; content:// addresses stay (Android's own permission belongs to them). */
    fun repoint(text: String, m: Pair<String, String>, exists: (String) -> Boolean = { File(it).exists() }): String =
        Regex(Regex.escape(m.first) + "(?=[/\"'<>;\\r\\n]|$)[^\"'<>;\\r\\n]*", RegexOption.IGNORE_CASE).replace(text) { r ->
            val whole = r.value; val slash = if (whole.endsWith("/")) "/" else ""
            nowAt(whole, m, exists)?.let { it + slash } ?: whole
        }
}
