package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.BoxRules
import com.example.sdcardautoloadforandroidsetup.data.BoxRules.Kind
import com.example.sdcardautoloadforandroidsetup.data.BoxRules.Raw
import com.example.sdcardautoloadforandroidsetup.data.BoxRules.Win
import com.example.sdcardautoloadforandroidsetup.data.WindowRules
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Saved uiautomator screens as [BoxRules] windows: the same tree rules as on the handheld. */
internal object Dumps {
    fun wins(f: File): List<Win> {
        val text = f.readText(); if (!text.contains("<node")) return emptyList()
        // A dump can have a line of tool output after it.
        val xml = text.substring(text.indexOf('<'), text.lastIndexOf('>') + 1)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
        fun kids(e: org.w3c.dom.Node) = (0 until e.childNodes.length).map { e.childNodes.item(it) }.filterIsInstance<org.w3c.dom.Element>()
        fun box(e: org.w3c.dom.Element) = Regex("-?\\d+").findAll(e.getAttribute("bounds")).map { it.value.toInt() }.toList().let { if (it.size == 4) it else listOf(0, 0, 0, 0) }
        fun win(top: org.w3c.dom.Element, type: Int, layer: Int, b: List<Int>): Win {
            val raw = mutableListOf<Raw>()
            fun walk(e: org.w3c.dom.Element, parent: Int) {
                val r = box(e); val cls = e.getAttribute("class"); fun on(a: String) = e.getAttribute(a) == "true"
                raw += Raw(e.getAttribute("text").ifEmpty { e.getAttribute("content-desc") }, e.getAttribute("resource-id"), cls, on("clickable"), cls.endsWith("EditText"), on("checkable"), on("enabled"), r[0], r[1], r[2], r[3], parent)
                val me = raw.lastIndex
                kids(e).filter { it.tagName == "node" }.forEach { walk(it, me) }
            }
            walk(top, -1)
            return Win(top.getAttribute("package"), type, layer, b[0], b[1], b[2], b[3], BoxRules.elements(raw))
        }
        val root = doc.documentElement
        if (root.tagName == "displays") {
            val main = kids(root).first()
            return kids(main).flatMap { w -> kids(w).flatMap { h -> kids(h).filter { it.tagName == "node" }.map { win(it, if (w.getAttribute("type").contains("SYSTEM")) 3 else if (w.getAttribute("type").contains("INPUT")) 2 else 1, w.getAttribute("layer").toInt(), box(w)) } } }
        }
        return kids(root).filter { it.tagName == "node" }.mapIndexed { i, n -> win(n, 1, i, box(n)) }
    }
}

/** 1.1 slice 1 (PLAN_1.1_INTELLIGENT_SETUP.md 3.9): what is a box, and the one button that closes it. */
class BoxRulesTest {
    private fun f(name: String) = File(javaClass.classLoader!!.getResource("crawl/boxes/$name.xml")!!.toURI())
    private fun ask(name: String, pkg: String) = BoxRules.classify(Dumps.wins(f(name)).filter { it.pkg == pkg || it.type != 1 }, pkg, 1920, 1080)

    private val duck = "com.github.stenzek.duckstation"
    private val duckText = "This DuckStation update includes:\n\n - Performance improvements\n - Disc changing for bin/cue\n - Post-processing shaders (GLSL+Reshade)\n - Enhancement compatibility improvements\n" +
        " - New, faster recompiler (NewRec, still experimental)\n - Switch to rc_client for RetroAchievements\n - Unify hardware renderers\n\nNo configuration changes are required."
    /** SYNTHETIC: built from the words saved on the RG DDS (17 Dec); the box's own tree was not saved. */
    private fun box(text: String = duckText, buttons: List<String> = listOf("Close"), extra: List<Raw> = emptyList(), w: Int = 1200, h: Int = 720, type: Int = 1): Win {
        val raw = mutableListOf(Raw("", "", "android.widget.FrameLayout", false, false, false, true, w / 5, h / 8, w * 4 / 5, h * 7 / 8, -1),
            Raw(text, "android:id/message", "android.widget.TextView", false, false, false, true, w / 5, h / 8, w * 4 / 5, h / 2, 0))
        buttons.forEachIndexed { i, b -> raw += Raw(b, "android:id/button${i + 1}", "android.widget.Button", true, false, false, true, w / 5 + i * w / 12, h * 3 / 4, w / 5 + (i + 1) * w / 12, h * 5 / 6, 0) }
        raw += extra
        return Win(duck, type, 1, w / 5, h / 8, w * 4 / 5, h * 7 / 8, BoxRules.elements(raw))
    }
    private fun v(b: Win, w: Int = 1200, h: Int = 720) = BoxRules.classify(listOf(b), duck, w, h)
    private fun node(text: String, cls: String, editable: Boolean = false) = Raw(text, "", cls, false, editable, false, true, 300, 400, 500, 440, 0)

