package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Diagnostics
import com.example.sdcardautoloadforandroidsetup.data.Redact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

/** 1.0.1 remote triage tools 1 and 2 (REMOTE_TRIAGE_TOOLKIT section 5): the export redaction and the diagnostics zip. */
class Release101DiagTest {
    private val k = Redact.Known(
        deviceName = "Robin's Odin", modelNames = listOf("Odin 3 Portal", "AYN", "AYN Odin 3 Portal"),
        raUser = "FoxPlayer99", raToken = "aB3dE6gH9jK2mN5p", gamerName = "Pixie",
        cardIds = listOf("75D7-DC5F", "9C33-6BBD"), keepVersions = setOf("3.0.0.1"),
    )
    private fun r(t: String) = Redact.text(t, k)

    // ---- device name ----
    @Test fun deviceName_inPickerLines() {
        assertEquals("  picker: it opened in (this handheld) > Roms already", r("  picker: it opened in Robin's Odin > Roms already"))
        assertEquals("couldn't switch the picker to SD card (it shows \"(this handheld) > Download\")",
            r("couldn't switch the picker to SD card (it shows \"Robin's Odin > Download\")"))
    }
    @Test fun deviceName_thatIsTheModel_isKept() {
        val stock = k.copy(deviceName = "Odin 3 Portal")
        assertFalse(Redact.personalDeviceName(stock))
        assertEquals("picker: it opened in Odin 3 Portal > Roms already", Redact.text("picker: it opened in Odin 3 Portal > Roms already", stock))
        assertFalse(Redact.personalDeviceName(k.copy(deviceName = "odin"))) // part of the model
        assertFalse(Redact.personalDeviceName(k.copy(deviceName = " ")))
        assertTrue(Redact.personalDeviceName(k))
    }
    @Test fun deviceName_short_onlyAsAWord() {
        val bob = k.copy(deviceName = "Bob")
        assertEquals("picker: it opened in (this handheld) > Bobsled", Redact.text("picker: it opened in Bob > Bobsled", bob))
    }

    // ---- card ids ----
    @Test fun cardIds_inPathsAndPlaces() {
        assertEquals("storage /storage/<card>: games /storage/<card>/Roms (18 games)", r("storage /storage/75D7-DC5F: games /storage/75D7-DC5F/Roms (18 games)"))
        assertEquals("folder map: dreamcast = <card2>:Roms/dreamcast, n3ds = primary:Roms/3ds", r("folder map: dreamcast = 9C33-6BBD:Roms/dreamcast, n3ds = primary:Roms/3ds"))
        assertEquals("  picked <card>:bios", r("  picked 75d7-dc5f:bios"))
        assertEquals("=== SET UP on SD Card (<card>) as AYN_Odin ===", r("=== SET UP on SD Card (75D7-DC5F) as AYN_Odin ==="))
        assertEquals("/storage/<card>/x", r("/storage/1A2B-3C4D/x")) // a card this handheld doesn't list
    }
    @Test fun cardIds_leaveDatesAndTimesAlone() {
        val line = "2026-12-01 14:29:05 RGFSetup-log-20261201-1429.txt 1920x1080"
        assertEquals(line, r(line))
    }
    @Test fun cardIds_longUuid_byValue() {
        val u = k.copy(cardIds = listOf("75D7-DC5F", "0123abcd-9999-4a4a-8b8b-0123456789ab"))
        assertEquals("/storage/<card2>/Roms", Redact.text("/storage/0123abcd-9999-4a4a-8b8b-0123456789ab/Roms", u))
    }

