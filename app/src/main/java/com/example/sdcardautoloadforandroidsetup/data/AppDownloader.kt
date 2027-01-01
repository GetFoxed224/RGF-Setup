package com.example.sdcardautoloadforandroidsetup.data

import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** One app from an Obtainium import file. */
data class ObtainiumApp(
    val id: String,
    val name: String,
    val url: String,
    val source: String,
    val settings: JSONObject,
    val raw: JSONObject
)

/** Where to download an app's newest APK from. */
data class ResolvedApk(val app: ObtainiumApp, val url: String, val fileName: String, val version: String)

/**
 * "Set up from scratch": downloads the newest release of each app straight from its source,
 * using the same Obtainium import file the user would otherwise import by hand.
 *
 * Sources handled: GitHub releases (most apps) and Obtainium's "HTML" source (a web page whose
 * links are filtered by regex, optionally through intermediate pages) for Dolphin, DuckStation,
 * Eden, PPSSPP and RetroArch.
 */
class AppDownloader {

    companion object {
        const val PACK_REPO = "RJNY/Obtainium-Emulation-Pack"
        const val OBTAINIUM_REPO = "ImranR98/Obtainium"
        const val OBTAINIUM_PACKAGE = "dev.imranr.obtainium"
        private const val UA = "Obtainium/1.0"
        private val ARM64 = Regex("(?i)arm64|aarch64|v8a")
        private val OTHER_ARCH = Regex("(?i)x86|armeabi|armv7|arm32|i686|mips")
        /** Special builds (benchmark spoofing, old devices, companions); skipped when a plain build exists. */
        private val VARIANT = Regex("(?i)antutu|ludashi|pubg|legacy|companion|storageaccess|fdroid")
        /** Builds the owner prefers when a release offers them (NetherSX2 "Classic" 3668, per Retro Game Corps). */
        private val PREFERRED = Regex("(?i)classic")
        private val SDK_TAG = Regex("(?i)sdk(\\d{2})")
        /** A build's ARM level from its file name: "armv8.2" = 82, "armv8.0"/"armv8" = 80, "armv9" = 90 (ARMSX2/ARMSX3 name them so). */
        // "armv8.2", "armv8.0", "armv9"; not "armv8a"/"armv8-a" (architecture names, not a CPU level: Fable review 1).
        private val CPU_TAG = Regex("(?i)armv([89])(?:\\.(\\d)(?!\\d)|(?![\\da-z-]))")

        internal fun cpuNeed(name: String): Int? = CPU_TAG.find(name)?.let { m ->
            m.groupValues[1].toInt() * 10 + (m.groupValues[2].toIntOrNull() ?: 0)
        }

        /**
         * This handheld's ARM level from the kernel's feature list: no "atomics" (LSE) = ARMv8.0 (Snapdragon 665 on the Duo Lite,
         * 1 Dec: ARMSX2's armv8.2 build stopped with "This APK uses LSE atomics (ARMv8.1), which this device's processor does not
         * have"); atomics = 8.1; plus dot product / half precision / dcpop = 8.2; plus sve2 = 9.
         */
        internal fun cpuLevelOf(features: Set<String>): Int = when {
            "atomics" !in features -> 80
            "sve2" in features -> 90
            features.any { it in setOf("asimddp", "asimdhp", "fphp", "dcpop") } -> 82
            else -> 81
        }

        /** This handheld's level, or null if /proc/cpuinfo can't be read (then nothing is filtered by it). */
        val cpuLevel: Int? by lazy {
            try {
                val f = File("/proc/cpuinfo").readLines().filter { it.trim().startsWith("Features", ignoreCase = true) }
                    .flatMap { it.substringAfter(':').trim().split(Regex("\\s+")) }.toSet()
                if (f.isEmpty()) null else cpuLevelOf(f)
            } catch (_: Exception) { null }
        }

        fun levelName(level: Int) = "ARMv${level / 10}.${level % 10}"
    }

    /** Every build of the app needs a newer processor than this handheld's (ARMSX3 on an ARMv8.0 chip: its oldest build is armv8.1). */
    class CpuTooOld(need: Int, have: Int) : IllegalStateException(
        "every build of it needs an ${levelName(need)} processor or newer, and this handheld's is ${levelName(have)}, so it can't run here")

