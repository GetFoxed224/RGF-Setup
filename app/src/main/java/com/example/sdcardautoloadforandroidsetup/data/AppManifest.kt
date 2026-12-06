package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One BIOS file rule. A file on the card matches if its MD5, its name, or its regex+size matches. */
data class BiosFileRule(
    val name: String?,
    val md5: String?,
    val regex: Regex?,
    val size: Long?,
    val label: String
)

data class BiosSet(
    val id: String,
    val name: String,
    val required: Boolean,
    /** true = any one file is enough (e.g. one PS1 region); false = every file is needed. */
    val anyOf: Boolean,
    val files: List<BiosFileRule>
)

data class KeyCopy(val from: String, val to: String)

/** A file copied from the card ([from], relative to the card root) to internal storage ([to]). */
data class FileCopy(val from: String, val to: String)

data class AppEntry(
    val id: String,
    val name: String,
    val packageName: String,
    val biosSets: List<String>,
    val biosDirs: List<String>,
    val biosSubdirs: Map<String, String>,
    val configs: List<String>,
    val keys: List<KeyCopy>,
    val files: List<FileCopy>,
    val grantAllFiles: Boolean,
    val installOnly: Boolean,
    val manual: List<String>,
    /** Build 71 (release gate): demoted to "install + by-hand steps": no screen script runs for it; [manual] is what the user does. */
    val byHand: Boolean = false,
    /**
     * Build 72 (BUILD72_SPEC 2.2): AUTO-PARTIAL lines under "To do by hand". [ByHandLine.whenShown]: "always"; a result part
     * ("setup", "controls", "Turnip", "sign-in": shown unless that part was done or checked); "ra" (only with a
     * RetroAchievements sign-in); "twoScreens" (only on a handheld with a second screen).
     */
    val byHandLines: List<ByHandLine> = emptyList(),
    /**
     * Build 72c: its scripts still run, but a failed part (not its install) is never red: it becomes "by hand" and its
     * by-hand lines show (it failed only on some handhelds in run 72b: Rotate 720x720, RP6 Azahar).
     */
    val byHandIfFails: Boolean = false,
    /** Build 72o (review C4): the versionNames its screen scripts were proven on (crawls and RGF runs); empty = no data. */
    val provenVersions: List<String> = emptyList(),
    /** next: its artwork link on the Artwork page runs automatically (else the by-hand line shows). Off until proven in RGF. */
    val artLinkAuto: Boolean = false
)

data class ByHandLine(val whenShown: String, val text: String)

