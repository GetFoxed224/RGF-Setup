package com.example.sdcardautoloadforandroidsetup.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 1.0.1 (owner, 1 Dec): "a new version is out" without a server. RGF Setup asks GitHub for the newest release of the
 * public repo [REPO] (owner, 1 Dec: code and releases public; Patreon members get each APK 7 days before the public release is made here), at most once a day, and only says something when that release is newer than this app.
 * No release, no repo, no network or a test build = nothing is shown. Nothing about the user is sent (a plain GET).
 */
object UpdateCheck {
    const val REPO = "GetFoxed224/RGF-Setup"
    const val PAGE = "https://github.com/$REPO/releases/latest"
    const val DAY_MS = 24L * 60 * 60 * 1000

    /** "1.0.1", "v1.0.2" -> [1,0,1]; anything that isn't a plain version (a test build "test 74e") -> null. */
    fun parts(v: String): List<Int>? {
        val t = v.trim().removePrefix("v").removePrefix("V")
        if (!Regex("^\\d+(\\.\\d+){0,3}$").matches(t)) return null
        return t.split('.').map { it.toInt() }
    }

    /** Is the release [tag] newer than [installed]? False when either isn't a plain version. */
    fun newer(installed: String, tag: String): Boolean {
        val a = parts(installed) ?: return false
        val b = parts(tag) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (y != x) return y > x
        }
        return false
    }

    /** Time to ask again? (never asked, or a day has passed; a clock set back counts as time to ask) */
    fun due(lastMs: Long, nowMs: Long): Boolean = lastMs <= 0 || nowMs - lastMs >= DAY_MS || nowMs < lastMs

    /** The newest release's tag and page, or null (no release, no repo, no network). Blocking: call off the main thread. */
    fun latest(): Pair<String, String>? = try {
        val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        c.connectTimeout = 8_000; c.readTimeout = 8_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "RGF-Setup")
        try {
            if (c.responseCode != 200) null
            else JSONObject(c.inputStream.bufferedReader().use { it.readText() }).let { o ->
                val tag = o.optString("tag_name")
                val url = o.optString("html_url").takeIf { it.startsWith("https://github.com/$REPO/") } ?: PAGE
                if (tag.isBlank()) null else tag to url
            }
        } finally { c.disconnect() }
    } catch (_: Exception) { null }
}
