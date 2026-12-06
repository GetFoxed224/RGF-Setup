package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 74r (D2a, owner 2 Dec): Daijishō's restored data is cleared once and its setup runs again. */
class Test74rTest {
    private fun src(rel: String): String =
        listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$rel"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$rel"))
            .first { it.isFile }.readText()

    @Test fun clearedLineSaysWhatHappened() {
        val l = Build72cRules.daijishoClearedLine(listOf("/tree/<card>:Roms/n3ds", "/tree/<card>:Roms/gba", "/tree/<card>:Roms/nes"))
        assertTrue(l.contains("app data was cleared") && l.contains("no game saves") && l.contains("and 1 more"))
    }

    @Test fun clearOnceThenRerun() {
        val taps = src("data/TapScripts.kt")
        val stop = taps.substringAfter("private fun daijishoDeadStop(short: String): String? {").substringBefore("\n    }")
        // FINISH before anything, never SYNC; one clear per run, and only "pm clear" of Daijishō itself.
        assertTrue(stop.indexOf("android:id/button2") in 0 until stop.indexOf("pm clear \$DJ_PKG"))
        assertTrue(stop.contains("clearedThisRun.add(DJ_PKG)") && stop.contains("return RERUN"))
        assertTrue(stop.trimEnd().endsWith("return Build72cRules.daijishoDeadLine(short, dead)"))
        val vm = src("ui/MainViewModel.kt")
        assertTrue(vm.contains("if (err == taps.RERUN) {") && vm.contains("TapScripts.clearedThisRun.clear()"))
    }
}

/** Test 74v (RP4 Pro): the permission review screen is avoided by clearing REVIEW_REQUIRED before an app opens. */
class Test74vTest {
    @Test fun clearReviewCommandOnlyClearsTheReviewFlag() {
        val c = Build72cRules.clearReviewCommand("'io.github.rfandango.azahar'")
        assertTrue(c.contains("dumpsys package 'io.github.rfandango.azahar'") && c.contains("grep REVIEW_REQUIRED"))
        assertTrue(c.contains("pm clear-permission-flags 'io.github.rfandango.azahar' \$p review-required"))
        assertTrue(!c.contains("pm grant") && !c.contains("pm revoke") && !c.contains("pm clear "))
    }
}

/** 1.0.1 language support, part 1: apps are switched to English for the run and put back after. */
class AppLocaleTest {
    private val L = com.example.sdcardautoloadforandroidsetup.data.AppLocale
    @Test fun parsesAndroidsAnswer() {
        assertTrue(L.parseGet("Locales for com.armsx2 for user 0 are [ja-JP]") == "ja-JP")
        assertTrue(L.parseGet("Locales for com.armsx2 for user 0 are []") == "")
        assertTrue(L.parseGet("Unknown package") == null)
    }
    @Test fun englishOnlyWhenTheAppWouldShowAnotherLanguage() {
        assertTrue(L.needsEnglish("", handheldNotEnglish = true))     // follows a Japanese handheld
        assertTrue(!L.needsEnglish("", handheldNotEnglish = false))   // follows an English handheld
        assertTrue(L.needsEnglish("fr-FR", handheldNotEnglish = false)) // its own French on an English handheld
        assertTrue(!L.needsEnglish("en-GB,ja-JP", handheldNotEnglish = true))
        assertTrue(L.handheldNotEnglish(java.util.Locale.JAPAN) && !L.handheldNotEnglish(java.util.Locale.UK))
    }
}

