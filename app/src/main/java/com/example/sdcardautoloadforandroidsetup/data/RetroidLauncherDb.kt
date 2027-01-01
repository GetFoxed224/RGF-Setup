package com.example.sdcardautoloadforandroidsetup.data

import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.File

/**
 * 76o (owner, 5 Dec): Retroid Launcher (com.retroidpocket.gamelauncher, Retroid's own system app) keeps each platform's games
 * folders in its SQLite database `databases/RomLauncherCore`, table ROM_PLATFORM_BEAN, column ROM_DIRECTORY = a JSON list of
 * plain paths (["/storage/F929-FA97/Roms/Wii"]). It has all-files access, so a path is all it needs. Its rows appear only after
 * its own "Platform Download" (download button > All > Download). The database is private and the app isn't debuggable, so
 * RGF reaches it through Retroid's root service ([PServer]), which every Retroid handheld has.
 * MEASURED on the Duo (n=1): folders written into its database (through its own Backup/Restore) showed in Directories, and
 * Synchronize found SNES 128 games = the 128 files. Its "auto-match installed emulator" setting is on by default, so RGF
 * leaves the emulator names alone. Facts: GoldenCardBuild/logs/retroidlauncher/CRAWL_NOTES.md.
 */
object RetroidLauncherDb {
    const val PACKAGE = "com.retroidpocket.gamelauncher"
    private const val DIR = "/data/data/$PACKAGE/databases"
    private const val DB = "$DIR/RomLauncherCore"

    /** Its platform NAME -> RGF's system key ([RomFolders.ALIASES]). */
    val PLATFORMS: Map<String, String> = linkedMapOf(
        "3DS" to "n3ds", "Arcade" to "arcade", "Atari 2600" to "atari2600", "Atari 7800" to "atari7800", "Atari Lynx" to "lynx",
        "Dreamcast" to "dreamcast", "GB" to "gb", "GBC" to "gbc", "GBA" to "gba", "GameCube" to "gc", "MSX" to "msx", "N64" to "n64",
        "NDS" to "nds", "NES" to "nes", "Neo Geo" to "neogeo", "Neo Geo Pocket" to "ngp", "Neo Geo Pocket Color" to "ngpc",
        "PCE" to "pcengine", "PS1" to "psx", "PS2" to "ps2", "PSP" to "psp", "SNES" to "snes", "Sega 32x" to "sega32x",
        "Sega CD" to "segacd", "Sega Game Gear" to "gamegear", "Sega Genesis" to "genesis", "Sega Master System" to "mastersystem",
        "Sega Saturn" to "saturn", "VirtualBoy" to "virtualboy", "WII" to "wii", "WonderSwan" to "wonderswan",
        "WonderSwan Color" to "wonderswancolor"
    )

    /**
     * Pure: the new ROM_DIRECTORY value for one platform. Keeps the user's own folders that still exist ([exists]), drops ones
     * on a card that is gone, adds [ours] (RGF's folder with games) once. Null = leave the row as it is.
     */
    fun newDirs(old: String?, ours: String?, exists: (String) -> Boolean): String? {
        val kept = runCatching { JSONArray(old ?: "[]") }.getOrNull()?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            .filter { it.isNotBlank() && exists(it) }
        val all = (kept + listOfNotNull(ours)).distinctBy { it.trimEnd('/').lowercase() }
        val before = runCatching { JSONArray(old ?: "[]").toString() }.getOrNull()
        val now = JSONArray(all).toString()
        return if (now == before || (all.isEmpty() && old.isNullOrBlank())) null else now
    }

    /** What [apply] did, for the log. */
    data class Outcome(val error: String? = null, val set: List<String> = emptyList(), val noPlatforms: Boolean = false)

    const val NOT_OPENED = "open it once, then run Set Up again"

    /** False only when root can tell that its database isn't there (Retroid Launcher was never opened on this handheld). */
    fun opened(): Boolean = !PServer.exec("[ -f $DB ] && echo THERE || echo NONE").text.contains("NONE")