    // ---------------- the app list ----------------

    /** The file name of the pack last downloaded by [fetchLatestPack] (e.g. obtainium-emulation-pack-v8.0.1.json). */
    @Volatile var lastPackName: String? = null

    /** Downloads the newest Emulation Pack JSON from its GitHub release, or null if offline/failed. */
    fun fetchLatestPack(log: (String, Boolean) -> Unit): String? = try {
        val (name, url) = try {
            val rel = JSONObject(get("https://api.github.com/repos/$PACK_REPO/releases/latest", api = true))
            val asset = rel.getJSONArray("assets").objects()
                .firstOrNull { it.getString("name").endsWith(".json", ignoreCase = true) }
                ?: throw IllegalStateException("no .json in release ${rel.optString("tag_name")}")
            asset.getString("name") to asset.getString("browser_download_url")
        } catch (_: Exception) {
            // Limit used up or the API answered with an error: the release web pages (owner, 27 Nov: for every GitHub download).
            val (_, link) = latestAssetViaWeb(PACK_REPO, Regex("(?i)\\.json$"))
            link.substringAfterLast('/') to link
        }
        val text = get(url)
        lastPackName = name
        log("Got the newest app list: $name", false)
        text
    } catch (e: Exception) {
        log("Couldn't get the newest app list (${e.localizedMessage}); using the saved copy", true)
        null
    }

    fun parseApps(text: String): List<ObtainiumApp> =
        // Build 72c item 1: an older card list holds bare {"id": pkg} entries (own-APK apps): passed over, never a parse failure.
        JSONObject(text).optJSONArray("apps").objects().filter { it.optString("id").isNotBlank() && it.optString("url").isNotBlank() }.map { a ->
            // 76y99zu: a free Play Store app (DuckStation) has no download link, whatever an older list on the card says.
            a.put("id", PackExtras.realId(a.getString("id")))
            val fromPlay = a.getString("id") in OwnApps.PLAY_FREE
            ObtainiumApp(
                id = a.getString("id"),
                name = a.optString("name", a.getString("id")),
                url = if (fromPlay) PlayUpdates.webLink(a.getString("id")) else a.getString("url"),
                source = if (fromPlay) "LOCAL" else a.optString("overrideSource", if (a.getString("url").contains("github.com")) "GitHub" else "HTML"),
                settings = if (fromPlay) JSONObject().put("about", OwnApps.PLAY_FREE_ABOUT)
                    else try { JSONObject(a.optString("additionalSettings", "{}")) } catch (_: Exception) { JSONObject() },
                raw = a
            )
        }

    /**
     * The apps to set up: every app in [keptText] (the card's golden list), using the newest
     * entry for it from [packText] when the pack still has it.
     */
    fun selectApps(keptText: String, packText: String?): List<ObtainiumApp> {
        val kept = parseApps(keptText)
        val latest = packText?.let { t -> try { parseApps(t).associateBy { it.id } } catch (_: Exception) { null } }.orEmpty()
        return kept.map { latest[it.id] ?: it }
    }

    /** An Obtainium import file holding just [apps], for the user to import into Obtainium for updates. */
    /**
     * Obtainium then shows the apps grouped as Emulator, Frontend..., each A to Z: its list settings come
     * from Golden Card's own file, and front ends the pack files under emulators (NeoStation) are corrected.
     */
    fun importFileFor(bundled: String, frontEnds: Set<String>, apps: List<ObtainiumApp>): String {
        val list = JSONArray()
        apps.forEach { a ->
            val raw = JSONObject(a.raw.toString())
            // Build 72c item 1: a bare {"id": pkg} entry (paid / own-APK apps) makes Obtainium 1.7.5 refuse the whole file.
            if (!Build72cRules.importable(raw) || a.id in OwnApps.PLAY_FREE) return@forEach
            if (a.id in frontEnds) raw.put("categories", JSONArray().put("Frontend"))
            list.put(raw)
        }
        val out = JSONObject().put("apps", list)
        try {
            JSONObject(bundled).optJSONObject("settings")?.let { s ->
                out.put("settings", s.put("sortColumn", 1).put("sortOrder", 0).put("buryNonInstalled", false)) // by name, A to Z
            }
        } catch (_: Exception) {}
        return out.toString(1)
    }