    // ---- RetroAchievements and other secrets ----
    @Test fun retroAchievements_nameAndToken() {
        assertEquals("RetroAchievements: signed in as (your RetroAchievements name)", r("RetroAchievements: signed in as FoxPlayer99"))
        assertEquals("RetroAchievements: signed in as (your RetroAchievements name)", r("RetroAchievements: signed in as SomeoneElse"))
        assertEquals("hello (your RetroAchievements name), (your gamer name)!", r("hello foxplayer99, Pixie!"))
        assertFalse(r("sent aB3dE6gH9jK2mN5p to the app").contains("aB3dE6gH9jK2mN5p"))
    }
    @Test fun secrets_keyValueLines() {
        assertEquals("cheevos_username = <hidden>", r("cheevos_username = \"someone\""))
        assertEquals("cheevos_password=<hidden>", r("cheevos_password=hunter2"))
        assertEquals("cheevos_token = <hidden>", r("cheevos_token = \"Zx81Zx81Zx81Zx81\""))
        assertEquals("\"Token\": <hidden>, \"Score\": 5", r("\"Token\": \"abcDEF123\", \"Score\": 5"))
        assertEquals("web_api_key: <hidden>", r("web_api_key: 0123456789abcdef0123456789abcdef"))
        assertEquals("Password: <hidden>", r("Password: hunter2"))
        assertEquals("ApiKey=<hidden>;", r("ApiKey=XYZ;"))
    }
    @Test fun secrets_inUrls() {
        assertEquals("https://retroachievements.org/dorequest.php?r=login2&u=<hidden>&t=<hidden>",
            r("https://retroachievements.org/dorequest.php?r=login2&u=someone&t=Zx81Zx81"))
        assertEquals("GET /API/API_GetUserSummary.php?z=<hidden>&y=<hidden>", r("GET /API/API_GetUserSummary.php?z=someone&y=KEY123"))
    }
    @Test fun secrets_harmlessValuesAndPlainWordsAreKept() {
        for (line in listOf(
            "cheevos_password = \"\"", "token=none", "ERROR PPSSPP sign-in: stopped (couldn't find \"^Sign in$\"), set it by hand",
            "RetroAchievements: signed in (softcore) in PPSSPP", "  on screen: Username | Password | Sign in",
            "author: someone wrote this", "Tap helper: running through Wireless debugging",
        )) assertEquals(line, r(line))
    }

    // ---- email ----
    @Test fun emails() {
        assertEquals("mail <email> now", r("mail robin.fox+ra@example.co.uk now"))
        assertEquals("@RetroGodFox", r("@RetroGodFox")) // a handle outside page text is not an email
        assertEquals("GLES: Qualcomm, Adreno (TM) 740, OpenGL ES 3.2 V@0676.42 (GIT@a1b2c3d)", r("GLES: Qualcomm, Adreno (TM) 740, OpenGL ES 3.2 V@0676.42 (GIT@a1b2c3d)"))
    }

    // ---- Wi-Fi names, IP and MAC addresses ----
    @Test fun wifiNames() {
        assertEquals("Wi-Fi: on 5 GHz, signal -70 dBm", r("Wi-Fi: on 5 GHz, signal -70 dBm"))
        assertEquals("SSID: <network>, rssi -60", r("SSID: FoxDen5G, rssi -60"))
        assertEquals("ssid=<network>", r("ssid=\"Fox Den 5G\""))
        assertEquals("connected to \"<network>\" again", r("connected to \"Fox Den 5G\" again"))
        assertEquals("Wi-Fi network \"<network>\"", r("Wi-Fi network \"Fox Den\""))
        assertEquals("input \"Retroid Pocket Controller\": gamepad true", r("input \"Retroid Pocket Controller\": gamepad true"))
        assertEquals("Always allow on this network", r("Always allow on this network"))
    }
    @Test fun ipAndMac() {
        assertEquals("adb connect <ip>:37251", r("adb connect 172.16.1.23:37251"))
        assertEquals("gateway <ip> dns <ip>", r("gateway 10.0.0.1 dns 8.8.8.8"))
        assertEquals("<ip>:5555", r("3.0.0.1:5555")) // with a port it is an address, whatever the version list says
        assertEquals("inet6 <ip> scope link", r("inet6 fe80::1ff:fe23:4567:890a scope link"))
        assertEquals("addr <ip>", r("addr 2001:0db8:85a3:0000:0000:8a2e:0370:7334"))
        assertEquals("bssid <mac>", r("bssid a4:5e:60:c1:22:0f"))
    }
    @Test fun versionsAreNotAddresses() {
        for (line in listOf(
            "PPSSPP: version v1.20.4 (proven)", "ARMSX2: version 3.0.0.1 (proven)", "Updated Foo: 1.2.3.3 -> 1.2.3.4",
            "Foo: version 2.1.0.7", "installed app-1.2.3.4.apk", "Dolphin 2509.0.1.2-beta", "14:29:05 main screen 1920x1080, 369 dpi, font 1.0",
        )) assertEquals(line, r(line))
        assertEquals("Updated Foo: <ip> then", r("Updated Foo: 9.9.9.9 then")) // no cue: masked, the safe way round
    }

    // ---- text read from an app's page ----
    @Test fun pageText_keptButAccountsMasked() {
        assertEquals("  on screen: Settings | Signed in as <account> | Achievements | @<account> | <email> | Add Game Directory",
            r("  on screen: Settings | Signed in as Robin Fox | Achievements | @robinfox | robin@example.com | Add Game Directory"))
        assertEquals("on screen: Account: <account> | Welcome back, <account> | Next", r("on screen: Account: Robin F. | Welcome back, Robin | Next"))
        assertEquals("on screen: Username: <account> | Hi, <account>", r("on screen: Username: robin fox | Hi, Robin"))
        // The page itself stays readable: titles, buttons and the stop reason are what a fix needs.
        val plain = "  on screen: Welcome to ES-DE | Account | Profile | Begin setup | Version 3.2.0"
        assertEquals(plain, r(plain))
    }
    @Test fun pageText_onlyOnItsOwnLines() {
        assertEquals("Thanks to @RetroGodFox\n  on screen: @<account>", r("Thanks to @RetroGodFox\n  on screen: @somebody"))
    }