    /** Writes each platform's games folder (from [cardRoot]) into Retroid Launcher's database, as root. */
    fun apply(cardRoot: String): Outcome {
        if (!PServer.available()) return Outcome("Retroid's root service isn't there")
        val dir = PServer.dir ?: return Outcome("RGF Setup's folder isn't known yet")
        // 76o Duo (MEASURED n=1, our own mistake): a Retroid Launcher backup repacked on a PC held the folder entries data/,
        // data/user/, data/user/0/ with mode 755, and its Restore (system user) applied them, so run-as stopped working for every
        // app ("/data readable or writable by others"). Only that exact pattern is put back to Android's own 771 / 711 / 771.
        PServer.exec("[ \"\$(stat -c %a /data)\" = 755 ] && [ \"\$(stat -c %a /data/user)\" = 755 ] && chmod 771 /data && chmod 711 /data/user && " +
            "chmod 771 /data/user/0 && echo REPAIRED").text.takeIf { it.contains("REPAIRED") }?.let {
            android.util.Log.i("GoldenCard", "Retroid Launcher: /data folder permissions put back to 771/711/771")
        }
        val local = File(dir, "rl_RomLauncherCore.db")
        local.delete(); File(local.path + "-journal").delete()
        val me = android.os.Process.myUid()
        // Stop it, keep its owner, copy the database (and a leftover journal, so SQLite finishes or rolls it back) to RGF.
        val owner = PServer.exec("am force-stop $PACKAGE; stat -c %u:%g $DB").text.trim().lines().lastOrNull()?.trim().orEmpty()
        if (!Regex("\\d+:\\d+").matches(owner)) return Outcome("its database isn't there (open Retroid Launcher once)")
        val cp = PServer.exec("cp $DB ${local.path} && chown $me:$me ${local.path} && chmod 600 ${local.path}; " +
            "[ -f $DB-journal ] && cp $DB-journal ${local.path}-journal && chown $me:$me ${local.path}-journal; true")
        if (!cp.ok || !local.isFile) return Outcome("couldn't copy its database (${cp.err.take(120)})")
        val set = mutableListOf<String>()
        var rows = 0
        try {
            SQLiteDatabase.openDatabase(local.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.rawQuery("SELECT NAME, ROM_DIRECTORY FROM ROM_PLATFORM_BEAN", null).use { c ->
                    val updates = mutableListOf<Pair<String, String>>()
                    while (c.moveToNext()) {
                        rows++
                        val name = c.getString(0) ?: continue
                        val sys = PLATFORMS[name] ?: continue
                        val ours = RomFolders.find(cardRoot, sys)?.takeIf { RomFolders.gameCount(it) > 0 }?.path?.replace('\\', '/')
                        newDirs(c.getString(1), ours) { File(it).isDirectory }?.let { updates += name to it }
                    }
                    for ((name, value) in updates) {
                        db.execSQL("UPDATE ROM_PLATFORM_BEAN SET ROM_DIRECTORY = ? WHERE NAME = ?", arrayOf(value, name))
                        set += "$name $value"
                    }
                }
            }
        } catch (e: Exception) {
            return Outcome("couldn't read its database (${e.message?.take(120)})")
        }
        // 76o Duo test (MEASURED n=1): `restorecon` gave the file a label without the app's own categories, and Retroid Launcher
        // then crashed at start ("RomLauncherCore is not readable"). The file now takes its databases folder's owner and label
        // (always, so a run also repairs a file an earlier build broke).
        val fix = "o=\$(stat -c %u:%g $DIR); c=\$(stat -c %C $DIR); chown \$o $DB && chmod 660 $DB && chcon \$c $DB"
        val back = if (set.isEmpty()) PServer.exec(fix)
            else PServer.exec("am force-stop $PACKAGE; cp ${local.path} $DB && rm -f $DB-journal && $fix")
        local.delete(); File(local.path + "-journal").delete()
        if (!back.ok) return Outcome("couldn't write its database back (${back.err.take(120)})")
        if (rows == 0) return Outcome(noPlatforms = true)
        return Outcome(set = set)
    }
}