/** 1.0.1 language support: the gate rule (plan F1), the picker's words (S2) and restore comparisons. */
class LanguageGateTest {
    private val R = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
    private val W = com.example.sdcardautoloadforandroidsetup.data.SystemWords
    @Test fun gateOnlyOpensForProvenAppsOnAndroid13() {
        assertTrue(R.screensInThisLanguage(systemEnglish = true, perAppSupported = false, proven = false, switchedOrNotNeeded = false))
        assertTrue(R.screensInThisLanguage(false, perAppSupported = true, proven = true, switchedOrNotNeeded = true))
        assertTrue(!R.screensInThisLanguage(false, perAppSupported = false, proven = true, switchedOrNotNeeded = true)) // Android 12
        assertTrue(!R.screensInThisLanguage(false, perAppSupported = true, proven = false, switchedOrNotNeeded = true)) // not proven
        assertTrue(!R.screensInThisLanguage(false, perAppSupported = true, proven = true, switchedOrNotNeeded = false)) // no read-back
    }
    @Test fun pickerWordsMapBackToEnglishOnlyInThePicker() {
        W.map = W.build(mapOf("open_tree_button" to "このフォルダを使用", "drawer_open" to "ルートを表示", "root_recent" to "Recent", "nope" to "x"))
        assertTrue(W.map.size == 2) // an English word and an unknown name are left out
        assertTrue(W.en("このフォルダを使用", "com.google.android.documentsui") == "Use this folder")
        assertTrue(W.en(" ルートを表示 ", "com.android.documentsui") == "Show roots")
        assertTrue(W.en("このフォルダを使用", "org.dolphinemu.dolphinemu") == "このフォルダを使用") // other apps untouched
        W.fromJson(W.toJson()); assertTrue(W.map.size == 2)
        W.map = emptyMap()
        assertTrue(W.en("Use this folder", "com.android.documentsui") == "Use this folder")
    }
    @Test fun restoreComparesLocaleLists() {
        val L = com.example.sdcardautoloadforandroidsetup.data.AppLocale
        assertTrue(L.sameLocales("ja-JP", "ja-JP") && L.sameLocales("", "") && L.sameLocales("ja-JP, en-US", "ja-JP,en-US"))
        assertTrue(!L.sameLocales("en-US", "ja-JP"))
    }
}

/** Test 74z: the "Allow <app> to access files in <folder>?" box in the handheld's language (RP4 Pro in Japanese). */
class AccessBoxTitleTest {
    private val W = com.example.sdcardautoloadforandroidsetup.data.SystemWords
    @Test fun japaneseTitleReadAsEnglishWithAppAndFolder() {
        W.title = W.templatePattern("%2\$s 内のファイルへのアクセスを%1\$s に許可しますか？")
        assertTrue(W.englishTitle("bios 内のファイルへのアクセスをmelonDSに許可しますか？") == "Allow melonDS to access files in bios?")
        assertTrue(W.en("bios 内のファイルへのアクセスをmelonDSに許可しますか？", "com.google.android.documentsui") == "Allow melonDS to access files in bios?")
        assertTrue(W.englishTitle("Something else") == null)
        W.title = W.templatePattern("¿Quieres permitir que %1\$s acceda a los archivos de %2\$s?")
        assertTrue(W.englishTitle("¿Quieres permitir que melonDS acceda a los archivos de nds?") == "Allow melonDS to access files in nds?")
        W.title = null
    }
}

/** 1.0.1: the proven list from the 3 Dec runs and the warning text. */
class LanguageProvenTest {
    private val R = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
    @Test fun provenAppsFromTheRuns() {
        assertTrue(R.LANGUAGE_PROVEN.containsAll(listOf("org.azahar_emu.azahar", "org.dolphinemu.dolphinemu", "dev.eden.eden_emulator")))
        assertTrue("me.magnum.melonds" in R.LANGUAGE_PROVEN && "info.cemu.cemu" in R.LANGUAGE_PROVEN && "org.ppsspp.ppsspp" !in R.LANGUAGE_PROVEN && "org.citra.emu" !in R.LANGUAGE_PROVEN)
    }
    @Test fun warningNamesTheProvenAppsOnlyOnAndroid13() {
        assertTrue(R.notEnglishWarning(true, listOf("Dolphin", "Eden")).contains("shows Dolphin, Eden in English while it sets them up"))
        assertTrue(R.notEnglishWarning(false, listOf("Dolphin")).contains("every on-screen step goes under To do by hand"))
        assertTrue(R.notEnglishWarning(true, emptyList()).contains("every on-screen step goes under To do by hand"))
    }
}