    // ---- what a fix needs stays ----
    @Test fun debuggingLinesAreKept() {
        val log = """
            app 1.0.1 updated 2026-12-01 13:22
            Retroid Pocket 6 | Snapdragon 8 Gen 2 | Very strong | Android 13 (sdk 33)
            Moorechip Retroid Pocket 6 | board kalama | hardware qcom | memory 7.0 GB
            system language en-US | displays 0 Built-in Screen 1080x1920
            connection Wireless debugging | all files true | accessibility helper false
            PPSSPP: version v1.20.4 (proven)
            ERROR Flycast setup: stopped ("^BIOS selected$" didn't appear), set it by hand
            org.ppsspp.ppsspp is no longer in front, so its key presses were stopped (com.odin.gameassistant was in front)
            Build fingerprint: Retroid/kalama/kalama:13/TKQ1.230127.002/20250612:user/release-keys
              ERROR   failed: Cocoon, setup ("^OK$" didn't appear)
        """.trimIndent()
        assertEquals(log, r(log))
    }
    @Test fun redactingTwiceChangesNothingMore() {
        val once = r("/storage/9C33-6BBD/Roms | cheevos_token = \"abc\" | signed in as Bob | ssid=\"Home\" | 172.16.0.9 | a@b.io\n  on screen: Account: Bob S | @bob")
        assertEquals(once, r(once))
    }
    @Test fun defaultKnown_isUsedWhenNoneIsGiven() {
        val before = Redact.known
        try {
            Redact.known = k
            assertEquals("in (this handheld)", Redact.text("in Robin's Odin"))
        } finally { Redact.known = before }
    }

    // ---- the diagnostics zip ----
    private val summary = Diagnostics.Summary(
        rgfVersion = "1.0.1", maker = "AYN", model = "Odin 3 Portal", device = "odin3", product = "odin3_portal", android = "15", sdk = 35,
        buildDisplay = "AP3A.240905.015", fingerprint = "AYN/odin3/odin3:15/AP3A.240905.015/123:user/release-keys", securityPatch = "2025-09-05",
        gpu = "Qualcomm, Adreno (TM) 830, OpenGL ES 3.2 V@0800.20", displays = listOf("0 Built-in Screen 1920x1080", "2 HDMI Screen 3840x2160"),
        storages = listOf(Diagnostics.Storage("/storage/emulated/0", 64L shl 30, 256L shl 30), Diagnostics.Storage("/storage/75D7-DC5F", 3L shl 29, 512L shl 30)),
        apps = listOf(Diagnostics.AppVersion("PPSSPP", "org.ppsspp.ppsspp", "1.20.4"), Diagnostics.AppVersion("ARMSX2", "com.armsx2", "3.0.0.1"),
            Diagnostics.AppVersion("Eden", "dev.eden.eden_emulator", null)),
        overlays = Diagnostics.overlays(listOf("org.ppsspp.ppsspp", "com.odin.gameassistant", "com.maker.gamespace")),
        accessibility = listOf("com.retrogodfox.rgfsetup/.TapHelperService"),
    )

