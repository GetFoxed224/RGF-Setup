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

    /** GammaOS fork: the driver an app ships with (Azahar RF: "Turnip for Azahar v15", from its assets/gpu_driver/meta.json). */
    val BUNDLED = Regex("(?i)turnip for azahar|bundled|built.?in|comes with")

    /** (index of the radio row in [rows], card name) for every card. */
    fun cards(rows: List<Row>): List<Pair<Int, String>> = rows.mapIndexedNotNull { i, r ->
        if (!r.viewId.endsWith(":id/radio_button")) null
        else i to (rows.drop(i + 1).firstOrNull { it.text.isNotBlank() && !it.viewId.endsWith(":id/radio_button") }?.text?.trim().orEmpty())
    }

    /** The installed driver card that is selected (its radio checked), or null. */
    fun selected(rows: List<Row>): String? = cards(rows).firstOrNull { (i, name) -> rows[i].checked == true && !name.equals(SYSTEM, true) }?.second

    /**
     * The installed driver card to press when none is selected, or null. One card: that one. 76y21 (Thor, 11 Dec: T30 and T31
     * both installed, nothing was pressed and the read-back failed twice): several = the one named by [hint] (the Turnip
     * this run installed, e.g. "T31"), else the highest Turnip number.
     */
    fun toSelect(rows: List<Row>, hint: String? = null): Int? {
        if (selected(rows) != null) return null
        val installed = cards(rows).filter { !it.second.equals(SYSTEM, true) }
        installed.singleOrNull()?.let { return it.first }
        if (!hint.isNullOrBlank()) {
            val named = Regex("(?i)(?<![A-Za-z0-9])${Regex.escape(hint)}(?![0-9])")
            installed.filter { named.containsMatchIn(it.second) }.singleOrNull()?.let { return it.first }
        }
        fun number(name: String) = Regex("(?i)(?<![A-Za-z])T(\\d+)").find(name)?.groupValues?.get(1)?.toIntOrNull()
        return installed.filter { number(it.second) != null }.maxByOrNull { number(it.second)!! }?.first
    }
}
