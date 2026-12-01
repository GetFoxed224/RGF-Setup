package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.MainScreen
import com.example.sdcardautoloadforandroidsetup.data.ScreenFind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MainScreenTest {
    @Test fun theDuosMainScreenIsReadEvenWhenListedSecond() {
        val d = MainScreen.parse("""
  Display: mDisplayId=2 (organized)
    init=1280x960 320dpi mMinSizeOfResizeableTaskDp=220 cur=1280x960 app=1280x960 rng=960x960-1280x1280
  Display: mDisplayId=0 (organized)
    init=1080x1920 369dpi mMinSizeOfResizeableTaskDp=220 cur=1920x1080 app=1920x1080 rng=1080x1080-1920x1920
""")
        assertEquals(2, d.size)
        assertEquals(MainScreen.Size(1920, 1080, 369), d[0])
    }

    @Test fun oneScreenAndAChangedSize() {
        val d = MainScreen.parse("  Display: mDisplayId=0\n    init=1080x1920 420dpi base=720x1280 280dpi cur=1280x720 app=1280x720 rng=1-2")
        assertEquals(MainScreen.Size(1280, 720, 280), d[0])
    }

    private fun draw(w: Int, h: Int, vararg boxes: IntArray) = { x: Int, y: Int ->
        if (boxes.any { x >= it[0] && y >= it[1] && x < it[2] && y < it[3] }) 0xff23446c.toInt() else 0xff0e0e0e.toInt()
    }

    @Test fun flycastsButtonIsFoundOnAnyScreenSize() {
        for ((w, h) in listOf(1920 to 1080, 1280 to 960, 1280 to 720, 960 to 720, 1240 to 1080, 2560 to 1440)) {
            val set = intArrayOf((w * .843).toInt(), (h * .018).toInt(), (w * .99).toInt(), (h * .091).toInt())
            val add = intArrayOf((w * .368).toInt(), (h * .26).toInt(), (w * .6).toInt(), (h * .343).toInt())
            val at = ScreenFind.bigButton(w, h, draw(w, h, set, add))!!
            assertTrue("$w x $h: $at", at.first in add[0]..add[2] && at.second in add[1]..add[3])
            assertNull(ScreenFind.bigButton(w, h, draw(w, h, set)))
        }
    }

    /** Presses, launches and sizes may only come from MainScreen: anything else can land on the wrong screen. */
    @Test fun nothingGoesAroundMainScreen() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bad = Regex("""run\(\s*"(?:input |am start )|[;|&] *(?:input (?:tap|swipe|text|keyevent)|am start )|getSystem\(\)\.displayMetrics|widthPixels""")
        val hits = root.walkTopDown().filter { it.extension == "kt" && it.name != "MainScreen.kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (bad.containsMatchIn(l)) "${f.name}:${i + 1} ${l.trim().take(90)}" else null } }.toList()
        assertTrue(hits.joinToString("\n"), hits.isEmpty())
    }
}
