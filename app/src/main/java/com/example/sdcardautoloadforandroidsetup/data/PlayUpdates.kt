package com.example.sdcardautoloadforandroidsetup.data

/**
 * 76y36 (owner, 12 Dec): before a run, apps installed from the Play Store that are older than the newest version RGF Setup has
 * tested are listed, with one button to open their Play Store pages so the user can tap Update. RGF can't see the store's
 * own newest version (Google gives apps no way to ask), so "behind" means older than the newest proven version only.
 * Unit-tested in Test76y36Test.
 */
object PlayUpdates {
    const val PLAY_STORE = "com.android.vending"

    data class Behind(val pkg: String, val name: String, val installed: String, val tested: String)

    /** The newest proven version when [installed] is older than it, else null (also null when either can't be read). */
    fun behind(installed: String, proven: List<String>): String? {
        val mine = Build75vRules.key(installed) ?: return null
        val newest = proven.mapNotNull { p -> Build75vRules.key(p)?.let { p to it } }
            .maxWithOrNull { a, b -> Build72cRules.compareVersionNumbers(a.second, b.second) } ?: return null
        return if (Build72cRules.compareVersionNumbers(mine, newest.second) < 0) newest.first else null
    }

    /** The Play Store page for [pkg]: the store app's own link, and the web page if no store app can open it. */
    fun storeLink(pkg: String) = "market://details?id=$pkg"
    fun webLink(pkg: String) = "https://play.google.com/store/apps/details?id=$pkg"
}
