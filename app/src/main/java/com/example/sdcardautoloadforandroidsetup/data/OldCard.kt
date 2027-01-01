package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * Owner, 26 Dec 2026 (RG 55G1): an app set up with another SD card keeps that card's games folder. After a card change ARMSX2 still
 * had F929-FA97:Roms/Ps2, and Flycast, Cemu and Redream "already had a games folder" on EFAF-3D4B, a card that wasn't inserted. A
 * games folder counts only when its storage is in the handheld; the old card's folder is kept (that card may come back).
 */
object OldCard {
    const val WORDS = "on an SD card that isn't in this handheld"

    /** Apps whose setup script adds this card's folder next to the old one, so a full Set Up runs it again after a card change. */
    val READDS: Map<String, List<String>> = mapOf("com.armsx2" to listOf("ps2"), "com.nanodata.armsx" to listOf("psx"),
        "com.flycast.emulator" to listOf("dreamcast"), "info.cemu.cemu" to listOf("wiiu"), DualScreenApps.WATERMELONU to listOf("wiiu"), "me.magnum.melonds" to listOf("nds"),
        "me.magnum.melondualds" to listOf("nds"), "org.dolphinemu.dolphinemu" to listOf("gc", "wii"), "com.rfandango.haku_x" to listOf("xbox"),
        PackExtras.DOLPHIN_CS to listOf("gc", "wii"), PackExtras.ARMSX2_NIGHTLY to listOf("ps2"))

    /** The storage id in a saved folder: a tree URI, "/storage/<id>/..." or "<id>:path". "primary" = internal. Null = can't be told. */
    fun volumeOf(folder: String): String? {
        val f = folder.trim()
        Regex("^content://com\\.android\\.externalstorage\\.documents/tree/([^%:/]+)(?:%3A|:)", RegexOption.IGNORE_CASE).find(f)?.let { return it.groupValues[1] }
        if (f.startsWith("/storage/emulated/") || f.startsWith("/sdcard")) return "primary"
        Regex("^/storage/([^/]+)").find(f)?.let { return it.groupValues[1] }
        return Regex("^([0-9A-Za-z-]+):").find(f)?.groupValues?.get(1)?.takeIf { it != "content" && it != "file" }
    }

    /** That storage is in the handheld now. */
    fun inserted(volume: String): Boolean = volume.lowercase() in setOf("primary", "home", "self") || File("/storage/$volume").exists()

    /** The full path of a saved folder (the three ways [volumeOf] reads), or null. */
    fun pathOf(folder: String): String? {
        val f = folder.trim()
        if (f.startsWith("/storage/")) return f.trimEnd('/')
        if (f.startsWith("/sdcard")) return "/storage/emulated/0" + f.removePrefix("/sdcard").trimEnd('/')
        val doc = if (!f.startsWith("content:")) f else {
            val seg = f.substringAfter("/document/", "").ifEmpty { f.substringAfter("/tree/", "").substringBefore("/document") }
            try { java.net.URLDecoder.decode(seg.replace("+", "%2B"), "UTF-8") } catch (_: Exception) { return null }
        }
        val vol = volumeOf(folder) ?: return null
        val rel = doc.substringAfter(':', "").trim('/')
        return ((if (vol == "primary") "/storage/emulated/0" else "/storage/$vol") + "/" + rel).trimEnd('/')
    }

    /** 31 Dec: its storage is in the handheld, but the folder isn't there any more (moved or renamed, by RGF Setup or on a computer). */
    fun missing(folder: String): Boolean = pathOf(folder)?.let { p ->
        val root = p.split('/').take(if (p.startsWith("/storage/emulated/")) 4 else 3).joinToString("/")
        p != root && File(root).list()?.isNotEmpty() == true && !File(p).exists()
    } == true

    /** Every one of [folders] is on a storage that isn't inserted, or is gone. False when there is none, or when one can't be told. */
    fun allGone(folders: List<String>, there: (String) -> Boolean = ::inserted): Boolean =
        folders.isNotEmpty() && folders.all { f -> volumeOf(f)?.let { !there(it) || missing(f) } == true }

    /** [folders] has one that can be used now (or can't be told: then it is left as it is). */
    fun hasUsable(folders: List<String>, there: (String) -> Boolean = ::inserted): Boolean = folders.isNotEmpty() && !allGone(folders, there)

    /** Flycast's emu.cfg and Redream's redream.cfg: "[key] = a;b" -> the folders. */
    fun listed(text: String, key: String): List<String> =
        Regex("(?m)^" + Regex.escape(key) + "[ \\t]*=[ \\t]*(.*)$").find(text)?.groupValues?.get(1).orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }

    /** Cemu's settings.xml: the <Entry> rows of <GamePaths>. */
    fun cemuPaths(xml: String): List<String> =
        Regex("<GamePaths>([\\s\\S]*?)</GamePaths>").find(xml)?.groupValues?.get(1).orEmpty()
            .let { b -> Regex("<Entry>\\s*([^<]*?)\\s*</Entry>").findAll(b).map { it.groupValues[1] }.filter { it.isNotEmpty() }.toList() }

    /** What to do when the app's own folder page can't be worked by RGF Setup ("then run Set Up again" = info and a To do line). */
    fun byHand(app: String, how: String): String = "$app still uses a games folder $WORDS: in $app, $how, then run Set Up again"
}
