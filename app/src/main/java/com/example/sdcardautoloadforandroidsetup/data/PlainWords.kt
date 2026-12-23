package com.example.sdcardautoloadforandroidsetup.data

/**
 * 76y50 (owner, 17 Dec): a step's stop reason as the Results page says it. The log keeps the exact search pattern; Results never shows
 * one ("^Add your firmware$" didn't appear -> its "Add your firmware" page didn't open). Pure.
 */
object PlainWords {
    private val MISSING = Regex("(?:its page )?\"((?:[^\"\\\\]|\\\\.)+)\" (didn't appear(?! on the card)|wasn't showing, so nothing was pressed)")
    private val NOT_FOUND = Regex("couldn't find \"((?:[^\"\\\\]|\\\\.)+)\"(?! (?:on the card|under))")

    /** The words a person would read on the button or page, from a search pattern; "" when none are left. */
    fun label(pattern: String): String {
        val first = pattern.replace("(?i)", "").split('|').firstOrNull { it.any(Char::isLetter) }.orEmpty()
        return first.replace(Regex("\\\\[sdSDwWbB][*+?]?"), " ").replace(Regex("\\(\\?[:=!]"), "(")
            .replace(Regex("\\\\(.)"), "$1").replace(Regex("\\.\\*|\\.\\+|[\\^$()\\[\\]*?]"), " ").replace(Regex("(?<=\\p{L})\\.(?=\\p{L}\\b)"), "'")
            .replace(Regex("\\s+"), " ").trim()
    }

    fun of(reason: String): String = NOT_FOUND.replace(MISSING.replace(reason) { m ->
        label(m.groupValues[1]).let { if (it.length < 2) "its next page didn't open" else "its \"$it\" page didn't open" }
    }) { m -> label(m.groupValues[1]).let { if (it.length < 2) "couldn't find its next button" else "couldn't find its \"$it\" button" } }
}
