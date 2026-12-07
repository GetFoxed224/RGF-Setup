package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.ArtFolder
import com.example.sdcardautoloadforandroidsetup.data.Controllers
import com.example.sdcardautoloadforandroidsetup.data.TapScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 76w (Moto G57, owner 6 Dec): password pop-up, phones/tablets, Game Artwork. */
class Test76wTest {
    private fun popup(s: String) = Regex(TapScripts.PASSWORD_POPUP).containsMatchIn(s)
    private fun close(s: String) = Regex(TapScripts.PASSWORD_POPUP_CLOSE).containsMatchIn(s)

    @Test fun passwordPopupSeen() {
        assertTrue(popup("Save password to Google Password Manager?"))
        assertTrue(popup("Use saved password for RetroAchievements?"))
        assertTrue(popup("Choose a saved sign-in"))
        assertTrue(popup("Save password to Samsung Pass?"))
        assertTrue(popup("Save login to Bitwarden?"))
        assertTrue(popup("Save to 1Password"))
    }
    @Test fun loginBoxIsNotThePopup() {
        assertFalse(popup("RetroAchievements Login"))
        assertFalse(popup("Password"))
        assertFalse(popup("Username"))
        assertFalse(popup("Save State")); assertFalse(popup("Login")); assertFalse(popup("Save settings"))
    }
    @Test fun closeButtons() {
        assertTrue(close("Not now")); assertTrue(close("Never")); assertTrue(close("No thanks")); assertTrue(close("Cancel"))
        assertFalse(close("Save")); assertFalse(close("Continue")); assertFalse(close("Use password"))
    }
    @Test fun handheldBrands() {
        assertTrue(Controllers.handheldBrand("Retroid Retroid"))
        assertTrue(Controllers.handheldBrand("AYN Odin"))
        assertTrue(Controllers.handheldBrand("Anbernic Anbernic"))
        assertFalse(Controllers.handheldBrand("motorola motorola"))
        assertFalse(Controllers.handheldBrand("samsung samsung"))
    }
    @Test fun gameArtworkName() {
        assertEquals("Game Artwork", ArtFolder.NAME)
        assertEquals("RGF Artwork", ArtFolder.OLD_NAME)
        assertEquals("downloaded_media", ArtFolder.MEDIA)
    }
    @Test fun noPadDefaultsOff() = assertFalse(TapScripts.Pad("x", 0).noPad)
}
