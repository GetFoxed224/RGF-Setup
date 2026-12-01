package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Build 72c C12 (owner, 28 Nov; PROBLEM_LOG.md "C12"): ONE folder map for the run, built right after "Your folders": for
 * every ticked app's systems ([RomFolders.PACKAGE_SYSTEMS]) the games folder on the storage chosen for that system
 * ([RomFolders.chosenRoots], else the card), found case-insensitively under any of its names ([RomFolders.ALIASES]:
 * 3ds = n3ds, ps1 = psx, gamecube = gc, Dreamcast = dreamcast...). A missing one is made empty under its main name
 * ("ps3"), never beside a folder that already exists under another case or alias. [RomFolders.find] reads this map first,
 * so every picker step and file write uses the exact name on disk. Extends RomFolders (its aliases, matching and
 * [RomFolders.ensureFor] rule); nothing here renames, moves or deletes.
 */
object FolderMap {
    data class Entry(val system: String, val dir: File, val made: Boolean)

    /** This run's map (system -> folder). Empty = not built (RomFolders.find searches as before). */
    @Volatile var current: Map<String, Entry> = emptyMap()

    /** The systems the ticked apps ([packages]) use. */
    fun systemsFor(packages: Collection<String>): Set<String> = packages.flatMap { RomFolders.PACKAGE_SYSTEMS[it].orEmpty() }.toSortedSet()

    /**
     * Pure plan for one storage's Roms folder listing: the existing folder name for [system] in [names] (case and alias as on
     * disk; the fullest wins via [pick]), or null = it must be made as [system].
     */
    fun existingName(names: List<String>, system: String): String? = names.filter { RomFolders.matches(it, system) }.let { hits ->
        // PS1: "psx", then "ps1" (owner, 27 Nov), as RomFolders.pick; otherwise the first in listing order (the device's own).
        if (system == "psx") hits.firstOrNull { it.equals("psx", true) } ?: hits.firstOrNull { it.equals("ps1", true) } ?: hits.firstOrNull()
        else hits.firstOrNull()
    }

    /**
     * Builds the map for [systems] ([cardRoot] = the card, or internal storage on a card-less handheld). [create] false = a
     * preview for the "Your folders" page (nothing made; made = "would be made"). A storage with no Roms folder gets "Roms".
     */
    fun build(cardRoot: String, systems: Collection<String>, create: Boolean): Map<String, Entry> {
        if (cardRoot.isBlank()) return emptyMap()
        val out = linkedMapOf<String, Entry>()
        for (s in systems.sorted()) {
            val root = RomFolders.chosenRoots[s]?.takeIf { it.isNotBlank() } ?: cardRoot
            RomFolders.findIn(root, s)?.let { out[s] = Entry(s, it, false); continue }
            val roms = RomFolders.romsRoot(root) ?: File(root, "Roms").also { if (create) it.mkdirs() }
            val name = existingName(roms.list()?.toList().orEmpty().filter { !RomFolders.hidden(it) && File(roms, it).isDirectory }, s)
            if (name != null) { out[s] = Entry(s, File(roms, name), false); continue }
            val dir = File(roms, s)
            if (create && !dir.mkdirs() && !dir.isDirectory) continue // couldn't be made: left to the app's own step
            out[s] = Entry(s, dir, true)
        }
        return out
    }

    /** "storage:path" as the log writes picked folders ("9C33-6BBD:Roms/ps3", "primary:Roms/n3ds"). */
    fun label(dir: File): String {
        val root = RomFolders.rootOf(dir)
        val vol = if (RomFolders.isInternal(root)) "primary" else root.substringAfterLast('/')
        return vol + ":" + dir.path.replace('\\', '/').removePrefix(root.replace('\\', '/')).trim('/')
    }

    /** The whole map in one log line: "folder map: ps3 = 9C33-6BBD:Roms/ps3 (made), n3ds = primary:Roms/3ds ...". */
    fun logLine(map: Map<String, Entry>, made: String = "made"): String =
        "folder map: " + map.values.joinToString { "${it.system} = ${label(it.dir)}" + if (it.made) " ($made)" else "" }

    /** For the "Your folders" page: the folders that will be (or were) made, e.g. "PS3: made Roms/ps3, empty". */
    fun madeWords(map: Map<String, Entry>, verb: String = "made"): List<String> = map.values.filter { it.made }.map {
        "${it.system}: $verb ${it.dir.path.replace('\\', '/').removePrefix(RomFolders.rootOf(it.dir).replace('\\', '/')).trim('/')}, empty"
    }
}
