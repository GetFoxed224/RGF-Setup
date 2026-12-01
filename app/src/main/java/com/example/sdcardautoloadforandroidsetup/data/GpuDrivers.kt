package com.example.sdcardautoloadforandroidsetup.data

import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Which graphics driver Set Up gives the emulators that take one. Adreno (Snapdragon) only.
 *  - Adreno 722 (Retroid Pocket Duo): Turnip Duo, made for that chip, https://github.com/sherft2607/turnip-adreno722-duo
 *    (read 24 Nov 2026; Mr Purple's T30 notes say the neighbouring A710/A720 are partly dropped).
 *  - Adreno 610 (Retroid Pocket Duo Lite): no source found naming a build tested on it, so the handheld's own driver.
 *  - Everything else: Mr Purple's newest Turnip (owner's rule), https://github.com/MrPurple666/purple-turnip
 */
enum class GpuDriver(val label: String, val repo: String) {
    DUO("Turnip Duo (made for this chip)", "sherft2607/turnip-adreno722-duo"),
    PURPLE("Newest Mr Purple Turnip", "MrPurple666/purple-turnip"),
    OWN("The handheld's own driver", "");

    companion object {
        private val A722 = Regex("(?i)^cq7790")
        private val A610 = Regex("(?i)^(qcs6125|sm6125|sm6115|trinket|bengal)")

        private fun codes(): List<String> = listOfNotNull(
            if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null, Build.BOARD, Build.HARDWARE)

        /** The choices for this handheld, the recommended one first. */
        fun choices(): List<GpuDriver> = when {
            codes().any { A722.containsMatchIn(it) } -> listOf(DUO, PURPLE, OWN)
            codes().any { A610.containsMatchIn(it) } -> listOf(OWN, PURPLE)
            else -> listOf(PURPLE, OWN)
        }

        fun saved(name: String?): GpuDriver = choices().let { c -> c.firstOrNull { it.name == name } ?: c.first() }
    }

    /** Newest release of [repo]: (tag, zip link), or null. */
    fun latest(): Pair<String, String>? = try {
        val json = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection)
            .apply { setRequestProperty("Accept", "application/vnd.github+json"); connectTimeout = 15_000; readTimeout = 15_000 }
            .inputStream.bufferedReader().use { it.readText() }
        val o = JSONObject(json)
        val assets = o.getJSONArray("assets")
        (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".zip", true) && (this != DUO || it.getString("name").startsWith("Turnip-Duo", true)) }
            ?.let { o.getString("tag_name") to it.getString("browser_download_url") }
    } catch (_: Exception) {
        // GitHub's hourly API limit (or an API error): the release web pages instead (owner, 27 Nov: every GitHub download).
        if (repo.isEmpty()) null
        else try { AppDownloader().latestAssetViaWeb(repo, Regex(if (this == DUO) "(?i)^Turnip-Duo.*\\.zip$" else "(?i)\\.zip$")) } catch (_: Exception) { null }
    }
}