    /**
     * An app from a link the user pasted, like Obtainium's "Add app": a GitHub repo (any page in it)
     * or a web page that links to an .apk. The id is a placeholder until the APK is downloaded and
     * its package name is known.
     */
    fun fromLink(link: String): ObtainiumApp {
        val url = link.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        val gh = Regex("(?i)^https?://(?:www\\.)?github\\.com/([^/\\s]+)/([^/\\s#?]+)").find(url)
        val (cleanUrl, name, author, source) = if (gh != null) {
            val (owner, repo) = gh.destructured
            val r = repo.removeSuffix(".git")
            listOf("https://github.com/$owner/$r", r, owner, "GitHub")
        } else {
            val host = URL(url).host.removePrefix("www.")
            listOf(url, host, host, "HTML")
        }
        val raw = JSONObject()
            .put("id", "link:$cleanUrl")
            .put("url", cleanUrl)
            .put("author", author)
            .put("name", name)
            .put("additionalSettings", JSONObject().put("autoApkFilterByArch", true).toString())
            .put("categories", JSONArray().put("Emulator"))
            .put("overrideSource", source)
        return ObtainiumApp("link:$cleanUrl", name, cleanUrl, source, JSONObject(), raw)
    }

    fun obtainiumItself(): ObtainiumApp = ObtainiumApp(
        id = OBTAINIUM_PACKAGE, name = "Obtainium", url = "https://github.com/$OBTAINIUM_REPO",
        source = "GitHub", settings = JSONObject(), raw = JSONObject()
    )

    // ---------------- finding the newest APK ----------------

    fun resolve(app: ObtainiumApp): ResolvedApk =
        if (app.source.equals("GitHub", ignoreCase = true)) resolveGitHub(app)
        else if (app.source.equals("GitLab", ignoreCase = true) || app.url.startsWith("https://gitlab.com/", true)) resolveGitLab(app)
        else resolveHtml(app)

    /** 30 Dec 2026: DroidDeck moved to GitLab, whose project page lists no APK. Its releases are read from GitLab's public list instead. */
    private fun resolveGitLab(app: ObtainiumApp): ResolvedApk {
        val path = gitLabProject(app.url) ?: throw IllegalStateException("no GitLab project in ${app.url}")
        val listing = getPage("https://gitlab.com/api/v4/projects/" + java.net.URLEncoder.encode(path, "UTF-8") + "/releases?per_page=20").first
        val s = app.settings
        val (tag, name, url) = gitLabApk(listing, s.optString("apkFilterRegEx"), s.optBoolean("invertAPKFilter", false), s.optBoolean("fallbackToOlderReleases", true)) { pickBest(it) }
            ?: throw IllegalStateException("no APK in its recent GitLab releases")
        return ResolvedApk(app, url, name, tag)
    }

    /** "group/project" (sub-groups too) of a gitlab.com link, without GitLab's own "/-/..." pages. */
    internal fun gitLabProject(url: String): String? =
        Regex("(?i)^https?://(?:www\\.)?gitlab\\.com/([^?#]+)").find(url.trim())?.groupValues?.get(1)?.substringBefore("/-/")?.trim('/')
            ?.removeSuffix(".git")?.takeIf { it.contains('/') }

    /** (tag, file name, link) of the newest release in GitLab's answer that has an APK; upcoming releases are passed over. */
    internal fun gitLabApk(listing: String, filter: String, invert: Boolean, fallback: Boolean, pick: (List<String>) -> String): Triple<String, String, String>? {
        val re = filter.takeIf { it.isNotEmpty() }?.let { Regex(it) }
        val releases = JSONArray(listing).objects().filter { !it.optBoolean("upcoming_release") }.sortedByDescending { it.optString("released_at") }
        for (rel in releases) {
            val files = rel.optJSONObject("assets")?.optJSONArray("links").objects().mapNotNull { l ->
                val link = l.optString("direct_asset_url").ifBlank { l.optString("url") }
                val file = l.optString("name").takeIf { it.endsWith(".apk", true) } ?: link.substringBefore('?').substringAfterLast('/')
                if (link.startsWith("https://") && file.endsWith(".apk", true) && (re == null || re.containsMatchIn(file) != invert)) file to link else null
            }
            if (files.isEmpty()) { if (fallback) continue else return null }
            val name = pick(files.map { it.first })
            return Triple(rel.optString("tag_name"), name, files.first { it.first == name }.second)
        }
        return null
    }

