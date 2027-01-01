package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * 31 Dec 2026 (owner: "an apps folder that all the emulators and apps store their folders in rather than on the root of the SD card"):
 * a data folder RGF Setup makes for an app goes in "Apps" on the card (Apps/Azahar, Apps/PSP ...). One that is already at the top of the
 * card stays there and is used as before: it holds saves, and other handhelds may use the same card. Android's own folders, RetroArch's
 * settings, AutoSetup and folders the apps make by themselves are not RGF Setup's to place.
 */
object AppHome {
    const val NAME = "Apps"

    /** At the card's top: it is there already, or this isn't a card (internal storage), or GammaOS (its own files name the top folders). */
    private fun atTop(card: String, name: String): Boolean =
        card.isBlank() || RomFolders.isInternal(card) || (try { GammaOs.isGammaOs } catch (_: Throwable) { false }) || File(card, name).isDirectory

    /** [name]'s folder below the card's top, as folder names (what the folder picker is walked through). */
    fun rel(card: String, name: String): List<String> = if (atTop(card, name)) listOf(name) else listOf(NAME, name)

    fun dir(card: String, name: String): File = File(card, rel(card, name).joinToString("/"))
    fun dir(card: File, name: String): File = dir(card.path, name)
}