    /** 76y74, SYNTHETIC (Fable review): a notice that also offers a No is told No, never OK; a box about clearing or signing out is left alone. */
    @Test fun notice_withCancel_isToldCancel_andClearOrSignOutIsLeftAlone() {
        v(box("What's new in 2.1\nInstall now?", listOf("OK", "Cancel"))).let { assertNotEquals("OK", it.press?.text) }
        v(box("What's new in 2.1", listOf("Got it", "Later"))).let { assertEquals("Later", it.press?.text) }
        assertNull(v(box("Clear all data?", listOf("OK"))).press)
        assertNull(v(box("Log out of your account?", listOf("OK"))).press)
        assertEquals("OK", v(box("What's new: the log output is shorter", listOf("OK"))).press?.text) // "log output" is no log-out (review 76y75)
        assertNull(v(box("You have been signed out", listOf("OK"))).press)
        assertNull(v(box("Changes will be discarded", listOf("OK"))).press)
        v(box()).let { assertEquals("Close", it.press?.text) } // the plain notice still closes
        // 76y78, from the Odin 3 Portal screen (PokeDaisy 1.7.1): a NEW-feature box is told Not now, never Turn on.
        assertEquals("Not now", v(box("NEW: EXPAND\nSee more of the world around you. EXPAND draws the map past the game's edges, so the whole screen is the game: no black bars, nothing stretched.", listOf("Not now", "Turn on"))).press?.text)
    }

    /** 30 Dec, SYNTHETIC from the words saved on the RG 47G1 (Azahar RF): a title naming a version, a risky word in the change list. */
    @Test fun aVersionThatIsAvailable_isToldLater() {
        val text = "Azahar RF 097eb754f is available\nChanges since 333d9c782\nsave data is kept"
        v(box(text, listOf("Later", "Download and install"))).let { assertEquals(Kind.UPDATE, it.kind); assertEquals("Later", it.press?.text) }
        assertNull(v(box(text, listOf("Download and install"))).press)
        assertNull(v(box(text, listOf("Later", "Delete"))).press)
        assertNull(v(box("Free space is available\nsave data will be moved", listOf("Later", "Download"))).press)
    }

    /** 76y64, SYNTHETIC from the words saved on the RG DDS (Joey64 0.2.17, 17 Dec): a long change list full of risky words, and a plain Later. */
    @Test fun updateOffer_isToldLater_whateverItsChangeListSays() {
        val list = node("What's new in 0.2.17\n\nRestoring a backup finishes writing in-game saves first. Deleting a settings file on one device now removes its copy. 30% faster loading. Sign in to RetroAchievements. Download the apk below.", "android.widget.TextView")
        val b = v(box("Update available", listOf("Update", "Later"), listOf(list)))
        assertEquals(Kind.UPDATE, b.kind); assertEquals("Later", b.press?.text)
        assertEquals("Not now", v(box("A new version is available", listOf("Yes, update", "Not now"), listOf(list))).press?.text)
        // No plain "No", a button of another kind, or a title that offers no update: nothing is pressed.
        assertNull(v(box("Update available", listOf("Update", "Restart"), listOf(list))).press)
        assertNull(v(box("Update available", listOf("Delete my saves", "Later"), listOf(list))).press)
        assertNull(v(box("Your saves will be deleted", listOf("OK", "Later"))).press)
    }