    private fun resolveGitHub(app: ObtainiumApp): ResolvedApk {
        val s = app.settings
        val repo = app.url.removePrefix("https://github.com/").removePrefix("http://github.com/").trim('/')
        val includePre = s.optBoolean("includePrereleases", false)
        val fallback = s.optBoolean("fallbackToOlderReleases", true)
        val titleRe = s.optString("filterReleaseTitlesByRegEx").takeIf { it.isNotEmpty() }?.let { Regex(it) }
        val apkRe = s.optString("apkFilterRegEx").takeIf { it.isNotEmpty() }?.let { Regex(it) }
        val invert = s.optBoolean("invertAPKFilter", false)
        fun keep(name: String) = name.endsWith(".apk", ignoreCase = true) &&
            (apkRe == null || apkRe.containsMatchIn(name) != invert)

        val api = "https://api.github.com/repos/$repo/releases?per_page=30"
        val listing = try {
            try { get(api, api = true) } catch (e: RateLimited) { throw e } catch (_: Exception) { Thread.sleep(3_000); get(api, api = true) }
        } catch (first: Exception) {
            // Its API limit is used up (60 an hour), or it answered with an error twice (X360 Mobile, 404 once, 25 Nov): read the latest release's web page instead
            // (not counted against the limit; newest full release only).
            // It can't be told which releases the app's own rules would leave out.
            // Owner, 27 Nov: the web pages are the fallback for EVERY GitHub app (pre-releases, title filters and plain ones alike).
            // Limit used up on an app that takes pre-releases (Emulnk, Duo 27 Nov): the newest release on its releases page.
            // A title filter is matched against each release's title on the releases page (else its tag).
            val tags = try {
                val page = if (includePre || titleRe != null || fallback) try { releasesViaWeb(repo) } catch (e: Exception) { if (includePre || titleRe != null) throw e else emptyList() } else emptyList()
                val listed = page.filter { (tag, title) -> titleRe == null || titleRe.containsMatchIn(title.ifBlank { tag }) }.map { it.first }
                if (includePre || titleRe != null) listed
                // Full releases only: the latest one first; the page's others (may hold pre-releases) only when it has no APK.
                else (listOf(latestTagViaWeb(repo)) + listed).distinct()
            } catch (e: Exception) {
                // HTTP 451 (taken down for legal reasons) or 404: the project is gone from GitHub (Citron Neo, 27 Nov), not a limit.
                val m = e.message.orEmpty()
                if (m == "HTTP 451" || m == "HTTP 404") throw IllegalStateException(
                    if (m == "HTTP 451") "its GitHub project was taken down: install it from your own APK" else "its GitHub page has no release now (removed, moved or pre-releases only): install it from your own APK")
                throw first
            }
            // A rolling release (melonDS Nightly's "nightly-release": old publish date, file rebuilt) is not first on the page, so
            // with pre-releases a usual rolling tag on the page comes first, then the page's releases in order until one has a matching APK
            // (RG557 test 57: the first one was the stable 2.0.1, with no "nightly" APK, so it said "no APK").
            val rolling = includePre && s.optBoolean("useLatestAssetDateAsReleaseDate", false)
            val tries = ((if (rolling) ROLLING_TAGS.filter { it in tags } else emptyList()) + tags).distinct().take(12)
            for (tag in tries) {
                val links = try { assetLinksViaWeb(repo, tag).filter { keep(it.substringAfterLast('/')) } } catch (_: Exception) { emptyList() }
                if (links.isEmpty()) { if (fallback || includePre) continue else break }
                val name = pickBest(links.map { it.substringAfterLast('/') })
                return ResolvedApk(app, links.first { it.endsWith("/$name") }, name, tag)
            }
            throw IllegalStateException("no APK in its latest GitHub release")
        }
        val releases = JSONArray(listing).objects()
            .filter { !it.optBoolean("draft") && (includePre || !it.optBoolean("prerelease")) }
            .filter { r -> titleRe == null || titleRe.containsMatchIn(r.optString("name")) }
            // Obtainium's "use the latest file's date as the release date": a rolling release (melonDS "nightly-release") keeps its old
            // publish date while its file is rebuilt, so the newest file's date decides which release is newest.
            .sortedByDescending { r ->
                if (!s.optBoolean("useLatestAssetDateAsReleaseDate", false)) r.optString("published_at")
                else r.getJSONArray("assets").objects().filter { keep(it.getString("name")) }.maxOfOrNull { it.optString("updated_at") } ?: r.optString("published_at")
            }

        for (rel in releases) {
            val assets = rel.getJSONArray("assets").objects().filter { keep(it.getString("name")) }
            if (assets.isEmpty()) { if (fallback) continue else break }
            val name = pickBest(assets.map { it.getString("name") })
            val asset = assets.first { it.getString("name") == name }
            return ResolvedApk(app, asset.getString("browser_download_url"), name, rel.optString("tag_name"))
        }
        throw IllegalStateException("no APK in its recent GitHub releases")
    }