    @Test fun zipName() {
        assertEquals("RGF-diagnostics-20261202-0905.zip", Diagnostics.zipName(java.util.GregorianCalendar(2026, 11, 2, 9, 5).time))
    }
    @Test fun overlays_knownAndSuggested() {
        assertEquals(listOf("com.maker.gamespace (name suggests an overlay)", "com.odin.gameassistant (AYN game assistant)"),
            Diagnostics.overlays(listOf("org.ppsspp.ppsspp", "com.odin.gameassistant", "com.maker.gamespace", "com.android.systemui")))
        assertTrue(Diagnostics.overlays(listOf("org.ppsspp.ppsspp")).isEmpty())
    }
    @Test fun summary_hasEveryFact() {
        val t = Diagnostics.summaryText(summary)
        for (want in listOf(
            "RGF Setup version: 1.0.1", "Maker and model: AYN Odin 3 Portal", "Device: odin3 | product odin3_portal", "Android: 15 (sdk 35)",
            "Build fingerprint: AYN/odin3/odin3:15/AP3A.240905.015/123:user/release-keys", "GPU: Qualcomm, Adreno (TM) 830", "Displays: 2",
            "  2 HDMI Screen 3840x2160", "  /storage/emulated/0: 64.0 GB free of 256.0 GB", "  /storage/75D7-DC5F: 1.5 GB free of 512.0 GB",
            "(2 of 3 installed)", "  PPSSPP (org.ppsspp.ppsspp): 1.20.4", "  Eden (dev.eden.eden_emulator): not installed",
            "  com.odin.gameassistant (AYN game assistant)", "  com.retrogodfox.rgfsetup/.TapHelperService",
        )) assertTrue(want, t.contains(want))
    }
    @Test fun summary_redacted_keepsVersionsAndMasksTheCard() {
        val t = Redact.text(Diagnostics.summaryText(summary), k)
        assertTrue(t.contains("  ARMSX2 (com.armsx2): 3.0.0.1"))
        assertTrue(t.contains("  /storage/<card>: 1.5 GB free of 512.0 GB"))
        assertTrue(t.contains("Build fingerprint: AYN/odin3/odin3:15/AP3A.240905.015/123:user/release-keys"))
        assertFalse(t.contains("75D7"))
    }
    @Test fun zip_holdsEveryFile_redacted() {
        val out = ByteArrayOutputStream()
        Diagnostics.zip(out, listOf(
            "summary.txt" to Diagnostics.summaryText(summary),
            "run-log.txt" to "picker: it opened in Robin's Odin > Roms already\nstorage /storage/75D7-DC5F: games none\n",
            "device-report.txt" to "manufacturer=AYN brand=AYN model=Odin 3 Portal\n",
            "blackbox/org.ppsspp.ppsspp.txt" to "PPSSPP setup: stopped\non screen: Signed in as FoxPlayer99 | Settings\n",
            "blackbox/org.ppsspp.ppsspp.txt" to "the same name from the other storage\n",
        ), k)
        val got = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { z ->
            while (true) { val e = z.nextEntry ?: break; got[e.name] = z.readBytes().toString(Charsets.UTF_8) }
        }
        assertEquals(listOf("summary.txt", "run-log.txt", "device-report.txt", "blackbox/org.ppsspp.ppsspp.txt", "blackbox/org.ppsspp.ppsspp-2.txt"), got.keys.toList())
        assertEquals("picker: it opened in (this handheld) > Roms already\nstorage /storage/<card>: games none\n", got["run-log.txt"])
        assertEquals("manufacturer=AYN brand=AYN model=Odin 3 Portal\n", got["device-report.txt"])
        val all = got.values.joinToString("\n")
        for (secret in listOf("Robin", "75D7-DC5F", "FoxPlayer99")) assertFalse(secret, all.contains(secret))
    }

    // ---- wiring, read from the source ----
    private fun src(name: String): String {
        val rel = "src/main/java/com/example/sdcardautoloadforandroidsetup/$name"
        return listOf(File(rel), File("app/$rel")).first { it.isFile }.readText()
    }
    @Test fun everyExportGoesThroughRedact() {
        val vm = src("ui/MainViewModel.kt")
        assertTrue(vm.contains("private fun scrub(text: String): String = com.example.sdcardautoloadforandroidsetup.data.Redact.text(text, redactKnown())"))
        assertTrue(vm.contains("return scrub(buildString {")) // the exported log
        assertTrue(vm.contains("writeText(scrub(deviceReportText(shell = true)))")) // the device report on the card
        assertTrue(vm.contains("diag.zip(zip.outputStream(), entries, known)")) // the diagnostics zip
    }
    @Test fun oneExportButton_noNewPermission_noEmail() {
        val ui = listOf("ui/WizardScreen.kt", "ui/ResultsScreen.kt", "ui/Support.kt").joinToString("\n") { src(it) }
        assertFalse(ui.contains("Text(\"Export log\")"))
        // 22 Dec 2026 (translations): the button text is in strings.xml.
        assertEquals(3, Regex("Text\\(stringResource\\(R\\.string\\.ui_export_diagnostics\\)\\)").findAll(ui).count())
        assertTrue(listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText().contains("<string name=\"ui_export_diagnostics\">Export diagnostics</string>"))
        assertTrue(ui.contains("viewModel.exportDiagnosticsThen { f -> shareLogFile(context, viewModel, f) }"))
        val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+\\.[A-Za-z]{2,}")
        for (f in listOf("ui/WizardScreen.kt", "ui/ResultsScreen.kt", "ui/Support.kt", "data/Redact.kt", "data/Diagnostics.kt"))
            assertFalse(f, email.containsMatchIn(src(f)))
    }
}