    /** 28 Dec, the words and places of ARMSX2 3.1's box on the Flip 2 (read by RGF's own helper): told Not now; the page behind and the card are press areas. */
    @Test fun armsx2DriverOffer_isToldNotNow() {
        fun n(text: String, click: Boolean, l: Int, t: Int, r: Int, b: Int, parent: Int) = Raw(text, "", if (text.isEmpty()) "android.view.View" else "android.widget.TextView", click, false, false, true, l, t, r, b, parent)
        fun win(title: String, vararg buttons: String): Win {
            val raw = mutableListOf(n("", true, 0, 0, 1920, 1080, -1), n("", true, 389, 127, 1532, 954, 0), n(title, false, 488, 226, 839, 268, 1),
                n("ARMSX2 builds its own graphics driver for your GPU. It is the driver the emulator is tuned for.", false, 488, 286, 1433, 375, 1), n("In use now: System driver", false, 488, 398, 864, 437, 1),
                n("Custom Turnip driver for ARMSX2 (Adreno 6xx/7xx/8xx) axfl3-012", false, 520, 492, 1401, 574, 1), n("You can skip this. The same driver is in Settings, under GPU driver.", false, 488, 672, 1330, 706, 1))
            buttons.forEachIndexed { i, b -> val x = 814 + i * 227; raw += n("", true, x, 748, x + 204, 856, 1); raw += n(b, false, x + 41, 782, x + 163, 821, raw.lastIndex) }
            return Win("com.armsx2", 1, 1, 0, 0, 1920, 1080, BoxRules.elements(raw))
        }
        fun ask(w: Win) = BoxRules.classify(listOf(w), "com.armsx2", 1920, 1080)
        ask(win("ARMSX2's GPU driver", "Not now", "Download and install")).let { assertEquals(it.reason, "Not now", it.press?.text); assertEquals(Kind.DRIVER, it.kind) }
        assertNull(ask(win("ARMSX2's GPU driver", "Download and install")).press)
        assertNull(ask(win("ARMSX2's GPU driver", "Not now", "Reset")).press)
        assertNull(ask(win("Pick a folder", "Not now", "Download and install")).press)
    }

    /** 76y64 (NetherSX2, RG DDS): a page whose numbers move is waited for; a long text that names a number is none. */
    @Test fun progress_isReadFromItsNumbers() {
        assertEquals("37%|19/51", BoxRules.progressOf(box("Scanning 'Robotech.iso'...", emptyList(), listOf(node("37%", "android.widget.TextView"), node("19/51", "android.widget.TextView")))))
        assertNull(BoxRules.progressOf(box("Add your games folder", listOf("OK"))))
        assertNull(BoxRules.progressOf(null))
    }


    @Test fun duckStationsBoxIsClosed() {
        v(box()).let { assertEquals(Kind.NOTICE, it.kind); assertEquals("Close", it.press?.text) }
        for (b in listOf("Dismiss", "OK", "Got it", "CLOSE")) assertEquals(b, v(box(buttons = listOf(b))).press?.text)
        assertEquals("Close", v(box(buttons = listOf("View changelog", "Close"))).press?.text)
        for ((w, h) in listOf(640 to 480, 720 to 720, 1200 to 720, 1080 to 1920, 2560 to 1600)) assertEquals("$w x $h", "Close", v(box(w = w, h = h), w, h).press?.text)
    }

    @Test fun nothingIsPressedWhenItIsNotSafe() {
        for (b in listOf("Reset", "Update", "Yes", "Install", "Allow", "Schließen")) assertNull(b, v(box(buttons = listOf(b))).press)
        assertNull(v(box(text = "$duckText\nAll save data will be deleted.")).press)
        assertNull(v(box(text = "This cannot be undone", buttons = listOf("OK"))).press)
        assertNull(v(box(text = "The memory card format changed", buttons = listOf("OK"))).press)
        assertNull(v(box(buttons = listOf("Close", "Try it", "Tell me more"))).press)
        assertEquals(Kind.NOT_A_BOX, v(box(extra = listOf(node("", "android.widget.ProgressBar")))).kind)
        assertEquals(Kind.NOT_A_BOX, v(box(extra = listOf(node("45%", "android.widget.TextView")))).kind)
        assertEquals(Kind.NOT_A_BOX, v(box(text = "Downloading what's new", buttons = listOf("Cancel"))).kind)
        assertEquals(Kind.NOT_A_BOX, v(box(extra = listOf(node("", "android.widget.EditText", editable = true)))).kind)
        // A full-screen page with one OK is the app's own page, not a box.
        assertNull(BoxRules.classify(listOf(box(text = "Data folder", buttons = listOf("OK")).copy(l = 0, t = 0, r = 1200, b = 720)), duck, 1200, 720).press)
        // A wizard page holding only "Continue" is not a notice.
        assertNull(v(box(text = "Welcome to the app. Let's get you set up.", buttons = listOf("Continue"))).press)
    }

