package com.example.sdcardautoloadforandroidsetup.data

/**
 * 76q (owner, 5 Dec): Anbernic's key-mapper (com.anbernic.keymap) keeps its "current game" in global settings
 * (keymap_current_game / keymap_current_game_name). On the RG 55G1 it was left on an app that had been uninstalled, and the
 * built-in controller sent nothing at all, even after a restart (getevent: 0 events, n=3). Deleting the two settings and
 * stopping the key-mapper (it starts itself again) brought the controller back at once (logs/rg55g1/QUIRKS.md).
 * At the start of a run: only when that current game is an app that is no longer installed is it cleared. Nothing else is touched.
 */
object AnbernicKeymap {
    const val PACKAGE = "com.anbernic.keymap"
    const val GAME_KEY = "keymap_current_game"
    const val NAME_KEY = "keymap_current_game_name"

    /** The stored current game, or null when none is set. */
    fun storedGame(raw: String): String? = raw.trim().takeUnless { it.isEmpty() || it == "null" }

    /** True when [game] names an app (package-like) and the package manager knows no path for it. */
    fun isStale(game: String?, pmPathOut: String): Boolean =
        game != null && Regex("^[A-Za-z][\\w]*(\\.[\\w]+)+$").matches(game) && !pmPathOut.contains("package:")

    /** Clears a stale current game; returns a log line when something was done, else null. */
    fun repairIfStale(): String? = try {
        if (!String(ShizukuShell.run("pm path $PACKAGE").out).contains("package:")) null else {
            val game = storedGame(String(ShizukuShell.run("settings get global $GAME_KEY").out))
            if (!isStale(game, String(ShizukuShell.run("pm path $game").out))) null else {
                ShizukuShell.run("settings delete global $GAME_KEY; settings delete global $NAME_KEY; am force-stop $PACKAGE")
                "Anbernic key-mapper: its current game was $game, an app that is no longer installed (this can stop the built-in controller); cleared and the key-mapper restarted"
            }
        }
    } catch (_: Exception) { null }
}
