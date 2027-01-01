package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test

/** 30 Dec 2026 (RG 47G1): "Droiddeck: no APK link on https://gitlab.com/droiddeck/DroidDeck". It moved to GitLab. */
class GitLabTest {
    private val d = AppDownloader()
    private fun link(tag: String, file: String) = """{"name":"$file","url":"https://gitlab.com/api/v4/projects/1/packages/generic/release-files/$tag/$file","direct_asset_url":"https://gitlab.com/droiddeck/DroidDeck/-/releases/$tag/downloads/$file"}"""
    private fun rel(tag: String, at: String, files: List<String>, soon: Boolean = false) =
        """{"tag_name":"$tag","released_at":"$at","upcoming_release":$soon,"assets":{"links":[${files.joinToString(",") { link(tag, it) }}]}}"""
    // The files of its real releases, read 30 Dec 2026.
    private fun files(v: String) = listOf("SHA256SUMS.txt", "DroidDeck-$v-ludashi.apk", "DroidDeck-$v-antutu.apk", "DroidDeck-$v-pubg.apk", "DroidDeck-$v.apk")
    private val old = rel("0.9.0", "2026-12-28T22:38:08.197Z", files("0.9.0"))
    private val new = rel("0.9.1", "2026-12-29T00:16:59.592Z", files("0.9.1"))
    private fun best(json: String, filter: String = "", invert: Boolean = false, fallback: Boolean = true) =
        d.gitLabApk(json, filter, invert, fallback) { d.pickBest(it, cpu = null) }

    @Test fun theNewestPlainApkIsTaken() {
        val r = best("[$old,$new]")!!
        assertEquals(listOf("0.9.1", "DroidDeck-0.9.1.apk", "https://gitlab.com/droiddeck/DroidDeck/-/releases/0.9.1/downloads/DroidDeck-0.9.1.apk"), r.toList())
    }

    @Test fun anUpcomingOrEmptyReleaseIsPassedOver() {
        assertEquals("0.9.1", best("[${rel("1.0", "2027-01-09T00:00:00Z", files("1.0"), soon = true)},$new]")!!.first)
        val empty = rel("0.9.2", "2026-12-30T00:00:00Z", listOf("SHA256SUMS.txt"))
        assertEquals("0.9.1", best("[$empty,$new]")!!.first)
        assertNull(best("[$empty,$new]", fallback = false))
        assertNull(best("[]"))
    }

    @Test fun theListsOwnFileFilterCounts() {
        assertEquals("DroidDeck-0.9.1-pubg.apk", best("[$new]", filter = "pubg")!!.second)
        assertEquals("DroidDeck-0.9.1.apk", best("[$new]", filter = "pubg|antutu|ludashi", invert = true)!!.second)
    }

    @Test fun projectOfALink() {
        assertEquals("droiddeck/DroidDeck", d.gitLabProject("https://gitlab.com/droiddeck/DroidDeck"))
        assertEquals("a/b/c", d.gitLabProject("https://gitlab.com/a/b/c/-/releases"))
        assertNull(d.gitLabProject("https://gitlab.com/droiddeck"))
        assertNull(d.gitLabProject("https://github.com/a/b"))
    }

    @Test fun theBuiltInListPointsAtIt() {
        val a = d.parseApps(java.io.File("src/main/assets/golden-card-obtainium.json").readText()).first { it.id == "com.droiddeck.launcher" }
        assertEquals("GitLab", a.source); assertEquals("droiddeck/DroidDeck", d.gitLabProject(a.url))
    }
}