    @Test fun aChangeListMayNameWhatItChanged() {
        val log = "What's new\n- Removed the old renderer\n- Fixed sign-in\n- Reset button added\n- Restored memory card support"
        assertEquals("Close", v(box(text = log)).press?.text)
        // The same words about now, or a second choice, stop it.
        assertNull(v(box(text = "$log\nYou must reset your settings.")).press)
        assertNull(v(box(text = log, buttons = listOf("Close", "Reset"))).press)
    }

    @Test fun neverAWordThatDoesSomething() {
        for (b in listOf("Update", "Upgrade", "Install", "Download", "Yes", "Enable", "Send", "Share", "Upload", "Open", "Get started", "Start", "Next", "Save", "Apply", "Confirm",
            "Delete", "Erase", "Wipe", "Format", "Reset", "Uninstall", "Remove", "Buy", "Purchase", "Pay", "Subscribe", "Sign in", "Log in", "Register", "Allow", "Grant", "Pair", "Agree", "Accept", "Restart", "Restore")) {
            assertTrue(b, BoxRules.never(b)); assertNull(b, v(box(buttons = listOf(b))).press)
        }
        for (b in listOf("Got it", "Later", "Skip this version", "Not now", "No thanks")) assertFalse(b, BoxRules.never(b))
    }

    @Test fun updateOffersGetNo() {
        ask("consolelauncher__update__thor", "com.k2.consolelauncher").let { assertEquals(Kind.UPDATE, it.kind); assertEquals("Later", it.press?.text) }
        ask("consolelauncher__update__flip2", "com.k2.consolelauncher").let { assertEquals(Kind.UPDATE, it.kind); assertEquals("Later", it.press?.text) }
        ask("vita3k__update__flip2b", "org.vita3k.emulator").let { assertEquals(Kind.UPDATE, it.kind); assertEquals("Cancel", it.press?.text) }
    }

    @Test fun lemonsCoffeeBoxOnFourScreens() {
        for (p in listOf("rg405v", "classic", "konkr", "phone")) ask("lemon__enjoying__$p", "dev.lemon.lemon_emulator").let { assertEquals("$p ${it.reason}", "Not now", it.press?.text); assertEquals(Kind.RATE, it.kind) }
    }

    @Test fun ordinaryPagesAreLeftAlone() {
        for ((n, p) in listOf("lemon__welcome__avd720" to "dev.lemon.lemon_emulator", "lemon__warning-skip__avd720" to "dev.lemon.lemon_emulator", "lemon__done__avd720" to "dev.lemon.lemon_emulator",
            "lemon__library__avd720" to "dev.lemon.lemon_emulator", "edenduo__import-or-fresh__rgdds" to "dev.igawa6.edenduo", "duckstation__library__rgdds" to duck))
            assertNull(n, ask(n, p).press)
        val joey = Dumps.wins(f("joey64__login__rgdds"))
        assertNull(BoxRules.classify(joey, joey.first().pkg, 1200, 720).press)
    }

    @Test fun aCloseBesideAnInfoLink() {
        ask("edenduo__keys-missing__avd720", "dev.igawa6.edenduo").let { assertEquals(it.reason, "Close", it.press?.text) }
        // RG DDS 17 Dec: "... can stay stuck while loading ..." inside a sentence is not a progress line.
        ask("lemon__keys-older__rgdds", "dev.lemon.lemon_emulator").let { assertEquals(it.reason, "Close", it.press?.text) }
        assertNull(v(box(text = "Loading game list", buttons = listOf("OK"))).press)
        assertNull(v(box(text = "Shaders 45%", buttons = listOf("OK"))).press)
        assertEquals("OK", v(box(text = "No games found yet", buttons = listOf("Help", "OK"))).press?.text)
        assertNull(v(box(text = "No games found yet", buttons = listOf("Choose folder", "OK"))).press) // the other button does something
    }

