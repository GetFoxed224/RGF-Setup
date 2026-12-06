package com.example.sdcardautoloadforandroidsetup.data

/**
 * Owner, 27 Nov (final 69): an empty games folder is not an error. When the folder is set and there but has no games,
 * Results says "Games folder empty: add <system> games to <path>" and counts it as done. A real error is only a folder
 * that is missing, can't be reached, or isn't set. Low space is said plainly with [noSpace]. Unit-tested (ScanTimingTest).
 */
object GamesFolder {
    enum class State { HAS_GAMES, EMPTY, MISSING, NO_ACCESS, NOT_SET }

    /**
     * What a system's games folder is: [exists] on the storage, [reachable] (readable by RGF Setup or the app holds
     * access to it), [set] in the app, and how many [games] it holds. The order of the checks is the order of blame:
     * a missing folder before access, access before "not set", and only a set, reachable folder can be "empty".
     */
    fun state(exists: Boolean, reachable: Boolean, set: Boolean, games: Int): State = when {
        !exists -> State.MISSING
        !reachable -> State.NO_ACCESS
        !set -> State.NOT_SET
        games <= 0 -> State.EMPTY
        else -> State.HAS_GAMES
    }

    /** True for the states that are real errors (Results: failed / still to do). EMPTY and HAS_GAMES are done. */
    fun isError(s: State): Boolean = s == State.MISSING || s == State.NO_ACCESS || s == State.NOT_SET

    /** The Results line for a set folder with no games. */
    fun emptyLine(system: String, path: String): String = "Games folder empty: add $system games to $path"

    /** True when a note or detail is the empty-folder line (done, but the step runs again once games are added). */
    fun isEmptyLine(text: String): Boolean = text.contains("Games folder empty: ")

    /**
     * Owner, 4 Dec (75n): an empty games folder is done, and its To do line is always this one, with the system's name:
     * "Add your games to the PS4 Roms folder". [path] (when known) goes after it.
     */
    fun emptyTodo(systemName: String, path: String? = null): String =
        "Add your games to the $systemName Roms folder" + if (path.isNullOrBlank()) "" else " ($path)"

    /** The To do line for a "Games folder empty: add <system> games to <path>" note, else null. */
    fun emptyTodoFor(line: String): String? =
        Regex("Games folder empty: add (.+?) games to (.+)$").find(line)?.let { m ->
            val sys = m.groupValues[1].let { if (it.equals("your", true)) "games" else it }
            if (sys == "games") "Add your games to your Roms folder (${m.groupValues[2]})" else emptyTodo(sys, m.groupValues[2])
        }

    /** File names that count as a game in a PS4 / PS5 folder (a game is a folder with an eboot.bin, or a package). */
    private val PS_GAME_NAMES = setOf("eboot.bin")

    /** Whether [files] (names found under a system's folder, up to a few levels) hold a PS4 / PS5 game. */
    fun hasPsGame(files: Collection<String>): Boolean = files.any { n ->
        val l = n.lowercase(); l in PS_GAME_NAMES || (l.substringAfterLast('.', "") in setOf("pkg") )
    }

    /** "Not enough space on <storage>: <n> MB free, <m> MB needed". */
    fun noSpace(storage: String, freeBytes: Long, needBytes: Long): String =
        "Not enough space on $storage: ${maxOf(0L, freeBytes) / 1_000_000} MB free, ${(needBytes + 999_999) / 1_000_000} MB needed"

    /** A short name for a system folder in a sentence: "PS2", "Xbox 360", else the folder's own name. */
    fun label(system: String, folderName: String = system): String = LABELS[system.lowercase()] ?: folderName

    private val LABELS = mapOf(
        "psx" to "PS1", "ps2" to "PS2", "ps3" to "PS3", "ps4" to "PS4", "ps5" to "PS5", "psp" to "PSP", "psvita" to "PS Vita", "xbox" to "Xbox",
        "xbox360" to "Xbox 360", "switch" to "Switch", "nds" to "DS", "n3ds" to "3DS", "gc" to "GameCube", "wii" to "Wii",
        "wiiu" to "Wii U", "dreamcast" to "Dreamcast", "n64" to "N64", "gba" to "GBA", "snes" to "SNES", "nes" to "NES",
    )
}
