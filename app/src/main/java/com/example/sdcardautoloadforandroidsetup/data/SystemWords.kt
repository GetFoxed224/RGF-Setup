package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import org.json.JSONObject

/**
 * 1.0.1 language support (LANGUAGE_SUPPORT_PLAN.md section 4, route S2): Android's own folder picker shows its buttons in the
 * handheld's language, whatever language the emulator is in. RGF's scripts look for the English words ("Use this folder",
 * "Show roots", "Recent", "Downloads"). So at the start of a run RGF asks the picker app for its own words, by their resource
 * names, in the handheld's language, and the tap helper reads those words as the English ones. Nothing on the handheld is
 * changed. A word the picker doesn't have (another maker's picker) simply stays as it is, like today.
 */
object SystemWords {
    /** The system packages whose words are read, and only theirs are translated back to English. */
    val PACKAGES = listOf("com.google.android.documentsui", "com.android.documentsui")

    /** Resource name -> the English text RGF's scripts look for (AOSP DocumentsUI names, checked in android13). */
    val NAMES = linkedMapOf(
        "open_tree_button" to "Use this folder",
        "drawer_open" to "Show roots",
        "root_recent" to "Recent",
        "downloads_label" to "Downloads",
        "menu_search" to "Search",
        "allow" to "Allow", // the "Allow <app> to access files in <folder>?" box's button (RP4 Pro in Japanese: 許可)
    )

    /**
     * Test 74z (RP4 Pro in Japanese, 3 Dec: "bios 内のファイルへのアクセスをmelonDSに許可しますか？" wasn't recognised): the box's
     * title is a template with the app and the folder in it, in an order that differs by language. RGF reads the template by
     * name, turns it into a pattern, and reads a matching title as the English one with the same app and folder.
     */
    const val TITLE_NAME = "open_tree_dialog_title"
    const val TITLE_ENGLISH = "Allow %1\$s to access files in %2\$s?"
    @Volatile var title: Pair<Regex, List<Int>>? = null

    /** A title template ("%2$s 内のファイルへのアクセスを%1$s に許可しますか？") as a pattern and the placeholder number of each group. */
    fun templatePattern(template: String): Pair<Regex, List<Int>>? {
        val ph = Regex("%(\\d)\\\$s")
        val order = ph.findAll(template).map { it.groupValues[1].toInt() }.toList()
        if (order.isEmpty()) return null
        val parts = template.split(ph).map { Regex.escape(it.trim()) }
        return Regex("^\\s*" + parts.joinToString("\\s*(.+?)\\s*") + "\\s*$") to order
    }

    /** A title in the handheld's language as the English title, or null if it isn't the box's title. */
    fun englishTitle(text: String): String? {
        val (re, order) = title ?: return null
        val m = re.find(text.trim()) ?: return null
        var out = TITLE_ENGLISH
        order.forEachIndexed { i, n -> out = out.replace("%$n\$s", m.groupValues[i + 1]) }
        return out
    }

    /** The handheld's word (lower case, trimmed) -> English. Empty on an English handheld. */
    @Volatile var map: Map<String, String> = emptyMap()

    /** [text] as RGF's scripts know it: a picker word in the handheld's language becomes the English one. */
    fun en(text: String?, pkg: String?): String {
        val t = text.orEmpty()
        if (pkg == null || pkg !in PACKAGES) return t
        return map[t.trim().lowercase()] ?: englishTitle(t) ?: t
    }

    /** Builds the map from [found] (resource name -> the handheld's word): only words that differ from the English. */
    fun build(found: Map<String, String>): Map<String, String> = found.mapNotNull { (name, local) ->
        val english = NAMES[name] ?: return@mapNotNull null
        val l = local.trim()
        if (l.isEmpty() || l.equals(english, ignoreCase = true)) null else l.lowercase() to english
    }.toMap()

    /** Reads the picker's words in the handheld's language (app process). Returns a log line. */
    fun load(context: Context): String {
        val found = linkedMapOf<String, String>()
        var template: String? = null
        for (pkg in PACKAGES) {
            val res = try { context.packageManager.getResourcesForApplication(pkg) } catch (_: Exception) { continue }
            for (name in NAMES.keys) if (name !in found) {
                val id = res.getIdentifier(name, "string", pkg)
                if (id != 0) try { found[name] = res.getString(id) } catch (_: Exception) {}
            }
            if (template == null) res.getIdentifier(TITLE_NAME, "string", pkg).takeIf { it != 0 }?.let { try { template = res.getString(it) } catch (_: Exception) {} }
        }
        map = build(found)
        // An English title needs no translating; anything else becomes a pattern.
        templateText = template?.takeIf { it.trim() != TITLE_ENGLISH }
        title = templateText?.let { templatePattern(it) }
        return if (map.isEmpty()) "" else "Language: the folder picker's words read in this handheld's language (${map.entries.joinToString { "${it.value} = ${it.key}" }})"
    }

    private const val TPL_KEY = "\u0000title"
    @Volatile private var templateText: String? = null

    fun toJson(): String = JSONObject((map + listOfNotNull(templateText?.let { TPL_KEY to it })) as Map<*, *>).toString()
    fun fromJson(s: String) {
        val all = try { JSONObject(s).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } } catch (_: Exception) { emptyMap() }
        map = all - TPL_KEY
        templateText = all[TPL_KEY]; title = templateText?.let { templatePattern(it) }
    }
}