    @Test fun whatIsOnTopDecides() {
        val b = box()
        assertEquals("another app is in front", BoxRules.classify(listOf(b, b.copy(pkg = "com.other", layer = 5)), duck, 1200, 720).reason)
        assertEquals("a system window is on top", BoxRules.classify(listOf(b, Win("com.android.systemui", 3, 9, 0, 0, 1200, 700, emptyList())), duck, 1200, 720).reason)
        assertEquals("nothing readable", BoxRules.classify(emptyList(), duck, 1200, 720).reason)
        val p = v(b).press!!
        assertEquals("its button is covered", BoxRules.classify(listOf(b, Win("com.android.systemui", 3, 9, p.l, p.t, p.r, p.b, emptyList())), duck, 1200, 720).reason)
    }

    @Test fun androidsFullScreenHintIsClosed() {
        val items = Dumps.wins(f("android__full-screen-hint__avd720")).flatMap { w -> w.els.map { WindowRules.Seen(it.text, w.pkg) } }
        WindowRules.decide(items, "com.ruby.wavelauncher")!!.let { assertEquals("Got it", it.button); assertEquals("com.android.systemui", it.inPkg) }
    }

    @Test fun theScriptsOwnBoxIsTheScripts() {
        assertNotNull(BoxRules.scriptKnows(listOf("Update Available", "Cancel"), listOf("^Update Available$")))
        assertNull(BoxRules.scriptKnows(listOf("What's new", "Close"), listOf("^Add Game Directory$", "(broken")))
    }
}

/** Every saved screen of every app (skipped on a PC without them): a press needs a person's yes in corpus-approved.tsv. */
class BoxCorpusTest {
    @Test fun noNormalPageIsEverCalledABox() {
        val maps = File(System.getProperty("user.home") + "/GoldenCardBuild/maps")
        org.junit.Assume.assumeTrue("maps not on this PC", maps.isDirectory)
        val approved = javaClass.classLoader!!.getResource("crawl/boxes/corpus-approved.tsv")?.readText().orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
        val out = StringBuilder(); val fresh = mutableListOf<String>(); var n = 0; var boxes = 0; var bad = 0
        // A folder of saved screens is one handheld: its biggest page is the screen (a box on its own reads smaller).
        val size = HashMap<File, Pair<Int, Int>>()
        fun screenOf(x: File) = size.getOrPut(x.parentFile) { x.parentFile.listFiles()!!.filter { it.name.endsWith(".xml") }.flatMap { try { Dumps.wins(it) } catch (_: Exception) { emptyList() } }.let { w -> (w.maxOfOrNull { it.r } ?: 1) to (w.maxOfOrNull { it.b } ?: 1) } }
        for (d in maps.listFiles()!!.filter { it.isDirectory && it.name.contains('.') }) for (x in d.walkTopDown().filter { it.name.endsWith(".xml") }) {
            val wins = try { Dumps.wins(x) } catch (_: Exception) { bad++; continue }
            n++
            // The saved dump can hold a second screen's app; the one of this folder is what a script would look at.
            val own = wins.filter { it.pkg == d.name }.ifEmpty { continue }
            val v = BoxRules.classify(own, d.name, screenOf(x).first, screenOf(x).second)
            if (v.kind == Kind.NOT_A_BOX) continue
            out.append("${x.relativeTo(maps).invariantSeparatorsPath}\t${v.kind}\t${v.reason}\t${v.title}\t${v.buttons}\t${v.press?.text}\n")
            val p = v.press ?: continue
            boxes++
            assertFalse("${x.name}: ${p.text}", BoxRules.never(p.text))
            val line = "${d.name}\t${v.kind}\t${v.title}\t${p.text}"
            if (line !in approved) fresh += line
        }
        File("build/reports").mkdirs(); File("build/reports/box-corpus.tsv").writeText(out.toString())
        println("box corpus: $n screens, $boxes would be pressed, $bad unreadable")
        assertTrue("read and approve or fix the rule (${fresh.size}):\n" + fresh.distinct().joinToString("\n"), fresh.isEmpty())
    }

}
