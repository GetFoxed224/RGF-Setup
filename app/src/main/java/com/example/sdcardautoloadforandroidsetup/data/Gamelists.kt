package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Build 72c route #2 (F1, AUTOMATION_QUEUE.md "iiSU artwork link", proven on the Classic): iiSU's ES-DE link (and NeoStation's
 * "Import from ES-DE") only show the pictures when the artwork folder also holds ES-DE gamelists:
 * <artwork root>/gamelists/<system>/gamelist.xml with one <game><path>./<ROM file></path><name><ROM stem></name></game> per
 * game that got a picture (the form proven by hand: maps/com.iisulauncher/media-0.1.6.1-classic/settings/rgf-artwork-gamelists).
 * An existing gamelist.xml is MERGED: every existing entry, the alternativeEmulator block and everything else stays byte for
 * byte; only games not listed yet are added before </gameList>. A file that doesn't end its gameList is left alone.
 */
object Gamelists {
    fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun unesc(s: String): String = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

    /** "a/Game (USA).chd" -> "a/Game (USA)" (a folder game such as "Game.m3u" too). */
    fun relStem(rel: String): String {
        val last = rel.substringAfterLast('/')
        val dot = last.lastIndexOf('.')
        return if (dot <= 0) rel else rel.dropLast(last.length - dot)
    }

    /**
     * The games' paths (relative to the system's games folder, with their extension) that have a picture: [romRels] as found,
     * [pictureStems] the picture files' paths without extension (relative to downloaded_media/<system>/<type>), any case.
     */
    fun withPictures(romRels: List<String>, pictureStems: Set<String>): List<String> {
        val pics = pictureStems.map { it.lowercase() }.toHashSet()
        return romRels.filter { relStem(it).lowercase() in pics }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }

    /** One ES-DE gamelist entry, tab-indented as ES-DE writes them. */
    fun entry(rel: String): String =
        "\t<game>\n\t\t<path>./${esc(rel)}</path>\n\t\t<name>${esc(relStem(rel).substringAfterLast('/'))}</name>\n\t</game>\n"

    /** The paths an existing gamelist already lists ("./x.chd" -> "x.chd", lower case). */
    fun listed(xml: String): Set<String> = Regex("<path>\\s*([^<]*?)\\s*</path>").findAll(xml)
        .map { unesc(it.groupValues[1]).removePrefix("./").lowercase() }.toSet()

    /** The new text for a gamelist ([existing] null = no file yet), or null when nothing changes or the file is left alone. */
    fun merge(existing: String?, games: List<String>): String? {
        if (existing == null) {
            if (games.isEmpty()) return null
            return "<?xml version=\"1.0\"?>\n<gameList>\n" + games.joinToString("") { entry(it) } + "</gameList>\n"
        }
        val end = existing.lastIndexOf("</gameList>")
        if (end < 0) return null
        val have = listed(existing)
        val add = games.filter { it.lowercase() !in have }
        if (add.isEmpty()) return null
        val nl = if (existing.contains("\r\n")) "\r\n" else "\n"
        val before = existing.substring(0, end)
        val pad = if (before.endsWith("\n")) "" else nl
        return before + pad + add.joinToString("") { entry(it).replace("\n", nl) } + existing.substring(end)
    }

    /** Game files and folder-games under [dir] (relative paths, depth 3), as ES-DE lists them. */
    fun romFiles(dir: File): List<String> {
        val out = ArrayList<String>()
        fun walk(d: File, prefix: String, depth: Int) {
            for (f in d.listFiles().orEmpty()) {
                if (f.name.startsWith(".")) continue
                if (f.isDirectory) {
                    if (f.name.substringAfterLast('.', "").lowercase() in setOf("m3u", "cue", "chd", "gdi", "ps3", "ccd")) out += prefix + f.name
                    else if (depth < 3) walk(f, prefix + f.name + "/", depth + 1)
                } else out += prefix + f.name
            }
        }
        walk(dir, "", 0)
        return out
    }

    /** Picture paths without extension under downloaded_media/<system>/<type> (covers, screenshots, ...). */
    fun pictureStems(media: File): Set<String> {
        val out = HashSet<String>()
        for (type in media.listFiles().orEmpty().filter { it.isDirectory }) {
            type.walkTopDown().maxDepth(4).filter { it.isFile && !it.name.startsWith(".") }.forEach {
                out += relStem(it.relativeTo(type).invariantSeparatorsPath)
            }
        }
        return out
    }
}
