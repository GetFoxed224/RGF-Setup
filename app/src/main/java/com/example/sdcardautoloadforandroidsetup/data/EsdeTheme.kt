package com.example.sdcardautoloadforandroidsetup.data

/**
 * ES-DE's default theme for RGF Setup (owner, 27 Nov, final build 69): "Art Book Next" by anthonycaccese, with the
 * settings the owner chose on the Portal. Its README gives NO licence, so it is never packed in the APK: like ES-DE's
 * own theme downloader, it is fetched from its official repo at Set Up and unpacked where ES-DE's downloader puts it.
 * A theme the user already chose is never replaced. Pure parts here (unit-tested in EsdeThemeTest); the run does the rest.
 */
object EsdeTheme {
    const val REPO = "anthonycaccese/art-book-next-es-de"
    const val FOLDER = "art-book-next-es-de"
    const val LABEL = "Art Book Next"

    /** Where ES-DE's own downloader put it on the Portal (relative to internal storage). */
    const val THEMES_DIR = "Android/data/org.es_de.frontend/files/themes"

    /** Room it needs on internal storage (the theme is about 424 MB unpacked). */
    const val NEED_BYTES = 500L * 1024 * 1024

    /** The owner's settings, in es_settings.xml order. */
    val SETTINGS: List<Pair<String, String>> = listOf(
        "Theme" to FOLDER,
        "ThemeVariant" to "gamelist-list-metadata-cover",
        "ThemeColorScheme" to "dark-screenshots",
        "ThemeAspectRatio" to "automatic",
        "ThemeFontSize" to "medium",
        "ThemeTransitions" to "automatic",
        "ThemeLanguage" to "none",
    )

    /** ES-DE's own default themes (current and older): a Theme set to one of these was not the user's choice. */
    private val DEFAULTS = setOf("", "linear-es-de", "slate-es-de")

    /** Where to fetch it, in order: the main branch zip, the same through codeload, then the latest release's zip. */
    fun urls(latestTag: String?): List<String> = listOfNotNull(
        "https://github.com/$REPO/archive/refs/heads/main.zip",
        "https://codeload.github.com/$REPO/zip/refs/heads/main",
        latestTag?.takeIf { it.isNotBlank() }?.let { "https://github.com/$REPO/archive/refs/tags/${java.net.URLEncoder.encode(it, "UTF-8")}.zip" },
    )

    /**
     * The path inside the theme folder for a zip entry ("art-book-next-es-de-main/theme.xml" -> "theme.xml"), or null
     * for the top folder itself and for anything that would leave the folder (absolute, "..", backslashes, drive letters).
     */
    fun entryPath(name: String): String? {
        val n = name.replace('\\', '/')
        if (n.startsWith("/") || n.contains(':')) return null
        val rest = n.substringAfter('/', "")
        if (rest.isEmpty()) return null
        val parts = rest.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty() || parts.any { it == ".." || it == "." }) return null
        return parts.joinToString("/")
    }

    /** The Theme es_settings.xml has now ("" when not set). */
    fun currentTheme(xml: String): String =
        Regex("<string name=\"Theme\" value=\"([^\"]*)\"").find(xml)?.groupValues?.get(1).orEmpty()

    /** True when the user hasn't chosen a theme of their own (unset, or one of ES-DE's defaults). Ours counts as unset. */
    fun themeIsDefault(xml: String): Boolean = currentTheme(xml).let { it in DEFAULTS || it == FOLDER }

    /**
     * es_settings.xml with the owner's theme settings, or null when the user chose another theme (left as it is).
     * Each key is replaced where it is, or added before </config> (or at the end when there is none).
     */
    fun applySettings(xml: String): String? {
        if (!themeIsDefault(xml)) return null
        var out = xml
        for ((k, v) in SETTINGS) {
            val line = "<string name=\"$k\" value=\"$v\" />"
            val re = Regex("<string name=\"" + Regex.escape(k) + "\" value=\"[^\"]*\"\\s*/>")
            out = when {
                re.containsMatchIn(out) -> out.replace(re, Regex.escapeReplacement(line))
                out.contains("</config>") -> out.replace("</config>", "    $line\n</config>")
                else -> out.trimEnd() + "\n" + line + "\n"
            }
        }
        return out
    }
}