    private fun resolveHtml(app: ObtainiumApp): ResolvedApk {
        val s = app.settings
        var pageUrl = app.url
        s.optJSONArray("intermediateLink").objects().forEach { step ->
            val (html, finalUrl) = getPage(pageUrl)
            val re = Regex(step.getString("customLinkFilterRegex"))
            var links = extractLinks(html, finalUrl, outsideTags = false).filter { re.containsMatchIn(it) }
            if (!step.optBoolean("skipSort")) links = links.sortedWith(NaturalOrder)
            pageUrl = links.lastOrNull() ?: throw IllegalStateException("no link matching ${re.pattern} on $finalUrl")
        }
        val (html, finalUrl) = getPage(pageUrl)
        val re = Regex(s.optString("customLinkFilterRegex").ifEmpty { "(?i)\\.apk$" })
        fun matching(outside: Boolean) = extractLinks(html, finalUrl, outside).filter { re.containsMatchIn(it) }
        // Some pages (Dolphin, Eden's release.json) list their APKs as plain text, not <a> links.
        var links = matching(s.optBoolean("matchLinksOutsideATags")).ifEmpty { matching(true) }
        if (!s.optBoolean("skipSort")) {
            links = if (s.optBoolean("sortByLastLinkSegment")) links.sortedWith(compareBy(NaturalOrder) { it.substringAfterLast('/') })
            else links.sortedWith(NaturalOrder)
        }
        if (links.isEmpty()) throw IllegalStateException("no APK link on $finalUrl")
        // Newest is last after sorting; narrow to this handheld's build among the newest ones.
        val newest = links.last()
        val names = links.map { it.substringAfterLast('/') }
        val best = pickBest(names.filter { it.isNotEmpty() }, preferLast = true)
        val url = links.lastOrNull { it.substringAfterLast('/') == best } ?: newest
        return ResolvedApk(app, url, url.substringAfterLast('/').substringBefore('?'), "")
    }

    /** Picks the APK for this handheld: arm64 build, plain (not a special variant), best Android version match. */
    // GammaOS fork: the processor-level filter only on GammaOS (owner: GammaOS changes only where GammaOS is detected).
    internal fun pickBest(names: List<String>, preferLast: Boolean = false, cpu: Int? = if (GammaOs.isGammaOs) cpuLevel else null): String {
        var c = names
        // Builds named by ARM level (ARMSX2 2.9.7: three armv8.2 builds and "legacy-armv8.0-sdk26"): only the ones this processor
        // can run, the highest of those. "legacy" then isn't dropped as a special variant: the VARIANT filter below falls back to it.
        if (cpu != null && c.any { cpuNeed(it) != null }) {
            val fit = c.filter { (cpuNeed(it) ?: 80) <= cpu }
            if (fit.isEmpty()) throw CpuTooOld(c.mapNotNull { cpuNeed(it) }.min(), cpu)
            val top = fit.mapNotNull { cpuNeed(it) }.maxOrNull()
            c = if (top == null) fit else fit.filter { cpuNeed(it) == top }
        }
        val arm = c.filter { ARM64.containsMatchIn(it) }
        c = if (arm.isNotEmpty()) arm else c.filter { !OTHER_ARCH.containsMatchIn(it) }.ifEmpty { c }
        c = c.filter { !VARIANT.containsMatchIn(it) }.ifEmpty { c }
        c = c.filter { PREFERRED.containsMatchIn(it) }.ifEmpty { c }
        val withSdk = c.mapNotNull { n -> SDK_TAG.find(n)?.groupValues?.get(1)?.toIntOrNull()?.let { n to it } }
        if (withSdk.size == c.size && c.size > 1) {
            val fits = withSdk.filter { it.second <= Build.VERSION.SDK_INT }
            c = listOf((fits.maxByOrNull { it.second } ?: withSdk.minBy { it.second }).first)
        }
        return if (preferLast) c.last() else c.first()
    }

