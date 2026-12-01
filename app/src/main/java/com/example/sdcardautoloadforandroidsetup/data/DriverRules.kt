package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72 (BUILD72_SPEC 8.1, owner's route): Azahar's GPU Driver Manager page read as driver cards. Each card is an
 * `:id/radio_button` followed by its name (maps/org.azahar_emu.azahar/crawl-2127.0.1-duo/gpu-route/08-after-zip-pick.xml:
 * "System GPU driver" unchecked, "Turnip Duo v5.1" checked). Pure, replayed in Build72Test.
 */
object DriverRules {
    /** One readable element in screen order. */
    data class Row(val text: String, val viewId: String, val checked: Boolean?)

    const val SYSTEM = "System GPU driver"

    /** (index of the radio row in [rows], card name) for every card. */
    fun cards(rows: List<Row>): List<Pair<Int, String>> = rows.mapIndexedNotNull { i, r ->
        if (!r.viewId.endsWith(":id/radio_button")) null
        else i to (rows.drop(i + 1).firstOrNull { it.text.isNotBlank() && !it.viewId.endsWith(":id/radio_button") }?.text?.trim().orEmpty())
    }

    /** The installed driver card that is selected (its radio checked), or null. */
    fun selected(rows: List<Row>): String? = cards(rows).firstOrNull { (i, name) -> rows[i].checked == true && !name.equals(SYSTEM, true) }?.second

    /** The only installed driver card when none is selected (its radio is pressed), or null. */
    fun toSelect(rows: List<Row>): Int? = cards(rows).filter { !it.second.equals(SYSTEM, true) }.singleOrNull()?.first?.takeIf { selected(rows) == null }
}
