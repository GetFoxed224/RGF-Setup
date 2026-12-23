package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.DriverRules
import com.example.sdcardautoloadforandroidsetup.data.Reach
import org.junit.Assert.*
import org.junit.Test

/** 76y50: RG DDS failures of 16 Dec 2026 (RG Home's Select, Azahar RF's renamed driver). */
class Test76y50Test {
    private val cancel = Reach.Box(700, 600, 1000, 660)
    private fun walk(from: Reach.Box, to: Reach.Box) = Reach.next(from, to, emptySet())

    @Test fun selectIsFoundOnAnySide() {
        assertEquals(Reach.LEFT, walk(cancel, Reach.Box(200, 600, 500, 660)))   // RG DDS
        assertEquals(Reach.RIGHT, walk(cancel, Reach.Box(1010, 600, 1190, 660)))
        assertEquals(Reach.UP, walk(cancel, Reach.Box(700, 100, 1000, 160)))
        assertEquals(Reach.DOWN, walk(Reach.Box(100, 100, 1100, 160), cancel))  // a folder row above the buttons
    }
    @Test fun aWayThatDoesNotMoveIsNotRepeated() {
        val row = Reach.Box(100, 100, 600, 160)
        assertEquals(Reach.RIGHT, Reach.next(row, cancel, setOf(Reach.DOWN)))
        assertNull(Reach.next(row, cancel, setOf(Reach.DOWN, Reach.RIGHT)))
        assertNull(Reach.next(cancel, Reach.Box(200, 600, 500, 660), setOf(Reach.LEFT)))
    }
    private fun card(name: String, on: Boolean) = listOf(DriverRules.Row("", "x:id/radio_button", on), DriverRules.Row(name, "x:id/title", null))
    @Test fun azaharRfsOwnDriverByItsNewName() {
        for (n in listOf("Turnip for Azahar v15", "Turnip A650 Azahar v53")) assertTrue(n, DriverRules.BUNDLED.containsMatchIn(n))
        assertFalse(DriverRules.BUNDLED.containsMatchIn(DriverRules.SYSTEM))
    }
    @Test fun anUnknownNameIsJudgedByWhatIsSelected() {
        assertEquals("Mesa v54", DriverRules.selected(card(DriverRules.SYSTEM, false) + card("Mesa v54", true)))
        val sys = card(DriverRules.SYSTEM, true) + card("Mesa v54", false)
        assertNull(DriverRules.selected(sys)) // the system driver selected is never a pass
        assertEquals(2, DriverRules.toSelect(sys))
    }

    @Test fun resultsNeverShowASearchPattern() {
        fun p(s: String) = com.example.sdcardautoloadforandroidsetup.data.PlainWords.of(s)
        assertEquals("its \"Add your firmware\" page didn't open; finish setting up X by hand", p("\"^Add your firmware$\" didn't appear; finish setting up X by hand"))
        assertEquals("couldn't find its \"Let's go!\" button", p("couldn't find \"(?i)^\\s*Let.s go!$\""))
        assertEquals("its \"Welcome to aPS3e\" page didn't open", p("\"Welcome to aPS3e|PS3UPDAT\" didn't appear"))
        assertEquals("its \"Where are your games\" page didn't open", p("its page \"^Where are your games\\?$\" wasn't showing, so nothing was pressed"))
        for (same in listOf("couldn't find \"prod.keys\" on the card", "its library didn't appear", "stopped by you")) assertEquals(same, p(same))
    }

    /** maps/rgdds/joey-form.xml: the pressable rows of Joey64 0.2.16's sign-in page at 1200x720. */
    @Test fun joey64sLoginRows() {
        val rows = listOf(Reach.Box(333, 255, 867, 327), Reach.Box(333, 349, 818, 421), Reach.Box(818, 349, 890, 421), Reach.Box(315, 423, 438, 495))
        assertEquals(0, Reach.rowFor(Reach.Box(318, 234, 404, 257), rows)) // Username
        assertEquals(1, Reach.rowFor(Reach.Box(318, 327, 400, 350), rows)) // Password, not the eye beside it
        assertEquals(1, Reach.rowFor(Reach.Box(350, 370, 450, 395), rows)) // the label inside its own row
        assertNull(Reach.rowFor(Reach.Box(318, 600, 400, 620), rows))
    }
}
