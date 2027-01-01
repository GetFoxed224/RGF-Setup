package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.OldCard
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 26 Dec 2026: the new folder messages, as the code builds them, are found by ui/Phrases (values/strings.xml rt_*) in all 9 languages. */
class FolderPhrasesTest {
    private fun strings(dir: String): Map<String, String> = Regex("<string name=\"([a-z0-9_]+)\">([\\s\\S]*?)</string>")
        .findAll(File("src/main/res/$dir/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2].replace("\\'", "'").replace("\\\"", "\"").replace("&gt;", ">").replace("&lt;", "<").replace("&amp;", "&") }
    private val slot = Regex("%\\d+\\\$s")
    private val en = strings("values")
    private fun key(text: String): String? = en.entries.filter { it.key.startsWith("rt_") }.sortedByDescending { it.value.replace(slot, "").length }
        .firstOrNull { Regex(it.value.split(slot).joinToString("(.+?)") { p -> Regex.escape(p) }).matches(text) }?.key

    private val built = mapOf(
        "Games folder: /storage/75D7-DC5F/Roms/roms (10529 games)" to "rt_games_folder_x_x_games",
        "Games folder: /storage/75D7-DC5F/Roms/roms (10529 games) (your choice)" to "rt_games_folder_x_x_games_x",
        "your choice" to "rt_your_choice",
        "found inside Emulation/roms, not at the top of the storage" to "rt_found_inside_x_not_at_the_top",
        "No games folder was found on the SD card" to "rt_no_games_folder_was_found_on_the_sd_card",
        "No games folder was found on internal storage" to "rt_no_games_folder_was_found_on_internal_storage",
        "BIOS folder: /storage/75D7-DC5F/bios" to "rt_bios_folder_x",
        "BIOS folder: none found yet (a ticked app needs BIOS)" to "rt_bios_folder_none_found_yet",
        "ARMSX2 is an emulator's own folder, not your games. Your games are still taken from /storage/75D7-DC5F/Roms/roms." to "rt_x_is_an_emulator_s_own_folder",
        "There are no games in Movies. Your games are still taken from /storage/75D7-DC5F/Roms." to "rt_there_are_no_games_in_x",
        "PlayStation 2: /storage/75D7-DC5F/Roms/ps2 (no games in it yet)" to "rt_x_no_games_in_it_yet",
        "Add this SD card's games folder in its own settings: it still uses one on a card that isn't inserted" to "rt_add_this_sd_card_s_games_folder",
        OldCard.byHand("Cemu Plus", "add this card's Wii U folder to its game paths") to "rt_cemu_plus_still_uses_a_games_folder",
        OldCard.byHand("Redream", "choose Library > Add Directory and pick this card's Dreamcast folder") to "rt_redream_still_uses_a_games_folder")

    @Test fun everyNewSentenceIsFound() = built.forEach { (text, k) -> assertEquals(k, key(text)) }

    @Test fun theCodeStillBuildsTheseWords() {
        val src = File("src/main/java/com/example/sdcardautoloadforandroidsetup").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (w in listOf("is an emulator's own folder, not your games. Your games are still taken from ", "There are no games in ", "BIOS folder: none found yet (a ticked app needs BIOS)",
            en.getValue("rt_your_games_folder_holds_a_folder"), en.getValue("rt_add_this_sd_card_s_games_folder"),
            "add this card's Wii U folder to its game paths", "choose Library > Add Directory and pick this card's Dreamcast folder")) assertTrue(w, src.contains(w))
    }
    @Test fun allNineLanguagesHaveThemWithTheSameParts() {
        val ids = built.values + listOf("rt_your_games_folder_holds_a_folder", "rt_from_internal_storage_x")
        for (l in listOf("es", "pt-rBR", "fr", "de", "it", "zh-rCN", "ja", "fil", "in")) strings("values-$l").let { t -> ids.forEach { k ->
            assertNotNull("$l $k", t[k]); assertEquals("$l $k", slot.findAll(en.getValue(k)).map { it.value }.toList().sorted(), slot.findAll(t.getValue(k)).map { it.value }.toList().sorted()) } }
        val phrases = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/Phrases.kt").readText()
        ids.forEach { assertTrue(it, Regex("R\\.string\\.$it\\b").containsMatchIn(phrases)) }
    }
}
