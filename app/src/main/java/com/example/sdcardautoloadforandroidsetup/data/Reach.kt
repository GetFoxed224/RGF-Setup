package com.example.sdcardautoloadforandroidsetup.data

/**
 * 76y50 (RG DDS, 17 Dec): which way to press the D-pad to get from the focused button to the wanted one, from where both are
 * on the screen. RG Home's Select sat to the LEFT of Cancel on a 1200x720 screen; RGF only ever pressed Down. Pure.
 */
object Reach {
    const val UP = 19; const val DOWN = 20; const val LEFT = 21; const val RIGHT = 22
    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val cx get() = (left + right) / 2
        val cy get() = (top + bottom) / 2
    }

    /** Which of [rows] belongs to [label]: the smallest one holding it, else the nearest wide one starting at most 1.5 row heights under it. */
    fun rowFor(label: Box, rows: List<Box>): Int? {
        fun area(b: Box) = (b.right - b.left).toLong() * (b.bottom - b.top)
        val holding = rows.indices.filter { val r = rows[it]; label.cx in r.left..r.right && label.cy in r.top..r.bottom && r.bottom - r.top <= 6 * (label.bottom - label.top) }
        holding.minByOrNull { area(rows[it]) }?.let { return it }
        return rows.indices.filter {
            val r = rows[it]; val h = r.bottom - r.top
            r.right - r.left >= 3 * h && r.left <= label.right && r.right >= label.left && r.top >= label.cy && r.top - label.bottom <= h * 3 / 2
        }.minByOrNull { rows[it].top }
    }

    /** The next key, or null when every useful way was tried from here. [tried]: the keys that did not move the focus from this spot. */
    fun next(focus: Box, target: Box, tried: Set<Int>): Int? {
        val sameRow = target.cy in focus.top..focus.bottom || focus.cy in target.top..target.bottom
        val across = if (target.cx < focus.cx) LEFT else RIGHT
        val along = if (target.cy < focus.cy) UP else DOWN
        // On one row: sideways only (Up or Down would leave it). Else along first, then sideways.
        return (if (sameRow) listOf(across) else listOf(along, across)).firstOrNull { it !in tried }
    }
}