    // ---------------- downloading ----------------

    /** Downloads [url] to [dest] (through a .part file). [progress] gets (bytesDone, bytesTotal or -1). */
    fun download(url: String, dest: File, progress: (Long, Long) -> Unit) {
        val part = File(dest.parentFile, dest.name + ".part")
        val conn = open(url, api = false)
        try {
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(256 * 1024)
                    var done = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done - lastReport > 2 * 1024 * 1024) { progress(done, total); lastReport = done }
                    }
                    progress(done, total)
                }
            }
            if (total > 0 && part.length() != total) throw IllegalStateException("download incomplete")
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw IllegalStateException("couldn't save ${dest.name}")
        } finally {
            conn.disconnect()
            if (part.exists()) part.delete()
        }
    }

    /** The size [url] would download, or -1 if the server doesn't say. */
    fun remoteSize(url: String): Long {
        val conn = open(url, api = false)
        return try { conn.contentLengthLong } finally { conn.disconnect() }
    }

    /**
     * Opens [url] and hands its body to [block] with the size the server gave (-1 if none), so a big zip can be unpacked
     * while it downloads (nothing kept on disk but what is unpacked). The connection is closed afterwards.
     */
    fun <T> stream(url: String, block: (java.io.InputStream, Long) -> T): T {
        val conn = open(url, api = false)
        try { return conn.inputStream.use { block(it, conn.contentLengthLong) } } finally { conn.disconnect() }
    }

    /** [download], tried up to three times; [onBytes] gets each newly downloaded amount. */
    fun downloadWithRetry(url: String, dest: File, onBytes: (Long) -> Unit = {}) {
        for (attempt in 1..3) {
            var seen = 0L
            try {
                download(url, dest) { done, _ -> onBytes(done - seen); seen = done }
                return
            } catch (e: Exception) {
                if (attempt == 3 || Thread.currentThread().isInterrupted) throw e
                onBytes(-seen)
                Thread.sleep(1_500L * attempt)
            }
        }
    }

    // ---------------- GitHub without the API ----------------

    class RateLimited : IllegalStateException("GitHub's hourly limit reached")

    /** The tag of a repo's latest release, from where github.com/<repo>/releases/latest redirects to. */
    private fun latestTagViaWeb(repo: String): String {
        val (_, finalUrl) = getPage("https://github.com/$repo/releases/latest")
        val tag = finalUrl.substringAfter("/releases/tag/", "").substringBefore('?')
        if (tag.isEmpty()) throw IllegalStateException("no GitHub release found")
        // A "+" in a tag is a plus (X360 Mobile "v0.6.6+1c45825e5.11658"): URLDecoder would make it a space, and its download page 404s.
        return java.net.URLDecoder.decode(tag.replace("+", "%2B"), "UTF-8")
    }

    /** The latest release tag of [repo] (web page, no API limit). */
    fun latestTag(repo: String): String = latestTagViaWeb(repo)

    /** A plain text file (raw.githubusercontent.com and the like). */
    fun fetchText(url: String): String = get(url)

    /** Every release tag on github.com/<repo>/releases (pre-releases too), in the page's order. */
    private fun newestTagsViaWeb(repo: String): List<String> = releasesViaWeb(repo).map { it.first }

    /** (tag, title) of each release on github.com/<repo>/releases, in the page's order; the title is blank when the link has none. */
    internal fun releasesViaWeb(repo: String): List<Pair<String, String>> = releasesIn(getPage("https://github.com/$repo/releases").first, repo)

    internal fun releasesIn(html: String, repo: String): List<Pair<String, String>> {
        val out = LinkedHashMap<String, String>()
        // Each release's own title link is "Link--primary" (checked 27 Nov); release notes also link older tags ("click here"),
        // which would put them out of order, so only the title links when there are any.
        val all = Regex("/" + Regex.escape(repo) + "/releases/tag/([^\"?#]+)\"([^>]*)>([^<]*)", RegexOption.IGNORE_CASE).findAll(html).toList()
        all.filter { it.groupValues[2].contains("Link--primary") }.ifEmpty { all }.forEach { m ->
            val tag = java.net.URLDecoder.decode(m.groupValues[1].replace("+", "%2B"), "UTF-8")
            val title = m.groupValues[3].replace("&amp;", "&").trim()
            if (out[tag].isNullOrBlank()) out[tag] = title
        }
        if (out.isEmpty()) throw IllegalStateException("no GitHub release found")
        return out.toList()
    }

    /**
     * The newest release file of [repo] whose name matches [file], without the API (its hourly limit, 60 an hour, is shared by
     * every app on this network): the latest release first, then the releases page in order. (tag, download link) or an exception.
     */
    fun latestAssetViaWeb(repo: String, file: Regex): Pair<String, String> {
        val tags = (listOf(latestTagViaWeb(repo)) + (try { newestTagsViaWeb(repo) } catch (_: Exception) { emptyList() })).distinct().take(8)
        for (tag in tags) {
            val link = try { assetLinksViaWeb(repo, tag).firstOrNull { file.containsMatchIn(it.substringAfterLast('/')) } } catch (_: Exception) { null }
            if (link != null) return tag to link
        }
        throw IllegalStateException("no matching file in its GitHub releases")
    }

    /** Tags rolling releases often use (rebuilt in place, so not first on the releases page). */
    private val ROLLING_TAGS = listOf("nightly-release", "nightly", "continuous", "latest")


    /** Download links of a release's files, from its "expanded assets" web page. */
    private fun assetLinksViaWeb(repo: String, tag: String): List<String> {
        val base = "https://github.com/$repo/releases/expanded_assets/" + java.net.URLEncoder.encode(tag, "UTF-8").replace("+", "%20")
        val (html, finalUrl) = getPage(base)
        return extractLinks(html, finalUrl, outsideTags = false).filter { it.contains("/releases/download/") }
    }

    // ---------------- HTTP ----------------

    private fun open(url: String, api: Boolean): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("User-Agent", if (api) "GoldenCardSetup" else UA)
        if (api) conn.setRequestProperty("Accept", "application/vnd.github+json")
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            if (api && (code == 403 || code == 429)) throw RateLimited()
            throw IllegalStateException("HTTP $code")
        }
        return conn
    }

    private fun get(url: String, api: Boolean = false): String = getPage(url, api).first

    private fun getPage(url: String, api: Boolean = false): Pair<String, String> {
        val conn = open(url, api)
        return try {
            conn.inputStream.bufferedReader().use { it.readText() } to conn.url.toString()
        } finally {
            conn.disconnect()
        }
    }

    private fun extractLinks(html: String, base: String, outsideTags: Boolean): List<String> {
        val out = LinkedHashSet<String>()
        Regex("(?i)href\\s*=\\s*[\"']([^\"']+)[\"']").findAll(html).forEach { m ->
            try { out += URL(URL(base), m.groupValues[1].replace("&amp;", "&")).toString() } catch (_: Exception) {}
        }
        if (outsideTags) Regex("https?://[^\\s\"'<>\\\\]+").findAll(html).forEach { out += it.value }
        return out.toList()
    }

    /** Sorts "1.9.0" before "1.22.2". */
    private object NaturalOrder : Comparator<String> {
        private val chunk = Regex("\\d+|\\D+")
        override fun compare(a: String, b: String): Int {
            val x = chunk.findAll(a).map { it.value }.toList()
            val y = chunk.findAll(b).map { it.value }.toList()
            for (i in 0 until minOf(x.size, y.size)) {
                val p = x[i]; val q = y[i]
                val c = if (p[0].isDigit() && q[0].isDigit()) {
                    p.trimStart('0').length.compareTo(q.trimStart('0').length).takeIf { it != 0 }
                        ?: p.trimStart('0').compareTo(q.trimStart('0'))
                } else p.compareTo(q)
                if (c != 0) return c
            }
            return x.size.compareTo(y.size)
        }
    }
}

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
