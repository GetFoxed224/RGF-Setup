package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 23 Dec (owner: the aPS3e reason was "way too long"). */
class ShortReasonTest {
    @Test fun screenDumpCut() = assertEquals("couldn't find the SD card (\"Samsung SD card\") in the picker",
        MainViewModel.shortReason("couldn't find the SD card (\"Samsung SD card\") in the picker (its menu: Files in Downloads | Grid view | Show roots | Downloads)"))
    @Test fun stallQuoteCut() = assertEquals("its firmware compile stopped moving for 4 minutes",
        MainViewModel.shortReason("its firmware compile stopped moving for 4 minutes at \"There is a newer release | In use now: x | log file 76 of 76\", so finish it by hand"))
    @Test fun shortKept() = assertEquals("PS3 firmware installed; sign in to RetroAchievements by hand in NetherSX2",
        MainViewModel.shortReason("PS3 firmware installed; sign in to RetroAchievements by hand in NetherSX2"))
    @Test fun longCapped() = assertTrue(MainViewModel.shortReason("word ".repeat(60)).length <= 160)
}
