package com.example.sdcardautoloadforandroidsetup.data

/** 1 Jan 2027 (owner, RG 47G1: "a bit confusing"): a folder as a person says it, "SD card › ROMs › Xbox 360", never "/storage/75D7-DC5F/ROMs". */
object FolderWords {
    /** The folder names of [path] below its storage. */
    fun below(path: String): List<String> {
        val parts = path.replace('\\', '/').split('/').filter { it.isNotBlank() }
        return when {
            path.startsWith("/storage/emulated/") -> parts.drop(3)
            path.startsWith("/storage/") -> parts.drop(2)
            path.startsWith("/sdcard") -> parts.drop(1)
            else -> parts
        }
    }
    /** [path] with its storage's name ([storage], in the user's language) in front. The Download folder is shown as "Downloads", so it reads as a place, not as "download this" (owner, 1 Jan 2027). */
    fun trail(storage: String, path: String): String = (listOf(storage) + below(path).mapIndexed { i, p -> if (i == 0 && p == "Download") "Downloads" else p }).joinToString(" \u203A ")
    private val PLACE = Regex("/storage/[^\\n;]+|\\b(?:primary|[0-9A-F]{4}-[0-9A-F]{4}):[^\\n;]*")

    /** [text] with every folder in it ("/storage/75D7-DC5F/ROMs/psx", "75D7-DC5F:ROMs/psx") as a [trail]. */
    fun inText(text: String, internal: String, card: String): String = PLACE.replace(text) { m ->
        val p = m.value
        val path = if (p.startsWith("/storage/")) p else if (p.startsWith("primary:")) "/storage/emulated/0/" + p.substringAfter(':') else "/storage/" + p.replaceFirst(':', '/')
        trail(if (path.startsWith("/storage/emulated/")) internal else card, path)
    }
}
