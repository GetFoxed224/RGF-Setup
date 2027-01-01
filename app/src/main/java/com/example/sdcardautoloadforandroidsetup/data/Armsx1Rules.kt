package com.example.sdcardautoloadforandroidsetup.data

/**
 * 31 Dec 2026 (owner, RG 47G1): ARMSX1 0.7.2 closes by itself in PS1 games on the Snapdragon G1 Gen 2 (Adreno A12) with its default Vulkan
 * (crash in vkResetFences: MEASURED, 2 games, 2 crashes); with "OpenGL ES (system)" the same games ran (2 games, 0 crashes). The choice
 * isn't in its settings file ("renderer" stays "auto"), so it is made on its Video page: the "Graphics backend" row of buttons, the
 * chosen one marked as checked. Pure rules, unit-tested with that page as read off the RG 47G1.
 */
object Armsx1Rules {
    const val PKG = "com.nanodata.armsx"
    const val VULKAN = "Vulkan"
    const val OPENGL = "OpenGL ES (system)"
    private val OPTIONS = listOf(VULKAN, OPENGL, "OpenGL ES (ANGLE)", "SDL accel")

    /** Only this chip (RG 47G1 MEASURED; RG 55G1 and Retroid Pocket Classic have the same one, not tried). Others keep ARMSX1's own choice. */
    fun needsOpenGl(chipCodes: List<String>): Boolean = chipCodes.any { it.trim().startsWith("sg4250", ignoreCase = true) }

    data class Cell(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int, val checked: Boolean?)

    /** The chosen backend: the option whose button (the smallest checkable box around its words) is checked. Null = can't be told. */
    fun chosen(cells: List<Cell>): String? = OPTIONS.filter { o ->
        val word = cells.firstOrNull { it.text.trim().equals(o, true) } ?: return@filter false
        cells.filter { it.checked != null && it.left <= word.left && it.top <= word.top && it.right >= word.right && it.bottom >= word.bottom }
            .minByOrNull { (it.right - it.left).toLong() * (it.bottom - it.top) }?.checked == true
    }.singleOrNull()
}
