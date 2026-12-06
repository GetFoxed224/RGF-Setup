package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75v (RG405V proving run, 4 Dec): handhelds ship OLD copies of some emulators (Anbernic's DuckStation 0.1-4196, NetherSX2 1.4-2953,
 * Dolphin 5.0-17269, PPSSPP 1.11.3). Their screens differ from what the scripts were tested on, so their controls steps stopped.
 * An app that is older than every proven version is updated in place (`pm install -r`: its data stays, nothing is uninstalled).
 * The update is MainViewModel.updateOne (same signer only; another key leaves the old copy with a plain line).
 * Unit-tested in Build75vTest.
 */
object Build75vRules {

    /** "0.1-4196" -> [0, 1, 4196]; "v1.4-2953" -> [1, 4, 2953]; "5.0-17269" -> [5, 0, 17269]; "2609b" -> [2609]; unreadable -> null. */
    fun key(v: String): List<Int>? {
        val m = Regex("^v?(\\d+(?:\\.\\d+)*)(?:-(\\d+))?").find(v.trim().lowercase()) ?: return null
        val nums = m.groupValues[1].split('.').mapNotNull { it.toIntOrNull() }
        return nums + listOfNotNull(m.groupValues[2].toIntOrNull())
    }

    /** True when the installed copy is older than every proven version and is not a system app (so it is updated, never uninstalled). */
    fun staleStock(installedVersion: String, proven: List<String>, systemApp: Boolean): Boolean {
        if (systemApp) return false
        val mine = key(installedVersion) ?: return false
        val known = proven.mapNotNull { key(it) }
        return known.isNotEmpty() && known.all { Build72cRules.compareVersionNumbers(mine, it) < 0 }
    }

    /** The storage chip ARMSX3's firmware browser shows for the card: "Internal" for internal storage, else the card's volume folder name ("F929-FA97"). */
    fun storageChip(cardRoot: String, internal: Boolean): String =
        if (internal) "Internal" else cardRoot.trimEnd('/').substringAfterLast('/')
}
