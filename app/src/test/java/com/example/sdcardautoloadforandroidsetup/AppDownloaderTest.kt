package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import org.junit.Assert.assertEquals
import org.junit.Test

/** The releases-page fallback (owner, 27 Nov: for every GitHub app when the API's hourly limit is used up). */
class AppDownloaderTest {
    // Shape of github.com/<repo>/releases (checked 27 Nov on RJNY/Obtainium-Emulation-Pack): each release's title link is
    // "Link--primary"; release notes also link older tags ("click here"), which must not change the order.
    private val page = """
        <a href="/RJNY/Obtainium-Emulation-Pack/releases/tag/v8.0.1" data-view-component="true" class="Link--primary Link">v8.0.1</a>
        <p>Older list: <a href="/RJNY/Obtainium-Emulation-Pack/releases/tag/v7.16.0">click here</a></p>
        <a href="/RJNY/Obtainium-Emulation-Pack/releases/tag/v8.0.0" data-view-component="true" class="Link--primary Link">v8.0.0 &amp; more</a>
        <a href="/RJNY/Obtainium-Emulation-Pack/releases/tag/v7.19.0" data-view-component="true" class="Link--primary Link">v7.19.0</a>
        <a href="/RJNY/Obtainium-Emulation-Pack/releases/tag/v7.16.0" data-view-component="true" class="Link--primary Link">v7.16.0</a>
    """.trimIndent()

    @Test fun releasesInPageOrderByTitleLinks() {
        val r = AppDownloader().releasesIn(page, "RJNY/Obtainium-Emulation-Pack")
        assertEquals(listOf("v8.0.1", "v8.0.0", "v7.19.0", "v7.16.0"), r.map { it.first })
        assertEquals("v8.0.0 & more", r[1].second)
    }

    @Test fun plusInTagKept() {
        val html = """<a href="/x/y/releases/tag/v0.6.6+1c45825e5.11658" class="Link--primary Link">v0.6.6</a>"""
        assertEquals("v0.6.6+1c45825e5.11658", AppDownloader().releasesIn(html, "x/y").first().first)
    }
}