data class AppManifest(
    val romFolders: List<String>,
    val maxCaptureFileBytes: Long,
    val captureExclude: Set<String>,
    val bios: Map<String, BiosSet>,
    val apps: List<AppEntry>
) {
    companion object {
        const val FILE_NAME = "manifest.json"
        const val OBTAINIUM_FILE_NAME = "golden-card-obtainium.json"

        /** Reads /AutoSetup/manifest.json from the card, falling back to the copy bundled in the app. */
        fun load(context: Context, sdRoot: File?): Pair<AppManifest, String> {
            val onCard = sdRoot?.let { File(it, "AutoSetup/$FILE_NAME") }
            // 1.0.1 (security review H2): only developer builds read a manifest from the card; a release uses its own built-in
            // copy, so a card can't change which files or apps RGF Setup works with.
            if (com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS && onCard != null && onCard.isFile) {
                val cardText = onCard.readText()
                // A card copy older than this app's is replaced by Set Up; until then use the newer one.
                if (versionOf(cardText) >= versionOf(bundledText(context))) {
                    return parse(cardText) to "SD card (${onCard.absolutePath})"
                }
            }
            val bundled = context.assets.open(FILE_NAME).bufferedReader().use { it.readText() }
            return parse(bundled) to "built-in copy"
        }

        /** The "version" number at the top of a manifest (0 if missing or unreadable). */
        fun versionOf(text: String): Int = try { JSONObject(text).optInt("version", 0) } catch (_: Exception) { 0 }

        fun bundledText(context: Context): String =
            context.assets.open(FILE_NAME).bufferedReader().use { it.readText() }

        fun bundledObtainiumText(context: Context): String =
            context.assets.open(OBTAINIUM_FILE_NAME).bufferedReader().use { it.readText() }

        fun parse(text: String): AppManifest {
            val root = JSONObject(text)
            val capture = root.optJSONObject("captureDefaults") ?: JSONObject()

            val biosObj = root.optJSONObject("bios") ?: JSONObject()
            val bios = mutableMapOf<String, BiosSet>()
            for (id in biosObj.keys()) {
                val s = biosObj.getJSONObject(id)
                val files = s.optJSONArray("files").objects().map { f ->
                    val name = f.optStringOrNull("name")
                    val regex = f.optStringOrNull("regex")?.let { Regex(it) }
                    BiosFileRule(
                        name = name,
                        md5 = f.optStringOrNull("md5")?.lowercase(),
                        regex = regex,
                        size = if (f.has("size")) f.getLong("size") else null,
                        label = f.optStringOrNull("label") ?: name ?: "file"
                    )
                }
                bios[id] = BiosSet(
                    id = id,
                    name = s.optString("name", id),
                    required = s.optBoolean("required", false),
                    anyOf = s.optBoolean("anyOf", false),
                    files = files
                )
            }

            val apps = root.optJSONArray("apps").objects().map { a ->
                val subdirs = mutableMapOf<String, String>()
                a.optJSONObject("biosSubdirs")?.let { o -> for (k in o.keys()) subdirs[k] = o.getString(k) }
                AppEntry(
                    id = a.getString("id"),
                    name = a.optString("name", a.getString("id")),
                    packageName = a.getString("package"),
                    biosSets = a.optJSONArray("biosSets").strings(),
                    biosDirs = a.optJSONArray("biosDirs").strings(),
                    biosSubdirs = subdirs,
                    configs = a.optJSONArray("configs").strings(),
                    keys = a.optJSONArray("keys").objects().map { KeyCopy(it.getString("from"), it.getString("to")) },
                    files = a.optJSONArray("files").objects().map { FileCopy(it.getString("from"), it.getString("to")) },
                    grantAllFiles = a.optBoolean("grantAllFiles", false),
                    installOnly = a.optBoolean("installOnly", false),
                    // Build 72: a by-hand app's steps are its "byHandText" (its older "manual" lines when it has none).
                    manual = a.optJSONArray("byHandText").strings().takeIf { a.optBoolean("byHand", false) && it.isNotEmpty() }
                        ?: a.optJSONArray("manual").strings(),
                    byHand = a.optBoolean("byHand", false),
                    byHandLines = a.optJSONArray("byHandLines").objects().mapNotNull { o ->
                        o.optString("text").trim().takeIf { it.isNotEmpty() }?.let { ByHandLine(o.optString("when", "always").ifBlank { "always" }, it) }
                    },
                    byHandIfFails = a.optBoolean("byHandIfFails", false),
                    provenVersions = a.optJSONArray("provenVersions").strings(),
                    artLinkAuto = a.optBoolean("artLinkAuto", false)
                )
            }

            return AppManifest(
                romFolders = root.optJSONArray("romFolders").strings(),
                maxCaptureFileBytes = capture.optLong("maxFileMb", 16) * 1024 * 1024,
                captureExclude = capture.optJSONArray("exclude").strings().map { it.lowercase() }.toSet(),
                bios = bios,
                apps = apps
            )
        }

        /** Settings are saved per handheld model, e.g. "Retroid_Retroid_Pocket_5". */
        fun deviceProfileName(): String =
            "${Build.MANUFACTURER}_${Build.MODEL}".replace(Regex("[^A-Za-z0-9._-]+"), "_")
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) getString(key) else null

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { getString(it) }

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
