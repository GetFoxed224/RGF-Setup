package com.example.sdcardautoloadforandroidsetup.data

/**
 * Tap scripts: step lists the tap helper runs inside an emulator, found by exploring its
 * screens on a Retroid Pocket Flip 2 (22 Nov 2026). Every press is limited to that emulator's
 * own windows, each press is followed by a check that the next screen appeared, and a missing
 * button stops the script (with a screen dump in the log) instead of tapping blindly.
 * English system language only for now.
 */
object TapScripts {

    sealed class Step {
        /** Press the element whose label matches [regex] (scrolls to find it). [inPkg] overrides the app (e.g. the folder picker). */
        data class Press(val regex: String, val exact: Boolean = true, val optional: Boolean = false, val inPkg: String? = null, val scroll: Boolean = true) : Step()
        /** Press the element whose view id ends with [idSuffix] (unlabelled buttons). */
        data class PressId(val idSuffix: String) : Step()
        /** In the system file picker: go to the card and choose the file found for FirmwareFinder key [key]. */
        data class PickFile(val key: String) : Step()
        /** Run [then] only if FirmwareFinder found [key] on the card. */
        data class IfFile(val key: String, val then: List<Step>) : Step()
        /**
         * If a [target] button sits under [heading] (above the next of [headings]), press it and run
         * [then]; swipes the list to find the heading. No button = already done, nothing to do.
         */
        data class IfButtonBelow(val heading: String, val target: String, val headings: String, val then: List<Step>, val done: String) : Step()
        /** Wait until [rel] exists on the SD card (proof that a native-UI app did what was asked). */
        data class WaitCardPath(val rel: String, val timeoutMs: Long = 15_000) : Step()
        /**
         * Press a button on the handheld's own controller (a real input event from its device, so
         * apps that listen for "press a button on your controller" accept it). [linuxCode] is the
         * Linux key code, e.g. 304 south, 305 east, 316 mode, 317 L3, 318 R3.
         */
        data class PadButton(val linuxCode: Int) : Step()
        /** In the system file picker: Downloads -> the file named [name]. */
        data class PickDownload(val name: String) : Step()
        /** Type [text] into the focused field (letters, digits, '-', '_' and '.' only). */
        data class TypeText(val text: String) : Step()
        /** Swipe the screen up once (lists that have no scroll action). */
        object SwipeUp : Step()
        /**
         * Fill a RetroAchievements login box: Golden Card's saved login goes into the fields whose
         * view ids end with [userId] / [passId] by accessibility set-text. Read at run time from
         * [raCredentials], so the password is never in a script, a shell command or the log.
         */
        data class FillRaLogin(val userId: String, val passId: String) : Step()
        /** Put [text] in the text box whose view id ends with [idSuffix] ("" = the first text box on screen). */
        data class SetText(val idSuffix: String, val text: String) : Step()
        /** Set the switch in the settings row titled [title] to [on] (a missing row is skipped; one that won't move is noted). */
        /** [absentOk]: not every app that shares the script has this switch. */
        data class SetSwitch(val title: String, val on: Boolean, val absentOk: Boolean = false) : Step()
        /** In the folder picker: the card's folder for [system] under whatever name the card uses (see [RomFolders]). */
        data class PickRomFolder(val system: String) : Step()
        /** Press the element whose view id ends with [idSuffix], on screen or cut off below it. */
        data class PressIdAnywhere(val idSuffix: String) : Step()
        /** Press the last visible element labelled exactly [regex] (the button, when the page title says the same). */
        data class PressLast(val regex: String) : Step()
        /**
         * Press [regex] in a long list: keeps scrolling forward for up to [tries] x 8 pages. [onward]: the list is
         * worked through in order, so look ahead of where it is first, and only then from its start.
         */
        data class PressFar(val regex: String, val tries: Int = 6, val onward: Boolean = false) : Step()
        /**
         * Bring something matching [regex] into view with the row finder ([findRow]: read first, true top, page down to the
         * real end); stops with [why] if it never shows (proof at the end of a script). [maxSwipes] bounds the pages moved.
         */
        data class Seek(val regex: String, val why: String, val maxSwipes: Int = 15) : Step()
        /**
         * Tick the row matching [regex] in a long list, wherever it is: scrolls on, then from the top, and if the
         * list won't scroll by itself, with the D-pad. A ticked row is left ticked. [what] names it if it's missing.
         */
        data class Tick(val regex: String, val what: String, val done: String? = null) : Step()
        /** Something done by Golden Card itself between presses; returns what went wrong, or null. */
        class Do(val act: () -> String?) : Step()
        /** Scroll every list on screen back to its start (so later presses can scroll forward to anything). */
        object ScrollToStart : Step()
        /** Back to the top of a page: to the true top (up-and-down lists only), then swipe down until [regex] shows (up to [maxSwipes], stops when nothing moves); fails if it never does. */
        data class Top(val regex: String, val maxSwipes: Int = 12) : Step()
        /** Read back the switch in the row titled [title]: if it isn't [on], set it once more; still not, stop with a clear failure. */
        data class SwitchIs(val title: String, val on: Boolean) : Step()
        /** Press the tab labelled exactly [label], scrolling a sideways tab bar to it if needed. */
        data class PressTab(val label: String) : Step()
        /** Bring the row labelled [regex] into view with the row finder ([findRow], up to [maxSwipes] pages), then press it. For long lists. */
        data class Find(val regex: String, val maxSwipes: Int = 15) : Step()
        /** Log what is on screen (for working out the next steps of a new script). */
        object Dump : Step()
        /** 76w (Moto G57, 6 Dec): Android's own password box ("Save password?", "Use saved password?") over a sign-in: Not now. Never types in it. */
        object ClearPasswordPopup : Step()
        /** Wait a fixed time (screens that change by themselves). */
        data class Pause(val ms: Long) : Step()
        /** Run [then] only if something matching [regex] is on screen. */
        data class IfShown(val regex: String, val then: List<Step>, val inPkg: String? = null) : Step()
        /** In Android's folder picker: go to the SD card, open [path] (folder names), then "Use this folder". */
        /** [root]: the storage it is on (null = the SD card; internal storage is chosen by its own name). */
        data class PickFolder(val path: List<String>, val root: String? = null) : Step()
        /** Run [then] only if the checkbox/switch whose view id ends with [idSuffix] is ticked. */
        data class IfChecked(val idSuffix: String, val then: List<Step>) : Step()
        /** Run [then] only if that checkbox/switch is there and not ticked. */
        data class IfNotChecked(val idSuffix: String, val then: List<Step>) : Step()
        /** Run [then]; if it stops, carry on anyway (optional extras). */
        data class Try(val then: List<Step>) : Step()
        /** Run [then] only if an enabled element matching [regex] is on screen (greyed-out = already done). */
        data class IfEnabled(val regex: String, val then: List<Step>) : Step()
        /** Run [then] only if nothing matching [regex] is on screen. */
        data class IfNotShown(val regex: String, val then: List<Step>) : Step()
        /** Wait for something matching [regex] to appear ([why]: what to report if it doesn't). */
        data class WaitFor(val regex: String, val timeoutMs: Long = 8_000, val optional: Boolean = false, val why: String? = null) : Step()
        /** Wait for something matching [regex] to disappear, e.g. a dialog closing ([why]: what to report if it doesn't). */
        data class WaitGone(val regex: String, val timeoutMs: Long = 8_000, val why: String? = null) : Step()
        /** Press a gamepad button (Android key code) through Shizuku, for "press A on your controller" prompts. */
        data class GamepadKey(val keyCode: Int) : Step()
        /** 23 Dec (OCR, [ScreenText]): wait for words on a screen the app draws itself (Android can't read it). A check only: never scrolls (a swipe could move a key-driven app's choice). */
        data class SeeText(val regex: String, val timeoutMs: Long = 15_000) : Step()
        /** 23 Dec (OCR): tap the words matching [regex] on such a screen, scrolling to look for them (small screens); with [next], that text must then show (else one more tap). */
        data class TapText(val regex: String, val next: String? = null, val timeoutMs: Long = 15_000) : Step()
        /**
         * A long job the app runs by itself has started (a download, an import, a compile): unless [done] already shows,
         * the app is left running in the background and the run goes on with the other apps; it is opened again later and,
         * once [done] shows, the steps after this one are done ([what]: the job, for the progress line).
         */
        data class Park(val done: String, val what: String) : Step()
        /** Run [then] only if the app holds no saved access to [system]'s games folder (read fresh; unknown = left alone). */
        data class IfNoGrant(val system: String, val then: List<Step>) : Step()
        /** Run [then] only if [test] says so when the step is reached ([what]: for the steps list). */
        class When(val what: String, val test: () -> Boolean, val then: List<Step>) : Step()
    }

    /** Thrown by [Step.Park]: [rest] = the steps still to do, collected on the way out of nested step lists. */
    private class ParkSignal(val done: String, val what: String, val rest: List<Step>) : Exception()

    /** An app left running with a job in progress: what is left to do once [done] shows. */
    class Parked(val script: Script, val pad: Pad, val rest: List<Step>, val done: String, val what: String,
                 var progress: String, var moved: Long, val notes: List<String>) {
        /** When it was last looked at, and when it was parked (review finding 5: the stall clock and the 3 h cap). */
        var lastLook: Long = moved
        val parkedAt: Long = moved
    }

    /** Set by [run] when it returns [PARKED]. */
    @Volatile var lastParked: Parked? = null
    const val PARKED = "left running"

    /**
     * Test 74v (RP4 Pro V1.0.0.167, 3 Dec 2026): this firmware marks every permission of a sideloaded app REVIEW_REQUIRED, so
     * the app's first launch shows Android's "Choose what to allow <app> to access" screen (permissioncontroller
     * ReviewPermissionsActivity). Nothing answered it, so it stayed in front and the next 8 apps "didn't open". The flag is
     * cleared before RGF opens an app (pm clear-permission-flags ... review-required): grants are left as Android set them.
     */
    fun clearPermissionReview(pkg: String) {
        val p = ShizukuShell.q(pkg)
        ShizukuShell.run(Build72cRules.clearReviewCommand(p))
    }
    /** Test 74r (D2a, owner 2 Dec): Daijishō's restored data was cleared; its setup is run once more from the start. */
    const val RERUN = "cleared, run it again"
    /** Test 74r: apps whose restored data this run cleared (once each per run). */
    val clearedThisRun: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /** The handheld's built-in controller: its name, and the key code of its east (right) face button. */
    data class Pad(
        val name: String,
        val eastKeyCode: Int,
        val cardLabel: String = "",
        /** FirmwareFinder key -> the file's path on the card, as folder names then the file name. */
        val files: Map<String, List<String>> = emptyMap(),
        /** The SD card's root folder. */
        val cardRoot: String = "",
        /** The user's gamer name for local profiles (not a login; empty = leave profiles to the user). */
        val gamertag: String = "",
        /** File name in Download/ of the newest Mr Purple Turnip zip (empty = not an Adreno handheld, or not fetched). */
        val turnipZip: String = "",
        /** The built-in pad has no analog sticks (D-pad only). */
        val dpadOnly: Boolean = false,
        /** Names internal storage may have in the picker's side menu (the device's name, "Internal storage"...). */
        val internalLabels: List<String> = emptyList(),
        /** 72p (Flip 2 72o: "disk" taken for internal storage with no card chosen): the picker names of every mounted removable
         *  volume (cards, USB): never internal storage, whichever storage the games are on. */
        val removableLabels: List<String> = emptyList(),
        /** 72v (Fix A): each mounted removable volume's root ("/storage/903C-CFC6") -> its picker name ("disk"). */
        val volumeLabels: Map<String, String> = emptyMap(),
        /** 76w (Moto G57, owner 6 Dec): no controller at all (phone/tablet, touch only): the controls scripts still set the games
         *  folder and first-run steps, and leave out the mapping. */
        val noPad: Boolean = false
    )

    /** The system file/folder picker's package (com.android.documentsui, or Google's com.google.android.documentsui). */
    val PICKER: String by lazy {
        val out = try { String(ShizukuShell.run("cmd package resolve-activity --brief -a android.intent.action.OPEN_DOCUMENT_TREE").out) } catch (_: Exception) { "" }
        out.lines().map { it.trim() }.firstOrNull { it.contains("documentsui") && it.contains("/") }?.substringBefore('/')
            ?: listOf("com.google.android.documentsui", "com.android.documentsui").firstOrNull {
                try { String(ShizukuShell.run("pm path $it").out).contains("package:") } catch (_: Exception) { false }
            } ?: "com.android.documentsui"
    }

    /** [cardFolders]: folders created on the SD card ([AppHome]: in Apps, or at the top when already there) before the script runs (data folders it picks). */
    data class Script(
        val name: String,
        val packageName: String,
        val grantLabel: String? = null,
        val cardFolders: List<String> = emptyList(),
        /** Presses keys without reading the screen (native UI): only ever run on a fresh install. */
        val blind: Boolean = false,
        /** Only its FIRST page has nothing to read (a picture): opened = its window is in front, without waiting 15 s for words. Later pages are read as usual. */
        val pictureFirst: Boolean = false,
        /** Only run on an install Golden Card made; an app the owner already had is left as it is. */
        val ownInstallOnly: Boolean = false,
        /** Runtime permissions (android.permission.X names) granted before it runs, so no permission box pops up. */
        val permissions: List<String> = emptyList(),
        /** Types a login: what is on its screen never goes into a log. */
        val sensitive: Boolean = false,
        /** Why there is nothing for it to do on this card (the app isn't opened then), or null. */
        val skip: (pad: Pad) -> String? = { null },
        /** 76o: file/database writes only; the app is never opened (its [Step.Do] steps run, nothing else). */
        val noOpen: Boolean = false,
        val steps: (pad: Pad) -> List<Step>
    )

    /** What [run] returns when the user stopped the run. */
    const val STOPPED = "stopped by you"
    private const val NO_PICKER = "the picker didn't open"
    private const val HELPER_GONE = "the tap helper stopped"

    private const val NO_ROMS = "the card has no Roms folder"

    /** Why a script that only adds [system]'s folder has nothing to do, or null. */
    private fun noFolder(pad: Pad, system: String, name: String): String? = when {
        RomFolders.romsRoot(pad.cardRoot) == null -> NO_ROMS
        RomFolders.find(pad.cardRoot, system) == null -> "no $name folder on the card"
        else -> null
    }

    /** A script that goes on without its folder part says so. */
    private fun noteNoFolder(pad: Pad, system: String, name: String, app: String) {
        noFolder(pad, system, name)?.let { note("$app: $it, so its games folder wasn't set") }
    }

    /** A firmware file that isn't on the card is named (for [Step.Do]: never stops the script). */
    private fun noteMissing(key: String, app: String): String? {
        // 72p (Flip 2 72o: "isn't on the card" while the run was on internal storage, and red): where it looked, info only.
        if (!files.containsKey(key)) note("$app: " + Build72cRules.missingLine(key, "your bios folder", lookedIn(java.io.File(lastPad?.cardRoot.orEmpty()))) +
            " (that part was left out)", problem = false)
        return null
    }

    /** 72p: every BIOS and Download folder RGF looks through, on every storage (the games storage first). */
    internal fun lookedIn(root: java.io.File): String = try {
        (BiosFolders.all(root) + BiosFolders.downloads(root)).map { it.absolutePath }.distinct().joinToString(", ")
    } catch (_: Exception) { "" }.ifEmpty { "no bios or Download folder on any storage" }

    /** 72p: a skip line for an app whose step needs a file the handheld doesn't have (never red; it runs again next time). */
    private fun needsFile(pad: Pad, key: String, what: String = key): String? =
        if (pad.files.containsKey(key)) null else Build72cRules.missingLine(what, "your bios folder", lookedIn(java.io.File(pad.cardRoot)))

    /** 72p: a skip line for a front end whose games folder holds no game files (it would show 0 games). */
    private fun needsGames(dir: java.io.File?): String? =
        if (dir == null || hasGame(dir)) null else GamesFolder.emptyLine("your", dir.absolutePath) + ", then run Set Up again"

    /** Files that front ends and Windows leave in folders with no game. */
    private val NOT_GAMES = setOf("systeminfo.txt", "gamelist.xml", "metadata.txt", "_info.txt", "noload.txt", "desktop.ini", "thumbs.db")

    /** Whether a system's folder holds anything that could be a game (games can be folders of files). */
    private fun hasGame(dir: java.io.File): Boolean = dir.walkTopDown().onEnter { it == dir || !it.name.startsWith(".") }.maxDepth(4)
        .any { it.isFile && !it.name.startsWith(".") && it.name.lowercase() !in NOT_GAMES }

    /**
     * Controller auto-map for the DuckStation / AetherSX2-family layout: menu -> Controller
     * Settings -> port tab -> controller type -> automatic mapping -> pick the built-in pad.
     */
    private fun autoMap(portTab: String, typeLabel: String, mapLabel: String, firstRun: List<Step> = emptyList()): (Pad) -> List<Step> = { pad ->
        if (pad.noPad) firstRun else firstRun + listOf(
            Step.WaitFor("Navigate up", 15_000),
            Step.Press("Navigate up"),
            // The side menu is open once its items show; "Controller Settings" may need scrolling
            // to (DuckStation), which Press does.
            Step.WaitFor("Start BIOS|Start File|Controller Settings"),
            Step.Press("Controller Settings"),
            Step.WaitFor(portTab),
            Step.Press(portTab),
            Step.WaitFor(mapLabel),
            Step.IfNotShown(typeLabel, listOf(
                Step.Try(listOf(
                    Step.Press("Controller Type"),
                    // The list opens scrolled to the current type, so the one wanted may be above it.
                    // "Controller Type" is also the row behind the dialog, so wait for the dialog's Cancel.
                    Step.WaitFor("^Cancel$", 10_000),
                    Step.Pause(800),
                    Step.ScrollToStart,
                    Step.Pause(600),
                    Step.Dump,
                    Step.Press(typeLabel)
                )),
                Step.IfShown("^Cancel$", listOf(Step.Press("Cancel", scroll = false), Step.Pause(800))),
                Step.WaitFor(mapLabel)
            )),
            Step.Press(mapLabel),
            Step.WaitFor("Select Device"),
            Step.Do { pressDevice(pad.name, "^Select Device$|^Cancel$|^OK$") },
            Step.WaitGone("Select Device"),
            // The touch buttons drawn over the game (owner, 25 Nov): off, as the handheld's own buttons are mapped.
            Step.Pause(800),
            Step.Try(listOf(
                Step.PressTab("Touchscreen"),
                Step.WaitFor("^Touchscreen Controller View$"),
                Step.Pause(800),
                Step.IfNotShown("^None$", listOf(
                    Step.Press("Touchscreen Controller View", scroll = false),
                    Step.WaitFor("^Cancel$"),
                    // Its list opens at the current choice; "None" is first, above the edge on small screens (Konkr: Single Analog Pad shown).
                    Step.Seek("^None$", "its None choice wasn't found", 6),
                    Step.Press("None", scroll = false),
                    Step.WaitGone("^Cancel$"),
                    Step.Pause(1_000)
                ))
            )),
            Step.IfNotShown("^None$", listOf(Step.Do { note("its touch buttons couldn't be switched off"); null })),
            Step.GamepadKey(4), Step.Pause(1_200)
        )
    }

    /** A games list that is still empty (DuckStation, NetherSX2): add the card's folder for [system]. Nothing to do once it has one. */
    /**
     * DuckStation (App Settings > Game List > +): adds [system]'s games folder from its game list screen, also when the list is
     * not empty. 75u2 (Classic 75t: DuckStation kept an old primary:ROMs/psx entry, so the card's Roms/Psx with the games was never added).
     */
    private fun fabAdd(system: String): List<Step> = listOf(
        Step.Press("Navigate up", scroll = false), Step.Pause(1_500),
        Step.Press("App Settings"), Step.WaitFor("^Interface$|^Game List$", 10_000), Step.Pause(1_000),
        Step.PressTab("Game List"), Step.Pause(1_500),
        Step.PressId(":id/fab"),
        Step.PickRomFolder(system),
        Step.Pause(2_500),
        Step.IfShown("^(Yes|Scan recursively)$", listOf(Step.Press("Yes|Scan recursively", scroll = false))),
        Step.Pause(1_500),
        Step.GamepadKey(4), Step.Pause(2_000),
        Step.WaitFor("^All Games$", 15_000)
    )

    private fun addGames(pad: Pad, system: String, name: String, app: String): List<Step> {
        val dir = RomFolders.find(pad.cardRoot, system)
        if (dir == null) {
            noteNoFolder(pad, system, name, app)
            return emptyList()
        }
        // With no game in the folder yet the list stays empty, so there is no sign to wait for.
        val proof: List<Step> = if (hasGame(dir)) listOf(
            Step.WaitGone("^Add Game Directory$", 40_000),
            Step.Pause(1_500),
            Step.WaitGone("^Add Game Directory$", 3_000, why = "its games folder wasn't added")
        ) else listOf(
            Step.Do { note("$app: " + GamesFolder.emptyLine(name, dir.absolutePath), problem = false); null },
            Step.Pause(1_500)
        )
        return listOf(
            Step.WaitFor("^Add Game Directory$|^All Games$", 20_000, why = "couldn't find the games list"),
            Step.Pause(1_500),
            // The title shows before the empty list's message and button (NetherSX2 on the Konkr, test 61: 13 s, nothing added).
            Step.WaitFor("^Add Game Directory$|No games (in supported formats )?were found", 4_000, optional = true),
            // DuckStation 8442 (Konkr): an empty list has no "Add Game Directory"; its App Settings > Game List has a + button.
            Step.IfNotShown("^Add Game Directory$", listOf(Step.IfShown("No games (in supported formats )?were found", listOf(Step.Try(listOf(
                Step.Press("Navigate up", scroll = false), Step.Pause(1_500),
                Step.Press("App Settings"), Step.WaitFor("^Interface$|^Game List$", 10_000), Step.Pause(1_000),
                Step.PressTab("Game List"), Step.Pause(1_500),
                Step.PressId(":id/fab"),
                Step.PickRomFolder(system),
                Step.Pause(2_500),
                Step.IfShown("^(Yes|Scan recursively)$", listOf(Step.Press("Yes|Scan recursively", scroll = false))),
                Step.Pause(1_500),
                Step.GamepadKey(4), Step.Pause(2_000),
                Step.WaitFor("^All Games$", 15_000)
            )))))),
            Step.IfShown("^Add Game Directory$", listOf<Step>(
                Step.Press("Add Game Directory", scroll = false),
                Step.PickRomFolder(system),
                Step.Pause(2_500),
                // "Scan subdirectories?"
                Step.IfShown("^(Yes|Scan recursively)$", listOf(Step.Press("Yes|Scan recursively", scroll = false)))
            ) + proof)
        )
    }

    /** DuckStation: Port 1 = Analog Controller (DualShock) (Retro Game Corps), automatic mapping. */
    val DUCKSTATION_CONTROLS = Script("DuckStation controls", "com.github.stenzek.duckstation", grantLabel = "DuckStation") { pad ->
        // Analog Controller (DualShock) on handhelds with sticks (owner, 23 Nov). 76v (owner, Konkr Pocket Block 6 Dec: Colin McRae
        // Rally steered with the DualShock's stick, not the D-pad): D-pad-only handhelds get the Digital Controller, so every game reads the D-pad.
        DUCK_FIRST_RUN + addGames(pad, "psx", "PlayStation", "DuckStation") +
            listOf(Step.IfNoGrant("psx", listOf(Step.Try(fabAdd("psx"))))) + // 75u2: an old primary:ROMs/psx entry must not hide the card's folder
            vulkanSteps("DuckStation") +
            autoMap("Port 1", duckPadType(pad.dpadOnly), "Perform Automatic Mapping")(pad)
    }

    /** 76v: DuckStation's Port 1 type: Digital Controller when the handheld has no sticks, else Analog Controller (DualShock). */
    internal fun duckPadType(dpadOnly: Boolean): String = if (dpadOnly) "^Digital Controller$" else "Analog Controller \\(DualShock\\)"

    /** One more try at opening NetherSX2's menu: a fresh read, "Navigate up" again if it shows, a wait for the menu. */
    private fun menuRetry(): List<Step> = listOf(
        Step.Do { TapHelper.freshen(); null }, Step.Pause(1_500),
        Step.IfShown("Navigate up", listOf(Step.Press("Navigate up", scroll = false))),
        Step.Pause(1_000), Step.Do { TapHelper.freshen(); null },
        Step.WaitFor("Start BIOS|Start File", 4_000, optional = true)
    )

    /**
     * Build 72 (BUILD72_SPEC 3; owner rule: Vulkan always, never asked): from the game list, drawer > "App Settings" > tab
     * "Graphics" > row "GPU Renderer" > the Vulkan entry, read back from the row's value line. Same route in all four apps:
     * DuckStation maps/com.github.stenzek.duckstation/crawl-0.1-8974-g1efe969f7-flip2 (17-drawer-top, 31-app-settings,
     * 90-vk-before, 91-vk-dialog, 92-vk-after; DUCKSTATION_CRAWL_0.1-8974_flip2.md), NetherSX2
     * maps/xyz.aethersx2.android/crawl-v2.2n-4248-flip2 (22-nav-menu, 90..92; NETHERSX2_CRAWL_v2.2n-4248_flip2.md), Turnip 4248
     * maps/xyz.aethersx2.tturnip/crawl-v2.2n-4248-flip2 (90..92), Classic 3668 maps/xyz.aethersx2.cturnip/crawl-v2.2n-3668-flip2
     * (90..92). The entry and its proof are in [RendererRules]. Ends back on the game list (Back closes App Settings).
     */
    private fun vulkanSteps(app: String): List<Step> = listOf(
        Step.WaitFor("Navigate up|Start BIOS|Start File", 15_000, why = "couldn't find its game list for the renderer"),
        Step.IfNotShown("Start BIOS|Start File", listOf(Step.Press("Navigate up", scroll = false), Step.Pause(1_000))),
        // 75u (Classic 75t, D-pad only, Android 14: after the wizard's folder pick the list was still loading and the stale tree kept
        // "Navigate up" on show, so the one press never opened the menu; 3 times): up to 3 more rounds, each with a fresh read first.
        Step.Do { TapHelper.freshen(); null },
        Step.WaitFor("Start BIOS|Start File", 4_000, optional = true),
        Step.IfNotShown("Start BIOS|Start File", menuRetry()),
        Step.IfNotShown("Start BIOS|Start File", menuRetry()),
        Step.IfNotShown("Start BIOS|Start File", menuRetry()),
        Step.WaitFor("Start BIOS|Start File", 10_000, why = "its menu didn't open for the renderer"),
        Step.Press("App Settings"),
        Step.WaitGone("Start BIOS|Start File", 10_000),
        Step.Pause(1_500),
        Step.PressTab("Graphics"),
        Step.WaitFor("^Rendering$|^GPU Renderer$", 10_000, why = "its Graphics tab didn't open"),
        Step.Pause(1_500),
        // The tab page keeps where it was left: its top by swiping down (ScrollToStart can flip the tabs; RG557, 26 Nov).
        Step.Top("^\\s*GPU Renderer\\s*$"),
        Step.Do { setRenderer(app) },
        Step.GamepadKey(4), Step.Pause(1_500)
    )

    /** Screen rows as (text, view id) in tree order, for [RendererRules]. */
    private fun rows(pkg: String): List<Pair<String, String>> { TapHelper.freshen(); return TapHelper.screen(pkg).map { it.text to it.viewId } }

    /**
     * The GPU Renderer row set to the chip's standard renderer and read back (spec 3.4 to 3.7): "already" skips the dialog; one
     * retry; no "not checked". 76x7 (owner rule): Vulkan on Snapdragon 865 and stronger, OpenGL elsewhere (Turnip builds: Vulkan).
     */
    private fun setRenderer(app: String): String? {
        val pkg = runningPkg ?: return "no app is running"
        val vulkan = DeviceInfo.vulkanStandard(DeviceInfo.chipCodes())
        val target = RendererRules.target(pkg, vulkan) ?: return "$app has no renderer entry known"
        val api = GraphicsApi.name(RendererRules.wantsVulkan(pkg, vulkan))
        var seen = RendererRules.value(rows(pkg))
        if (seen == null) { Thread.sleep(1_500); seen = RendererRules.value(rows(pkg)) }
        if (seen == null) return "couldn't read its GPU Renderer row"
        if (seen == target) { note("$app: renderer $api (already $api, read back)", problem = false); return null }
        for (attempt in 1..2) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.press(RendererRules.ROW, exact = true, pkg = pkg, scroll = false)) return "couldn't press its GPU Renderer row"
            var open = false
            for (i in 1..10) { Thread.sleep(500); if (RendererRules.dialogOpen(rows(pkg))) { open = true; break } }
            if (!open) return "its GPU Renderer box didn't open"
            val entry = RendererRules.entry(rows(pkg), pkg, vulkan) ?: return "its GPU Renderer box has no \"$target\" entry"
            if (!TapHelper.press(Regex.escape(entry), exact = true, pkg = pkg, scroll = false)) return "couldn't press \"$entry\""
            for (i in 1..10) { Thread.sleep(500); if (!RendererRules.dialogOpen(rows(pkg))) break }
            if (RendererRules.dialogOpen(rows(pkg))) { MainScreen.input("keyevent 4"); Thread.sleep(1_000) }
            Thread.sleep(800)
            seen = RendererRules.value(rows(pkg))
            if (seen == target) { note("$app: renderer $api (read back)", problem = false); return null }
            Log.i(TAG, "$app: renderer reads \"$seen\" after attempt $attempt")
        }
        return "its GPU Renderer still reads \"${seen ?: "nothing"}\", not \"$target\""
    }

    /**
     * Build 72k (DuckStation-clear, Classic 72j: after a pm clear it opens on SetupWizardActivity "Welcome to DuckStation!" and
     * the games-list wait failed). Its wizard, all by text (maps/com.github.stenzek.duckstation/clear72j-0.1-8969-classic 01-12):
     * Welcome Next > Settings: GPU Renderer > Hardware (Vulkan), read back > Next > Import BIOS: Next (RGF copied the BIOS into
     * files/bios) > Game Directories: + (:id/fab) > the psx folder > ALLOW > Next > Achievements: Next (never a login) > Setup
     * Complete: Finish > All Games. Skipped when it opens on its game list.
     */
    /** 76x7 (owner rule): the wizard's GPU Renderer entry, Vulkan on Snapdragon 865 and stronger, OpenGL on every other chip. */
    private val DUCK_GPU: String = if (try { DeviceInfo.vulkanStandard(DeviceInfo.chipCodes()) } catch (_: Throwable) { true }) "Vulkan" else "OpenGL"

    private val DUCK_FIRST_RUN = listOf(
        Step.WaitFor("Navigate up|^All Games$|^Add Game Directory$|Welcome to DuckStation|MUST migrate your save data", 15_000, optional = true),
        // 75w (RG405V: the stock 0.1-4196 updated to 0.1-8969): its one-time box about moving the old save data. No = nothing is touched; its importer stays in the side menu.
        Step.IfShown("MUST migrate your save data", listOf(Step.Press("^No$", scroll = false), Step.Pause(1_500), Step.WaitFor("Navigate up|^All Games$|^Add Game Directory$|Welcome to DuckStation", 15_000, optional = true))),
        Step.IfShown("Welcome to DuckStation", listOf(
            Step.Press("^Next$", scroll = false),
            Step.WaitFor("^GPU Renderer$"),
            Step.Press("^GPU Renderer$", scroll = false),
            Step.WaitFor("^Hardware \\($DUCK_GPU\\)$", 5_000),
            Step.Press("^Hardware \\($DUCK_GPU\\)$", scroll = false),
            Step.WaitGone("^Cancel$", 5_000),
            Step.WaitFor("^Hardware \\($DUCK_GPU\\)$", 5_000, why = "its GPU Renderer didn't read back as Hardware ($DUCK_GPU)"),
            Step.Do { note("DuckStation: renderer $DUCK_GPU (set in its setup wizard, read back)", problem = false); null },
            Step.Press("^Next$", scroll = false),
            Step.WaitFor("^Import BIOS$"),
            Step.Press("^Next$", scroll = false),
            Step.WaitFor("^Game Directories$"),
            Step.Pause(800),
            Step.PressId(":id/fab"), // the unlabelled "+" button
            Step.PickRomFolder("psx"),
            Step.WaitFor("content://", 15_000),
            Step.Press("^Next$", scroll = false),
            Step.WaitFor("^Achievements$"),
            Step.Press("^Next$", scroll = false), // never LOGIN; nothing is typed
            Step.WaitFor("^Setup Complete$"),
            Step.Press("^Finish$", scroll = false),
            Step.WaitFor("^All Games$", 15_000, why = "its game list didn't open after its setup wizard")
        ))
    )

    /** NetherSX2 (and the Turnip build, same screens): Controller Port 1 = DualShock 2, automatic mapping. */
    /**
     * NetherSX2 first-run wizard (fresh install): Welcome -> FAQ -> performance preset (default
     * Optimal/Safe) -> Import BIOS (choose the BIOS Set Up copied in) -> Game Directories (card
     * Roms/ps2) -> Setup Complete -> Finish. Skipped when the wizard isn't shown.
     */
    private val NETHER_FIRST_RUN = listOf(
        Step.WaitFor("Navigate up|Tap Next to get started", 15_000),
        Step.IfShown("Tap Next to get started", listOf(
            Step.Press("Next", scroll = false),
            Step.WaitFor("^FAQ$"),
            Step.Press("Next", scroll = false),
            Step.WaitFor("performance preset"),
            Step.Press("Next", scroll = false),
            Step.WaitFor("^Import BIOS$"),
            Step.WaitFor("\\.bin$", 5_000),
            Step.Press(".*\\.bin", scroll = false),
            Step.Press("Next", scroll = false),
            Step.WaitFor("^Game Directories$"),
            Step.Pause(800),
            Step.PressId(":id/fab"), // the unlabelled "+" button
            Step.PickRomFolder("ps2"),
            Step.WaitFor("content://", 15_000),
            Step.Press("Next", scroll = false),
            Step.WaitFor("^Setup Complete$"),
            Step.Press("Finish", scroll = false)
        ))
    )

    /**
     * Konkr test 61: none of the three NetherSX2 builds showed its wizard or an "Add Game Directory" button, so none got
     * the card's Roms/ps2 (PostCheck "no access to the games folder"). When the app still holds no access to it, its own
     * setup wizard is run again (App Settings > More options > Run Setup Wizard, in 4248 and Classic 3668 alike: maps of
     * the Konkr, Portal and Classic): its Game Directories page is the picker route that worked on the Duo and Portal.
     */
    private fun netherGames(pad: Pad, app: String): List<Step> = NETHER_FIRST_RUN + addGames(pad, "ps2", "PS2", app) +
        (if (RomFolders.find(pad.cardRoot, "ps2") == null) emptyList() else listOf(Step.IfNoGrant("ps2", listOf(Step.Try(listOf(
            Step.Do { note("$app: no access to the card's PS2 folder yet, so its setup wizard is run again for it", problem = false); null },
            Step.WaitFor("Navigate up", 10_000),
            Step.Press("Navigate up", scroll = false),
            Step.WaitFor("App Settings", 8_000),
            Step.Press("App Settings"),
            Step.WaitFor("^General$|^Interface$|^Game List$", 10_000),
            Step.Pause(1_000),
            Step.Press("More options", scroll = false),
            Step.WaitFor("Run Setup Wizard", 6_000),
            Step.Press("Run Setup Wizard", scroll = false),
            Step.WaitFor("Tap Next to get started", 15_000)
        ) + NETHER_FIRST_RUN.drop(1) + listOf(
            Step.Pause(2_000),
            // The wizard's Finish returns to the game list; from App Settings Back goes there too.
            Step.IfNotShown("Navigate up", listOf(Step.GamepadKey(4), Step.Pause(1_500)))
        )), Step.Do { netherRecover(app) }))))

    /**
     * Review finding 20: after the re-run wizard (in a Try), make sure NetherSX2 is back on its game list so its controls can
     * still be mapped: Back once, else force-stop and open it again (data kept), then up to 15 s for "Navigate up". Never fails.
     */
    private fun netherRecover(app: String): String? {
        val pkg = runningPkg ?: return null
        fun up(): Boolean { TapHelper.freshen(); return TapHelper.sees("Navigate up", pkg) }
        if (up()) return null
        MainScreen.input("keyevent 4"); Thread.sleep(1_500)
        if (up()) return null
        note("$app: its setup wizard didn't finish, so it was opened again before its controls", problem = false)
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(1_000)
        val launcher = launcherOf(pkg)
        if (launcher != null) MainScreen.start("--activity-clear-task -n $launcher") else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        TapHelper.waitForApp(pkg, 20_000)
        val end = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) { if (up()) break; Thread.sleep(700) }
        return null
    }

    val NETHERSX2_CONTROLS = Script("NetherSX2 controls", "xyz.aethersx2.android", grantLabel = "NetherSX2",
        steps = { pad -> autoMap("Controller Port 1|^Port 1$", "DualShock 2", "Automatic Mapping", netherGames(pad, "NetherSX2") + vulkanSteps("NetherSX2"))(pad) }) // 75w: the stock 1.4-2953 names the tab "Port 1"
    val NETHERSX2_TURNIP_CONTROLS = Script("NetherSX2-Turnip 4248 controls", "xyz.aethersx2.tturnip", grantLabel = "NetherSX2",
        steps = { pad -> autoMap("Controller Port 1", "DualShock 2", "Automatic Mapping", netherGames(pad, "NetherSX2-Turnip 4248") + vulkanSteps("NetherSX2-Turnip 4248"))(pad) })

    /**
     * Azahar: Options -> Settings -> Gamepad -> Auto-Map Controller, which asks for the A button
     * (the east face button) to be pressed so it can tell Nintendo- from Xbox-style layouts.
     */
    const val AZAHAR_RF = "io.github.rfandango.azahar"
    val AZAHAR_CONTROLS = azaharControls("org.azahar_emu.azahar", "Azahar")
    /**
     * Azahar RF (github.com/rfandango/azahar-rf) gets Azahar's own setup (GammaOS fork, owner 30 Nov; on main since 1.0.1). Its GPU
     * driver is the Turnip it ships with; on GammaOS [AZAHAR_RF_TURNIP] adds GammaOS Turnip beside it.
     */
    val AZAHAR_RF_CONTROLS = azaharControls(AZAHAR_RF, "Azahar RF")
    /** AzaharPlus (github.com/AzaharPlus/AzaharPlus, owner 22 Dec 2026): a fork of Azahar, coexist build with its own id; Azahar's setup and Azahar's Turnip step (newest Mr Purple). */
    const val AZAHAR_PLUS = "io.github.azaharplus.android"
    val AZAHAR_PLUS_CONTROLS = azaharControls(AZAHAR_PLUS, "AzaharPlus")
    /** 75p: Azahar 2123.x installed under its old Lime3DS package id (owner device): the same setup as Azahar, an older version, not a new app. */
    const val AZAHAR_LIME = "io.github.lime3ds.android"
    // In CONTROLS only for an AzaharPlus build (76y89). NOT in CONTROLS: the id also carries the Google Play build (2127.0.1-googleplay on the Thor), which opens on "Download the latest version to continue using this app", so the wizard script cannot run there (75p, MEASURED n=1). Add it to CONTROLS once an Obtainium 2123.x wizard has been walked.
    // 76y89 (RG DDS, 22 Dec 2026): Anbernic's built-in Azahar (/vendor/priv-app/Azahar) is AzaharPlus's "replaces Azahar" build under
    // this id (versionName cf9068844-vanilla). That build gets Azahar's full setup (controls and Turnip); the Google Play build and the
    // older numbered Azahar builds under this id are still left out, as before.
    val AZAHAR_LIME_CONTROLS = azaharControls(AZAHAR_LIME, "Azahar (older)", skip = { limeNotPlus() })
    /** A commit hash + "-vanilla" (cf9068844-vanilla) is an AzaharPlus build; official Azahar is "2127.1-vanilla", Google Play "-googleplay". */
    fun azaharPlusVersion(versionName: String?): Boolean = versionName != null && Regex("^[0-9a-f]{7,12}-vanilla$").matches(versionName)
    private fun limeNotPlus(): String? {
        val v = try { (TapHelper.service ?: AppLocale.context)?.packageManager?.getPackageInfo(AZAHAR_LIME, 0)?.versionName } catch (_: Exception) { null }
        return if (azaharPlusVersion(v)) null else "not an AzaharPlus build (${v ?: "not installed"}): left as it is"
    }

    private fun azaharControls(pkg: String, name: String, skip: (Pad) -> String? = { null }) = Script("$name controls", pkg, grantLabel = "Azahar", cardFolders = listOf("Azahar"), skip = skip) { pad ->
        listOf(
            Step.WaitFor("Options|Get started|lost write permissions"),
            // 75v (RG 55G1, Anbernic's own Azahar 2125.1.2): after an update Azahar asks to re-select its user folder before anything else.
            // OK opens the folder picker: the card's Azahar folder, as in the first-run wizard, then the normal steps go on.
            Step.IfShown("lost write permissions", listOf(
                Step.Press("OK", scroll = false),
                Step.PickFolder(AppHome.rel(pad.cardRoot, "Azahar")),
                Step.Pause(2_000),
                Step.IfShown("^OK$", listOf(Step.Press("OK", scroll = false), Step.Pause(1_500))),
                Step.WaitFor("Options|Get started", 15_000)
            )),
            // Fresh install: first-run wizard. User folder (saves, states, nand, config) = card "Azahar"
            // (owner rule: combined data folder on the SD card, outside the ROM folders); Applications = card Roms/n3ds.
            Step.IfShown("Get started", listOf(
                Step.Press("Get started", scroll = false),
                Step.WaitFor("Grant optional permissions"),
                Step.Press("Next", scroll = false),
                // Only if the notification permission wasn't granted (run() grants it first).
                Step.WaitFor("User folder is required|Skip granting", 10_000),
                Step.IfShown("Skip granting", listOf(Step.Press("Skip"), Step.WaitFor("User folder is required"))),
                Step.Pause(1_500),
                // Each folder button is greyed out once that folder is set (e.g. a wizard left half done).
                Step.IfEnabled("^Select User Folder$", listOf(
                    Step.Press("Select User Folder", scroll = false),
                    Step.PickFolder(AppHome.rel(pad.cardRoot, "Azahar")),
                    // Azahar shows the chosen path with Cancel / OK.
                    Step.WaitFor("^OK$", 40_000),
                    Step.Press("OK", scroll = false),
                    Step.Pause(2_000)
                )),
                Step.WaitFor("^Applications$|Complete!|^Continue$", 40_000, optional = true),
                Step.IfEnabled("^Applications$", listOf(
                    Step.Press("Applications", scroll = false),
                    Step.PickRomFolder("n3ds"),
                    // Azahar may confirm with OK, then usually moves on to "Done" by itself.
                    Step.Pause(2_500),
                    Step.IfShown("^OK$", listOf(Step.Press("OK", scroll = false), Step.Pause(1_500)))
                )),
                Step.IfNotShown("^Continue$", listOf(Step.Press("Next", scroll = false))),
                Step.WaitFor("^Continue$", 10_000),
                Step.Press("Continue", scroll = false)
            )),
            Step.WaitFor("Options", 15_000),
            // 31 Dec (RG 47G1): the games moved up a folder, so the 3DS folder is added in its new place: Options > Applications Folders (a list with
            // Add Folder and Close; older ones open the picker straight away). The old line stays: nothing is removed from the user's list.
            Step.When("its games folder moved", { PostChecks.movedAway(pkg, pad.cardRoot) }, listOf(
                Step.Press("Options"),
                Step.WaitFor("Configure emulator settings"),
                Step.Press("(?i)^(Select )?Applications? Folders?$"),
                Step.Pause(2_000),
                Step.IfShown("^Add Folder$", listOf(Step.Press("^Add Folder$", scroll = false), Step.Pause(1_500))),
                Step.PickRomFolder("n3ds"),
                Step.Pause(2_500),
                Step.IfShown("^OK$", listOf(Step.Press("OK", scroll = false), Step.Pause(1_500))),
                Step.IfShown("^Close$", listOf(Step.Press("^Close$", scroll = false), Step.Pause(1_000))),
                Step.WaitFor("Options", 15_000)
            ))
        ) + if (pad.noPad) emptyList() else listOf( // 76w: no controller: the wizard (folders) only
            Step.WaitFor("Options", 15_000),
            Step.Press("Options"),
            Step.WaitFor("Configure emulator settings"),
            Step.Press("Settings"),
            Step.WaitFor("Gamepad"),
            Step.Press("Gamepad"),
            Step.WaitFor("Auto-Map Controller"),
            Step.Press("Auto-Map Controller"),
            Step.WaitFor("Press this button"),
            Step.GamepadKey(pad.eastKeyCode),
            Step.WaitGone("Press this button"),
            // Proof: the buttons now say what they are mapped to ("Button B").
            Step.WaitFor("^Button [A-Z0-9]", 8_000, why = "the controller map didn't take"),
            // Azahar only saves the map when its settings are left; closed on this page, it is lost (Retroid Pocket Duo, 25 Nov).
            Step.GamepadKey(4), Step.Pause(1_200), Step.GamepadKey(4), Step.Pause(2_000)
        )
    }

    val NETHERSX2_CLASSIC_TURNIP_CONTROLS = Script("NetherSX2-Turnip Classic 3668 controls", "xyz.aethersx2.cturnip", grantLabel = "NetherSX2",
        steps = { pad -> autoMap("Controller Port 1", "DualShock 2", "Automatic Mapping", netherGames(pad, "NetherSX2-Turnip Classic 3668") + vulkanSteps("NetherSX2-Turnip Classic 3668"))(pad) })

    /**
     * RetroAchievements typed logins, for emulators that don't take a token in their settings.
     * Mapped on the Flip 2, 23 Nov: DuckStation App Settings > Achievements > Login.
     */
    /** Opens DuckStation's / NetherSX2's side menu from the game list (Navigate up), waiting and retrying as [Build75tRules.menuAction] says. */
    private fun duckOpenMenu(): String? {
        val pkg = runningPkg
        val began = System.currentTimeMillis()
        var back = false
        var pressedNav = 0
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            val menu = TapHelper.sees("Start BIOS|Start File", pkg)
            val nav = TapHelper.sees("^Navigate up$", pkg) || TapHelper.sees("Navigate up", pkg)
            when (Build75tRules.menuAction(menu, nav, System.currentTimeMillis() - began, back)) {
                Build75tRules.MenuAction.DONE -> return null
                Build75tRules.MenuAction.PRESS_NAVIGATE_UP -> { if (pressedNav++ >= 2) return null; TapHelper.press("Navigate up", pkg = pkg); Thread.sleep(1_000) }
                Build75tRules.MenuAction.WAIT -> Thread.sleep(600)
                Build75tRules.MenuAction.PRESS_BACK -> { back = true; MainScreen.input("keyevent 4"); Thread.sleep(1_500) }
                Build75tRules.MenuAction.GIVE_UP -> return "couldn't find \"Navigate up\""
            }
        }
    }

    private fun stenzekRaLogin(name: String, pkg: String, first: List<Step> = emptyList()) = Script("$name RetroAchievements", pkg, sensitive = true) { _ ->
        // App Settings > Achievements tab, from the game list.
        val openAchievements = listOf(
            // The game list (menu button), or its side menu still open. "App Settings" is also the settings
            // page's own title, so only the menu's Start BIOS/Start File rows mean the menu is open.
            // 76k (Odin 3 76g, once: "couldn't find Navigate up"): fresh reads for up to 10 s, then Back once and look again, before giving up.
            Step.Do { duckOpenMenu() },
            Step.WaitFor("Start BIOS|Start File", 10_000),
            Step.Press("App Settings"),
            Step.WaitGone("Start BIOS|Start File", 10_000),
            Step.Pause(1_500),
            Step.PressTab("Achievements"),
            // The page can come back scrolled down (it keeps where it was left): any of its rows means it is open.
            Step.WaitFor("Enable RetroAchievements|Enable Hardcore Mode|Enable Rich Presence|Global Settings|^Account$|Log ?in|Log ?out|Register", 10_000),
            Step.Pause(1_500), // let the tab page settle, or the first swipe can flip to the next tab
            // Its top (the switches), by swiping down: ScrollToStart's scroll-back flipped the tabs to General (RG557, 26 Nov).
            Step.Top("^\\s*(Global Settings|Enable RetroAchievements)\\s*$")
        )
        first + openAchievements + listOf(
            // The Account row reads "Login" or "Logout" (signed in): swipe to it without pressing, and log in only if it says Login.
            Step.Seek("^\\s*(Log ?in|Log ?out)\\s*$", "couldn't find the Login/Logout row on the Achievements page"),
            Step.IfShown("^\\s*Log ?in\\s*$", listOf(
                Step.Press("Log ?in", scroll = false),
                Step.Pause(1_500), Step.ClearPasswordPopup, // 76w: Android's password box can cover the login box
                Step.WaitFor("RetroAchievements Login", 10_000),
                Step.FillRaLogin(":id/username", ":id/password"),
                Step.PressIdAnywhere(":id/login"),
                Step.Pause(1_500), Step.ClearPasswordPopup, // "Save password?" after the login
                Step.WaitGone("RetroAchievements Login", 120_000), // 76y75: RetroAchievements can take over a minute to answer (owner, RG DDS 21 Dec); the wait ends as soon as it is gone,
                Step.Pause(1_500), Step.ClearPasswordPopup
            )),
            // A login box left open (e.g. its password box off screen) would swallow the Back below.
            Step.IfShown("RetroAchievements Login", listOf(Step.PressIdAnywhere(":id/cancel"), Step.Pause(1_000))),
            // Back to the game list, then the Achievements page again from the top, where the
            // hardcore switch is (and now enabled): hardcore or softcore, as chosen on the card.
            Step.GamepadKey(4), Step.Pause(1_500)
        ) + openAchievements + listOf(
            // Signing in does not switch achievements on; the hardcore switch is greyed out until it is. Read back, retried once.
            Step.SetSwitch("Enable RetroAchievements", true),
            Step.SwitchIs("Enable RetroAchievements", true),
            Step.Pause(1_000),
            Step.SetSwitch("Enable Hardcore Mode", raHardcore),
            Step.Dump,
            // Proof: signed in, the Login row further down reads "Logout" (a login that failed above ends here).
            Step.Pause(1_500),
            Step.Seek("^\\s*Log ?out\\s*$", "the RetroAchievements sign-in didn't go through"),
            Step.GamepadKey(4), Step.Pause(1_000)
        )
    }
    /** 76w: Android's own password boxes (Google Password Manager, Credential Manager, autofill save), any app. */
    internal const val PASSWORD_POPUP = "(?i)(save password|update password|use saved password|use your saved password|choose a saved|saved passwords?|password manager|save to google|autofill with|sign in with a saved|passkeys?|samsung pass|save (this )?(login|sign-in|sign in)|save to (bitwarden|1password|lastpass|dashlane|proton pass|keepass|nordpass|enpass)|(bitwarden|1password|lastpass|dashlane|proton pass|nordpass|enpass) (autofill|wants to save)|update (login|saved login))"
    /** Its own buttons that close it without saving or using anything. */
    internal const val PASSWORD_POPUP_CLOSE = "(?i)^\\s*(not now|never|no,? thanks|no thanks|cancel|close|dismiss)\\s*$"

    /** Closes Android's password box if one is up: its Not now/Never/Cancel, else Back once. Null when there was none. */
    internal fun clearPasswordPopup(): String? {
        val items = try { TapHelper.screen(null) } catch (_: Exception) { return null }
        val box = items.firstOrNull { Regex(PASSWORD_POPUP).containsMatchIn(it.text) } ?: return null
        val pkg = box.pkg.takeIf { it.isNotBlank() }
        val pressed = TapHelper.press(PASSWORD_POPUP_CLOSE, exact = false, pkg = pkg, scroll = false)
        if (!pressed) MainScreen.input("keyevent 4")
        Thread.sleep(1_000)
        val what = "Android's password box (${box.text.take(60)}) was closed with ${if (pressed) "its own button" else "Back"}"
        Log.i(TAG, what)
        return what
    }

    val DUCKSTATION_RA = stenzekRaLogin("DuckStation", "com.github.stenzek.duckstation", DUCK_FIRST_RUN)
    val NETHERSX2_RA = stenzekRaLogin("NetherSX2", "xyz.aethersx2.android", NETHER_FIRST_RUN)
    val NETHERSX2_TURNIP_RA = stenzekRaLogin("NetherSX2-Turnip 4248", "xyz.aethersx2.tturnip", NETHER_FIRST_RUN)
    val NETHERSX2_CLASSIC_TURNIP_RA = stenzekRaLogin("NetherSX2-Turnip Classic 3668", "xyz.aethersx2.cturnip", NETHER_FIRST_RUN)

    // Build 72 (BUILD72_SPEC 4): ARMSX1_RA removed. ARMSX1 0.3.6 has no RetroAchievements page (Settings tabs App, Library,
    // Controls, BIOS, Memory Cards: maps/com.nanodata.armsx/ARMSX1_CRAWL_0.3.6_rp6.md); its by-hand line is in manifest.json (when "ra").

    /**
     * melonDS: More options > Settings > RetroAchievements; "Login with RetroAchievements" opens a
     * box with text_username / text_password and LOGIN (button1). Hardcore is greyed out until
     * signed in. Mapped on the Konkr, 24 Nov.
     */
    private val MELON_SETTINGS = listOf(Step.Do { openOverflow() }, Step.Pause(1_200), Step.Press("^Settings$", scroll = false))

    /**
     * The ⋮ menu of the app on screen: "More options" by name, or (melonDS Nightly, Compose: the button has no name) the right-most
     * pressable item in the top bar.
     */
    private fun openOverflow(pkg: String? = runningPkg): String? {
        if (TapHelper.press("^More options$", exact = true, scroll = false)) return null
        // Review finding 21: the corner taps only while the script's own app is in front.
        if (pkg != null && TapHelper.screen(pkg).isEmpty() && !stillInFront(pkg)) return "it is no longer in front (${whatIsInFront()} is)"
        // No name on the ⋮ (melonDS Nightly, Compose), and its icons can't be read either (Duo, 20:12). Material top bars keep ⋮ 28 dp in
        // from the right edge, level with the bar (its title, if readable; else 52 dp down: status bar + half a 56-64 dp bar).
        val m = MainScreen.size()
        val title = TapHelper.screen().firstOrNull { it.text.isNotBlank() && !it.pkg.contains("systemui") && it.bounds.bottom < 90 * m.density }
        val y = title?.bounds?.exactCenterY() ?: (52 * m.density)
        for (inset in listOf(28, 24, 36)) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.tapAt(m.width - inset * m.density, y)
            // Its menu: Settings (melonDS: also DSiWare Manager, Refresh ROM list).
            if (TapHelper.waitFor("^Settings$|^Refresh ROM list$", 2_500, null)) return null
        }
        return "couldn't open its ⋮ menu"
    }
    /** WatermelonDS (melonDS fork): a Settings button on the main screen; its page has "Enable RetroAchievements". */
    private val WATERMELON_SETTINGS = listOf(Step.Press("^Settings$", scroll = false))

    private fun melonRaLogin(name: String, pkg: String, openSettings: List<Step>, page: String, enable: List<Step> = emptyList()) = Script("$name RetroAchievements", pkg, sensitive = true) { _ ->
        listOf(
            Step.WaitFor("More options|^Settings$|Search ROMs|Set ROM directory|$page", 20_000),
            Step.IfNotShown(page, openSettings + listOf(
                Step.Pause(1_500),
                Step.Find("RetroAchievements"),
                Step.WaitFor(page, 10_000)
            )),
            Step.Pause(800),
            Step.IfShown("^Login with RetroAchievements$", listOf(
                Step.Press("^Login with RetroAchievements$", scroll = false),
                Step.WaitFor("^LOGIN$", 10_000),
                Step.FillRaLogin(":id/text_username", ":id/text_password"),
                Step.Press("^LOGIN$", scroll = false),
                Step.WaitGone("^LOGIN$", 120_000), // 76y75: RetroAchievements can be slow to answer
                Step.Pause(2_000)
            )),
        ) + enable + listOf(
            Step.Try(listOf(Step.Seek("^Hardcore mode$", "no Hardcore mode row", 4))), // below the edge on the Konkr
            Step.SetSwitch("Hardcore mode", raHardcore),
            Step.Pause(800),
            Step.WaitGone("^Login with RetroAchievements$", 120_000, why = "the RetroAchievements sign-in didn't go through"),
            Step.Dump,
            Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_000)
        )
    }
    val MELONDS_RA = melonRaLogin("MelonDS", "me.magnum.melonds", MELON_SETTINGS, "Hardcore mode")
    /** Not used since test 67 (melonDS Nightly is never listed; review finding 29). */
    val MELONDS_NIGHTLY_RA = melonRaLogin("MelonDS Nightly", "me.magnum.melonds.nightly", MELON_SETTINGS, "Hardcore mode")
    // Build 72 (BUILD72_SPEC 4): only WatermelonDS has an "Enable RetroAchievements" switch (maps/me.magnum.melondualds/
    // WATERMELONDS_CRAWL_0.8.0_duo.md); melonDS and Nightly 2.0.1 have "Login with RetroAchievements" only
    // (maps/me.magnum.melonds/MELONDS_CRAWL_2.0.1_duo.md, maps/me.magnum.melonds.nightly/MELONDS_NIGHTLY_CRAWL_2.0.1_duo.md).
    val WATERMELONDS_RA = melonRaLogin("WatermelonDS", "me.magnum.melondualds", WATERMELON_SETTINGS, "Enable RetroAchievements",
        listOf(Step.SetSwitch("Enable RetroAchievements", true, absentOk = true)))

    /**
     * 1.0.1 (owner, 1 Dec: "ARMSX2 should just work"; Odin 3 Portal, ARMSX2 3.0): 3.0 keeps PCSX2-Android.ini private
     * (mode 600 in its own folder), so the file route can't sign it in. Its menu has a RetroAchievements page instead
     * (Library > menu > RetroAchievements: "Sign in to RetroAchievements", two boxes reading "Username (A to type)" and
     * "Password (A to type)", a "Sign in" button; Compose, no view ids, so the boxes are found by their words). Older
     * versions keep the file route ([Build72cRules.armsx2SignsInInApp]).
     */
    val ARMSX2_RA = armsx2Ra("ARMSX2", "com.armsx2")
    val ARMSX2_NIGHTLY_RA = armsx2Ra("ARMSX2 Nightly", PackExtras.ARMSX2_NIGHTLY)
    private fun armsx2Ra(app: String, pkg: String) = Script("$app RetroAchievements", pkg, sensitive = true,
        skip = { if (Build72cRules.armsx2SignsInInApp(installedVersion(pkg))) null else "signed in through its settings file instead" }) { _ ->
        listOf(
            Step.WaitFor("^Library$|^RetroAchievements$|Sign in to RetroAchievements", 20_000),
            Step.IfNotShown("^RetroAchievements$|Sign in to RetroAchievements", listOf(
                Step.Press("Open navigation", scroll = false), // the ☰ button at the top left (its description) opens the side menu
                Step.WaitFor("^RetroAchievements$", 10_000),
                Step.Press("^RetroAchievements$", scroll = false)
            )),
            // Signed in (Odin, 1 Dec 22:17): the page shows the account, "Library progress" and a "Web API key" box instead.
            Step.WaitFor("Sign in to RetroAchievements|Library progress|Web API key|Sign ?out|Log ?out|Signed in", 10_000),
            Step.IfShown("Sign in to RetroAchievements", listOf(
                Step.FillRaLogin("label:^Username", "label:^Password"),
                // Odin 3 Portal test 74i: after typing, the keyboard covered "Sign in" (couldn't find it): let the row finder bring it up.
                // FillRaLogin leaves the keyboard open after the password box (its finally only un-hides it); on the Odin it covers
                // everything below the boxes, Sign in too. Close it first (over Wireless debugging: the IME's own key or Back, only while it shows).
                Step.Do { TapHelper.hideKeyboard(true); null },
                Step.Pause(1_000),
                Step.Press("^Sign in$", scroll = true),
                Step.WaitGone("Sign in to RetroAchievements", 120_000, why = "the RetroAchievements sign-in didn't go through"),
                Step.Pause(1_500)
            )),
            Step.Try(listOf(Step.SetSwitch("Hardcore Mode|Hardcore mode|Hardcore", raHardcore, absentOk = true))),
            Step.Dump,
            Step.GamepadKey(4), Step.Pause(1_000)
        )
    }

    /** The installed version of [pkg] (dumpsys), or "". */
    private fun installedVersion(pkg: String): String = try {
        String(ShizukuShell.run("dumpsys package $pkg | grep -m1 versionName").out).substringAfter("versionName=").trim()
    } catch (_: Exception) { "" }

    /**
     * 76x4 (owner, 7 Dec 2026): ARMSX1 0.7.0 has a RetroAchievements page (crawled on the Moto G57:
     * maps/com.nanodata.armsx/crawl-0.7.0-motog57): side menu > RetroAchievements > "Enable RetroAchievements" switch (on by
     * default), "Username (A to type)" and "Password (A to type)" boxes, a "Sign in" button. The same steps as ARMSX2's page.
     * 0.3.6 had no such page, so older versions are skipped (their by-hand line stays).
     */
    val ARMSX1_RA = Script("ARMSX1 RetroAchievements", "com.nanodata.armsx", sensitive = true,
        skip = { if (Build76xRules.armsx1HasRaPage(installedVersion("com.nanodata.armsx"))) null else "this ARMSX1 version has no RetroAchievements page" }) { _ ->
        listOf(
            Step.WaitFor("^Library$|^RetroAchievements$|Sign in to RetroAchievements", 20_000),
            Step.IfNotShown("^RetroAchievements$|Sign in to RetroAchievements", listOf(
                Step.Press("Open navigation", scroll = false),
                Step.WaitFor("^RetroAchievements$", 10_000),
                Step.Press("^RetroAchievements$", scroll = false)
            )),
            Step.WaitFor("Sign in to RetroAchievements|Library progress|Web API key|Sign ?out|Log ?out|Signed in|^[\\d,. ]+ (HC|SC)$", 10_000),
            Step.IfShown("Sign in to RetroAchievements", listOf(
                Step.FillRaLogin("label:^Username", "label:^Password"),
                Step.Do { TapHelper.hideKeyboard(true); null },
                Step.Pause(1_000),
                Step.Press("^Sign in$", scroll = true),
                Step.WaitGone("Sign in to RetroAchievements", 120_000, why = "the RetroAchievements sign-in didn't go through"),
                Step.Pause(1_500)
            )),
            Step.Try(listOf(Step.SetSwitch("Hardcore Mode|Hardcore mode|Hardcore", raHardcore, absentOk = true))),
            Step.Dump,
            Step.GamepadKey(4), Step.Pause(1_000)
        )
    }

    /**
     * 76y26 (owner, 11 Dec): Joey64 0.2.15 signs in to RetroAchievements in Settings > RetroAchievements (crawl 24-25 and 22):
     * "Sign in to RetroAchievements" with a "Sign in" button, then "Username" and "Password" boxes and "Sign in".
     */
    val JOEY64_RA = Script("Joey64 RetroAchievements", JOEY64, sensitive = true) { _ ->
        listOf(
            Step.WaitFor("^Settings$", 20_000),
            Step.Press("^Settings$", scroll = false), Step.Pause(2_000),
            // 76y44 (Konkr, 960 px): its settings tabs run off the right edge and RetroAchievements is the last one; swipe the row.
            Step.Do { joeyTabInView("^RetroAchievements$") },
            Step.Press("^RetroAchievements$", scroll = false), Step.Pause(2_000),
            Step.WaitFor("^Sign in to RetroAchievements$|Sign ?out|Signed in|^Account and offline$", 10_000),
            // 31 Dec (RG 47G1, 0.3.1): signed in, the account and "Sign out" are one page further, under "Account and offline".
            Step.IfNotShown("^Sign in to RetroAchievements$|^Sign ?out$", listOf(Step.IfShown("^Account and offline$", listOf(Step.Press("^Account and offline$", scroll = false), Step.Pause(2_000))))),
            Step.WaitFor("^Sign in to RetroAchievements$|Sign ?out|Signed in", 10_000),
            Step.IfNotShown("^Username$", listOf(Step.IfShown("^Sign in to RetroAchievements$", listOf(Step.Press("^Sign in$", scroll = false), Step.Pause(2_000))))),
            Step.IfShown("^Username$", listOf(
                Step.FillRaLogin("box#1", "box#2"),
                Step.Do { TapHelper.hideKeyboard(true); null },
                Step.Pause(1_000),
                Step.Press("^Sign in$", scroll = true),
                Step.WaitGone("^Username$", 120_000, why = "the RetroAchievements sign-in didn't go through"),
                Step.Pause(1_500)
            )),
            // 76y91 (owner, RG DDS 22 Dec: "check by going into the achievements tab and seeing if the signed in name is present"):
            // signed in, its Account section shows the account name, points and "Sign out" (dump: RG DDS, Joey64 0.2.18.1).
            Step.WaitFor("^Sign out$", 15_000, optional = true),
            Step.Do { joeySignedInProof(); null },
            Step.Dump,
            Step.GamepadKey(4), Step.Pause(1_000)
        )
    }

    /** 76y91: Joey64's sign-in is checked when its RetroAchievements tab shows "Sign out" and the name RGF signed in with. */
    private fun joeySignedInProof() {
        val user = try { raCredentials?.invoke()?.first } catch (_: Exception) { null }
        val texts = TapHelper.screen(JOEY64).map { it.text.trim() }
        if (Build76y91Rules.signedInShown(texts, user)) { proven += JOEY64; note("Joey64: its RetroAchievements tab shows the account signed in (read back)", problem = false) }
        else note("Joey64: its RetroAchievements tab didn't show the account as signed in, so the sign-in isn't checked", problem = false)
    }

    /**
     * 76y25 (owner, 11 Dec): PokeDaisy 1.7.0 signs in to RetroAchievements in its own settings (maps/com.pokedaisy.app/crawl-1.7.0-thor
     * 30-31): SETTINGS > search "achiev" > RetroAchievements (BETA) > "Username" and "Password" boxes > "Sign in". It keeps only
     * the token RetroAchievements sends back (its page says so). Softcore only, so there is no hardcore switch to set.
     */
    val POKEDAISY_RA = Script("PokeDaisy RetroAchievements", "com.pokedaisy.app", sensitive = true) { _ ->
        listOf(
            Step.WaitFor("^SETTINGS$", 20_000),
            Step.Press("^SETTINGS$", scroll = false), Step.Pause(1_500),
            // 76y32 (Thor dump 12 Dec): the search box is the screen's only typeable box (no id); its words are a separate label, and
            // typing went nowhere (no focus). The text is set straight into it.
            Step.SetText("box#1", "achiev"), Step.Pause(1_500),
            // 76y29 run 7: closing the keyboard here also closed the search; the result row sits above the keyboard.
            Step.WaitFor("^RetroAchievements$", 8_000),
            Step.Press("^RetroAchievements$", scroll = false),
            Step.WaitFor("^Username$|Sign ?out|Signed in", 10_000),
            Step.IfShown("^Username$", listOf(
                Step.FillRaLogin("box#1", "box#2"), // its boxes read "retroachievements.org username" and "password",
                Step.Do { TapHelper.hideKeyboard(true); null },
                Step.Pause(1_000),
                Step.Press("^Sign in$", scroll = true),
                Step.WaitGone("^Username$", 120_000, why = "the RetroAchievements sign-in didn't go through"),
                Step.Pause(1_500)
            )),
            Step.Dump,
            Step.GamepadKey(4), Step.Pause(1_000)
        )
    }

    val RA_LOGINS = listOf(DUCKSTATION_RA, NETHERSX2_RA, NETHERSX2_TURNIP_RA, NETHERSX2_CLASSIC_TURNIP_RA, MELONDS_RA, WATERMELONDS_RA, ARMSX2_RA, ARMSX2_NIGHTLY_RA, ARMSX1_RA, POKEDAISY_RA, JOEY64_RA) // 76y37: Joey64 back (password box reached by moving the focus from the username box). 76y34: PokeDaisy proven (Thor 76y32). JOEY64_RA waits: password box not found in 4 tries (landscape full-screen keyboard; Thor 76y33)

    val CONTROLS = listOf(DUCKSTATION_CONTROLS, NETHERSX2_CONTROLS, NETHERSX2_TURNIP_CONTROLS, NETHERSX2_CLASSIC_TURNIP_CONTROLS, AZAHAR_CONTROLS, AZAHAR_RF_CONTROLS, AZAHAR_PLUS_CONTROLS, AZAHAR_LIME_CONTROLS)

    @Volatile private var cardLabel: String = ""
    @Volatile private var removableLabels: List<String> = emptyList()
    @Volatile private var volumeLabels: Map<String, String> = emptyMap()
    @Volatile private var internalLabels: List<String> = emptyList()
    /** Names internal storage goes by in pickers (owner, 27 Nov); the handheld's own name comes from [internalLabels]. */
    private val INTERNAL_NAMES = listOf("Internal shared storage", "Internal storage", "Disk")
    /** The names the storage being picked from goes by (set by [pickFolder]). */
    @Volatile private var rootNames: List<String> = emptyList()
    private fun isRoot(text: String) = rootNames.any { it.isNotBlank() && it.equals(text.trim(), true) }

    /** The picker step for a system folder from [RomFolders.find], on whichever storage it is. */
    private fun pickIn(d: java.io.File) = Step.PickFolder(RomFolders.relPath(d), RomFolders.rootOf(d))

    /**
     * Build 71 (RUN70 M6, change B): in an emulator's device list, press the pad by name; if its name isn't listed and exactly
     * one device is, press that one and say which. [notEntries]: the list's own title and buttons.
     */
    private fun pressDevice(padName: String, notEntries: String): String? {
        val pkg = runningPkg ?: return "no app is running"
        val name = Regex.escape(padName.trim())
        for (i in 1..10) {
            if (RunControl.stopRequested) return STOPPED
            if (padName.isNotBlank() && TapHelper.sees(name, pkg)) break
            Thread.sleep(1_000); TapHelper.freshen()
        }
        if (padName.isNotBlank() && TapHelper.press("$name.*", exact = true, pkg = pkg, scroll = false)) return null
        val skip = Regex(notEntries, RegexOption.IGNORE_CASE)
        val entries = TapHelper.screen(pkg).map { it.text.trim() }.filter { it.isNotEmpty() && !skip.containsMatchIn(it) }.distinct()
        val one = Controllers.pickEntry(entries, padName)
            ?: return "couldn't find \"$padName\" in its device list (listed: ${entries.joinToString(" | ").take(200)})"
        note("${runningPkg?.substringAfterLast('.')}: \"$padName\" isn't in its device list, so the only device listed was chosen: $one", problem = false)
        return if (TapHelper.press(Regex.escape(one), exact = true, pkg = pkg, scroll = false)) null else "couldn't press \"$one\""
    }
    @Volatile private var files: Map<String, List<String>> = emptyMap()

    private const val VITA_CARDS = "Pre-Install Package|Main Firmware|Font Package"

    /** One Vita3K firmware card: Install, pick the file on the card, wait, OK ("delete file" left unticked). */

    /**
     * Vita3K 4447 (owner, 27 Nov): after both installs, each card's badge must read Installed, not Missing. The list is read from
     * its top, one card at a time (fresh read after every swipe). Only for firmware the card has; a badge not seen is logged.
     */
    private fun vitaCardsInstalled(): String? {
        val pkg = "org.vita3k.emulator"
        val wanted = listOf("Main Firmware" to "PSVUPDAT.PUP", "Font Package" to "PSP2UPDAT.PUP").filter { files.containsKey(it.second) }
        if (wanted.isEmpty()) return null
        repeat(4) { TapHelper.swipeDown(pkg); Thread.sleep(300) }
        val badges = mutableMapOf<String, String>()
        for (look in 0 until 8) {
            TapHelper.freshen()
            val items = TapHelper.screen(pkg)
            for ((heading, _) in wanted) {
                val h = items.firstOrNull { it.text.trim().equals(heading, true) } ?: continue
                val b = items.firstOrNull { it !== h && Regex("(?i)^\\W*(Missing|Installed.*|Not installed)\\s*$").matches(it.text.trim()) &&
                    kotlin.math.abs(it.bounds.centerY() - h.bounds.centerY()) < maxOf(40, h.bounds.height()) }
                if (b != null) badges[heading] = b.text.trim().trimStart('•', ' ')
            }
            if (wanted.all { it.first in badges }) break
            TapHelper.swipeUp(pkg); Thread.sleep(400)
        }
        Log.i(TAG, "Vita3K cards: $badges")
        val missing = wanted.map { it.first }.filter { badges[it]?.contains("Missing", true) == true || badges[it]?.contains("Not installed", true) == true }
        if (missing.isNotEmpty()) return missing.joinToString(" and ") { m -> m + " still reads Missing" + (vitaWhy[m]?.let { " (the pick failed: $it)" } ?: "") }
        wanted.map { it.first }.filter { it !in badges }.takeIf { it.isNotEmpty() }?.let { note("Vita3K: couldn't read the ${it.joinToString(" and ")} badge, so it wasn't checked", problem = false) }
        // 72r (Konkr-72o item 4): a card that already read Installed had nothing picked: said, with where Vita3K keeps it.
        val already = wanted.map { it.first }.filter { it !in vitaPicked && badges[it]?.contains("Installed", true) == true }
        if (already.isNotEmpty()) {
            val cfg = try { ShizukuShell.run("cat /sdcard/Android/data/$pkg/files/config.yml").text } catch (_: Exception) { "" }
            note(Build72cRules.vitaAlreadyLine(already, Build72cRules.vitaPrefPath(cfg)), problem = false)
        }
        return null
    }
    /** 72r: the firmware cards whose Install was pressed (and their PUP picked) this run. */
    private val vitaPicked = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** Build 72 (M3): why a Vita3K firmware card's own install stopped, by its heading. */
    private val vitaWhy = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun vitaPart(heading: String, key: String): List<Step> = listOf(
        Step.IfFile(key, listOf(
            // Vita3K 4447 (RG557, test 57): the page showed only "Pre-Install Package" and no Main Firmware card. Then the
            // card is left out here and its library's "Missing components" > Install Firmware route installs it instead.
            // Build 72 (M3): its own reason is kept for the final line instead of being dropped by a Try
            // (maps/org.vita3k.emulator/VITA3K_CRAWL_0.2.1-4445_rotate.md: Install > picker > "Install Successful" > OK).
            Step.Do {
                vitaWhy.remove(heading); vitaPicked.remove(heading)
                val e = runSteps(listOf(Step.IfButtonBelow(heading, "Install", VITA_CARDS, listOf(
                    Step.Do { vitaPicked += heading; pickPupFirst(key, "Vita3K") }, // 72k: Downloads first (Rotate: the picker opened at the card's bios)
                    Step.WaitFor("Install Successful", 240_000),
                    Step.Press("OK", scroll = false),
                    Step.WaitGone("Install Successful")
                ), done = "[^A-Za-z]*Installed.*|Reinstall")), "org.vita3k.emulator")
                if (e == STOPPED) e else { if (e != null) vitaWhy[heading] = e; null }
            }
        )),
        Step.Do { noteMissing(key, "Vita3K") }
    )

    /**
     * Vita3K first run: Welcome, Next, Install Firmware page: Main Firmware (PSVUPDAT.PUP) and
     * Font Package (PSP2UPDAT.PUP) from the card, skipping any already "Installed", Open Library.
     * Runs after its data folder has been moved to the card, so the firmware lands there.
     */
    val VITA3K_FIRMWARE = Script("Vita3K firmware", "org.vita3k.emulator") { _ ->
        listOf(
            // "Update Available" only opens a web page; the app was just downloaded, so it is closed.
            Step.WaitFor("Update Available|Welcome to Vita3K|^Install Firmware$", 15_000, optional = true),
            Step.IfShown("^Update Available$", listOf(Step.Press("Cancel", scroll = false, optional = true), Step.Pause(1_500))),
            Step.WaitFor("Welcome to Vita3K|^Install Firmware$", 15_000, optional = true),
            Step.IfShown("Welcome to Vita3K", listOf(Step.Press("Next", scroll = false), Step.WaitFor("^Install Firmware$"))),
            // Build 72b item 15 (Rotate 72a "couldn't find Open Library"): a Vita3K past its wizard but with no firmware opens on
            // its library's "Firmware Required" card, which also has an "Install Firmware" button (maps/org.vita3k.emulator/
            // VITA3K_CRAWL_0.2.1-4447_portal.md page 4). That page is not the wizard: the library route below installs from it.
            Step.IfNotShown("Firmware Required", listOf(Step.IfShown("^Install Firmware$", vitaPart("Main Firmware", "PSVUPDAT.PUP") + vitaPart("Font Package", "PSP2UPDAT.PUP") +
                listOf(Step.Do { vitaCardsInstalled() }, Step.Press("Open Library", scroll = false))))),
            // 4454 (Rotate 72k): "Update Available" shows on every launch, also right after Open Library: Cancel (never Update).
            Step.WaitFor("^Update Available$", 4_000, optional = true),
            Step.IfShown("^Update Available$", listOf(Step.Press("Cancel", scroll = false, optional = true), Step.Pause(1_500))),
            // It only remembers the wizard is done once its library has been up for a few seconds.
            Step.WaitFor("^No apps installed$|^Install App$|^Filter$|^Missing components|Firmware Required", 20_000),
            Step.Pause(5_000)
        ) + listOf("Main Firmware" to "PSVUPDAT.PUP", "Font" to "PSP2UPDAT.PUP").map { (part, key) ->
            // Its library says what is still missing, and installs it from there (Vita3K 4431).
            Step.IfShown("^Missing components|Firmware Required", listOf(Step.IfShown("^\\W*" + part + "|Missing components:.*" + part, listOf(Step.IfFile(key, listOf(
                Step.Press("Install Firmware", scroll = false),
                Step.WaitFor("^Firmware \\(PUP\\)$"),
                Step.Press("Firmware \\(PUP\\)", scroll = false),
                Step.Do { pickPupFirst(key, "Vita3K") },
                Step.WaitFor("Install Successful", 240_000),
                Step.Press("OK", scroll = false),
                Step.WaitGone("Install Successful"),
                Step.Pause(3_000)
            ))))))
        }
    }

    /**
     * aPS3e first run: Welcome, Next Step, "install the PS3 firmware": Select Firmware
     * (PS3UPDAT.PUP from the card), then its install.
     */
    // 72p (Flip 2 72o: "PS3 ISO directory didn't appear": with no PS3UPDAT.PUP its firmware page won't move on).
    val APS3E_FIRMWARE = Script("aPS3e firmware", "aenu.aps3e", grantLabel = "aPS3e",
        skip = { needsFile(it, "PS3UPDAT.PUP", "PS3UPDAT.PUP (the PS3 firmware)") }) { pad ->
        listOf(
            // Run 69 (fix 4B): never "done" with nothing seen. One of its own pages must show, or the script stops.
            Step.WaitFor("Welcome to aPS3e|PS3UPDAT|must install the PS3 firmware|Select Game", 15_000, why = "its first page didn't appear"),
            Step.IfShown("Welcome to aPS3e", listOf(Step.PressId(":id/next_step"), Step.WaitFor("PS3UPDAT"))),
            Step.IfShown("must install the PS3 firmware", listOf(
                // The button reads "Select firmware…" until installed, then "Firmware installed".
                Step.IfShown("^Select firmware", listOf(
                    Step.IfFile("PS3UPDAT.PUP", listOf(
                        Step.PressId(":id/install_firmware_btn"),
                        Step.PickFile("PS3UPDAT.PUP"),
                        Step.WaitFor("^Firmware installed$", 300_000),
                        // Fix 4C: read it again after a moment, so a label that flips back is caught.
                        Step.Pause(3_000),
                        Step.WaitFor("^Firmware installed$", 5_000, why = "its firmware install didn't stay finished")
                    )),
                    Step.Do { noteMissing("PS3UPDAT.PUP", "aPS3e") }
                )),
                Step.PressId(":id/next_step"),
                // Game folder: card Roms/ps3.
                Step.WaitFor("PS3 ISO directory"),
                Step.PressId(":id/select_ps3_iso_dir_btn"),
                Step.PickRomFolder("ps3"),
                Step.Pause(2_000),
                Step.PressId(":id/next_step"),
                // Font: the one in the PS3 firmware.
                Step.WaitFor("select a font file"),
                Step.Press("From Firmware", scroll = false),
                Step.Pause(1_000),
                Step.PressId(":id/next_step"),
                // GPU driver: built-in for now (Turnip T30 comes with the Turnip roadmap item).
                // "Use Custom Driver" starts ticked and Next stays off until a driver is chosen: untick it.
                // Konkr test 61 (Mali): no GPU driver page at all, the last page came straight after the font. The driver page,
                // when it shows, gets only the default (built-in) or the newest Turnip, never another driver.
                Step.WaitFor("select a GPU driver|most suitable configuration", 180_000, why = "neither its GPU driver page nor its last page appeared"),
                Step.IfShown("select a GPU driver", listOf(*(if (pad.turnipZip.isNotBlank()) arrayOf<Step>(
                    // Newest Mr Purple Turnip: keep "Use Custom Driver" on and add the zip from Downloads.
                    Step.IfNotChecked(":id/enable_custom_gpu_driver", listOf(Step.PressId(":id/enable_custom_gpu_driver"))),
                    Step.Pause(800),
                    Step.Press("Add Custom Driver.*", scroll = false),
                    Step.PickDownload(pad.turnipZip),
                    Step.Pause(2_500),
                    // Build 72: the driver lines are written later only if its page shows the driver's path now.
                    Step.Do { aps3eDriverPicked = TapHelper.sees("GPU Driver Path:\\s*\\S", "aenu.aps3e"); null },
                    Step.IfNotShown("GPU Driver Path:\\s*\\S", listOf(Step.IfChecked(":id/enable_custom_gpu_driver", listOf(Step.PressId(":id/enable_custom_gpu_driver")))))
                ) else arrayOf<Step>(
                    Step.IfChecked(":id/enable_custom_gpu_driver", listOf(Step.PressId(":id/enable_custom_gpu_driver")))
                )), Step.Pause(800), Step.PressId(":id/next_step"))),
                // Last page: it closes the wizard and opens its game list.
                // "Loading…", then a last page with Finish, which opens the game list ("Select Game").
                Step.WaitFor("most suitable configuration", 180_000),
                Step.PressId(":id/next_step"),
                Step.WaitFor("Select Game", 20_000),
                Step.Pause(2_000)
            )),
            // Build 72 (BUILD72_SPEC 11.4): Key Mappers is never opened. Tapping a row there takes the next key, Back included, as
            // its binding (maps/aenu.aps3e/APS3E_CRAWL_2.43_rp6.md); the defaults already match a standard pad.
            Step.WaitFor("Select Game", 15_000, optional = true)
        ) + (if (pad.turnipZip.isBlank()) emptyList() else listOf(Step.Do { aps3eDriverLines(pad.turnipZip) }))
    }

    /**
     * Build 72 (BUILD72_SPEC 11.3): with the Turnip zip added on its driver page, the tick is not relied on. aPS3e is closed and
     * Android/data/aenu.aps3e/files/aps3e/config/config.yml gets exactly two lines changed ([FileEdits.aps3eDriver]):
     * "Use Custom Driver: true" and "Custom Driver Library Path: /data/user/0/aenu.aps3e/aps3e/aps3e/driver/<zip name>/<the .so
     * in the zip>" (config.pre-clear.yml of maps/aenu.aps3e/crawl-2.43-rp6/settings, lines 141-142). Read back.
     */
    @Volatile private var aps3eDriverPicked = false

    private fun aps3eDriverLines(zip: String): String? {
        val pkg = "aenu.aps3e"
        if (!aps3eDriverPicked) return null
        aps3eDriverPicked = false
        val access = StorageAccess()
        val yml = access.resolve("Android/data/$pkg/files/aps3e/config/config.yml")
        val so = try { java.util.zip.ZipFile(java.io.File(access.resolve("Download"), zip)).use { z ->
            z.entries().asSequence().map { it.name }.firstOrNull { it.endsWith(".so") }?.substringAfterLast('/') } } catch (_: Exception) { null }
        if (so == null) { note("aPS3e: no .so found in $zip, so its custom driver lines weren't written"); return null }
        // aPS3e's own private path, written into its file as it writes it (not a path RGF Setup opens).
        val lib = listOf("", "data", "user", "0", pkg, "aps3e", "aps3e", "driver", zip.removeSuffix(".zip"), so).joinToString("/")
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(1_500)
        val before = try { String(access.readBytes(yml)) } catch (_: Exception) { null }
        if (before == null) { note("aPS3e: its config.yml isn't there yet, so the driver lines were left to its driver page (set, not checked)", problem = false); return null }
        val after = FileEdits.aps3eDriver(before, lib)
        if (after == null) { note("aPS3e: its config.yml has no custom driver lines, so it was left as it is"); return null }
        if (after != before) {
            val bak = java.io.File(yml.parentFile, "config.yml.rgf-backup")
            try { if (!access.exists(bak)) access.writeBytes(bak, before.toByteArray()) } catch (_: Exception) {}
            try { access.writeBytes(yml, after.toByteArray()) } catch (e: Exception) { note("aPS3e: couldn't write config.yml (" + e.message + ")"); return null }
        }
        val back = try { String(access.readBytes(yml)) } catch (_: Exception) { "" }.lines().map { it.trim() }
        if ("Use Custom Driver: true" in back && "Custom Driver Library Path: $lib" in back) note("aPS3e: custom driver lines in config.yml (read back)", problem = false)
        else note("aPS3e: its custom driver lines didn't read back in config.yml")
        return null
    }

    /**
     * The ARMSX family (ARMSX1/2/3 share one wizard, mapped 22 Nov with the crawler). It reopens on
     * the page where it was left, so each page is handled only if it is showing, in order:
     * Welcome -> App Data Folder = Custom folder = card <dataFolder>/ (saves, states, configs; the
     * owner's storage rule) -> [middle: BIOS folder or PS3 firmware] -> Select ROMs folder = card
     * Roms/<roms> -> Apply & Finish -> Let's Go -> Library. Next stays disabled until a page is done.
     */
    /** "Second screen" (29 Dec, ARMSX2 3.1): only on two-screen handhelds; its switch is already on in a first setup, Next saves it. */
    internal const val ARMSX_OPTIONAL = "(Performance|GPU driver|Second screen)"
    /** Any wizard page after the data folder one. */
    private const val ARMSX_AFTER_DATA = "^Select your BIOS$|^Pick a folder of PS\\d? ?BIOS|^Install PS3 firmware$|^Select ROMs folder$|^Apply & Finish$|^Library$"

    private fun armsxWizard(app: String, roms: String, middle: List<Step>): List<Step> = listOf(
        Step.WaitFor("Welcome to ARMSX|^App Data Folder$|^Select your BIOS$|^Pick a folder of PS\\d? ?BIOS|^Install PS3 firmware$|^Select ROMs folder$|^Apply & Finish$|^Library$", 40_000),
        // ("App Data Folder" is also listed on the Welcome page, so wait for the data page's own text.)
        Step.IfShown("Welcome to ${armsxTitle(app)}", listOf(
            Step.Pause(1_500),
            // RG557 (Android 14, test 57): all three sat on Welcome ("Hit Next to get started") and Next never moved them on.
            Step.Do { armsxWelcome(app) }
        )),
        // Build 72 (BUILD72_SPEC 4): the data folder stays "Internal", the default. ARMSX2 2.9.7 and ARMSX1 0.3.6 have no
        // "Custom folder" row (maps/com.armsx2/ARMSX2_CRAWL_2.9.7_rp6.md, maps/com.nanodata.armsx/ARMSX1_CRAWL_0.3.6_rp6.md);
        // ARMSX3 1.7.2 has one (maps/com.armsx3/ARMSX3_CRAWL_1.7.2_rotate.md) but must not use it either.
        Step.IfShown("^Where (PS3 save data|memory cards)", listOf(
            Step.Press("Next", scroll = false),
            Step.WaitFor(ARMSX_AFTER_DATA, 15_000)
        ))
    ) + middle + listOf(
        Step.WaitFor("^Select ROMs folder$|^Apply & Finish$|^Library$", 20_000, optional = true),
        Step.IfShown("^Select ROMs folder$", listOf(
            Step.WaitFor("^Pick ROMs Folder$|^Add Another Folder$|^Remove$|" + RomFolders.pathRegex(lastPad?.cardRoot.orEmpty(), roms), 20_000),
            Step.IfNotShown(RomFolders.pathRegex(lastPad?.cardRoot.orEmpty(), roms), listOf(
                // 26 Dec: with another folder listed already, the button is "Add Another Folder", under it.
                Step.IfNotShown("^Pick ROMs Folder$", listOf(Step.Do { findRow("^Add Another Folder$", armsxPkg(app), 6); null })),
                Step.Press("Pick ROMs Folder|Add Another Folder", scroll = false),
                Step.PickRomFolder(roms),
                Step.WaitFor(RomFolders.pathRegex(lastPad?.cardRoot.orEmpty(), roms), 20_000)
            )),
            Step.Press("Next", scroll = false),
            Step.WaitFor("^$ARMSX_OPTIONAL$|^Apply & Finish$|^Library$", 30_000)
        ))
    ) + armsxFinish(app)

    /** The wizard's pages after the ROMs one, to its Library. */
    private fun armsxFinish(app: String): List<Step> = (1..4).map {
        // Optional pages left at their defaults (ARMSX2: Performance, GPU driver: Turnip T30 comes later).
        Step.IfShown("^$ARMSX_OPTIONAL$", listOf(
            Step.Pause(800),
            Step.IfShown("^$ARMSX_OPTIONAL$", listOf(Step.Press("Next", scroll = false, optional = true))),
            Step.Pause(1_200)
        ))
    } + listOf(
        Step.WaitFor("^Apply & Finish$|^Library$", 30_000),
        Step.IfShown("^Apply & Finish$", listOf(
            Step.WaitFor("^Let.s Go$", 60_000),
            Step.Press("Let.s Go", scroll = false)
        )),
        // Done only when its game library is showing (no false "done" if a page was missed).
        Step.Do { armsxLibrary(app) }
    )

    /**
     * Owner, 26 Dec 2026 (RG 55G1, ARMSX2 3.0.1): its wizard was finished with another SD card, so it opened on its Library and kept
     * F929-FA97:Roms/Ps2, a card that wasn't inserted. When the app holds no access to the chosen games folder: side menu >
     * "Setup / Change Folders" reopens the same wizard at its data folder page (mapped on 3.0.6: that page's Next keeps the data
     * folder it has, a custom one too; the settings files stayed the same); the folder is added on the ROMs page next to
     * the old ones, which are kept. In a Try: when a page is different the app is opened again and the check says what is missing.
     */
    private fun armsxThisCard(app: String, roms: String, middle: List<Step>): List<Step> {
        val dir = RomFolders.find(lastPad?.cardRoot.orEmpty(), roms) ?: return emptyList()
        val pkg = armsxPkg(app)
        val add = "Pick ROMs Folder|Add Another Folder"
        val steps = listOf(
            Step.Do { note("$app: it doesn't have this card's games folder yet (${RomFolders.relPath(dir).joinToString("/")}), so it is added; its other folders are kept", problem = false); null },
            Step.Press("Open navigation", scroll = false),
            Step.Pause(1_500),
            Step.Do { armsxMenuRow(pkg, "Setup / Change Folders") },
            Step.WaitFor("^Where (PS3 save data|memory cards)|Welcome to ${armsxTitle(app)}", 15_000, why = "its Setup / Change Folders page didn't open"),
            Step.IfShown("Welcome to ${armsxTitle(app)}", listOf(Step.Pause(1_500), Step.Do { armsxWelcome(app) })),
            Step.IfShown("^Where (PS3 save data|memory cards)", listOf(
                Step.Press("Next", scroll = false),
                Step.WaitFor(ARMSX_AFTER_DATA, 15_000)
            ))
        ) + middle + listOf(
            Step.WaitFor("^Select ROMs folder$", 20_000),
            Step.Pause(800),
            Step.Do { if (findRow("^($add)$", pkg, 6)) null else "couldn't find its Add Another Folder button" },
            Step.Press(add, scroll = false),
            Step.PickRomFolder(roms),
            // Its page may show an old folder of the same name, so the folder permission is the proof.
            Step.Do { if (retry(20, 1_000) { PostChecks.holdsGamesFolder(pkg, lastPad?.cardRoot.orEmpty(), roms) != false }) null else "it didn't keep the games folder" },
            Step.WaitFor("^Select ROMs folder$", 20_000),
            Step.Press("Next", scroll = false),
            Step.WaitFor("^$ARMSX_OPTIONAL$|^Apply & Finish$|^Library$", 30_000)
        ) + armsxFinish(app)
        val fix = Step.IfNoGrant(roms, listOf(Step.Try(steps), Step.Do { armsxRecover(app) }))
        // ARMSX3 may hold its folder another way (all-files access), so only when its library is empty.
        return listOf(Step.Pause(1_500), if (app == "ARMSX3") Step.IfShown("^Total games: 0$", listOf(fix)) else fix)
    }

    /** A row of the ARMSX side menu, pressed. The menu is its own list over the library, so it is swiped on its own rows. */
    private fun armsxMenuRow(pkg: String, row: String): String? {
        val want = Regex("^\\s*" + Regex.escape(row) + "\\s*$", RegexOption.IGNORE_CASE)
        val menu = Regex("^(Boot BIOS|Launch Game|RetroAchievements|Settings|All Core Settings|BIOS Location|PS3 Firmware|Memory Cards|Load / Manage Saves|Controls)$")
        val h = MainScreen.size().height
        for (i in 0 until 8) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            val seen = TapHelper.screen(pkg)
            seen.lastOrNull { want.matches(it.text) && it.bounds.height() > 0 && it.bounds.bottom < h - 8 }?.let {
                TapHelper.tapAt(it.bounds.exactCenterX(), it.bounds.exactCenterY()); return null }
            val x = seen.lastOrNull { menu.matches(it.text.trim()) }?.bounds?.exactCenterX()?.toInt() ?: return "its side menu didn't open"
            MainScreen.input("swipe $x ${h * 7 / 10} $x ${h * 4 / 10} 500")
            Thread.sleep(1_200)
        }
        return "couldn't find \"$row\" in its side menu"
    }

    /** After [armsxThisCard]: back on its Library, else closed and opened again (its data is kept). Never fails. */
    private fun armsxRecover(app: String): String? {
        val pkg = armsxPkg(app)
        fun up(): Boolean { TapHelper.freshen(); val t = TapHelper.screen(pkg).map { it.text.trim() }; return "Open navigation" in t && "Library" in t }
        if (up()) return null
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(1_000)
        val launcher = launcherOf(pkg)
        if (launcher != null) MainScreen.start("--activity-clear-task -n $launcher") else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        TapHelper.waitForApp(pkg, 20_000)
        val end = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) { if (up()) break; Thread.sleep(700) }
        return null
    }

    private fun armsxPkg(name: String) = mapOf("ARMSX1" to "com.nanodata.armsx", "ARMSX2" to "com.armsx2", "ARMSX2 Nightly" to PackExtras.ARMSX2_NIGHTLY).getOrDefault(name, "com.armsx3")
    /** The name on its own pages: the nightly calls itself ARMSX2. */
    private fun armsxTitle(name: String) = name.removeSuffix(" Nightly")


    /**
     * Owner, 27 Nov (every Android version): a press is checked from a fresh read; when nothing on screen changed (RG557 and Classic,
     * Android 14: ARMSX Welcome, RetroHrai, Cemu, Citra presses that went nowhere), the same button is pressed again as a finger tap
     * at its centre, up to 3 more times (pressOnTo's limits). Never for a switch or tick box (a second press would undo it), and
     * each retry waits 4 s first, so a slow page (a picker opening late) is not pressed twice. Costs nothing when the first press works.
     */
    private fun pressVerified(regex: String, exact: Boolean, pkg: String?, scroll: Boolean): Boolean {
        // Review finding 6: sign-in scripts keep exactly the test 60 single press (no second tap while a sign-in is in flight).
        if (sensitiveNow) return TapHelper.press(regex, exact, pkg, scroll)
        // Review finding 7: a press that opens Android's picker is never tapped again (a second picker reset ES-DE on the
        // RG557): wait up to 12 s for the picker instead.
        if (nextIsPicker) {
            if (!TapHelper.press(regex, exact, pkg, scroll)) return false
            val end = System.currentTimeMillis() + 12_000
            while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
                if (TapHelper.sees("Use this folder|Show roots", PICKER)) break
                Thread.sleep(500)
            }
            return true
        }
        fun look(): List<TapHelper.Item> { TapHelper.freshen(); return TapHelper.screen() }
        fun sig(items: List<TapHelper.Item>) = items.joinToString("\n") { "${it.pkg}|${it.text}|${it.bounds.toShortString()}|${it.checked}" }
        val re = Regex(if (exact) "^\\s*(?:$regex)\\s*$" else regex, RegexOption.IGNORE_CASE)
        val before = look()
        val target = before.lastOrNull { (pkg == null || it.pkg == pkg) && re.containsMatchIn(it.text) }
        if (!TapHelper.press(regex, exact, pkg, scroll)) return false
        // Scrolled to find it, nothing readable, or a switch: today's single press.
        if (target == null || target.checked != null) return true
        val was = sig(before)
        for (retry in 1..3) {
            val end = System.currentTimeMillis() + 4_000
            while (System.currentTimeMillis() < end) {
                Thread.sleep(500)
                if (RunControl.stopRequested) return true
                if (sig(look()) != was) return true
            }
            val now = look()
            val same = now.lastOrNull { (pkg == null || it.pkg == pkg) && re.containsMatchIn(it.text) && it.bounds == target.bounds } ?: return true
            Log.i(TAG, "press \"$regex\": the screen didn't change, finger tap $retry at ${same.bounds.centerX()},${same.bounds.centerY()}")
            TapHelper.tapAt(same.bounds.exactCenterX(), same.bounds.exactCenterY())
        }
        return true
    }
    /**
     * Presses [button] (whole label) until [after] shows (a label, or a view id), up to 4 times. Each look is a fresh read (Android 14+ node cache:
     * a cached page looks as if nothing moved). From the second press on it is also tapped at its centre (a real touch, in
     * case the click on its node did nothing: a page still sliding in). RG557 test 57: ARMSX1/2/3 sat on Welcome and
     * RetroHrai on its "Step 1 of 4" page after one press each.
     */
    internal fun pressOnTo(pkg: String, button: String, after: String, what: String): String? {
        val afterRe = Regex(after, RegexOption.IGNORE_CASE)
        val buttonRe = Regex("^\\s*(?:$button)\\s*$", RegexOption.IGNORE_CASE)
        fun look(): List<TapHelper.Item> { TapHelper.freshen(); return TapHelper.screen(pkg) }
        for (attempt in 1..4) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.isOn) return HELPER_GONE
            val seen = look()
            if (seen.any { afterRe.containsMatchIn(it.text) || afterRe.containsMatchIn(it.viewId) }) return null
            val b = seen.lastOrNull { buttonRe.matches(it.text) }
            // Review finding 16: press OR finger tap, never both within 600 ms (a tap after a press that worked lands on
            // the next page at the old spot). Tries 1 and 3 press, 2 and 4 tap; each then waits 6 s.
            val pressed = if (attempt % 2 == 0 && b != null) { TapHelper.tapAt(b.bounds.exactCenterX(), b.bounds.exactCenterY()); true }
                else TapHelper.press(button, exact = true, pkg = pkg, scroll = false)
            Log.i(TAG, "$what: ${if (attempt % 2 == 0 && b != null) "finger tap" else "press"} $attempt (${if (pressed) "pressed" else "not found"}${if (b?.enabled == false) ", disabled" else ""})")
            val end = System.currentTimeMillis() + 6_000
            while (System.currentTimeMillis() < end) {
                Thread.sleep(500)
                if (look().any { afterRe.containsMatchIn(it.text) || afterRe.containsMatchIn(it.viewId) }) return null
            }
        }
        return "it stayed on its $what (pressing it didn't move it on)"
    }

    /** ARMSX Welcome -> the data folder page (or any later one). */
    private fun armsxWelcome(name: String): String? =
        pressOnTo(armsxPkg(name), "Next", "^Where (PS3 save data|memory cards)|$ARMSX_AFTER_DATA", "$name Welcome page")

    /**
     * Its library, after Let's Go. ARMSX3 first compiles the firmware it has just installed, with a count ("19 of 76"):
     * on the Retroid Pocket Duo it was still at 19 after a minute (25 Nov), so the wait goes on as long as the count moves.
     */
    private fun armsxLibrary(name: String): String? {
        val pkg = armsxPkg(name)
        val start = System.currentTimeMillis()
        var moved = start
        var last = ""
        var libraryAt = 0L
        var digits = ""
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.isOn) return HELPER_GONE
            TapHelper.arm(5 * 60_000L)
            if (!TapHelper.screenOn()) wakeScreen()
            val now = System.currentTimeMillis()
            // Fresh read: on Android 14+ (Duo) the node cache can keep an old count, which would look frozen.
            TapHelper.freshen()
            val seen = TapHelper.screen(pkg).map { it.text.trim() }
            val compiling = seen.any { it.startsWith("Compiling", true) }
            // Its library is also up for a moment before the compiling starts: closed then, nothing was compiled (Duo, 25 Nov).
            if (!compiling && seen.any { it.equals("Library", true) }) {
                if (libraryAt == 0L) libraryAt = now
                if (pkg != "com.armsx3" || now - libraryAt > 15_000) return null
            } else libraryAt = 0L
            if (compiling) {
                val count = seen.firstNotNullOfOrNull { COMPILE_COUNT.find(it)?.value }.orEmpty()
                // Every number on its screen (the count, a module's own progress): the 4-minute rule is on all of them.
                val all = seen.filter { t -> t.length in 1..80 && t.any { it.isDigit() } }.distinct().joinToString(" | ") +
                    (if (pkg == "com.armsx3") Build75pRules.armsx3Progress(armsx3Log()).let { if (it.isEmpty()) "" else " | log $it" } else "")
                if (pkg == "com.armsx3" && Build75pRules.armsx3CompileDone(armsx3Log())) return null // 75p: its own log says finished
                if (count != last || all != digits) { last = count; digits = all; moved = now }
                // Owner (27 Nov, Duo): the compile works, only slowly. Once it is counting, ARMSX3 is parked: the other apps are
                // set up meanwhile and it is looked at again until its library shows (Set Up's parked-app wait).
                if (ParkRules.parkCompile(pkg, compiling, count, parkCompile))
                    throw ParkSignal(ARMSX3_COMPILED, "firmware compile", emptyList())
                if (now - moved > STALL_MS) return "it stopped compiling its firmware (at $last, nothing moved for 4 minutes)"
                if (now - start > 3 * 60 * 60_000L) return "it was still compiling its firmware after 3 hours ($last)"
            } else if (libraryAt == 0L && now - maxOf(start, if (last.isEmpty()) start else moved) > 60_000L) return "its library didn't appear"
            else if (last.isNotEmpty() && seen.isEmpty()) Thread.sleep(500)
            Thread.sleep(1_000)
        }
    }
    private val COMPILE_COUNT = Regex("\\d+ ?(of|/) ?\\d+")

    /**
     * [rel] under the card: "a|b" = either; "dir/**/name" = name anywhere under dir (3 levels). Paths under Android/data are
     * looked at through the shell (the app can't see other apps' folders there). ARMSX2/ARMSX3 1.7.x keep their data in the
     * card's Android/data/<pkg>/files when "SD Card" is chosen (Duo, 27 Nov).
     */
    internal fun cardPathThere(card: String, rel: String): Boolean = rel.split('|').any { one ->
        if (one.contains("/**/")) {
            val dir = java.io.File(card, one.substringBefore("/**/")).absolutePath
            val r = ShizukuShell.run("find " + ShizukuShell.q(dir) + " -maxdepth 3 -iname " + ShizukuShell.q(one.substringAfter("/**/")) + " 2>/dev/null | head -1")
            r.ok && r.text.isNotBlank()
        } else {
            val f = java.io.File(card, one)
            f.exists() || (one.startsWith("Android/data/") && ShizukuShell.run("ls -d " + ShizukuShell.q(f.absolutePath)).code == 0)
        }
    }

    /**
     * ARMSX2's settings file: on the card (its ARMSX2 folder, or the card's Android/data), else (run 69, fix 14, Konkr: its
     * wizard was already done and the file wasn't on the card) in its own folder on internal storage, which is accepted
     * with a note. Waits up to 60 s.
     */
    private fun armsx2Ini(app: String, pkg: String): String? {
        val card = lastPad?.cardRoot.orEmpty()
        val onCard = (if (pkg == "com.armsx2") "ARMSX2/PCSX2-Android.ini|" else "") + "Android/data/$pkg/files/**/PCSX2-Android.ini"
        val end = System.currentTimeMillis() + 60_000
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            if (cardPathThere(card, onCard)) return null
            if (!RomFolders.isInternal(card) && cardPathThere(RomFolders.INTERNAL, "Android/data/$pkg/files/**/PCSX2-Android.ini")) {
                note("$app: its data is in its own storage on this handheld, not on the card", problem = false)
                return null
            }
            if (System.currentTimeMillis() > end) return "PCSX2-Android.ini didn't appear on the card or in its own storage"
            Thread.sleep(500)
        }
    }

    /** Park ARMSX3 while it compiles its firmware (owner, 27 Nov). Off = wait in front, as before. */
    @Volatile var parkCompile = true

    /** The "done" of a parked ARMSX3 compile: its library shows and nothing says Compiling (checked twice, 3 s apart). */
    internal const val ARMSX3_COMPILED = "armsx3:compiled"

    /** 75p: ARMSX3's own log (read-only grep on the handheld; the data folder may be on the card), only the lines the rules read. */
    private fun armsx3Log(): String = try {
        String(ShizukuShell.run("f=\$(ls -t /storage/*/Android/data/com.armsx3/files/cache/ARMSX3.log /sdcard/Android/data/com.armsx3/files/cache/ARMSX3.log 2>/dev/null | head -1); " +
            "[ -n \"\$f\" ] && grep -E '${Build75pRules.ARMSX3_LOG_LINES}' \"\$f\"").out)
    } catch (_: Exception) { "" }

    /** Times this run closed ARMSX3's "newer Turnip driver" box (capped: a box that won't close isn't pressed forever). */
    @Volatile internal var armsx3BoxCloses = 0
    private fun armsx3Compiled(pkg: String): Boolean {
        if (Build75pRules.armsx3CompileDone(armsx3Log())) { Log.i(TAG, "ARMSX3: its own log says the compile finished"); return true }
        // 23 Dec (Odin 3 Portal, ARMSX3 1.9.8): a "There is a newer release of the ARMSX2 Turnip graphics driver" box came up over the
        // library when the compile ended, so the library was never seen. The box is closed (the driver is not changed), and
        // "log file N of N, module M of M" with both counts full also means finished.
        TapHelper.freshen()
        if (armsx3BoxCloses < 3 && TapHelper.sees("(?i)newer release of the .*Turnip graphics driver", pkg)) {
            armsx3BoxCloses++
            if (!TapHelper.press("(?i)^(Later|Not now|Cancel|Close|Dismiss|No|No thanks|Skip|Keep current)$", exact = true, pkg = pkg, scroll = false))
                MainScreen.input("keyevent 4")
            onNote?.invoke("ARMSX3: closed its \"newer Turnip driver\" box (the driver was left as it is)", false)
            Thread.sleep(1_500); TapHelper.freshen()
        }
        // Fable review 23 Dec: the counts are RGF's own reading of ARMSX3's log (progressText), not its screen.
        if (Build75pRules.armsx3CountsFull("log " + Build75pRules.armsx3Progress(armsx3Log()))) { Log.i(TAG, "ARMSX3: its log counts are full"); return true }
        fun now(): Boolean {
            TapHelper.freshen()
            val seen = TapHelper.screen(pkg).map { it.text.trim() }
            return seen.none { it.startsWith("Compiling", true) } && seen.any { it.equals("Library", true) }
        }
        if (!now()) return false
        Thread.sleep(3_000)
        return now()
    }

    /** BIOS page (ARMSX1/2): "Select BIOS" -> card bios/ folder; it adds every BIOS inside and picks one. */
    /** The BIOS page: "Select your BIOS", or (ARMSX1 on the Konkr, 27 Nov) no title, only "Pick a folder of PS1 BIOS files…". */
    private const val BIOS_PAGE = "^Select your BIOS$|^Pick a folder of PS\\d? ?BIOS"
    private fun armsxBios(pad: Pad, ps2: Boolean): List<Step> {
        // Build 71 (RUN70 M1): the folder that holds this console's BIOS (bios, Roms/bios, Roms/roms/bios, Download; card first,
        // then internal), not always the card's top "bios" (Flip 2 and Rotate: "No BIOS files were found in that folder").
        val dir = BiosFolders.folderHolding(java.io.File(pad.cardRoot)) { if (ps2) BiosFolders.isPs2Bios(it) else BiosFolders.isPs1Bios(it) }
        val pick = if (dir == null) Step.PickFolder(listOf("bios")) else Step.PickFolder(RomFolders.relPath(dir), RomFolders.rootOf(dir))
        return listOf(
        Step.WaitFor(BIOS_PAGE, 20_000, optional = true),
        Step.IfShown(BIOS_PAGE, listOf(
            Step.WaitFor("^Select BIOS$|^BIOS selected$", 20_000),
            Step.Pause(800),
            Step.IfNotShown("^BIOS selected$", listOf(
                Step.Press("Select BIOS", scroll = false),
                pick,
                Step.WaitFor("^BIOS selected$", 60_000)
            )),
            Step.Press("Next", scroll = false),
            Step.WaitGone(BIOS_PAGE, 15_000)
        ))
    )
    }

    /** 72p (Flip 2 72o: ARMSX1 "BIOS selected didn't appear" with no PS1 BIOS anywhere): its BIOS page can't move on without one. */
    private fun needsBios(pad: Pad, ps2: Boolean): String? =
        // 72v (Fix B): the console's own BIOS file only; the old "any bios folder with files" fallback kept the skip from firing.
        if (BiosFolders.holds(java.io.File(pad.cardRoot)) { if (ps2) BiosFolders.isPs2Bios(it) else BiosFolders.isPs1Bios(it) }) null
        else Build72cRules.missingLine(if (ps2) "a PS2 BIOS (scph...bin)" else "a PS1 BIOS (scph5501.bin, scph1001.bin...)", "your bios folder",
            lookedIn(java.io.File(pad.cardRoot)))

    val ARMSX2_SETUP = armsx2Setup("ARMSX2", "com.armsx2")
    /** 29 Dec: ARMSX2's test builds, installed beside it: the same pages, its own data folder. */
    val ARMSX2_NIGHTLY_SETUP = armsx2Setup("ARMSX2 Nightly", PackExtras.ARMSX2_NIGHTLY)
    private fun armsx2Setup(app: String, pkg: String) = Script("$app setup", pkg, grantLabel = "ARMSX2",
        skip = { needsBios(it, ps2 = true) }) { pad ->
        // Its library shows before it has copied its files to the card and saved its settings: closed too early, there
        // is no settings file to sign in to (Retroid Pocket Duo, 25 Nov: it took about 6 s more).
        armsxWizard(app, "ps2", armsxBios(pad, ps2 = true)) + armsxThisCard(app, "ps2", armsxBios(pad, ps2 = true)) + listOf(Step.Do { armsx2Ini(app, pkg) }, Step.Pause(3_000))
    }
    val ARMSX1_SETUP = Script("ARMSX1 setup", "com.nanodata.armsx", grantLabel = "ARMSX1",
        skip = { needsBios(it, ps2 = false) }) { pad ->
        armsxWizard("ARMSX1", "psx", armsxBios(pad, ps2 = false)) + armsxThisCard("ARMSX1", "psx", armsxBios(pad, ps2 = false))
    }

    /** 31 Dec 2026: ARMSX1's Graphics backend on the chip where its Vulkan crashes ([Armsx1Rules]); side menu > Settings > Video. */
    val ARMSX1_OPENGL = Script("ARMSX1 renderer", Armsx1Rules.PKG) { _ ->
        listOf(
            Step.WaitFor("^Open navigation$|^Library$", 20_000),
            Step.IfNotShown("^Boot BIOS$", listOf(Step.Press("Open navigation", scroll = false))),
            Step.WaitFor("^Settings$", 10_000),
            Step.Press("^Settings$", scroll = false),
            Step.WaitFor("^Video$", 10_000),
            Step.Press("^Video$", scroll = false),
            Step.Seek("^\\s*Graphics backend\\s*$", why = "couldn't find its Graphics backend"),
            Step.Do { armsx1OpenGl() },
            Step.GamepadKey(4), Step.Pause(1_000)
        )
    }

    private fun armsx1OpenGl(): String? {
        fun now(): String? {
            TapHelper.freshen()
            return Armsx1Rules.chosen(TapHelper.screen(Armsx1Rules.PKG).map { Armsx1Rules.Cell(it.text, it.bounds.left, it.bounds.top, it.bounds.right, it.bounds.bottom, it.checked) })
        }
        var seen = now()
        if (seen == null) { Thread.sleep(1_500); seen = now() }
        if (seen == null) return "couldn't read its Graphics backend"
        if (seen != Armsx1Rules.VULKAN) { note("ARMSX1: renderer $seen (already, read back)", problem = false); return null }
        for (attempt in 1..2) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.press(Regex.escape(Armsx1Rules.OPENGL), exact = true, pkg = Armsx1Rules.PKG, scroll = false)) return "couldn't press \"${Armsx1Rules.OPENGL}\""
            for (i in 1..6) { Thread.sleep(500); seen = now(); if (seen == Armsx1Rules.OPENGL) break }
            if (seen == Armsx1Rules.OPENGL) { note("ARMSX1: renderer OpenGL (read back)", problem = false); return null }
        }
        return "its Graphics backend still reads \"${seen ?: "nothing"}\", not \"${Armsx1Rules.OPENGL}\""
    }

    /**
     * ARMSX3: the firmware page uses ARMSX3's own file browser (it has all-files access): the ◉ card
     * opens it; the card is listed by its volume id, then bios/Ps3/PS3UPDAT.PUP (wherever it was found).
     * Already "Firmware installed" (e.g. its card data folder kept from before) -> straight on.
     */
    // 72p (Flip 2 72o: "Install PS3 firmware didn't close" with no PS3UPDAT.PUP anywhere: that page won't move on without it).
    val ARMSX3_SETUP = Script("ARMSX3 setup", "com.armsx3", grantLabel = "ARMSX3",
        skip = { needsFile(it, "PS3UPDAT.PUP", "PS3UPDAT.PUP (the PS3 firmware)") }) { pad ->
        val firmware = listOf<Step>(
            Step.IfShown("^Install PS3 firmware$", listOf(
                // The page checks the data folder for firmware first; wait for either state.
                // Run 69 (fix 13): on a 960x720 screen (Konkr) the ◉ card is below the fold, so it is brought into view first.
                Step.Do { findRow("^◉$|^Firmware installed$", "com.armsx3", 6); null },
                Step.WaitFor("^◉$|^Firmware installed$", 30_000),
                Step.IfNotShown("^Firmware installed$", listOf(
                    Step.IfFile("PS3UPDAT.PUP", listOf(
                        Step.Press("◉", scroll = false),
                        Step.WaitFor("^Cancel$"),
                        Step.Do { armsx3Firmware(pad) },
                        Step.WaitFor("^Firmware installed$", 300_000)
                    )),
                    Step.Do { noteMissing("PS3UPDAT.PUP", "ARMSX3") }
                )),
                Step.Press("Next", scroll = false),
                Step.WaitGone("^Install PS3 firmware$", 15_000)
            ))
        )
        armsxWizard("ARMSX3", "ps3", firmware) + armsxThisCard("ARMSX3", "ps3", firmware)
    }

    /**
     * ARMSX3's own firmware file browser (1.7.2): a path line ("/storage/emulated/0/Download"), Cancel, sometimes storage buttons
     * ("Internal", "sdcard0", the card: RG557 yes, Retroid Pocket Classic no), then rows ".." and folders/files (shown with a folder
     * mark in front). Walks to the card's PS3UPDAT.PUP by the path line, waiting for it to change after every press.
     */
    private fun armsx3Firmware(pad: Pad): String? {
        val pkg = "com.armsx3"
        val rel = pad.files["PS3UPDAT.PUP"] ?: return "PS3UPDAT.PUP wasn't found on this handheld"
        var dir = (listOf(pad.cardRoot.trimEnd('/')) + rel.dropLast(1)).joinToString("/")
        fun row(name: String) = "^\\s*(\\S{1,2}\\s+)?" + Regex.escape(name) + "\\s*$"
        // 76y87 (Konkr Pocket Block, ARMSX3 1.9.6, 21 Dec 2026): the browser opens in internal Download, has no storage buttons and
        // no ".." at /storage/emulated/0, so the card can't be reached. A full firmware file (over 100 MB) in the folder it opens
        // in, or in internal Download when the card is out of reach, is picked there instead.
        val internalDl = "/storage/emulated/0/Download"
        fun fullFirmwareIn(d: String) = try { java.io.File(d, rel.last()).let { it.isFile && it.length() > 100_000_000L } } catch (_: Exception) { false }
        // Build 72c P5 (Rotate 72b run 2): ".." from the card lands on "/storage" itself, which counts as a place too (walked back down).
        // 75x (RG 55G1, Android 14, ARMSX3 1.7.6: the folder had opened (picture) but the path was read from the old tree): every read is fresh.
        fun texts(): List<String> { TapHelper.freshen(); return TapHelper.screen(pkg).map { it.text.trim() } }
        fun path(): String? = texts().firstOrNull { Build72cRules.armsxBrowserPath(it) }
        fun waitPath(old: String?, ms: Long = 8_000): String? {
            val end = System.currentTimeMillis() + ms
            while (System.currentTimeMillis() < end) { val p = path(); if (p != null && p != old) { Thread.sleep(600); return path() }; Thread.sleep(250) }
            return path()
        }
        var p = path() ?: run { Thread.sleep(1_500); path() } ?: return "its firmware browser didn't show where it is"
        if (p.trimEnd('/') != dir && fullFirmwareIn(p.trimEnd('/'))) { Log.i(TAG, "ARMSX3 firmware: picked in the folder it opened in ($p)"); dir = p.trimEnd('/') }
        // A storage button for the card's storage, when the browser has them and the path is on another storage.
        // 75v (RG 55G1, ARMSX3 1.7.6: chips "Internal" / "F929-FA97", ".." does nothing at /storage/emulated/0/Download): the chip is
        // pressed, and when the path doesn't move it is tapped with a finger; a chip row can be plain text with no click action.
        val storage = Build75vRules.storageChip(pad.cardRoot, RomFolders.isInternal(pad.cardRoot))
        val chip = "^\\s*" + Regex.escape(storage) + "\\s*$"
        fun switchStorage(from: String): String? {
            TapHelper.freshen()
            if (!TapHelper.sees(chip, pkg)) return null
            TapHelper.press(Regex.escape(storage), exact = true, pkg = pkg, scroll = false)
            var q = waitPath(from, 3_000)
            if (q != null && q != from) return q
            tapLabel(chip, pkg)
            q = waitPath(from, 4_000)
            return if (q != null && q != from) q else null
        }
        // 23 Dec (Classic, ARMSX3 1.9.8): walking out of internal storage to the card went through /storage/emulated, where Android
        // hides "0". When it opens in internal storage and internal Download holds the full firmware file, that one is picked.
        if (dir != internalDl && p.startsWith("/storage/emulated/0") && !p.startsWith(pad.cardRoot.trimEnd('/')) && fullFirmwareIn(internalDl)) {
            Log.i(TAG, "ARMSX3 firmware: opened in internal storage ($p); using $internalDl"); dir = internalDl
        }
        onNote?.invoke("  ARMSX3 browser: opened in $p, firmware wanted from $dir", false)
        // 23 Dec (Classic 76y99v trace: opened in Download where the firmware is, then the card chip was pressed and the walk back
        // hit the hidden "0"): only switched when it is not already in the folder wanted.
        if (p.trimEnd('/') != dir && !dir.startsWith("/storage/emulated/0") && !p.startsWith(pad.cardRoot.trimEnd('/'))) p = switchStorage(p) ?: p
        for (step in 1..12) {
            if (RunControl.stopRequested) return STOPPED
            if (p.trimEnd('/') == dir) break
            val next = if (dir.startsWith(p.trimEnd('/') + "/")) dir.removePrefix(p.trimEnd('/') + "/").substringBefore('/') else ".."
            TapHelper.freshen()
            if (next != ".." && !findRow(row(next), pkg, 40)) return "couldn't find the folder \"$next\" in its firmware browser (in $p)"
            TapHelper.freshen()
            if (!TapHelper.press(if (next == "..") "\\S{0,2}\\s*\\.\\." else row(next), exact = false, pkg = pkg, scroll = false)) {
                if (next == ".." && dir != internalDl && p.startsWith("/storage/emulated/0") && fullFirmwareIn(internalDl)) {
                    Log.i(TAG, "ARMSX3 firmware: the card can't be reached from $p; using $internalDl"); dir = internalDl; continue
                }
                return "couldn't open \"$next\" in its firmware browser (in $p)"
            }
            Log.i(TAG, "ARMSX3 firmware browser: $p -> $next")
            onNote?.invoke("  ARMSX3 browser: $p -> $next (to $dir)", false)
            var q = waitPath(p, if (next == "..") 8_000 else 3_000) ?: return "its firmware browser closed"
            // 75x: judged from a fresh read (path line, or the pressed row gone with ".." listed = we are inside it).
            if (q == p) q = Build75xRules.armsxBrowserNow(p, next, texts()) ?: p
            // 75w (RG 55G1, ARMSX3 1.7.6: the accessibility press on the "Emulator APKs" row did nothing): a finger tap on the row, twice.
            // 75x: only from a fresh read where the row is still listed, so a stale spot is never tapped.
            if (q == p && next != "..") {
                for (attempt in 1..2) {
                    if (RunControl.stopRequested) return STOPPED
                    val now = Build75xRules.armsxBrowserNow(p, next, texts())
                    if (now != null) { q = now; break }
                    tapLabel(row(next), pkg)
                    q = waitPath(p, 4_000) ?: return "its firmware browser closed"
                    if (q == p) q = Build75xRules.armsxBrowserNow(p, next, texts()) ?: p
                    if (q != p) break
                }
            }
            if (q == p) {
                // 75v: ".." stops at the storage root of this browser: the card chip is the way out (RG 55G1).
                val moved = if (next == "..") switchStorage(p) else null
                if (moved == null && next == ".." && dir != internalDl && p.startsWith("/storage/emulated/0") && fullFirmwareIn(internalDl)) { dir = internalDl; continue }
                if (moved == null) return "its firmware browser stayed in $p after pressing \"$next\""
                p = moved; continue
            }
            p = q
        }
        if (p.trimEnd('/') != dir) return "couldn't get to $dir in its firmware browser (in $p)"
        val file = rel.last()
        TapHelper.freshen()
        if (!findRow(row(file), pkg, 60)) return "couldn't find $file in $dir"
        TapHelper.freshen()
        if (!TapHelper.press(row(file), exact = false, pkg = pkg, scroll = false)) return "couldn't press $file"
        return null
    }

    /**
     * ES-DE first run (its configurator, mapped 23 Nov): Begin setup -> Storage permission (Set Up
     * has already granted all-files access) -> Application data directory = card ES-DE folder (an
     * existing "ES-DE"/"Es-DE" is reused, else ES-DE/ is made; owner: ES-DE's data on the card) ->
     * Games (ROMs) directory = the card's ROM folder -> Create system directories: Skip when the ROM
     * folder already has system folders, else Create them -> Setup complete -> I understand.
     */
    // No automatic Allow: pressed at once (0.0 s) the grant was lost and ES-DE went back to Welcome (RG557, 27 Nov); allowedThen answers it.
    val ES_DE_SETUP = Script("ES-DE setup", "org.es_de.frontend") { pad ->
        val root = java.io.File(pad.cardRoot)
        fun existing(vararg names: String) = root.listFiles()?.firstOrNull { f -> f.isDirectory && names.any { f.name.equals(it, true) } }?.name
        val dataDir = existing("ES-DE")?.let { listOf(it) } ?: AppHome.rel(pad.cardRoot, "ES-DE").also { if (pad.cardRoot.isNotBlank()) java.io.File(root, it.joinToString("/")).mkdirs() }
        val romsDir = existing("Roms") ?: "ROMs".also { if (pad.cardRoot.isNotBlank()) java.io.File(root, it).mkdirs() }
        val hasSystems = java.io.File(root, romsDir).listFiles()?.any { it.isDirectory } == true
        val pages = "Welcome to ES-DE|^Storage permission$|^Application data directory$|^Games \\(ROMs\\) directory$|^Create system directories|^Setup complete"
        listOf(
            Step.WaitFor(pages, 30_000, optional = true),
            // Build 72c P4 (PROBLEM_LOG.md P4, proven twice on the Rotate): every ES-DE button is a finger TAP (tapLabel), never an
            // accessibility click; the page change is read fresh (TapHelper refreshes every read below Android 14).
            Step.IfShown("Welcome to ES-DE", listOf(Step.Do { tapLabel("^Begin setup$", "org.es_de.frontend") }, Step.WaitFor(pages.substringAfter('|'), 15_000))),
            Step.IfShown("^Storage permission$", listOf(
                Step.WaitFor("^Already granted$", 10_000),
                // Pressed while its pages still slide, the press does nothing (RG557, 27 Nov): again until the next page shows.
                // 72q (RG557 72o, Android 14: a cached read still said "Already granted", the 2nd tap hit "Select directory" on the
                // same spot and opened the picker): one tap, then fresh reads; again only while a fresh read still shows its page
                // title 3 s later; a folder picker already on top is the data-directory picker.
                Step.Do {
                    val es = "org.es_de.frontend"
                    for (i in 1..3) {
                        if (RunControl.stopRequested) return@Do STOPPED
                        TapHelper.freshen()
                        if (TapHelper.sees("Show roots|Use this folder", PICKER)) {
                            note("ES-DE: its folder picker was already open: the Application data directory is picked there", problem = false)
                            return@Do runSteps(listOf(Step.PickFolder(dataDir), Step.Do { allowedThen("^Games \\(ROMs\\) directory$", es) }), es)
                        }
                        if (TapHelper.sees("^Application data directory$", es)) return@Do null
                        if (Build72cRules.tapAgain(i, TapHelper.sees("^Storage permission$", es))) tapLabel("^Already granted$", es)
                        val end = System.currentTimeMillis() + if (i == 1) 15_000 else 5_000
                        while (System.currentTimeMillis() < end) {
                            TapHelper.freshen()
                            if (TapHelper.sees("^Application data directory$", es) || TapHelper.sees("Show roots|Use this folder", PICKER)) break
                            if (System.currentTimeMillis() > end - (if (i == 1) 12_000 else 2_000) && TapHelper.sees("^Storage permission$", es)) break
                            Thread.sleep(400)
                        }
                    }
                    TapHelper.freshen()
                    if (TapHelper.sees("Show roots|Use this folder", PICKER))
                        return@Do runSteps(listOf(Step.PickFolder(dataDir), Step.Do { allowedThen("^Games \\(ROMs\\) directory$", es) }), es)
                    if (TapHelper.sees("^Application data directory$", es)) null else "\"^Application data directory$\" didn't appear"
                }
            )),
            Step.IfShown("^Application data directory$", listOf(
                Step.Do { tapLabel("^Select directory$", "org.es_de.frontend") }, // a click by accessibility opened TWO pickers (RG557): ES-DE then reset to Welcome
                Step.PickFolder(dataDir),
                Step.Do { allowedThen("^Games \\(ROMs\\) directory$", "org.es_de.frontend") }
            )),
            Step.IfShown("^Games \\(ROMs\\) directory$", listOf(
                // Build 72b item 16 (Rotate 72a, 720x720: "the picker didn't open" on this page): tapped again until the picker shows.
                Step.Do { tapUntilPicker("^Select directory$", "org.es_de.frontend") }, // a click by accessibility opened TWO pickers (RG557)
                RomFolders.frontEndRoot(pad.cardRoot)?.takeIf { RomFolders.isInternal(it.path) || RomFolders.relPath(it).size > 1 }?.let { Step.PickFolder(RomFolders.relPath(it), RomFolders.rootOf(it)) }
                    ?: Step.PickFolder(listOf(romsDir)),
                Step.Do { allowedThen("^Create system directories|^Setup complete", "org.es_de.frontend") }
            )),
            Step.IfShown("^Create system directories", listOf(
                Step.Do { tapLabel(if (esdeFolders || !hasSystems && makeFolders) "^Create them$" else "^Skip$", "org.es_de.frontend") },
                Step.WaitFor("^Setup complete", 300_000)
            )),
            Step.IfShown("^Setup complete", listOf(
                Step.Do { tapLabel("^I understand$", "org.es_de.frontend") },
                Step.WaitGone("^Setup complete", 15_000),
                Step.Pause(4_000) // let ES-DE start and save its settings before it is closed
            ))
        )
    }

    /**
     * PPSSPP first run (native UI, nothing readable): "Choose where to keep PSP data" has "Create or
     * Choose a PSP folder" selected; D-pad right twice reaches OK, centre opens the system picker
     * (checked: the picker must appear) -> card PSP/ (data stays if PPSSPP is uninstalled) ->
     * "Selected PSP Data Folder": down + Enter = OK. Proof: PSP/SYSTEM appears on the card.
     */
    // X55, 3 Dec: with a PSP folder already on internal storage (its default), a new PPSSPP opens straight on its game list:
    // no storage page to answer, and these blind keys would land on the menu. Then it is already set up.
    val PPSSPP_SETUP = Script("PPSSPP setup", "org.ppsspp.ppsspp", grantLabel = "PPSSPP", cardFolders = listOf("PSP"), blind = true,
        skip = { if (GammaOs.isGammaOs && java.io.File("/storage/emulated/0/PSP/SYSTEM").isDirectory) "already set up (it uses the PSP folder on internal storage)" else null }) { pad ->
        // 76y21 (PPSSPP 2.0, Thor, 11 Dec, maps/org.ppsspp.ppsspp/crawl-2.0-thor): after the pick, 2.0 shows its "Memory Stick
        // folder" page: the first key lights its Back arrow (down + Enter went back to the Welcome page), the second right OK.
        // 1.x keeps its own page and keys (down + Enter = OK).
        val v2 = ppssppTwo(installedVersion("org.ppsspp.ppsspp"))
        // 23 Dec (OCR, owner): the screen is read and its own "OK" tapped, so a new version that moves a button still works and a
        // changed page stops cleanly instead of keys landing somewhere else. One route for 1.x and 2.x (maps 1.20.4-portal,
        // 2.0-thor). No Google Play services: the key route below, as before.
        // Fable 23 Dec (1): one real read decides (Play services alone isn't enough); it fails, the key route below runs.
        if (ScreenText.ready()) return@Script listOf(
            // 30 Dec (Retroid Pocket Flip, 1334x750): its ends are read cut off ("keep PSP d", "a PSF"), so only the sure part is asked for.
            Step.SeeText("Choose where to keep PS|Create or Choose a PS", 25_000),
            Step.TapText(PPSSPP_OK),
            Step.PickFolder(AppHome.rel(pad.cardRoot, "PSP")),
            Step.Pause(2_500),
            // 1.x: "Selected PSP Data Folder" with OK / Back; 2.x: its "Memory Stick folder" page with OK.
            Step.SeeText("Selected PSP Data Folder|Memory Stick folder", 15_000),
            Step.TapText(PPSSPP_OK),
            Step.WaitCardPath(AppHome.rel(pad.cardRoot, "PSP").joinToString("/") + "/SYSTEM", 20_000),
            Step.Pause(2_000)
        )
        listOf(
            Step.Pause(6_000),
            Step.GamepadKey(22), Step.Pause(700),
            Step.GamepadKey(22), Step.Pause(700),
            // 76y20 (PPSSPP 2.0, Thor, 11 Dec): the second right lands on "What's this?" (1.20.4: on OK). Up twice reaches OK in
            // both versions (up on OK stays on OK), so the folder picker opens either way.
            Step.GamepadKey(19), Step.Pause(700),
            Step.GamepadKey(19), Step.Pause(700),
            Step.GamepadKey(23),
            Step.PickFolder(AppHome.rel(pad.cardRoot, "PSP")),
            Step.Pause(2_500)
        ) + (if (v2) listOf(
            Step.GamepadKey(22), Step.Pause(700),
            Step.GamepadKey(22), Step.Pause(700),
            Step.GamepadKey(23)
        ) else listOf(
            Step.GamepadKey(20), Step.Pause(700),
            Step.GamepadKey(66)
        )) + listOf(
            Step.WaitCardPath(AppHome.rel(pad.cardRoot, "PSP").joinToString("/") + "/SYSTEM", 20_000),
            Step.Pause(2_000)
        )
    }

    /** 23 Dec (OCR, Odin 3 Portal, PPSSPP 2.0.2): its OK button; the tick before it is read as "V" stuck to the word ("VOK"). */
    internal const val PPSSPP_OK = "(^|\\W)OK$|^\\W*[V✓√]OK$"
    /** PPSSPP 2.0 or newer ("v2.0", "v2.1.3"); 1.x and unreadable versions keep the 1.x keys. */
    internal fun ppssppTwo(version: String): Boolean =
        Regex("""^v?(\d+)""").find(version.trim())?.groupValues?.get(1)?.toIntOrNull()?.let { it >= 2 } ?: false

    /**
     * Dolphin first run: "Enable usage statistics reporting?" -> No (privacy); empty library ->
     * Add Games -> card Roms/<GameCube folder>. (Controls are written by Set Up as files.)
     */
    val DOLPHIN_SETUP = dolphinSetup(DOLPHIN_PKG, "Dolphin", "Dolphin Emulator")
    /** 29 Dec: Dolphin with another package and name in its top bar; the same ids and pages. */
    val DOLPHIN_CS_SETUP = dolphinSetup(PackExtras.DOLPHIN_CS, "DolphinCS", "DolphinCS")
    private fun dolphinSetup(pkg: String, app: String, title: String) = Script("$app setup", pkg, grantLabel = app) { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        val gc = RomFolders.find(pad.cardRoot, "gc")
        val wii = RomFolders.find(pad.cardRoot, "wii")
        if (wii == null) noteNoFolder(pad, "gc", "GameCube", app)
        // Folders Dolphin already lists aren't added twice; a library kept somewhere else is left as it is.
        val ini = String(ShizukuShell.run("cat /sdcard/Android/data/$pkg/files/Config/Dolphin.ini").out)
        val listed = ini.lines().filter { it.startsWith("ISOPath") && it.contains("/") }
        // 29 Dec (RP Duo): every folder it listed was on a card that isn't inserted; Dolphin drops those when it opens, so this card's are added.
        val mayAdd = listed.isEmpty() || listed.any { it.contains(java.io.File(pad.cardRoot).name) || it.contains("primary") } || OldCard.allGone(listed.map { it.substringAfter('=').trim() })
        // 75u: whole folders, not last names (75t: internal ROMs/Gc hid the card's Roms/Gc).
        val missingListed = if (!mayAdd) emptyList() else Build75uRules.dolphinMissing(listed, listOfNotNull(gc, wii).map { it.absolutePath }).map { java.io.File(it) }
        // 23 Dec (Odin 3 Portal, MEASURED): Android's backup restores an old Dolphin.ini on a fresh install. It lists the card's
        // folders, but the permission to open them is gone, and Dolphin drops them when it starts. So a listed folder counts only
        // when Dolphin really holds it; one it doesn't hold is added again (unknown = as before).
        val grantBased = mayAdd && listed.isNotEmpty() && listed.all { it.substringAfter('=').trim().startsWith("content://") } // Fable review: plain paths (older Android) are left alone
        val notHeld = if (!grantBased) emptyList() else listOfNotNull(gc?.takeIf { PostChecks.holdsGamesFolder(pkg, pad.cardRoot, "gc") == false },
            wii?.takeIf { PostChecks.holdsGamesFolder(pkg, pad.cardRoot, "wii") == false })
        val missing = (missingListed + notHeld).distinctBy { it.absolutePath }
        (if (notHeld.isEmpty()) emptyList() else listOf(Step.Do { onNote?.invoke("$app: its games folders came back from an old install without permission to open them; added again", false); null })) + listOf(
            Step.WaitFor("usage statistics|^Add Games$|^$title$", 20_000, optional = true),
            Step.IfShown("usage statistics", listOf(Step.PressId("android:id/button2"), Step.Pause(1_000))),
            Step.WaitFor("^Add Games$|text_game_title|^$title$", 10_000, optional = true)
        ) + (if (roms == null) emptyList() else missing.flatMap { d -> listOf(
            // 72p (Flip 2 72o run 1: an empty gc folder, then its "No compatible files were found... OK" box covered the Add
            // Games button): that box is answered with OK first, and the empty folder said as info (it runs again with games).
            Step.IfShown(NO_COMPATIBLE, listOf(Step.Press("^OK$", scroll = false), Step.Pause(1_500))),
            // Classic test 59 (2609b): not found while "No compatible files were found…" showed. Tried again with fresh reads,
            // then by its label ("Add Games", as mapped on the Konkr) or an add-folder label.
            Step.Do {
                if (retry(5, 900) { TapHelper.pressId(":id/button_add_directory", pkg) ||
                        TapHelper.press("Add Games|Add Folder( to Library)?|Add Directory", exact = true, pkg = pkg, scroll = false) }) null
                else "couldn't find its Add Games button"
            },
            pickIn(d),
            Step.WaitFor("^$title$|$NO_COMPATIBLE", 30_000),
            Step.Pause(2_000),
            Step.IfShown(NO_COMPATIBLE, listOf(Step.Press("^OK$", scroll = false), Step.Pause(1_500),
                Step.Do { note("$app: " + GamesFolder.emptyLine(GamesFolder.label(d.name), d.absolutePath) + ", then run Set Up again", problem = false); null })),
            Step.Pause(2_000)
        ) }) + listOf(Step.Pause(2_000))
    }

    /** Dolphin's box over an empty games folder ("No compatible files were found in the selected location ... OK"). */
    private const val NO_COMPATIBLE = "No compatible files were found"

    private const val DOLPHIN_PKG = "org.dolphinemu.dolphinemu"

    /** What [dolphinGcControls] did last time: the rows it changed, or empty with [dolphinGcSame] when all matched. */
    @Volatile var dolphinGcSet: List<String> = emptyList()
    @Volatile var dolphinGcSame = false
    const val DOLPHIN_ALREADY = "Dolphin controls: already mapped by the handheld"

    /**
     * Item 8 (owner, 27 Nov): a handheld's own Dolphin whose settings files are private (RG557, Anbernic 2609b). Its
     * GameCube Controller 1 page is read and compared with RGF's template ([templateIni], the same asset the file route
     * writes); only rows that differ are changed, each through its row's "Advanced Settings" button (the binding typed as
     * an expression, then OK), and read back. Route from the RG557 dumps (maps/dumps/dolphin-rg557): main > Settings
     * (menu_settings) > GameCube Input > the "More Settings" gear on Controller 1 > the mapping page. All rows already right
     * = [DOLPHIN_ALREADY]. [padName]: the built-in pad; a page bound to another device is left as it is.
     * The Advanced Settings dialog itself wasn't dumped (none of the RG557's rows differ): its text box is found by the id
     * Dolphin's source uses (edit_expression), else the dialog's only text box.
     */
    fun dolphinGcControls(templateIni: String, padName: String) = Script("Dolphin controls", DOLPHIN_PKG, grantLabel = "Dolphin") { _ ->
        val want = DolphinMapping.template(templateIni)
        listOf(
            Step.Do { dolphinGcSet = emptyList(); dolphinGcSame = false; null },
            Step.WaitFor("usage statistics|^Add Games$|^Dolphin Emulator$", 20_000, optional = true),
            Step.IfShown("usage statistics", listOf(Step.PressId("android:id/button2"), Step.Pause(1_000))),
            Step.Do { if (want.isEmpty()) "its controls template is empty" else dolphinGcAlign(want, padName) }
        )
    }

    private class GcRow(val key: String, val desc: String, val name: TapHelper.Item)

    /** One screen of the mapping page as rows; [carry] = the header the top of the screen is under. */
    private fun gcRows(items: List<TapHelper.Item>, carry: String): List<GcRow> =
        DolphinMapping.rows(items.map { Triple(it.viewId, it.text, it.bounds.top) }, carry).map { GcRow(it.first, it.second, items[it.third]) }

    /**
     * Goes down the mapping page from its top, a finger swipe at a time, calling [visit] with each screen's rows until it
     * returns true (true) or the page ends (false). The header a screen starts under is the last header seen that has
     * scrolled off (each swipe moves well under a screen, so none is jumped).
     */
    private fun gcWalk(visit: (List<GcRow>) -> Boolean): Boolean {
        TapHelper.scrollAllToStart(DOLPHIN_PKG, 20)
        var sig = TapHelper.settle(DOLPHIN_PKG, 900)
        val headers = mutableListOf<String>()
        for (i in 0 until 30) {
            if (RunControl.stopRequested || !TapHelper.isOn) return false
            TapHelper.freshen()
            val items = TapHelper.screen(DOLPHIN_PKG)
            val onScreen = items.filter { it.viewId.endsWith("text_header_name") }.sortedBy { it.bounds.top }.map { it.text.trim() }
            val carry = headers.lastOrNull { it !in onScreen } ?: ""
            onScreen.forEach { if (it !in headers) headers += it }
            if (visit(gcRows(items, carry))) return true
            // The compared groups end with D-Pad; Triforce, Microphone, Rumble and Options come after it.
            if (headers.any { it == "Microphone" || it == "Rumble" || it == "Options" }) return false
            TapHelper.swipeUp(DOLPHIN_PKG)
            val now = TapHelper.settle(DOLPHIN_PKG, 1_200)
            if (now == sig) return false
            sig = now
        }
        return false
    }

    private fun gcRead(): Map<String, String> {
        val shown = LinkedHashMap<String, String>()
        gcWalk { rows -> rows.forEach { r -> if (r.desc.isNotEmpty() || r.key !in shown) shown[r.key] = r.desc }; false }
        return shown
    }

    /** Sets one row ([key]) to [expr] through its Advanced Settings box; null = done, else why not. */
    private fun gcSetRow(key: String, expr: String): String? {
        var row: GcRow? = null
        var btn: TapHelper.Item? = null
        val bottom = MainScreen.size().height
        gcWalk { rows ->
            // 76f (RG405V, 160 dpi: a row name is 22 px tall, so the old 30 px floor rejected every row): the floor is low enough for 160 dpi, still above a clipped row.
            val r = rows.firstOrNull { it.key == key && it.name.bounds.height() >= Build75xRules.MIN_ROW_NAME_PX && it.name.bounds.bottom < bottom - 20 } ?: return@gcWalk false
            val b = TapHelper.screen(DOLPHIN_PKG).filter { it.viewId.endsWith("button_advanced_settings") }
                .filter { it.bounds.top <= r.name.bounds.bottom + 40 && it.bounds.bottom >= r.name.bounds.top - 40 }
                .minByOrNull { kotlin.math.abs(it.bounds.centerY() - r.name.bounds.centerY()) } ?: return@gcWalk false
            row = r; btn = b; true
        }
        val b = btn ?: return "its row wasn't found"
        TapHelper.tapAt(b.bounds.exactCenterX(), b.bounds.exactCenterY())
        if (!waitFor("^OK$|^Cancel$", 6_000, DOLPHIN_PKG)) return "its Advanced Settings box didn't open"
        Thread.sleep(600)
        val typed = TapHelper.setTextById("edit_expression", expr, DOLPHIN_PKG) || TapHelper.setTextById("", expr, DOLPHIN_PKG)
        Thread.sleep(500)
        TapHelper.closeKeyboard()
        if (!typed) {
            if (!TapHelper.pressId("android:id/button2", DOLPHIN_PKG)) TapHelper.press("Cancel", exact = true, pkg = DOLPHIN_PKG, scroll = false)
            Thread.sleep(800)
            return "its Advanced Settings box has no text box RGF could fill"
        }
        if (!TapHelper.pressId("android:id/button1", DOLPHIN_PKG)) TapHelper.press("OK", exact = true, pkg = DOLPHIN_PKG, scroll = false)
        Thread.sleep(1_200)
        TapHelper.freshen()
        if (TapHelper.sees("^Cancel$", DOLPHIN_PKG)) {
            if (!TapHelper.pressId("android:id/button2", DOLPHIN_PKG)) TapHelper.press("Cancel", exact = true, pkg = DOLPHIN_PKG, scroll = false)
            Thread.sleep(800)
            return "its Advanced Settings box didn't take OK"
        }
        Log.i(TAG, "Dolphin controls: ${row?.key} set to $expr (was \"${row?.desc}\")")
        return null
    }

    private fun dolphinGcAlign(want: Map<String, String>, padName: String): String? {
        // Main > Settings (the gear, menu_settings; "Settings" is its description).
        if (!retry(5, 900) { TapHelper.pressId(":id/menu_settings", DOLPHIN_PKG) || TapHelper.press("^Settings$", exact = true, pkg = DOLPHIN_PKG, scroll = false) })
            return "couldn't find its Settings button"
        if (!waitFor("^GameCube Input$", 10_000, DOLPHIN_PKG)) return "its Settings page didn't open (no GameCube Input)"
        pressOnTo(DOLPHIN_PKG, "GameCube Input", "^GameCube Controller 1$", "Settings page")?.let { return it }
        // Controller 1 must be a Standard Controller; its gear (More Settings) opens the mapping page.
        TapHelper.freshen()
        val seen = TapHelper.screen(DOLPHIN_PKG)
        val c1 = seen.firstOrNull { it.text.trim().equals("GameCube Controller 1", true) && it.viewId.endsWith("text_setting_name") }
            ?: return "its GameCube Controller 1 row wasn't found"
        val type = seen.filter { it.viewId.endsWith("text_setting_description") && it.bounds.top >= c1.bounds.bottom - 5 }.minByOrNull { it.bounds.top }?.text?.trim().orEmpty()
        if (!type.equals("Standard Controller", true))
            return "its GameCube Controller 1 is \"$type\", not Standard Controller: set it by hand (Settings > GameCube Input)"
        val gear = seen.filter { (it.viewId.endsWith("button_more_settings") || it.text == "More Settings") &&
                it.bounds.top <= c1.bounds.bottom + 40 && it.bounds.bottom >= c1.bounds.top - 40 }.minByOrNull { kotlin.math.abs(it.bounds.centerY() - c1.bounds.centerY()) }
            ?: return "its Controller 1 More Settings button wasn't found"
        val page = "^Create Mappings for Other Devices$"
        for (i in 1..3) {
            if (i == 1) { if (!TapHelper.pressId(":id/button_more_settings", DOLPHIN_PKG)) TapHelper.tapAt(gear.bounds.exactCenterX(), gear.bounds.exactCenterY()) }
            else TapHelper.tapAt(gear.bounds.exactCenterX(), gear.bounds.exactCenterY())
            if (waitFor(page, 6_000, DOLPHIN_PKG)) break
            if (i == 3) return "its GameCube Controller 1 mapping page didn't open"
        }
        Thread.sleep(800)
        var shown = gcRead()
        var device = shown["/Device"].orEmpty()
        // 75w (RG405V: Dolphin updated from the stock 5.0 to 2609b): its old controller settings are refused ("Press Default to start over") and the
        // device is the touchscreen. Default (this controller only), then the handheld's own pad from the Device list, then the usual rows.
        // 76b: only Dolphin's own default (the touchscreen, or nothing) is replaced; a real pad the user chose is left untouched.
        if (padName.isNotEmpty() && !device.endsWith(padName) && Build75xRules.replaceableDolphinDevice(device)) {
            // gcRead scrolled the page down: back to the top so the Device and Default rows are on screen.
            TapHelper.scrollAllToStart(DOLPHIN_PKG, 30); Thread.sleep(600); TapHelper.freshen()
            for (i in 1..6) { if (TapHelper.sees("^Device$", DOLPHIN_PKG)) break; TapHelper.swipeDown(DOLPHIN_PKG); Thread.sleep(600); TapHelper.freshen() }
            // A finger tap on the setting's own name row (Dolphin's rows are plain text in a list item); what is on screen is logged when it is not found.
            fun tapSetting(name: String): Boolean {
                TapHelper.freshen()
                val hit = TapHelper.screen(DOLPHIN_PKG).firstOrNull { it.viewId.endsWith("text_setting_name") && it.text.trim() == name }
                if (hit == null) { Log.i(TAG, "Dolphin controls: no \"$name\" row; on screen: " + TapHelper.screen(DOLPHIN_PKG).joinToString(" | ") { it.text.trim() }.take(300)); return false }
                return TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
            }
            if (TapHelper.sees("from an old version of Dolphin", DOLPHIN_PKG)) {
                tapSetting("Default")
                // Dolphin asks "Are you sure? Your current controller settings will be deleted." (this controller only, which it refuses anyway): OK.
                if (waitFor("Are you sure", 5_000, DOLPHIN_PKG)) { TapHelper.press("^OK$", exact = true, pkg = DOLPHIN_PKG, scroll = false); Thread.sleep(1_500) }
                TapHelper.freshen()
            }
            val opened = tapSetting("Device")
            val listed = opened && waitFor("/" + Regex.escape(padName) + "$", 6_000, DOLPHIN_PKG)
            Log.i(TAG, "Dolphin controls: device box opened=$opened pad listed=$listed")
            if (listed) {
                if (!TapHelper.press("/" + Regex.escape(padName) + "$", exact = false, pkg = DOLPHIN_PKG, scroll = false)) TapHelper.press("^Cancel$", exact = true, pkg = DOLPHIN_PKG, scroll = false)
                Thread.sleep(1_500)
            } else if (opened) TapHelper.press("^Cancel$", exact = true, pkg = DOLPHIN_PKG, scroll = false)
            shown = gcRead(); device = shown["/Device"].orEmpty()
            Log.i(TAG, "Dolphin controls: device now \"$device\"")
            if (device.endsWith(padName)) note("Dolphin: Controller 1 was on its touchscreen default and is now on $padName (read back)", problem = false)
        }
        if (padName.isNotEmpty() && device.isNotEmpty() && !device.endsWith(padName))
            return "its Controller 1 uses \"$device\", not $padName, so it was left as it is (set it by hand)"
        val diff = DolphinMapping.differences(shown, want)
        if (diff.isEmpty()) {
            dolphinGcSame = true
            note(DOLPHIN_ALREADY, problem = false)
            gcBack()
            return null
        }
        Log.i(TAG, "Dolphin controls: differ from RGF's mapping: " + diff.joinToString { "$it (\"${shown[it].orEmpty()}\")" })
        val why = mutableListOf<String>()
        for (k in diff) {
            if (RunControl.stopRequested) return STOPPED
            gcSetRow(k, want.getValue(k))?.let { why += "$k: $it" }
        }
        // Read back: only what the page now shows counts.
        val after = gcRead()
        val left = DolphinMapping.differences(after, want)
        dolphinGcSet = diff.filter { it !in left }
        gcBack()
        if (left.isNotEmpty())
            return "couldn't set " + left.joinToString() + (if (why.isEmpty()) "" else " (" + why.joinToString("; ") + ")") + ": set them by hand in Settings > GameCube Input > Controller 1"
        note("Dolphin controls: " + dolphinGcSet.size + " row(s) set to RGF's mapping (" + dolphinGcSet.joinToString() + "), the rest already matched", problem = false)
        return null
    }

    /** Back to Dolphin's game list, so it saves the controller page on the way out. */
    private fun gcBack() {
        for (i in 1..4) {
            TapHelper.freshen()
            if (TapHelper.sees("^Dolphin Emulator$", DOLPHIN_PKG)) return
            MainScreen.input("keyevent 4"); Thread.sleep(1_200)
        }
    }

    /**
     * Eden first run (mapped 23 Nov): [Welcome] -> Grant Permissions -> Next -> Setup Emulator Data
     * (Keys and Firmware already installed by Set Up) -> Games = card Roms/<switch> -> OK -> Next ->
     * Done -> Get started. Then controls: Settings -> Controls -> Player 1 -> Auto-map a controller
     * -> the built-in pad (its bindings save when the settings screens are left with Back).
     */
    val EDEN_SETUP = edenFamily(EDEN_PKG, "Eden")

    /** 76y56 (RG DDS 17 Dec: same pages, ids and config.ini as Eden; maps/dev.igawa6.edenduo/deep-rgdds, maps/dev.lemon.lemon_emulator). */
    val EDEN_DUO_SETUP = edenFamily(DualScreenApps.EDEN_DUO, "Eden Duo")
    val LEMON_SETUP = edenFamily(LEMON_PKG, "Lemon")
    val EDEN_NIGHTLY_SETUP = edenFamily(PackExtras.EDEN_NIGHTLY, "Eden Nightly")

    /** 29 Dec (SeedlessDS 1.0.4, AYN Thor): no first-run pages; its empty library has an "Add folder" button (Android's folder picker). */
    val SEEDLESS_SETUP = Script("SeedlessDS setup", PackExtras.SEEDLESS, grantLabel = "SeedlessDS", skip = { noFolder(it, "nds", "DS") }) { pad ->
        listOf(
            Step.WaitFor("^Your library is empty$|^Multiplayer$", 30_000),
            Step.Pause(2_000), // a library with games may read as empty for a moment
            Step.IfNotShown("^Your library is empty$", listOf(Step.IfNoGrant("nds", listOf(
                Step.Do { note("SeedlessDS: it already has a games folder, but not this card's: add it with the folder button at the top"); null })))),
            Step.IfShown("^Your library is empty$", listOf(
                Step.Press("^Add folder$", scroll = false),
                Step.PickRomFolder("nds"),
                Step.Do { if (retry(20, 1_000) { PostChecks.holdsGamesFolder(PackExtras.SEEDLESS, pad.cardRoot, "nds") != false }) null else "it didn't keep the games folder" },
                Step.WaitFor("^Multiplayer$", 20_000),
                Step.Pause(3_000)
            ))
        )
    }

    private fun edenFamily(pkg: String, app: String) = Script("$app setup", pkg, grantLabel = app) { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        val sw = RomFolders.find(pad.cardRoot, "switch")
        noteNoFolder(pad, "switch", "Switch", app)
        // Build 72 (BUILD72_SPEC 4, 7): maps/dev.eden.eden_emulator/EDEN_CRAWL_1f6734c_rp6.md: the first page is "Grant Permissions"
        // (no "Welcome" page in 1f6734c), then "Setup Emulator Data", "Done".
        val pages = "Grant Permissions|Setup Emulator Data|^Done$|Search games|No files were found"
        // The library's own way to add a folder: Eden and Eden Duo :id/add_directory ("Folder"), Lemon "Add Games".
        val addFolder = Step.Do { if (TapHelper.pressId(":id/add_directory", pkg) || TapHelper.press("(?i)^(Folder|Add folder|Add game folder|Add Games?)$", exact = false, pkg = pkg, scroll = false)) null else "couldn't find its button for adding a games folder on the main screen" }
        listOf(
            Step.WaitFor("$pages|^Get started$|^Start fresh$|$EDEN_NO_KEYS", 20_000, optional = true),
            // No keys in the app: its box covers the library on every start, until keys are in. To do asks for them.
            Step.IfShown("^Your keys are older than your firmware", listOf(Step.Do { note("$app: the keys on the card are older than its firmware, so games may hang or close. Put prod.keys from your own console on the card that match the firmware, then run Set Up again"); null })),
            Step.IfShown(EDEN_NO_KEYS, listOf(Step.Press("^Close$", scroll = false), Step.WaitGone(EDEN_NO_KEYS, 8_000))),
            // Lemon opens on a welcome page; Eden Duo asks "Import from Existing Emu | Start fresh" after its permissions.
            Step.IfShown("^Welcome to ", listOf(Step.Press("^Get started$", scroll = false), Step.WaitFor(pages, 15_000))),
            Step.IfShown("Grant Permissions", listOf(Step.PressId(":id/button_next"), Step.WaitFor("Setup Emulator Data|^Start fresh$", 15_000),
                Step.WaitGone("Grant Permissions", 10_000), Step.Pause(1_500))),
            Step.IfShown("^Start fresh$", listOf(Step.Press("^Start fresh$", scroll = false), Step.WaitFor("Setup Emulator Data", 15_000), Step.Pause(1_500))),
            Step.IfShown("Setup Emulator Data", (if (roms == null || sw == null) emptyList() else listOf(
                Step.Press("Games", scroll = false),
                pickIn(sw),
                Step.WaitFor("Add game folder", 20_000),
                // Build 72 (BUILD72_SPEC 7.2; crawl-1f6734c-rp6/17-p04-after.xml): "Deep scan" is the CheckBox
                // :id/deep_scan_switch on the right (its label does nothing). This box is shown only the first time.
                Step.Pause(800),
                Step.IfNotChecked(":id/deep_scan_switch", listOf(Step.PressId(":id/deep_scan_switch"), Step.Pause(800))),
                Step.Do { edenBoxTicked(pkg, app) },
                Step.PressId("android:id/button1"),
                Step.Pause(2_000)
            )) + listOf(
                Step.PressId(":id/button_next"),
                // 76x7e (Odin 3 Portal 7 Dec, a card with no keys): Eden's own "Warning | Skip adding keys? ... Skip adding firmware?
                // | Cancel | Skip" box comes first. Skip: the games folder is still set, and To do already asks for the user's keys.
                Step.WaitFor("^Done$|Games won.t be displayed|Skip adding (keys|firmware)", 15_000),
                Step.IfShown("Skip adding (keys|firmware)", listOf(Step.Press("^Skip$", scroll = false), Step.Pause(1_500),
                    Step.WaitFor("^Done$|Games won.t be displayed", 15_000, optional = true))),
                Step.IfShown("Games won.t be displayed", listOf(Step.Press("Skip", scroll = false))),
                Step.WaitFor("^Done$", 15_000),
                Step.WaitGone("Setup Emulator Data", 10_000), Step.Pause(1_500)
            )),
            Step.IfShown("^Done$", listOf(Step.Press("Get started", scroll = false), Step.WaitFor("Search games|No files were found", 20_000))),
            // 76l (Duo 76k: Eden listed a folder on a card that is gone, so its setup page never came back and its library said "No files were found"):
            // an empty library with games in the card's Switch folder gets the card's folder added from the main screen (Folder button, :id/add_directory),
            // the same Add game folder box as the first run (Deep scan), and the library is read back.
            Step.IfShown("No files were found", (if (roms == null || sw == null || noSwitchGames(sw)) emptyList() else listOf(
                // 29 Dec (Odin 3 Portal, Eden Nightly): the folder was already in and only its games couldn't be listed (Switch 2 files and
                // a DLC, or keys that are too old). Adding it again shows no "Add game folder" box, which read as a failure.
                Step.IfNoGrant("switch", listOf(
                addFolder,
                pickIn(sw),
                Step.WaitFor("Add game folder", 20_000),
                Step.Pause(800),
                Step.IfNotChecked(":id/deep_scan_switch", listOf(Step.PressId(":id/deep_scan_switch"), Step.Pause(800))),
                Step.Do { edenBoxTicked(pkg, app) },
                Step.PressId("android:id/button1"),
                Step.Pause(2_000),
                Step.WaitGone("No files were found", 40_000, why = "its library still says No files were found after the card's Switch folder was added")
                ))
            ))),
            // 76y12 (owner, 7 Dec, Odin 3 Portal: Switch answered "SD card", but Eden kept the internal Roms/Switch from an earlier
            // run: "it uses primary:Roms/Switch"): Eden holding no access to the chosen Switch folder gets it added from its main
            // screen (Folder button > Android's picker > Add game folder with Deep scan > OK). Its other folders are kept.
            Step.IfNoGrant("switch", if (roms == null || sw == null) emptyList() else listOf(
                Step.WaitFor("Search games|No files were found", 15_000),
                addFolder,
                pickIn(sw),
                Step.WaitFor("Add game folder", 20_000),
                Step.Pause(800),
                Step.IfNotChecked(":id/deep_scan_switch", listOf(Step.PressId(":id/deep_scan_switch"), Step.Pause(800))),
                Step.PressId("android:id/button1"),
                Step.Pause(2_000),
                Step.Do { note("$app: added the games folder ${sw.path} (the one chosen for Switch); its other folders were kept", problem = false); null }
            ))
        ) + (if (pad.name.isBlank()) listOf(
            // 76x4 (owner, Moto G57 7 Dec): no controller at all (a phone): nothing to auto-map, Eden keeps its touch buttons.
            Step.Do { note("$app: no controller connected, so its controls were left to its touch buttons", problem = false); null }
        ) else listOf(
            // Controls: auto-map the built-in pad to Player 1. Konkr test 61: Eden crashed after its games folder was added
            // ("Application Error" dialog, nothing readable, Controls never came): the dialog is closed and Eden opened again.
            Step.Do { edenSettings(pkg, app) },
            Step.Press("Controls"),
            Step.WaitFor("^Player 1$", 10_000),
            Step.Press("Player 1", scroll = false),
            Step.WaitFor("Auto-map a controller", 10_000),
            Step.Press("Auto-map a controller", scroll = false),
            Step.Do { pressDevice(pad.name, "^Auto-map a controller$|^Cancel$|^OK$|^Player [0-9]|^Controls$") },
            Step.Pause(2_000),
            Step.GamepadKey(4), Step.Pause(1_200),
            Step.GamepadKey(4), Step.Pause(1_200),
            Step.GamepadKey(4), Step.Pause(2_000)
        )) + (if (sw == null) emptyList() else listOf(
            // Build 72 (BUILD72_SPEC 7.3, 7.4): deep scan by config.ini with Eden closed (the pencil route is gone); a miss is
            // named and its by-hand line shows, but the controls already done stand.
            Step.Do { edenConfig(deepScan = true, driver = null, pkg = pkg, app = app); null }
        ))
    }

    /** The "Add game folder" box's Deep scan CheckBox reads ticked; else one tap on its own bounds (never the label). */
    private fun edenBoxTicked(pkg: String, app: String): String? {
        fun box() = TapHelper.freshen().let { TapHelper.screen(pkg).firstOrNull { it.viewId.endsWith(":id/deep_scan_switch") } }
        val b = box() ?: return null.also { note("$app: its Add game folder box showed no Deep scan box", problem = false) }
        if (b.checked == true) { note("$app: Deep scan ticked in its Add game folder box (read back)", problem = false); return null }
        TapHelper.tapAt(b.bounds.exactCenterX(), b.bounds.exactCenterY()); Thread.sleep(800)
        if (box()?.checked == true) note("$app: Deep scan ticked in its Add game folder box (read back)", problem = false)
        else note("$app: Deep scan didn't read back as ticked in its box; it is set in config.ini next")
        return null
    }

    /**
     * Build 72 (BUILD72_SPEC 7.3, 7.6; owner: never dev.eden.nx2* or dev.eden.rgf): Eden closed, then
     * Android/data/dev.eden.eden_emulator/files/config/config.ini changed line by line ([FileEdits]): deep_scan=true for every
     * games folder, and/or the Turnip [driver] zip copied to files/gpu_drivers with driver_path set. A copy of the file is kept
     * once (config.ini.rgf-backup). Read back; then Eden is opened once and its main screen read. Returns the problem, or null.
     */
    internal fun edenConfig(deepScan: Boolean, driver: String?, pkg: String = EDEN_PKG, app: String = "Eden"): String? {
        val access = StorageAccess()
        val base = access.resolve("Android/data/$pkg/files")
        val ini = java.io.File(base, "config/config.ini")
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(1_500)
        val before = try { String(access.readBytes(ini)) } catch (e: Exception) {
            note("$app: couldn't read config.ini (${e.message}), so deep scan and its driver weren't set by file"); return "config.ini unreadable" }
        var text = before
        if (deepScan) {
            val (t, n) = FileEdits.edenDeepScan(text)
            if (n == 0) note("$app: config.ini lists no games folder yet, so deep scan couldn't be set", problem = false)
            text = t
        }
        if (driver != null) {
            val zip = java.io.File(access.resolve("Download"), driver)
            val dest = java.io.File(base, "gpu_drivers/$driver")
            try { access.copyFrom(zip, dest) } catch (e: Exception) { note("$app: couldn't copy $driver to its gpu_drivers folder (${e.message})"); return "driver copy failed" }
            text = FileEdits.edenDriver(text, dest.absolutePath)
        }
        if (text != before) {
            val bak = java.io.File(ini.parentFile, "config.ini.rgf-backup")
            try { if (!access.exists(bak)) access.writeBytes(bak, before.toByteArray()) } catch (_: Exception) {}
            try { access.writeBytes(ini, text.toByteArray()) } catch (e: Exception) { note("$app: couldn't write config.ini (${e.message})"); return "config.ini not written" }
        }
        val back = try { String(access.readBytes(ini)) } catch (_: Exception) { "" }
        var problem: String? = null
        if (deepScan) {
            if (FileEdits.edenDeepScanOn(back)) { note("$app: deep_scan=true in config.ini (read back)", problem = false); unproven -= "$pkg:deepscan" }
            else { note("$app: deep_scan=true didn't read back in config.ini"); problem = "deep scan not read back"; unproven += "$pkg:deepscan" }
        }
        if (driver != null) {
            if (back.lines().any { it == "driver_path=" + java.io.File(base, "gpu_drivers/$driver").absolutePath } && access.exists(java.io.File(base, "gpu_drivers/$driver")))
                note("$app: GPU driver $driver set in config.ini (read back)", problem = false)
            else { note("$app: driver_path didn't read back in config.ini"); problem = "driver not read back" }
        }
        // Opened once: its main screen must not say it found nothing (only meaningful with games in the folder).
        val launcher = launcherOf(pkg)
        if (launcher != null) MainScreen.start("--activity-clear-task -n $launcher") else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        TapHelper.waitForApp(pkg, 20_000)
        if (TapHelper.waitFor("Search games|No files were found", 20_000, pkg)) {
            Thread.sleep(3_000)
            val none = noSwitchGames(RomFolders.find(lastPad?.cardRoot.orEmpty(), "switch") ?: java.io.File("/none"))
            // Build 72c C17 (Rotate: a false ERROR with no Switch games on the card): only a problem when the games folder holds games.
            if (TapHelper.sees("No files were found", pkg)) {
                val dir = RomFolders.find(lastPad?.cardRoot.orEmpty(), "switch")
                // test 74o (E2; Flip 2: an update-only .nsp was "1 Switch game file" and a red line): only base games count.
                val files = Build72cRules.switchFiles(dir)
                val n = files.count { it.second == Build72cRules.SwitchKind.GAME }
                val where = dir?.absolutePath ?: "its games folder" // a /storage/<id>/ path keeps its storage id in the logs (C14)
                if (n == 0 && files.isNotEmpty()) note(Build72cRules.edenAddOnsOnly(where, files.map { it.first.name to it.second }).replaceFirst("Eden", app), problem = false)
                else if (n == 0) note("$app: no Switch games in $where yet", problem = false)
                else note("$app: its main screen still says \"No files were found\" although $where holds $n Switch game file(s)")
            }
            // 76y57 (Eden Duo lists games it has companion screens for, also with none on the card).
            else if (deepScan) note(if (none) "$app: no Switch games in its games folder yet" else "$app: its main screen lists games", problem = false)
        }
        return problem
    }

    private const val EDEN_PKG = "dev.eden.eden_emulator"
    const val LEMON_PKG = "dev.lemon.lemon_emulator"
    /** The family's boxes about keys: they cover the library on every start until the keys are right. */
    private const val EDEN_NO_KEYS = "Encryption keys are missing|^Your keys are older than your firmware"

    /** Build 72: "<package>:<tag>" of parts a script could not prove, for manifest byHandLines with "when": "unproven:<tag>". */
    val unproven: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /** Build 72c: packages whose script read its own proof this run (Swiff Home, Console Launcher Library count, RPCSX fw.json): checked. */
    val proven: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /** 76l: true when the Switch folder holds no base game Eden would list. */
    private fun noSwitchGames(sw: java.io.File): Boolean = try {
        Build72cRules.switchGameCount(sw) == 0 // 29 Dec: updates and DLC alone are no games
    } catch (_: Exception) { true }

    /** Eden's main screen > its Settings page (Controls showing), closing a crash dialog and opening Eden again if needed. */
    private fun edenSettings(pkg: String, app: String): String? {
        fun look(): List<TapHelper.Item> { TapHelper.freshen(); return TapHelper.screen(pkg) }
        fun onSettings() = look().any { it.text.trim().equals("Controls", ignoreCase = true) }
        // Lemon has two looks: ":id/settings_button" in one, a "Settings" button without an id in the other.
        fun hasButton() = look().any { it.viewId.endsWith(":id/settings_button") || it.text.trim() == "Settings" }
        for (round in 1..2) {
            if (RunControl.stopRequested) return STOPPED
            if (closeCrashDialogs() || (round == 2 && !hasButton())) {
                // A crash dialog, or a screen with nothing of Eden's main page: start Eden again (its data is kept).
                ShizukuShell.run("am force-stop $pkg")
                Thread.sleep(1_000)
                val launcher = launcherOf(pkg)
                if (launcher != null) MainScreen.start("--activity-clear-task -n $launcher") else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
                TapHelper.waitForApp(pkg, 20_000)
                note("$app: opened again after it stopped", problem = false)
            }
            val end = System.currentTimeMillis() + 20_000
            while (!hasButton() && !onSettings() && !TapHelper.sees(EDEN_NO_KEYS, pkg) && System.currentTimeMillis() < end) { if (closeUpdateBox(pkg)) continue; Thread.sleep(700); if (closeCrashDialogs()) break }
            if (onSettings()) return null
            for (i in 1..3) {
                closeUpdateBox(pkg)
                if (TapHelper.sees(EDEN_NO_KEYS, pkg)) { TapHelper.press("^Close$", exact = false, pkg = pkg, scroll = false); Thread.sleep(1_500); TapHelper.freshen() }
                if (!TapHelper.pressId(":id/settings_button", pkg) && !TapHelper.press("^Settings$", exact = false, pkg = pkg, scroll = false)) break
                val until = System.currentTimeMillis() + 8_000
                // The offer may come up now, over the press: closed, then the button is pressed again.
                while (System.currentTimeMillis() < until) { Thread.sleep(600); if (onSettings()) return null; if (closeUpdateBox(pkg)) break }
            }
        }
        return "its Settings page (Controls) didn't open"
    }

    private val CRASH_TEXT = Regex("(?i)^ *Application Error|keeps stopping *$|has stopped *$|isn.t responding *$")

    /**
     * Closes a crash or "isn't responding" dialog over the screen (Android's own, or an app's "Application Error": Eden on
     * the Konkr, test 61): "Close app"/"Close"/"OK" in that window, else Back once. True if one was there.
     */
    /**
     * 72u (Thor 72t: RGF's own "isn't responding" box covered the app being set up, and its page was misread): Android's box
     * naming RGF Setup gets Wait, logged. True when it was there.
     */
    fun ownAnrWait(): Boolean {
        val box = try { TapHelper.screen().firstOrNull { it.pkg == "android" && Build72cRules.ownAnrText(it.text) } } catch (_: Exception) { null } ?: return false
        val pressed = TapHelper.press("^Wait$", exact = true, pkg = box.pkg, scroll = false)
        Log.i(TAG, "RGF Setup's own isn't-responding box: " + (if (pressed) "pressed Wait" else "Wait not found"))
        if (pressed) { note("Android said RGF Setup wasn't responding: pressed Wait", problem = false); Thread.sleep(1_500) }
        return true
    }

    fun closeCrashDialogs(): Boolean {
        if (ownAnrWait()) return false
        if (!TapHelper.isOn) return false
        val all = try { TapHelper.screen() } catch (_: Exception) { return false }
        // Never RGF Setup's own screen (its log can say "stopped") or the notification shade.
        val hit = all.firstOrNull { it.text.length < 120 && CRASH_TEXT.containsMatchIn(it.text) &&
            it.pkg != com.example.sdcardautoloadforandroidsetup.BuildConfig.APPLICATION_ID && !it.pkg.contains("systemui") &&
            !it.pkg.startsWith("dev.eden.nx2") && !it.text.contains("dev.eden.nx2") } ?: return false // owner: never touch dev.eden.nx2*
        val owner = hit.pkg
        // Review finding 26: Android's own box ("Eden keeps stopping", package android) may be the owner's dev.eden.nx2 build.
        val nx2 = owner == "android" && hit.text.contains("Eden", true) && try {
            ShizukuShell.run("pm list packages dev.eden.nx2").text.contains("package:dev.eden.nx2")
        } catch (_: Exception) { true }
        if (!PickRules.mayCloseCrash(owner, hit.text, runningPkg, nx2)) {
            Log.i(TAG, "crash dialog left as it is (it may be the owner's own Eden build): " + hit.text.take(80))
            return false
        }
        Log.i(TAG, "crash dialog over the screen (" + owner + "): " + hit.text.take(80))
        // Build 72 (BUILD72_SPEC 6; maps/com.armsx3/crawl-1.7.2-rotate/12-picked.xml): "isn't responding" gets Wait, never Close app.
        if (Regex("(?i)isn.t responding").containsMatchIn(hit.text)) {
            if (TapHelper.press("Wait", exact = true, pkg = owner, scroll = false)) {
                Thread.sleep(1_500)
                note("Android said " + hit.text.trim().take(60) + ": pressed Wait", problem = false)
            }
            return false // left running: callers must not restart the app over it
        }
        val pressed = listOf("Close app", "Close", "OK", "Exit", "Quit", "Dismiss").any { b ->
            TapHelper.press(Regex.escape(b), exact = true, pkg = owner, scroll = false)
        }
        if (!pressed) MainScreen.input("keyevent 4")
        Thread.sleep(1_500)
        note("closed a crash dialog (" + hit.text.trim().take(60) + ") and carried on", problem = false)
        return true
    }

    /**
     * Flycast (ImGui UI: nothing readable, ignores virtual keys but follows the real controller):
     * D-pad down, up = Settings, A opens it; D-pad down x7 = General tab then Add (Content
     * Location); A opens the system picker (checked) -> card Roms/dreamcast; up x12 = Done; A saves.
     * Its controls need nothing: the built-in pad is on Dreamcast port A by default (verified).
     */
    val FLYCAST_SETUP = Script("Flycast setup", "com.flycast.emulator", grantLabel = "Flycast",
        skip = { if (flycastHasFolder()) "it already has a games folder" else noFolder(it, "dreamcast", "Dreamcast") }) { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        val dc = RomFolders.find(pad.cardRoot, "dreamcast")
        if (roms == null || dc == null) emptyList() else listOf( // said by skip
            Step.Pause(5_000),
            Step.Do {
                val why = flycastAddFolder() ?: pickFolder(RomFolders.relPath(dc), root = RomFolders.rootOf(dc))
                if (why == null) {
                    Thread.sleep(6_000)
                    MainScreen.input("keyevent 3")
                    Thread.sleep(3_000)
                }
                if (why == STOPPED) why
                else if (why == null && flycastHasFolder()) null
                else flycastByFile(dc.absolutePath, why ?: "its games folder wasn't saved")
            }
        )
    }

    private fun flycastFolders(): List<String> = try {
        OldCard.listed(String(ShizukuShell.run("cat /sdcard/Android/data/com.flycast.emulator/files/emu.cfg").out), "Dreamcast.ContentPath")
    } catch (_: Exception) { emptyList() }

    /** 26 Dec (RG 55G1: a folder on a card that wasn't inserted counted): one of its folders must be on a storage that is there. */
    private fun flycastHasFolder(): Boolean = OldCard.hasUsable(flycastFolders())

    /** The other way: the folder written into its settings file, kept only if its game list is then not empty. */
    private fun flycastByFile(dir: String, why: String): String? {
        val f = "/sdcard/Android/data/com.flycast.emulator/files/emu.cfg"
        ShizukuShell.run("am force-stop com.flycast.emulator")
        // 26 Dec: another card's folders stay listed, before this one (that card may come back).
        val old = flycastFolders().filter { it != dir }
        val line = (old + dir).joinToString(";")
        if (line.any { it in "'\"\\\n" }) return why
        // Review finding 9: backed up before the sed edits (once per run; no backup, no edit).
        try { (backupFile ?: return why).invoke(java.io.File("/storage/emulated/0/Android/data/com.flycast.emulator/files/emu.cfg")) }
        catch (e: Exception) { return "$why (its settings file couldn't be backed up: ${e.localizedMessage})" }
        ShizukuShell.run("sed -i '/^Dreamcast.ContentPath/d' $f; if grep -q '^\\[config\\]' $f; then sed -i '/^\\[config\\]/a Dreamcast.ContentPath = $line' $f; " +
            "else printf '\\n[config]\\nDreamcast.ContentPath = %s\\n' '$line' >> $f; fi")
        if (!flycastHasFolder()) return why
        val launcher = launcherOf("com.flycast.emulator") ?: return why
        MainScreen.start("--activity-clear-task -n $launcher")
        // Two pictures in a row: its window in front, something drawn, and no Add Game Folder button.
        var shows = 0
        for (i in 1..2) {
            Thread.sleep(8_000)
            val b = MainScreen.screenshot()
            if (b == null) { note("Flycast: its game list couldn't be checked; open it once to see"); return null }
            if (inFront("com.flycast.emulator") && ScreenFind.drawn(b.width, b.height) { x, y -> b.getPixel(x, y) } &&
                ScreenFind.bigButton(b.width, b.height) { x, y -> b.getPixel(x, y) } == null) shows++
            b.recycle()
        }
        if (shows == 2) return null
        ShizukuShell.run("am force-stop com.flycast.emulator; sed -i '/^Dreamcast.ContentPath/d' $f" +
            if (old.isEmpty()) "" else "; sed -i '/^\\[config\\]/a Dreamcast.ContentPath = ${old.joinToString(";")}' $f")
        return why
    }

    /**
     * Its empty game list has one big button, Add Game Folder: found by its colour in a picture of the main screen, and
     * held a moment (a plain tap is too short for its UI; Retroid Pocket Duo, 25 Nov, 6 of 6). Counting controller
     * presses, as before, opened nothing in two of the owner's runs.
     */
    private fun flycastAddFolder(): String? {
        var why = "couldn't see its Add Game Folder button"
        for (i in 1..5) {
            if (RunControl.stopRequested) return STOPPED
            val b = MainScreen.screenshot()
            val at = b?.let { ScreenFind.bigButton(it.width, it.height) { x, y -> it.getPixel(x, y) } }
            b?.recycle()
            if (at != null) {
                // Review finding 21: the long-press only lands on Flycast.
                if (TapHelper.screen("com.flycast.emulator").isEmpty() && !stillInFront("com.flycast.emulator")) return "it is no longer in front (${whatIsInFront()} is)"
                MainScreen.input("swipe ${at.first} ${at.second} ${at.first} ${at.second} 200")
                if (TapHelper.waitFor("Use this folder", 8_000, PICKER)) return null
                why = NO_PICKER
            } else Thread.sleep(3_000)
        }
        return why
    }

    /**
     * Citra MMJ (org.citra.emu): media permissions granted first (else it asks on first run); then
     * Add Folder to Library opens its own file browser (NoNonsense FilePicker), whose pencil
     * (menu_current_directory) takes a typed path: the card's Roms/n3ds, then OK. Mapped on the
     * Flip 2, 23 Nov (ids read from the APK's layouts with aapt2).
     */
    /**
     * Cemu: top-right menu > Settings > General settings > Add game path > "+" > card Roms/<Wii U folder>
     * (owner, 25 Nov; mapped on the Retroid Pocket Duo, 0.5.2). Both round buttons have no label, so they are
     * found by where they are. Left as it is when it already has a games folder.
     */
    private fun pressTopRight(pkg: String): String? {
        val b = TapHelper.screen(pkg).filter { it.clickable && it.text.isBlank() && it.bounds.width() in 1..400 }
        val top = b.minOfOrNull { it.bounds.top } ?: return "couldn't find its top-right button"
        val x = b.filter { it.bounds.top - top < it.bounds.height() }.maxByOrNull { it.bounds.right } ?: return "couldn't find its top-right button"
        return if (TapHelper.tapAt(x.bounds.exactCenterX(), x.bounds.exactCenterY())) null else "couldn't press its top-right button"
    }
    private fun cemuSettings(pkg: String) = String(ShizukuShell.run("cat /sdcard/Android/data/$pkg/files/settings.xml").out)
    val CEMU_SETUP = cemuFamily("info.cemu.cemu", "Cemu")
    /** 76y99zu: WatermelonU is the build this was mapped on (SapphireRhodonite's Cemu) under a package of its own. */
    val WATERMELONU_SETUP = cemuFamily(DualScreenApps.WATERMELONU, "WatermelonU")
    private fun cemuFamily(pkg: String, name: String) = Script("$name setup", pkg, grantLabel = name,
        skip = { if (OldCard.hasUsable(OldCard.cemuPaths(cemuSettings(pkg)))) "it already has a games folder" else noFolder(it, "wiiu", "Wii U") }) { _ ->
        listOf(
            Step.WaitFor("Search games", 25_000),
            Step.Pause(1_500),
            Step.Do { pressTopRight(pkg) },
            Step.WaitFor("^Settings$"),
            Step.Pause(600),
            Step.Press("Settings", scroll = false),
            Step.WaitFor("^General settings$"),
            Step.Pause(600),
            // RG557 (test 57): it stayed on the settings list after one press: pressed until its General page shows.
            Step.Do { pressOnTo(pkg, "General settings", "^Add game path$|^Game paths$", "$name settings list") },
            Step.WaitFor("^Add game path$"),
            Step.Pause(600),
            // Owner's flow (27 Nov): General settings > top option "Add game path" > a blank "Game paths" page with + top right
            // > the folder picker > card (or internal) > Roms > WiiU (made before the script if missing, RomFolders aliases).
            Step.Do { pressOnTo(pkg, "Add game path", "^Game paths$", "$name General settings page") },
            Step.Pause(1_200),
            Step.Do { pressTopRight(pkg) },
            Step.PickRomFolder("wiiu"),
            Step.WaitFor("^Game paths$", 20_000),
            // Build 72 (BUILD72_SPEC 9.2): the "Game paths" list shows the folder's content:// row
            // (maps/info.cemu.cemu/crawl-0.5.2-rotate/10-after-allow.xml; CEMU_CRAWL_0.5.2_rotate.md).
            Step.WaitFor("^content://", 15_000, why = "its Game paths list shows no folder"),
            Step.Pause(2_000),
            // Cemu saves its settings when it is left with Home (not on Back; seen on the Retroid Pocket Duo).
            Step.GamepadKey(3), Step.Pause(5_000),
            Step.Do { if (OldCard.hasUsable(OldCard.cemuPaths(cemuSettings(pkg)))) { note("$name: <Entry> in settings.xml after Home (read back)", problem = false); null } else "its games folder wasn't saved" }
        )
    }

    /**
     * Test 76y (owner, 7 Dec 2026): GBA Duo 1.0.6, two-screen handhelds only ([DualScreenApps]). Crawled on the AYN Thor
     * (maps/com.khumam.gbaduo/crawl-thor-7dec): its empty library ("Insert cartridge") > Add ROM folder > its "ROM folders"
     * page ("No folders yet") > Add ROM folder > Android's folder picker > the card's gba folder > Allow > the folder's row
     * with Remove > Back. MEASURED n=1 by hand: 787 games listed. A library that already has a folder is left as it is.
     */
    val GBA_DUO_SETUP = Script("GBA Duo setup", DualScreenApps.GBA_DUO, grantLabel = "GBADuo",
        skip = { noFolder(it, "gba", "GBA") }) { pad ->
        val pkg = DualScreenApps.GBA_DUO
        listOf(
            Step.WaitFor("^Add ROM folder$|^GAMES \\d+$|^Insert cartridge$", 60_000), // 29 Dec (RP Duo, 1591 games): its first start after an update took over 20 s
            Step.Pause(1_000),
            Step.IfNotShown("^Insert cartridge$", listOf(Step.Do { note("GBA Duo: it already has a games folder, so it was left as it is", problem = false); null })),
            Step.IfShown("^Insert cartridge$", listOf(
                Step.Do { pressOnTo(pkg, "Add ROM folder", "^Where GBADuo looks for games$|^No folders yet$", "GBA Duo's empty library") },
                Step.WaitFor("^No folders yet$|^Remove$", 10_000),
                Step.IfShown("^No folders yet$", listOf(
                    Step.Press("^Add ROM folder$", scroll = false),
                    Step.PickRomFolder("gba"),
                    Step.WaitFor("^Remove$", 20_000, why = "its ROM folders page shows no folder"),
                    Step.Pause(1_000)
                )),
                Step.Press("^Back$", scroll = false),
                Step.WaitFor("^GAMES \\d+$", 20_000, optional = true),
                Step.Do {
                    // 76y run 1 (Thor): read at once it said "0 games"; a minute later the library showed 787. Its count is read
                    // for up to 30 s (an empty gba folder stays at 0, which is fine: the folder is the proof, checked after the run).
                    fun count() = run { TapHelper.freshen(); TapHelper.screen(pkg).firstNotNullOfOrNull { Regex("^GAMES (\\d+)$").find(it.text.trim())?.groupValues?.get(1)?.toIntOrNull() } }
                    // 76y9 (RP Duo 76y8: 1018 gba files, "0 games" after 30 s, 1532 a minute later): up to 90 s, and a library still
                    // at 0 while the folder has games is said as "still loading", not as 0 games.
                    var games = count()
                    val end = System.currentTimeMillis() + 90_000
                    while ((games ?: 0) == 0 && System.currentTimeMillis() < end && !RunControl.stopRequested) { Thread.sleep(1_500); games = count() }
                    val inFolder = RomFolders.gameCount(RomFolders.find(pad.cardRoot, "gba"))
                    note("GBA Duo: games folder added" + gbaDuoCountWords(games, inFolder), problem = false); null
                }
            ))
        )
    }

    /** 76y9: GBA Duo's count words: its library's count, or "still loading" when it reads 0 (or nothing) and the folder has games. */
    fun gbaDuoCountWords(library: Int?, inFolder: Int): String = when {
        library != null && library > 0 -> ", its library shows $library games"
        inFolder > 0 -> ", its library is still loading ($inFolder files in the folder; they show once it has read them)"
        library != null -> ", its library shows 0 games (the gba folder is empty)"
        else -> ""
    }

    private fun cemuPlusSettings() = String(ShizukuShell.run("cat /sdcard/Android/data/${DualScreenApps.CEMU_PLUS}/files/settings.xml").out)

    /**
     * Test 76y (owner, 7 Dec 2026): Cemu Plus 0.4.1 (its own package, beside Cemu), two-screen handhelds only. Crawled on the
     * AYN Thor (maps/info.cemu.cemuplus/crawl-thor-7dec): its first-start wizard, Let's start > Step 1 Your games > Choose
     * your games folder > Android's folder picker > the card's wiiu folder > Allow ("Added folders") > Next > Step 2 Controls:
     * Wii U GamePad (its touch screen on the second screen) > Map all buttons automatically (touch controls stay off) > Next >
     * Step 3 Frame generation: Skip (it needs the user's own Lossless.dll) > Step 4 Toolbar: Next (its default) > "You're all
     * set!" > Start playing. MEASURED n=1 by hand: its library showed the card's 4 Wii U games and settings.xml has the
     * folder in GamePaths. Without its wizard (closed before) only the read-back runs; the by-hand line says what to do.
     */
    val CEMU_PLUS_SETUP = Script("Cemu Plus setup", DualScreenApps.CEMU_PLUS, grantLabel = "Cemu Plus",
        skip = { if (OldCard.allGone(OldCard.cemuPaths(cemuPlusSettings()))) OldCard.byHand("Cemu Plus", "add this card's Wii U folder to its game paths") else if (Regex("<GamePaths>\\s*<Entry>\\s*\\S").containsMatchIn(cemuPlusSettings())) "it already has a games folder" else noFolder(it, "wiiu", "Wii U") }) { _ ->
        listOf(
            Step.WaitFor("^Let.s start$|^Search games$", 25_000),
            Step.Pause(1_000),
            Step.IfShown("^Let.s start$", listOf(
                Step.Press("^Let.s start$", scroll = false),
                Step.WaitFor("^Choose your games folder$", 10_000),
                Step.Press("^Choose your games folder$", scroll = false),
                Step.PickRomFolder("wiiu"),
                Step.WaitFor("^Added folders$", 20_000, why = "its Your games step shows no folder"),
                Step.Pause(800),
                Step.Press("^Next$", scroll = false),
                Step.WaitFor("^Controller 1 plays as$", 10_000),
                Step.Press("^Wii U GamePad$"),
                Step.Pause(800),
                // No controller (a phone): its button may not be there; the run goes on.
                Step.Try(listOf(Step.Press("^Map all buttons automatically$"), Step.WaitFor("buttons mapped from", 8_000, optional = true))),
                Step.Press("^Next$", scroll = false),
                Step.WaitFor("^Frame generation$", 10_000),
                Step.Press("^Skip$", scroll = false),
                Step.WaitFor("^Toolbar$", 10_000),
                Step.Press("^Next$", scroll = false),
                Step.WaitFor("^You.re all set!?$", 10_000),
                Step.Press("^Start playing$", scroll = false),
                Step.WaitFor("^Search games$", 20_000, optional = true),
                Step.Pause(2_000)
            )),
            Step.Do { if (Regex("<GamePaths>\\s*<Entry>\\s*\\S").containsMatchIn(cemuPlusSettings())) { note("Cemu Plus: games folder in its settings.xml (read back)", problem = false); null } else "its games folder wasn't saved" }
        )
    }

    val CITRA_MMJ_SETUP = Script("Citra MMJ setup", "org.citra.emu", permissions = listOf("READ_MEDIA_IMAGES",
        "READ_MEDIA_VIDEO", "READ_MEDIA_AUDIO", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"),
        skip = { noFolder(it, "n3ds", "3DS") }) { pad ->
        val n3ds = RomFolders.find(pad.cardRoot, "n3ds")
        if (n3ds == null) emptyList() else listOf(
            Step.WaitFor("Add Folder to Library|More options", 20_000),
            // 76y66 (RG DDS, 17 Dec: Citra's data had been cleared, but the marker on the card said "added earlier", so it was left
            // with no games): its own page decides. Games on its list = added already; its "no games" page standing for 8 s while
            // the card has 3DS games = not added, whatever the marker says.
            Step.Do { citraTrustScreen(pad, n3ds); null },
            Step.When("its folder was added before", { citraMarkerSet(pad) && !PostChecks.movedAway(CITRA, pad.cardRoot) }, listOf(
                Step.Do { note("Citra MMJ: its 3DS folder was added on an earlier run on this handheld, so it is not added again", problem = false); null }
            )),
            Step.When("its folder isn't added yet", { !citraMarkerSet(pad) || PostChecks.movedAway(CITRA, pad.cardRoot) }, listOf( // 31 Dec: moved = its list looks full, but no game opens ("Invalid ROM Format")
            // 76h (RG 55G1: Citra MMJ crashed on every open after this step added the same folder on a second run): the folder is added once.
            // Skipped when a tab named like the folder is on screen, or this handheld's marker for this Citra version is set (Citra's own list is private).
            Step.IfNotShown("(?i)^" + Regex.escape(n3ds.name) + "$", listOf(
                // RG557 (test 57, Anbernic's own Citra 3932): ":id/menu_current_directory" never came. Owner, 27 Nov: don't rely on that
                // id; its menu is the top right (white ⋮ on the yellow bar). citraFolderPicker: Add Folder to Library (name or id,
                // pressed until a picker shows), else ⋮ (More options / end-most top-bar button / the corner) and a folder entry in it.
                Step.Do { citraFolderPicker() },
                Step.Pause(1_500),
                // Its own folder browser (nnf): the pencil ("Current Directory") takes the path typed in.
                Step.IfShown("^Current Directory$", listOf(
                    Step.PressId(":id/menu_current_directory"),
                    Step.Pause(2_000), // "Current Directory" is also the pencil's own label, so wait for the box itself
                    Step.SetText("", n3ds.absolutePath),
                    Step.PressId("android:id/button1"),
                    Step.Pause(1_500),
                    Step.PressId(":id/nnf_button_ok"),
                    Step.Pause(2_000)
                ), inPkg = CITRA),
                // Android's folder picker instead: card (or internal) > Roms > 3DS folder > Use this folder.
                Step.IfShown("Use this folder|Show roots", listOf(Step.PickRomFolder("n3ds"), Step.Pause(2_000)), inPkg = PICKER),
                Step.Do { citraMarkAdded(pad); null }
            )))),
            Step.Do { citraGamesShown(pad, n3ds) },
            Step.Dump
        )
    }

    /** Citra's first page says whether it has games: true / false once it has stood still for [ms], null when the page can't be read. */
    private fun citraHasGames(ms: Long): Boolean? {
        var last: Boolean? = null; var since = System.currentTimeMillis(); val end = since + ms + 12_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            TapHelper.freshen()
            val now = Build75xRules.citraListHasGames(TapHelper.screen(CITRA).map { it.text })
            if (now != last) { last = now; since = System.currentTimeMillis() } else if (now != null && System.currentTimeMillis() - since >= ms) return now
            Thread.sleep(600)
        }
        return null
    }

    private fun citraTrustScreen(pad: Pad, n3ds: java.io.File) {
        val has = citraHasGames(8_000) ?: return
        // 76y82/84: while the list shows games, the note is written anew whenever it lacks Citra's current identity (a note from
        // before 76y79, or a data wipe after which Citra still listed its games, RG DDS 21 Dec), so a later slow empty-looking
        // list is never mistaken for a wipe.
        if (has) { val idNow = citraIdentity().let { (i, d) -> "install=" + i + " dir=" + d }; if (!citraMarkerSet(pad) || !(try { citraMarkerFile(pad).readText() } catch (_: Exception) { "" }).trim().endsWith(idNow)) citraMarkAdded(pad); return }
        if (!citraMarkerSet(pad) || !Build75xRules.has3dsGame(n3ds.list()?.toList().orEmpty())) return
        // 76y79 (Fable review 1, item 2): an empty-looking list alone no longer drops the note. A slow first page would add the
        // same folder twice, and that crashed Citra MMJ on every open (RG 55G1, 76h). Only a real start-over of Citra's data
        // (reinstalled, or its data folder made anew since the note was written) lets the folder be added again.
        if (!citraStartedOver(pad)) {
            note("Citra MMJ: its list looks empty, but its folder was added on an earlier run and its data wasn't reset, so it is not added twice (adding it twice crashes Citra MMJ)", problem = false)
            return
        }
        Log.i(TAG, "Citra MMJ: its data started over since its folder was added (reinstalled or cleared): adding it again")
        try { citraMarkerFile(pad).delete() } catch (_: Exception) { }
    }

    /** 76y79: Citra's own install time and data-folder identity, written into the note when its folder is added. */
    private fun citraIdentity(): Pair<String, String> {
        // 76y81 (Fable review 2): the install time as a number (a time-zone change no longer looks like a reinstall), and the
        // data folder wherever this Citra keeps it: Android/data on the RG DDS, /sdcard/citra-emu on the Duo (READ, 21 Dec).
        val installed = try { (TapHelper.service ?: AppLocale.context)?.packageManager?.getPackageInfo(CITRA, 0)?.firstInstallTime?.toString() } catch (_: Exception) { null }.orEmpty()
        val out = try { String(ShizukuShell.run("for d in /storage/emulated/0/Android/data/org.citra.emu/files/citra-emu /storage/emulated/0/citra-emu; do [ -d \"\$d\" ] && { stat -c 'inode=%i' \"\$d\"; break; }; done 2>/dev/null").out) } catch (_: Exception) { "" }
        val inode = Regex("inode=(\\d+)").find(out)?.groupValues?.get(1) ?: "none"
        return installed to inode
    }

    /** 76y79: true only when Citra was reinstalled, or its data folder was made anew (cleared data), since the note was written. */
    private fun citraStartedOver(pad: Pad): Boolean {
        val text = try { citraMarkerFile(pad).readText() } catch (_: Exception) { return false }
        val (installed, inode) = citraIdentity()
        val wasInstalled = Regex("install=(\\d+)(?=\\s|$)").find(text)?.groupValues?.get(1)
        val wasInode = Regex("dir=(\\S+)").find(text)?.groupValues?.get(1)
        if (wasInstalled != null && installed.isNotEmpty() && wasInstalled != installed) return true
        if (wasInode != null && wasInode != "none" && inode != "none" && wasInode != inode) return true
        if (wasInstalled == null && installed.isNotEmpty()) {
            // A note with no number (before 76y81): only a reinstall after it was written counts.
            val at = installed.toLongOrNull() ?: return false
            return at > citraMarkerFile(pad).lastModified() + 60_000
        }
        return false
    }

    /** Proof: its list shows games (60 s for the first scan). Nothing is asked when the folder holds no game it can read. */
    private fun citraGamesShown(pad: Pad, n3ds: java.io.File): String? {
        if (!Build75xRules.has3dsGame(n3ds.list()?.toList().orEmpty())) return null
        val end = System.currentTimeMillis() + 60_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            if (citraHasGames(2_000) == true && PostChecks.movedAway(CITRA, pad.cardRoot)) return "its games folder moved, and the new place wasn't added"
            if (citraHasGames(2_000) == true) { note("Citra MMJ: its game list shows your 3DS games", problem = false); proven += CITRA; return null }
        }
        if (RunControl.stopRequested) return STOPPED
        // 76y79: the note stays (a second add crashes Citra MMJ); a reinstall or data reset is what lets it be added again.
        return "its game list is still empty after its 3DS folder was added"
    }

    private const val CITRA = "org.citra.emu"

    private fun citraMarkerFile(pad: Pad): java.io.File {
        val version = try { Regex("versionName=(\\S+)").find(String(ShizukuShell.run("dumpsys package org.citra.emu").out))?.groupValues?.get(1).orEmpty() } catch (_: Exception) { "" }
        return java.io.File(java.io.File(pad.cardRoot, "AutoSetup"), Build75xRules.citraAddedMarker(android.os.Build.MODEL, version))
    }

    /** 76h: whether the 3DS folder was already added to Citra on this handheld and this Citra version (Citra's own list is private). */
    private fun citraMarkerSet(pad: Pad): Boolean = try { pad.cardRoot.isNotBlank() && citraMarkerFile(pad).isFile } catch (_: Exception) { false }

    private fun citraMarkAdded(pad: Pad) {
        try { if (pad.cardRoot.isNotBlank()) citraMarkerFile(pad).apply { parentFile?.mkdirs(); writeText(citraIdentity().let { (i, d) -> "added " + System.currentTimeMillis() + " install=" + i + " dir=" + d }) } } catch (_: Exception) { }
    }

    /** Null once a folder picker is up (Citra's own nnf browser or Android's), else why not. */
    private fun citraFolderPicker(): String? {
        fun up(): Boolean {
            TapHelper.freshen()
            return TapHelper.screen(CITRA).any { it.viewId.endsWith("menu_current_directory") || it.viewId.contains("nnf_") || it.text.trim().equals("Current Directory", true) } ||
                TapHelper.sees("Use this folder|Show roots", PICKER)
        }
        fun waitUp(ms: Long): Boolean { val end = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < end) { if (up()) return true; Thread.sleep(500) }; return false }
        for (attempt in 1..3) {
            if (RunControl.stopRequested) return STOPPED
            if (up()) return null
            TapHelper.freshen()
            val b = TapHelper.screen(CITRA).lastOrNull { it.text.trim().equals("Add Folder to Library", true) || it.viewId.endsWith("menu_add_directory") }
            // Review finding 16: try 2 is a finger tap only (never a press and a tap within 800 ms: a second picker).
            val tap = attempt == 2 && b != null
            val pressed = if (tap) TapHelper.tapAt(b!!.bounds.exactCenterX(), b.bounds.exactCenterY())
                else TapHelper.press("^Add Folder to Library$", exact = true, pkg = CITRA, scroll = false) || TapHelper.pressId(":id/menu_add_directory", CITRA)
            Log.i(TAG, "Citra MMJ Add Folder to Library: ${if (tap) "finger tap" else "press"} $attempt (${if (pressed) "pressed" else "not found"})")
            if (waitUp(6_000)) return null
            if (b == null && !pressed) break
        }
        // Its ⋮ menu (owner): by name, else the end-most top-bar button, else the corner like melonDS Nightly's.
        TapHelper.freshen()
        val opened = TapHelper.press("^More options$", exact = true, pkg = CITRA, scroll = false) || pressOverflowLike(CITRA, "More options") || openOverflow(CITRA) == null
        if (!opened) return "couldn't open its Add Folder button or its ⋮ menu"
        Thread.sleep(1_200); TapHelper.freshen()
        // Review finding 11: Citra's own windows only, a folder entry by whole words (never "Refresh Library", "from", "Chrome").
        val menu = TapHelper.screen(CITRA).map { it.text.trim() }.filter { it.isNotBlank() }.distinct()
        val entry = PickRules.citraFolderEntry(menu)
        if (entry != null && TapHelper.press(Regex.escape(entry), exact = true, pkg = CITRA, scroll = false) && waitUp(8_000)) return null
        MainScreen.input("keyevent 4")
        return "its folder picker didn't open (Add Folder to Library, then its ⋮ menu: ${menu.take(10).joinToString(" | ")})"
    }

    /**
     * Daijisho platforms (Daijisho's own GitHub list) for each card folder, in the order its
     * lists show them: the import dialog sorts by platform file name, the Library strip by short
     * name. Pairs: (platform name in the import dialog, short name in the strip, card folder names).
     */
    private val DAIJISHO_PLATFORMS = listOf(
        Triple("Arcade (FinalBurn Neo)", "FBNEO", "arcade"),
        Triple("Arcade (MAME)", "MAME", "mame"),
        Triple("Arcade (Triforce)", "TRIFORCE", "triforce"),
        Triple("Atari 2600", "ATARI2600", "atari2600"),
        Triple("Atari 5200", "ATARI5200", "atari5200"),
        Triple("Atari 7800", "ATARI7800", "atari7800"),
        Triple("Atari Lynx", "LYNX", "lynx"),
        Triple("Atomiswave", "ATOMISWAVE", "atomiswave"),
        Triple("CP System I", "CPS1", "cps1"),
        Triple("CP System II", "CPS2", "cps2"),
        Triple("CP System III", "CPS3", "cps3"),
        Triple("Commodore 64", "C64", "c64"),
        Triple("Commodore Amiga", "AMIGA", "amiga"),
        Triple("DOS", "DOS", "dos"),
        Triple("Intellivision", "INTELLIVISION", "intellivision"),
        Triple("MSX", "MSX", "msx"),
        Triple("Microsoft - Xbox", "XBOX", "xbox"),
        Triple("Microsoft - Xbox 360", "XBOX360", "xbox360"),
        Triple("Neo Geo", "NEOGEO", "neogeo"),
        Triple("Neo Geo CD", "NEOGEOCD", "neogeocd"),
        Triple("NeoGeo Pocket", "NGP", "ngp"),
        Triple("NeoGeo Pocket Color", "NGPC", "ngpc"),
        Triple("Nintendo 3DS", "3DS", "n3ds"),
        Triple("Nintendo 64", "N64", "n64"),
        Triple("Nintendo DS", "NDS", "nds"),
        Triple("Nintendo Entertainment System", "NES", "nes"),
        Triple("Nintendo - Game & Watch", "GW", "gameandwatch"),
        Triple("Nintendo - Game Boy", "GB", "gb"),
        Triple("Nintendo - Game Boy Advance", "GBA", "gba"),
        Triple("Nintendo - Game Boy Color", "GBC", "gbc"),
        Triple("Nintendo - GameCube", "GC", "gc"),
        Triple("Nintendo - Pokemon Mini", "POKEMINI", "pokemini"),
        Triple("Nintendo - SNES", "SNES", "snes"),
        Triple("Nintendo Switch", "SWITCH", "switch"),
        Triple("Nintendo - Virtual Boy", "VIRTUALBOY", "virtualboy"),
        Triple("Nintendo Wii", "WII", "wii"),
        Triple("Nintendo Wii U", "WIIU", "wiiu"),
        Triple("ScummVM", "SCUMMVM", "scummvm"),
        Triple("Sega 32X", "SEGA32X", "sega32x"),
        Triple("Sega CD", "SEGACD", "segacd"),
        Triple("Sega Dreamcast", "DREAMCAST", "dreamcast"),
        Triple("Sega Game Gear", "GAMEGEAR", "gamegear"),
        Triple("Sega Genesis", "GENESIS", "genesis"),
        Triple("Sega Master System", "MASTER", "mastersystem"),
        Triple("Sega Naomi", "NAOMI", "naomi"),
        Triple("Sega SG-1000", "SG1000", "sg1000"),
        Triple("Sega Saturn", "SATURN", "saturn"),
        Triple("Sharp X68000", "X68000", "x68000"),
        Triple("Sony PSP", "PSP", "psp"),
        Triple("Sony PS Vita", "VITA", "psvita"),
        Triple("Sony PlayStation", "PSX", "psx"),
        Triple("Sony PlayStation 2", "PS2", "ps2"),
        Triple("Sony PlayStation 3", "PS3", "ps3"),
        Triple("TurboGrafx-16", "TG16", "pcengine"),
        Triple("TurboGrafx-CD", "TGCD", "pcenginecd"),
        Triple("Vectrex", "VECTREX", "vectrex"),
        Triple("Windows", "WINDOWS", "windows"),
        Triple("WonderSwan", "WS", "wonderswan"),
        Triple("WonderSwan Color", "WSC", "wonderswancolor"),
        Triple("ZX Spectrum", "ZXSPECTRUM", "zxspectrum")
    )

    /**
     * The systems Daijisho is given (name, short name, card folder): those whose card folder, under whatever
     * name it uses, has a game in it. Second: the short names of those whose folder is empty.
     */
    /** Daijisho takes several folders per platform: [system]'s folders with games, on the card and on internal storage. */
    // 72s (Thor 72r 4/5: Xbox360 got the card's Roms/roms/xbox360 too, and 3DS the internal ROMs/3ds although the user chose the
    // card): only the folder of the storage the user chose for the system (the folder map), never a second storage on top.
    private fun daijishoDirs(cardRoot: String, system: String): List<java.io.File> =
        listOfNotNull(RomFolders.find(cardRoot, system)).filter { hasGame(it) }

    private fun daijishoPlatforms(cardRoot: String): Pair<List<Triple<String, String, String>>, List<String>> {
        val have = mutableListOf<Triple<String, String, String>>()
        val empty = mutableListOf<String>()
        for ((name, short, system) in DAIJISHO_PLATFORMS) {
            val dirs = daijishoDirs(cardRoot, system)
            val dir = dirs.firstOrNull() ?: RomFolders.find(cardRoot, system) ?: continue
            if (dirs.isNotEmpty()) have.add(Triple(name, short, dir.name)) else empty.add(name) // build 72c F4: names only, summarised in one line
        }
        return have to empty
    }

    /** Changes when the systems Daijisho would be given change: for its done marker (a new system runs it again). */
    fun daijishoKey(cardRoot: String): String = Integer.toHexString(
        daijishoPlatforms(cardRoot).first.map { it.second + "=" + it.third }.sorted().joinToString("|").hashCode())

    /**
     * Its Library tab (the topmost "Library": a Settings row says the same, Retroid Pocket Duo, 25 Nov), until the
     * library itself shows: its "+ Paths" button is on no other page.
     */
    private fun daijishoLibrary(): String? {
        val pkg = "com.magneticchen.daijishou"
        for (i in 1..40) {
            if (RunControl.stopRequested) return STOPPED
            if (TapHelper.screen(pkg).any { it.viewId.endsWith(":id/library_collection_wallpaper_view_platform_add_sync_trees_button") }) return null
            TapHelper.screen(pkg).filter { it.text.trim() == "Library" }.minByOrNull { it.bounds.top }
                ?.let { TapHelper.tapAt(it.bounds.exactCenterX(), it.bounds.exactCenterY()) }
            Thread.sleep(3_000)
        }
        return "its library page didn't open"
    }

    /**
     * Shows [name]'s page in the Library. Read by the title's own id: the strip below has "ATOMISWAVE" on it while another
     * platform is showing, and taking that for the title gave Atomiswave's games to 3DS (Retroid Pocket Duo, 25 Nov).
     * Tapping the platform that is already shown opens its game list instead (Konkr, 23 Nov), so only when another one is.
     */
    private fun daijishoAt(name: String, short: String): String? {
        val pkg = "com.magneticchen.daijishou"
        fun shown() = TapHelper.screen(pkg).any { it.viewId.contains("platform_title_") && it.text.trim() == name }
        fun label() = TapHelper.screen(pkg).firstOrNull { it.viewId.endsWith("list_item_library_collection_wallpaper_view_text_view") && it.text.trim().equals(short, true) }
        for (i in 1..4) {
            if (RunControl.stopRequested) return STOPPED
            if (shown()) return null
            val l = label()
            // In strip order, so each is ahead of the last (from the start if not). 60 platforms: many pages.
            if (l != null) TapHelper.tapAt(l.bounds.exactCenterX(), l.bounds.exactCenterY())
            else if (!name.equals(short, true)) runSteps(listOf(Step.PressFar(Regex.escape(short), onward = true)), pkg)
            else {
                TapHelper.scrollAllToStart(pkg, 40, strips = true)
                for (p in 1..30) { if (label() != null || !TapHelper.scrollForward(pkg)) break; Thread.sleep(400) }
                continue
            }
            val end = System.currentTimeMillis() + 6_000
            while (System.currentTimeMillis() < end && !shown()) Thread.sleep(300)
            if (shown()) { Thread.sleep(1_000); return null } // its page slides in
        }
        return "its $name page didn't open"
    }

    /** The systems whose box art can be put in Daijisho: name, short name, and the folder below the media folder. */
    fun daijishoArt(cardRoot: String, media: java.io.File): List<Triple<String, String, String>> =
        daijishoPlatforms(cardRoot).first.sortedBy { it.second }.mapNotNull { (name, short, folder) ->
            val key = ArtSystems.keyFor(folder) ?: return@mapNotNull null
            val sub = ArtSystems.mediaName(folder, key) + "/covers"
            if (java.io.File(media, sub).list()?.any { it.substringAfterLast('.').lowercase() in ArtFetcher.EXTENSIONS } == true) Triple(name, short, sub) else null
        }

    /** Daijisho's own "Import preview media", for each system's box art (mapped on the Retroid Pocket Duo, 26 Nov). */
    fun daijishoArtScript(cardRoot: String, media: java.io.File, progress: (Int, Int) -> Unit) = Script("Daijisho artwork", "com.magneticchen.daijishou", grantLabel = "Daijish") { _ ->
        val rel = media.absolutePath.removePrefix(java.io.File(cardRoot).absolutePath).trim('/').split('/').filter { it.isNotEmpty() }
        val todo = daijishoArt(cardRoot, media)
        if (rel.isEmpty() || todo.isEmpty()) emptyList() else listOf<Step>(
            Step.WaitFor("^(Library|Widgets|Apps|Settings)$", 60_000),
            Step.Pause(2_000),
            Step.Do { daijishoLibrary() },
            Step.ScrollToStart
        ) + todo.flatMapIndexed { i, (name, short, sub) ->
            listOf(
                Step.Do { progress(i + 1, todo.size); null },
                Step.Do { daijishoAt(name, short) },
                Step.PressId(":id/library_collection_wallpaper_view_platform_edit_button"),
                Step.WaitFor("^Edit the platform", 15_000),
                // Never the wrong one: its pages are told apart by this title.
                Step.Do { if (TapHelper.screen("com.magneticchen.daijishou").any { it.text.trim() == "Edit the platform ($name)" }) null else "another system's page opened" },
                Step.Seek("^Import preview media$", "\"Import preview media\" wasn't found", 25),
                Step.Press("Import preview media", exact = true, scroll = false),
                Step.WaitFor("^Import preview media for box art$", 10_000),
                Step.Press("Import preview media for box art", exact = true, scroll = false),
                Step.PickFolder(rel + sub.split('/')),
                Step.WaitFor("^Edit the platform|^Processing", 30_000),
                Step.Pause(2_500),
                // "Processing. Please wait." until it is done: over half a minute for 750 pictures.
                Step.WaitGone("^Processing", 1_200_000, why = "Daijisho was still importing after 20 minutes"),
                Step.WaitFor("^Edit the platform", 30_000),
                Step.Pause(1_500),
                Step.Press("Cancel", exact = true, scroll = false),
                Step.WaitGone("^Edit the platform", 15_000),
                Step.Pause(800)
            )
        }
    }

    /** Looks down a page a third of the screen at a time, in the right half: [Step.Seek] can go past a short row. */
    private fun seekGently(regex: String, pkg: String, why: String, times: Int = 10): String? {
        val m = MainScreen.size()
        for (i in 0..times) {
            if (RunControl.stopRequested) return STOPPED
            if (TapHelper.sees(regex, pkg)) return null
            MainScreen.input("swipe ${m.width * 6 / 10} ${m.height * 80 / 100} ${m.width * 6 / 10} ${m.height * 47 / 100} 700")
            Thread.sleep(900)
        }
        return why
    }

    /** RetroHrai's "External Folders" (settings read on the Retroid Pocket Duo, 26 Nov). [root]: the folder downloaded_media is in. */
    fun retroHraiArt(root: List<String>) = Script("RetroHrai artwork", "com.retrohrai.launcher", grantLabel = "RetroHrai") { _ ->
        listOf(
            // 72s (RP6 72r 4: its own setup stuck on "Step 3 of 4" in both runs, Connect waited for its library and went red):
            // its wizard showing = not set up yet: skipped with what to do.
            Step.WaitFor("^All Games$|^START$|Building your library|^Step [1-3] of 4|Set up RetroHrai!?", 60_000),
            Step.Do { if (TapHelper.sees("^Step [1-3] of 4|Set up RetroHrai!?", "com.retrohrai.launcher")) { lastSkipped = Build72cRules.RETROHRAI_NOT_SET_UP; NEXT } else null },
            Step.WaitGone("Building your library", 1_800_000),
            Step.WaitFor("^START$", 30_000),
            Step.Pause(1_500),
            Step.Press("START", exact = true, scroll = false),
            Step.WaitFor("^Settings$", 10_000),
            Step.Press("Scraping", exact = true),
            Step.WaitFor("^External Folders$", 10_000),
            Step.Press("External Folders", exact = true, scroll = false),
            Step.WaitFor("^External Media Root$", 10_000),
            Step.Pause(1_000),
            Step.Do {
                val app = "com.retrohrai.launcher"
                val same = TapHelper.screen(app).any { it.text.trim().matches(Regex("/tree/[^/]*:" + Regex.escape(root.joinToString("/")))) }
                val failed = TapHelper.sees("Scan failed", app)
                // It reads the pictures system by system, for minutes ("Scanning CPS2 (4/27)"); closed meanwhile, the rest has none (Duo, 26 Nov).
                // The page can't be read while it scans: its buttons come back when it is done.
                val read = listOf(Step.Pause(6_000), Step.WaitFor("^Rescan$|^Status: ", 3_600_000, why = "it was still reading the pictures after an hour"), Step.Pause(3_000))
                // "Scanning" at this point is left from a scan that was cut off: nothing is being read. Cancelling it clears the folder.
                fun cancelled() = if (!TapHelper.sees("^Cancel scan$", app)) null
                    else runSteps(listOf(Step.Press("Cancel scan", exact = true, scroll = false), Step.WaitFor("^Set Root Folder$|^Change$", 30_000), Step.Pause(1_000)), app)
                seekGently("^Cancel scan$|^Change$|^Set Root Folder$", app, "its folder button wasn't found")
                    ?: cancelled()
                    ?: seekGently("^Change$|^Set Root Folder$", app, "its folder button wasn't found")
                    ?: runSteps(if (same && !failed && TapHelper.sees("^Change$", app))
                            listOf(Step.Do { seekGently("^Rescan$", app, "its Rescan button wasn't found", 2) }, Step.Press("Rescan", exact = true, scroll = false)) + read
                        else listOf(Step.Press("Change|Set Root Folder", exact = true, scroll = false), Step.PickFolder(root)) + read, app)
                    ?: if (TapHelper.sees("Scan failed", app)) "it couldn't read that folder" else null
            }
        )
    }

    /**
     * Build 72c F2 (AUTOMATION_QUEUE.md "F2 Cocoon media folder", proven by hand on 3.11, Rotate; maps/rip.moth.cocoonshell/
     * crawl-3.11-rotate-f2): Cocoon's own ES-DE link. Start > Cocoon Settings (at 720 px it opens inside Personalization: one B
     * shows the list) > Library & data > ES-DE Integration > ES-DE Folder > Android's picker: the artwork ROOT (the folder that
     * holds downloaded_media) > USE THIS FOLDER > ALLOW > Save & Resync. Proof: "Synced! N ES-DE images linked" with N > 0 (and the
     * card's Cocoon/cocoon-database-log.txt "apply-game-scrape-batch ... games=N", logged when readable). Every tap is a finger tap
     * after a fresh read. RGF installs 3.12: the words are matched as text, and what showed is logged if a step misses.
     * Never pressed: Unlink ES-DE, Clear Downloaded Media, Update.
     * next (official route, cocoon-shell.com/wiki/es-de-migration): [root] is the folder holding downloaded_media and gamelists
     * (Build72cRules.cocoonLinkFolder: ES-DE's own folder when the pictures are there, as in the 3.12 hand proof). The wiki's
     * "review platform matches" has no page in 3.11 or 3.12 (crawls 3.11-rotate-f2 39-45, 3.12-rotate 29-35): nothing to press.
     * "Who wins" is its "Prioritize ES-DE" switch (off: Cocoon's own scraped data wins, ES-DE fills the rest; a fresh Cocoon has
     * none, so ES-DE's pictures show, as proven): left as it is, since the switch reports no on/off state to read. Runs only with
     * manifest "artLinkAuto" on Cocoon.
     */
    fun cocoonArt(root: java.io.File) = Script("Cocoon artwork", COCOON, grantLabel = "Cocoon") { pad ->
        // Every word is matched ignoring case: 3.12 says "Cocoon settings", "ES-DE linking" (the row), "ES-DE integration" (the
        // box), "ES-DE folder", "Save & resync" (AUTOMATION_QUEUE.md Cocoon-3.12 F2; maps/rip.moth.cocoonshell/crawl-3.12-rotate).
        val dlg = "(?i)^ES-DE integration$"
        val row = "(?i)^ES-DE (Integration|linking)$"
        cocoonLinkedBefore = null; cocoonAlreadyLinked = null
        listOf(
            Step.Pause(4_000),
            Step.IfShown("^Allow Cocoon to install apps$", listOf(Step.Do { pageTap(COCOON, "^Later$", "^Allow Cocoon to install apps$") }, Step.Pause(1_500))),
            // 72v (REVIEW_FABLE_29NOV_FLIP2 5): its "Enhanced device access" box, if shown, is answered Keep disabled.
            Step.IfShown("^Enhanced device access$", listOf(Step.Do { pageTap(COCOON, "^Keep disabled$", "^Enhanced device access$") }, Step.Pause(1_500))),
            Step.Do { MainScreen.input("keyevent 108"); null }, // Start: its menu
            // 3.12 at 720 px: "Cocoon settings" is below the fold of the menu (Apps, Manage presets, New, Sort, Search, Edit grid...).
            Step.WaitFor("(?i)^(Cocoon settings|Apps|Manage presets|Edit grid)$", 8_000, why = "its Start menu didn't open"),
            Step.Seek("(?i)^Cocoon settings$", "its Start menu didn't show Cocoon settings"),
            Step.Do { pageTap(COCOON, "(?i)^Cocoon settings$", "(?i)^Cocoon settings$") }, Step.Pause(2_000),
            Step.IfNotShown("^Library & data$", listOf(Step.Do { MainScreen.input("keyevent 97"); null }, Step.Pause(1_500))), // B: the list (3.11)
            Step.WaitFor("^Library & data$", 8_000, why = "its settings list didn't show Library & data"),
            Step.Do { pageTap(COCOON, "^Library & data$", "^Library & data$") }, Step.Pause(1_500),
            Step.Seek(row, "its Library & data page has no ES-DE linking row"),
            Step.Do { pageTap(COCOON, row, row) },
            Step.WaitFor("(?i)^ES-DE folder$", 8_000, why = "its ES-DE integration box didn't open"),
            // 72w (Flip 2 gate 72v): what its box shows before the pick. Already this folder: a resync may have nothing new to apply
            // (no "Synced!", no scrape batch), which [cocoonArtAwait] then takes as connected when no error shows.
            Step.Do {
                TapHelper.freshen(); Thread.sleep(800)
                val texts = TapHelper.screen(COCOON).map { it.text.trim() }.filter { it.isNotEmpty() }
                cocoonLinkedBefore = if (Build72cRules.cocoonShowsFolder(texts, root.name)) root.name else null
                android.util.Log.i(TAG, "Cocoon ES-DE box before the pick: " + texts.joinToString(" | ").take(400))
                cocoonLinkedBefore?.let { note("Cocoon: its ES-DE Integration shows $it already (picked again, then Save & resync)", problem = false) }
                null
            },
            Step.IfNotShown("^Folder selected: " + Regex.escape(root.name) + "$", listOf(
                Step.Do { pageTapLast(COCOON, "(?i)^ES-DE folder$", dlg) }, // the row (the box's own heading has the same words above it)
                Step.PickFolder(RomFolders.relPath(root), RomFolders.rootOf(root)),
                Step.Do { allowedThen("^Folder selected: |$dlg", COCOON) },
                Step.Pause(1_500)
            )),
            Step.Seek("(?i)^Save & resync$", "its ES-DE integration box has no Save & resync"),
            // next (Rotate 72n: pressed 1.3 s after the Seek's swipe, the row on the 720 px screen's bottom edge, and nothing
            // synced): the row is brought up from the edge and the list left to settle before a fresh read and the press.
            Step.Do { cocoonResyncPress(dlg) },
            // Build 72n (Rotate 72m: batches applied up to games=3898 at 22:39:51, "Synced!" never read): its database log is the proof.
            Step.Do { cocoonArtAwait(pad.cardRoot) },
            Step.Do { pageTap(COCOON, "^Close$", dlg); null }
        )
    }

    private const val COCOON = "rip.moth.cocoonshell"

    /** When the ROM folder was picked (its log's time format), for [cocoonAwaitImport]. */
    @Volatile private var cocoonPickAt = ""

    /**
     * Build 72m (Cocoon-72l): Cocoon's game import, waited for in front (up to 10 minutes; "N games imported" moving is
     * progress). Done when "Imported N games!" shows. If its page was replaced (the "No directory selected" page is back), its own
     * files say whether the import finished after the pick (card Cocoon/cocoon-database-log.txt "mutation.complete
     * operation=commit-initial-scan"): then the ROM folder is picked again in front ("Imported 0 games!", proven) for its Continue.
     */
    private fun cocoonAwaitImport(roms: java.io.File): String? {
        val card = lastPad?.cardRoot.orEmpty()
        val end = System.currentTimeMillis() + 600_000L
        var last = ""; var moved = System.currentTimeMillis()
        while (System.currentTimeMillis() < end) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            val texts = TapHelper.screen(COCOON).map { it.text.trim() }
            if (texts.any { Build72cRules.cocoonImported(it) != null }) return null
            val db = try { java.io.File(AppHome.dir(card, "Cocoon"), "cocoon-database-log.txt").takeIf { it.isFile }?.readText().orEmpty() } catch (_: Exception) { "" }
            val done = Build72cRules.cocoonInitialScanDone(db, cocoonPickAt)
            if (done != null && texts.any { it.contains("No directory selected") }) {
                note("Cocoon: its import finished ($done games, cocoon-database-log.txt), but its page was replaced: the ROM folder is picked again for its Continue", problem = false)
                return runSteps(listOf(Step.WaitFor("^Select directory$", 10_000), Step.Pause(800), Step.Do { tapLabel("^Select directory$", COCOON) },
                    Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms))), COCOON)
            }
            val sig = texts.joinToString("|")
            if (sig != last) { last = sig; moved = System.currentTimeMillis() }
            if (done == null && System.currentTimeMillis() - moved > 4 * 60_000L) return "its game import stopped moving for 4 minutes"
            Thread.sleep(3_000)
        }
        return "it didn't finish importing the games in 10 minutes"
    }

    /**
     * Build 72l (Cocoon 3.12 proof, Rotate): its import page's "Imported N games!" and the card's Cocoon/scan_debug.log with a
     * "Root URI ... / Found N platform dirs" written during this run. Read = checked; a miss is an info line (not checked).
     */
    private fun cocoonImportProof(cardRoot: String): String? {
        TapHelper.freshen()
        val games = TapHelper.screen(COCOON).firstNotNullOfOrNull { Build72cRules.cocoonImported(it.text) }
        val log = java.io.File(AppHome.dir(cardRoot, "Cocoon"), "scan_debug.log")
        val fresh = try { log.isFile && System.currentTimeMillis() - log.lastModified() < 30 * 60_000L } catch (_: Exception) { false }
        val scan = if (fresh) try { Build72cRules.cocoonScanLog(log.readText()) } catch (_: Exception) { null } else null
        if (games != null && games > 0 && scan != null) {
            note("Cocoon: Imported $games games! (its scan_debug.log: ${scan.second} platform dirs in ${scan.first})", problem = false)
            proven += COCOON
        } else note("Cocoon: " + (if (games != null) "imported $games games" else "its import line wasn't read") +
            (if (scan == null) "; its scan_debug.log wasn't written now, so it isn't checked" else ""), problem = false)
        return null
    }

    /**
     * 76y44 (Konkr Pocket Block, 960 px wide): Joey64's settings tab row (Appearance ... RetroAchievements) is wider than the screen
     * and only the tabs in view are on the accessibility tree. Swipes the row right to left until [regex] shows (up to 6 swipes).
     */
    private fun joeyTabInView(regex: String): String? {
        val tabs = Regex("^(Appearance|Video|Emulation|Audio|On screen|Saves|Library|RetroAchievements|Controls)$")
        for (i in 0 until 7) {
            TapHelper.freshen()
            if (TapHelper.sees(regex, JOEY64)) return null
            if (i == 6) break
            val items = TapHelper.screen(JOEY64)
            // The sub-tab row sits below the top bar (Library, Netplay, Controls, Settings): the row holding "Appearance" or "Audio".
            val anchor = items.firstOrNull { Regex("^(Appearance|Video|Emulation|Audio|On screen|Saves)$").matches(it.text.trim()) } ?: return "its settings tabs weren't on screen"
            val row = items.filter { tabs.matches(it.text.trim()) && kotlin.math.abs(it.bounds.centerY() - anchor.bounds.centerY()) < 20 }
            val y = anchor.bounds.centerY()
            val from = (row.maxOfOrNull { it.bounds.right } ?: anchor.bounds.right) - 10
            val to = (row.minOfOrNull { it.bounds.left } ?: anchor.bounds.left) + 10
            MainScreen.input("swipe $from $y $to $y 400"); Thread.sleep(900)
        }
        return "its \"RetroAchievements\" settings tab didn't come into view"
    }

    /** Like [pageTap], but the LOWEST element matching [regex] (a row under a heading with the same words). */
    private fun pageTapLast(pkg: String, regex: String, page: String): String? = pageTapLastOnce(pkg, regex, page)?.let { if (boxCheck(pkg)) pageTapLastOnce(pkg, regex, page) else it }
    private fun pageTapLastOnce(pkg: String, regex: String, page: String): String? {
        TapHelper.freshen()
        if (!TapHelper.sees(page, pkg)) return "its page \"$page\" wasn't showing, so nothing was pressed"
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val hit = TapHelper.screen(pkg).filter { re.containsMatchIn(it.text.trim()) }.maxByOrNull { it.bounds.top } ?: return "couldn't find \"$regex\""
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        Thread.sleep(1_000)
        return null
    }

    /** When Save & resync was pressed (Cocoon's log time format). */
    @Volatile private var cocoonResyncAt = ""

    /**
     * Build 72n: after Save & resync, "Synced! N ES-DE images linked" on screen, or Cocoon's own file proof: card
     * Cocoon/cocoon-database-log.txt "mutation.complete operation=apply-game-scrape-batch ... games=N" written after the press,
     * read once the batches have stopped growing for 15 s (up to 3 minutes).
     */
    /**
     * next: Save & resync, pressed only on a settled list with the row clear of the screen's bottom edge (Rotate 72n: on the
     * 720 px edge, 1.3 s after a swipe, nothing synced). Records the press time for [cocoonArtAwait].
     */
    private fun cocoonResyncPress(dlg: String): String? {
        val re = Regex("(?i)^Save & resync$")
        val h = MainScreen.size().height
        TapHelper.freshen()
        val row = TapHelper.screen(COCOON).firstOrNull { re.matches(it.text.trim()) }
        if (row != null && Build72cRules.nearBottomEdge(row.bounds.bottom, h)) { TapHelper.swipeUp(COCOON); Thread.sleep(400) }
        Thread.sleep(1_500) // the list settles (no fling left) before the read that is pressed
        cocoonResyncAt = Build72cRules.logStamp(System.currentTimeMillis())
        cocoonResyncPresses = 1
        return pageTap(COCOON, "(?i)^Save & resync$", dlg)
    }

    @Volatile private var cocoonResyncPresses = 0

    /** 72w: the folder Cocoon's ES-DE box showed before the pick when it was the one being linked, else null. */
    @Volatile private var cocoonLinkedBefore: String? = null

    /** 72w: set when Connect took "already linked to this folder, no error" as connected (the result line says so). */
    @Volatile var cocoonAlreadyLinked: String? = null

    private fun cocoonArtAwait(cardRoot: String): String? {
        val log = java.io.File(AppHome.dir(cardRoot, "Cocoon"), "cocoon-database-log.txt")
        val end = System.currentTimeMillis() + 180_000L
        val pressed = System.currentTimeMillis()
        var lastCount = -1; var quietSince = System.currentTimeMillis()
        while (System.currentTimeMillis() < end) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            if (TapHelper.screen(COCOON).any { Build72cRules.cocoonSynced(it.text) != null }) return cocoonArtProof(cardRoot)
            val (batches, games) = try { Build72cRules.cocoonScrapeSince(log.readText(), cocoonResyncAt) } catch (_: Exception) { 0 to 0 }
            // next: nothing at all 25 s after the press (no "Synced!", no batch): the press is taken as lost and made once more.
            if (Build72cRules.resyncLost(batches, System.currentTimeMillis() - pressed, cocoonResyncPresses)) {
                note("Cocoon: nothing happened 25 s after Save & resync, so it was pressed once more", problem = false)
                cocoonResyncPress("(?i)^ES-DE integration$"); cocoonResyncPresses = 2
            }
            if (batches != lastCount) { lastCount = batches; quietSince = System.currentTimeMillis() }
            if (batches > 0 && games > 0 && Build72cRules.batchesSettled(quietSince, System.currentTimeMillis())) {
                note("Cocoon: ES-DE linked: $games games refreshed in $batches batches after Save & resync (cocoon-database-log.txt)", problem = false)
                return null
            }
            // 72w (Flip 2 gate 72v): linked to this same folder before, and still nothing 60 s after the press with no error on
            // its screen: nothing new to apply, so it is connected. A first link still needs "Synced!" or a scrape batch.
            val linked = cocoonLinkedBefore
            if (Build72cRules.cocoonAlreadyLinkedOk(linked != null, batches, System.currentTimeMillis() - pressed,
                    Build72cRules.cocoonErrorShown(TapHelper.screen(COCOON).map { it.text }))) {
                note("Cocoon: it was linked to $linked already; Save & resync showed no error and had nothing new to apply", problem = false)
                cocoonAlreadyLinked = linked
                return null
            }
            Thread.sleep(2_000)
        }
        return "Cocoon didn't say it synced the pictures (no \"Synced!\" and no scrape batch in its database log after Save & resync)"
    }

    private fun cocoonArtProof(cardRoot: String): String? {
        TapHelper.freshen()
        val n = TapHelper.screen(COCOON).firstNotNullOfOrNull { Build72cRules.cocoonSynced(it.text) } ?: return "Cocoon didn't say how many pictures it linked"
        if (n <= 0) return "Cocoon linked 0 pictures from the artwork folder"
        val games = try { Build72cRules.cocoonScrapeGames(java.io.File(AppHome.dir(cardRoot, "Cocoon"), "cocoon-database-log.txt").readText()) } catch (_: Exception) { null }
        note("Cocoon: Synced! $n ES-DE images linked" + (games?.let { ", $it games refreshed (cocoon-database-log.txt)" } ?: ""), problem = false)
        return null
    }

    /**
     * Build 72c route #2 (F1, AUTOMATION_QUEUE.md "iiSU artwork link", proven by hand on the Classic from pm clear;
     * maps/com.iisulauncher/media-0.1.6.1-classic, IISU_MEDIA_LINK_0.1.6.1_classic.md). iiSU's own "media folder" takes the folder but
     * shows no art; its ES-DE link does, once the artwork folder holds gamelists (written by the Artwork step): Start > the gear
     * "iiSU Settings" > Library > Sources > ES-DE Metadata > Link ES-DE folder (twice: a sub-page, then the picker) > the artwork
     * ROOT (the folder holding downloaded_media and gamelists) > ALLOW > B > Reload ES-DE folder. Every step a finger tap on the
     * row's words after a fresh read (focus isn't in the dump, so keys aren't counted). Never "Clear all downloaded media" or
     * "Unlink ES-DE folder". Re-run: already "Linked: .../<root>" = Reload only. Proof: "ES-DE Fully Linked" or "Synced N/M ROMs"
     * with N > 0. [root]: the artwork root's path on the card, folder by folder.
     */
    fun iisuArt(root: java.io.File) = Script("iiSU artwork", IISU, grantLabel = "iiSU") { _ ->
        val linked = Build72cRules.iisuLinkedRegex(root.name) // the status has a line break after the path
        listOf(
            Step.WaitFor("All Set$|^Retroachievements$|^Home$", 30_000, why = "iiSU isn't set up yet (set it up first, then connect it)"),
            Step.IfShown("All Set$", listOf(Step.Do { MainScreen.input("keyevent 103"); null }, Step.Pause(3_000))), // Enter iiSU
            Step.WaitFor("^Retroachievements$|^Home$", 15_000),
            Step.Do { MainScreen.input("keyevent 108"); null }, // Start: its menu
            Step.WaitFor("^Customize$|^Widgets$", 8_000, why = "its menu didn't open"),
            Step.Do { tapLabel("^iiSU Settings$", IISU) }, Step.WaitFor("^Find a setting$", 8_000),
            Step.Do { tapLabel("^Library$", IISU) }, Step.WaitFor("^Sources$", 5_000),
            Step.Do { tapLabel("^Sources$", IISU) }, Step.WaitFor("^ES-DE Metadata$", 5_000),
            Step.Do { tapLabel("^ES-DE Metadata$", IISU) }, Step.WaitFor("^Reload ES-DE folder$", 5_000),
            Step.IfNotShown(linked, listOf(
                Step.Do { tapLabel("^Link ES-DE folder$", IISU) }, Step.Pause(2_000), // a sub-page with one row of the same name
                Step.Do { tapLabel("^Link ES-DE folder$|^Re-link ES-DE folder$", IISU) }, // Android's picker (opens where the last pick was)
                Step.PickFolder(RomFolders.relPath(root), RomFolders.rootOf(root)),
                Step.Do { allowedThen("^Re-link ES-DE folder$|^Unlink ES-DE folder$", IISU) },
                Step.Do { MainScreen.input("keyevent 97"); null }, Step.Pause(2_000) // B: back to ES-DE Metadata
            )),
            Step.WaitFor("^Reload ES-DE folder$", 8_000),
            Step.Do { tapLabel("^Reload ES-DE folder$", IISU) },
            Step.WaitFor("Fully Linked|Synced \\d+/\\d+ ROMs|No ES-DE gamelists found", 240_000, why = "iiSU didn't read the artwork folder"), // 72v: its pre-cache can take minutes
            Step.Do { iisuArtProof() }
        )
    }

    /** "ES-DE Fully Linked" or "Synced N/M ROMs from ES-DE" (N > 0); "No ES-DE gamelists found" = the gamelists are missing. */
    private fun iisuArtProof(): String? {
        TapHelper.freshen()
        val t = TapHelper.screen(IISU).map { it.text.trim() }
        return when (val r = Build72cRules.iisuArtStatus(t)) {
            null -> "iiSU didn't say whether it read the artwork folder"
            "" -> "iiSU found no gamelists in the artwork folder (get the pictures again on the Artwork page, then connect it)"
            else -> { note("iiSU: $r", problem = false); null }
        }
    }

    /** NeoStation's Settings, Directories, ES-DE Import. [root]: the ES-DE-like folder (gamelists, downloaded_media). */
    fun neoStationArt(root: List<String>) = Script("NeoStation artwork", "com.neogamelab.neostation", grantLabel = "NeoStation") { pad ->
        val pkg = "com.neogamelab.neostation"
        val path = pad.cardRoot.trimEnd('/') + "/" + root.joinToString("/")
        fun set() = TapHelper.screen(pkg).any { it.text.contains("Select ES-DE Folder") && it.text.trim().endsWith(path) }
        listOf(
            Step.WaitFor("^Search$|^Options$|^Enter$|UPDATE NOW", 600_000),
            Step.IfShown("^UPDATE NOW$", listOf(Step.PressLast("LATER"), Step.Pause(2_000))),
            Step.Pause(2_000),
            // Settings is the last tab. Its tabs have no names: they are the row of unnamed squares, side by side, at the top.
            Step.Do {
                fun tabs() = TapHelper.screen(pkg).filter { it.clickable && it.text.isBlank() && it.bounds.width() > 10 && it.bounds.top < MainScreen.size().height / 6 }.distinctBy { it.bounds }
                fun last(): android.graphics.Rect? {
                    val all = tabs().map { it.bounds }
                    var best = emptyList<android.graphics.Rect>()
                    for (s in all) {
                        val row = mutableListOf(s)
                        while (true) row += all.firstOrNull { n -> n !in row && n.left == row.last().right && n.top == row.last().top && n.width() == s.width() } ?: break
                        if (row.size > best.size) best = row
                    }
                    return best.lastOrNull().takeIf { best.size >= 5 }
                }
                var ok = false
                for (i in 1..5) {
                    if (TapHelper.sees("^Directories$", pkg)) { ok = true; break }
                    last()?.let { TapHelper.tapAt(it.exactCenterX(), it.exactCenterY()) }
                    Thread.sleep(2_500)
                }
                if (ok || TapHelper.sees("^Directories$", pkg)) null else "its settings didn't open"
            },
            Step.Press("Directories", exact = true, scroll = false),
            Step.Pause(1_500),
            Step.Do { seekGently("Select ES-DE Folder", pkg, "its ES-DE Import wasn't found") },
            Step.Do {
                if (set()) null else runSteps(listOf(Step.PressLast("Select ES-DE Folder"), Step.PickFolder(root), Step.Pause(4_000)), pkg)
            },
            Step.Do { seekGently("Import from ES-DE", pkg, "its import button wasn't found") },
            Step.Pause(1_000),
            // Choosing the folder can start it by itself: its button then shows how far it is.
            Step.Try(listOf(Step.PressLast("Import from ES-DE"))),
            Step.Pause(60_000)
        )
    }

    /** How many system folders Daijisho is given (platforms that share a folder count once). */
    fun daijishoCount(cardRoot: String): Int = daijishoPlatforms(cardRoot).first.distinctBy { it.third.lowercase() }.size

    /**
     * Daijisho (closed source; mapped on the Flip 2, 23 Nov). Settings > Library > Download
     * platforms: tick every platform the card has games for (one pass down the list), Import.
     * Then in the Library, per platform: its short name in the strip, "+ Paths", ADD MORE, the
     * system picker on the card folder, SYNC. Players (emulators) come from Daijisho's own
     * platform files: the first installed one is used.
     */
    val DAIJISHO_SETUP = Script("Daijisho setup", "com.magneticchen.daijishou", grantLabel = "Daijish",
        skip = { pad ->
            if (RomFolders.romsRoot(pad.cardRoot) == null) NO_ROMS
            else if (daijishoPlatforms(pad.cardRoot).first.isEmpty()) GamesFolder.emptyLine("your", RomFolders.romsRoot(pad.cardRoot)?.absolutePath ?: pad.cardRoot) + " (no system folder has a game in it yet)" else null
        }) { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        val (have, empty) = daijishoPlatforms(pad.cardRoot)
        if (have.isNotEmpty() && empty.isNotEmpty())
            note(Build72cRules.daijishoEmpty(empty), problem = false) // build 72c F4: one line for every system without games (72d: 18 lines)
        if (roms == null || have.isEmpty()) emptyList() else listOf(
            // First launch is slow and opens on Widgets; any of its tabs means it is up.
            Step.WaitFor("^(Library|Widgets|Apps|Settings)$", 60_000),
            Step.Pause(2_000),
            Step.Press("Settings", scroll = false),
            Step.WaitFor("Download platforms|Platforms, players", 10_000),
            Step.IfNotShown("Download platforms", listOf(Step.Press("Platforms, players.*", scroll = false))),
            Step.Pause(1_000),
            Step.ScrollToStart, // it reopens a settings page where it was left, maybe scrolled down
            Step.WaitFor("Download platforms", 10_000),
            Step.Press("Download platforms", scroll = false),
            Step.WaitFor("3DO", 30_000)
        ) + have.map { (name, _, _) ->
            // Rows read "⬇️ Name" until imported, then "✅ Name": tick only new ones (re-importing asks "Replace platform?").
            Step.Tick("(?!✅)\\S{1,3} " + Regex.escape(name), "Daijisho: " + name, done = "✅\\S{0,2} " + Regex.escape(name))
        } + listOf(
            Step.Press("IMPORT", scroll = false),
            // The box says "Importing..." while it downloads each platform (Retroid Pocket Duo: left too early, the library was empty).
            Step.Pause(1_500),
            Step.WaitGone("Select platforms.*|^Importing.*", 600_000, why = "its platforms didn't finish downloading"),
            Step.Pause(3_000),
            Step.WaitFor("^Library$", 60_000),
            Step.Do { daijishoLibrary() },
            // Build 72 (BUILD72_SPEC 4): no "Add a platform" text in 1.5.0 (maps/com.magneticchen.daijishou/crawl-1.5.0-rotate); wait removed.
            Step.Pause(2_000),
            Step.ScrollToStart
        ) + have.sortedBy { it.second }.let { list -> list.mapIndexed { i, p -> i to p } }.flatMap { (i, p) ->
            val (name, short, _) = p
            val system = DAIJISHO_PLATFORMS.first { it.first == name }.third
            listOf(
                // All five runs: 7-17 min here with a silent log. Daijishō (closed source) takes its paths one platform at a time
                // through Android's picker; no one-root route is known in it, so each platform gets a progress line.
                Step.Do { onNote?.invoke("Daijishō: folder ${i + 1} of ${have.size} ($short)", false); null },
                Step.Do { daijishoAt(name, short) },
                Step.PressId(":id/library_collection_wallpaper_view_platform_add_sync_trees_button"),
                Step.WaitFor("Synchronization paths", 10_000)
            ) + daijishoDirs(pad.cardRoot, system).let { dirs ->
                // Already added (a re-run): just sync. Internal storage's paths read "primary:…".
                // 72s (Thor 72r 4): the whole path, anchored and case-exact ("(?!.*primary).*roms/xbox360$" matched
                // "/tree/primary:ROMs/Xbox360" through the case-blind screen read, so the card pick was skipped).
                val wanted = dirs.map { d -> Build72cRules.daijishoPathRegex(Build72cRules.treeIdOf(d.absolutePath)) }
                // 72r (Thor-72q: a stray Roms/roms path from a wrong pick was kept for Atari 7800): any other saved path is
                // clicked off first (its box says "Click to remove"), and the paths are read again after the picks.
                // 72x (owner, 29 Nov): add-only; other paths are left as they are and noted.
                // test 74o (D1): a listed path Daijishō has no permission for = no pick and no SYNC; FINISH and stop.
                listOf<Step>(Step.Do { daijishoDeadStop(short) }, Step.Do { daijishoNoteExtra(wanted, short); null }) + dirs.zip(wanted).map { (d, shown) ->
                Step.Do { if (daijishoPaths().any { Regex(shown).matches(it.text.trim()) }) null else runSteps(listOf(
                    Step.PressId("android:id/button3"),
                    pickIn(d),
                    Step.WaitFor("Synchronization paths", 20_000)
                ), DJ_PKG) }
            } + Step.Do { daijishoPathsCheck(wanted, short) } + Step.Do { daijishoDeadStop(short) } } + listOf(
                Step.PressId("android:id/button1"),
                Step.WaitGone("Synchronization paths", 30_000),
                Step.Pause(1_500)
            )
        }
    }

    private const val DJ_PKG = "com.magneticchen.daijishou"

    /** 72r: the paths Daijishō's "Synchronization paths" box lists now ("/tree/…" rows). */
    private fun daijishoPaths(): List<TapHelper.Item> { TapHelper.freshen()
        return TapHelper.screen(DJ_PKG).filter { it.viewId.endsWith(":id/list_item_theme_pack_choice_title") && it.text.trim().startsWith("/tree/") } }

    /** 72x (owner, 29 Nov; REVIEW_FABLE_29NOV_SHIPPLAN step 2): add-only. A path Daijishō already lists that isn't the games
     *  folder is left alone (removing one asks twice, and its second box deletes "associated items and data") and said once. */
    private fun daijishoNoteExtra(wanted: List<String>, short: String) {
        val ok = wanted.map { Regex(it) }
        daijishoPaths().map { it.text.trim() }.filter { Build72cRules.strayPath(it, ok) }
            .forEach { note("Daijishō: $short also lists $it (left as it is; your games folder is added beside it)", problem = false) }
    }

    /**
     * test 74o (D1; FLIP2_DAIJISHO_EDEN_DIAG.md): with the "Synchronization paths" box open, any listed path Daijishō holds no
     * folder permission for (dumpsys activity permissions, read fresh) means SYNC must not be pressed: Daijishō 1.5.0 retries a
     * denied folder about 500 times a second until it runs out of memory. The box is left with FINISH and the script stops with
     * what to do. Nothing is cleared or removed. Permissions unreadable (null) = unknown, carry on as before.
     */
    private fun daijishoDeadStop(short: String): String? {
        val listed = daijishoPaths().map { it.text.trim() }
        if (listed.isEmpty()) return null
        PostChecks.invalidate()
        val grants = PostChecks.treeGrantsOf(DJ_PKG) ?: return null
        val dead = Build72cRules.deadPaths(listed, grants)
        if (dead.isEmpty()) return null
        runSteps(listOf(Step.PressId("android:id/button2"), Step.WaitGone("Synchronization paths", 10_000)), DJ_PKG) // FINISH, never SYNC
        // Test 74r (D2a, owner 2 Dec: "if none of it is game saves then yes clear it first"): Daijishō is a launcher and keeps
        // no game saves, so its restored data is cleared once and its setup starts again from a fresh app.
        if (clearedThisRun.add(DJ_PKG)) {
            ShizukuShell.run("am force-stop $DJ_PKG")
            val r = ShizukuShell.run("pm clear $DJ_PKG")
            if (r.ok && r.text.contains("Success")) {
                note(Build72cRules.daijishoClearedLine(dead), problem = false)
                return RERUN
            }
        }
        return Build72cRules.daijishoDeadLine(short, dead)
    }

    /** 72r: after the picks, the box must list every wanted path and nothing else (read back). */
    private fun daijishoPathsCheck(wanted: List<String>, short: String): String? {
        val ok = wanted.map { Regex(it) }
        val now = daijishoPaths().map { it.text.trim() }
        ok.firstOrNull { r -> now.none { r.containsMatchIn(it) } }?.let { return "$short doesn't list its games folder after the pick" }
        return null
    }

    /**
     * RetroHrai (closed source; mapped from its screens on the Flip 2, 23 Nov, nothing decompiled).
     * Its 4-step wizard: Welcome; artwork folder (card RetroHrai); reuse another launcher's artwork
     * (skipped) and online artwork sources (skipped: TheGamesDB and IGDB are on without a login);
     * ROM folders it finds itself (each granted with the picker, which opens on that folder); then
     * "Choose detected systems" with the emulator already matched per system (Dolphin, ARMSX2,
     * Eden, Azahar, Flycast, melonDS, aPS3e, RetroArch...): Select all, Add selected.
     */
    /** RetroHrai pages after its artwork folder (a resumed wizard can open on one of them, P7). */
    private const val RETROHRAI_LATER = "Reuse existing artwork|found these frontends installed|Set up artwork sources|Your ROM folders"

    val RETROHRAI_SETUP = Script("RetroHrai setup", "com.retrohrai.launcher", grantLabel = "RetroHrai",
        cardFolders = listOf("RetroHrai")) { pad ->
        // 72s (Thor 72r 2): 72r's walk for every handheld broke RetroHrai everywhere (its rows tick only when the folder returned
        // is the one it asked for). The 72q route (Grant > Use this folder on its own guess, per detected row; 9 handhelds) is
        // back whenever the games root IS one of its detected rows; only when it isn't (Thor: Roms/roms) the route proven by
        // hand: Choose a different folder > the games root > Allow, then each row still reading "Needs access" removed.
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        val other = if (roms == null) null else listOf(
            Step.Press("^Choose a different folder$", exact = true, scroll = false),
            Step.Pause(3_000),
            Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
            Step.Do { allowedThen("Custom root|^These folders are ready|^Use these folders", "com.retrohrai.launcher") },
            Step.Pause(2_000),
            Step.Do { retrohraiDropNeedsAccess() }
        )
        val grant = listOf(
            // The button names the folder ("Grant access to ROMs"); the page text also starts "Grant access to each…".
            Step.IfShown("^Grant access to (?!each |this ).*", listOf(
                Step.Press("Grant access to (?!each |this ).*", exact = true, scroll = false),
                Step.Pause(3_000), // the picker opens on that folder
                Step.Press("Use this folder", inPkg = PICKER, scroll = false),
                Step.Pause(3_000)
            ))
        )
        // Build 71 (RUN70 M11): its library (Flip 2: "All Games | Favorites …") means it is already set up: end there.
        val lib = "^All Games$|^Collections$|^Favorites$"
        listOf(
            // Build 72c P7 (Rotate 72b run 2): RetroHrai reopens on the step where it was left ("Step 2 of 4 — Artwork"): accepted too.
            Step.WaitFor("Set up RetroHrai!?|^Step [2-4] of 4|" + lib, 20_000),
            Step.Pause(1_000),
            // 72q (RG557 72o run 2: "Library scan 31 of 42"): run 1 closed it mid-scan; it resumes its Step 4 scan at every start
            // (42 systems / 7,017 games in about 15 s): waited out to its library, said plainly, not red.
            Step.IfShown("^Step 4 of 4|Building your library", RETROHRAI_SCAN + Step.Do { note("RetroHrai: it finished its library scan", problem = false); null }),
            Step.IfShown(lib, listOf(Step.Do { note("RetroHrai: already set up (its library shows)", problem = false); null }))
        ) + listOf(Step.IfNotShown(lib, (listOf(
            // Newer builds (RG557, test 57): "Step 1 of 4 — Welcome … Let's set up RetroHrai!" with the button "Set up
            // RetroHrai!"; one press left it there. Pressed until the folder page (or a later one) shows. A resumed wizard
            // (Step 2-4, P7) skips this and carries on from its step: each later page below is handled only if it shows.
            Step.IfShown("Set up RetroHrai!?", listOf(
                Step.Pause(1_000),
                Step.Do { pressOnTo("com.retrohrai.launcher", "Set up RetroHrai!?", "Choose artwork folder|Grant access to|Reuse existing artwork|Set up artwork sources|^Step [2-4] of 4", "RetroHrai welcome page") }
            )),
            // It finds the card RetroHrai folder Golden Card made ("Grant access to this folder": the picker
            // opens on it), else it asks to choose one.
            Step.WaitFor("Choose (an )?artwork folder|Grant access to this folder|" + RETROHRAI_LATER, 10_000),
            Step.IfShown("Grant access to this folder", listOf(
                Step.Press("Grant access to this folder", exact = true, scroll = false),
                Step.Pause(3_000),
                Step.Press("Use this folder", inPkg = PICKER, scroll = false)
            )),
            Step.IfShown("Choose artwork folder", listOf(
                Step.Press("Choose artwork folder", exact = true, scroll = false),
                Step.PickFolder(AppHome.rel(pad.cardRoot, "RetroHrai"))
            )),
            // Run 69 (fix 15): on a 960x720 screen (Konkr) the "Reuse existing artwork" heading is off screen; the page's
            // "found these frontends installed" line is read as that page too.
            Step.WaitFor("Reuse existing artwork|found these frontends installed|Set up artwork sources|Your ROM folders", 15_000),
            Step.Pause(3_000), // its "Assets folder set up" toast covers the Skip button for a moment
            Step.IfShown("Reuse existing artwork|found these frontends installed", listOf(Step.Press("Skip", exact = true, scroll = false), Step.Pause(2_000))),
            Step.WaitFor("Set up artwork sources|Your ROM folders", 10_000),
            Step.IfNotShown("Your ROM folders", listOf(Step.Press("Skip", exact = true, scroll = false))),
            Step.WaitFor("Your ROM folders", 15_000)
        ) + listOf(Step.Do {
            val rows = TapHelper.screen("com.retrohrai.launcher").map { it.text.trim() }.filter { it.startsWith("/storage/") }
            if (other == null || Build72cRules.retrohraiRootDetected(rows, roms!!.absolutePath)) runSteps(grant + grant + grant, "com.retrohrai.launcher")
            else { note("RetroHrai: its detected folders (" + rows.joinToString() + ") aren't the games folder " + roms.absolutePath + ": chose it instead", problem = false)
                runSteps(other, "com.retrohrai.launcher") }
        }) + listOf(
            Step.WaitFor("Use these folders.*", 15_000),
            Step.Press("Use these folders.*", exact = true, scroll = false),
            // A full card takes a while to look through (over a minute for 14,000 files).
            Step.WaitFor("Choose detected systems", 900_000),
            Step.IfShown("^Select all$", listOf(Step.Press("Select all", exact = true, scroll = false), Step.Pause(1_500))),
            Step.Press("Add selected.*", exact = true, scroll = false),
            Step.WaitGone("Choose detected systems", 60_000),
            Step.Pause(2_000),
            // It then reads every game; closed meanwhile, it starts again the next time it is opened (Duo, 26 Nov).
            // 72q (RG557 72o run 1: the WaitGone returned after 6 ms, before the scan page was up, and the run closed it
            // mid-scan): its scan page is waited for first, then waited out, then its library is the proof.
        ) + RETROHRAI_SCAN_PARKED + listOf(Step.Pause(2_000)))))
    }

    /** 72s (Thor 72r 2, rh9-rh11): every row still reading "Needs access" removed by its X ("Remove folder" on its line). */
    private fun retrohraiDropNeedsAccess(): String? {
        val pkg = "com.retrohrai.launcher"
        for (i in 1..6) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            val items = TapHelper.screen(pkg)
            val needs = items.firstOrNull { it.text.trim() == "Needs access" } ?: return null
            val x = items.firstOrNull { it.text.trim() == "Remove folder" && it.bounds.top <= needs.bounds.centerY() && it.bounds.bottom >= needs.bounds.centerY() }
                ?: return "couldn't find the X of a folder that still needs access"
            TapHelper.tapAt(x.bounds.exactCenterX(), x.bounds.exactCenterY())
            Thread.sleep(1_500)
        }
        return null
    }

    /** RetroHrai's Step 4 library scan: its page up, then gone (30 min cap; moving text = progress), then "All Games". */
    private val RETROHRAI_SCAN = listOf(
        Step.WaitFor("Building your library|^All Games$", 20_000, optional = true),
        Step.WaitGone("Building your library", 1_800_000),
        Step.WaitFor("^All Games$", 60_000, why = "its library didn't show after its scan")
    )

    /**
     * 76x1 (fast mode A1, owner 7 Dec 2026): Moto G57 run 6 Dec, RetroHrai's library scan held the whole run for 5 min 35 s.
     * Its scan page shows moving progress ("Scanning Xbox 360 - system 31 of 42", 29 Nov log), so it is left running
     * (Step.Park) while the other apps are set up, and looked at again later; its library is still the proof.
     */
    private val RETROHRAI_SCAN_PARKED = listOf(
        Step.WaitFor("Building your library|^All Games$", 20_000, optional = true),
        Step.Park("^All Games$", "library scan"),
        Step.WaitFor("^All Games$", 60_000, why = "its library didn't show after its scan")
    )

    /**
     * NeoStation (open source, Flutter: no accessibility tree, so controller presses). Its 8-step
     * wizard, read from lib/widgets/setup_wizard.dart and run on the Flip 2, 23 Nov:
     * Welcome (A), Language (A), Data folder (A, default), Permissions (skipped by itself once
     * all-files access is granted, which Set Up does), ROM folder (A opens the picker: card Roms),
     * scan (A once finished), ES-DE import (X skips), System Art Pack (A downloads the
     * recommended pack, then setup finishes by itself). It recognises every Roms/<system> folder.
     */
    val NEOSTATION_SETUP = Script("NeoStation setup", "com.neogamelab.neostation", grantLabel = "NeoStation",
        skip = { if (RomFolders.romsRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        // Pressed by name (its Flutter screens are readable to the tap helper): works with any
        // controller layout, and each page is checked first, so a half-done wizard carries on.
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        val esde = esdeDataDir(pad.cardRoot)?.takeIf { java.io.File(it, "gamelists").isDirectory }
            // No ES-DE: pictures from the Artwork page, in a folder laid out like it.
            ?: ArtFolder.existing(java.io.File(pad.cardRoot))
        if (roms == null) emptyList() else listOf(
            Step.WaitFor("Start setup|Choose your language|User Data Location|Screen Return Access|Select ROM Folder|Scanning ROMs|Scan complete|Import from ES-DE|System Art Pack|UPDATE NOW|^Search$", 25_000),
            // An update offer ("Systems Update Available", its list of systems): No, as everywhere (owner, 17 Dec).
            Step.IfShown("^UPDATE NOW$", listOf(Step.PressLast("LATER"), Step.Pause(2_000))),
            Step.IfShown("^Start setup$", listOf(Step.Press("Start setup", scroll = false), Step.Pause(2_000))),
            Step.IfShown("Choose your language", listOf(Step.PressLast("Next"), Step.Pause(2_000))),
            Step.IfShown("User Data Location", listOf(Step.PressLast("Next"), Step.Pause(3_000))),
            // Two-screen handhelds (Retroid Pocket Duo): asks for an accessibility permission. Never given here: skipped.
            Step.IfShown("Screen Return Access|^Permissions$", listOf(Step.PressLast("Skip for now"), Step.Pause(3_000))),
            Step.IfShown("^Select ROM Folder$", listOf(
                Step.PressLast("Select Folder"),
                Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
                Step.WaitFor("Scanning ROMs|Scan complete|systems with games|Retry", 30_000, optional = true)
            )),
            // A big card (87 systems on the Konkr) scans for several minutes.
            Step.WaitGone("Scanning ROMs", 1_200_000),
            Step.Pause(1_500),
            Step.IfShown("Scan complete|systems with games|Step 6 of 8", listOf(Step.PressLast("Next"), Step.Pause(2_500))),
            Step.WaitFor("Import from ES-DE|System Art Pack", 15_000, optional = true),
            Step.IfShown("Import from ES-DE", if (esde != null) listOf(
                // ES-DE's artwork (read in place from its media folder) and game details.
                Step.PressLast("Import from ES-DE"),
                Step.PickFolder(RomFolders.relPath(esde)),
                Step.WaitFor("^Next$|^OK$", 180_000),
                // Nothing to import (ES-DE has no scraped games yet): OK, then skip.
                Step.IfShown("^OK$", listOf(Step.PressLast("OK"), Step.Pause(1_500),
                    Step.IfShown("^Skip for now$", listOf(Step.PressLast("Skip for now"), Step.Pause(1_500))))),
                Step.IfShown("^Next$", listOf(Step.PressLast("Next"), Step.Pause(1_000))),
                Step.Pause(1_500)
            ) else listOf(Step.PressLast("Skip for now"), Step.Pause(2_500))),
            Step.WaitFor("System Art Pack", 15_000, optional = true),
            Step.IfShown("^Download$", listOf(Step.PressLast("Download"))),
            Step.WaitGone("Step \\d of 8", 120_000),
            Step.Pause(4_000),
            // Offered again once its first scan is over.
            Step.IfShown("^UPDATE NOW$", listOf(Step.PressLast("LATER"), Step.Pause(2_000)))
        )
    }

    /**
     * MelonDS / WatermelonDS: SET ROM DIRECTORY -> card Roms/nds; Settings -> System -> Custom BIOS
     * and firmware -> DS BIOS directory -> card bios/ (bios7/bios9/firmware.bin). Controls: already
     * mapped to any gamepad by default (DS A/B/X/Y by position, D-pad on hat and left stick).
     */
    private fun melonds(pkg: String, label: String, skipBios: Boolean = false) = Script("$label setup", pkg, grantLabel = "melon") { pad ->
        val root = java.io.File(pad.cardRoot)
        val roms = RomFolders.romsRoot(root.path)
        val nds = RomFolders.find(pad.cardRoot, "nds")
        // 75s: melonDS has its own built-in BIOS (FreeBIOS), so a skipBios app gets only the games folder (the BIOS step failed on the RP5 in 75r).
        val bios = if (skipBios) null else BiosFolders.dir(root) // build 71 (M1)
        if (skipBios) note(Build75sRules.MELON_BIOS_TODO.replace("%s", label), problem = false)
        noteNoFolder(pad, "nds", "DS", label)
        // 72p (Flip 2 72o): no BIOS folder on any storage is info with what to do, not a problem; it runs again next time.
        if (bios == null && !skipBios) note("$label: " + Build72cRules.missingLine("a DS BIOS (bios7.bin, bios9.bin, firmware.bin)", "a bios folder", lookedIn(root)), problem = false)
        listOf(Step.WaitFor("(?i)^SET ROM DIRECTORY$|No ROMs found|Search ROMs", 20_000, optional = true)) +
        (if (roms == null || nds == null) emptyList() else listOf(
            // 72p (Flip 2 72o melonDS: the branch read 51 ms after "No ROMs found", before its button was drawn): when its empty
            // list shows, its button is waited for itself before the branch.
            Step.IfShown("No ROMs found", listOf(Step.WaitFor("(?i)^SET ROM DIRECTORY$", 10_000, optional = true))),
            // 76k (Duo 76g, WatermelonDS 0.8.0): "Android restored the ROM list without restoring folder access. Re-add your ROM folder in Settings to
            // authorize it again." covers the whole app and made the menu presses fail. SETTINGS (its android:id/button1) goes to Settings > ROMs >
            // Search directory, the card's Roms/nds is picked there, and the list is back as in the other branches.
            Step.IfShown(Build75tRules.RESTORED_DIALOG, listOf(
                Step.Do { note("$label: Android restored its ROM list without the folder access, so its Search directory is picked again", problem = false); null },
                Step.Do { if (TapHelper.pressId("android:id/button1", pkg) || TapHelper.press("(?i)^settings$", exact = true, pkg = pkg, scroll = false)) null else "couldn't press SETTINGS in its folder-access box" },
                Step.WaitFor("(?i)^ROMs$|^Search directory$|Manage ROM directories|^ADD DIRECTORY$", 10_000),
                // 76l (Duo: SETTINGS lands on "Manage ROM directories" listing the dead /storage/191C-1A43/Roms/NDS with CANCEL / ADD DIRECTORY): add the card's
                // folder there (the dead entry has no control RGF has seen; it is left and the card's is added), then back to the list.
                Step.IfShown("(?i)^ADD DIRECTORY$", listOf(
                    Step.Press("(?i)^ADD DIRECTORY$", scroll = false),
                    pickIn(nds),
                    Step.Pause(2_000),
                    Step.IfShown("Manage ROM directories", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
                    Step.GamepadKey(4), Step.Pause(1_500)
                )),
                Step.IfShown("^ROMs$|^Search directory$", listOf(
                    Step.IfShown("^ROMs$", listOf(Step.Press("^ROMs$"))),
                    Step.WaitFor("^Search directory$", 8_000),
                    Step.Press("^Search directory$"),
                    // 76m (Duo, WatermelonDS 0.8.0, seen by hand): Search directory opens "Manage ROM directories" (CANCEL / ADD DIRECTORY),
                    // not the picker; ADD DIRECTORY opens the system folder picker.
                    Step.WaitFor("(?i)Manage ROM directories|^ADD DIRECTORY$|Use this folder|Files on", 8_000, optional = true),
                    Step.IfShown("(?i)^ADD DIRECTORY$", listOf(Step.Press("(?i)^ADD DIRECTORY$", scroll = false))),
                    pickIn(nds),
                    Step.Pause(1_500),
                    Step.IfShown("Manage ROM directories", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
                    Step.WaitFor("^Search directory$", 20_000),
                    Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_500)
                ))
            )),
            Step.IfShown("(?i)^SET ROM DIRECTORY$", listOf(
                // melonDS: the button's id; melonDS Nightly (Compose): its text only.
                Step.Do { if (TapHelper.pressId(":id/buttonAction", pkg) || TapHelper.press("(?i)^set rom directory$", exact = true, pkg = pkg)) null else "couldn't find \"Set ROM directory\"" },
                pickIn(nds),
                // The "Allow" box follows a moment later; wait until the app's own list is back.
                Step.WaitFor("No ROMs found|Search ROMs", 20_000),
                Step.WaitGone("(?i)^SET ROM DIRECTORY$", 20_000),
                Step.Pause(1_500)
            )),
            // 72w (Flip 2 gate 72v, proven from its logcat and its own Settings): Android restored melonDS's settings at install
            // (BackupManagerService restoreAtInstall me.magnum.melonds restoreSet=1) with another handheld's search directory
            // (/storage/75D7-DC5F/ROMs/Roms/nds, the Thor's card) but no folder grant, so it showed "No ROMs found" with no SET ROM
            // DIRECTORY button. melonDS never releases grants (its UriPermissionManager only takes them); the BIOS pick is not
            // the cause. Whenever it holds no grant to the games folder: Settings > ROMs > Search directory > the games folder.
            Step.IfNoGrant("nds", listOf(Step.Try(listOf(
                Step.Do { note("$label: it has no access to the games folder ${RomFolders.relPath(nds).joinToString("/")}, so its Search directory is set again", problem = false); null },
                Step.IfNotShown("^Settings$", listOf(Step.Do { openOverflow() }, Step.WaitFor("^Settings$"))),
                Step.Press("^Settings$", scroll = false),
                Step.WaitFor("^ROMs$", 8_000),
                Step.Press("^ROMs$"),
                Step.WaitFor("^Search directory$", 8_000),
                Step.Press("^Search directory$"),
                // 28 Dec (Flip 2, 1.0.5 release run, games moved from internal storage to the card): WatermelonDS opens "Manage ROM
                // directories" here too (as in the branch above); without ADD DIRECTORY no picker came and the BIOS steps failed after it.
                Step.WaitFor("(?i)Manage ROM directories|^ADD DIRECTORY$|Use this folder|Files on", 8_000, optional = true),
                Step.IfShown("(?i)^ADD DIRECTORY$", listOf(Step.Press("(?i)^ADD DIRECTORY$", scroll = false))),
                pickIn(nds),
                Step.Pause(1_500),
                Step.IfShown("Manage ROM directories", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
                Step.WaitFor("^Search directory$", 20_000),
                // ROMs page -> Settings -> its game list (the BIOS steps below start from the list, as before).
                Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_500)
            )),
            // A pick that failed can leave the box or the ROMs page open: back to the game list, so the BIOS steps can still run.
            Step.IfShown("Manage ROM directories", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
            Step.IfShown("^Search directory$", listOf(Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_500)))))
        )) +
        (if (bios == null) emptyList() else listOf(
            // MelonDS: More options -> Settings; WatermelonDS: a Settings button on its main screen.
            Step.IfNotShown("^Settings$", listOf(Step.Do { openOverflow() }, Step.WaitFor("^Settings$"))),
            Step.Press("Settings", scroll = false),
            // Small screens (Konkr, 960x720) show three rows: press with scrolling instead of waiting to see them.
            Step.Pause(1_500),
            Step.Press("System"),
            Step.Pause(1_500),
            Step.Press("Custom BIOS and firmware"),
            Step.Pause(1_500),
            // Build 72c: a DS BIOS directory that already shows a folder (not "Not set") is left as it is.
            Step.Do {
                val v = Build72cRules.melonBiosValue(TapHelper.let { it.freshen(); it.screen(pkg).map { i -> i.text.trim() } })
                // 72o: off (MEL_SKIP: never passed in RGF); the folder is picked again, the route proven before 72h.
                if (Build72cRules.MEL_SKIP && Build72cRules.melonBiosSet(v)) { note("$label: its DS BIOS directory is set already ($v), left as it is", problem = false); null }
                else runSteps(listOf(
                    Step.Press("DS BIOS directory"),
                    Step.PickFolder(RomFolders.relPath(bios), RomFolders.rootOf(bios)),
                    Step.Pause(1_500),
                    Step.WaitFor(Regex.escape("/" + bios.name) + "$", 20_000)), pkg)
            },
            Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_500)
        ))
    }
    val MELONDS_SETUP = melonds("me.magnum.melonds", "MelonDS", skipBios = Build75sRules.MELON_SKIP_BIOS)
    val WATERMELONDS_SETUP = melonds("me.magnum.melondualds", "WatermelonDS")
    /**
     * Opens folder [name] in an app's own folder list whose top line is its full path ([root] + [above] before, + [name] after).
     * A wrong folder is left with "Up" and tried again, 3 times in all. A list with no path line is pressed as before.
     */
    private fun openInBrowser(pkg: String, root: String, above: List<String>, name: String): String? {
        val from = (listOf(root) + above).joinToString("/"); val want = "$from/$name"
        fun here(): String? { TapHelper.freshen(); return TapHelper.screen(pkg).map { it.text.trim() }.firstOrNull { it.startsWith("/storage/") }?.trimEnd('/') }
        fun arrive(path: String, ms: Long): Boolean { val end = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < end) { if (here().equals(path, true)) return true; Thread.sleep(400) }; return false }
        val re = "^\\s*" + Regex.escape(name) + "\\s*$"
        for (go in 1..3) {
            if (RunControl.stopRequested) return STOPPED
            if (here().equals(want, true)) return null
            if (here() != null && !arrive(from, 6_000)) {
                for (i in 1..6) { val h = here() ?: break; if (h.equals(from, true) || !h.startsWith("$root/", true)) break; if (tapLabel("^Up$", pkg) != null) break; Thread.sleep(1_200) }
            }
            Thread.sleep(800) // the rows follow the path line
            TapHelper.freshen()
            if (!findRow(re, pkg, 150)) findRowByFingerFromTop(re, pkg, 60)
            if (!TapHelper.press(Regex.escape(name), exact = true, pkg = pkg, scroll = false)) { if (go == 3) return "couldn't find its folder \"$name\""; continue }
            if (here() == null) { Thread.sleep(1_500); return null }
            if (arrive(want, 8_000)) return null
            Log.i(TAG, "$pkg: wanted $want, it shows ${here()}: going back")
        }
        return "couldn't open its folder \"$name\""
    }

    /** melonDS's test builds: the same app under its own package. */
    /** Not used since test 67 (melonDS Nightly is never listed; review finding 29). */
    val MELONDS_NIGHTLY_SETUP = melonds("me.magnum.melonds.nightly", "MelonDS Nightly")

    /**
     * Xendroid (Xbox 360): "No updates available" -> OK; "Set game folder" opens its own browser (it has
     * all-files access): the card by name -> Roms -> Xbox360 -> "Use this folder". (Original Xbox games
     * are hakuX/X1BOX: Roms/Xbox; Xbox 360 games are X360 Mobile and Xendroid: Roms/Xbox360. Owner, 23 Nov.) Controls: the physical
     * pad is used automatically (on-screen controller starts off when one is attached).
     */
    // 72s (owner, 29 Nov, PROBLEM_LOG.md "Odin 3 Xendroid-only test"): back in the run. Its native crash came from one game
    // file (Street Fighter IV.iso in Roms/Xbox360): the same run without it passed. A crash after its scan is reported (MainViewModel).
    val XENDROID_SETUP = Script("Xendroid setup", "xendroid.compose") { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        val xbox = RomFolders.find(pad.cardRoot, "xbox360")
        noteNoFolder(pad, "xbox360", "Xbox 360", "Xendroid")
        val xNames = if (xbox != null && RomFolders.isInternal(RomFolders.rootOf(xbox))) pad.internalLabels.ifEmpty { listOf("Internal storage") } else listOf(pad.cardLabel)
        val xRoot = "^(" + xNames.filter { it.isNotBlank() }.joinToString("|") { Regex.escape(it) } + ")$"
        listOf(
            Step.WaitFor("No updates available|Update available|Set game folder|^Library$", 20_000, optional = true),
            // The update check can finish a few seconds later and put its dialog on top.
            Step.WaitFor("No updates available|Update available", 8_000, optional = true),
            Step.IfShown("No updates available", listOf(Step.Press("OK", scroll = false), Step.Pause(1_000))),
            Step.IfShown("Update available", listOf(Step.Press("Later|Not now|Cancel|Skip", scroll = false), Step.Pause(1_000)))
        ) + (if (roms == null || xbox == null) emptyList() else listOf(
            Step.WaitFor("Set game folder|^Library$", 10_000, optional = true),
            Step.IfShown("^Set game folder$", listOf(
                // Its browser shows the storages by name, or (RG557, internal storage only) opens at /storage/emulated/0 already.
                // A press sometimes doesn't open it (RG557, 27 Nov): again, up to 3 times.
                Step.Do {
                    var open = false
                    for (i in 1..3) {
                        if (RunControl.stopRequested) return@Do STOPPED
                        // Never again once its browser is open: the browser's first folder row sits where the button was (RG557).
                        if (TapHelper.sees("^Use this folder$", "xendroid.compose")) { open = true; break }
                        if (TapHelper.sees("^Set game folder$", "xendroid.compose")) tapLabel("^Set game folder$", "xendroid.compose") // a finger tap, as by hand
                        // It can take a while to open; a press while it opens lands on its first folder row (RG557): wait long enough.
                        if (TapHelper.waitFor(xRoot + "|^Use this folder$", 15_000, "xendroid.compose")) { open = true; break }
                    }
                    if (open) null else "its folder browser didn't open"
                },
                Step.IfShown(xRoot, listOf(Step.Press(xRoot, scroll = false))),
                Step.Pause(1_500),
                // Opened inside another folder (its path line says where): "Up" until it is at the storage holding the games.
                Step.Do {
                    val top = RomFolders.rootOf(xbox).trimEnd('/')
                    for (i in 1..6) {
                        val here = TapHelper.screen("xendroid.compose").map { it.text.trim() }.firstOrNull { it.startsWith("/storage/") }?.trimEnd('/') ?: break
                        if (here == top || !here.startsWith("$top/")) break
                        if (tapLabel("^Up$", "xendroid.compose") != null) break
                        Thread.sleep(1_200)
                    }
                    null
                },
                // Konkr test 61: 15 pages weren't enough to reach "xbox360" in a card with many system folders (960x720,
                // large font: "Roms" itself took 6). Up to 40 pages now.
                // 76x7e (Odin 3 Portal 7 Dec, card with ~200 system folders): 40 pages stopped at "steam", short of "Xbox360".
                // Up to 150 now; the finder still stops at the list's real end.
                // 76y64 (RG DDS, ROMs/Roms/Xbox 360): the list was still the old one when the next name was pressed, so another folder
                // opened. Its path line now says where it is before and after each folder, with a step back if it isn't the right one.
                *RomFolders.relPath(xbox).let { p -> p.indices.map { i -> Step.Do { openInBrowser("xendroid.compose", RomFolders.rootOf(xbox).trimEnd('/'), p.take(i), p[i]) } } }.toTypedArray(),
                Step.Press("Use this folder", scroll = false),
                Step.WaitGone("Set game folder", 15_000),
                Step.Pause(1_500)
            )),
            Step.Do { gamesByTitle("xendroid.compose", "Xendroid", pad.cardRoot, "xbox360"); null }
        ))
    }

    const val BONES = "app.bones360.emu"
    /**
     * Its Games folder row and that row's "No folder chosen", in every language it has (English, Japanese, Vietnamese, Korean, Spanish).
     * 1.2 (31 Dec 2026) calls it "Main games folder" and adds "Extra games folder 1", "2" under it: never those.
     */
    const val BONES_ROW = "^((Main )?[Gg]ames folder|(メインの)?ゲームフォルダー|Thư mục game( chính)?|(기본 )?게임 폴더|Carpeta de juegos( principal)?)$"
    const val BONES_EXTRA = "^(Extra games folder|サブのゲームフォルダー|Thư mục game phụ|보조 게임 폴더|Carpeta de juegos adicional) ?\\d+$"
    const val BONES_APP = "^(App|アプリ|Ứng dụng|앱|Aplicación)$"
    const val BONES_PICTURE = "^(Picture|画面|Hình ảnh|화면|Imagen)$"
    const val BONES_NONE = "^(No folder chosen|未選択|Chưa chọn thư mục|선택한 폴더 없음|Ninguna carpeta elegida)$"

    /** The games folder its Settings page showed at the end of this run (it keeps a path, not a folder grant); null = not seen. */
    @Volatile var bonesFolder: String? = null

    /** The folder path among the Settings page's words, or null. The page breaks long paths over two lines, so spaces around breaks go. */
    fun bonesPathIn(texts: List<String>): String? = texts.map { it.replace(Regex("\\s*\n\\s*"), "").trim() }
        .takeWhile { !Regex(BONES_EXTRA).matches(it) }.firstOrNull { it.startsWith("/storage/") }

    /** It needs its folder chosen: none yet, or one that isn't there any more (an SD card that was swapped). A folder that exists is left alone. */
    fun bonesNeedsFolder(path: String?, exists: (String) -> Boolean): Boolean = path == null || !exists(path)

    private fun bonesRead(): String? = bonesPathIn(TapHelper.freshen().let { TapHelper.screen(BONES) }.map { it.text })

    /** Where "Settings" is on 360 Bones' first page: drawn for 1920x1080, always landscape, shrunk to fit (seen in 6 screen shapes). */
    fun bonesSettingsAt(width: Int, height: Int): Pair<Float, Float> {
        val k = minOf(maxOf(width, height) / 1920f, minOf(width, height) / 1080f)
        return 215f * k to 565f * k
    }

    /** Its first page is one picture (no words to read), so Settings is pressed by its place; the Settings page itself has readable rows. */
    private fun bonesSettings(): String? {
        // 1 Jan 2027 (owner, RG 47G1: "I thought it stalled"): no waiting for words on a page that has none, Stop is noticed at once,
        // and an App page without the row ends it after two looks instead of four long rounds.
        fun row(ms: Long): Boolean {
            val end = System.currentTimeMillis() + ms
            while (System.currentTimeMillis() < end && !RunControl.stopRequested) if (TapHelper.waitFor(BONES_ROW, 1_000, BONES)) return true
            return false
        }
        var noRow = 0
        for (i in 1..4) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            if (TapHelper.sees(BONES_ROW, BONES)) return null
            // Already on its Settings page, on another tab: its App tab, never the first page's place again (1.2: that pressed Console).
            if (TapHelper.sees(BONES_PICTURE, BONES)) {
                pageTap(BONES, BONES_APP, BONES_PICTURE)
                if (row(5_000)) return null
                if (++noRow >= 2) return "its App page has no Games folder row that RGF Setup knows"
                continue
            }
            if (!stillInFront(BONES)) return "it was no longer in front"
            if (row(if (i == 1) 4_000 else 2_000)) return null // its first page draws itself
            val s = MainScreen.size()
            val (x, y) = bonesSettingsAt(s.width, s.height)
            TapHelper.tapAt(x, y)
            if (row(6_000)) return null
        }
        return if (RunControl.stopRequested) STOPPED else "its Settings page didn't open"
    }

    /**
     * 360 Bones 1.102 (Xbox 360, owner 31 Dec 2026; walked on the virtual handheld): Settings > App > Games folder > Android's folder picker.
     * Its first page is never pressed anywhere else: with games in it, that starts one. A folder it already has is left alone.
     */
    @Volatile private var bonesPick = false
    @Volatile private var bonesFg = false
    const val BONES_FG = "^.*\\(LSFG\\)$"
    const val BONES_OFF = "^(Off|オフ|Tắt|끄기|Desactivado)$"
    private const val BONES_READY = "^(Ready|準備完了|Sẵn sàng|준비됨|Listo)$"
    private const val BONES_2X = "^2(×|倍|배)$"
    private const val BONES_CHOOSE = "(?i)^(Choose file|ファイルを選択|Chọn tệp|파일 선택|Elegir archivo)$"

    /** Frame generation is off: the word right after its row's title, on the Picture page. Anything else is the user's own choice. */
    fun bonesFgOff(texts: List<String>): Boolean =
        texts.indexOfFirst { Regex(BONES_FG).matches(it) }.let { i -> i >= 0 && texts.getOrNull(i + 1)?.let { Regex(BONES_OFF).matches(it) } == true }

    private fun bonesTexts() = TapHelper.freshen().let { TapHelper.screen(BONES) }.map { it.text.trim() }.filter { it.isNotEmpty() }

    /**
     * Its Lossless.dll row only shows once frame generation is on, so: Picture > Frame generation > 2x > Choose file > the file > Off again.
     * Never a failure (the emulator is set up without it), and left alone when the user has frame generation on already.
     */
    private fun bonesLossless(): List<Step> = listOf(Step.Try(listOf(
        Step.Do { bonesFg = false; pageTap(BONES, BONES_PICTURE, BONES_ROW) },
        Step.Pause(1_200),
        Step.Do { bonesFg = findRow(BONES_FG, BONES, 6) && bonesFgOff(bonesTexts()); null },
        Step.When("frame generation is off", { bonesFg }, listOf(
            Step.Do { pageTap(BONES, BONES_FG, BONES_FG) },
            Step.WaitFor(BONES_2X, 8_000),
            Step.Do { pageTap(BONES, BONES_2X, BONES_2X) },
            Step.Pause(1_800),
            Step.IfShown(BONES_CHOOSE, listOf(
                Step.Do { pageTap(BONES, BONES_CHOOSE, BONES_CHOOSE) },
                Step.PickFile(FirmwareFinder.LOSSLESS),
                Step.WaitFor(BONES_FG, 15_000),
                Step.Pause(1_500)
            )),
            Step.Do { if (bonesTexts().any { Regex(BONES_READY).matches(it) }) note("360 Bones: Lossless.dll is in. Frame generation is off: turn it on in Settings > Picture", problem = false); null },
            Step.IfNotShown(BONES_FG, listOf(Step.Do { findRow(BONES_FG, BONES, 6); null })),
            Step.Do { if (bonesFgOff(bonesTexts())) null else pageTap(BONES, BONES_FG, BONES_FG) },
            Step.IfShown(BONES_2X, listOf(Step.Do { pageTap(BONES, BONES_OFF, BONES_2X) }, Step.Pause(1_200)))
        ))
    )))
    val BONES_SETUP = Script("360 Bones setup", BONES, grantLabel = "360 Bones", pictureFirst = true,
        skip = { if (RomFolders.find(it.cardRoot, "xbox360") == null) "the card has no xbox360 games folder" else null }) { pad ->
        val dir = RomFolders.find(pad.cardRoot, "xbox360")
        if (dir == null) emptyList() else listOf(
            Step.Do { bonesSettings() },
            Step.Do { bonesFolder = null; Thread.sleep(800); bonesPick = bonesNeedsFolder(bonesRead()) { p -> java.io.File(p).isDirectory }; null },
            Step.When("its games folder has to be chosen", { bonesPick }, listOf(
                Step.Do { pageTap(BONES, BONES_ROW, BONES_ROW) },
                pickIn(dir),
                Step.Do { allowFolderBox("360 Bones") },
                Step.WaitFor(BONES_ROW, 15_000, why = "it didn't come back to its Settings page"),
                Step.WaitGone(BONES_NONE, 10_000, why = "its games folder wasn't accepted")
            )),
            Step.Do { bonesFolder = bonesRead(); Log.i(TAG, "360 Bones: games folder ${bonesFolder ?: "not shown"}"); null },
            Step.IfFile(FirmwareFinder.LOSSLESS, bonesLossless()),
            Step.Do { MainScreen.input("keyevent 4"); null },
            Step.Pause(1_500)
        )
    }

    /** 76y66: an app's list shows a game of the card's [system] folder by its title within 30 s = proved by its own screen. Never a failure. */
    private fun gamesByTitle(pkg: String, app: String, cardRoot: String, system: String) {
        // Games may sit one folder down (the RG DDS card: "Xbox 360/games").
        val files = RomFolders.find(cardRoot, system)?.listFiles().orEmpty().flatMap { f -> listOf(f.name) + (if (f.isDirectory) f.list()?.take(400).orEmpty() else emptyList()) }
        val end = System.currentTimeMillis() + 30_000
        while (files.isNotEmpty() && System.currentTimeMillis() < end && !RunControl.stopRequested) {
            TapHelper.freshen()
            Build72cRules.yabaGameSeen(TapHelper.screen(pkg).map { it.text.trim() }, files)?.let { note("$app: its game list shows $it", problem = false); proven += pkg; return }
            Thread.sleep(1_500)
        }
    }

    /**
     * hakuX (Xbox): "Welcome to hakuX" -> Choose Games Folder -> system picker -> card Roms/Xbox ->
     * Finish; "A Turnip driver is recommended" -> Not now (Turnip T30 comes later).
     */
    val HAKUX_SETUP = Script("hakuX setup", "com.rfandango.haku_x", grantLabel = "hakuX") { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        val xbox = RomFolders.find(pad.cardRoot, "xbox")
        noteNoFolder(pad, "xbox", "Xbox", "hakuX")
        listOf(Step.WaitFor("Welcome to hakuX|Search games", 20_000, optional = true)) +
        (if (roms == null || xbox == null) emptyList() else listOf(
            // 29 Dec (RP Duo): its folder was on a card that isn't inserted: an empty library, "No folder selected" with a Games Folder button.
            Step.IfShown("^No folder selected$", listOf(
                Step.Press("^Games Folder$", scroll = false), // opens its Settings, at Games
                Step.WaitFor("^Add a games folder$", 10_000),
                Step.Press("^Add a games folder$", scroll = false),
                pickIn(xbox),
                Step.WaitFor("^Add a games folder$", 20_000, why = "it didn't come back from the folder picker"),
                Step.Pause(1_500)
            )),
            Step.IfShown("Welcome to hakuX", listOf(
                Step.Press("Choose Games Folder", scroll = false),
                pickIn(xbox),
                Step.WaitFor("Games Folder: (?!Not set)", 20_000),
                Step.Pause(1_000),
                // Konkr test 61 (960x720, large font): "Finish" was below the screen's edge after the folder was set.
                Step.Find("Finish|Done|Get started|Continue", 10),
                Step.Pause(2_500)
            )))) + listOf<Step>(
            // Build 72 (BUILD72_SPEC 4): "Turnip driver is recommended" never appears in 1.3.0 (maps/com.rfandango.haku_x/HAKUX_CRAWL_1.3.0_rp6.md).
        )
    }

    const val X1BOX = "com.izzy2lost.x1box"
    /** X1 Box's wizard (any of its four pages) and its Game Library (second start), from crawl-1.3.3-rp6. */
    const val X1BOX_WIZARD = "^Welcome to X1 BOX$"
    val X1BOX_LIBRARY = PageTables.X1BOX.getValue("library")
    /** Pad.files keys for the two Xbox BIOS files (filled from the BIOS scan, set "xbox"). */
    const val X1_MCPX = "xbox_mcpx"
    const val X1_FLASH = "xbox_flash"

    /**
     * X1 Box 1.3.3 (build 71, written only from maps/com.izzy2lost.x1box/X1BOX_CRAWL_1.3.3.md and crawl-1.3.3-rp6). Goal and
     * check, step by step:
     * 1. Goal: know where it is. On: its wizard ("Welcome to X1 BOX", opens on page 4 of 4, Games Folder) or its Game Library
     *    (second start). Check: one of the two shows. Library = "X1 Box: already set up", nothing pressed.
     * 2. Goal: MCPX and flash BIOS, only when BOTH were found (matched by MD5). On: page 1 (reached with Back x3; page 1 has
     *    no Back). Do: Choose MCPX ROM -> Android's file picker -> the file; then Choose Flash ROM -> the file. Check: "MCPX ROM:"
     *    and "Flash ROM:" no longer read "Not set" (X1 Box copies them to files/x1box/mcpx.bin, flash.bin). A miss here is
     *    a note, never a stop: hakuX needs no BIOS.
     * 3. Hard disk: skipped (optional; never picked, copied or deleted). The core is left at its default (hakuX).
     * 4. Goal: the games folder, always. On: page 4. Do: Choose Games Folder -> folder picker -> Roms/Xbox -> USE THIS FOLDER
     *    -> ALLOW. Check: "Games Folder: <name>" (not "Not set"). Finish is inert until it is set (crawl, fresh2).
     * 5. Goal: finish. Do: Finish. Check (proof): the Game Library shows.
     */
    val X1BOX_SETUP = Script("X1 Box setup", X1BOX, grantLabel = "X1 BOX") { pad ->
        val xbox = RomFolders.find(pad.cardRoot, "xbox")
        noteNoFolder(pad, "xbox", "Xbox", "X1 Box")
        val bios = pad.files.containsKey(X1_MCPX) && pad.files.containsKey(X1_FLASH)
        val toGames = Step.Do {
            // From any wizard page to page 4: Next/Skip until "Games Folder:" shows (pages 1-3 each have one of them).
            for (i in 1..4) {
                if (RunControl.stopRequested) return@Do STOPPED
                if (TapHelper.sees("^Games Folder: ", X1BOX)) return@Do null
                if (!TapHelper.press("^(Next|Skip)$", exact = true, pkg = X1BOX, scroll = true)) break
                Thread.sleep(1_200); TapHelper.freshen()
            }
            if (TapHelper.sees("^Games Folder: ", X1BOX)) null else "its Games Folder page didn't come back"
        }
        listOf(
            Step.WaitFor("$X1BOX_WIZARD|$X1BOX_LIBRARY", 25_000, why = "X1 Box's first page"),
            Step.Pause(1_200),
            Step.IfShown(X1BOX_LIBRARY, listOf(Step.Do { note("X1 Box: already set up (its Game Library shows)", problem = false); null })),
            // Owner (29 Nov): BIOS files recognised by content (MD5, any name) are set, picked by their real name (the picker's
            // Search when the folder is long); none recognised = only the BIOS step skipped, a by-hand line, never red.
            Step.IfShown(X1BOX_WIZARD, (if (!bios) listOf(Step.Do {
                unproven += "$X1BOX:bios"
                note("X1 Box: its MCPX and flash BIOS weren't both recognised on this handheld, so they are left for you (its games folder is still set)", problem = false); null
            }) else listOf(
                Step.Try(listOf(
                    Step.Do {
                        // It opens on page 4: Back until page 1 (MCPX), which has no Back.
                        for (i in 1..4) {
                            if (RunControl.stopRequested) return@Do STOPPED
                            if (TapHelper.sees("^MCPX ROM: ", X1BOX)) return@Do null
                            if (!TapHelper.press("^Back$", exact = true, pkg = X1BOX, scroll = true)) break
                            Thread.sleep(1_200); TapHelper.freshen()
                        }
                        if (TapHelper.sees("^MCPX ROM: ", X1BOX)) null else "couldn't go back to its MCPX page"
                    },
                    Step.IfShown("^MCPX ROM: Not set$", listOf(
                        Step.Press("Choose MCPX ROM", scroll = true),
                        Step.PickFile(X1_MCPX),
                        Step.WaitFor("^MCPX ROM: (?!Not set)", 20_000, why = "the MCPX file to show as set")
                    )),
                    Step.Press("^Next$", scroll = true),
                    Step.WaitFor("^Flash ROM: ", 10_000),
                    Step.IfShown("^Flash ROM: Not set$", listOf(
                        Step.Press("Choose Flash ROM", scroll = true),
                        Step.PickFile(X1_FLASH),
                        Step.WaitFor("^Flash ROM: (?!Not set)", 20_000, why = "the flash file to show as set")
                    )),
                    Step.Do { note("X1 Box: MCPX and flash BIOS set (it keeps its own copies)", problem = false); null }
                )),
                Step.IfNotShown("^Flash ROM: (?!Not set)", listOf(Step.Do { unproven += "$X1BOX:bios"; note("X1 Box: its BIOS pick didn't finish, so the BIOS was left for you (its hakuX core needs none)", problem = false); null }))
            )) + listOf(
                toGames,
                Step.Pause(800)
            ) + (if (xbox == null) listOf(Step.Do { "there's no Xbox games folder, and X1 Box's Finish needs one" }) else listOf(
                Step.IfShown("^Games Folder: Not set$", listOf(
                    Step.Press("Choose Games Folder", scroll = true),
                    pickIn(xbox)
                )),
                Step.WaitFor("^Games Folder: (?!Not set)", 20_000, why = "the games folder to show as set"),
                Step.Pause(1_000),
                Step.Find("Finish", 10),
                Step.WaitFor(X1BOX_LIBRARY, 20_000, why = "its Game Library after Finish"),
                Step.Do { note("X1 Box: games folder set (${xbox.name}); its Game Library shows", problem = false); null }
            )))
        )
    }

    /**
     * X360 Mobile: an 8-step setup driven by the controller (bottom hints: A Select, Y Continue,
     * B Back/Later, X action). Y through Interface language, Welcome, Console language; step 4
     * Xbox profile: A -> Profiles -> Create profile -> gamertag (the user's gamer name, a local
     * profile, no login) -> Start (Done) -> X (Create profile) -> B back; step 5 Game library: A ->
     * system picker -> card Roms/Xbox360 -> A (Add games); Y through Graphics driver, Your experience,
     * Ready to play. Its own account sign-in is left to the user.
     */
    /** Not used since test 67 (X360 Mobile is install only; review finding 29). Kept for when the gamer-name screen exists. */
    val X360_SETUP = Script("X360 Mobile setup", "emu.x360mobile.com", grantLabel = "X360") { pad ->
        val roms = RomFolders.romsRoot(pad.cardRoot)
        // An empty folder makes its setup stop with a message, so it is only given a folder with games.
        val x360 = RomFolders.find(pad.cardRoot, "xbox360")?.takeIf { d -> d.walkTopDown().maxDepth(3).any { it.isFile && !it.name.startsWith(".") } }
        val x360Dir = RomFolders.find(pad.cardRoot, "xbox360")
        if (roms != null && x360Dir != null && x360 == null) note("X360 Mobile: " + GamesFolder.emptyLine("Xbox 360", x360Dir.absolutePath), problem = false)
        else if (roms == null || x360 == null) note("X360 Mobile: no Xbox 360 games folder on the card, so its games folder wasn't set")
        // A press can be missed just after a page opens (Retroid Pocket Duo, first page), so it is repeated while the page stays.
        fun cont(n: Int) = listOf(Step.WaitFor("^Step $n of 8", 20_000), Step.Pause(1_500), Step.PadButton(308), Step.Pause(2_000)) +
            List(3) { Step.IfShown("^Step $n of 8", listOf(Step.Pause(1_500), Step.PadButton(308), Step.Pause(2_000))) } +
            Step.IfShown("^Step $n of 8", listOf(Step.Press("Continue", scroll = false, optional = true), Step.Pause(2_000)))
        listOf(Step.WaitFor("^Step \\d of 8|My Pins", 40_000, optional = true)) +
        listOf(Step.IfShown("^Step 1 of 8", cont(1) + cont(2) + cont(3) +
            listOf(Step.WaitFor("^Step 4 of 8", 20_000), Step.Pause(800)) +
            (if (pad.gamertag.isBlank()) emptyList() else listOf(
                Step.IfShown("No local profile yet", listOf(
                    Step.PadButton(304),
                    Step.WaitFor("^Create profile$", 15_000),
                    Step.Press("Create profile", scroll = false),
                    Step.WaitFor("Gamertag", 10_000),
                    Step.PressId(":id/profile_gamertag"),
                    Step.Pause(1_000),
                    Step.TypeText(pad.gamertag),
                    Step.PadButton(315), Step.Pause(1_500),
                    Step.PadButton(307),
                    Step.WaitFor("^Edit profile$", 15_000),
                    Step.PadButton(305),
                    Step.WaitFor("^Step 4 of 8", 15_000), Step.Pause(800)
                )))) +
            // RG557 (test 57): one Y on step 4 ("No local profile yet": no gamer name saved) didn't move it on: repeated
            // while step 4 stays, then its Continue (it says a profile can be made or imported later).
            cont(4) + listOf(Step.WaitFor("^Step 5 of 8", 20_000), Step.Pause(800)) +
            (if (roms == null || x360 == null) emptyList() else listOf(
                Step.IfShown("Library entries: 0", listOf(
                    Step.PadButton(304),
                    pickIn(x360),
                    Step.WaitFor("Add them to your library|No game files|Setup could not continue", 60_000),
                    Step.IfShown("Setup could not continue", listOf(Step.PadButton(304), Step.Pause(1_500))),
                    Step.IfShown("Add them to your library", listOf(Step.PadButton(304), Step.WaitFor("Library entries: [1-9]", 30_000))),
                    Step.IfShown("No game files", listOf(Step.PadButton(305), Step.Pause(1_000)))
                )))) +
            listOf(Step.PadButton(308)) + cont(6) + cont(7) + cont(8) +
            listOf(Step.WaitFor("My Pins", 20_000), Step.Pause(1_500)))) +
        // "Anonymous activity statistics" on the library: B = Do not send statistics (privacy).
        listOf(Step.WaitFor("Anonymous activity statistics", 8_000, optional = true),
            Step.Pause(500))
    }

    /**
     * Obtainium: two notes (Welcome, Note) -> Okay; Settings -> Import/export -> Obtainium import ->
     * Download/<the Emulation Pack release file> (placed by Set Up, TapScripts.obtainiumFile). It then lists and updates every app.
     */
    /**
     * RAOfflineProxy (casual RetroAchievements offline). Only opened: Start proxy rewrites emulators' settings and
     * turns hardcore off, so it stays the user's press (manifest "manual"). Mapped on the RG557, 26 Nov.
     */
    val RAOFFLINEPROXY_SETUP = Script("RAOfflineProxy", "com.raofflineproxy", ownInstallOnly = true, permissions = listOf("POST_NOTIFICATIONS")) { _ ->
        listOf(
            Step.WaitFor("^Start proxy$|^Stop proxy$", 20_000, why = "RAOfflineProxy didn't open"),
            Step.Pause(1_000)
        )
    }

    // ---- test 74q: JamesDSP speaker EQ (Retroid Pocket 5 and Flip 2 only; opt-in). See [SpeakerEq]. ----

    private val speakerHandheld: SpeakerEq.Handheld? get() = SpeakerEq.handheld(android.os.Build.MODEL)

    private fun sh(cmd: String): String = try { ShizukuShell.run(cmd).text } catch (_: Exception) { "" }
    private fun flinger(): String = sh("dumpsys media.audio_flinger")

    /** Why there is nothing to do here: not one of the two handhelds, or a firmware without Retroid's root service. */
    private fun speakerEqSkip(): String? = when {
        speakerHandheld == null -> "only for the Retroid Pocket 5 and Retroid Pocket Flip 2"
        !sh("service list").contains(SpeakerEq.ROOT_SERVICE) -> "this firmware has no ${SpeakerEq.ROOT_SERVICE} service (Retroid's own), so JamesDSP can't be switched on here"
        else -> null
    }

    /** "Enable JDSP" (the app's own root step), only when its sound files aren't mounted yet; read back from `mount` and the sound service. */
    private fun speakerEqEnable(): String? {
        if (SpeakerEq.mounted(sh("mount")) && SpeakerEq.libraryLoaded(flinger())) {
            note("$SPK: JDSP already enabled (its sound files are mounted, read back)", problem = false); return null
        }
        if (!TapHelper.press("^Enable JDSP$", exact = true, pkg = SpeakerEq.PACKAGE, scroll = false)) return "couldn't find Enable JDSP"
        // The app remounts the sound files and restarts Android's sound service: a few seconds.
        val end = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < end) {
            Thread.sleep(1_500)
            if (SpeakerEq.mounted(sh("mount")) && SpeakerEq.libraryLoaded(flinger())) {
                note("$SPK: Enable JDSP pressed; its sound files are mounted and Android loaded JamesDSP's library (read back)", problem = false); return null
            }
        }
        return "Enable JDSP was pressed, but JamesDSP's sound files didn't mount (" + sh("tail -n 2 /sdcard/Android/data/${SpeakerEq.PACKAGE}/files/lastlog.txt").replace('\n', ' ').take(160).ifBlank { "no log from the app" } + ")"
    }

    /** The app's one switch, "Enable JamesDSP at boot?" (no label of its own: the only tick box on the page). Read, set, read back. */
    private fun speakerEqBoot(): String? {
        fun box() = TapHelper.screen(SpeakerEq.PACKAGE).firstOrNull { it.checked != null }
        if (!TapHelper.waitFor("^Enable JamesDSP at boot\\?$", 10_000, SpeakerEq.PACKAGE)) return "its start-at-boot switch didn't show"
        val b = box() ?: return "its start-at-boot switch didn't show"
        if (b.checked == true) { note("$SPK: start at boot already on (read back)", problem = false); return null }
        TapHelper.tapAt(b.bounds.exactCenterX(), b.bounds.exactCenterY()); Thread.sleep(1_200)
        TapHelper.freshen()
        if (box()?.checked == true) { note("$SPK: start at boot switched on (read back)", problem = false); return null }
        return "its start-at-boot switch didn't turn on"
    }

    /** JamesDSP Manager from inside Jdsp4rp5's APK (the file its "Install bundled JamesDSP..." button installs), by the shell: no installer boxes. */
    private fun speakerEqInstallJamesDsp(): String? {
        if (sh("pm path ${SpeakerEq.JAMESDSP}").contains("package:")) return null
        val apk = sh("pm path ${SpeakerEq.PACKAGE}").lines().map { it.trim() }.firstOrNull { it.startsWith("package:") && it.endsWith("base.apk") }?.removePrefix("package:")
            ?: return "couldn't find Jdsp4rp5's own APK to take JamesDSP from"
        val tmp = "/data/local/tmp/rgf_jamesdsp.apk"
        val out = sh("unzip -p ${ShizukuShell.q(apk)} ${SpeakerEq.BUNDLED_APK} > $tmp && pm install -r $tmp 2>&1; rm -f $tmp")
        if (!sh("pm path ${SpeakerEq.JAMESDSP}").contains("package:")) return "JamesDSP didn't install from Jdsp4rp5's APK (${out.lines().lastOrNull { it.isNotBlank() }.orEmpty().take(120)})"
        note("$SPK: JamesDSP ${installedVersion(SpeakerEq.JAMESDSP)} installed from Jdsp4rp5's own APK", problem = false)
        return null
    }

    private fun speakerEqOpenJamesDsp(): Boolean {
        sh("pm grant ${SpeakerEq.JAMESDSP} android.permission.POST_NOTIFICATIONS")
        val launcher = launcherOf(SpeakerEq.JAMESDSP)
        if (launcher != null) MainScreen.start("-n $launcher") else ShizukuShell.run("monkey -p ${SpeakerEq.JAMESDSP} -c android.intent.category.LAUNCHER 1")
        // With Legacy mode off, JamesDSP asks for Android's "Let app always run in background?" every time it opens (Flip 2,
        // maps/james.dsp/crawl-flip2 42, 53, 55: Android Settings' own box, DENY / ALLOW). Deny: nothing on the handheld changes,
        // and Legacy mode (switched on below) doesn't need it.
        val end = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < end) {
            TapHelper.freshen()
            if (TapHelper.sees(SpeakerEq.BACKGROUND_BOX, SpeakerEq.SETTINGS_PKG)) {
                if (TapHelper.press("^Deny$", exact = true, pkg = SpeakerEq.SETTINGS_PKG, scroll = false)) note("$SPK: JamesDSP asked to always run in the background; answered Deny (nothing changed)", problem = false)
                Thread.sleep(1_000); continue
            }
            if (TapHelper.sees("^Toggle audio processing$", SpeakerEq.JAMESDSP)) return true
            Thread.sleep(400)
        }
        return false
    }

    /** JamesDSP's main page read from its top down (the values, the equalizer switch, its node count): reads only. */
    private fun speakerEqRead(): SpeakerEq.Reading {
        val pkg = SpeakerEq.JAMESDSP
        TapHelper.scrollAllToStart(pkg); TapHelper.settle(pkg, 900)
        var r = SpeakerEq.Reading()
        // Paged with the list's own scroll action only: never a finger on a page full of sliders.
        repeat(10) {
            TapHelper.freshen()
            r = r.plus(SpeakerEq.read(TapHelper.screen(pkg).map { SpeakerEq.Seen(it.text, it.viewId, it.bounds.top, it.bounds.bottom, it.checked) }))
            if (r.complete) return r
            if (TapHelper.pageDown(pkg) != 1) return r
            TapHelper.settle(pkg, 900)
        }
        return r
    }

    /** Whether JamesDSP's effect is in Android's sound chain and enabled, waiting a little for it to attach. */
    private fun speakerEqEffect(waitMs: Long = 6_000): SpeakerEq.Effect {
        val end = System.currentTimeMillis() + waitMs
        var e = SpeakerEq.effect(flinger())
        while (e != SpeakerEq.Effect.PROCESSING && System.currentTimeMillis() < end) { Thread.sleep(1_000); e = SpeakerEq.effect(flinger()) }
        return e
    }

    /** JamesDSP closed and opened again (its data kept): with Legacy mode on it attaches to session 0 as it starts. */
    private fun speakerEqRestartJamesDsp(): Boolean {
        MainScreen.input("keyevent 3"); Thread.sleep(800)
        ShizukuShell.run("am force-stop ${SpeakerEq.JAMESDSP}"); Thread.sleep(1_000)
        return speakerEqOpenJamesDsp()
    }

    /**
     * JamesDSP: installed, its preset file put in its Presets folder, loaded with More options > Presets > its name only when
     * the page doesn't already show the values, read back, then Android's sound service asked whether JamesDSP is processing.
     * Its "New update available" banner is never pressed (the effect library Jdsp4rp5 mounts belongs to this version), nor
     * is "Reset to defaults".
     */
    private fun speakerEqJamesDsp(): String? {
        val h = speakerHandheld ?: return "only for the Retroid Pocket 5 and Retroid Pocket Flip 2"
        val pkg = SpeakerEq.JAMESDSP
        speakerEqInstallJamesDsp()?.let { return it }
        MainScreen.input("keyevent 3"); Thread.sleep(800)
        if (!speakerEqOpenJamesDsp()) return "JamesDSP didn't open (${whatIsInFront()} is in front)"
        var r = speakerEqRead()
        if (SpeakerEq.asWanted(r, h)) note("$SPK: JamesDSP already has ${h.label}'s settings ($r; read back), nothing changed", problem = false)
        else {
            // Its Presets folder is made by JamesDSP itself when it first opens; the file goes in through the shell.
            val path = SpeakerEq.presetPath(h)
            val put = try { ShizukuShell.run("mkdir -p ${ShizukuShell.q(path.substringBeforeLast('/'))} && cat > ${ShizukuShell.q(path)}", java.io.ByteArrayInputStream(SpeakerEq.presetTar(h))).ok } catch (_: Exception) { false }
            if (!put || sh("ls ${ShizukuShell.q(path)}").isBlank()) return "couldn't put its preset file in JamesDSP's Presets folder"
            if (!TapHelper.press("^More options$", exact = true, pkg = pkg, scroll = false)) return "couldn't find JamesDSP's More options button"
            if (!TapHelper.waitFor("^Presets$", 6_000, pkg)) return "JamesDSP's menu didn't open"
            if (!TapHelper.press("^Presets$", exact = true, pkg = pkg, scroll = false)) return "couldn't press Presets"
            val name = "^" + Regex.escape(h.preset) + "$"
            if (!TapHelper.waitFor(name, 8_000, pkg)) {
                TapHelper.press("^Close$", exact = true, pkg = pkg, scroll = false)
                return "JamesDSP's Presets list doesn't show ${h.preset}"
            }
            if (!TapHelper.press(name, exact = true, pkg = pkg)) return "couldn't press the preset ${h.preset}"
            Thread.sleep(1_500)
            if (TapHelper.sees("^Tap and hold any item for more options$", pkg)) TapHelper.press("^Close$", exact = true, pkg = pkg, scroll = false)
            Thread.sleep(800)
            val was = r
            r = speakerEqRead()
            if (!SpeakerEq.asWanted(r, h)) return "the preset ${h.preset} was pressed, but JamesDSP shows $r"
            note("$SPK: ${h.label} preset loaded from ${h.preset}.tar (it had: $was). Now: $r (read back)", problem = false)
        }
        // Is it really in the sound chain? No chain: JamesDSP started again (Legacy mode attaches as it starts), then
        // Settings > Audio processing > Legacy mode read and switched on if it is off. Off: its power button.
        var e = speakerEqEffect()
        if (e == SpeakerEq.Effect.OFF) {
            TapHelper.pressId(":id/power_toggle", pkg); e = speakerEqEffect()
            if (e == SpeakerEq.Effect.PROCESSING) note("$SPK: JamesDSP's power button switched on", problem = false)
        }
        if (e == SpeakerEq.Effect.ABSENT) { if (!speakerEqRestartJamesDsp()) return "JamesDSP didn't open again"; e = speakerEqEffect() }
        if (e == SpeakerEq.Effect.ABSENT) {
            if (TapHelper.press("^Settings$", exact = true, pkg = pkg, scroll = false) && TapHelper.waitFor("^Audio processing$", 8_000, pkg) &&
                TapHelper.press("^Audio processing$", exact = true, pkg = pkg) && TapHelper.waitFor("^Legacy mode$", 8_000, pkg)) {
                if (TapHelper.switchState("Legacy mode", pkg) == "off") {
                    TapHelper.setSwitch("Legacy mode", true, pkg); Thread.sleep(1_500)
                    note("$SPK: Legacy mode was off; switched on (now ${TapHelper.switchState("Legacy mode", pkg).ifEmpty { "unread" }})", problem = false)
                }
                e = speakerEqEffect()
            }
            // Opening that page for the first time makes JamesDSP drop its sessions (seen on the Flip 2): started again.
            if (e != SpeakerEq.Effect.PROCESSING) { if (!speakerEqRestartJamesDsp()) return "JamesDSP didn't open again"; e = speakerEqEffect() }
        }
        if (e == SpeakerEq.Effect.OFF) { TapHelper.pressId(":id/power_toggle", pkg); e = speakerEqEffect() }
        if (e != SpeakerEq.Effect.PROCESSING) return "its settings are in, but Android's sound service doesn't show JamesDSP processing (${if (e == SpeakerEq.Effect.OFF) "its effect is there but off" else "its effect is in no sound chain"})"
        note("$SPK: JamesDSP is processing sound: its effect is enabled on audio session ${SpeakerEq.effectSession(flinger()) ?: "?"} (Android's sound service, read back)", problem = false)
        proven += SpeakerEq.PACKAGE
        // Left with Home (never closed): JamesDSP has to keep running to process sound.
        MainScreen.input("keyevent 3"); Thread.sleep(800)
        return null
    }

    private const val SPK = "Speaker EQ"

    /**
     * Jdsp4rp5 0.3 + its bundled JamesDSP 1.6.8, crawled by hand on the Flip 2 (2 Dec): maps/it.kokoko3k.jdsp4rp5/crawl-0.3-flip2
     * (02_main, 03_after_enable_state, 06_boot_switch_on) and maps/james.dsp/crawl-flip2 (02_main_top, 20_main_geq_set,
     * 23_more_options, 37_presets_dialog_two_presets, 38_after_tap_test_preset, 22/42/44 Legacy mode, 35/40 sound service).
     * Every step reads first and changes only what isn't set, so a second run changes nothing.
     */
    val SPEAKER_EQ_SETUP = Script(SpeakerEq.NAME, SpeakerEq.PACKAGE, permissions = listOf("POST_NOTIFICATIONS"), skip = { _ -> speakerEqSkip() }) { _ ->
        listOf(
            // Neither app is force-stopped by the run from here on: a stopped app gets no boot signal (its start at boot),
            // and JamesDSP only processes sound while it runs.
            Step.Do { keepRunning += SpeakerEq.PACKAGE; keepRunning += SpeakerEq.JAMESDSP; null },
            Step.WaitFor("^Enable JDSP$", 20_000, why = "Jdsp4rp5 didn't open"),
            Step.Do { speakerEqEnable() },
            Step.Do { speakerEqBoot() },
            Step.Do { speakerEqJamesDsp() }
        )
    }

    // Also on an Obtainium the owner already had (owner, 27 Nov: the import is automatic, never a by-hand line).
    val OBTAINIUM_SETUP =Script("Obtainium import", "dev.imranr.obtainium") { _ ->
        listOf(
            Step.WaitFor("^Welcome$|^Note$|^Apps$|Some errors occurred", 20_000, optional = true),
            // 75k (RP5 75g, Obtainium 1.2.5 then 1.7.5): over the Apps page come, in any order, "Welcome", "Note" and "Some errors occurred ..."
            // boxes (its start-up update check: no network / GitHub rate limit). Each is logged and answered until "Apps" shows.
            // 75t (AYANEO Pocket Air Mini, Obtainium 1.7.5): there the Welcome box hides the Apps tab, so "Apps" was waited for before the
            // box was answered and never showed. The boxes are answered first, then "Apps" is waited for.
            Step.Do { obtainiumClearBoxes() },
            Step.WaitFor("^Apps$", 15_000),
            // Owner's flow (27 Nov): the settings cog (top right) > Import/Export > "Obtainium import" > the JSON file, which
            // Set Up has just downloaded: the Emulation Pack's latest release JSON, saved in Download under its own name (obtainiumFile).
            Step.Do { if (TapHelper.press("^Settings$", exact = true, pkg = OBTAINIUM, scroll = false) || pressOverflowLike(OBTAINIUM, "Settings")) null else "couldn't find its Settings (cog) button" },
            Step.WaitFor("Import/export", 10_000),
            Step.Find("Import/export"),
            Step.WaitFor("^Obtainium import$", 10_000),
            Step.Press("Obtainium import", scroll = false),
            Step.PickDownload(obtainiumFile),
            // What Obtainium says to the file (a confirm box, "N apps imported", or errors such as GitHub's hourly limit: RG557
            // and Duo showed "Select all (1)" after the run had used up the limit). Its words go to the log either way.
            Step.Pause(2_500),
            Step.IfShown("^(Import|Continue|OK|Okay|Yes)$", listOf(Step.Do { TapHelper.press("^(Import|Continue|OK|Okay|Yes)$", exact = true, pkg = OBTAINIUM, scroll = false); null }, Step.Pause(2_000)), inPkg = OBTAINIUM),
            Step.Pause(3_000),
            Step.Do { obtainiumSaid("after the file"); null },
            Step.Pause(1_500),
            Step.Press("Back", scroll = false, optional = true), Step.Pause(1_200),
            Step.GamepadKey(4), Step.Pause(1_500),
            // Its import adds the apps one by one: up to 90 s for more than itself (with fresh reads in waitFor).
            Step.WaitFor("Select all \\(([2-9]|\\d\\d)", 90_000, optional = true),
            Step.WaitFor("Select all \\(\\d+", 15_000),
            // Owner: apps must be listed AND selected: "Select all" shows more than 1, else it didn't work.
            Step.Do {
                if (TapHelper.sees("Select all \\(([2-9]|\\d\\d)", OBTAINIUM)) null
                else { obtainiumSaid("on its Apps page"); "its import listed only Obtainium itself (\"Select all (1)\"): the apps weren't added" }
            }
        )
    }

    private const val OBTAINIUM = "dev.imranr.obtainium"
    private const val CANNOLI = "dev.cannoli.scorza"

    /** The Emulation Pack file in Download/ that Obtainium imports: RJNY's own release JSON under its own name (set by Set Up). */
    @Volatile var obtainiumFile: String = "obtainium-emulation-pack.json"

    /**
     * 75k: Obtainium's start-up boxes over its Apps page, in any order ("Welcome", "Note", "Some errors occurred ..." with Okay /
     * Dismiss), are logged and answered until "Apps" shows (up to 40 s). Always returns null (the next WaitFor judges).
     */
    private fun obtainiumClearBoxes(): String? {
        val end = System.currentTimeMillis() + 40_000
        var quiet = 0
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            TapHelper.freshen()
            val error = TapHelper.sees("Some errors occurred", OBTAINIUM)
            val box = error || TapHelper.sees("^(Welcome|Note)$", OBTAINIUM)
            if (box) {
                quiet = 0
                if (error) {
                    val t = TapHelper.screen(OBTAINIUM).map { it.text.trim() }.filter { it.isNotBlank() }.distinct().take(20).joinToString(" | ")
                    Log.i(TAG, "Obtainium error box: $t")
                    note("Obtainium showed a box (dismissed): ${t.take(400)}", problem = false)
                }
                if (!TapHelper.press("^Okay$", exact = true, pkg = OBTAINIUM, scroll = false)) TapHelper.press("^Dismiss$", exact = true, pkg = OBTAINIUM, scroll = false)
                Thread.sleep(2_000)
            } else if (TapHelper.sees("^Apps$", OBTAINIUM)) {
                if (++quiet >= 2) return null // seen twice, 1.5 s apart: no box is about to come
                Thread.sleep(1_500)
            } else Thread.sleep(1_000)
        }
        return null
    }


    /** Logs what Obtainium shows (its import answer or errors), for the next look. */
    private fun obtainiumSaid(where: String) {
        val t = TapHelper.screen(OBTAINIUM).map { it.text.trim() }.filter { it.isNotBlank() }.distinct().take(20).joinToString(" | ")
        Log.i(TAG, "Obtainium $where: $t")
        if (Regex("(?i)rate limit|limit|error|failed|couldn").containsMatchIn(t)) note("Obtainium $where: $t", problem = false)
    }

    /** A top-bar button found by its name as a content-desc ("Settings" cog), else the end-most button of the top bar. */
    private fun pressOverflowLike(pkg: String, name: String): Boolean {
        TapHelper.freshen()
        val items = TapHelper.screen(pkg)
        items.firstOrNull { it.clickable && it.text.equals(name, ignoreCase = true) }?.let { return TapHelper.tapAt(it.bounds.exactCenterX(), it.bounds.exactCenterY()) }
        // Review finding 24: in dp (top above 90 dp, 24-72 dp), so a 960x720 Konkr and a 1920x1080 Duo agree.
        val density = try { MainScreen.size().density } catch (_: Exception) { 2f }
        val top = PickRules.topBarButtons(items.map { box(it) }, density)
        return top.maxByOrNull { it.right }?.let { TapHelper.tapAt((it.left + it.right) / 2f, (it.top + it.bottom) / 2f) } ?: false
    }

    private fun noTurnip(pad: Pad): String? =
        if (pad.turnipZip.isBlank()) "no Turnip driver (not an Adreno handheld, or it wasn't downloaded)" else null

    /**
     * Newest Mr Purple Turnip (Adreno only), from Download/: each emulator's own driver manager
     * imports the adrenotools zip and selects it. Mapped on the Flip 2, 23 Nov (T30).
     */
    /**
     * Build 72 (BUILD72_SPEC 4, 7.3): Eden's Turnip by file, no taps. The zip goes to files/gpu_drivers and config.ini gets
     * driver_path\default=false and driver_path=<zip> (maps/dev.eden.eden_emulator/EDEN_CRAWL_1f6734c_rp6.md; the restored
     * config with those two lines was read by Eden in that crawl). Read back by [edenConfig].
     */
    val EDEN_TURNIP = edenTurnip(EDEN_PKG, "Eden")
    val EDEN_NIGHTLY_TURNIP = edenTurnip(PackExtras.EDEN_NIGHTLY, "Eden Nightly")
    val EDEN_DUO_TURNIP = edenTurnip(DualScreenApps.EDEN_DUO, "Eden Duo") // Lemon isn't here: it brings its own driver ("Lemon-Ade GPU driver built in")

    private fun edenTurnip(pkg: String, app: String) = Script("$app Turnip", pkg, skip = { noTurnip(it) }) { pad ->
        if (pad.turnipZip.isBlank()) emptyList() else listOf(
            Step.WaitFor("Search games|No files were found|$EDEN_NO_KEYS", 20_000, optional = true),
            Step.Do { edenConfig(deepScan = false, driver = pad.turnipZip, pkg = pkg, app = app) }
        )
    }
    val AZAHAR_TURNIP = azaharTurnip("org.azahar_emu.azahar", "Azahar")
    val AZAHAR_PLUS_TURNIP = azaharTurnip(AZAHAR_PLUS, "AzaharPlus")
    val AZAHAR_LIME_TURNIP = azaharTurnip(AZAHAR_LIME, "AzaharPlus (built in)") { limeNotPlus() }
    private fun azaharTurnip(pkg: String, app: String, more: () -> String? = { null }) = Script("$app Turnip", pkg, skip = { noTurnip(it) ?: more() }) { pad ->
        if (pad.turnipZip.isBlank()) emptyList() else listOf(
            Step.WaitFor("^Options$", 20_000),
            Step.Press("Options", scroll = false),
            Step.Find("GPU Driver Manager"),
            // "System GPU driver" is also on the Options page, so wait for that page (its "Install
            // alternative drivers" line) to go; press again if the first press didn't open it.
            Step.Pause(2_500),
            Step.IfShown("^Install alternative drivers", listOf(Step.Press("GPU Driver Manager", scroll = false), Step.Pause(2_500))),
            Step.WaitGone("^Install alternative drivers", 10_000),
            Step.WaitFor("System GPU driver", 10_000),
            // 76c (RG 55G1, Azahar 2127.1): leaving its GPU Driver Manager for the file picker while the list holds only the system driver crashes
            // Azahar itself (DriverViewModel.onCloseDriverManager, index -1). A stop here is not an error: the outcome below says what happened.
            Step.Try(listOf(
                Step.IfNotShown(Regex.escape(turnipVersionHint(pad.turnipZip)), listOf(
                    Step.PressId(":id/button_install"),
                    Step.PickDownload(pad.turnipZip),
                    Step.WaitFor(Regex.escape(turnipVersionHint(pad.turnipZip)), 30_000)
                ))
            )),
            // Build 72 (BUILD72_SPEC 8.1; owner's route, maps/org.azahar_emu.azahar/crawl-2127.0.1-duo/gpu-route/08-after-zip-pick.xml,
            // 09-select-turnip.xml): the new driver card's radio must be the checked one, not "System GPU driver".
            Step.Pause(1_500),
            Step.Do { azaharTurnipOutcome(turnipVersionHint(pad.turnipZip), pkg, app) }
        )
    }

    /**
     * GammaOS fork (owner, 30 Nov): Azahar RF ships its own Turnip ("Turnip for Azahar v15", in the APK: assets/gpu_driver +
     * lib/arm64-v8a/libvulkan_freedreno.so), which improves speed and fixes graphics, so that one is selected. On GammaOS,
     * GammaOS's own Turnip ([GammaOs.turnipZip], put in Download by Set Up) is installed beside it, for the user to switch to.
     * Runs on every Adreno handheld, whichever Turnip choice was made for the other emulators.
     */
    /** Set by Set Up from ro.hardware.vulkan: Turnip (Azahar RF's own included) only works on Adreno GPUs. */
    @Volatile var adreno = false
    val AZAHAR_RF_TURNIP = Script("Azahar RF Turnip", AZAHAR_RF, skip = { if (adreno) null else "not an Adreno GPU" }) { _ ->
        val gz = GammaOs.turnipZip
        listOf(
            Step.WaitFor("^Options$", 20_000),
            Step.Press("Options", scroll = false),
            Step.Find("GPU Driver Manager"),
            Step.Pause(2_500),
            Step.IfShown("^Install alternative drivers", listOf(Step.Press("GPU Driver Manager", scroll = false), Step.Pause(2_500))),
            Step.WaitGone("^Install alternative drivers", 10_000),
            Step.WaitFor("System GPU driver", 10_000)
        ) + (if (gz.isBlank()) emptyList() else listOf(
            Step.IfNotShown("GammaOS Turnip", listOf(
                Step.PressId(":id/button_install"),
                Step.PickDownload(gz),
                Step.WaitFor("GammaOS Turnip", 30_000, optional = true),
                Step.Do { if (waitFor("GammaOS Turnip", 1_000, AZAHAR_RF)) null else { note("Azahar RF: GammaOS's Turnip didn't show in its driver list"); null } }
            ))
        )) + listOf(
            Step.Pause(1_500),
            Step.Do { azaharDriverSelected(AZAHAR_RF, DriverRules.BUNDLED) },
            Step.GamepadKey(4), Step.Pause(1_500)
        )
    }


    /**
     * 76c: after the install attempt. Azahar's driver manager on screen with the driver selected = done (read back, then Back). Azahar gone or
     * not on its driver manager (its own crash) = a plain note (the driver is left to the user), never an error, nothing left half-done.
     */
    private fun azaharTurnipOutcome(hint: String, pkg: String = "org.azahar_emu.azahar", app: String = "Azahar"): String? {
        TapHelper.freshen()
        val onManager = TapHelper.sees("System GPU driver", pkg)
        val has = TapHelper.sees(Regex.escape(hint), pkg)
        if (!Build75xRules.azaharTurnipUsable(onManager, has)) {
            note("$app: Turnip was not set. " + Build75xRules.AZAHAR_TURNIP_CRASH_NOTE, problem = false)
            return null
        }
        azaharDriverSelected(pkg, hint = hint)?.let { return it }
        MainScreen.input("keyevent 4"); Thread.sleep(1_500)
        return null
    }

    /**
     * The checked :id/radio_button is a driver card's (pressed once if none is), by [DriverRules]; its name logged as the proof.
     * [want]: the card that must end up selected (Azahar RF: its own bundled Turnip); null = the only installed one.
     */
    private fun azaharDriverSelected(pkg: String = "org.azahar_emu.azahar", want: Regex? = null, hint: String? = null): String? {
        fun look(): Pair<List<TapHelper.Item>, List<DriverRules.Row>> {
            TapHelper.freshen()
            val items = TapHelper.screen(pkg)
            return items to items.map { DriverRules.Row(it.text, it.viewId, it.checked) }
        }
        var (items, rows) = look()
        // 76y50 (RG DDS, Azahar RF's card renamed "Turnip A650 Azahar v53"): no card by that name = judged by what is selected, below.
        val card = want?.let { w -> DriverRules.cards(rows).firstOrNull { w.containsMatchIn(it.second) } }
        if (want != null && card != null) {
            if (rows[card.first].checked != true) {
                val r = items[card.first]
                TapHelper.tapAt(r.bounds.exactCenterX(), r.bounds.exactCenterY()); Thread.sleep(1_200)
                val again = look(); items = again.first; rows = again.second
            }
            val on = DriverRules.cards(rows).firstOrNull { (i, n) -> rows[i].checked == true && want.containsMatchIn(n) }?.second
                ?: return "its own driver's radio didn't read back as selected"
            note("$pkg: GPU driver $on selected (read back)", problem = false)
            return null
        }
        if (DriverRules.cards(rows).none { !it.second.equals(DriverRules.SYSTEM, true) }) return "its GPU Driver Manager lists no installed driver"
        DriverRules.toSelect(rows, hint)?.let { i ->
            val r = items[i]
            TapHelper.tapAt(r.bounds.exactCenterX(), r.bounds.exactCenterY()); Thread.sleep(1_200)
            val again = look(); items = again.first; rows = again.second
        }
        val on = DriverRules.selected(rows) ?: return "its driver card's radio didn't read back as selected"
        note("${if (want == null) "Azahar" else pkg}: GPU driver $on selected (read back)", problem = false)
        return null
    }
    val DOLPHIN_TURNIP = dolphinTurnip(DOLPHIN_PKG, "Dolphin", "Dolphin Emulator")
    val DOLPHIN_CS_TURNIP = dolphinTurnip(PackExtras.DOLPHIN_CS, "DolphinCS", "DolphinCS")
    private fun dolphinTurnip(pkg: String, app: String, title: String) = Script("$app Turnip", pkg, skip = { noTurnip(it) }) { pad ->
        if (pad.turnipZip.isBlank()) emptyList() else listOf(
            Step.WaitFor(title, 20_000),
            Step.PressId(":id/menu_settings"),
            Step.WaitFor("Graphics Settings", 10_000),
            Step.Press("Graphics Settings", scroll = false),
            Step.Find("GPU Driver"),
            Step.WaitFor("Select the GPU driver", 10_000),
            Step.IfShown("Select the GPU driver", listOf(
                Step.IfNotShown(Regex.escape(turnipVersionHint(pad.turnipZip)), listOf(
                    Step.PressId("android:id/button1"),
                    Step.PickDownload(pad.turnipZip),
                    Step.Pause(4_000),
                    // Proof: the box closes to install; opened again, it names the driver in use.
                    Step.IfNotShown("Select the GPU driver", listOf(Step.Find("GPU Driver"), Step.WaitFor("Select the GPU driver", 10_000))),
                    Step.WaitFor(Regex.escape(turnipVersionHint(pad.turnipZip)), 10_000, optional = true),
                    Step.IfNotShown(Regex.escape(turnipVersionHint(pad.turnipZip)), listOf(
                        Step.WaitFor("Turnip", 2_000, why = "the Turnip driver doesn't show as installed"),
                        Step.Do { note("$app Turnip: it shows a Turnip driver, but not which version"); null }
                    ))
                )),
                Step.IfShown("Select the GPU driver", listOf(Step.PressId("android:id/button2")))
            )),
            Step.GamepadKey(4), Step.Pause(1_000), Step.GamepadKey(4), Step.Pause(1_500)
        )
    }
    /** "turnip_mrpurple_T30-toasted.adpkg.zip" -> "T30" (how the driver managers show its version). */
    fun turnipVersionHint(zip: String): String = Regex("(?i)_(T\\d+)").find(zip)?.groupValues?.get(1) ?: "Turnip"
    // GammaOS fork: Azahar RF's own-driver step only on GammaOS (elsewhere it keeps the Turnip it ships with, as 1.0.1).
    // 76y23 (owner, 11 Dec): Azahar RF keeps its own "Turnip for Azahar" on every handheld, not only GammaOS.
    val TURNIP = listOf(EDEN_TURNIP, EDEN_DUO_TURNIP, AZAHAR_TURNIP, AZAHAR_PLUS_TURNIP, AZAHAR_LIME_TURNIP, AZAHAR_RF_TURNIP, DOLPHIN_TURNIP, DOLPHIN_CS_TURNIP, EDEN_NIGHTLY_TURNIP)

    // Build 72 (BUILD72_SPEC 4): GOPHER64_SETUP removed. Its Slint screen never reaches a dump (WaitFor ^Gopher64$ could never
    // match: maps/io.github.gopher64.gopher64/GOPHER64_CRAWL_1.2.2_rp6.md); Gopher64 is by hand (manifest byHandText).

    private const val GOPHER64 = "io.github.gopher64.gopher64"

    /** Cocoon 3.12 first page's button, by any of the usual labels (RG557, test 57: not read in time). */
    private const val COCOON_GO = "OK|Next|Get started|Let.s go!?|Continue|Start|Begin|Go"

    // ---------------- Beacon Game Launcher (owner, 3 Dec) ----------------

    const val BEACON = "com.radikal.gamelauncher"

    /**
     * Beacon's platform types (its "Platform type" list, 1.8.15, mapped on the Powkiddy X55, 3 Dec), the games folder each uses,
     * and its players, first installed wins. "RA:<core>" = RetroArch with that core. Arcade has no type of its own in Beacon
     * (only "Custom", which needs a typed name), so it is left out.
     */
    private val BEACON_PLATFORMS = listOf(
        Triple("Nintendo - 3DS", "n3ds", listOf("org.azahar_emu.azahar", "io.github.rfandango.azahar", AZAHAR_PLUS, "io.github.lime3ds.android", "org.citra.emu")),
        Triple("Nintendo - 64", "n64", listOf("org.mupen64plusae.v3.fzurita.pro", "RA:mupen64plus_next_gles3")),
        Triple("Nintendo - DS", "nds", listOf("me.magnum.melonds", "me.magnum.melondualds", PackExtras.SEEDLESS, "com.dsemu.drastic", "RA:melonds")),
        Triple("Nintendo - Game Boy", "gb", listOf("RA:gambatte")),
        Triple("Nintendo - Game Boy Color", "gbc", listOf("RA:gambatte")),
        Triple("Nintendo - Game Boy Advance", "gba", listOf("RA:mgba")),
        Triple("Nintendo - GameCube", "gc", listOf("org.dolphinemu.dolphinemu", "org.dolphinemu.handheld", "org.dolphinemu.mmjr", PackExtras.DOLPHIN_CS)),
        Triple("Nintendo - Wii", "wii", listOf("org.dolphinemu.dolphinemu", "org.dolphinemu.handheld", "org.dolphinemu.mmjr", PackExtras.DOLPHIN_CS)),
        Triple("Nintendo - Wii U", "wiiu", listOf("info.cemu.cemu", DualScreenApps.WATERMELONU)),
        Triple("Nintendo - Switch", "switch", listOf("dev.eden.eden_emulator", PackExtras.EDEN_NIGHTLY)),
        Triple("Nintendo Entertainment System", "nes", listOf("RA:nestopia")),
        Triple("Super Nintendo Entertainment System", "snes", listOf("RA:snes9x")),
        Triple("Sega 32X", "sega32x", listOf("RA:picodrive")),
        Triple("Sega CD", "segacd", listOf("RA:genesis_plus_gx")),
        Triple("Sega Dreamcast", "dreamcast", listOf("io.recompiled.redream", "com.flycast.emulator", "RA:flycast")),
        Triple("Sega Game Gear", "gamegear", listOf("RA:genesis_plus_gx")),
        Triple("Sega Genesis", "genesis", listOf("RA:genesis_plus_gx")),
        Triple("Sega Master System", "mastersystem", listOf("RA:genesis_plus_gx")),
        Triple("Sega Saturn", "saturn", listOf("org.devmiyax.yabasanshioro2.pro", "RA:yabasanshiro")),
        Triple("Sony - PlayStation", "psx", listOf("com.github.stenzek.duckstation", "com.nanodata.armsx", "RA:swanstation")),
        Triple("Sony - PlayStation 2", "ps2", listOf("xyz.aethersx2.android", "xyz.aethersx2.cturnip", "com.armsx2", PackExtras.ARMSX2_NIGHTLY)),
        Triple("Sony - PlayStation Portable", "psp", listOf("org.ppsspp.ppssppgold", "org.ppsspp.ppsspp")),
        Triple("Sony - Playstation Vita", "psvita", listOf("org.vita3k.emulator")),
        Triple("TurboGrafx 16", "pcengine", listOf("RA:mednafen_pce_fast", "RA:mednafen_pce")),
        Triple("TurboGrafx CD", "pcenginecd", listOf("RA:mednafen_pce_fast", "RA:mednafen_pce")),
        Triple("Neo Geo", "neogeo", listOf("RA:fbneo")),
        Triple("Neo Geo Pocket", "ngp", listOf("RA:mednafen_ngp")),
        Triple("Neo Geo Pocket Color", "ngpc", listOf("RA:mednafen_ngp"))
    )

    private fun installedSet(): Set<String> = try {
        ShizukuShell.run("pm list packages").text.lines().map { it.trim().removePrefix("package:") }.filter { it.isNotEmpty() }.toSet()
    } catch (_: Exception) { emptySet() }

    /** (Beacon type, games folder, player) for every system with games and an installed player. */
    fun beaconPlatforms(cardRoot: String): List<Triple<String, java.io.File, String>> {
        val have = installedSet()
        return BEACON_PLATFORMS.mapNotNull { (type, system, players) ->
            val dir = RomFolders.find(cardRoot, system)?.takeIf { hasGame(it) } ?: return@mapNotNull null
            val player = players.firstOrNull { p -> if (p.startsWith("RA:")) "com.retroarch.aarch64" in have else p in have } ?: return@mapNotNull null
            Triple(type, dir, player)
        }
    }

    /** Changes when the platforms Beacon would get change: a new system or player runs its setup again. */
    fun beaconKey(cardRoot: String): String = Integer.toHexString(
        beaconPlatforms(cardRoot).map { it.first + "=" + it.second.name + "=" + it.third }.sorted().joinToString("|").hashCode())

    /** Beacon draws its "add" buttons without a label: the clickable item with no text nearest the bottom-right corner. */
    private fun beaconPlus(): String? {
        TapHelper.freshen()
        val sz = MainScreen.size(); val w = sz.width; val h = sz.height
        // Only a small, roughly square button (X55: 77x77): with six platforms listed, a list row was taken for it and the
        // GBA platform's edit page opened (X55, 3 Dec; nothing was saved).
        val small = w / 8
        val hit = TapHelper.screen(BEACON).filter { it.clickable && it.text.isBlank() && it.bounds.centerX() > w / 2 && it.bounds.centerY() > h / 2 &&
                it.bounds.width() in 20..small && it.bounds.height() in 20..small && it.bounds.width() <= it.bounds.height() * 3 / 2 }
            .maxByOrNull { it.bounds.centerX() + it.bounds.centerY() } ?: return "its + button wasn't found"
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        return null
    }

    /** True on a platform's edit page (it has Delete and Save), which must never be changed: Back, nothing saved. */
    private fun beaconLeaveEditPage(): String? {
        TapHelper.freshen()
        if (!TapHelper.screen(BEACON).any { it.text.trim().equals("Delete", true) }) return null
        MainScreen.input("keyevent 4")
        Thread.sleep(1_500)
        return "its + button opened a platform's edit page instead; left it unchanged"
    }

    /** The lowest item reading [regex] (Beacon's "Add Platform" is both the page title and the button at its foot). */
    private fun beaconTapLowest(regex: String): String? {
        TapHelper.freshen()
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val hit = TapHelper.screen(BEACON).filter { re.matches(it.text.trim()) }.maxByOrNull { it.bounds.top } ?: return "\"$regex\" wasn't on screen"
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        return null
    }

    /** The platforms Beacon already has (Settings > Platforms lists them by type name). */
    // A longer list scrolls (X55: six rows fill the pane), so the row finder looks down it too.
    private fun beaconHas(type: String): Boolean = TapHelper.screen(BEACON).any { it.text.trim().equals(type, ignoreCase = true) } ||
        try { findRow("^" + Regex.escape(type) + "$", BEACON, 8) } catch (_: Exception) { false }

    /**
     * Beacon (closed source, paid; mapped on the Powkiddy X55, 3 Dec, Beacon 1.8.15). It has no import: each platform is added by
     * hand, Settings (Y) > Platforms > + (bottom right, no label) > Platform type (a list; choosing one clears the player) >
     * Player app (every installed app, its package name under its name) > ROMs folder (Android's folder picker) > Add Platform.
     * One platform per system with games and an installed player. A platform it already lists is left as it is.
     */
    val BEACON_SETUP = Script("Beacon setup", BEACON, grantLabel = "Beacon",
        skip = { pad -> if (RomFolders.romsRoot(pad.cardRoot) == null) NO_ROMS else if (beaconPlatforms(pad.cardRoot).isEmpty()) "no system with games has a player installed yet" else null }) { pad ->
        val list = beaconPlatforms(pad.cardRoot)
        listOf(
            // Its first screen (empty home, or the library) shows the Y > Settings hint at the foot.
            // A notice box over its first screen (X55, 3 Dec: a box with only Close and a link) is closed, never its link.
            Step.WaitFor("^Settings$|^Platforms$|^Close$", 60_000),
            Step.Pause(1_500),
            Step.IfShown("^Close$", listOf(Step.Press("^Close$", scroll = false), Step.WaitFor("^Settings$|^Platforms$", 20_000))),
            Step.Pause(1_000),
            Step.IfNotShown("^Platforms$", listOf(Step.Press("^Settings$", scroll = false), Step.WaitFor("^Platforms$", 10_000))),
            Step.Press("^Platforms$", scroll = false),
            Step.Pause(2_000)
        ) + list.mapIndexed { i, p -> i to p }.flatMap { (i, p) ->
            val (type, dir, player) = p
            val ra = player.startsWith("RA:")
            val pkgName = if (ra) "com.retroarch.aarch64" else player
            listOf(Step.Do {
                onNote?.invoke("Beacon: platform ${i + 1} of ${list.size} ($type)", false)
                if (beaconHas(type)) { Log.i(TAG, "Beacon already has $type"); return@Do null }
                runSteps(listOf(
                    Step.Do { beaconPlus() },
                    Step.Pause(1_500),
                    Step.Do { beaconLeaveEditPage() },
                    Step.WaitFor("^Platform type$", 10_000),
                    Step.Pause(800),
                    Step.Press("^Platform type$", scroll = false),
                    Step.Pause(1_200),
                    Step.Find("^" + Regex.escape(type) + "$", maxSwipes = 20),
                    Step.Pause(1_200),
                    Step.WaitFor("^Player app$", 10_000),
                    Step.Press("^Player app$", scroll = false),
                    Step.Pause(1_200),
                    Step.Find("^" + Regex.escape(pkgName) + "$", maxSwipes = 30),
                    Step.Pause(1_500),
                    // X55, 3 Dec: a player Beacon doesn't know for that type (Azahar for 3DS) brings "Warning … not recognised by the
                    // system … 'Use custom launch'" with OK. It still works; noted so the user can check it starts games.
                    Step.IfShown("not recognised by the system", listOf(
                        Step.Do { onNote?.invoke("Beacon: it doesn't know $pkgName as a $type player; check a game starts, or use its custom launch", false); null },
                        Step.Press("^OK$", scroll = false), Step.Pause(1_200)))
                ) + (if (ra) listOf(
                    // RetroArch adds a "RetroArch Core" field (X55, 3 Dec): a list of the buildbot core names with "Search core" at
                    // its top. Type the name, then the result row (the lowest match: the search box reads the same text).
                    Step.WaitFor("^RetroArch Core$", 10_000),
                    Step.Press("^RetroArch Core$", scroll = false),
                    Step.WaitFor("^Search core$", 10_000),
                    Step.Press("^Search core$", scroll = false),
                    Step.Pause(800),
                    Step.TypeText(player.removePrefix("RA:")),
                    Step.Pause(1_500),
                    // Beacon 1.9.0.2 on the Thor (3 Dec): the keyboard opens full screen over the list; Back once hides it (only if shown: a Back
                    // with no keyboard would close the list).
                    Step.Do { if (sh("dumpsys input_method | grep -c mInputShown=true").trim() != "0") { MainScreen.input("keyevent 4"); Thread.sleep(1_200) }; null },
                    Step.Do { beaconTapLowest("^" + Regex.escape(player.removePrefix("RA:")) + "$") },
                    Step.WaitGone("^Search core$", 10_000, why = "its core list didn't close after picking ${player.removePrefix("RA:")}"),
                    Step.Pause(1_000)
                ) else emptyList()) + listOf(
                    Step.Press("^ROMs folder$", scroll = false),
                    pickIn(dir),
                    Step.WaitFor("^Add Platform$", 20_000),
                    Step.Pause(1_000),
                    Step.Do { beaconTapLowest("^Add Platform$") },
                    // It reads the folder, then goes back to the platform list.
                    Step.WaitGone("^Platform type$", 300_000, why = "it didn't go back to its platform list after Add Platform"),
                    Step.Pause(2_000)
                ), BEACON)
            })
        }
    }

    // ---------------- DigiBit Play (owner, 5 Dec; 76o) ----------------
    // Godot 4, no accessibility tree, but DEBUGGABLE: its settings file is read and written with `run-as`. The cfg merge is
    // DigiBitCfg.merge (unit tested); games are left alone (its "Scan folder" is by hand).

    const val DIGIBIT = DigiBitCfg.PACKAGE
    private const val DIGIBIT_TMP = "/data/local/tmp/rgf_digibit_settings.cfg"

    /** What goes into DigiBit's settings.cfg for this card: [paths] per DigiBit platform id, [trees], [emus] (id -> JSON entry), [esde] folder or null. */
    class DigiBitPlan(val paths: Map<String, List<String>>, val trees: Map<String, String>, val emus: Map<String, String>, val esde: String?, val noPlayer: List<String>)

    /** Every system with games on the card ([hasGame]) gets its folder; its emulator is the first installed player RGF knows for it. */
    fun digibitPlan(cardRoot: String): DigiBitPlan {
        val have = installedSet()
        val paths = linkedMapOf<String, List<String>>(); val trees = linkedMapOf<String, String>(); val emus = linkedMapOf<String, String>()
        val noPlayer = mutableListOf<String>()
        for (sys in DigiBitCfg.SYSTEMS) {
            val dir = RomFolders.find(cardRoot, sys.folderKey)?.takeIf { hasGame(it) } ?: continue
            paths[sys.id] = listOf(dir.path.replace('\\', '/'))
            val parent = dir.parentFile
            val root = RomFolders.rootOf(dir)
            if (parent != null && parent.path.replace('\\', '/') != root) {
                val vol = if (root.startsWith("/storage/emulated/")) "primary" else root.substringAfterLast('/')
                trees[parent.path.replace('\\', '/')] = DigiBitCfg.treeUri(vol, RomFolders.relPath(parent))
            }
            val player = sys.players.firstOrNull { it.pkg in have }
            if (player != null) emus[sys.id] = player.json() else noPlayer += sys.id
        }
        val esde = listOf(cardRoot, RomFolders.INTERNAL).map { AppHome.dir(it, "ES-DE") }.firstOrNull { it.isDirectory }?.path?.replace('\\', '/')
        return DigiBitPlan(paths, trees, emus, esde, noPlayer)
    }

    /** Changes when the systems or players DigiBit would get change: a new system or player runs its setup again. */
    fun digibitKey(cardRoot: String): String = Integer.toHexString(digibitPlan(cardRoot).let { it.paths.toString() + it.emus.toString() }.hashCode())

    /** Force-stop DigiBit, read files/settings.cfg with run-as (none yet = a fresh one), merge, write it back, read it back. Null = done, else why not. */
    private fun digibitWrite(cardRoot: String): String? {
        val plan = digibitPlan(cardRoot)
        if (plan.paths.isEmpty()) return null
        val pkg = DIGIBIT
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(1_000)
        note("DigiBit Play: closed it so its settings can be written", problem = false)
        // 76o Duo test: over Retroid's root service run-as refuses to run as root ("/data readable or writable by others"), so as
        // root the app's own folder is used directly, and new files get the app's owner and its folder's label.
        val root = ShizukuShell.run("id -u").text.trim() == "0"
        val home = "/data/data/$pkg"
        fun inApp(cmd: String) = if (root) ShizukuShell.run("cd $home && sh -c ${ShizukuShell.q(cmd)}")
            else ShizukuShell.run("run-as $pkg sh -c ${ShizukuShell.q(cmd)}")
        val probe = inApp("if [ -f files/settings.cfg ]; then echo HAVE; else echo NONE; fi")
        if (probe.err.contains("not debuggable", true) || probe.err.contains("unknown package", true) || probe.err.contains("is unknown", true))
            return "this DigiBit Play version keeps its settings closed to RGF Setup, so its settings were left as they are"
        val have = probe.text.trim()
        if (have != "HAVE" && have != "NONE") return "couldn't reach DigiBit Play's settings (${probe.err.take(80)}), so they were left as they are"
        val read = if (have == "HAVE") inApp("cat files/settings.cfg") else null
        if (read != null && (!read.ok || read.text.isBlank())) return "couldn't read DigiBit Play's settings, so they were left as they are"
        val old = read?.text
        note(if (old == null) "DigiBit Play: no settings file yet, a new one is written" else "DigiBit Play: read its settings file (${old.length} characters)", problem = false)
        // 76x (owner 7 Dec 2026): the game list too, so no Scan folder press per system (and its ES-DE artwork has games to show on).
        val games = digibitGames(plan.paths)
        val merged = DigiBitCfg.merge(old, plan.paths, plan.trees, plan.emus, plan.esde, games.mapValues { Build76xRules.digibitGameList(it.value) })
        val local = java.io.File(RomFolders.INTERNAL, "Download/.rgf_digibit_settings.cfg")
        try { local.parentFile?.mkdirs(); local.writeText(merged) } catch (e: Exception) { return "couldn't prepare DigiBit Play's settings file (${e.message})" }
        try {
            val keep = if (old != null) "cp files/settings.cfg files/settings.cfg.rgf-backup; " else ""
            val fixOwner = if (root) "; o=\$(stat -c %u:%g $home); c=\$(stat -c %C $home/files 2>/dev/null || stat -c %C $home); " +
                "chown \$o files files/settings.cfg files/settings.cfg.rgf-backup 2>/dev/null; chcon \$c files/settings.cfg files/settings.cfg.rgf-backup 2>/dev/null; true" else ""
            val w = ShizukuShell.run("cp ${ShizukuShell.q(local.path)} $DIGIBIT_TMP && chmod 644 $DIGIBIT_TMP")
            if (!w.ok) return "couldn't write DigiBit Play's settings (${w.err.take(120)})"
            val w2 = inApp("mkdir -p files; $keep" + "cat $DIGIBIT_TMP > files/settings.cfg$fixOwner")
            if (!w2.ok) return "couldn't write DigiBit Play's settings (${w2.err.take(120)})"
        } finally {
            local.delete()
            ShizukuShell.run("rm -f $DIGIBIT_TMP")
        }
        note("DigiBit Play: settings written (backup: files/settings.cfg.rgf-backup)", problem = false)
        val back = inApp("cat files/settings.cfg").text.replace("\r\n", "\n")
        if (back != merged) return "DigiBit Play's settings file read back different from what was written"
        note("DigiBit Play: read back OK: ${plan.paths.size} systems with games folders (${plan.paths.keys.joinToString(" ")}), ${plan.emus.size} with an emulator" +
            (if (plan.noPlayer.isEmpty()) "" else "; no known player for ${plan.noPlayer.joinToString(" ")} (choose it in DigiBit)") +
            (if (plan.esde != null) "; artwork from ${plan.esde}" else ""), problem = false)
        if (games.isNotEmpty()) note("DigiBit Play: game list written: ${games.values.sumOf { it.size }} games in ${games.size} systems (" +
            games.entries.joinToString(", ") { "${it.key} ${it.value.size}" } + "); a system you had already scanned keeps its own list", problem = false)
        // 76x5 (owner 7 Dec 2026: "or downloaded if no other front end"): no ES-DE = RGF's own Game Artwork folder, when the
        // Artwork page has filled it. Both are laid out like ES-DE (downloaded_media/<system>/covers ...).
        val artRoot = plan.esde ?: digibitOwnArtRoot(cardRoot)
        if (artRoot != null && games.isNotEmpty()) digibitArt(artRoot, games, root, home, ::inApp)
        else if (games.isNotEmpty()) { note("DigiBit Play: no pictures on this handheld yet. Artwork page > Get, then connect DigiBit Play there", problem = false); digibitArtCopied = 0 }
        return null
    }

    /** RGF's own artwork folder (Game Artwork, or RGF Artwork from before 76w) with pictures, on the card or internal storage. */
    private fun digibitOwnArtRoot(cardRoot: String): String? = listOf(cardRoot, RomFolders.INTERNAL).distinct()
        .firstNotNullOfOrNull { ArtFolder.existing(java.io.File(it)) }?.path?.replace('\\', '/')

    /**
     * 76x5: the Artwork page's "connect" for DigiBit Play: copies the pictures in [mediaRoot] (the folder holding downloaded_media)
     * into DigiBit, as Set Up does. Text for the page; throws with the reason when it can't.
     */
    fun digibitArtFrom(cardRoot: String, mediaRoot: String): String {
        val plan = digibitPlan(cardRoot)
        val games = digibitGames(plan.paths)
        if (games.isEmpty()) throw IllegalStateException("no games for DigiBit Play's systems were found on this card")
        ShizukuShell.run("am force-stop $DIGIBIT"); Thread.sleep(1_000)
        val root = ShizukuShell.run("id -u").text.trim() == "0"
        val home = "/data/data/$DIGIBIT"
        fun inApp(cmd: String) = if (root) ShizukuShell.run("cd $home && sh -c ${ShizukuShell.q(cmd)}")
            else ShizukuShell.run("run-as $DIGIBIT sh -c ${ShizukuShell.q(cmd)}")
        val probe = inApp("echo OK")
        if (probe.text.trim() != "OK") throw IllegalStateException("this DigiBit Play version keeps its files closed to RGF Setup")
        digibitArtCopied = -1
        digibitArt(mediaRoot, games, root, home, ::inApp)
        return when {
            digibitArtCopied > 0 -> "connected: $digibitArtCopied pictures copied into DigiBit Play"
            digibitArtCopied == 0 -> "connected: DigiBit Play already had every picture there is for its games"
            else -> throw IllegalStateException("the pictures couldn't be copied (see the log)")
        }
    }

    /** Any pixel not fully solid, checked on a 32 x 32 grid of the picture (enough for cut-out corners and see-through edges). */
    private fun seeThrough(bmp: android.graphics.Bitmap): Boolean {
        val w = bmp.width; val h = bmp.height
        if (w <= 0 || h <= 0) return false
        for (y in 0 until 32) for (x in 0 until 32) {
            if (android.graphics.Color.alpha(bmp.getPixel(x * (w - 1) / 31, y * (h - 1) / 31)) < 255) return true
        }
        return false
    }

    /** 76x4: DigiBit pictures copied in by RGF ([digibitArt]): how many, for the to-do line. -1 = not tried this run. */
    @Volatile var digibitArtCopied = -1

    /**
     * 76x4 (owner, Moto G57 7 Dec 2026: "Digi bit artwork has not worked"): DigiBit doesn't read ES-DE's pictures where they
     * are; its own Artwork > Art you already have > Import it copies them into its private files/covers. RGF does the same
     * copy, so no taps (DigiBit draws its own screens; Android can't see its buttons). Names as DigiBit's Import wrote them on
     * the Moto (3364 of 3364 matched, [Build76xRules.digibitArtFile]). A picture DigiBit already has is never replaced.
     */
    private fun digibitArt(esde: String, games: Map<String, List<Pair<String, String>>>, root: Boolean, home: String,
                           inApp: (String) -> ShizukuShell.Result) {
        val media = java.io.File(esde, "downloaded_media")
        if (!media.isDirectory) { note("DigiBit Play: no ES-DE pictures yet (${media.path} is empty), so none were copied", problem = false); digibitArtCopied = 0; return }
        val have = inApp("ls files/covers 2>/dev/null").text.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val stage = java.io.File(RomFolders.INTERNAL, "Download/.rgf_digibit_art")
        stage.deleteRecursively(); stage.mkdirs()
        val jobs = mutableListOf<Pair<java.io.File, String>>() // source picture -> DigiBit name without extension
        for ((pid, list) in games) {
            val sys = java.io.File(media, Build76xRules.digibitEsdeSystem(pid))
            if (!sys.isDirectory) continue
            for ((kind, _) in Build76xRules.DIGIBIT_ART_KINDS) {
                val dir = java.io.File(sys, kind)
                val byStem = (dir.listFiles() ?: continue).filter { it.isFile }.associateBy { it.name.substringBeforeLast('.') }
                for ((path, title) in list) {
                    val src = byStem[path.substringAfterLast('/').substringBeforeLast('.')] ?: continue
                    val base = Build76xRules.digibitArtFile(pid, title, kind, png = false).substringBeforeLast('.')
                    if ("$base.jpg" in have || "$base.png" in have) continue
                    jobs += src to base
                }
            }
        }
        if (jobs.isEmpty()) { note("DigiBit Play: no ES-DE pictures to add (it has them all, or ES-DE has none for these games)", problem = false); digibitArtCopied = 0; return }
        // Like DigiBit's own Import: screenshots and pictures with no see-through parts become .jpg; the rest stay .png.
        val made = java.util.concurrent.atomic.AtomicInteger()
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        try {
            jobs.map { (src, base) -> pool.submit {
                try {
                    val kind = src.parentFile?.name.orEmpty()
                    val bmp = android.graphics.BitmapFactory.decodeFile(src.path) ?: return@submit
                    val png = Build76xRules.digibitArtKeepsPng(kind, bmp.hasAlpha() && seeThrough(bmp))
                    java.io.File(stage, "$base.${if (png) "png" else "jpg"}").outputStream().use {
                        bmp.compress(if (png) android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.JPEG, 90, it)
                    }
                    bmp.recycle(); made.incrementAndGet()
                } catch (_: Throwable) { }
            } }.forEach { try { it.get() } catch (_: Exception) { } }
        } finally { pool.shutdown() }
        val tmp = "/data/local/tmp/rgf_digibit_art"
        try {
            val c = ShizukuShell.run("rm -rf $tmp; cp -r ${ShizukuShell.q(stage.path)} $tmp && chmod 755 $tmp && chmod 644 $tmp/*")
            if (!c.ok) { note("DigiBit Play: couldn't hand over its pictures (${c.err.take(100)})", problem = true); return }
            val fixOwner = if (root) "; o=\$(stat -c %u:%g $home); c=\$(stat -c %C $home/files); chown -R \$o files/covers; chcon -R \$c files/covers 2>/dev/null; true" else ""
            val w = inApp("mkdir -p files/covers; for f in $tmp/*; do b=\${f##*/}; [ -e files/covers/\$b ] || cp \$f files/covers/\$b; done$fixOwner")
            if (!w.ok) { note("DigiBit Play: couldn't copy its pictures (${w.err.take(100)})", problem = true); return }
            val now = inApp("ls files/covers | wc -l").text.trim().toIntOrNull() ?: 0
            digibitArtCopied = made.get()
            note("DigiBit Play: ${made.get()} pictures copied from ES-DE (${jobs.size} found for your games; it now has $now; read back)", problem = false)
        } finally {
            stage.deleteRecursively()
            ShizukuShell.run("rm -rf $tmp")
        }
    }

    /** 76x: each DigiBit system's games (path, title), read from its games folder(s) up to 3 folders deep. */
    private fun digibitGames(paths: Map<String, List<String>>): Map<String, List<Pair<String, String>>> =
        paths.mapNotNull { (id, folders) ->
            val exts = Build76xRules.DIGIBIT_EXTS[id] ?: return@mapNotNull null
            val list = folders.flatMap { f ->
                val dir = java.io.File(f)
                val rel = try { dir.walkTopDown().maxDepth(3).filter { it.isFile }.map { it.relativeTo(dir).path.replace('\\', '/') }.toList() } catch (_: Exception) { emptyList() }
                Build76xRules.digibitGames(f, rel, exts)
            }.distinctBy { it.first }
            if (list.isEmpty()) null else id to list
        }.toMap()


    // 76o (owner, 5 Dec): Retroid Launcher (Retroid's own front end). Its games folders are written into its database as root
    // (RetroidLauncherDb); its "Synchronize" per system is by hand. Only on handhelds that have it (it is a system app).
    const val RETROID_LAUNCHER = RetroidLauncherDb.PACKAGE

    /** Changes when a system gains or loses games, so a later run writes the new folders. */
    fun retroidLauncherKey(cardRoot: String): String = Integer.toHexString(RetroidLauncherDb.PLATFORMS.values
        .filter { s -> RomFolders.find(cardRoot, s)?.let { RomFolders.gameCount(it) > 0 } == true }.toString().hashCode())

    private fun retroidLauncherWrite(cardRoot: String): String? {
        val o = RetroidLauncherDb.apply(cardRoot)
        if (o.error != null) return "Retroid Launcher: " + o.error
        if (o.noPlatforms) { note("Retroid Launcher: it has no systems yet. Open it, press the download button (arrow), All, Download, then run Set Up again", problem = true); return null }
        note(if (o.set.isEmpty()) "Retroid Launcher: its games folders were already set" else "Retroid Launcher: games folders set for ${o.set.size} systems (${o.set.joinToString("; ")})", problem = false)
        return null
    }

    val RETROID_LAUNCHER_SETUP = Script("Retroid Launcher setup", RETROID_LAUNCHER,
        skip = { pad -> if (RomFolders.romsRoot(pad.cardRoot) == null) NO_ROMS else if (!PServer.available()) "Retroid's root service isn't on this handheld"
            // 28 Dec: never opened on this handheld = nothing to write into yet: a To do line, not "Didn't work".
            else if (!RetroidLauncherDb.opened()) RetroidLauncherDb.NOT_OPENED else null }, noOpen = true) { pad ->
        listOf(Step.Do { retroidLauncherWrite(pad.cardRoot) })
    }

    /** 76q (owner, 5 Dec): RG Home, Anbernic's launcher: each system's games folder, wherever it is, set with keys ([RgHome]). */
    val RG_HOME_SETUP = Script("RG Home setup", RgHome.PACKAGE, grantLabel = "RG Home",
        skip = { pad -> if (RgHome.plan(pad.cardRoot).isEmpty()) "no supported game on the card" else null }) { pad ->
        listOf(Step.Pause(3_000), Step.Do { RgHome.setUp(pad.cardRoot) })
    }

    /**
     * 76p (owner, 5 Dec): Anbernic's preinstalled explusalpha "EX" emulators (Imagine engine 1.5.58, crawled on the RG 55G1).
     * Their screens are drawn by the app (nothing readable), so the presses are screen positions, mapped at 1920x1080 only.
     * MEASURED n=1 (NES.emu, RG 55G1): a typed "Custom Path" shows the games but is NOT kept (gone after Exit or force-stop);
     * a folder chosen with "Browse For Folder" (Android's folder picker) IS kept, but only after the app's own Exit (a
     * force-stop loses it). So: Open Content > path bar > Browse For Folder > the card's folder > Allow > Back > Exit.
     * 76y54 (RG DDS, 1200x720): no positions any more, only controller keys (maps/com.explusalpha.NesEmu/route-*). The menu opens with
     * Open Content highlighted; Up from a list's first row is the path bar's arrow; Up from the main menu's first row is its last, Exit.
     */
    private fun exScript(pkg: String, name: String, system: String): Script {
        fun key(code: Int, ms: Long) = Step.Do { MainScreen.input("keyevent $code"); Thread.sleep(ms); null }
        // Not "blind": that flag is for first-run wizards (fresh installs only); this only picks a folder, safe to repeat (76p run 1:
        // all 9 were skipped as "only done on an install made by RGF Setup").
        return Script("$name setup", pkg, grantLabel = name,
            skip = { pad -> exSkip(pad, system) }) { _ ->
            listOf(
                Step.Pause(3_000),
                key(23, 2_000),         // Open Content
                key(19, 1_000),         // up to its path bar's arrow
                key(23, 1_800),         // -> File Locations, on Browse For Folder
                key(23, 2_500),         // -> Android's folder picker: proof that every key landed, nothing is picked without it
                Step.Do {
                    val end = System.currentTimeMillis() + 8_000
                    while (!TapHelper.sees("Use this folder|Show roots", PICKER) && System.currentTimeMillis() < end) { Thread.sleep(500); TapHelper.freshen() }
                    if (TapHelper.sees("Use this folder|Show roots", PICKER)) null else "its Browse For Folder page didn't open"
                },
                Step.PickRomFolder(system),
                Step.Pause(2_500),
                Step.Do { MainScreen.input("keyevent 4"); Thread.sleep(1_500); null }, // back to its main menu
                key(19, 1_000), key(23, 3_000), // up to Exit, the last row (writes its settings)
                Step.Do { if (String(ShizukuShell.run("pidof $pkg").out).isBlank()) null else "it didn't close with its Exit, so the folder may not be kept" }
            )
        }
    }

    /** Why an EX emulator is left alone: no games for it. */
    private fun exSkip(pad: Pad, system: String): String? {
        if (RomFolders.romsRoot(pad.cardRoot) == null) return NO_ROMS
        if (RomFolders.gameCount(RomFolders.find(pad.cardRoot, system)) == 0) return "no $system game on the card" // the wording MainViewModel logs as info, not ERROR (76p run 2)
        return null
    }

    val EX_SETUP: List<Script> = OwnApps.EX_APPS.map { (pkg, v) -> exScript(pkg, v.first, v.second) }

    /**
     * DigiBit Play 2.0 (crawled on the Retroid Pocket Duo, 5 Dec). No screen steps: the settings file is edited ([digibitWrite]).
     * The game list is not written: "Scan folder" in its Settings is a by-hand line.
     */
    val DIGIBIT_SETUP = Script("DigiBit Play setup", DIGIBIT,
        skip = { pad -> if (RomFolders.romsRoot(pad.cardRoot) == null) NO_ROMS else if (digibitPlan(pad.cardRoot).paths.isEmpty()) "no system DigiBit Play knows has games on the card" else null }) { pad ->
        listOf(
            Step.Pause(1_500),
            Step.Do { digibitWrite(pad.cardRoot) }
        )
    }

    /**
     * Cocoon FE (mapped on the Retroid Pocket Duo, 26 Nov; version 3.11). Its onboarding pages, each answered only if it shows:
     * language OK; default launcher, "Optimise Cocoon" (install-apps permission), play-time tracking (usage access), personalise,
     * service logins, full file access, scraping and the tutorial are skipped; "Screen check" (two-screen handhelds: is this the top
     * screen) is OK with "Swap main display" off, as Set Up drives the main screen; data folder = the card's Cocoon folder; Smart
     * folders; platform list downloaded; ROM folder = Roms (where most systems' games are), then it imports and finds the players
     * itself. Notifications are granted before it opens (as for every app; revoking them closes it), so it doesn't ask;
     * "Enhanced device access" is kept disabled.
     */
    val COCOON_SETUP = Script("Cocoon FE setup", "rip.moth.cocoonshell", grantLabel = "Cocoon", cardFolders = listOf("Cocoon"),
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)!!
        val pages = "Welcome to Cocoon|^Set as default launcher$|^Optimise Cocoon$|^Screen check$|^Play-time tracking$|^Data folder$|^Personalize$|" +
            "^Organization mode$|^Login to services$|^Platform database$|^Storage access$|^ROM folder$|^Pick your game players$|^Scraping$|" +
            "^Home screen grid$|^Setup complete$|^Enhanced device access$"
        // Its pages slide in: wait for the button, then press. Skip is the Y button on every page.
        // A finger tap: its pages slide in, and a press read a moment too early was lost (Duo, 26-27 Nov).
        fun tap(r: String) = listOf(Step.WaitFor(r, 10_000), Step.Pause(800), Step.Do { tapLabel(r, "rip.moth.cocoonshell") })
        fun skip(title: String) = Step.IfShown(title, listOf(Step.WaitFor("^Skip$", 10_000, optional = true), Step.Pause(800), Step.GamepadKey(100), Step.Pause(3_000)))
        listOf(
            Step.WaitFor(pages, 59_000, optional = true), // 72s (RP6 72r 1): an already set-up Cocoon opens on Home (clock): not a long wait
            // 3.12 (RG557, test 57): a new first page "Welcome to Cocoon! / Let's get you ready to go!" (no OK read in time).
            // Its button is tapped by whatever label it has; with none readable, A (its gamepad confirm), as Y is its Skip.
            Step.IfShown("Let.s get you ready to go", listOf(
                Step.WaitFor("^($COCOON_GO)$", 10_000, optional = true),
                Step.Pause(800),
                Step.IfShown("^($COCOON_GO)$", listOf(Step.Do { tapLabel("^($COCOON_GO)$", "rip.moth.cocoonshell") }, Step.Pause(3_000))),
                Step.IfShown("Let.s get you ready to go", listOf(Step.GamepadKey(96), Step.Pause(3_000))),
                Step.WaitFor(pages.replace("Welcome to Cocoon|", ""), 20_000, optional = true)
            )),
            // 3.11's first page (OK). Optional: in 3.12 "Welcome to Cocoon Shell!" may still be read after its new first page.
            Step.IfShown("Welcome to Cocoon", listOf(Step.WaitFor("^OK$", 10_000, optional = true), Step.Pause(800),
                Step.IfShown("^OK$", listOf(Step.Do { tapLabel("^OK$", "rip.moth.cocoonshell") }, Step.Pause(3_000))))),
            skip("^Set as default launcher$"),
            skip("^Optimise Cocoon$"),
            Step.IfShown("^Screen check$", listOf(*tap("^OK$").toTypedArray(), Step.Pause(3_000))),
            skip("^Play-time tracking$"),
            Step.IfShown("^Data folder$", listOf(
                // Build 72l (Rotate 72j red, RGF trace 20:51:10.711/.809): the title was readable 100 ms before its subtitle,
                // so the branch below read "No folder chosen yet" too early and skipped the pick. Its state is waited for first.
                Step.WaitFor("No folder chosen yet|^OK$", 10_000, optional = true),
                Step.IfShown("No folder chosen yet", listOf(
                    *tap("^Choose a folder$").toTypedArray(),
                    Step.PickFolder(AppHome.rel(pad.cardRoot, "Cocoon")),
                    Step.WaitFor("^Data folder$", 30_000),
                    Step.Pause(2_000)
                )),
                *tap("^OK$").toTypedArray(), Step.Pause(3_000)
            )),
            skip("^Personalize$"),
            Step.IfShown("^Organization mode$", listOf(*tap("^Smart folders$").toTypedArray(), Step.Pause(3_000))),
            skip("^Login to services$"),
            Step.IfShown("^Platform database$", listOf(
                // "Download now" slides in after the title: wait for it (it was read too early and never pressed, Duo 26 Nov).
                Step.WaitFor("^Download now$|^Finish$", 20_000),
                Step.IfShown("^Download now$", tap("^Download now$")),
                // 72r (Cocoon-72p, Flip 2): never parked. Re-opening a parked Cocoon made a NEW page "You already have 115
                // platforms / Continue" (never Finish) over the old one. Waited for in front (under a minute for 115 platforms;
                // "Downloading… N / 115" moving is progress), then Finish or Continue.
                Step.Pause(3_000),
                Step.WaitFor(COCOON_PLATFORMS_DONE, 300_000, why = "its platform list didn't download"),
                *tap("^(Finish|Continue)$").toTypedArray(), Step.Pause(3_000)
            )),
            // 72r (Cocoon-72p): 3.11 shows "✓ Permission granted" + Continue here (full file access already given): Continue.
            Step.IfShown("^Storage access$", listOf(
                Step.WaitFor("Permission granted|^Skip$|^Continue$", 10_000, optional = true),
                Step.IfShown("Permission granted", listOf(*tap("^Continue$").toTypedArray(), Step.Pause(3_000)))
            )),
            skip("^Storage access$"),
            Step.IfShown("^ROM folder$", listOf(
                Step.WaitFor("No directory selected|^Imported \\d+ games!?$|^Continue$", 20_000),
                Step.Do { cocoonPickAt = Build72cRules.logStamp(System.currentTimeMillis()); null },
                Step.IfShown("No directory selected", tap("^Select directory$") + Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms))),
                // 4,694 games took about a minute on the Duo.
                // Test 58 (Duo): the whole Cocoon setup ran in front for 3 min 20 s, mostly this import. Parked like the platform
                // list (owner, 27 Nov): the run goes on with the next app and comes back for Continue. Short imports just go on.
                Step.Pause(3_000),
                // Build 72m (Cocoon-72l): never parked. Re-opening a parked Cocoon made a NEW setup page at "ROM folder / No
                // directory selected" over the one that said "Imported 3846 games!". It is waited for in front (about a
                // minute for 3,846 games), with Cocoon's own files as the fallback (cocoonAwaitImport).
                Step.Do { cocoonAwaitImport(roms) },
                Step.WaitFor("^Imported \\d+ games!?$", 120_000, why = "it didn't finish importing the games"),
                Step.Do { cocoonImportProof(pad.cardRoot) }, // 72l: "Imported N games!" + Cocoon/scan_debug.log written now
                Step.Pause(1_500),
                *tap("^Continue$").toTypedArray(), Step.Pause(3_000)
            )),
            // Build 72b item 17 (Rotate 72a: "^OK$ didn't appear" with "Checking the players installed" on screen): its player
            // check is waited out first (up to 3 minutes; maps/rip.moth.cocoonshell), then OK.
            Step.IfShown("^Pick your game players$", listOf(Step.WaitGone("Checking the players", 180_000), Step.WaitFor("^OK$", 60_000),
                *tap("^OK$").toTypedArray(), Step.Pause(3_000))),
            skip("^Scraping$"),
            Step.IfShown("^Home screen grid$", listOf(
                Step.WaitFor("^Continue$", 30_000), *tap("^Continue$").toTypedArray(), Step.Pause(4_000),
                Step.IfShown("^Home screen grid$", listOf(Step.WaitFor("^Continue$", 15_000), *tap("^Continue$").toTypedArray(), Step.Pause(3_000)))
            )),
            skip("^Setup complete$"),
            Step.Pause(3_000),
            Step.IfShown("^Enhanced device access$", listOf(*tap("^Keep disabled$").toTypedArray(), Step.Pause(2_000))),
            // 72r (Cocoon-72p; maps/rip.moth.cocoonshell/crawl-3.11-duo/45-home-ready.xml): "Cocoon 3.12 is out" on its first
            // Home is closed with its B (back) button, never Update; Back if B can't be tapped.
            Step.WaitFor(COCOON_UPDATE_BOX, 8_000, optional = true),
            Step.IfShown(COCOON_UPDATE_BOX, listOf(Step.Do { if (tapLabel("^B$", "rip.moth.cocoonshell") != null) MainScreen.input("keyevent 4"); null }, Step.Pause(2_000)))
        )
    }
    /** 72r: the Platform database page when its list is in: "Finish", or after a relaunch "You already have 115 platforms". */
    const val COCOON_PLATFORMS_DONE = "^Finish$|You already have \\d+ platforms"
    /** 72r: Cocoon's own update box on its first Home ("Cocoon 3.12 is out"). */
    const val COCOON_UPDATE_BOX = "^Cocoon [0-9.]+ is out$"

    /**
     * iiSU 0.1.6.1 (build 71, rewritten from maps/com.iisulauncher/IISU_CRAWL_0.1.6.1.md: Konkr Pocket Advance, one screen,
     * 10 pages; AYN Thor, two screens, 11 pages). Every page is known by its title, never by its place; R1 (key 103) moves on
     * from every page, A (key 96) opens the folder picker. Pages: 01 Welcome (no "Start" on the Konkr: R1), 02 iiSU DS (two
     * screens only: Keep single-screen), 2.1 WiiSU mode (Standard Home, the default), 03 Theme, 04 Style (defaults), 05 Storage
     * (Internal storage), 06 Games (A on "Choose ROM folder" -> picker: menu, the card under any name, the games folder (the
     * nested Roms/roms when that is where the games are: Thor), USE THIS FOLDER, ALLOW; then "Selected"), 07 Detected Consoles,
     * 08 Asset Prep (indexing: minutes at "0 / N" with nothing moving on screen; that is progress, not a stall: up to 20 min
     * for "Indexing finished", then R1, which leaves it going on in the background), 09 Optional (R1, nothing signed in),
     * 10 All Set. Proof: page 10's Library reads "N consoles" with N > 0. iiSU's own lines go to the setup log.
     */
    // 72p (Flip 2 72o "0 consoles"): an empty games folder is an info line before its pages, not a red proof.
    val IISU_SETUP = Script("iiSU setup", IISU, grantLabel = "iiSU",
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else needsGames(RomFolders.frontEndRoot(it.cardRoot)) }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)!!
        val next = listOf(Step.GamepadKey(103), Step.Pause(2_500))
        listOf(
            Step.Do {
                val pages = listOf<Pair<String, List<Step>>>(
                    PageTables.IISU.getValue("welcome") to next,
                    PageTables.IISU.getValue("ds") to listOf(Step.Do { iisuSingleScreen() }) + next,
                    PageTables.IISU.getValue("wiisu") to next,
                    PageTables.IISU.getValue("theme") to next,
                    PageTables.IISU.getValue("style") to next,
                    // Build 72c P2 (PROBLEM_LOG.md P2): "Internal storage" is the default and already chosen; a tap on it acts as
                    // Next, so the R1 after it skipped 06 Games (0 consoles). R1 only, never the card.
                    PageTables.IISU.getValue("storage") to next,
                    PageTables.IISU.getValue("games") to (listOf(Step.IfShown("^Not selected$|ROM folder: Not selected", listOf(
                        Step.Do { iisuOpenPicker() },
                        Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
                        Step.WaitFor("^Selected$", 180_000, why = "its games folder wasn't set")
                    )), Step.Do { iisuWaitGone("Scanning folders", 120_000) }) + next),
                    PageTables.IISU.getValue("consoles") to (listOf(Step.Do { iisuConsolesSettle() }) + next),
                    PageTables.IISU.getValue("assets") to (listOf(Step.Do { iisuAssets() }) + next),
                    PageTables.IISU.getValue("optional") to next
                )
                iisuWalk(pages)
            },
            // Build 72b items 8/19: an iiSU that was already onboarded ends here ("already set up"), nothing pressed.
            Step.Do {
                if (iisuAlready) null
                else runSteps(listOf(Step.WaitFor("All Set$", 15_000, why = "its setup didn't reach the end"), Step.Pause(1_500),
                    Step.Do { iisuProof(roms.name) }), IISU)
            }
        )
    }

    const val IISU = "com.iisulauncher"

    /** iiSU's texts now, fresh (its pages read as empty for a few seconds while they change). */
    private fun iisuTexts(): List<String> { TapHelper.freshen(); return TapHelper.screen(IISU).map { it.text.trim() }.filter { it.isNotBlank() } }

    /** 02 iiSU DS: "Keep single-screen" (a tap selects a card; only R1 moves on). */
    private fun iisuSingleScreen(): String? {
        if (!TapHelper.press("^Keep single-screen$", exact = true, pkg = IISU, scroll = false))
            onNote?.invoke("iiSU: \"Keep single-screen\" couldn't be pressed; its iiSU DS page was left as it was", false)
        Thread.sleep(1_200)
        return null
    }

    /** 06 Games: A on the focused "Choose ROM folder" opens Android's picker; a tap on it if A didn't. */
    private fun iisuOpenPicker(): String? {
        for (i in 1..2) {
            if (RunControl.stopRequested) return STOPPED
            if (i == 1) MainScreen.input("keyevent 96") else TapHelper.press("^Choose ROM folder$|^Change ROM folder$", exact = true, pkg = IISU, scroll = false)
            if (TapHelper.waitFor("Use this folder|Show roots", 8_000, PICKER)) return null
        }
        return NO_PICKER
    }

    /** Waits (at most [ms]) until [text] has gone from iiSU's page. Never fails: the next page check says what happened. */
    private fun iisuWaitGone(text: String, ms: Long): String? {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (RunControl.stopRequested) return STOPPED
            if (iisuTexts().none { it.contains(text, true) }) return null
            lastProgress = System.currentTimeMillis()
            Thread.sleep(1_500)
        }
        return null
    }

    /** 75h: 08 Asset Prep was sent to the background (a stall or the cap): its All Set count can't be read yet. */
    @Volatile private var iisuBackgrounded = false
    @Volatile private var iisuGroups: String? = null
    /** 75l: this run is iiSU's own (set by Set Up): its asset-prep wait runs to iiSU's own end marker, never to the background. */
    @Volatile var iisuOwnRun = false

    /** Todo lines a script wants shown under To do by hand (pkg to text); Set Up drains them after each app. */
    val pendingTodos: MutableList<Pair<String, String>> = java.util.Collections.synchronizedList(mutableListOf())

    /** Is [pkg]'s process alive? True when it can't be told (no shell), so a missing shell never ends a wait. */
    private fun processAlive(pkg: String): Boolean = try {
        if (!ShizukuShell.run("echo ok").text.contains("ok")) true
        else ShizukuShell.run("pidof $pkg").text.isNotBlank()
    } catch (_: Exception) { true }

    /**
     * 08 Asset Prep: indexing a big card takes minutes (Konkr 4-7 min for 5643 folders, Thor 11+ min for 11514 through Android's
     * file provider) and the page can show "0 / N console groups" the whole time. Test 75h (Thor 75e: waited 12+ minutes, never
     * ended): the owner's rules apply. Moving text is progress; text unchanged for 2 minutes is said; for 4 minutes iiSU is sent
     * to the background with R1 (its own "Send indexing to the background": it goes on and tracks itself in a notification); a
     * gone iiSU process ends the wait at once; 15 minutes is the cap. Each ends with a To do line, never a hang.
     */
    private fun iisuAssets(): String? {
        if (iisuOwnRun) return iisuAssetsOwnRun()
        val start = System.currentTimeMillis()
        var said = start
        var moved = start
        var last = ""
        var reported = false
        var aliveAt = 0L
        var deadReads = 0
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.isOn) return HELPER_GONE
            TapHelper.arm(5 * 60_000L)
            val t = iisuTexts()
            val now = System.currentTimeMillis()
            lastProgress = now
            if (t.any { it.contains("Indexing finished", true) }) {
                onNote?.invoke("iiSU: indexing finished after ${(now - start) / 1000} s (" + t.filter { it.contains("/") }.take(3).joinToString(", ") + ")", false)
                return null
            }
            if (t.isNotEmpty() && t.none { Regex("(?i)Preparing Assets|Asset Prep|Indexing").containsMatchIn(it) }) return null // moved on by itself
            Build72cRules.iisuIndexing(t)?.let { iisuGroups = it }
            val sig = t.joinToString("|")
            if (sig != last) { last = sig; moved = now }
            if (now - aliveAt >= 15_000) {
                aliveAt = now
                deadReads = if (processAlive(IISU)) 0 else deadReads + 1
            }
            val seen = iisuGroups ?: t.firstOrNull { it.startsWith("Phase", true) } ?: "no progress text"
            when (Build75hRules.iisuAssetsVerdict(now - moved, now - start, deadReads < 2, reported)) {
                "gone" -> {
                    onNote?.invoke("iiSU: its process ended while it was indexing ($seen)", false)
                    pendingTodos += IISU to Build75hRules.IISU_GONE_LINE
                    return Build75hRules.IISU_GONE_LINE
                }
                "report" -> {
                    reported = true
                    onNote?.invoke("iiSU: nothing has moved for 2 minutes ($seen); at 4 minutes it is sent to the background", false)
                }
                "background" -> {
                    val why = if (now - moved >= Build75hRules.IISU_STALL_MS) "nothing moved for 4 minutes" else "15 minutes passed"
                    iisuBackgrounded = true
                    onNote?.invoke("iiSU: indexing ($seen): $why, so RGF Setup sends it to the background (R1); iiSU goes on by itself and shows its progress in a notification", false)
                    pendingTodos += IISU to Build75hRules.iisuBackgroundTodo(seen)
                    return null
                }
            }
            if (now - said >= 60_000) {
                said = now
                onNote?.invoke("iiSU: still indexing (${(now - start) / 60_000} min): " + t.filter { it.contains("/") || it.startsWith("Phase", true) }.take(4).joinToString(" | "), false)
            }
            Thread.sleep(3_000)
        }
    }


    private fun iisuLog(): String = try { ShizukuShell.run("logcat -d -s OnboardingPrep:I").text } catch (_: Exception) { "" }

    /**
     * 75l (owner 3 Dec): iiSU's own run. RGF stays with iiSU (no R1 to the background, no Home, no force-stop) until iiSU's log
     * says "AssetPrep phase end phase=IndexingRoms", or its screen moves past Asset Prep, or the process is gone, or the
     * 45-minute cap closes it. Heartbeat line every minute.
     */
    private fun iisuAssetsOwnRun(): String? {
        val rules = Build75lRules
        val start = System.currentTimeMillis()
        val endsBefore = rules.iisuEndCount(iisuLog())
        var said = start
        var polled = 0L
        var aliveAt = 0L
        var deadReads = 0
        var ended: Long? = null
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.isOn) return HELPER_GONE
            TapHelper.arm(5 * 60_000L)
            val t = iisuTexts()
            val now = System.currentTimeMillis()
            lastProgress = now
            if (t.any { it.contains("Indexing finished", true) }) {
                onNote?.invoke("iiSU: indexing finished after ${(now - start) / 1000} s (screen)", false)
                return null
            }
            if (t.isNotEmpty() && t.none { Regex("(?i)Preparing Assets|Asset Prep|Indexing").containsMatchIn(it) }) {
                onNote?.invoke("iiSU: its screen moved past Asset Prep after ${(now - start) / 1000} s", false)
                return null
            }
            Build72cRules.iisuIndexing(t)?.let { iisuGroups = it }
            if (now - polled >= rules.IISU_OWN_POLL_MS) {
                polled = now
                ended = rules.iisuIndexDone(iisuLog(), endsBefore)
            }
            if (now - aliveAt >= 15_000) {
                aliveAt = now
                deadReads = if (processAlive(IISU)) 0 else deadReads + 1
            }
            when (rules.ownRunVerdict(now - start, deadReads < 2, ended != null)) {
                "done" -> {
                    onNote?.invoke("iiSU: indexing finished (iiSU's own log: ${(ended ?: 0) / 1000} s; waited ${(now - start) / 1000} s)", false)
                    return null
                }
                "gone" -> {
                    onNote?.invoke("iiSU: its process ended while it was indexing (${iisuGroups ?: "no progress text"})", false)
                    pendingTodos += IISU to Build75hRules.IISU_GONE_LINE
                    return Build75hRules.IISU_GONE_LINE
                }
                "cap" -> {
                    onNote?.invoke("iiSU: still indexing after 45 minutes (${iisuGroups ?: "no progress text"}); closing iiSU", false)
                    try { ShizukuShell.run("am force-stop $IISU") } catch (_: Exception) { }
                    pendingTodos += IISU to rules.IISU_CAP_LINE
                    return rules.IISU_CAP_LINE
                }
            }
            if (now - said >= rules.IISU_OWN_HEARTBEAT_MS) {
                said = now
                onNote?.invoke("iiSU: its own run is waiting for iiSU's indexing to end (${(now - start) / 60_000} min, ${iisuGroups ?: "no progress text"}); cap 45 min", false)
            }
            Thread.sleep(3_000)
        }
    }

    /** Page 10: the Library card must read "N consoles" with N > 0 (the crawl's success signal); logged either way. */
    private fun iisuProof(folder: String): String? {
        var t = iisuTexts()
        var n = Build72cRules.iisuConsoles(t)
        // Build 72c P2: at 720x720 page 10 opens scrolled past the Library card (Rotate, investigate-72b 28 vs 30): scrolled to
        // the top once (D-pad Up doesn't move it) and read again.
        if (n == null) { TapHelper.scrollAllToStart(IISU, times = 3); Thread.sleep(1_200); t = iisuTexts(); n = Build72cRules.iisuConsoles(t) }
        onNote?.invoke("iiSU All Set page: " + t.take(24).joinToString(" | "), false)
        return when {
            n == null -> "its All Set page didn't show a console count"
            n == 0 && iisuBackgrounded -> { note(Build72cRules.iisuStillIndexing(iisuGroups), problem = false); null }
            n == 0 && iisuOpenedOnAllSet -> iisuRecheck(folder)
            n == 0 -> "iiSU found 0 consoles in its games folder ($folder). Open iiSU and check its games folder, then run Set Up again"
            else -> { note("iiSU: $n consoles in $folder", problem = false); null }
        }
    }

    /**
     * 72r (Konkr-72o item 2): iiSU reopened on 10 All Set (a run before stopped there) and reads "0 consoles" while its
     * indexing, reset by the restart, waits. L1 (key 102) back to 07 Detected Consoles: its listed consoles are the proof; else
     * 08's "N / M console groups" is said as still preparing (not checked, never red). R1 as many times back to All Set.
     */
    private fun iisuRecheck(folder: String): String? {
        var groups: String? = null
        var found = 0
        var back = 0
        for (i in 1..3) {
            if (RunControl.stopRequested) return STOPPED
            MainScreen.input("keyevent 102"); back++; Thread.sleep(2_500)
            val t = iisuTexts()
            Build72cRules.iisuIndexing(t)?.let { groups = it }
            if (t.any { it.equals("Detected Consoles", true) }) {
                Thread.sleep(2_000)
                val again = iisuTexts()
                found = Build72cRules.iisuDetected(again)
                onNote?.invoke("iiSU Detected Consoles: " + again.take(40).joinToString(" | "), false)
                break
            }
        }
        repeat(back) { MainScreen.input("keyevent 103"); Thread.sleep(2_500) }
        if (found > 0) {
            note("iiSU: its Detected Consoles page lists consoles from $folder (at least $found on screen; its All Set count " +
                "shows once its indexing finishes)", problem = false)
            return null
        }
        note(Build72cRules.iisuStillIndexing(groups), problem = false)
        return null
    }

    /**
     * iiSU's pages, in whatever order they come: each look is a fresh read (Android 14 node cache), a known page gets its
     * answer, nothing known on screen = still loading (waited for). Done at "All Set". Given up when nothing on screen has
     * changed for 4 minutes ([STALL_MS]) outside a page's own wait, when one page stays after 4 answers, or after 40 minutes.
     */
    /** Build 72b items 8/19: iiSU opened on its library (already onboarded), so its onboarding walk was not run. */
    @Volatile private var iisuAlready = false
    /** 72r (Konkr-72o): it opened on 10 All Set (a run before stopped there), so none of its pages were walked this time. */
    @Volatile private var iisuOpenedOnAllSet = false

    private fun iisuWalk(pages: List<Pair<String, List<Step>>>): String? {
        val pkg = IISU
        val start = System.currentTimeMillis()
        iisuAlready = false
        iisuOpenedOnAllSet = false
        iisuBackgrounded = false
        iisuGroups = null
        var seenPage = false
        var backedOut = false
        var moved = start
        var last = ""
        var lastPage: String? = null
        var same = 0
        var emptyNoted = false
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            if (!TapHelper.isOn) return HELPER_GONE
            TapHelper.arm(5 * 60_000L)
            val now = System.currentTimeMillis()
            val texts = iisuTexts()
            if (texts.any { Regex("(?i)(^|\\s)All Set$").containsMatchIn(it) }) { iisuOpenedOnAllSet = !seenPage; return null }
            val sig = texts.joinToString("|")
            if (sig != last) { last = sig; moved = now; lastProgress = now }
            // Build 72b item 8 (RP6: 11 minutes on a blank grid): a stall is backed out of once and looked at again, then failed.
            if (now - moved > STALL_MS && !backedOut) {
                backedOut = true
                onNote?.invoke("iiSU: nothing moved for 4 minutes, so RGF Setup backed out once and looks again", false)
                MainScreen.input("keyevent 4"); Thread.sleep(2_000); moved = System.currentTimeMillis(); continue
            }
            if (now - moved > STALL_MS) return "its setup stopped moving for 4 minutes (on screen: ${texts.take(8).joinToString(" | ").ifEmpty { "nothing readable" }})"
            if (now - start > (if (iisuOwnRun) Build75lRules.IISU_OWN_WALK_CAP_MS else 40 * 60_000L)) return "its setup didn't reach the end in ${if (iisuOwnRun) 90 else 40} minutes"
            if (texts.isEmpty() && !emptyNoted && now - start > 40_000) {
                emptyNoted = true
                onNote?.invoke("iiSU: nothing readable on screen for 40 s; still waiting (it may be loading)", false)
            }
            val page = pages.firstOrNull { (re, _) -> Regex(re, RegexOption.IGNORE_CASE).let { r -> texts.any { r.containsMatchIn(it) } } }
            if (page == null) {
                // Build 72b items 8/19 (Rotate 72a, RP6 72): an onboarded iiSU opens on its library, which shows nothing
                // readable; no onboarding page within 20 s = already set up (it can't be checked from outside).
                if (!seenPage && Build72bRules.iisuStart(false, now - start) == "done") {
                    iisuAlready = true
                    note("iiSU: already set up (it opened on its library, no setup page in 20 s; it can't be checked from outside)", problem = false)
                    return null
                }
                Thread.sleep(1_500); continue
            }
            seenPage = true
            same = if (page.first == lastPage) same + 1 else 0
            if (same >= 4) return "it stayed on its \"${page.first.substringBefore('|').trim('^', '$')}\" page after 4 answers"
            lastPage = page.first
            onNote?.invoke("iiSU page: ${page.first.substringBefore('|').trim('^', '$')}", false)
            runSteps(page.second, pkg)?.let { return it }
            moved = System.currentTimeMillis() // a page's own long wait (indexing) is not a stall
            Thread.sleep(1_000)
        }
    }

    /**
     * On iiSU's "Detected Consoles" page: waits until the cards stop changing for 5 s (at most 3 minutes; Thor: 5-7 s to
     * arrive) and puts what the page listed in the setup log (RUN70 M15).
     */
    private fun iisuConsolesSettle(): String? {
        val start = System.currentTimeMillis()
        var moved = start
        var last = ""
        var texts: List<String> = emptyList()
        while (System.currentTimeMillis() - start < 180_000) {
            if (RunControl.stopRequested) return STOPPED
            texts = iisuTexts()
            val sig = texts.joinToString("|")
            val now = System.currentTimeMillis()
            if (sig != last) { last = sig; moved = now; lastProgress = now }
            if (now - moved > 5_000 && texts.size > 3) break
            if (texts.isNotEmpty() && texts.none { it.equals("Detected Consoles", true) }) break // moved on by itself
            Thread.sleep(1_000)
        }
        onNote?.invoke("iiSU Detected Consoles: " + texts.take(40).joinToString(" | "), false)
        return null
    }

    /**
     * For a button found by position, not by name: presses each place in turn until the picker opens (checked each time),
     * twice round, so a page that wasn't drawn yet or a place a little off doesn't stop the script.
     */
    private fun pressUntilPicker(spots: List<Pair<Float, Float>>, what: String): String? {
        for (round in 1..2) for ((x, y) in spots) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.tapAt(x, y)
            if (TapHelper.waitFor("Show roots|Use this folder|^Recent", 5_000, PICKER)) {
                if (round > 1 || (x to y) != spots.first()) note("pressed $what at ${x.toInt()},${y.toInt()} (try ${round}): the first place didn't open the picker", problem = false)
                return null
            }
        }
        return "couldn't open $what: the picker didn't open after ${spots.size * 2} presses"
    }
    private fun gopherGame(pad: Pad): java.io.File? = RomFolders.gameFiles(RomFolders.find(pad.cardRoot, "n64"))
        .filter { it.isFile && it.extension.lowercase() in setOf("z64", "n64", "v64", "zip", "7z") }.minByOrNull { it.name.lowercase() }

    /** Whether Android recorded a crash of [pkg] since [since] (Android 11+; false when it keeps no such record). */
    private fun crashedSince(pkg: String, since: Long): Boolean {
        val out = String(ShizukuShell.run("dumpsys activity exit-info $pkg").out)
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
        val stamp = Regex("timestamp=(\\d+-\\d+-\\d+ \\d+:\\d+:\\d+)")
        var at = 0L
        for (line in out.lines()) {
            stamp.find(line)?.let { m -> at = try { format.parse(m.groupValues[1])?.time ?: 0L } catch (_: Exception) { 0L } }
            if (line.contains("APP CRASH") && at >= since - 1_000) return true // the stamp is read to the second
        }
        return false
    }

    // Build 72 (BUILD72_SPEC 4, 8.2): AZAHAR_OVERLAY removed from the run. "Overlay Options" exists only inside a running game
    // (maps/org.azahar_emu.azahar/AZAHAR_CRAWL_2127.0.1_duo.md); its by-hand line is in manifest.json (byHandLines, always).

    private fun azaharGame(pad: Pad): java.io.File? = RomFolders.gameFiles(RomFolders.find(pad.cardRoot, "n3ds"))
        .filter { it.isFile && it.extension.lowercase() in setOf("cci", "3ds", "cxi", "zcci") }.minByOrNull { it.length() }

    /** Reads the switch again (its menu closes after a press): still on = not done; unreadable = noted. */
    private fun checkAzaharOverlay(): String? {
        val pkg = "org.azahar_emu.azahar"
        fun row() = TapHelper.screen(pkg).firstOrNull { it.text == "Show Controller Overlay" }
        fun openMenu() = TapHelper.press("Overlay Options", exact = true, pkg = pkg, scroll = false)
        if (row() == null) {
            if (!openMenu()) {
                MainScreen.input("keyevent 4") // the in-game menu
                Thread.sleep(1_500)
                openMenu()
            }
            waitFor("^Show Controller Overlay$", 5_000, pkg)
        }
        when (row()?.checked) {
            true -> return "its touch buttons are still on"
            false -> {}
            null -> note("Azahar touch buttons: switched off, not read back", problem = false)
        }
        return null
    }

    /**
     * Cannoli first run (mapped on the Mini V2, 24 Nov; it ignores touch and follows keys): Storage access
     * (granted by Set Up), down to Location, right until it names the card, down to CONTINUE, A. Its own
     * folder is then made on the card. Its ROM Directory is set to the card's games only if the user
     * agreed ([cannoliRoms]): Cannoli moves loose multi-disc and .cue games into a subfolder beside them
     * (RomDirectoryWalker.organizeDir). Runs before the other apps, so they scan the games where they end up.
     */
    @Volatile var cannoliRoms = false

    /** Cannoli's settings file on the card, and whether it already has a ROM Directory. */
    fun cannoliSettings(cardRoot: String) = java.io.File(cardRoot, "Cannoli/Config/settings.json")
    fun cannoliHasRoms(cardRoot: String): Boolean = try {
        org.json.JSONObject(cannoliSettings(cardRoot).readText()).optString("rom_directory").isNotEmpty()
    } catch (_: Exception) { false }

    fun setCannoliRoms(cardRoot: String): String? = try {
        val roms = RomFolders.frontEndRoot(cardRoot)
        val f = cannoliSettings(cardRoot)
        if (roms == null) "the card has no Roms folder"
        else if (!f.isFile) "its settings file isn't on the card"
        else {
            // Review finding 9: backed up first (an exception here means no write).
            (backupFile ?: throw java.io.IOException("no backup could be made")).invoke(f)
            ShizukuShell.run("am force-stop dev.cannoli.scorza")
            val o = org.json.JSONObject(f.readText()).put("rom_directory", roms.absolutePath)
            val tmp = java.io.File(f.parentFile, "settings.json.part")
            tmp.writeText(o.toString(2))
            if (!tmp.renameTo(f)) "couldn't save its settings"
            else {
                MainScreen.start("-n dev.cannoli.scorza/.MainActivity")
                Thread.sleep(4_000)
                null
            }
        }
    } catch (e: Exception) { e.localizedMessage ?: "couldn't change its settings" }

    val CANNOLI_SETUP = Script("Cannoli setup", "dev.cannoli.scorza") { pad ->
        // Internal storage is "Internal Storage" in Cannoli's own Location row (RG557, test 57), not Android's volume label.
        val label = if (RomFolders.isInternal(pad.cardRoot)) "^(" + Regex.escape(pad.cardLabel) + "|Internal (shared )?storage)$"
            else "^" + Regex.escape(pad.cardLabel) + "$"
        // Build 72b item 18 (Rotate 72a: "Refreshing library" on screen, the Settings page never came): its library refresh is
        // waited out first. Keys go to the built-in pad's own input device with sendevent (maps/dev.cannoli.scorza/
        // CANNOLI_CRAWL_1.9.1_portal.md: Cannoli ignores injected keys and taps; D-pad = hat, A = evdev 304).
        listOf(
            Step.WaitFor("Permissions and Storage|^SETTINGS$|Refreshing library", 30_000),
            Step.WaitGone("Refreshing library", 600_000, why = "its library refresh didn't finish in 10 minutes"),
            Step.WaitFor("Permissions and Storage|^SETTINGS$", 30_000),
            // Build 72c P1 (PROBLEM_LOG.md P1, proven by hand on the Rotate): injected keys (input keyevent), each checked by
            // the page changing, with the pad's own device as the fallback. sendevent is denied by SELinux on the Rotate/RG557.
            // Down onto Location; Right (at most twice: card -> Not selected -> Internal Storage -> card) to the wanted storage;
            // Down onto CONTINUE; A (never while "Not selected" shows). Cannoli never moves games (it makes Cannoli/Roms only).
            Step.IfShown("Permissions and Storage", listOf(
                Step.WaitFor("^Granted$", 10_000),
                Step.Do { keyChecked(CANNOLI, 20, 545, "Cannoli Down onto Location") }, Step.Pause(700),
                Step.IfNotShown(label, listOf(Step.Do { keyChecked(CANNOLI, 22, 547, "Cannoli Right (Location)") }, Step.Pause(900))),
                Step.IfNotShown(label, listOf(Step.Do { keyChecked(CANNOLI, 22, 547, "Cannoli Right (Location)") }, Step.Pause(900))),
                Step.WaitFor(label, 5_000),
                Step.Do { keyChecked(CANNOLI, 20, 545, "Cannoli Down onto CONTINUE") }, Step.Pause(700),
                Step.Do { if (TapHelper.sees("^Not selected$", CANNOLI)) "its Location says Not selected, so CONTINUE wasn't pressed" else null },
                Step.Do { keyChecked(CANNOLI, 96, 304, "Cannoli A (CONTINUE)") },
                Step.WaitFor("^SETTINGS$", 300_000)
            )),
            Step.Pause(1_500)
        ) + (if (!cannoliRoms || cannoliHasRoms(pad.cardRoot)) emptyList() else listOf(
            Step.Do { setCannoliRoms(pad.cardRoot) },
            Step.WaitFor("^SETTINGS$", 900_000), // it catalogues every game
            Step.Pause(2_000)
        ))
    }

    /**
     * Build 72c route #1 (AUTOMATION_QUEUE.md "Console Launcher", proven by hand on the Rotate, 2.0.0-beta.8.9;
     * maps/com.k2.consolelauncher/crawl-2.0.0-beta.8.9-rotate, CONSOLE_LAUNCHER_CRAWL_*.md; the 8.10 RP6 crawl adds "Bring your
     * ES-DE art across", answered Skip). TRAP: "Set as default" (Android's home-app chooser) sits where later buttons sit: every
     * press is a fresh read of the page's title first, then a finger tap on the TOPMOST match of the button's words (footer chips
     * repeat them and do nothing), and if Android's "Default home app" box opens it is closed with Back, never a row. Games
     * folder: the folder map's games root through Android's picker (no all-files access), or, with a leftover all-files grant
     * ("Found on this device"), every other found folder is taken out first. Proof: Settings > Library "N platforms · M games"
     * with M > 0. Re-run: it opens on Home = already set up, nothing pressed.
     */
    // 72p (Flip 2 72o "scan found 0 games"): an empty games folder is an info line before its pages, not a red proof.
    val CONSOLE_LAUNCHER_SETUP = Script("Console Launcher setup", CL, grantLabel = "Console Launcher",
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else needsGames(RomFolders.frontEndRoot(it.cardRoot)) }) { pad ->
        val games = RomFolders.frontEndRoot(pad.cardRoot)
        if (games == null) emptyList() else {
            // 72t (Thor 72s, logs/thor-cl-home): Home is a list (Rotate/RP6: "Android Games", the App Settings dock action) or, on a
            // two-screen handheld's second copy, an icon grid ("App Drawer", "Icon layout", "The icon of the … shortcut."). Read
            // from CL's own nodes only (AYN's screen-2 panel says "Settings").
            val home = Build72cRules.CL_HOME
            val where = "^Where are your games\\?$"
            // 72t (RP6 72s: CL 8.9's "Update available (8.10)" box came up late and blocked the wait for Home): wherever Home is
            // waited for, Home or that box; the box gets Later (never Update), then Home.
            val toHome = listOf(Step.WaitFor("$home|^Update available$", 20_000),
                Step.IfShown("^Update available$", listOf(Step.Do { clTap("^Later$", "^Update available$") }, Step.Pause(1_500))),
                Step.WaitFor(home, 15_000))
            // 72s (Thor 72r 3): CL shows "75D7-DC5F › Roms/roms": the whole path below the storage, not only its last name.
            val clName = Build72cRules.clFolderName(RomFolders.relPath(games))
            val folder = Build72cRules.clFolderRegex(clName)
            // From "Where are your games?" to Home: the first run, and a run that reopens mid-wizard there (Thor 72r run 2).
            val rest = listOf(
                    Step.WaitGone("^Looking for game folders", 20_000),
                    // A) a leftover all-files grant: its suggestions are all kept by default: every other one is taken out.
                    Step.IfShown("^Found on this device$", listOf(Step.Do { clKeepOnly(games) })),
                    Step.IfShown("^Found on this device$", listOf(Step.IfNotShown(folder, listOf(Step.Do { clTap("^Add another folder$", where) })))),
                    // B) no all-files access: Add game folder (below the fold at 720 px) > its own page > Android's picker.
                    Step.IfNotShown(folder, listOf(
                        Step.IfShown("^Let Console Launcher find your game folders$", listOf(Step.Seek("^Add game folder$", "its Add game folder button wasn't found"), Step.Do { clTap("^Add game folder$", where) })),
                        Step.WaitFor("^Pick your games folder$", 8_000),
                        Step.Do { clTap("^Choose folder$", "^Pick your games folder$") },
                        pickIn(games),
                        Step.Do { allowedThen("^Picked$", CL) },
                        Step.WaitFor(folder, 10_000, why = "it didn't take the games folder")
                    )),
                    Step.Do { clTap("^Next$", where) },
                    // "Creating your platforms": about 50 s for 3.5k games through the picker; progress, not a stall.
                    Step.WaitFor("^Set up RetroArch$|^Bring your ES-DE art across$|^Install players for your games$|^Earn achievements in retro games$", 300_000, why = "its platform scan didn't finish"),
                    // 28 Dec (Flip 2): skipping this page left every RetroArch system on "Give Access to RetroArch": no game started.
                    Step.IfShown("^Set up RetroArch$", listOf(Step.Do { clRetroArch(); null }, Step.Pause(1_500))),
                    Step.IfShown("^Set up RetroArch$", listOf(Step.Do { clTap("^Skip$", "^Set up RetroArch$") }, Step.Pause(1_500))),
                    Step.IfShown("^Bring your ES-DE art across$", listOf(Step.Do { clTap("^Skip$", "^Bring your ES-DE art across$") }, Step.Pause(1_500))), // 8.10
                    Step.IfShown("^Install players for your games$", listOf(Step.Do { clTap("^Next$", "^Install players for your games$") }, Step.Pause(1_500))),
                    Step.WaitFor("^Earn achievements in retro games$", 10_000), Step.Do { clTap("^Skip$", "^Earn achievements in retro games$") }, // never Log in
                    Step.WaitFor("^Connect Discord$", 10_000), Step.Do { clTap("^Skip$", "^Connect Discord$") }, // never Sign in
                    Step.WaitFor("^Bring your Steam library$", 10_000), Step.Do { clTap("^Not right now$", "^Bring your Steam library$") },
                    Step.Pause(2_000),
                    *toHome.toTypedArray()
            )
            listOf(
                // 75q (Thor 75p: 8.9 showed "Update available (8.10)" at launch, so the wait for the first page timed out and the step went
                // red): Later first (never Update), then the first page.
                Step.WaitFor("^Make Console Launcher your home screen$|$home|$where|^Update available$", 30_000), // "Let's get started" moves on by itself
                Step.IfShown("^Update available$", listOf(Step.Do { clTap("^Later$", "^Update available$") }, Step.Pause(1_500),
                    Step.WaitFor("^Make Console Launcher your home screen$|$home|$where", 20_000))),
                // Build 72c CL-72f: opening on Home proves nothing about the games folder: the Library read below decides (also on a re-run).
                Step.IfShown("^Make Console Launcher your home screen$", listOf(
                    Step.Do { clTap("^Not right now$", "^Make Console Launcher your home screen$") }, Step.WaitFor("^Updates and optimization$", 10_000),
                    Step.Do { clTap("^Skip$", "^Updates and optimization$") }, Step.WaitFor("^Permissions$", 10_000),
                    Step.Do { clTap("^Continue$", "^Permissions$") }, Step.WaitFor("^Choose your Home screen$", 10_000),
                    Step.Do { clTap("^Next$", "^Choose your Home screen$") }, Step.WaitFor("^What do you play\\?$", 10_000),
                    Step.Do { clTap("^Next$", "^What do you play\\?$") }, Step.WaitFor(where, 10_000),
                    *rest.toTypedArray()
                )),
                Step.IfShown(where, rest),
                // Proof, first run and re-run alike: Settings > Library (never a Home tile). Build 72c CL-72f: rows are brought into
                // view WITHOUT pressing them (Seek; Find pressed "24 platforms · 3497 games" and opened Your consoles), and the
                // GAME FOLDERS line at the top of Library ("SD card › ROMs" / "3497 games · ...") is the proof.
                *toHome.toTypedArray(),
                Step.Do { clOpenSettings(home) }, Step.WaitFor("^Settings$", 10_000),
                Step.Do { clFindLibrary() }, Step.Do { clTap("^Library$", "^Settings$") }, Step.Pause(2_000),
                Step.IfShown("^Found games in folders not in Console Launcher$", listOf(Step.Do { clTap("^Cancel$", "^Found games in folders not in Console Launcher$") }, Step.Pause(1_500))),
                Step.Do { clScan(clName) },
                Step.Do { clProof(clName) },
                Step.Pause(1_000)
            )
        }
    }

    private const val CL = "com.k2.consolelauncher"

    /**
     * Console Launcher: a fresh read must show [page] (the title of the page the button belongs to), then a finger tap on the
     * TOPMOST element whose words match [regex]. Android's "Default home app" chooser (the Set as default trap) is closed with Back.
     */
    /**
     * 28 Dec: Console Launcher's "Set up RetroArch" page: Give access > its own "Choose your RetroArch folder" box > Continue >
     * RetroArch's own root in Android's picker > Allow. Any miss is only noted: the wizard then goes on with Skip, as before.
     */
    private fun clRetroArch() {
        val page = "^Set up RetroArch$"; val box = "^Choose your RetroArch folder$"
        val after = "^Bring your ES-DE art across$|^Install players for your games$|^Earn achievements in retro games$"
        val err = clTap("^Give access$", page)
            ?: (if (waitFor(box, 8_000, CL)) clTap("^Continue$", box) else "its RetroArch folder box didn't open")
            ?: pickRoot("^RetroArch \\(AArch64\\)$|^RetroArch$")
            ?: allowedThen(after, CL)
        if (err == null) { note("Console Launcher can start your RetroArch games now", problem = false); return }
        for (i in 1..3) { TapHelper.freshen(); if (TapHelper.sees("Use this folder|Show roots", PICKER)) { MainScreen.input("keyevent 4"); Thread.sleep(1_200) } }
        Log.i(TAG, "Console Launcher: RetroArch's folder wasn't given to it ($err)")
        note("Console Launcher can't start RetroArch games yet: open one there, press Give Access to RetroArch, then choose RetroArch in the menu")
    }

    private fun clTap(regex: String, page: String): String? = clTapOnce(regex, page)?.let { if (boxCheck(CL)) clTapOnce(regex, page) else it }
    private fun clTapOnce(regex: String, page: String): String? {
        TapHelper.freshen()
        if (!TapHelper.sees(page, CL)) return "its page \"$page\" wasn't showing, so nothing was pressed"
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val hit = TapHelper.screen(CL).filter { re.containsMatchIn(it.text.trim()) }.minByOrNull { it.bounds.top } ?: return "couldn't find \"$regex\""
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        Log.i(TAG, "Console Launcher: tapped \"${hit.text}\"")
        Thread.sleep(1_000)
        clHomeTrap()
        return null
    }

    /**
     * Settings' "Library" row (build 72c CL-classic, 8.9 on the Classic, 1240x1080): a wide screen shows Settings as two panes and
     * the row finder scrolls the big right pane, so the narrow left list (General ... Customize home, Library below) is swiped at
     * its own centre (up to 3 times). The one-list layout (Rotate) keeps the row finder.
     */
    /**
     * 72t (Thor 72s): Settings from Home. List layout: the App Settings dock action (unchanged). Grid layout ("Icon layout" or
     * "App Drawer" on screen): Profile (top left) > Settings in its popup (h3-h4).
     */
    private fun clOpenSettings(home: String): String? {
        TapHelper.freshen()
        if (TapHelper.sees("App Settings dock action", CL)) return clTap("App Settings dock action", home)
        if (!TapHelper.sees(Build72cRules.CL_GRID, CL)) return clTap("App Settings dock action", home)
        clTap("^Profile$", home)?.let { return it }
        if (!TapHelper.waitFor("^Settings$", 8_000, CL)) return "its Profile menu didn't show Settings"
        return clTap("^Settings$", "^Profile$")
    }

    private fun clFindLibrary(): String? {
        TapHelper.freshen()
        if (TapHelper.sees("^Library$", CL)) return null
        val w = MainScreen.size().width; val h = MainScreen.size().height
        val anchor = TapHelper.screen(CL).firstOrNull { Regex("^(General|Customize home)$").matches(it.text.trim()) }
        val railX = anchor?.let { Build72cRules.clRailX(it.bounds.left, it.bounds.right, w) }
        if (railX == null) return runSteps(listOf(Step.Seek("^Library$", "its Settings page has no Library row")), CL)
        for (i in 1..5) { // 72t (Thor grid layout): its rail needed 3-4 swipes
            MainScreen.input("swipe $railX ${(h * 0.85).toInt()} $railX ${(h * 0.30).toInt()} 400"); Thread.sleep(900)
            TapHelper.freshen()
            if (TapHelper.sees("^Library$", CL)) return null
        }
        return "its Settings list has no Library row (looked in its left list too)"
    }

    /**
     * Library says "<N> games · not scanned yet" (Classic): its own "Scan now" / "Scan for games" is pressed and the run waits
     * (moving = progress, up to 10 minutes) for its "Finished generating platforms" box (proven on the Classic, 8.10), whose
     * "Platforms: N / Games: M" is logged as the proof before its OK is pressed. Only pressed when the line says "not scanned yet";
     * a miss is logged, never a stop.
     */
    private fun clScan(folder: String): String? {
        fun texts(): List<String> { TapHelper.freshen(); return TapHelper.screen(CL).map { it.text.trim() } }
        if (Build72cRules.clScanned(texts(), folder) != false) return null
        val pressed = runSteps(listOf(Step.Seek("^Scan now$|^Scan for games$", "no scan button")), CL) == null &&
            (clTap("^Scan now$", "^Scan now$") == null || clTap("^Scan for games$", "^Scan for games$") == null)
        if (!pressed) { note("Console Launcher: its games aren't scanned yet and its scan button wasn't found", problem = false); return null }
        // 8.10 (Classic, proven by hand): a "Creating Platforms" box lists "Found platform: ..." and ends with "Finished generating
        // platforms. Platforms: N / Games: M" + OK (2 s for 52 games). That line is the proof; OK closes it and the folder line then
        // reads "M games · scanned 0 minutes ago".
        var last = ""; var moved = System.currentTimeMillis(); val end = moved + 10 * 60_000L
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            Thread.sleep(2_000)
            val t = texts()
            val done = t.firstNotNullOfOrNull { Build72cRules.clScanResult(it) }
            if (done != null) {
                note("Console Launcher: Finished generating platforms. Platforms: ${done.first} / Games: ${done.second}", problem = false)
                if (done.second <= 0) return "Console Launcher's scan found 0 games in its games folder ($folder)"
                clTap("^OK$", "^Creating Platforms$")?.let { note("Console Launcher: its scan box's OK: $it", problem = false) }
                Thread.sleep(1_500)
                if (Build72cRules.clScanned(texts(), folder) == true) note("Console Launcher: its games folder now reads scanned", problem = false)
                return null
            }
            if (Build72cRules.clScanned(t, folder) == true) { note("Console Launcher: its scan finished", problem = false); return null }
            val sig = t.joinToString("|"); if (sig != last) { last = sig; moved = System.currentTimeMillis() }
            if (System.currentTimeMillis() - moved > 4 * 60_000L) break
        }
        note("Console Launcher: its scan didn't finish while RGF waited (it goes on by itself)", problem = false)
        return null
    }

    /** Android's "Default home app" box (permissioncontroller) opened by a stray press: Back, never a row. */
    private fun clHomeTrap() {
        TapHelper.freshen()
        if (TapHelper.screen().any { Build72cRules.clHomeChooser(it.pkg, it.text) }) {
            MainScreen.input("keyevent 4")
            note("Console Launcher: Android's home-app chooser opened and was closed with Back (nothing chosen)", problem = false)
            Thread.sleep(1_000)
        }
    }

    /**
     * All-files suggestions ("Don't use <label> › <folder>"): every one except the games folder is taken out. Build 72c CL-72f
     * (8.10 crawl, Rotate: 7 suggestions, only the first in view at 720 px): only buttons inside the list (between its "Found on
     * this device" header and the Next button) are tapped; when none is in view the list itself is swiped up; it ends when a
     * swipe changes nothing. Then the list is swiped back down until the page title shows again (else Next would be refused).
     */
    private fun clKeepOnly(games: java.io.File): String? {
        var taken = 0
        var stillSwipes = 0
        for (i in 1..30) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            val items = TapHelper.screen(CL)
            val top = items.firstOrNull { it.text.trim() == "Found on this device" }?.bounds?.bottom ?: 0
            val bottom = items.filter { it.text.trim() == "Next" }.minOfOrNull { it.bounds.top } ?: MainScreen.size().height
            val x = items.firstOrNull { Build72cRules.clDropThis(it.text, Build72cRules.clFolderName(RomFolders.relPath(games))) && Build72cRules.inBand(it.bounds.centerY(), top, bottom) }
            if (x != null) {
                TapHelper.tapAt(x.bounds.exactCenterX(), x.bounds.exactCenterY())
                Log.i(TAG, "Console Launcher: took out \"${x.text}\"")
                taken++; stillSwipes = 0
                Thread.sleep(1_200)
                continue
            }
            if (bottom - top < 120) break
            val before = TapHelper.signature(CL)
            val cx = MainScreen.size().width / 2
            MainScreen.input("swipe $cx ${bottom - 40} $cx ${top + 60} 400"); Thread.sleep(900)
            if (TapHelper.signature(CL) == before && ++stillSwipes >= 2) break
        }
        // Back to the top of the list: the page title must be in view for the Next press.
        for (i in 1..8) {
            TapHelper.freshen()
            if (TapHelper.sees("^Where are your games\\?$", CL)) break
            val items = TapHelper.screen(CL)
            val top = items.firstOrNull { it.text.trim() == "Found on this device" }?.bounds?.bottom ?: (MainScreen.size().height / 4)
            val bottom = items.filter { it.text.trim() == "Next" }.minOfOrNull { it.bounds.top } ?: (MainScreen.size().height * 3 / 4)
            val cx = MainScreen.size().width / 2
            MainScreen.input("swipe $cx ${top + 40} $cx ${bottom - 40} 400"); Thread.sleep(900)
        }
        if (taken > 0) note("Console Launcher: took out $taken other suggested folder(s), kept ${games.name}", problem = false)
        return null
    }

    /**
     * Settings > Library (build 72c CL-72f): its GAME FOLDERS line for the games folder ("SD card › ROMs") and the games under it
     * ("3497 games · not scanned yet") with N > 0; "N platforms · M games" is added when it is in view. Not read = a problem,
     * never "done" or "already set up".
     */
    private fun clProof(folder: String): String? {
        TapHelper.freshen()
        val texts = TapHelper.screen(CL).map { it.text.trim() }
        // Not read = not checked (the Results row then comes from PostChecks: "not checked" or the picker grant), never "done".
        val count = Build72cRules.clFolderGames(texts, folder) ?: return null.also { note("Console Launcher: its Library page didn't show the games folder $folder, so it isn't checked", problem = false); unproven += "$CL:library" }
        if (count <= 0) return "Console Launcher found 0 games in its games folder ($folder)"
        val platforms = texts.firstNotNullOfOrNull { Build72cRules.clCounts(it) }?.let { ", ${it.first} platforms · ${it.second} games" }.orEmpty()
        note("Console Launcher: games folder $folder, $count games$platforms (read back)", problem = false); proven += CL
        return null
    }

    /**
     * Build 72c route (AUTOMATION_QUEUE.md "RPCSX", firmware route proven by hand on the Classic from pm clear, 3 passes;
     * maps/net.rpcsx/crawl-20250425-classic). First launch downloads its core (25-41 s, needs internet) and restarts itself, so
     * the main page is waited for with fresh reads after that. Menu > "Firmware: None" > Android's file picker > PS3UPDAT.PUP
     * (where RGF's firmware finder found it) > "Firmware: 4.92" (7 s). Then RPCSX compiles the firmware's modules by itself for
     * about 25 minutes ("Firmware Installation" notification, file N of 142): it is NEVER force-stopped then (a stopped compile
     * doesn't resume): it is left running ([keepRunning]) and the run's end says how far it got. Re-run: "Firmware: 4.92" with
     * the compile finished = already set up; with the compile cut short (no notification, fewer than 168 modules in its log) the
     * PUP is picked again from "Firmware: 4.92", which starts it again. Games stay by hand (RPCSX copies whole games).
     */
    // 72p (RP6 72o run 2: "its preparing wasn't seen to start" after a finished compile): its log is read before RGF opens it
    // (opening it starts a new log), so a compile finished earlier is said as such.
    val RPCSX_FIRMWARE = Script("RPCSX firmware", RPCSX, skip = { rpcsxLogBefore = rpcsxLogLines(); rpcsxLogAgeBefore = rpcsxLogAgeMs(); needsFile(it, "PS3UPDAT.PUP", "PS3UPDAT.PUP (the PS3 firmware)") }) { _ ->
        listOf(
            Step.WaitFor("^Open menu$|^Downloading RPCSX|$RPCSX_FAILED", 30_000),
            Step.WaitGone("^Downloading RPCSX", 180_000, why = "its core download didn't finish (it needs internet)"),
            Step.Do { rpcsxDownloadFailed() }, // 72q: GitHub's hourly limit: Retry once, else an info line (never red)
            Step.Pause(3_000), Step.WaitFor("^Open menu$", 30_000), // a fresh read after its restart
            Step.Do { tapLabel("^Open menu$", RPCSX) },
            Step.WaitFor("^Firmware: ", 5_000),
            Step.Do { rpcsxJustInstalled = false; null },
            Step.IfShown("^Firmware: None$", listOf(
                Step.Do { rpcsxJustInstalled = true; tapLabel("^Firmware: None$", RPCSX) },
                Step.Do { rpcsxPickPup() },
                Step.WaitFor("^Firmware: \\d", 60_000, why = "its firmware didn't install")
            )),
            // Re-run after a compile that was cut short: pick the PUP again from "Firmware: 4.92" (starts the compile again).
            Step.Do { if (!rpcsxJustInstalled && Build72cRules.rpcsxCompileCut(rpcsxNotification(), rpcsxLogBefore, rpcsxLogAgeBefore)) { rpcsxJustInstalled = true; note("RPCSX: its firmware compile was cut short before; picking PS3UPDAT.PUP again", problem = false); tapLabel("^Firmware: \\d", RPCSX) } else null },
            Step.IfShown("Show roots|^Recent$|^Downloads$", listOf(Step.Do { rpcsxPickPup() }, Step.Pause(3_000)), inPkg = PICKER),
            Step.Do { MainScreen.input("keyevent 4"); null }, // close the menu; RPCSX stays as it is
            Step.Do { rpcsxState() }
        )
    }

    private const val RPCSX = "net.rpcsx"

    /** RPCSX's box when its own core download from GitHub fails (RG557 72o: GitHub's hourly API limit, 60 per Wi-Fi). */
    private const val RPCSX_FAILED = "Failed to download RPCSX"

    /**
     * 72q (RG557 72o: "Failed to download RPCSX" at 01:12 and 01:40, fine at 01:52 after GitHub's hourly window reset): Retry
     * pressed once; still failing = RPCSX's firmware is left with an info line and a To do line (never red); it finishes its
     * own download when opened later.
     */
    private fun rpcsxDownloadFailed(): String? {
        TapHelper.freshen()
        if (!TapHelper.sees(RPCSX_FAILED, RPCSX)) return null
        note("RPCSX: its own download from GitHub failed, so Retry was pressed once", problem = false)
        tapLabel("^Retry$", RPCSX)
        Thread.sleep(3_000)
        val end = System.currentTimeMillis() + 240_000L
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            TapHelper.freshen()
            if (TapHelper.sees("^Open menu$", RPCSX)) return null
            if (TapHelper.sees(RPCSX_FAILED, RPCSX)) break
            Thread.sleep(2_000)
        }
        if (RunControl.stopRequested) return STOPPED
        lastSkipped = Build72cRules.RPCSX_DOWNLOAD_LATER
        return NEXT // ends its steps here: no error, its skip line says what to do
    }

    /** Apps a script leaves running on purpose (RPCSX's firmware compile): never force-stopped by the run until it ends. */
    val keepRunning: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /** RPCSX's "Firmware Installation" notification text ("Progress: file N of 142 ..."), or "" when there is none. */
    fun rpcsxNotification(): String = try {
        val out = String(ShizukuShell.run("dumpsys notification --noredact").out)
        Build72cRules.rpcsxProgress(out)
    } catch (_: Exception) { "" }

    private fun rpcsxLog(): String = rpcsxLogLines()

    /** 72p: RPCSX's log lines as they were before this run opened it (read in its script's skip check). */
    @Volatile private var rpcsxLogBefore = ""
    @Volatile private var rpcsxLogAgeBefore = Long.MAX_VALUE

    /**
     * Build 72l (Classic 72k: "0 of 168 modules" though RPCSX.log had all 168): the log is 2+ MB, so only the lines the rules read
     * are fetched (grep on the handheld), from the newest of files/cache/RPCSX.log and cache/RPCSX.log.
     */
    fun rpcsxLogLines(): String = try {
        val base = "/sdcard/Android/data/$RPCSX"
        String(ShizukuShell.run("f=\$(ls -t $base/files/cache/RPCSX.log $base/cache/RPCSX.log 2>/dev/null | head -1); " +
            "[ -n \"\$f\" ] && grep -E '${Build72cRules.RPCSX_LOG_LINES}' \"\$f\"").out)
    } catch (_: Exception) { "" }

    /**
     * Build 72j (RPCSX Rotate): PS3UPDAT.PUP from internal Download's top first (no folder walk), then internal storage's bios
     * folder, then the card's bios walk (~140 swipes through ~340 files there). The picker's Search is never used.
     */
    private fun rpcsxPickPup(): String? = pickPupFirst("PS3UPDAT.PUP", "RPCSX")

    /**
     * A firmware file (PS3UPDAT.PUP, PSVUPDAT.PUP, PSP2UPDAT.PUP) in an open file picker, Downloads first (build 72j/72k:
     * RPCSX and Vita3K on the Rotate; the picker opens at its last place, which was the card's ~340-file bios folder).
     */
    private fun pickPupFirst(name: String, app: String): String? {
        val internal = java.io.File("/storage/emulated/0")
        val dl = (internal.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("Download", true) } ?: java.io.File(internal, "Download"))
        val inDl = java.io.File(dl, name).isFile
        val bios = try { BiosFolders.dirOn(internal) } catch (_: Exception) { null }
        val inBios = bios?.walkTopDown()?.maxDepth(2)?.firstOrNull { it.isFile && it.name.equals(name, true) }
        val card = lastPad?.files?.get(name)
        val cardInside = RomFolders.isInternal(lastPad?.cardRoot.orEmpty())
        for (from in Build72cRules.pupPickOrder(inDl, inBios != null, card != null && !cardInside)) {
            val err = when (from) {
                "download" -> pickDownload(name)
                "internal" -> pickFolder(inBios!!.parentFile!!.relativeTo(internal).path.split('/').filter { it.isNotEmpty() }, file = inBios.name, root = internal.absolutePath)
                else -> pickFolder(card!!.dropLast(1), file = card.last())
            }
            if (err == null) { note("$app: $name picked from " + mapOf("download" to "Download", "internal" to "internal storage's bios folder", "card" to "the card's bios folder")[from], problem = false); return null }
            if (err == STOPPED || err == NO_PICKER) return err
            // 23 Dec (Fable review, RG DDS): the card couldn't be reached in the picker (its menu never opened), so a copy of the file
            // is put in Download, where the picker already is, and picked there. Only then: no copy is made when the card works.
            if (from == "card" && !inDl && card != null && lastPad != null) {
                val src = java.io.File(lastPad!!.cardRoot.trimEnd('/') + "/" + card.joinToString("/"))
                val dst = java.io.File(dl, name)
                if (src.isFile && ShizukuShell.run("cp " + ShizukuShell.q(src.absolutePath) + " " + ShizukuShell.q(dst.absolutePath)).ok && dst.length() == src.length()) {
                    indexFile?.invoke(dst.absolutePath); Thread.sleep(1_000)
                    onNote?.invoke("$app: the card couldn't be reached in its picker, so a copy of $name was put in Download", false)
                    val e2 = pickDownload(name)
                    if (e2 == null) { note("$app: $name picked from Download (a copy from the card)", problem = false); return null }
                }
            }
            note("$app: $name couldn't be picked from $from ($err), trying the next place", problem = false)
            MainScreen.input("keyevent 4"); Thread.sleep(800); TapHelper.freshen()
            if (!TapHelper.sees("Show roots", PICKER)) return err // the picker closed: nothing more to try here
        }
        // A no-card handheld: the file was put in Download for it (as before).
        return if (cardInside && card != null) pickDownload(card.last()) else "$name isn't in Download, internal storage's bios folder or on the card"
    }

    /** After the firmware pick: compiling (left running, said so) or done (fw.json + finished compile). */
    /** True when this run picked the PUP (fresh install or a resume): its compile is about to start, so it is waited for. */
    @Volatile private var rpcsxJustInstalled = false

    /**
     * After the firmware step (build 72c, Classic 72g: "installed and prepared" was said from fw.json alone and RPCSX was then
     * force-stopped 1.9 s later at "file 0 of 142"): RPCSX is never force-stopped by this run from here on ([keepRunning]).
     * "Prepared" only when its log shows all 168 modules and no notification; after a pick, up to 60 s for the compile to start.
     */
    private fun rpcsxState(): String? {
        keepRunning += RPCSX
        val fw = try { String(ShizukuShell.run("cat /sdcard/Android/data/$RPCSX/files/fw.json").out) } catch (_: Exception) { "" }
        val ver = Build72cRules.rpcsxFirmware(fw) ?: return "its firmware didn't read back as installed (fw.json)"
        proven += RPCSX // fw.json read back; its compile state is said below
        var progress = rpcsxNotification(); var log = rpcsxLog()
        if (rpcsxJustInstalled) {
            val end = System.currentTimeMillis() + 60_000
            while (!Build72cRules.rpcsxCompileStarted(progress, log) && !Build72cRules.rpcsxCompileDone(progress, log) && System.currentTimeMillis() < end) {
                if (RunControl.stopRequested) return STOPPED
                Thread.sleep(3_000); progress = rpcsxNotification(); log = rpcsxLog()
            }
        }
        // 72p: a compile that finished before this run is in the log as it was before RGF opened RPCSX (it starts a new one).
        if (!rpcsxJustInstalled && progress.isEmpty() && !Build72cRules.rpcsxCompileDone(progress, log) && Build72cRules.rpcsxCompileDone("", rpcsxLogBefore)) log = rpcsxLogBefore
        when {
            Build72cRules.rpcsxCompileDone(progress, log) -> note("RPCSX: firmware $ver installed and prepared (${Build72cRules.rpcsxCompiled(log)} modules in its log)", problem = false)
            progress.isNotEmpty() || Build72cRules.rpcsxCompileStarted(progress, log) ->
                note("RPCSX: firmware $ver installed; it is still preparing it (" + progress.ifEmpty { "Compiling PPU Modules" } + "), leave RPCSX open for about 25 minutes", problem = false)
            else -> { note("RPCSX: firmware $ver installed (fw.json); its preparing wasn't seen to start, so it isn't checked", problem = false); unproven += "$RPCSX:compile"; proven -= RPCSX }
        }
        return null
    }

    /**
     * Build 72c route (AUTOMATION_QUEUE.md "Swiff", proven by hand on the Rotate from pm clear; maps/io.navivani.swiff/
     * crawl-1.4.1-rotate, SWIFF_CRAWL_1.4.1_rotate.md). Only its first-run pages (no games folder, private settings): Next x5,
     * Finish, then Close on "Thank you for using Swiff!" (shown at every start; its "Ask for tip on startup" setting is the
     * developer's and is left alone). Every tap is after a fresh read showing that page's title. Never pressed: the Flashpoint
     * download, Newgrounds login, Share, Ko-Fi or Discord. Proof: its Home "Initialize the Flashpoint database ..." (or Library).
     */
    val SWIFF_SETUP = Script("Swiff setup", SWIFF) { _ ->
        listOf(
            Step.WaitFor("^Welcome to$|^Thank you for using Swiff!$|^Initialize the Flashpoint database", 20_000),
            Step.IfShown("^Welcome to$", listOf(
                Step.Do { pageTap(SWIFF, "^Next$", "^Welcome to$") }, Step.WaitFor("^Extra permissions$", 8_000),
                Step.Do { pageTap(SWIFF, "^Next$", "^Extra permissions$") }, Step.WaitFor("^Flashpoint database$", 8_000),
                Step.Do { pageTap(SWIFF, "^Next$", "^Flashpoint database$") }, Step.WaitFor("^Newgrounds integration$", 8_000),
                Step.Do { pageTap(SWIFF, "^Next$", "^Newgrounds integration$") }, Step.WaitFor("^Join our community$", 8_000),
                Step.Do { pageTap(SWIFF, "^Next$", "^Join our community$") }, Step.WaitFor("^Discover features$", 8_000),
                Step.Do { pageTap(SWIFF, "^Finish$", "^Discover features$") }
            )),
            Step.WaitFor("^Thank you for using Swiff!$", 10_000, optional = true),
            Step.IfShown("^Thank you for using Swiff!$", listOf(Step.Do { pageTap(SWIFF, "^Close$", "^Thank you for using Swiff!$") }, Step.Pause(1_000))),
            Step.WaitFor("^Initialize the Flashpoint database|^Library$", 10_000, why = "it didn't reach its Home page"),
            Step.Do { note("Swiff: first-run pages done (Home reached)", problem = false); proven += SWIFF; null }
        )
    }

    private const val SWIFF = "io.navivani.swiff"

    /** A fresh read must show [page], then a finger tap on the TOPMOST element matching [regex] (its clickable parent is under it). */
    private fun pageTap(pkg: String, regex: String, page: String): String? = pageTapOnce(pkg, regex, page)?.let { if (boxCheck(pkg)) pageTapOnce(pkg, regex, page) else it }
    private fun pageTapOnce(pkg: String, regex: String, page: String): String? {
        TapHelper.freshen()
        if (pkg in PRESS_AGAIN) settle(pkg)
        if (!TapHelper.sees(page, pkg)) return "its page \"$page\" wasn't showing, so nothing was pressed"
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        fun button() = TapHelper.screen(pkg).filter { re.containsMatchIn(it.text.trim()) }.minByOrNull { it.bounds.top }
        val hit = button() ?: return "couldn't find \"$regex\""
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        Log.i(TAG, "$pkg: tapped \"${hit.text}\"")
        Thread.sleep(1_000)
        if (pkg in PRESS_AGAIN && hit.checked == null) for (retry in 1..2) {
            // Moved on: its page or button is gone, or Android's folder picker is in front. An unreadable screen counts as moved: never pressed blind.
            fun still(): TapHelper.Item? { TapHelper.freshen(); return if (TapHelper.sees(page, pkg) && TapHelper.screen(PICKER).isEmpty()) button() else null }
            val end = System.currentTimeMillis() + 4_000
            while (still() != null && System.currentTimeMillis() < end) { if (RunControl.stopRequested) return null; Thread.sleep(500) }
            val again = still() ?: break
            note("${Build72cRules.appWord(pkg)}: \"${hit.text}\" was pressed but the page didn't move on, pressed again", problem = false)
            TapHelper.tapAt(again.bounds.exactCenterX(), again.bounds.exactCenterY())
            Thread.sleep(1_000)
        }
        return null
    }

    /**
     * Apps whose page presses wait for a still page, are checked, and repeated if the page stayed (Peanuts Native on the RG DDS, 16-17 Dec:
     * a press on Continue, then on Later, made while the page was still sliding in, was lost). Added app by app.
     */
    private val PRESS_AGAIN = setOf(PEANUTS)

    /** Waits until two reads 400 ms apart show the same page (up to 4 s). */
    private fun settle(pkg: String) {
        fun sig() = TapHelper.screen(pkg).joinToString("\n") { "${it.text}|${it.bounds.toShortString()}" }
        var last = sig(); val end = System.currentTimeMillis() + 4_000
        while (System.currentTimeMillis() < end) { Thread.sleep(400); TapHelper.freshen(); val now = sig(); if (now == last && now.isNotEmpty()) return; last = now }
    }

    /**
     * Build 72c P9 (PROBLEM_LOG.md P9, route proven by hand on the Rotate, Android 12; maps/com.virtualapplications.play
     * PLAY_CRAWL_0.72_*.md + investigate-72b). Play! 0.72 has no wizard: its games folder is a kept folder grant. Both storage
     * permissions are granted first (Android 12 otherwise asks "Allow Play! to access photos and media"). Its drawer's
     * content-desc is INVERTED, so open/closed is read from the subtitle under "Play!": "Menu" = open, "Games - Unsorted" =
     * closed. "Add Folder" is tapped only after a fresh read shows "Menu" (with the drawer closed that spot can be a game tile,
     * which STARTS A GAME). Picker: the folder map's ps2 folder > USE THIS FOLDER > ALLOW. Proof: a library line
     * "<storage id>%3A<path>%2F<ps2 folder>%2F<game>". Re-run: already listed = already set up, nothing pressed.
     */
    val PLAY_SETUP = Script("Play! setup", PLAY, grantLabel = "Play!",
        permissions = listOf("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"),
        skip = { noFolder(it, "ps2", "PS2") ?: needsGames(RomFolders.find(it.cardRoot, "ps2")) }) { pad -> // 72p: empty ps2 = info
        val ps2 = RomFolders.find(pad.cardRoot, "ps2")
        if (ps2 == null) emptyList() else {
            val listed = Build72cRules.playListedRegex(ps2.name)
            listOf(
                Step.WaitFor("^Menu$|^Games - |No game found|$listed", 20_000),
                Step.Pause(1_500),
                Step.IfShown(listed, listOf(Step.Do { note("Play!: already set up (its library lists games from ${ps2.name})", problem = false); null })),
                Step.IfNotShown(listed, listOf(
                    // Drawer closed: the hamburger (content-desc "Navigation drawer open|closed", wording inverted: never trusted).
                    Step.IfNotShown("^Menu$", listOf(Step.Do { tapLabel("^Navigation drawer (open|closed)$", PLAY) }, Step.Pause(1_200))),
                    Step.WaitFor("^Menu$", 8_000, why = "its menu didn't open"),
                    Step.WaitFor("^Add Folder$", 5_000),
                    // A FRESH read must still say "Menu" right before the tap (the reader refreshes every read below Android 14).
                    Step.Do { TapHelper.freshen(); if (!TapHelper.sees("^Menu$", PLAY)) "its menu wasn't open, so Add Folder wasn't tapped (that spot can start a game)" else tapLabel("^Add Folder$", PLAY) },
                    pickIn(ps2),
                    Step.Do { allowedThen("^Games - |$listed", PLAY) },
                    Step.WaitFor(listed, 30_000, why = "its library didn't list the PS2 games")
                )),
                Step.Pause(1_000)
            )
        }
    }

    private const val PLAY = "com.virtualapplications.play"

    /**
     * Build 72c P10 part 2 (PROBLEM_LOG.md "P10 Redream: confirmed on handhelds", proven end to end on the RP6). Owner: Lite
     * mode is the default; UPGRADE TO PREMIUM is never pressed. Redream's licence page (every launch) ignores injected taps
     * and keys, so its keys go to the built-in pad's own device by sendevent: D-pad Down (ABS_HAT0Y), then the screen is
     * checked (the UPGRADE button loses its blue fill when the focus moves to CONTINUE IN LITE MODE: cfg-samples
     * rp6-after-cfg.png vs rp6-hat-down.png) and only then A (BTN_SOUTH 304); Welcome "Go to Library" A; Library "Add
     * Directory" A; Android's picker > the dreamcast folder > USE THIS FOLDER > ALLOW; then a CLEAN exit (nav bar: Up, Right x5
     * to EXIT, A), because gamedir is only saved on exit. Proof: redream.cfg reads back gamedir=content://...dreamcast.
     * sendevent refused (Rotate, RG557, Konkr: "Permission denied") or the focus not confirmed: nothing more is pressed, and
     * the run gives the by-hand line ([REDREAM_BY_HAND]). Redream is a by-hand app, so this is never red.
     */
    // Build 72c P10b (RP6 72d: nobody answered "Allow redream to access files in dreamcast?"): grantLabel turns on the
    // ShellTap Allow watcher (the dialog says the lower-case label "redream"), and redreamAllow presses it explicitly too.
    val REDREAM_LITE = Script("Redream Lite mode", REDREAM, grantLabel = "redream",
        skip = { if (OldCard.allGone(OldCard.listed(redreamCfgText(), "gamedir"))) OldCard.byHand("Redream", "choose Library > Add Directory and pick this card's Dreamcast folder") else if (redreamHasGamedir()) "it already has a games folder" else noFolder(it, "dreamcast", "Dreamcast") }) { pad ->
        val dc = RomFolders.find(pad.cardRoot, "dreamcast")
        if (dc == null) emptyList() else listOf(
            Step.Pause(6_000), // its licence page (native: no readable dump)
            Step.Do { redreamLiteMode() },
            Step.Pause(3_000),
            Step.Do { redreamKey(1, 304, "A on Go to Library") },
            Step.Pause(3_000),
            Step.Do { redreamKey(1, 304, "A on Add Directory") },
            pickIn(dc),
            Step.Do { redreamAllow(dc.name) },
            // Build 72c (RP6 72c: picked, then "gamedir is empty"): Redream's own log must say it added the folder, then the
            // clean exit must make it write redream.cfg after that line; only then is gamedir read back.
            Step.Do { redreamWaitLog(dc.name, saved = false, 30_000) },
            Step.Pause(1_500),
            Step.Do { redreamCleanExit() },
            Step.Do { redreamWaitLog(dc.name, saved = true, 20_000) },
            Step.Do { if (redreamHasGamedir()) { note("Redream: Lite mode, games folder set (gamedir read back in redream.cfg)", problem = false); null } else "its games folder didn't read back in redream.cfg (gamedir is empty)" }
        )
    }

    /** By-hand line when the pad route can't be used (owner's words, 28 Nov). */
    // Build 72c C18 (owner): ONE line when the pad route can't be used (it replaces the "set up in Lite mode" line, see buildTodo).
    const val REDREAM_BY_HAND = "Redream is set up in Lite mode: open Redream, choose Continue in Lite mode (D-pad Down, A), then Library > Add Directory > your dreamcast folder > Use this folder > Allow. To upgrade later, choose Upgrade to Premium."

    private const val REDREAM = "io.recompiled.redream"

    private fun redreamCfgText(): String = try { String(ShizukuShell.run("cat /sdcard/Android/data/$REDREAM/files/redream.cfg").out) } catch (_: Exception) { "" }

    /** redream.cfg has a games folder (gamedir=content://...). */
    fun redreamHasGamedir(): Boolean = Build72cRules.redreamGamedir(redreamCfgText()) != null

    /** One sendevent press on the built-in pad: [type] 3 = EV_ABS (hat, [value] -1/1 then 0), 1 = EV_KEY (down then up). Checked. */
    private fun redreamKey(type: Int, code: Int, what: String, value: Int = 1): String? {
        val node = padNode() ?: return "couldn't find the controller's input device"
        val r = ShizukuShell.run("sendevent $node $type $code $value && sendevent $node 0 0 0 && sleep 0.15 && sendevent $node $type $code 0 && sendevent $node 0 0 0")
        val why = Build72cRules.sendeventProblem(r.code, r.text, r.err)
        Log.i(TAG, "Redream $what on $node: ${why ?: "sent"}")
        Thread.sleep(700)
        return why?.let { "$what couldn't be sent to the controller ($it)" }
    }

    /** Licence page: Down, then A only once the screen shows the focus on CONTINUE IN LITE MODE. */
    private fun redreamLiteMode(): String? {
        // Build 72c: a blue band anywhere in the lower part of the screen (layout-free: RP6 1920x1080 seen, Classic 1080x1240 not yet).
        fun upgradeFocused(): Boolean? = MainScreen.screenshot()?.let { Build72cRules.redreamBlueBand(it.width, it.height) { x, y -> it.getPixel(x, y) } }
        val before = upgradeFocused() ?: return "its licence page couldn't be looked at, so nothing was pressed"
        if (!before) return "its licence page didn't show the focus on UPGRADE TO PREMIUM, so nothing was pressed"
        redreamKey(3, 17, "D-pad Down")?.let { return it }
        val after = upgradeFocused() ?: return "its licence page couldn't be looked at after Down, so A wasn't pressed"
        if (after) return "the focus didn't move to CONTINUE IN LITE MODE, so A wasn't pressed"
        return redreamKey(1, 304, "A on Continue in Lite mode")
    }

    /** Redream's own log, files/redream.log (readable by the shell). */
    private fun redreamLog(): String = try { String(ShizukuShell.run("cat /sdcard/Android/data/$REDREAM/files/redream.log").out) } catch (_: Exception) { "" }

    /**
     * Waits (at most [ms]) for redream.log to show the folder added ("LIB add directory content://...<folder>"), or with
     * [saved], a "write .../redream.cfg" after that line (the clean exit). Logs the proof line; returns the problem or null.
     */
    private fun redreamWaitLog(folder: String, saved: Boolean, ms: Long): String? {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (RunControl.stopRequested) return STOPPED
            val log = redreamLog()
            if (if (saved) Build72cRules.redreamSavedAfterAdd(log, folder) else Build72cRules.redreamAddedAt(log, folder) >= 0) {
                note(if (saved) "Redream: its clean exit saved redream.cfg (redream.log)" else "Redream: " + log.lines()[Build72cRules.redreamAddedAt(log, folder)].trim().substringAfter("LIB").trim() + " (redream.log)", problem = false)
                return null
            }
            Thread.sleep(1_000)
        }
        return if (saved) "its EXIT didn't save redream.cfg (no write after the folder was added in redream.log)" else "it didn't add the $folder folder (no \"add directory\" in redream.log)"
    }

    /**
     * gamedir is only saved when Redream exits cleanly. Build 72c P10b (proven by hand on the RP6, investigate-72d 12-14): from
     * "Add Directory" ONE Up lands on the folder row just added (its A would REMOVE it), so: Up, Up (nav bar, LIBRARY), Right x4
     * (EXIT), A. Never a force-stop before this.
     */
    private fun redreamCleanExit(): String? {
        repeat(2) { redreamKey(3, 17, "D-pad Up (to the nav bar)", value = -1)?.let { e -> return e } }
        repeat(Build72cRules.REDREAM_EXIT_RIGHTS) { redreamKey(3, 16, "D-pad Right (nav bar)")?.let { e -> return e } }
        return redreamKey(1, 304, "A on EXIT")
    }

    /**
     * Android's "Allow redream to access files in <folder>?" after USE THIS FOLDER: ALLOW about 1.2 s after it shows (proven on
     * the RP6), unless the folder is already in redream.log (the watcher pressed it). Waits up to 10 s; never fails here.
     */
    private fun redreamAllow(folder: String): String? {
        val end = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            if (Build72cRules.redreamAddedAt(redreamLog(), folder) >= 0) return null
            val box = TapHelper.screen().firstOrNull { it.pkg.contains("documentsui") && Regex("(?i)^\\s*allow\\s*$").matches(it.text) }
            if (box != null) {
                Thread.sleep(1_200)
                if (!TapHelper.pressId("android:id/button1", box.pkg)) TapHelper.press("Allow", exact = true, pkg = box.pkg, scroll = false)
                Log.i(TAG, "Redream: pressed Allow for the $folder folder")
                return null
            }
            Thread.sleep(500)
        }
        return null
    }

    /**
     * The owner's answer before Start (owner item 5, 27 Nov): may Set Up accept an app's first-run terms for the user?
     * Only a script that checks this ever presses a terms page's button; with "no" that page is left to the user.
     */
    @Volatile var acceptTerms = false

    /** Set by the run: copies YabaSanshiro's Saturn BIOS once its first start has made its folders (package -> problem or null). */
    @Volatile var afterYabaStart: ((String) -> String?)? = null

    private fun yabaStarted(pkg: String) = try {
        ShizukuShell.run("ls -d /sdcard/Android/data/$pkg/files/yabause/bios").code == 0
    } catch (_: Exception) { false }

    /** Android's own runtime-permission box (storage, media) over an app: "Allow" (never anything else, never another window). */
    private fun allowPermissionBox(): Boolean {
        val box = try { TapHelper.screen().firstOrNull { it.pkg.contains("permissioncontroller") && Regex("(?i)^ *(allow|allow all|while using the app)$").matches(it.text) } } catch (_: Exception) { null } ?: return false
        TapHelper.tapAt(box.bounds.exactCenterX(), box.bounds.exactCenterY())
        Log.i(TAG, "pressed \"" + box.text + "\" in Android's permission box")
        Thread.sleep(1_200)
        return true
    }

    private val YABA_BIOS_FILE = Regex("(?i)^(sega_101|mpr-17933|mpr-18100|sega1003|saturn_bios|sega_100)[.]bin$")

    /**
     * YabaSanshiro (2 Pro, Pro, free): its first page is a terms/privacy page with START (RG557, 27 Nov), and that start
     * makes its folders. With the user's yes to "accept first-run terms" START is pressed; its update offer is closed
     * (Close, never Update) and the "settings were reset" notice answered OK; the Saturn BIOS is copied ([afterYabaStart]);
     * then in its Settings tab (mapped on the RG557: General / Bios, "Built-in BIOS") the copied BIOS is chosen if its
     * list names it (optional). Resolution and key map are left for now (their lists weren't mapped). Its game list
     * animates without end, so nothing on it is read.
     */
    private fun yabaSetup(pkg: String) = Script("YabaSanshiro setup", pkg,
        permissions = listOf("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"),
        skip = { _ -> if (!acceptTerms && !yabaStarted(pkg)) Build72cRules.YABA_FIRST_OPEN else null }) { pad ->
        val bios = BiosFolders.dir(java.io.File(pad.cardRoot)) // build 71 (M1)
            ?.walkTopDown()?.maxDepth(2)?.filter { it.isFile && YABA_BIOS_FILE.matches(it.name) }?.map { it.name }?.sorted()?.toList().orEmpty()
        val biosRe = bios.joinToString("|") { Regex.escape(it) }
        // 76y15 (Odin 3 Portal, 3.1.3-PRO, mapped by hand 7 Dec 22:20): its Bios box is "Use Built-in BIOS" / "Use External BIOS
        // File"; the second shows "Available BIOS Files" and ADD BIOS FILE (Android's file picker); the picked file then shows
        // ticked ("sega_101.bin  Verified"); OK. The US BIOS first, picked from the card (the internal-only picker differs).
        val biosFile = if (RomFolders.isInternal(pad.cardRoot)) null else BiosFolders.dir(java.io.File(pad.cardRoot))
            ?.walkTopDown()?.maxDepth(2)?.filter { it.isFile && YABA_BIOS_FILE.matches(it.name) }
            ?.sortedBy { if (it.name.equals("sega_101.bin", true)) 0 else 1 }?.firstOrNull()
        val pickRe = biosFile?.let { "^\\s*" + Regex.escape(it.name) + "\\s*$" }
        // 76y15 (owner 7 Dec 22:19: a box about moving folders stayed up until "Leave" was pressed): any move/migrate box is
        // left as it is (Leave / Later / Not now), never the button that moves anything.
        val leaveMoveBox = Step.IfShown("(?i)migrat|move (your |the )?(game |data )?(files|folders)",
            listOf(Step.Press("(?i)^(leave|later|not now|keep|skip)$", optional = true, scroll = false), Step.Pause(1_500)))
        listOf(
            // 72q (YabaSanshiro RP6 29 Nov): Google Play's "Buy game to continue" comes before its own first page on an own-APK copy:
            // checked first, nothing pressed there (never Buy), and its licence line goes under To do by hand.
            Step.Do { playWallCheck(pkg, "YabaSanshiro 2 Pro") },
            // 76y16 (owner 7 Dec 22:24, Odin: the migration box sat about 35 s, looking stuck): it ends both waits at once.
            Step.WaitFor("(?i)terms|privacy|^\\s*start\\s*$|^Games$|^Settings$|^Load Game$|migration required", 20_000, optional = true),
            Step.IfShown("(?i)^\\s*start\\s*$", listOf(
                Step.Do { if (acceptTerms) null else Build72cRules.YABA_FIRST_OPEN },
                Step.Press("(?i)start", scroll = true),
                Step.Pause(3_000)
            )),
            Step.WaitFor("(?i)^close$|^ok$|^Games$|^Settings$|^Load Game$|migration required", 15_000, optional = true),
            Step.IfShown("(?i)update", listOf(Step.Press("(?i)close|cancel|later|not now", optional = true, scroll = false), Step.Pause(1_500))),
            Step.IfShown("(?i)reset", listOf(Step.Press("(?i)ok", optional = true, scroll = false), Step.Pause(1_500))),
            // 76x7d (Odin 3 Portal, 3.1.3-PRO first open, owner 7 Dec "not now"): a "Yaba Sanshiro Z v3.1.3" what's-new box (Close),
            // then "Game Data Migration Required" (Later / Migrate Now): Later, nothing of the user's is moved.
            Step.IfShown("(?i)^close$", listOf(Step.Press("(?i)^close$", optional = true, scroll = false), Step.Pause(2_000))),
            Step.WaitFor("(?i)migration required|^Games$", 6_000, optional = true),
            leaveMoveBox,
            Step.Do {
                // Konkr test 61 (Android 12): no folders 3 s after START, and nothing readable on screen (a permission box of
                // Android's own is the likely cause). Its storage box is answered Allow, up to 20 s are given, and once its own
                // files folder exists (so it has started) its bios folder is made for it, where it looks for one.
                val end = System.currentTimeMillis() + 20_000
                while (!yabaStarted(pkg) && System.currentTimeMillis() < end && !RunControl.stopRequested) { allowPermissionBox(); Thread.sleep(1_000) }
                if (!yabaStarted(pkg) && ShizukuShell.run("ls -d /sdcard/Android/data/$pkg/files").code == 0) {
                    StorageAccess().mkdirsForApp(java.io.File("/sdcard/Android/data/$pkg/files/yabause/bios")) // 72i: opened for YabaSanshiro
                    if (yabaStarted(pkg)) note("YabaSanshiro: it started but hadn't made its bios folder yet, so RGF Setup made it (Android/data/$pkg/files/yabause/bios)", problem = false)
                }
                if (!yabaStarted(pkg)) "its folders weren't made after its first page" else afterYabaStart?.invoke(pkg)
            },
            // 76y66 (RG DDS, Anbernic's own 1.9.4-PRO; maps/org.devmiyax.yabasanshioro2.pro/194-rgdds): the older layout keeps
            // Settings in its side menu and the games folder in Settings > Select Game Directory. RGF looked for the newer one's
            // tabs, found nothing and still said "done" with no games. Which layout it is, is read from the screen, never the version.
            Step.Do { yabaOld = false; null },
            Step.WaitFor("^drawer_open$|^Games$|^Add$|^Settings$", 15_000, optional = true),
            Step.IfShown("^drawer_open$", listOf(Step.IfNotShown("^Games$|^Add$", listOf(Step.Do { yabaOld = true; null })))),
            Step.When("its older layout", { yabaOld }, yabaOldLayout(pkg, pad, bios)),
            Step.When("its newer layout", { !yabaOld }, listOf(
            Step.Try(listOf(
                Step.WaitFor("^Settings$", 10_000),
                Step.Press("^Settings$", scroll = false),
                Step.Pause(1_500),
                Step.Find("Bios", maxSwipes = 3),
                Step.Press("^Bios$"),
                Step.Pause(1_500)
            ) + (if (bios.isEmpty()) listOf(Step.GamepadKey(4)) else listOf(
                // 76y15: 3.1.3's BIOS Selection box (see pickRe above). Its file list is kept, so a second run only ticks and OKs.
                Step.IfShown("(?i)^use external bios file$", if (biosFile == null || pickRe == null) listOf(Step.Press("(?i)^cancel$", optional = true, scroll = false)) else listOf(
                    Step.Press("(?i)^use external bios file$", scroll = false),
                    Step.Pause(1_500),
                    Step.IfNotShown(pickRe, listOf(
                        Step.Press("(?i)^add bios file$", scroll = false),
                        Step.Pause(2_500),
                        Step.Do { pickFolder(RomFolders.relPath(biosFile.parentFile!!), file = biosFile.name, root = RomFolders.rootOf(biosFile.parentFile!!)) },
                        Step.WaitFor(pickRe, 15_000, why = "the BIOS file didn't show in its BIOS list after the pick")
                    )),
                    Step.Press(pickRe, exact = false, scroll = false),
                    Step.Pause(800),
                    Step.Press("(?i)^ok$", scroll = false),
                    Step.Pause(1_500),
                    Step.Do { note("YabaSanshiro: BIOS set to ${biosFile.name} (Use External BIOS File)", problem = false); null }
                )),
                Step.IfShown(biosRe, listOf(Step.Press(biosRe, exact = false), Step.Pause(1_200))),
                Step.IfShown("(?i)^built-in bios$", listOf(Step.GamepadKey(4)))
            ))),
            leaveMoveBox,
            // 76x7 (owner 7 Dec; Moto G57, 3.1.3-PRO from the Play Store, no Buy wall; maps/org.devmiyax.yabasanshioro2.pro/crawl-moto-7dec):
            // the games folder. Bottom tab "Add" > "Add Folder" > Android's picker (saturn) > USE THIS FOLDER > ALLOW: the folder shows
            // under SCAN FOLDERS ("Roms/saturn"); "Scan All"; Back; tab "Games" reads "Games: 20" (30 files). Older versions have no Add
            // tab, so the whole part is optional there.
            // 76x7b (Moto run 15:31): its Settings page (and the BIOS box) hide the bottom tabs, so the Add check saw nothing and
            // was skipped. Back out (box, then Settings) until the tabs show again.
            Step.IfNotShown("^Add$", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
            Step.IfNotShown("^Add$", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
            Step.IfShown("^Add$", listOf(
                Step.Press("^Add$", scroll = false),
                Step.WaitFor("^Add Folder$", 8_000, why = "its Add page didn't open"),
                Step.IfNotShown("(?i)(^|/)saturn$", listOf(
                    Step.Press("^Add Folder$", scroll = false),
                    Step.PickRomFolder("saturn"),
                    // 76y13 (Odin 3 Portal 76y6 and the Moto: "the saturn folder didn't show under its scan folders"): Android's
                    // "Allow Yaba Sanshiro Z Pro to access files in saturn?" box was never answered (crawl-odin-7dec 20). ALLOW, as by hand.
                    Step.Do { pressFolderAllow("YabaSanshiro") },
                    leaveMoveBox,
                    // Back on its Add page. On the Odin's landscape screen the new row is below the bottom edge (two "games" rows fill it),
                    // so the row is not required: the game list below is the proof.
                    Step.WaitFor("(?i)(^|/)saturn$|^Add Folder$|^Scan All$|^Games: \\d", 15_000, why = "it didn't come back from Android's folder picker")
                )),
                Step.IfShown("^Scan All$", listOf(Step.Press("^Scan All$", scroll = false), Step.Pause(8_000))),
                Step.Do { yabaFolderSaved(pkg, pad.cardRoot) }
            ))))
        )
    }

    /** A line for To do by hand that a script found out itself (package -> what to do): taken by the run once the app is done. */
    val todoLines: MutableMap<String, String> = java.util.Collections.synchronizedMap(mutableMapOf())

    /**
     * 76y69 (owner, 17 Dec: "just set it up, make sure it is connected to the right folders, let it do the download at a later
     * date"): the proof is the saturn folder the app now holds, read from Android. Its game list is never waited for:
     * 1.9.4-PRO looks every game up on www.uoyabause.org, 31.5 s a game while that site doesn't answer.
     */
    private fun yabaFolderSaved(pkg: String, cardRoot: String): String? {
        var held: Boolean? = null
        for (i in 1..5) {
            if (RunControl.stopRequested) return STOPPED
            held = PostChecks.holdsGamesFolder(pkg, cardRoot, "saturn")
            if (held == true) break
            Thread.sleep(1_000)
        }
        if (held == false) return "its saturn games folder wasn't saved"
        if (held == true) { note("YabaSanshiro: connected to your saturn games folder (read back); it fills its game list when you use it", problem = false); proven += pkg }
        if (yabaOld) todoLines[pkg] = "The first time you open YabaSanshiro, choose Refresh Game List in its menu so it lists your games. It can take a while"
        return null
    }

    @Volatile private var yabaOld = false

    /** YabaSanshiro's older layout (1.9.4-PRO): side menu > Settings > Select Game Directory (Android's picker) and Bios (a list of the copied files). */
    private fun yabaOldLayout(pkg: String, pad: Pad, bios: List<String>): List<Step> {
        val saturn = RomFolders.find(pad.cardRoot, "saturn")
        // Its first scan ("Updating...") covers the menu button, 24 s on the RG DDS.
        fun settings() = listOf(
            Step.WaitGone("^Updating", 120_000, why = "it was still updating its game list after 2 minutes"),
            Step.IfNotShown("^drawer_close$", listOf(Step.Press("^drawer_open$", scroll = false), Step.Pause(1_200))),
            Step.WaitFor("^Settings$", 8_000, why = "its side menu didn't open"),
            Step.Press("^Settings$", scroll = false),
            Step.WaitFor("^Select Game Directory$", 10_000, why = "its Settings page didn't open"))
        val pick = bios.firstOrNull { it.equals("sega_101.bin", true) } ?: bios.firstOrNull()
        return (if (pick == null && saturn == null) emptyList() else settings()) +
            (if (pick == null) emptyList() else listOf(Step.Try(listOf(
                Step.Find("^Bios$", maxSwipes = 4),
                Step.WaitFor("(?i)^Choose bios$", 8_000),
                Step.IfNotShown("^" + Regex.escape(pick) + "$", listOf(Step.Press("(?i)^cancel$", scroll = false), Step.Pause(1_000))),
                Step.IfShown("^" + Regex.escape(pick) + "$", listOf(Step.Press("^" + Regex.escape(pick) + "$", scroll = false), Step.Pause(1_200),
                    Step.Do { note("YabaSanshiro: BIOS set to $pick", problem = false); null }))
            )))) +
            (if (saturn == null) listOf(Step.GamepadKey(4)) else listOf(
                Step.Find("^Select Game Directory$", maxSwipes = 4),
                Step.WaitFor("(?i)^add$", 8_000, why = "its Select Game Directory box didn't open"),
                Step.IfNotShown("(?i)(/|%2F|%3A)" + Regex.escape(saturn.name) + "/?$", listOf(
                    Step.Press("(?i)^add$", scroll = false),
                    Step.PickRomFolder("saturn"),
                    Step.Do { pressFolderAllow("YabaSanshiro") },
                    Step.WaitFor("(?i)(/|%2F|%3A)" + Regex.escape(saturn.name) + "/?$", 15_000, why = "the saturn folder didn't show in its Select Game Directory box")
                )),
                Step.Press("(?i)^ok$", scroll = false),
                Step.Pause(2_000),
                Step.IfShown("^Select Game Directory$", listOf(Step.GamepadKey(4), Step.Pause(1_500))),
                Step.Do { yabaFolderSaved(pkg, pad.cardRoot) }
            ))
    }

    /**
     * 76y13: Android's "Allow <app> to access files in <folder>?" box after a folder pick: let it settle, then ALLOW (never
     * Cancel), as SLOT_SETUP does. No box in 10 s is fine (some Android versions grant without asking).
     */
    private fun pressFolderAllow(app: String): String? {
        if (System.currentTimeMillis() - allowedPickAt < 15_000) return null // 76y67: answered right after the pick
        val end = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            val box = TapHelper.screen().firstOrNull { it.pkg.contains("documentsui") && Regex("(?i)^\\s*allow\\s*$").matches(it.text) }
            if (box != null) {
                Thread.sleep(1_200)
                if (!TapHelper.pressId("android:id/button1", box.pkg)) TapHelper.press("Allow", exact = true, pkg = box.pkg, scroll = false)
                Log.i(TAG, "$app: pressed Allow for the games folder")
                return null
            }
            Thread.sleep(500)
        }
        return if (RunControl.stopRequested) STOPPED else null
    }

    /** Mupen64Plus FZ "Rendered resolution" choices (Portal dump, 27 Nov): height -> its label. */
    private val MUPEN_RES = listOf(4320 to "5760 x 4320", 3840 to "5120 x 3840", 3240 to "4320 x 3240", 2880 to "3840 x 2880",
        2160 to "2880 x 2160", 1620 to "2160 x 1620", 1440 to "1920 x 1440", 1080 to "1440 x 1080", 720 to "960 x 720",
        600 to "800 x 600", 480 to "640 x 480", 360 to "480 x 360", 240 to "320 x 240")

    /** The largest Rendered resolution not above the screen's short side (PAID_EMU_DEFAULTS.md 2b). */
    fun mupenResolution(shortSide: Int): String = MUPEN_RES.firstOrNull { it.first <= shortSide }?.second ?: "640 x 480"

    /**
     * Mupen64Plus FZ (Pro) Retro Game Corps defaults by taps (its settings are private; owner item 8/9). From the Portal's
     * dumps (maps/dumps/SUMMARY.txt, 27 Nov): main menu ("Open main menu") > Settings group > Input > "Show in-game menu"
     * = "When slide gesture is used"; Display > "Rendered resolution" = [mupenResolution]; Profiles group > Select Profiles >
     * "Emulation profile" = Glide64-Accurate. Each part is optional and comes back to the gallery with Back.
     */
    /** 72r: Mupen started again on its gallery (menu closed) between its settings parts. */
    private fun mupenRestart(pkg: String): String? {
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(800)
        launcherOf(pkg)?.let { MainScreen.start("-n $it") } ?: ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        TapHelper.waitForApp(pkg, 20_000)
        Thread.sleep(2_500)
        return null
    }

    /** What [mupenDefaults] set last time. */
    @Volatile var mupenSet: List<String> = emptyList()

    fun mupenDefaults(pkg: String, shortSide: Int) = Script("Mupen64Plus FZ defaults", pkg) { _ ->
        val res = mupenResolution(shortSide)
        // 72q (Mupen RP6, maps/org.mupen64plusae.v3.fzurita.pro/defaults-3.0.332-rp6): after Back from a settings page its side
        // menu is still open, and "Open main menu" then closed it (Audio was opened twice): pressed only when its rows don't show.
        fun openMenu() = listOf(Step.WaitFor("Open main menu|^Settings$|^Profiles$|^Display$|^Input$", 15_000),
            Step.IfNotShown("^Settings$|^Profiles$|^Display$|^Input$", listOf(Step.Press("Open main menu", scroll = false), Step.Pause(1_200))))
        fun page(group: String, item: String) = openMenu() + listOf(
            Step.IfNotShown("^$item$", listOf(Step.Press("^$group$"), Step.Pause(800))),
            Step.Press("^$item$"), Step.Pause(1_500))
        // 72q (Mupen RP6): a choice list opens scrolled to the current value with bigger sizes ABOVE it: scrolled to its top
        // first, then the choice is found downward and read back on its row.
        fun pick(row: String, choice: String) = listOf(
            Step.Find(row, maxSwipes = 6), Step.Press("^$row$"), Step.Pause(1_200),
            Step.Do { TapHelper.scrollAllToStart(pkg, 12); Thread.sleep(400); null },
            Step.Find(Regex.escape(choice) + ".*", maxSwipes = 8), Step.Press("^" + Regex.escape(choice), exact = false), Step.Pause(1_200),
            Step.WaitFor(Regex.escape(choice), 5_000, why = "its $row didn't read back as $choice"))
        // 72r (RP6-72q 5: after Back its side menu stayed open and RGF read neither "Open main menu" nor its rows for 15 s, so
        // Display and Profiles never ran): each part ends by starting Mupen again on its gallery (a choice is saved when made).
        val back = listOf(Step.Do { mupenRestart(pkg) })
        fun mark(what: String) = Step.Do { mupenSet = mupenSet + what; null }
        listOf(
            // Build 72c C13 (Classic, maps/org.mupen64plusae.v3.fzurita.pro/crawl-3.0.332-classic): Google Play's "Buy game to continue"
            // comes up within 2 s of every launch when Play finds no licence. Checked FIRST: then nothing is pressed (never Buy),
            // Mupen is force-stopped, Home is pressed to leave Play, and its by-hand steps are the way (never an ERROR: by-hand app).
            Step.Do { playWallCheck(pkg, "Mupen64Plus FZ Pro") },
            Step.Do { mupenSet = emptyList(); null },
            Step.Try(page("Settings", "Input") + pick("Show in-game menu", "When slide gesture is used") + mark("in-game menu on the slide gesture") + back),
            Step.Try(page("Settings", "Display") + pick("Rendered resolution", res) + mark("resolution $res") + back),
            Step.Try(page("Profiles", "Select Profiles") + pick("Emulation profile", "Glide64-Accurate") + mark("emulation profile Glide64-Accurate") + back),
            Step.Do { if (mupenSet.isEmpty()) "none of its settings could be set (its pages didn't look as expected)" else null }
        )
    }

    /**
     * C13 / 72q (Mupen Classic; YabaSanshiro RP6 29 Nov, com.pairip.licensecheck.LicenseActivity on every launch): Google Play's
     * buy page in front within about 5 s of launch: nothing pressed there; the app closed; Home; the problem said, and the app
     * marked "<pkg>:playwall" so its Play licence line (and only then) goes under To do by hand.
     */
    private fun playWallCheck(pkg: String, app: String): String? {
        val end = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < end) {
            val focus = String(ShizukuShell.run("dumpsys window").out).lines().firstOrNull { it.contains("mCurrentFocus") }.orEmpty()
            TapHelper.freshen()
            if (Build72cRules.playWall(focus, TapHelper.screen(WindowRules.PLAY).map { it.text.trim() })) {
                ShizukuShell.run("am force-stop $pkg")
                MainScreen.input("keyevent 3") // Home: leaves Play without pressing anything on its page
                unproven += "$pkg:playwall"
                note("$app: Google Play asks to buy it on this handheld (nothing was pressed there); its steps are under To do by hand", problem = false)
                return "Google Play asks to buy it on this handheld (nothing pressed)"
            }
            Thread.sleep(500)
        }
        return null
    }

    val YABA_SETUP = listOf("org.devmiyax.yabasanshioro2.pro", "org.uoyabause.uranus.pro", "org.uoyabause.android").map(::yabaSetup)

    /**
     * First-run and firmware scripts (not controls), run after data folders are in place. Cannoli stays first
     * (it can move games), Daijisho last (the longest).
     */
    /**
     * 1.0.1 (owner, 1 Dec: "PICO-8 should already be supported"; Odin 3 Portal, PICO-8 for Android 1.6.6): a Godot app, so its
     * pages are drawn, with no text to read. All-files access is granted before it opens (manifest grantAllFiles), so its
     * first page is "Select PICO-8 Raspberry Pi .zip", a button at the top middle (x 50 %, y 25 % on the Odin's 1920x1080).
     * That opens Android's file picker, where the user's own zip is picked from the card. Done = Documents/pico8 made by
     * PICO-8's first start. A wrong tap shows no picker and stops the script (nothing else on that page).
     */
    val PICO8_SETUP = Script("PICO-8 setup", "io.wip.pico8",
        skip = { if (pico8Ready()) "already set up (PICO-8's own files are in Documents/pico8)"
            else needsFile(it, FirmwareFinder.PICO8_ZIP, "your PICO-8 Raspberry Pi zip (pico-8_..._raspi.zip from Lexaloffle)") }) { _ ->
        listOf(
            Step.Pause(7_000), // the engine starting
            Step.Do { val m = MainScreen.size(); MainScreen.input("tap ${m.width / 2} ${m.height * 255 / 1000}"); Thread.sleep(2_500); null },
            Step.PickFile(FirmwareFinder.PICO8_ZIP),
            Step.Do {
                var there = false
                for (i in 0 until 40) { if (pico8Ready()) { there = true; break }; Thread.sleep(1_500) }
                if (there) null else "PICO-8 didn't start after the zip was picked (nothing in Documents/pico8)"
            }
        )
    }

    /**
     * PICO-8 has started at least once: a file in Documents/pico8. The launcher makes the folder empty as soon as it opens
     * (Odin, 1 Dec 22:40: an empty folder made the first try say "already set up"), so the folder alone proves nothing.
     */
    private fun pico8Ready(): Boolean = try {
        ShizukuShell.run("find " + ShizukuShell.q(RomFolders.INTERNAL + "/Documents/pico8") + " -type f 2>/dev/null | head -1").text.isNotBlank()
    } catch (_: Exception) { false }

    /**
     * slot. 3.3.1 (fyi.slot.konkr, RJNY pack v8.1.0, front end; 7 Dec 2026). Its screens are drawn by itself (nothing readable:
     * the crawler saw 0 rows), so keys, as PPSSPP: START opens its menu (LIBRARY first), A opens Library (SLOT. FOLDER first),
     * Down + A = CHOOSE ROM FOLDER, which opens Android's folder picker: the games root (the folder holding gba, snes ...), then
     * Allow. It then scans by itself ("SCANNING CARTRIDGES"). Proven by hand on the Odin 3 Portal (injected keys work there;
     * maps/fyi.slot.konkr/manual-3.3.1-odin3p 01-06): it kept a persisted grant to ROMs/Roms. Proof = that grant (PostChecks).
     */
    val SLOT_SETUP = Script("slot. setup", "fyi.slot.konkr", blind = true,
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        if (roms == null) emptyList() else listOf(
            Step.Pause(5_000), // its shelf draws a moment after the window has focus
            Step.GamepadKey(108), Step.Pause(1_500), // START: menu
            // 23 Dec (OCR, owner): each key's page is read before the next key (maps/fyi.slot.konkr/manual-3.3.1-odin3p 02-03), so
            // a new version with other pages stops cleanly. No Google Play services: the keys alone, as before.
            // Fable 23 Dec (3): a misread of its game font only goes in the log; the proven keys carry on.
            Step.When("its screen can be read", { ScreenText.usable() }, listOf(Step.Try(listOf(Step.SeeText("^LIBRARY$|CART STUDIO", 10_000))))),
            Step.GamepadKey(96), Step.Pause(1_500), // A: LIBRARY
            Step.When("its screen can be read", { ScreenText.usable() }, listOf(Step.Try(listOf(Step.SeeText("CHOOSE ROM FOLDER", 10_000))))),
            Step.GamepadKey(20), Step.Pause(800), // Down: CHOOSE ROM FOLDER
            Step.GamepadKey(96), Step.Pause(2_500), // A: the folder picker
            Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
            // Android's "Allow slot. to access files in Roms?" (seen on the Odin): ALLOW once it has settled, as allowedThen does.
            Step.Do {
                val end = System.currentTimeMillis() + 10_000
                var pressed = false
                while (!pressed && System.currentTimeMillis() < end && !RunControl.stopRequested) {
                    val box = TapHelper.screen().firstOrNull { it.pkg.contains("documentsui") && Regex("(?i)^\\s*allow\\s*$").matches(it.text) }
                    if (box != null) {
                        Thread.sleep(1_200)
                        if (!TapHelper.pressId("android:id/button1", box.pkg)) TapHelper.press("Allow", exact = true, pkg = box.pkg, scroll = false)
                        Log.i(TAG, "slot.: pressed Allow for the games folder"); pressed = true
                    } else Thread.sleep(500)
                }
                if (RunControl.stopRequested) STOPPED else null // no box: some Android versions grant without asking; the check reads the grant
            },
            Step.Pause(3_000) // it starts scanning by itself
        )
    }

    // ---- 76y23: RJNY pack v8.2.0 apps (owner, 11 Dec 2026), each mapped on the AYN Thor ----

    /** Android's "Allow <app> to access files in <folder>?" box after a folder pick: ALLOW once it has settled (as slot.). */
    private fun allowFolderBox(app: String): String? {
        val end = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            val box = TapHelper.screen().firstOrNull { it.pkg.contains("documentsui") && Regex("(?i)^\\s*allow\\s*$").matches(it.text) }
            if (box != null) {
                Thread.sleep(1_200)
                if (!TapHelper.pressId("android:id/button1", box.pkg)) TapHelper.press("Allow", exact = true, pkg = box.pkg, scroll = false)
                Log.i(TAG, "$app: pressed Allow for the folder")
                return null
            } else Thread.sleep(500)
        }
        return if (RunControl.stopRequested) STOPPED else null // no box: some Android versions grant without asking; the check reads the grant
    }

    // ---- 76y58: front ends of the RJNY pack (owner, 17 Dec 2026), walked on the virtual handheld at 1200x720 ----

    const val ZNEKO = "com.zneko.launcher"
    const val WAVE = "com.ruby.wavelauncher"
    const val JARN = "jr.brian.home"

    /** [pages] didn't come: the app closed itself at its first start (Jarngreipr 4.5.1 crashed once, then opened). Opened again, twice at most. */
    private fun openUntil(pkg: String, pages: String): String? {
        for (go in 0..2) {
            val end = System.currentTimeMillis() + (if (go == 0) 25_000 else 20_000)
            while (System.currentTimeMillis() < end) {
                moveToMainScreen(pkg, 0) // Jarngreipr puts its first pages on the second screen
                if (TapHelper.waitFor(pages, 3_000, pkg)) return null
                if (RunControl.stopRequested) return STOPPED
            }
            closeCrashDialogs()
            if (TapHelper.freshen().let { TapHelper.sees(pages, pkg) }) return null
            if (go < 2) {
                note("${Build72cRules.appWord(pkg)}: its first page didn't show, opened again", problem = false)
                val launcher = launcherOf(pkg)
                if (launcher != null) MainScreen.start("-n $launcher") else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
                TapHelper.waitForApp(pkg, 15_000)
            }
        }
        return "its first page didn't open"
    }

    /**
     * ZNeko Launcher 0.7.3 (maps/com.zneko.launcher/fresh-rgdds-shape): one page, "FIRST TIME SETUP, n of 2 ready": Assets path and ROM
     * paths, each through Android's folder picker (the "all files" permission isn't enough for it), then Finish Setup.
     */
    val ZNEKO_SETUP = Script("ZNeko Launcher setup", ZNEKO, cardFolders = listOf("ZNeko"),
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        val first = "^FIRST TIME SETUP$"
        if (roms == null) emptyList() else listOf(
            Step.Do { openUntil(ZNEKO, "$first|^Library$|^Settings$|^All Games$") },
            Step.IfShown(first, listOf(
                Step.Do { pageTap(ZNEKO, "^Assets path", first) },
                Step.PickFolder(AppHome.rel(pad.cardRoot, "ZNeko"), pad.cardRoot),
                Step.Do { allowFolderBox("ZNeko Launcher") },
                Step.Do { openUntil(ZNEKO, "^1 of 2 ready$") },
                Step.Do { pageTap(ZNEKO, "^ROM paths", first) },
                Step.WaitFor("^PARENT FOLDERS$", 8_000),
                Step.Do { znekoRoms(roms) },
                Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
                Step.Do { allowFolderBox("ZNeko Launcher") },
                Step.Do { openUntil(ZNEKO, "^PARENT FOLDERS$|^2 of 2 ready$") },
                Step.IfShown("^PARENT FOLDERS$", listOf(Step.Do { pageTap(ZNEKO, "^Confirm$", "^PARENT FOLDERS$") })),
                Step.WaitFor("^2 of 2 ready$", 10_000, why = "its games folder wasn't accepted"),
                Step.Do { pageTap(ZNEKO, "^Finish Setup$", first) },
                Step.WaitGone(first, 30_000, why = "its Finish Setup didn't finish")
            ))
        )
    }

    /** Pantas asks to send notifications (over its first page) and to record audio (over its home page): neither is needed, so No. */
    private fun pantasNoBox() {
        val box = TapHelper.screen().firstOrNull { it.pkg.contains("permissioncontroller") && Regex("(?i)^\\s*don.t allow\\s*$").matches(it.text) } ?: return
        TapHelper.tapAt(box.bounds.exactCenterX(), box.bounds.exactCenterY())
        Thread.sleep(1_200)
    }

    /** Waits for one of Pantas's [pages], closing its permission boxes on the way. */
    private fun pantasPage(pages: String, timeoutMs: Long): String? {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (RunControl.stopRequested) return STOPPED
            pantasNoBox()
            if (TapHelper.sees(pages, PantasRules.PACKAGE) && TapHelper.screen().none { it.pkg.contains("permissioncontroller") }) return null
            Thread.sleep(700)
        }
        return openUntil(PantasRules.PACKAGE, pages)
    }

    /**
     * Pantas 3.2.9 (maps/com.host4.grymax/fresh-3.2.9-rg47g1 01-15): six pages. Its own folder stays on internal storage (it starts RetroArch
     * with files in internal Pantas/config); its games page suggests an empty internal "roms", so the real games folder is picked. "Create
     * game platform directories" is skipped (a folder for every console). Its button is one label of two lines ("A", "Start Setup").
     */
    val PANTAS_SETUP = Script("Pantas setup", PantasRules.PACKAGE, grantLabel = "Pantas",
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        val p = PantasRules.PACKAGE
        val hello = "^Welcome to Pantas"; val perm = "^Storage Permission"; val data = "^Data Storage Location"
        val games = "^Game Storage Location"; val dirs = "^Create game platform"; val done = "^Setup Complete"; val home = "^Game Library$"
        if (roms == null) emptyList() else listOf(
            Step.Do { pantasPage("$hello|$perm|$data|$games|$dirs|$done|$home", 25_000) },
            Step.IfShown(hello, listOf(Step.Do { pageTap(p, "Start Setup$", hello) }, Step.WaitFor("$perm|$data", 10_000))),
            Step.IfShown(perm, listOf(Step.Do { pageTap(p, "Start Configuration$", perm) }, Step.WaitFor(data, 15_000, why = "it still wants its storage permission"))),
            Step.IfShown(data, listOf(
                Step.Do { pageTap(p, "Choose Folder$", data) },
                Step.PickFolder(listOf("Pantas"), RomFolders.INTERNAL),
                Step.Do { allowFolderBox("Pantas") },
                Step.Do { pantasPage(games, 15_000) }
            )),
            Step.IfShown(games, listOf(
                Step.Do { pageTap(p, "Choose Folder$", games) },
                Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
                Step.Do { allowFolderBox("Pantas") },
                Step.Do { pantasPage("$dirs|$done|$home", 20_000) }
            )),
            Step.IfShown(dirs, listOf(Step.Do { pageTap(p, "Skip$", dirs) }, Step.WaitFor(done, 15_000))),
            Step.IfShown(done, listOf(Step.Do { pageTap(p, "OK$", done) })),
            Step.Do { pantasPage(home, 30_000) }
        )
    }

    /** ZNeko's ROM paths panel: folders it guessed that aren't the games folder are taken off its list; then the button that opens the picker. */
    private fun znekoRoms(roms: java.io.File): String? {
        val give = Regex("^Give permission: (/.+)$")
        for (i in 1..6) {
            TapHelper.freshen()
            val other = TapHelper.screen(ZNEKO).mapNotNull { give.find(it.text.trim())?.groupValues?.get(1) }.firstOrNull { !it.trimEnd('/').equals(roms.path.trimEnd('/'), true) } ?: break
            // A finger tap: its page ignored the screen reader's press (RG DDS, 17 Dec).
            pageTap(ZNEKO, "^Remove: " + Regex.escape(other) + "$", "^PARENT FOLDERS$")?.let { return it }
        }
        return pageTap(ZNEKO, if (TapHelper.sees("^Give permission: /", ZNEKO)) "^Give permission: /" else "^Add parent folder$", "^PARENT FOLDERS$")
    }

    /**
     * Wave Launcher (maps/com.ruby.wavelauncher/walk2): language, permissions (given before), its own data folder (default path; files of an
     * earlier install are kept, never deleted), games folder in its own file browser ("Use <folder>"), Continue. Its "Default Home" is never pressed.
     */
    val WAVE_SETUP = Script("Wave Launcher setup", WAVE,
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        val lang = "^Choose your Language$"; val perm = "^Grant permissions$"; val place = "^Select an installation location$"
        val old = "^Existing Wave Launcher files were found$"; val games = "^Add your ROM / Game Directories$"; val home = "^Game Data Utility$"
        if (roms == null) emptyList() else listOf(
            Step.Do { openUntil(WAVE, "$lang|$perm|$place|$old|$games|$home") },
            Step.IfShown(lang, listOf(Step.Do { pageTap(WAVE, "^Continue$", lang) }, Step.WaitFor(perm, 10_000))),
            Step.IfShown(perm, listOf(Step.Do { pageTap(WAVE, "^Continue$", perm) }, Step.WaitFor(place, 10_000, why = "it still wants its All Files Access"))),
            Step.IfShown(place, listOf(Step.Do { pageTap(WAVE, "^Use Default Path$", place) }, Step.WaitFor("$old|$games", 15_000))),
            Step.IfShown(old, listOf(Step.Do { pageTap(WAVE, "^Continue With Existing Files$", old) }, Step.WaitFor(games, 20_000))),
            Step.IfShown(games, listOf(
                Step.IfShown("^No directories added$", listOf(
                    Step.Do { pageTap(WAVE, "^Add ROM Directory$", games) },
                    Step.WaitFor("^Add Game Directory$", 8_000),
                    Step.Do { pageTap(WAVE, "^OK$", "^Add Game Directory$") },
                    Step.WaitFor("^QUICK ACCESS$", 10_000),
                    Step.Do { waveFolder(roms) },
                    Step.WaitFor("^[0-9]+ Director(y|ies) added$", 15_000, why = "its games folder wasn't added")
                )),
                Step.Do { if (TapHelper.freshen().let { TapHelper.sees("^[1-9][0-9]* Director(y|ies) added$", WAVE) }) { note("Wave Launcher: games folder ${roms.path} added (it says so)", problem = false); proven += WAVE }; null },
                Step.Do { pageTap(WAVE, "^Continue$", games) },
                Step.WaitGone(games, 15_000)
            )),
            Step.WaitFor(home, 45_000, optional = true)
        )
    }

    /** Wave's own file browser: the storage, then each folder by its exact name (its row, not the path along the top), then "Use <folder>". */
    private fun waveFolder(roms: java.io.File): String? {
        fun items() = TapHelper.freshen().let { TapHelper.screen(WAVE) }
        // RG DDS, 17 Dec: the first touch on a row can only highlight it, the next one opens it: touched again while the page stayed.
        fun tap(i: TapHelper.Item) {
            fun page() = items().joinToString { it.text }
            val before = page()
            for (go in 1..3) { TapHelper.tapAt(i.bounds.exactCenterX(), i.bounds.exactCenterY()); Thread.sleep(2_000); if (page() != before) return }
        }
        val inside = RomFolders.isInternal(roms.path)
        val page = items()
        val quick = page.firstOrNull { it.text.trim() == "QUICK ACCESS" }?.bounds?.top ?: return "its storage list didn't open"
        val stores = page.filter { it.bounds.bottom <= quick && it.text.isNotBlank() && !it.text.contains(" free of ") && it.text.trim() != "File Explorer" }
        val row = stores.firstOrNull { it.text.contains("internal", true) == inside } ?: return "its storage list doesn't show " + (if (inside) "internal storage" else "the SD card") + " (" + stores.joinToString { it.text.trim() } + ")"
        tap(row)
        val steps = RomFolders.relPath(roms)
        for (name in steps) {
            val use = "^Use .+"
            if (!TapHelper.waitFor(use, 8_000, WAVE)) return "its folder list didn't open before $name"
            var hit: TapHelper.Item? = null
            for (i in 0..25) {
                if (RunControl.stopRequested) return STOPPED
                val now = items()
                val title = now.firstOrNull { it.text.contains("Folders first") }?.bounds?.bottom ?: 0
                hit = now.filter { it.text.trim() == name && it.bounds.top >= title }.maxByOrNull { it.bounds.top }
                if (hit != null) break
                val before = now.joinToString { it.text }
                TapHelper.swipeUp(WAVE); Thread.sleep(900)
                if (items().joinToString { it.text } == before) break
            }
            tap(hit ?: return "couldn't find the folder $name in its list")
        }
        val last = steps.lastOrNull() ?: return "the games are at the top of the card, which it can't use"
        val ok = "^Use " + Regex.escape(last) + "$"
        if (!TapHelper.waitFor(ok, 8_000, WAVE)) return "it didn't open $last"
        return pageTap(WAVE, ok, ok)
    }

    /**
     * Jarngreipr 4.5.1 (maps/jr.brian.home/walk3): "Meet Jarn" is offered once; Try Jarn, Add game folder (Android's picker), then Next, Next,
     * Start playing. "Make Jarn your Home" and its notification access are never pressed. Its page counts the games it found.
     */
    val JARN_SETUP = Script("Jarngreipr setup", JARN,
        skip = { if (RomFolders.frontEndRoot(it.cardRoot) == null) NO_ROMS else null }) { pad ->
        val roms = RomFolders.frontEndRoot(pad.cardRoot)
        val meet = "^Meet Jarn$"; val one = "^Step 1 of 3$|^1 of 3$"; val two = "^Pick a look$"; val end = "^You.re all set$"
        if (roms == null) emptyList() else listOf(
            Step.Do { openUntil(JARN, "$meet|$one|$two|$end|^Enable Notification Badges$|^Skip$|^Settings$") },
            Step.IfShown(meet, listOf(Step.Do { pageTap(JARN, "^Try Jarn$", meet) }, Step.WaitFor(one, 20_000))),
            Step.WaitFor("$one|$two|$end", 5_000, why = "it only offers its games folder page at its first start; in the app: Settings, System, Jarn"),
            Step.IfShown(one, listOf(
                Step.IfShown("^No games yet$", listOf(
                    // With ES-DE installed it offers "Use your ES-DE ROMs folder" instead: the same picker, after one question.
                    Step.Do { pageTap(JARN, "^Add game folder$|^Use your ES-DE ROMs folder$", one) },
                    Step.IfShown("^Find your ROMs folder$", listOf(Step.Do { pageTap(JARN, "^Continue$", "^Find your ROMs folder$") }, Step.Pause(1_500))),
                    Step.PickFolder(RomFolders.relPath(roms), RomFolders.rootOf(roms)),
                    Step.Do { allowFolderBox("Jarngreipr") ?: run { moveToMainScreen(JARN, 8_000); null } },
                    Step.WaitFor("^[0-9,.]+ systems?, [0-9,.]+ games?$", 120_000, why = "it didn't say how many games it found")
                )),
                Step.Do {
                    // It counts while it reads (RG DDS: "2 systems" at first, 20 times more later): the number is read once it stands still for 6 s.
                    fun count(): String? { TapHelper.freshen(); return TapHelper.screen(JARN).firstOrNull { Regex("^[0-9,.]+ systems?, [0-9,.]+ games?$").matches(it.text.trim()) }?.text?.trim() }
                    var last = count(); var still = 0
                    val stop = System.currentTimeMillis() + 90_000
                    while (still < 2 && System.currentTimeMillis() < stop && !RunControl.stopRequested) { Thread.sleep(3_000); val now = count(); if (now == last) still++ else { still = 0; last = now } }
                    last?.let { note("Jarngreipr: it found " + it + (if (still < 2) " so far" else ""), problem = false); proven += JARN }; null
                },
                Step.Do { pageTap(JARN, "^Next$", one) }, Step.WaitFor(two, 10_000)
            )),
            Step.IfShown(two, listOf(Step.Do { pageTap(JARN, "^Next$", two) }, Step.WaitFor(end, 10_000))),
            Step.IfShown(end, listOf(Step.Do { pageTap(JARN, "^Start playing$", end) }, Step.WaitGone(end, 15_000)))
        )
    }

    const val JOEY64 = "com.joeysretro.joey64"
    const val POKEDAISY = "com.pokedaisy.app"
    const val PEANUTS = "dev.nxnative.android.peanuts"

    /**
     * Joey64 0.2.15 (N64, RJNY pack v8.2.0; maps/com.joeysretro.joey64/crawl-0.2.15-thor 01-05). Drawn by itself, so keys, as
     * slot.: its only first-run page "Choose your ROMs folder" has its button focused; A opens Android's folder picker, then the
     * n64 games folder and Allow. It needs nothing else (it picks its own renderer and driver). Proof = the n64 grant (PostChecks).
     */
    val JOEY64_SETUP = Script("Joey64 setup", JOEY64,
        skip = { if (RomFolders.find(it.cardRoot, "n64") == null) "the card has no n64 games folder" else null }) { pad ->
        val n64 = RomFolders.find(pad.cardRoot, "n64")
        if (n64 == null) emptyList() else listOf(
            // 76y23 run 1 (Thor): the A key never reached it; its text is readable, so its button is tapped by name.
            // 76y29 run 7: already set up (its library shows) = nothing to do; the first-run pages only show on a fresh install.
            Step.WaitFor("^Choose ROMs folder$|^Library$", 20_000),
            // Its "Can't reach your ROMs folder" page (0.3.1) is dealt with by [folderPage], like any app's.
            Step.IfShown("^Choose ROMs folder$", listOf(
            Step.Do { pageTap(JOEY64, "^Choose ROMs folder$", "^Choose your ROMs folder$") },
            Step.Pause(2_500),
            // 76y42 (Odin 3 Portal, Android 15, 2 of 2 runs): the tap didn't open the picker (a tap from the PC did). Its button has
            // the focus ring, so OK, then A, press it the way a controller does; each only while its page is still up.
            Step.IfShown("^Choose your ROMs folder$", listOf(Step.Do { pageTap(JOEY64, "^Choose ROMs folder$", "^Choose your ROMs folder$") }, Step.Pause(2_500))),
            Step.IfShown("^Choose your ROMs folder$", listOf(Step.Do { MainScreen.input("keyevent KEYCODE_DPAD_CENTER"); null }, Step.Pause(2_500))),
            Step.IfShown("^Choose your ROMs folder$", listOf(Step.Do { MainScreen.input("keyevent KEYCODE_BUTTON_A"); null }, Step.Pause(2_500))),
            pickIn(n64),
            Step.Do { allowFolderBox("Joey64") },
            // 76y71 (virtual handheld, 0.2.17, 19 Dec): one game reads "Found 1 N64 game", so the s is optional.
            // 76y25 (Thor, its own log "239 of 239 files are N64 games"): after the pick it shows "Found 239 N64 games" with the folder,
            // "Add another folder" and its own "Use this folder" button; it keeps the folder only once that is pressed.
            Step.WaitFor("^Found \\d+ N64 games?$|^No N64 games found$", 120_000, why = "it didn't finish looking at the folder in 2 minutes"),
            Step.IfShown("^No N64 games found$", listOf(Step.WaitFor("^__never__$", 1_000, why = "it found no N64 games in that folder"))),
            Step.Do { pageTap(JOEY64, "^Use this folder$", "^Found \\d+ N64 games?$") },
            Step.WaitGone("^Use this folder$", 30_000, why = "it stayed on its Found games page"),
            // Its next first-run pages (maps/com.joeysretro.joey64/crawl-0.2.15-thor 20-23), each by its title:
            // "Where should Joey64 keep your data?" -> Choose folder -> a Joey64 folder at the top of the games card (its own advice:
            // saves, states, BIOS and box art then outlive a reinstall); "Copy your saves from another emulator?" -> Skip (saves are
            // never touched); "Sign in to RetroAchievements" -> Skip (RGF signs in later, JOEY64_RA); "Help make Joey64 better?" -> No thanks.
            Step.WaitFor("^Where should Joey64 keep your data\\?$|^Copy your saves|^Sign in to RetroAchievements$|^Help make Joey64 better\\?$|^Library$", 20_000),
            Step.IfShown("^Where should Joey64 keep your data\\?$", listOf(
                Step.Do { try { AppHome.dir(RomFolders.rootOf(n64), "Joey64").mkdirs() } catch (_: Exception) {}; null },
                Step.Do { pageTap(JOEY64, "^Choose folder$", "^Where should Joey64 keep your data\\?$") }, Step.Pause(2_500),
                Step.PickFolder(AppHome.rel(RomFolders.rootOf(n64), "Joey64"), RomFolders.rootOf(n64)),
                Step.Do { allowFolderBox("Joey64") },
                Step.WaitGone("^Where should Joey64 keep your data\\?$", 20_000, why = "it stayed on its data folder page"),
                // 76y27 run 5 (Thor): then "Your data goes here | Samsung SD card › Joey64 | ... | Continue | Choose another folder".
                Step.WaitFor("^Your data goes here$", 15_000),
                Step.Do { pageTap(JOEY64, "^Continue$", "^Your data goes here$") },
                Step.WaitGone("^Your data goes here$", 15_000, why = "it stayed on its data folder page")
            )),
            Step.WaitFor("^Copy your saves|^Sign in to RetroAchievements$|^Help make Joey64 better\\?$|^Library$", 15_000),
            Step.IfShown("^Copy your saves", listOf(Step.Do { pageTap(JOEY64, "^Skip$", "^Copy your saves") }, Step.Pause(2_000))),
            Step.WaitFor("^Sign in to RetroAchievements$|^Help make Joey64 better\\?$|^Library$", 15_000),
            Step.IfShown("^Sign in to RetroAchievements$", listOf(Step.Do { pageTap(JOEY64, "^Skip$", "^Sign in to RetroAchievements$") }, Step.Pause(2_500))),
            Step.WaitFor("^Help make Joey64 better\\?$|^Library$", 15_000),
            Step.IfShown("^Help make Joey64 better\\?$", listOf(Step.Do { pageTap(JOEY64, "^No thanks$", "^Help make Joey64 better\\?$") }, Step.Pause(1_500))),
            Step.WaitGone("^Help make Joey64 better\\?$", 10_000, why = "its reports box stayed open"),
            Step.Pause(2_000)
            ))
        )
    }


    /**
     * PokeDaisy 1.7.0 (Game Boy Pokémon with a companion, RJNY pack v8.2.0; maps/com.pokedaisy.app/crawl-1.7.0-thor 01-10). Its
     * 7 welcome pages, each by its title: Settings file -> Skip; Your ROMs folders -> Choose folder (all-files access is granted
     * before) -> the games root (it adds every game it supports from there) -> Allow -> Next; Game saves (kept in PokeDaisy) ->
     * Next; Game buttons -> Next; Game media (ScreenScraper sign-in, never typed) -> Skip; Cover art (keys) -> Skip; Make it yours
     * -> Done; then its seasonal theme box -> No thanks. Proof = the games-root grant (PostChecks).
     */
    val POKEDAISY_SETUP = Script("PokeDaisy setup", POKEDAISY) { pad ->
        // 76y23 run 1 (Thor): the whole games root (10,757 files) was still being scanned ("Looking for games…") and Next did
        // nothing; its own page advises the system folders, so gb, gbc and gba are added one by one (Choose folder, then Add folder).
        val dirs = listOf("gb", "gbc", "gba").mapNotNull { RomFolders.find(pad.cardRoot, it) }
        val next = "^(Next|Skip)$"
        listOf(
            // 29 Dec (Thor, Duo, Odin 3 Portal: 1.7.0/1.7.1 updated to 1.7.2): its next start asks "Crash reports?" over the library: No thanks.
            Step.WaitFor("^Settings file|^Get started$|^Your ROMs folders$|^GAMES$|^No thanks$|^Not now$", 20_000),
            // 1.7.2 (Flip 2, 28 Dec): a first page with Get started / Import settings file came in place of its Settings file page; the other 6 are the same.
            Step.IfShown("^Get started$", listOf(
                Step.Do { pageTap(POKEDAISY, "^Get started$", "^Get started$") }, Step.WaitFor("^Your ROMs folders$", 8_000)
            )),
            Step.IfShown("^Settings file", listOf(
                Step.Do { pageTap(POKEDAISY, "^Skip$", "^Settings file") }, Step.WaitFor("^Your ROMs folders$", 8_000)
            )),
            Step.IfShown("^Your ROMs folders$", dirs.flatMapIndexed { i, d -> listOf(
                Step.Do { pageTap(POKEDAISY, if (i == 0) "^Choose folder$" else "^Add folder$", "^Your ROMs folders$") }, Step.Pause(2_500),
                pickIn(d),
                Step.Do { allowFolderBox("PokeDaisy") },
                Step.WaitFor("^Your ROMs folders$", 15_000), Step.Pause(1_500),
                Step.WaitGone("^Looking for games", 600_000, why = "it was still looking for games after 10 minutes"), // 76y78: it opens every zip; 1,077 GBA files took over 3 minutes (Odin 3 Portal, 21 Dec)
            ) } + listOf(
                Step.Do { pageTap(POKEDAISY, next, "^Your ROMs folders$") }, Step.WaitFor("^Game saves$", 8_000),
                Step.Do { pageTap(POKEDAISY, next, "^Game saves$") }, Step.WaitFor("^Game buttons$", 8_000),
                Step.Do { pageTap(POKEDAISY, next, "^Game buttons$") }, Step.WaitFor("^Game media", 8_000),
                Step.Do { pageTap(POKEDAISY, "^Skip$", "^Game media") }, Step.WaitFor("^Cover art", 8_000),
                Step.Do { pageTap(POKEDAISY, "^Skip$", "^Cover art") }, Step.WaitFor("^Make it yours", 8_000),
                Step.Do { pageTap(POKEDAISY, "^Done$", "^Make it yours") }
            )),
            // Its "what's new" boxes after the pages (Thor, 11 Dec): A LIMITED TIME THEME -> No thanks; NEW: EXPAND -> Not now.
            Step.WaitFor("^No thanks$|^Not now$|^GAMES$", 10_000, optional = true),
            Step.IfShown("^No thanks$", listOf(Step.Do { pageTap(POKEDAISY, "^No thanks$", "^No thanks$") }, Step.Pause(1_500))),
            Step.IfShown("^No thanks$", listOf(Step.Do { pageTap(POKEDAISY, "^No thanks$", "^No thanks$") }, Step.Pause(1_500))), // the crash reports box and the theme box can both come
            Step.WaitFor("^Not now$", 4_000, optional = true),
            Step.IfShown("^Not now$", listOf(Step.Do { pageTap(POKEDAISY, "^Not now$", "^Not now$") }, Step.Pause(1_500))),
            Step.WaitFor("^GAMES$", 10_000, why = "it didn't reach its library"),
            Step.Do { note("PokeDaisy: welcome pages done (library reached)", problem = false); null }
        )
    }

    /**
     * Peanuts Native 0.2.0 (Switch games built natively, RJNY pack v8.2.0; maps/dev.nxnative.android.peanuts/crawl-0.2.0-thor
     * 01-09). Set up -> step 1 file access (all-files access is granted before, so it reads "File access allowed") -> Continue ->
     * step 2 Choose prod.keys -> the user's own keys file -> step 3 the firmware (A folder / A .zip file) -> step 4 Add a folder ->
     * the switch games folder -> Allow -> Continue. A missing key or firmware is "Later" (To do asks for them). Games are built in
     * the app by the user (5-40 minutes each), never by Set Up.
     */
    val PEANUTS_SETUP = Script("Peanuts Native setup", PEANUTS) { pad ->
        val keys = pad.files["prod.keys"]
        val fw = pad.files["switch_firmware"]
        val sw = RomFolders.find(pad.cardRoot, "switch")
        val menus = "^How should the in-game menus look\\?$"
        val kits = "^Keep your games up to date\\?$" // 0.2.3 (Flip 2, 28 Dec): a 5th step, after the games folder
        listOf(
            // 76y35 (Thor 76y34): once set up, its next start asks how the in-game menus look instead. That means done:
            // "Later" leaves the choice to the owner.
            // 76y52 (RG DDS, 17 Dec): a wizard left half-way opens again on that step, so any of its pages may be the first one.
            Step.WaitFor("^Set up$|^Allow file access$|^Add your keys$|^Add your firmware$|^Where are your games\\?$|$kits|$menus", 20_000),
            Step.IfShown(menus, listOf(Step.Do { pageTap(PEANUTS, "^Later$", menus) }, Step.WaitGone(menus, 8_000),
                Step.Do { note("Peanuts Native: already set up", problem = false); null })),
            // 29 Dec (Thor, 0.2.0 updated to 0.2.3): the same question as a box over its library, with Not now / Look for new kits: left to the owner.
            Step.IfShown("^Look for new kits$", listOf(Step.Do { pageTap(PEANUTS, "^Not now$", kits) }, Step.WaitGone(kits, 8_000, why = "its update question stayed open"),
                Step.Do { note("Peanuts Native: already set up", problem = false); null })),
            Step.IfShown(kits, listOf(Step.Do { pageTap(PEANUTS, "^Continue$", kits) }, Step.WaitGone(kits, 8_000, why = "it stayed on its last page"),
                Step.Do { note("Peanuts Native: first-run steps done", problem = false); null })),
            Step.IfShown("^Set up$|^Allow file access$|^Add your keys$|^Add your firmware$|^Where are your games\\?$", listOf(
            Step.IfShown("^Set up$", listOf(Step.Do { pageTap(PEANUTS, "^Set up$", "^Peanuts Native$") }, Step.WaitFor("^Allow file access$", 8_000))),
            Step.IfShown("^Allow file access$", listOf(
                Step.WaitFor("File access allowed", 5_000, why = "its all-files access wasn't on"),
                Step.Do { pageTap(PEANUTS, "^Continue$", "^Allow file access$") }, Step.WaitFor("^Add your keys$", 8_000)
            )),
            Step.IfShown("^Add your keys$", if (keys == null) listOf(Step.Do { pageTap(PEANUTS, "^Later$", "^Add your keys$") })
                else listOf(Step.Do { pageTap(PEANUTS, "^Choose prod.keys$", "^Add your keys$") }, Step.Pause(2_500), Step.PickFile("prod.keys"),
                    // 76y23 run 1 (Thor): the page then reads "prod.keys added | Choose another | Continue".
                    Step.WaitFor("prod.keys added", 15_000), Step.Do { pageTap(PEANUTS, "^Continue$", "^Add your keys$") })),
            Step.WaitFor("^Add your firmware$|^Where are your games\\?$", 15_000),
            Step.IfShown("^Add your firmware$", when {
                // 29 Dec (RP Duo, no prod.keys on the card): "Add your keys first: the firmware is read with them", with only Later / Go to keys.
                fw == null || keys == null -> listOf(Step.Do { pageTap(PEANUTS, "^Later$", "^Add your firmware$") })
                fw.last().endsWith(".zip", true) -> listOf(Step.Do { pageTap(PEANUTS, "^A .zip file$", "^Add your firmware$") }, Step.Pause(2_500), Step.PickFile("switch_firmware"))
                else -> listOf(Step.Do { pageTap(PEANUTS, "^A folder$", "^Add your firmware$") }, Step.Pause(2_500),
                    Step.PickFolder(fw, null), Step.Do { allowFolderBox("Peanuts Native") })
            }),
            // As the keys page: a Continue once the firmware is read (a zip takes a while). "Later" goes straight on.
            Step.WaitFor("^Continue$|^Where are your games\\?$|^Not read", 120_000),
            // 76y53 (RG DDS, 17 Dec): "Not read. Pick your own console's firmware, the same version as your keys": go on without it and say why.
            Step.IfShown("^Not read", listOf(
                Step.Do { note("Peanuts Native: the firmware on the card isn't the same version as your keys, so it was left for later. Put matching ones on the card, then add the firmware in the app", problem = true); null },
                Step.Do { pageTap(PEANUTS, "^Later$", "^Add your firmware$") },
                Step.WaitFor("^Where are your games\\?$", 15_000)
            )),
            Step.IfShown("^Add your firmware$", listOf(Step.Do { pageTap(PEANUTS, "^Continue$", "^Add your firmware$") })),
            Step.WaitFor("^Where are your games\\?$", 15_000),
            Step.IfShown("^Where are your games\\?$", (if (sw == null) emptyList() else listOf(
                Step.Do { pageTap(PEANUTS, "^Add a folder$", "^Where are your games\\?$") }, Step.Pause(2_500),
                pickIn(sw),
                Step.Do { allowFolderBox("Peanuts Native") },
                Step.WaitFor("^Where are your games\\?$", 15_000), Step.Pause(1_500)
            )) + listOf(Step.Do { pageTap(PEANUTS, "^Continue$", "^Where are your games\\?$") })),
            Step.WaitGone("^Where are your games\\?$", 15_000, why = "it stayed on its games page"),
            // Its switch (look for new build kits once a day) is left as the app has it.
            Step.WaitFor(kits, 6_000, optional = true),
            Step.IfShown(kits, listOf(Step.Do { pageTap(PEANUTS, "^Continue$", kits) }, Step.WaitGone(kits, 8_000, why = "it stayed on its last page"))),
            Step.Do { note("Peanuts Native: first-run steps done" + (if (keys == null || fw == null) " (keys or firmware left for later)" else ""), problem = false); null }
            ))
        )
    }

    val SETUP = listOf(CANNOLI_SETUP, SLOT_SETUP, PANTAS_SETUP, ZNEKO_SETUP, WAVE_SETUP, JARN_SETUP, JOEY64_SETUP, POKEDAISY_SETUP, PEANUTS_SETUP) + YABA_SETUP + listOf(PICO8_SETUP, VITA3K_FIRMWARE, APS3E_FIRMWARE, ARMSX3_SETUP, ARMSX2_SETUP, ARMSX2_NIGHTLY_SETUP, ARMSX1_SETUP, ES_DE_SETUP, PPSSPP_SETUP, DOLPHIN_SETUP, DOLPHIN_CS_SETUP, EDEN_SETUP, EDEN_NIGHTLY_SETUP, EDEN_DUO_SETUP, LEMON_SETUP, FLYCAST_SETUP, MELONDS_SETUP, WATERMELONDS_SETUP, SEEDLESS_SETUP, XENDROID_SETUP, BONES_SETUP, HAKUX_SETUP, X1BOX_SETUP, NEOSTATION_SETUP, RETROHRAI_SETUP, CITRA_MMJ_SETUP, CEMU_SETUP, WATERMELONU_SETUP, CEMU_PLUS_SETUP, GBA_DUO_SETUP, OBTAINIUM_SETUP, RAOFFLINEPROXY_SETUP, SPEAKER_EQ_SETUP, DAIJISHO_SETUP, BEACON_SETUP, COCOON_SETUP, IISU_SETUP, PLAY_SETUP, CONSOLE_LAUNCHER_SETUP, SWIFF_SETUP, RPCSX_FIRMWARE) + listOf(DIGIBIT_SETUP, RETROID_LAUNCHER_SETUP, RG_HOME_SETUP) + EX_SETUP

    /** After an app's own setup, with its own once-per-install record. */
    // 76y95 (owner, 22 Dec: "Leave it by hand"): Vita3K's Show On-Screen Controls stays a by-hand line. Tried 76y91-94 on the
    // RG DDS: it ignores the tap helper's clicks and the helper couldn't read its D-pad focus (A on the focused row works by hand).
    val EXTRAS = emptyList<Script>() // build 72: AZAHAR_OVERLAY left the run (by-hand line)

    /**
     * Game covers (owner, 24 Nov): the emulator's own "Download Covers" with the xlenore address. Its Download
     * button only wakes up when the text changes, so the box is always filled. Mapped on the Retroid Pocket Duo.
     * ARMSX1 and ARMSX2 fetch covers by themselves.
     */
    private fun covers(name: String, pkg: String, system: String, repo: String, first: List<Step> = emptyList()) = Script("$name covers", pkg, ownInstallOnly = true,
        skip = { pad -> if (RomFolders.find(pad.cardRoot, system)?.let { hasGame(it) } != true) "no $system game on the card" else null }) { _ ->
        // 76y99e (RG DDS full runs 21 + 22 Dec, 2 of 2): DuckStation's download froze on one game, and its RetroAchievements
        // login straight after never answered either; DuckStation on its own, freshly started, did both (21 Dec). GUESS: its
        // downloads get stuck inside the app. So a frozen download is cancelled, the app restarted, and Download Covers run once
        // more (it fetches the rest); if it freezes again the app is closed, so the next step starts it fresh.
        var froze = false
        val fetch = listOf(
            Step.WaitFor("Navigate up", 20_000),
            Step.Pause(2_500), // the games list is read first
            Step.Press("Navigate up"),
            Step.WaitFor("Start BIOS|Start File|Controller Settings"),
            Step.Press("Download Covers"),
            Step.WaitFor("specify the URLs", 10_000),
            Step.SetText(":id/url_list", "https://raw.githubusercontent.com/xlenore/$repo/main/covers/default/\${serial}.jpg"),
            Step.Pause(1_000),
            // Small screens (Konkr): the keyboard or the edge hides the Download button.
            Step.Do { TapHelper.closeKeyboard(); null },
            Step.PressIdAnywhere(":id/download"),
            Step.Pause(3_000))
        first + fetch + listOf( // 72k: DuckStation opens on its setup wizard after a pm clear (in [first])
            Step.Do { // 76y75: a frozen download is cancelled after 3 minutes without progress
                val r = coversWait(name, pkg)
                if (r != null && r.startsWith(COVERS_FROZE)) { froze = true; freshStart(pkg); null } else r },
            Step.When("its download froze: once more after a fresh start", { froze }, fetch + listOf(
                Step.Do { coversWait(name, pkg)?.also { ShizukuShell.run("am force-stop $pkg") } })),
            Step.Pause(1_500)
        )
    }

    private const val COVERS_FROZE = "its download stopped moving"

    /** Closes [pkg] and opens it again from its launcher (its game list). */
    private fun freshStart(pkg: String) {
        ShizukuShell.run("am force-stop $pkg"); Thread.sleep(1_500)
        launcherOf(pkg)?.let { MainScreen.start("-n $it") } ?: ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        Thread.sleep(3_000)
    }
    val COVERS = listOf(
        covers("DuckStation", "com.github.stenzek.duckstation", "psx", "psx-covers", DUCK_FIRST_RUN),
        covers("NetherSX2", "xyz.aethersx2.android", "ps2", "ps2-covers"),
        covers("NetherSX2-Turnip Classic 3668", "xyz.aethersx2.cturnip", "ps2", "ps2-covers"),
        covers("NetherSX2-Turnip 4248", "xyz.aethersx2.tturnip", "ps2", "ps2-covers")
    )

    /**
     * Android's folder picker (documentsui): open the roots menu, choose the SD card (by its label),
     * open each folder in [path], press "Use this folder". The "Allow … to access files" dialog that
     * follows is pressed by the helper for the app named in [TapHelper.allowFolderGrantFor].
     */
    /**
     * The system picker's side menu (Show roots, open): presses the root directly below "Downloads" (internal storage, owner
     * 27 Nov) and returns its name, or null. Read fresh, up to 3 looks; the menu is opened again if it shut.
     */
    internal fun entryBelowDownloads(refuse: String? = null): String? {
        for (look in 1..3) {
            if (look > 1) Thread.sleep(700)
            TapHelper.freshen()
            var items = TapHelper.screen(PICKER).map { box(it) }
            // Review finding 10: only the side menu's own rows count; with the menu shut, open it ("Show roots") and read again.
            if (!PickRules.rootsShown(items)) {
                TapHelper.press("Show roots", pkg = PICKER, scroll = false); Thread.sleep(900); TapHelper.freshen(); items = TapHelper.screen(PICKER).map { box(it) }
            }
            val below = PickRules.belowDownloads(items, refuse) ?: continue
            val name = below.text.trim()
            if (!TapHelper.tapAt((below.left + below.right) / 2f, (below.top + below.bottom) / 2f)) continue
            // The path bar must then start at that root (no breadcrumb shown: older pickers, taken as it is).
            Thread.sleep(1_200); TapHelper.freshen()
            val crumb = PickRules.firstCrumb(TapHelper.screen(PICKER).map { box(it) })
            if (crumb == null || crumb.equals(name, true)) return name
            Log.i(TAG, "picker: pressed \"$name\" below Downloads but the path bar starts at \"$crumb\"")
        }
        return null
    }

    private fun box(it: TapHelper.Item) = PickRules.Box(it.text, it.viewId, it.bounds.left, it.bounds.top, it.bounds.right, it.bounds.bottom, it.clickable)

    /**
     * 76a (RG 55G1, ARMSX3 1.7.6, Android 14: the ROMs picker sat on "Roms" for 9 minutes with no log line): a folder picker step that has not
     * finished in 3 minutes logs an ERROR with what is on screen, once, instead of sitting silently. The step itself carries on.
     */
    private fun pickFolder(path: List<String>, file: String? = null, root: String? = null): String? {
        val what = (if (file != null) "$file in " else "") + path.joinToString("/")
        val started = System.currentTimeMillis()
        val guard = Thread {
            try {
                Thread.sleep(Build75xRules.PICKER_STALL_MS)
                val texts = try { TapHelper.freshen(); TapHelper.screen(PICKER).map { it.text } } catch (_: Exception) { emptyList() }
                onNote?.invoke(Build75xRules.stallLine(what, System.currentTimeMillis() - started, texts), false) // 30 Dec: only a red line if the app's next try fails too
                // 30 Dec: it no longer waits for ever: this try ends, and Set Up opens the app again (RecoveryRules).
                Thread.sleep(maxOf(1_000L, RecoveryRules.PICKER_GIVE_UP_MS - (System.currentTimeMillis() - started)))
                RunControl.skipScript = true
            } catch (_: InterruptedException) { }
        }.apply { isDaemon = true; start() }
        try { return pickFolderWalk(path, file, root) } finally { guard.interrupt() }
    }

    private fun pickFolderWalk(path: List<String>, file: String? = null, root: String? = null): String? {
        fileWalk = file != null
        wakeScreen()
        // A folder picker has "Use this folder"; a file picker (choosing [file]) has the roots menu.
        // Test 75e (RP3+, RP3PLUS_PICKER_FIX.md fix 1): a folder picker that reopens in the app's last folder can show NO "Use this
        // folder" bar until something is navigated. Its menu button up for 2.5 s without the bar = it is open: walk on, and never
        // take it as "already in the folder" (the bar only comes back once the walk moves).
        var barless = false
        if (file == null) {
            val start = System.currentTimeMillis(); var up = false
            while (System.currentTimeMillis() - start < 10_000) {
                TapHelper.freshen()
                if (TapHelper.sees("Use this folder", PICKER)) { up = true; break }
                if (System.currentTimeMillis() - start > 2_500 && TapHelper.sees("Show roots", PICKER)) { up = true; barless = true; break }
                Thread.sleep(300)
            }
            if (!up) return NO_PICKER
            if (barless) onNote?.invoke("  picker: it opened without its Use this folder bar (in its last folder); walked from the top", false)
        } else if (!TapHelper.waitFor("Show roots", 10_000, PICKER)) return NO_PICKER
        Thread.sleep(800)
        val inside = root != null && RomFolders.isInternal(root)
        // A "card" that is internal storage (RG557 without an SD card) goes by the device's name in the side menu ("RG557").
        val cardInside = RomFolders.isInternal(lastPad?.cardRoot.orEmpty())
        // Build 72c P3 (RP6: the picker calls the SD CARD "disk", internal = "Retroid Pocket 6"): with a real card in, a name equal
        // to the card's own label never stands for internal storage (Build72cRules.internalRootNames).
        // 72v (REVIEW_FABLE_29NOV_FLIP2 Fix A; Flip 2: games internal, BIOS on the card): the names come from the TARGET's storage.
        val wantInternal = Build72cRules.pickerWantsInternal(root, lastPad?.cardRoot.orEmpty()) // inside || (root == null && cardInside)
        rootNames = Build72cRules.pickerRootNames(root, lastPad?.cardRoot.orEmpty(), internalLabels, INTERNAL_NAMES, cardLabel, removableLabels, volumeLabels)
        if (rootNames.all { it.isBlank() }) return "the SD card's name is unknown"
        val place = if (inside) "internal storage" else "the SD card"
        pickPlace = place
        // Build 72 (BUILD72_SPEC 5.1): read where it opened before anything is searched (Recent, Downloads, a folder, a root).
        TapHelper.freshen()
        val opened = PickerRead.place(TapHelper.screen(PICKER).map { box(it) })
        Log.i(TAG, "picker opened on: $opened (" + crumbs().joinToString(" > ") { it.text } + ")")
        // Often it reopens beside the folder wanted (Roms/psx, then Roms/ps2): one step up instead of from the top.
        val began = System.currentTimeMillis()
        pickerReached = true
        // 72r (RP6-72q 1: PPSSPP's picker opened at "disk > PSP", its last place, and PSP was looked for inside PSP): already in
        // the wanted folder on the wanted storage = taken as it is. An empty path bar is read again (fresh, list at its top) first.
        var at = crumbs()
        if (at.isEmpty() && file == null) {
            Thread.sleep(1_500); TapHelper.freshen(); at = crumbs()
            if (at.isEmpty()) { TapHelper.scrollAllToStart(PICKER, 30); Thread.sleep(400); TapHelper.freshen(); at = crumbs() }
        }
        val already = !barless && file == null && Build72cRules.alreadyIn(at.map { it.text }, path) && isRoot(at[0].text)
        if (already) onNote?.invoke("  picker: it opened in " + at.joinToString(" > ") { it.text.trim() } + " already", false)
        val hopped = !already && hopTo(path)
        var upAt = System.currentTimeMillis()
        if (!already && !(hopped && openFolders(path.drop(1)) == null)) {
            // The picker reopens where it was last used. If that is on the storage wanted, its path bar starts with
            // that storage's name: press it to go to the top. Otherwise open the side menu and choose it.
            val top = TapHelper.screen(PICKER).firstOrNull { it.viewId.endsWith("breadcrumb_text") && isRoot(it.text) }
            val before = listed()
            if (top != null && crumbs().size > 1) {
                upTo(top, before, 1)
            } else if (top == null) {
                if (!TapHelper.press("Show roots", pkg = PICKER)) return "couldn't open the picker's menu"
                Thread.sleep(800)
                // The side menu slides in: looked at again for up to ~6 s, each look a fresh read (RG557, Android 14, test 57:
                // "RG557" is its label there, yet one look right after opening found none of the names).
                var name: String? = null
                for (look in 1..8) {
                    if (look > 1) { Thread.sleep(700); TapHelper.freshen() }
                    name = rootNames.filter { it.isNotBlank() }.firstOrNull { pressStorage(it) }
                    if (name != null) break
                    // 23 Dec (owner, Odin 3 Portal): the card, whatever its name, is the drawer row with an eject button.
                    if (!wantInternal) {
                        TapHelper.freshen()
                        PickerRead.ejectRow(TapHelper.screen(PICKER).map { box(it) })?.let { row ->
                            if (TapHelper.tapAt((row.left + row.right) / 2f, (row.top + row.bottom) / 2f)) {
                                name = row.text.trim(); rootNames = rootNames + row.text.trim()
                                onNote?.invoke("  picker: the card is \"" + row.text.trim() + "\" in its menu (the row with an eject button)", false)
                            }
                        }
                        if (name != null) break
                    }
                    // 23 Dec (owner, Odin 3 Portal screenshot): on a short landscape screen the menu's storage rows (internal
                    // storage, the card) are below Downloads, off the bottom. The menu is scrolled down, then looked at again.
                    if (look == 3 || look == 5 || look == 7) {
                        TapHelper.freshen()
                        val rows = PickerRead.drawerRows(TapHelper.screen(PICKER).map { box(it) })
                        if (rows.size >= 2) {
                            val x = (rows.first().left + rows.first().right) / 2
                            val yFrom = rows.last().bottom - 10
                            val yTo = rows.first().top + 10
                            MainScreen.input("swipe $x $yFrom $x $yTo 600")
                            onNote?.invoke("  picker: its menu scrolled down to show its storage rows", false)
                            Thread.sleep(800)
                        }
                    }
                    // Its menu shut (a tap that missed): open it again.
                    // 23 Dec (RG DDS, aPS3e file picker in Downloads): "Downloads" is also the page title, so it never counted as the
                    // menu being open; only the menu's own rows (Recent, Images, …) do now, and it is tried again at look 4 and 6.
                    // 23 Dec (RG DDS 76y99u: the press on its menu button did nothing, twice): from look 2 a finger tap on the button.
                    // 30 Dec (Retroid Pocket Flip, aPS3e: the picker opened on its "Recent" page, whose own title "Recent" counted as the menu
                    // being open, so it was never opened again): only the menu's own heading or its Downloads row counts.
                    if ((look == 2 || look == 4 || look == 6) && !PickRules.rootsShown(TapHelper.screen(PICKER).map { box(it) })) {
                        if (look == 4) TapHelper.press("Show roots", pkg = PICKER) else tapLabel("^Show roots$", PICKER)
                    }
                }
                // Internal storage wanted and this handheld has no card (Retroid Pocket Classic, test 59: none of its names matched):
                // the menu's only storage row is the one with "… GB free" under its name; that name is used.
                // Run 69 (fix 3): only in a FOLDER picker. A file picker lists other apps' storage there ("Eden", "Citra"),
                // never internal storage, so in a file picker a miss stays a miss.
                if (name == null && file == null && wantInternal) {
                    val items = TapHelper.screen(PICKER)
                    val frees = items.filter { Regex("(?i)\\d+([.,]\\d+)? ?[KMGT]B free").containsMatchIn(it.text) }
                    if (frees.size == 1) {
                        val f = frees[0]
                        val title = items.filter { it !== f && it.text.isNotBlank() && it.bounds.bottom <= f.bounds.top + 4 && it.bounds.left < f.bounds.right && it.bounds.right > f.bounds.left }
                            .maxByOrNull { it.bounds.bottom }
                        if (title != null && TapHelper.press(Regex.escape(title.text.trim()), exact = true, pkg = PICKER)) {
                            name = title.text.trim(); rootNames = rootNames + name
                            onNote?.invoke("  picker: internal storage is \"$name\" in its menu", false)
                        }
                    }
                }
                // Owner, 27 Nov: internal storage has many names ("Internal shared storage", "Internal storage", "Disk", the
                // handheld's own name "RG557"), but in this side menu it is ALWAYS the entry directly below "Downloads".
                // The menu is read fresh first.
                if (name == null && file == null && wantInternal) {
                    // Internal storage wanted while a real card is in: the card's own row is never taken for it.
                    name = entryBelowDownloads(refuse = if (inside && !cardInside) cardLabel else null)?.also { n ->
                        rootNames = rootNames + n
                        onNote?.invoke("  picker: internal storage is \"$n\" in its menu (the entry below Downloads)", false)
                    }
                }
                // Build 72 (BUILD72_SPEC 5.3): a card label not seen before: the only other storage row in the drawer.
                // 23 Dec (Fable review, Odin 76y99t: "Xenia Edge", an app, was taken for the card): not in a file picker, which lists
                // other apps' storage in its menu.
                if (name == null && !wantInternal && file == null) {
                    TapHelper.freshen()
                    val row = PickerRead.cardRow(TapHelper.screen(PICKER).map { box(it) }, Build72cRules.internalRootNames(internalLabels, INTERNAL_NAMES, cardLabel, cardInside, removableLabels))
                    if (row != null) {
                        if (TapHelper.tapAt((row.left + row.right) / 2f, (row.top + row.bottom) / 2f)) {
                            name = row.text.trim(); rootNames = rootNames + row.text.trim()
                            onNote?.invoke("  picker: the card is \"" + row.text.trim() + "\" in its menu (not a known label: the only other storage)", false)
                        }
                    }
                }
                if (name == null) {
                    val menu = TapHelper.screen(PICKER).map { it.text.trim() }.filter { it.isNotBlank() }.take(14).joinToString(" | ")
                    // 23 Dec (owner: "way too long"): the menu goes to the log only; the run summary keeps the short reason.
                    onNote?.invoke("  picker menu: $menu", false)
                    if (file != null && wantInternal) return "couldn't find internal storage in the file picker"
                    return "couldn't find $place in the picker"
                }
                cameTo(name, before, 1)
                arrivedOn(name)?.let { return it }
            }
            upAt = System.currentTimeMillis()
            openFolders(path)?.let { first -> retryFromTop(path)?.let { return "$first (it shows \"" + crumbs().joinToString(" > ") { c -> c.text } + "\")" } }
        }
        if (file != null) {
            // 30 Dec (Retroid Pocket Flip: its picker shows big tiles, one or two rows at a time, and 410 files were paged past
            // mcpx_1.0.bin for 3 minutes): after FILE_SCROLL_MS of paging the picker's Search is used, not after all 14 tries.
            val searchable = Build72cRules.searchText(file).isNotEmpty()
            val pagingSince = System.currentTimeMillis()
            var tries = 0; var found = false
            while (!found && tries < 14 && !RunControl.stopRequested && !(searchable && Build75xRules.searchNow(tries, System.currentTimeMillis() - pagingSince))) {
                if (tries > 0) Thread.sleep(700)
                tries++
                found = TapHelper.press(Regex.escape(file), exact = true, pkg = PICKER)
            }
            // 72s (RP6 72r 2: mcpx_1.0.bin is file 247 of 370 in the card's bios folder, past what the press scrolls): the
            // picker's own Search finds it (proven by hand for X1 Box's MCPX and flash BIOS).
            if (!found && pickerSearch(file)) return null
            if (!found) return "couldn't find \"$file\" on the card"
            return null
        }
        if (System.currentTimeMillis() - began > 15_000) onNote?.invoke("  folder picker took ${(System.currentTimeMillis() - began) / 1000} s for ${path.joinToString("/")}: " +
            (if (hopped) "one step up" else "from the top") + ", ${(upAt - began) / 1000} s to get there", false)
        // 72q (Thor 72o: only the last name was compared, "ps2" = "ps2", while the picker was in Roms/ps2, not Roms/roms/ps2):
        // the WHOLE path bar, below the storage, must be the wanted path (case-sensitive); else one walk again from the top.
        fun shown(): List<String> {
            if (crumbs().isEmpty()) { TapHelper.scrollAllToStart(PICKER, 30); Thread.sleep(400) }
            return crumbs().map { it.text.trim() }
        }
        var bar = shown()
        if (bar.isNotEmpty() && !Build72cRules.pathBarIs(bar, path)) {
            onNote?.invoke("  picker: it shows \"" + bar.joinToString(" > ") + "\", not \"" + path.joinToString(" > ") + "\": walked again from the top", false)
            retryFromTop(path)?.let { return "the picker went to \"" + shown().joinToString(" > ") + "\", not \"" + path.joinToString(" > ") + "\" ($it)" }
            bar = shown()
            if (bar.isNotEmpty() && !Build72cRules.pathBarIs(bar, path)) return "the picker is in \"" + bar.joinToString(" > ") + "\", not \"" + path.joinToString(" > ") + "\""
        }
        if (!useFolder()) return "couldn't find \"Use this folder\""
        // Build 72 (BUILD72_SPEC 5.9) / 72q: the proof line from the path bar READ (not the path wanted); no bar = said so.
        val read = bar.drop(1).ifEmpty { null }
        onNote?.invoke("  " + PickerRead.proof(wantInternal, java.io.File(root ?: lastPad?.cardRoot.orEmpty()).name, read ?: path) +
            (if (read == null) " (its path bar couldn't be read)" else ""), false)
        picksWanted += Build72cRules.treeId(root ?: lastPad?.cardRoot.orEmpty(), path)
        // 76y67: every app, not only the scripts signed up for the watcher (Citra MMJ on the RG DDS: the box was never answered,
        // so the folder it had just been given wasn't kept). Only right after a folder RGF Setup itself picked.
        if (TapHelper.allowFolderGrantFor == null) allowPickedFolder()
        return null
    }

    @Volatile private var allowedPickAt = 0L

    /** Android's "Allow <app> to access files in <folder>?" box after our own pick: ALLOW once it has settled; over when the picker has closed. */
    private fun allowPickedFolder() {
        val end = System.currentTimeMillis() + 12_000; var gone = 0
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            TapHelper.freshen()
            val open = TapHelper.screen().filter { it.pkg.contains("documentsui") }
            if (open.isEmpty()) { if (++gone >= 3) return } else gone = 0
            open.firstOrNull { Regex("(?i)^\\s*allow\\s*$").matches(it.text) }?.let { box ->
                Thread.sleep(1_200)
                if (!TapHelper.pressId("android:id/button1", box.pkg)) TapHelper.press("Allow", exact = true, pkg = box.pkg, scroll = false)
                allowedPickAt = System.currentTimeMillis()
                Log.i(TAG, "pressed Allow for the folder just picked")
            }
            Thread.sleep(500)
        }
    }

    /**
     * Build 72 (BUILD72_SPEC 5.2): presses the storage [name] in the roots drawer: the drawer row (its roots list, else the
     * android:id/title row under the drawer header), never the breadcrumb or toolbar title with the same words (the Rotate's
     * breadcrumb trap, maps/com.magneticchen.daijishou/crawl-1.5.0-rotate/09-roots.xml). An old picker with no breadcrumb and
     * no drawer header is pressed by its label, as before.
     */
    private fun pressStorage(name: String): Boolean {
        if (TapHelper.pressRoot("^" + Regex.escape(name.trim()) + "$", PICKER)) return true
        TapHelper.freshen()
        val items = TapHelper.screen(PICKER).map { box(it) }
        PickerRead.drawerRow(items, name)?.let { return TapHelper.tapAt((it.left + it.right) / 2f, (it.top + it.bottom) / 2f) }
        if (items.any { it.viewId.endsWith(":id/breadcrumb_text") && it.text.trim().equals(name.trim(), true) }) return false
        return TapHelper.press(Regex.escape(name), exact = true, pkg = PICKER)
    }

    /**
     * Build 72 (BUILD72_SPEC 5.4, M4): after the storage press the breadcrumb must start with that storage. Not there: read
     * again and press again (two more tries), then fail naming the storage really open.
     */
    private fun arrivedOn(name: String): String? {
        for (attempt in 0..2) {
            if (RunControl.stopRequested) return STOPPED
            Thread.sleep(if (attempt == 0) 300L else 1_200L)
            TapHelper.freshen()
            if (PickerRead.onStorage(TapHelper.screen(PICKER).map { box(it) }, name)) return null
            if (attempt == 2) break
            if (!PickRules.rootsShown(TapHelper.screen(PICKER).map { box(it) })) { TapHelper.press("Show roots", pkg = PICKER, scroll = false); Thread.sleep(900) }
            val before = listed()
            if (pressStorage(name)) cameTo(name, before, 1, 8_000)
        }
        val open = PickRules.firstCrumb(TapHelper.screen(PICKER).map { box(it) }) ?: "unknown"
        return "couldn't switch the picker to \"" + name + "\" (it shows \"" + open + "\")"
    }

    /**
     * Picks [name] from the file picker's "Downloads" entry (every Android file picker has it). On a handheld with no
     * card there is no other way (run 69: the file picker lists no internal storage), so a miss is reported as it is.
     */
    private fun pickDownload(name: String): String? {
        if (!TapHelper.waitFor("Show roots", 10_000, PICKER)) return NO_PICKER
        Thread.sleep(800)
        // Build 72 (BUILD72_SPEC 5.5, M2): already in Downloads (aPS3e, NetherSX2 stock: maps/aenu.aps3e/crawl-2.43-rp6/
        // 04-p02-picker.xml) = no menu. Else the drawer's Downloads row (up to 8 fresh reads), then wait until the picker
        // really shows Downloads and Recent is gone (3 tries); Recent is where it opens on the RG557 (crawl-2.43-rg557/03-fw-picker.xml).
        TapHelper.freshen()
        if (!PickerRead.inDownloads(TapHelper.screen(PICKER).map { box(it) })) {
            var there = false
            for (attempt in 1..3) {
                if (RunControl.stopRequested) return STOPPED
                TapHelper.freshen()
                if (!PickRules.rootsShown(TapHelper.screen(PICKER).map { box(it) }) && !TapHelper.press("Show roots", pkg = PICKER))
                    return "couldn't open the picker's menu"
                Thread.sleep(800)
                val pressed = (1..8).any { look ->
                    if (look > 1) { Thread.sleep(700); TapHelper.freshen() }
                    // 30 Dec (Retroid Pocket Flip): the press on its menu button did nothing: a finger tap on the button.
                    if ((look == 2 || look == 5) && !PickRules.rootsShown(TapHelper.screen(PICKER).map { box(it) })) { tapLabel("^Show roots$", PICKER); Thread.sleep(800); TapHelper.freshen() }
                    pressStorage("Downloads") || pressStorage("Download")
                }
                if (!pressed) return "couldn't find Downloads in the picker"
                for (i in 1..8) { Thread.sleep(500); TapHelper.freshen(); if (PickerRead.inDownloads(TapHelper.screen(PICKER).map { box(it) })) { there = true; break } }
                if (there) break
            }
            if (!there) return "couldn't switch the file picker to Downloads (it shows: " + PickerRead.place(TapHelper.screen(PICKER).map { box(it) }) + ")"
        }
        Thread.sleep(700)
        // Classic test 59: the file was in Download/ (placed 12:08) yet not found. Downloads is a list built a moment after
        // it opens, so looked at again with fresh reads.
        val inDownloads = retry(6, 1_000) { TapHelper.press(Regex.escape(name), exact = true, pkg = PICKER, scroll = true) }
        if (!inDownloads) {
            val names = TapHelper.screen(PICKER).map { it.text.trim() }.filter { it.isNotBlank() }.take(12).joinToString(" | ")
            if (RomFolders.isInternal(lastPad?.cardRoot.orEmpty())) return "couldn't find $name in Downloads (Downloads showed: $names)"
            Log.i(TAG, "PickDownload: $name not listed in Downloads ($names); trying internal storage > Download")
            pickFolder(listOf("Download"), file = name, root = RomFolders.INTERNAL)?.let {
                return "couldn't find $name in Downloads ($it; Downloads showed: $names)"
            }
        }
        Thread.sleep(1_500)
        return null
    }

    /** The picker's "Use this folder", by its label, else by its id. */
    private fun useFolder(): Boolean = TapHelper.press("Use this folder", pkg = PICKER) || TapHelper.pressId("android:id/button1", PICKER)

    private fun crumbs(): List<TapHelper.Item> =
        TapHelper.screen(PICKER).filter { it.viewId.endsWith("breadcrumb_text") && it.text.isNotBlank() }.sortedBy { it.bounds.left }

    /** Its title bar says [name]: the folder it is in. (Its path bar is hidden once the list has been scrolled.) */
    private fun titleIs(name: String): Boolean {
        val bar = 90 * MainScreen.size().density
        return TapHelper.screen(PICKER).any { it.text.trim() == name && !it.viewId.endsWith("breadcrumb_text") && it.bounds.exactCenterY() < bar }
    }

    /** What its list shows (not the path bar): to see when a new folder has come up. */
    private fun listed(): Set<String> =
        TapHelper.screen(PICKER).filter { it.text.isNotBlank() && !it.viewId.endsWith("breadcrumb_text") }.map { it.text }.toSet()

    /**
     * Waits until the picker really is in [name] (its path bar ends with it) and its list has changed from [before]: a
     * folder of thousands of games takes seconds to leave, and searching the old list scrolled it up and down for 50 s
     * (Retroid Pocket Duo, 25 Nov). A picker without a path bar is given the old fixed time.
     */
    private fun cameTo(name: String, before: Set<String>, depth: Int, timeoutMs: Long = 20_000): Boolean {
        @Suppress("NAME_SHADOWING") val name = name.trim() // 30 Dec: a folder really called "Xbox " (RG 47G1's card); screen texts are trimmed
        val start = System.currentTimeMillis()
        Thread.sleep(400)
        while (System.currentTimeMillis() - start < timeoutMs) {
            if (RunControl.stopRequested) return false
            val c = crumbs()
            if (c.isEmpty()) {
                // No path bar (narrow screens, or hidden by a scrolled list): until the list has changed and stays the same.
                // 72q (Thor 72o): never "arrived" just because 12 s passed; the title must be the folder, case and all.
                val a = listed()
                Thread.sleep(700)
                if (a != before && (titleIs(name) || a.none { it.equals(name, true) }) && a == listed()) return true
            } else if (c.last().text.trim() == name && (depth == 0 || c.size == depth)) { // 72q: case-sensitive ("Roms" isn't "roms")
                val end = System.currentTimeMillis() + 6_000
                while (listed() == before && System.currentTimeMillis() < end) Thread.sleep(250)
                Thread.sleep(400)
                return true
            }
            Thread.sleep(250)
        }
        return false
    }

    /**
     * Goes up to [crumb]'s folder by the path bar. Once a folder of thousands of games has just come up, the picker can
     * ignore a tap (three 46 s waits on the Retroid Pocket Duo, 25 Nov), so it is tapped again after 7 s.
     */
    private fun upTo(crumb: TapHelper.Item, before: Set<String>, depth: Int): Boolean {
        TapHelper.tapAt(crumb.bounds.exactCenterX(), crumb.bounds.exactCenterY())
        if (cameTo(crumb.text, before, depth, 7_000)) return true
        if (RunControl.stopRequested) return false
        val again = crumbs().firstOrNull { it.text.equals(crumb.text, true) && it.bounds.left == crumb.bounds.left }
        if (again != null && crumbs().size > depth) TapHelper.tapAt(again.bounds.exactCenterX(), again.bounds.exactCenterY())
        return cameTo(crumb.text, before, depth)
    }

    /** Build 72b item 6: where the picker is meant to be ("internal storage" / "the SD card"), for its messages. */
    @Volatile private var pickPlace = "the SD card"

    /**
     * 72q (Thor 72o, proven by hand: Console Launcher's start made a splash task on screen 0 and its real page on screen 4,
     * under AYN's dual-screen panel): on a handheld with more than one screen, any task of [pkg] on another screen is moved to
     * the main one (`am display move-stack <id> 0`; its first page shows there within 6 s). Looked at for 3 s after its start.
     */
    private fun moveToMainScreen(pkg: String, waitMs: Long = 3_000) {
        // Only where proven (Console Launcher): front ends that use the second screen on purpose are left where they open.
        if (pkg !in Build72cRules.MOVE_TO_MAIN_SCREEN || MainScreen.count() < 2) return
        val end = System.currentTimeMillis() + waitMs
        var first = true
        while (first || System.currentTimeMillis() < end) {
            if (!first || waitMs > 0) Thread.sleep(700)
            first = false
            val off = try { Build72cRules.rootTasksOffMain(String(ShizukuShell.run("am stack list").out), pkg) } catch (_: Exception) { emptyList() }
            if (off.isNotEmpty()) {
                for (id in off) ShizukuShell.run("am display move-stack $id 0")
                Log.i(TAG, "$pkg: moved its task(s) $off from another screen to the main one")
                Thread.sleep(1_500)
                return
            }
        }
    }

    /** 72r (RP6-72q 1): this script got as far as a folder picker (a blind script's keys worked: its failure may be tried again). */
    @Volatile var pickerReached = false

    /** 72r: the step just run was a picker step (Console Launcher's screen check waits after it). */
    @Volatile private var afterPicker = false

    /** 72q: the folders (storage id:path) this script picked with "Use this folder". */
    private val picksWanted: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    /**
     * 72q (Thor 72o: every app held the empty top-level Roms/<system> while the log said Roms/roms/<system>): at the end of a
     * script, each folder it picked must be one the app holds now (dumpsys activity permissions). A same-named folder elsewhere
     * fails with both paths; an app that keeps no folder grant (its own browser, all-files access) isn't judged here.
     */
    /** The games folders [steps] would pick, nested steps too. */
    private fun gamesFolders(steps: List<Step>, pad: Pad): List<java.io.File> = steps.flatMap { s ->
        when (s) {
            is Step.PickRomFolder -> listOfNotNull(RomFolders.find(pad.cardRoot, s.system))
            is Step.PickFolder -> {
                val root = s.root ?: pad.cardRoot
                val d = java.io.File(root, s.path.joinToString("/")); val roms = RomFolders.romsRoot(root)
                if (roms != null && d.isDirectory && (d.path + "/").startsWith(roms.path + "/", true)) listOf(d) else emptyList()
            }
            is Step.IfShown -> gamesFolders(s.then, pad); is Step.IfNotShown -> gamesFolders(s.then, pad); is Step.IfEnabled -> gamesFolders(s.then, pad)
            is Step.IfChecked -> gamesFolders(s.then, pad); is Step.IfNotChecked -> gamesFolders(s.then, pad); is Step.Try -> gamesFolders(s.then, pad)
            is Step.IfNoGrant -> gamesFolders(s.then, pad); is Step.When -> gamesFolders(s.then, pad)
            else -> emptyList()
        }
    }.distinctBy { it.path.lowercase() }

    /**
     * 31 Dec: [script] stopped. If its page plainly asks for the games folder (RecoveryRules.folderButton) and the app can't open that folder now,
     * the button is pressed and the folder picked. Never for Citra MMJ: the same folder added twice makes it crash on every start.
     */
    private fun folderPage(script: Script, pad: Pad, steps: List<Step>): Boolean {
        val pkg = script.packageName
        if (pkg == CITRA || RunControl.stopRequested) return false
        TapHelper.freshen()
        val items = TapHelper.screen(pkg).filter { it.enabled }.sortedBy { it.bounds.top }
        val button = RecoveryRules.folderButton(items.map { it.text }) ?: return false
        val dir = RecoveryRules.whichFolder(gamesFolders(steps, pad), { it.name }, items.map { it.text }) ?: run { Log.i(TAG, "${script.name}: its page asks for a folder (\"$button\"), but which one isn't clear"); return false }
        if (PostChecks.mayOpen(pkg, dir) != false) return false
        val hit = items.last { it.text.trim() == button }
        Log.i(TAG, "${script.name}: its page asks for its games folder: pressing \"$button\" and picking ${dir.path}")
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        val end = System.currentTimeMillis() + 8_000
        do { Thread.sleep(700); TapHelper.freshen() } while (TapHelper.screen(PICKER).isEmpty() && System.currentTimeMillis() < end)
        if (TapHelper.screen(PICKER).isEmpty()) return false
        pickFolder(RomFolders.relPath(dir), root = RomFolders.rootOf(dir))?.let { Log.i(TAG, "${script.name}: the folder wasn't picked ($it)"); return false }
        allowFolderBox(script.name)
        Thread.sleep(3_000)
        MainScreen.input("keyevent 3"); Thread.sleep(1_000) // left first, so that the app saves it
        val ok = PostChecks.mayOpen(pkg, dir) == true
        note("${script.name}: it asked for its games folder, so RGF Setup chose ${dir.path}" + if (ok) " (read back)" else ", but the app doesn't hold it yet", problem = false)
        return ok
    }

    private fun pickGrantProblem(pkg: String): String? {
        if (picksWanted.isEmpty()) return null
        val held = PostChecks.treeGrantsOf(pkg) ?: return null
        for (want in picksWanted.toList()) Build72cRules.grantMismatch(want, held)?.let { real ->
            // 76y42 (Konkr, owner 12 Dec): Joey64 opens the picker at its own spelling "ROMs/N64" of the card's Roms/N64 and reads
            // the games from it (its library listed all 31). For Joey64 a difference in case only is the same folder.
            if (pkg == JOEY64 && real.equals(want, ignoreCase = true)) { note("  picked $real (same folder as $want, case aside)", problem = false); return@let }
            note("  picked $real (wanted $want)", problem = true)
            return "it holds $real, not $want"
        }
        return null
    }

    /**
     * Build 72b item 6 (RP6, Azahar: 3DS chosen on internal storage, "couldn't find folder 3ds"): one more walk from the
     * wanted storage's top, chosen again in the side menu and checked, before a miss is given up. null = it worked.
     */
    private fun retryFromTop(path: List<String>): String? {
        if (RunControl.stopRequested) return STOPPED
        if (!PickRules.rootsShown(TapHelper.screen(PICKER).map { box(it) }) && !TapHelper.press("Show roots", pkg = PICKER, scroll = false)) return "no side menu"
        Thread.sleep(900)
        val before = listed()
        val name = rootNames.filter { it.isNotBlank() }.reversed().firstOrNull { pressStorage(it) } ?: return "storage not in the menu"
        cameTo(name, before, 1)
        arrivedOn(name)?.let { return it }
        onNote?.invoke("  picker: walked again from the top of $pickPlace (\"$name\")", false)
        return openFolders(path)
    }

    /**
     * 72q (Thor 72o: looking for "roms" inside Roms, the "Roms" PATH BAR above the list was pressed, case ignored, so every app
     * got the empty top-level Roms/<system>): only a folder ROW of the list (documentsui's android:id/title rows, never the path
     * bar or the title) is pressed: its exact name on any page of the list first; ignoring case only when no exact row exists
     * and exactly one row matches that way. Pages through the list (8 pages) as the old press did.
     */
    private fun pressFolderRow(name: String): Boolean {
        fun rows(): List<TapHelper.Item> { TapHelper.freshen(); return TapHelper.screen(PICKER).filter { PickerRead.isFolderRow(it.viewId) } }
        // 72r (Thor-72q 2): a row under the picker's bottom bar ("USE THIS FOLDER") is clicked by accessibility; a finger tap
        // only on a row clear of the bar (a tap there pressed the bar: Daijisho got Roms/roms). Else a small swipe and again.
        fun pressOnce(i: TapHelper.Item): Boolean {
            if (TapHelper.clickRow(i.text.trim(), "android:id/title", PICKER)) return true
            if (Build72cRules.clearOfBar(i.bounds.bottom, pickerBarTop())) return TapHelper.tapAt(i.bounds.exactCenterX(), i.bounds.exactCenterY())
            TapHelper.swipeUp(PICKER); Thread.sleep(600)
            val again = rows().firstOrNull { it.text.trim() == i.text.trim() } ?: return false
            if (TapHelper.clickRow(again.text.trim(), "android:id/title", PICKER)) return true
            return Build72cRules.clearOfBar(again.bounds.bottom, pickerBarTop()) && TapHelper.tapAt(again.bounds.exactCenterX(), again.bounds.exactCenterY())
        }
        // Test 75d (RP3+ RP3Plus_V1.0.1.6, 3 Dec): its picker ignores taps and accessibility clicks on folder rows (the path
        // stays put), but the D-pad works: Down moves the focus row by row and Enter opens the focused folder.
        fun press(i: TapHelper.Item): Boolean {
            // 75e (fix 3): only Android 11 and older need the check and the D-pad; newer pickers are pressed as before, no wait.
            if (android.os.Build.VERSION.SDK_INT >= 31) return pressOnce(i)
            val before = pickerPathSignature()
            // 30 Dec (Retroid Pocket Flip): once in "bios" its path bar was out of sight, so the tap that HAD opened it was taken as ignored
            // and the D-pad walked through bios's 410 files looking for "bios". The folder's name in the title also counts, if it wasn't there before.
            val into = i.text.trim().takeIf { !inTitle(it) }
            if (!pressOnce(i)) return false
            if (before == null || pathMoved(before, into)) return true
            onNote?.invoke("  picker: a tap didn't open \"${i.text.trim()}\" on this handheld; the D-pad is used", false)
            return dpadOpen(i.text.trim()) && pathMoved(before, into)
        }
        val rowsStart = System.currentTimeMillis()
        for (exactCase in listOf(true, false)) {
            // 72r (Thor-72q 1): every pass from the top, and paged until the list really ends (wii/wiiu/xbox were rows 66-68
            // of 69; 8 pages reached about row 55).
            TapHelper.scrollAllToStart(PICKER, 30); Thread.sleep(400)
            var last = ""
            // 1 Jan 2027: far from the folder's letter, several pages at once; gone past it, back again and page by page. Only in the
            // first pass: the second still reads every page, so a list in another order is found as before.
            var skip = exactCase; var jumped = 0
            for (page in 0 until Build72cRules.PICKER_MAX_PAGES) {
                if (RunControl.stopRequested) return false
                val r = rows()
                Build72cRules.folderRowIndex(r.map { it.text }, name, exactCase)?.let { return press(r[it]) }
                if (jumped > 0 && Build75xRules.skippedPast(r.map { it.text }, name)) {
                    TapHelper.scrollAllToStart(PICKER, jumped + 2); Thread.sleep(500)
                    skip = false; jumped = 0; last = ""; continue
                }
                val sig = r.joinToString("|") { it.text }
                if (sig == last || !TapHelper.scrollForward(PICKER)) break
                jumped = 0
                val on = if (skip) Build75xRules.pagesOn(r.map { it.text }, name) else 1
                if (on > 1) { jumped = 1; while (jumped < on) { Thread.sleep(150); if (!TapHelper.scrollForward(PICKER)) break; jumped++ } }
                last = sig; Thread.sleep(500); TapHelper.freshen() // 76a: a fresh read after every scroll (Android 14)
                if (System.currentTimeMillis() - rowsStart > Build75xRules.ROW_SEARCH_MS) { onNote?.invoke("  picker: \"$name\" was not found in ${Build75xRules.ROW_SEARCH_MS / 1000} s (list: " + r.joinToString(", ") { it.text.trim() }.take(200) + ")", true); return false }
            }
        }
        // An old picker with no android:id/title rows: by its label as before, never a path-bar item.
        if (TapHelper.screen(PICKER).none { PickerRead.isFolderRow(it.viewId) }) {
            val hit = TapHelper.screen(PICKER).firstOrNull { it.text.trim() == name && !it.viewId.endsWith("breadcrumb_text") }
            if (hit != null) return TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        }
        return false
    }

    /** Test 75d: the picker's path bar as one string (its breadcrumb items left to right), or null if it shows none. */
    private fun pickerPathSignature(): String? {
        TapHelper.freshen()
        val crumbs = TapHelper.screen(PICKER).filter { it.viewId.endsWith("breadcrumb_text") }.sortedBy { it.bounds.left }
        return if (crumbs.isEmpty()) null else crumbs.joinToString(" > ") { it.text.trim() }
    }

    /** The picker's title or list heading names the folder [name] (PickerRead.titled). */
    private fun inTitle(name: String): Boolean = PickerRead.titled(TapHelper.screen(PICKER).map { box(it) }, name, (90 * MainScreen.size().density).toInt())

    /** Test 75d: the path bar changed from [before] within about 2 s, or (30 Dec) the title now names the folder [into]. */
    private fun pathMoved(before: String, into: String? = null): Boolean {
        repeat(7) {
            Thread.sleep(300); val now = pickerPathSignature()
            if (now != null && now != before) return true
            if (into != null && inTitle(into)) return true
        }
        return false
    }

    /**
     * Test 75d (RP3+): opens the folder row [name] with the D-pad. Down first puts the focus on the first visible folder row,
     * unless the "Can't use this folder" box takes it: then the list is scrolled on and Down tried again. Down moves row by row
     * until the focused row is [name], then Enter. False if it isn't reached.
     */
    private fun dpadOpen(name: String): Boolean {
        var f: String? = null
        for (attempt in 1..4) {
            MainScreen.input("keyevent 20"); Thread.sleep(500)
            f = TapHelper.focusedText("android:id/title", PICKER)
            if (!f.isNullOrEmpty()) break
            TapHelper.scrollForward(PICKER); Thread.sleep(600)
        }
        var same = 0; var last: String? = null
        for (step in 1..120) {
            if (RunControl.stopRequested) return false
            if (f == name) { MainScreen.input("keyevent 66"); Thread.sleep(1_200); return true }
            if (f == last) { if (++same >= 3) return false } else same = 0
            last = f
            MainScreen.input("keyevent 20"); Thread.sleep(350)
            f = TapHelper.focusedText("android:id/title", PICKER)
        }
        return false
    }

    private class StrayPick : RuntimeException()

    /**
     * 72s (RP6 72r 2): a file not reached by scrolling: the picker's Search (toolbar :id/option_menu_search, "Search"), its name
     * typed and Enter, then its row in the results tapped. True when the file row was pressed.
     */
    private fun pickerSearch(file: String): Boolean {
        if (!TapHelper.pressId(":id/option_menu_search", PICKER) && !TapHelper.press("^Search$", exact = true, pkg = PICKER, scroll = false)) return false
        Thread.sleep(1_000)
        val typed = Build72cRules.searchText(file)
        if (typed.isEmpty()) return false
        MainScreen.input("text $typed"); Thread.sleep(500)
        MainScreen.input("keyevent 66"); Thread.sleep(2_500)
        // 30 Dec (RG 47G1, 1 TB card: PS3UPDAT.PUP is there but wasn't listed after 6 s): a big card is searched for longer.
        for (i in 1..25) {
            if (RunControl.stopRequested) return false
            TapHelper.freshen()
            val row = TapHelper.screen(PICKER).firstOrNull { PickerRead.isFolderRow(it.viewId) && it.text.trim() == file }
            if (row != null) {
                onNote?.invoke("  picker: $file found with its Search", false)
                return TapHelper.clickRow(file, "android:id/title", PICKER) || TapHelper.tapAt(row.bounds.exactCenterX(), row.bounds.exactCenterY())
            }
            Thread.sleep(1_000)
        }
        return false
    }

    /** 72r: the top of the picker's bottom bar (its "Use this folder"/"Select"/"Allow" button row), or a fallback from the screen. */
    private fun pickerBarTop(): Int {
        val on = TapHelper.screen(PICKER)
        val bar = on.filter { Regex("(?i)^(use this folder|select|allow)$").matches(it.text.trim()) || it.viewId.endsWith("android:id/button1") }
            .minOfOrNull { it.bounds.top }
        val m = MainScreen.size()
        return Build72cRules.pickerBarTop(bar, m.height, m.dpi)
    }

    /** 72r (Thor-72q 2): a row press that landed on the bar opens "Allow … to access" (or closes the picker): Cancel, not counted. */
    private fun strayPick(): Boolean {
        TapHelper.freshen()
        // 72s (Thor 72r 1): the picker gone right after a row press = the bar took the folder above. Only when documentsui
        // itself has no window (twice, 1.2 s apart), never from an empty path bar (scrolled out of view after a press).
        if (!TapHelper.sees("(?i)^Allow .* to access|access files in", PICKER)) {
            if (Build72cRules.pickerGone(TapHelper.screen(PICKER).size)) { Thread.sleep(1_200); TapHelper.freshen()
                if (Build72cRules.pickerGone(TapHelper.screen(PICKER).size)) throw StrayPick() }
            if (!TapHelper.sees("(?i)^Allow .* to access|access files in", PICKER)) return false
        }
        TapHelper.press("^Cancel$", exact = true, pkg = PICKER, scroll = false)
        Thread.sleep(1_000)
        onNote?.invoke("  picker: a row press landed on Use this folder; cancelled and walked again", false)
        return true
    }

    /** 72s: the walk in progress is in a FILE picker (pickFolder with a file): [strayPick] is skipped. */
    @Volatile private var fileWalk = false

    private fun openFolders(names: List<String>): String? {
        TapHelper.holdAllow = true
        try { return openFoldersHeld(names) } finally { TapHelper.holdAllow = false }
    }

    private fun openFoldersHeld(names: List<String>): String? {
        for (name in names) {
            // Big cards have 100+ system folders: keep scrolling (each press tries 8 more pages).
            // A folder with 100+ entries can show an empty list for a few seconds while it loads, so
            // give it time between tries (Konkr card, 23 Nov).
            var before = emptySet<String>()
            // 72q (Thor 72o): the path bar hides once the list is scrolled: brought back to read the depth.
            if (crumbs().isEmpty()) { TapHelper.scrollAllToStart(PICKER, 30); Thread.sleep(400) }
            val depth = crumbs().size.let { if (it == 0) 0 else it + 1 }
            val found = (1..6).any { i ->
                if (i > 1) Thread.sleep(2_000)
                before = listed()
                pressFolderRow(name)
            }
            // 72s (Thor 72r 1: aPS3e "a press on bios landed on … Use this folder" on every run): a FILE picker has no Use-this-
            // folder bar and can't grant a folder, so no stray pick is possible there: the guard is for folder pickers only.
            val stray = try { found && !fileWalk && strayPick() } catch (_: StrayPick) {
                // Not walked again: the app already holds the folder above (RP6-72q: Dolphin ISOPath0 = Roms).
                return "a press on \"$name\" landed on the picker's Use this folder bar and it closed with the folder above; set this folder again by hand"
            }
            if (stray) return "a press on \"$name\" landed on the picker's Use this folder bar"
            if (!found) return "couldn't find folder \"$name\" on $pickPlace"
            if (!cameTo(name, before, depth)) return "the picker didn't open \"$name\""
        }
        return null
    }

    /**
     * If the picker is open inside [path]'s first folder on the card, goes up to that folder by its path bar.
     * True only when the path bar then reads exactly card > that folder; otherwise the caller starts at the top.
     */
    private fun hopTo(path: List<String>): Boolean {
        if (path.size < 2) return false
        fun fits(c: List<TapHelper.Item>) = c.size >= 2 && isRoot(c[0].text) && c[1].text.equals(path[0], true)
        val c = crumbs()
        if (!fits(c)) return false
        if (c.size > 2) {
            val before = listed()
            if (!upTo(c[1], before, 2)) return false
            val now = crumbs()
            if (!fits(now) || now.size != 2) return false
        }
        TapHelper.scrollAllToStart(PICKER, 30) // it comes back scrolled to where it was left
        Thread.sleep(400)
        return true
    }

    private const val TAG = "GoldenCardTap"
    private object Log { fun i(t: String, m: String) = android.util.Log.i(t, m) }

    /**
     * Build 72c P1 (PROBLEM_LOG.md P1): one key on the built-in pad's own input device by sendevent. Returns null, or the
     * problem: the shell's result is checked and logged (on the Rotate and RG557 SELinux answers "Permission denied", which
     * the old PadButton never noticed).
     */
    private fun sendPad(linuxCode: Int): String? {
        val node = padNode() ?: return "couldn't find the controller's input device"
        val hat = if (linuxCode in 544..547 && !padHasDpadButtons(node)) when (linuxCode) {
            544 -> 17 to -1; 545 -> 17 to 1; 546 -> 16 to -1; else -> 16 to 1 // up, down, left, right on ABS_HAT0Y/X
        } else null
        val r = if (hat != null) ShizukuShell.run("sendevent $node 3 ${hat.first} ${hat.second} && sendevent $node 0 0 0 && sleep 0.15 && sendevent $node 3 ${hat.first} 0 && sendevent $node 0 0 0")
            else ShizukuShell.run("sendevent $node 1 $linuxCode 1 && sendevent $node 0 0 0 && sleep 0.15 && sendevent $node 1 $linuxCode 0 && sendevent $node 0 0 0")
        val why = Build72cRules.sendeventProblem(r.code, r.text, r.err)
        if (why != null) android.util.Log.w(TAG, "sendevent $linuxCode on $node: $why") else Log.i(TAG, "sendevent $linuxCode on $node: sent")
        return why?.let { "the controller key couldn't be sent ($it)" }
    }

    /**
     * Build 72c P1: [keycode] injected on the main screen (`input keyevent`), checked by [pkg]'s page changing (its texts:
     * the footer and the Location label change with every move on Cannoli's wizard; maps/dev.cannoli.scorza/investigate-72b
     * 10, 30-32). If the page didn't change, the pad's own device ([linuxCode], sendevent) is tried once (the Portal, where
     * injected keys were ignored), also checked. Returns null, or the problem.
     */
    private fun keyChecked(pkg: String, keycode: Int, linuxCode: Int, what: String): String? {
        fun page(): List<String> { TapHelper.freshen(); return TapHelper.screen(pkg).map { it.text.trim() } }
        val before = page()
        val r = MainScreen.input("keyevent $keycode")
        if (!r.ok) android.util.Log.w(TAG, "input keyevent $keycode: code ${r.code} ${r.err.trim()}")
        Thread.sleep(800)
        if (Build72cRules.pageMoved(before, page())) { Log.i(TAG, "$what: keyevent $keycode moved the page"); return null }
        Log.i(TAG, "$what: keyevent $keycode didn't change the page; trying the controller's own device")
        sendPad(linuxCode)?.let { return "$what: key $keycode didn't move its page and $it" }
        Thread.sleep(800)
        return if (Build72cRules.pageMoved(before, page())) null else "$what: neither an injected key nor the controller's own device moved its page"
    }

    /** True if the pad reports its D-pad as buttons (BTN_DPAD_*), not as a hat (ABS_HAT0X/Y). */
    private fun padHasDpadButtons(node: String): Boolean =
        String(ShizukuShell.run("getevent -lp $node").out).contains("BTN_DPAD_UP")

    /** /dev/input/eventN of the built-in pad (by its name), for [Step.PadButton]. */
    private fun padNode(): String? {
        val name = lastPad?.name?.takeIf { it.isNotBlank() } ?: return null
        var dev: String? = null
        for (line in String(ShizukuShell.run("getevent -lp").out).lines()) {
            if (line.startsWith("add device")) dev = line.substringAfter(": ").trim()
            else if (line.trim().startsWith("name:") && line.contains("\"$name\"")) return dev
        }
        return null
    }

    /** Package of the blind script running now (its key presses only go ahead while it is in front). */
    @Volatile private var blindPkg: String? = null

    /** A key was pressed since the script started (a blind script that stopped before that may be tried again). */
    @Volatile var blindPressed = false

    /** Which screen key presses go to ("0" = the main one). */
    private fun keysTo(): String = String(ShizukuShell.run("dumpsys window").out).lineSequence().map { it.trim() }
        .firstOrNull { it.startsWith("mTopFocusedDisplayId=") }?.substringAfter('=')?.takeWhile { it.isDigit() } ?: "0"

    /** On two screens, presses go to the one last touched: bring [pkg] (on the main screen) back to them. */
    private fun keysToMain(pkg: String?) {
        if (pkg == null || !twoScreens || keysTo() == "0") return
        MainScreen.input("tap 2 2") // the corner: only moves the focus
        Thread.sleep(500)
    }
    private val twoScreens: Boolean by lazy { String(ShizukuShell.run("dumpsys display").out).lineSequence().count { it.trim().startsWith("mDisplayId=") } > 1 }

    /** True if [pkg] (or, with [orPicker], the picker it opened) has the input focus. */
    fun inFront(pkg: String, orPicker: Boolean = true, mainDisplay: Int = 0): Boolean =
        // 72s (Thor 72r 6): only the live window list; an old ANR's snapshot (it comes first) said NeoStation for the rest of the boot.
        Build72cRules.frontIs(String(ShizukuShell.run("dumpsys window").out), pkg, orPicker, mainDisplay.toString())

    /** 1.0.1: [inFront], looked at again for up to 3 s before saying no (an overlay can take the focus for a moment). */
    fun stillInFront(pkg: String): Boolean = Build72cRules.stillFront({ inFront(pkg) }, { Thread.sleep(it) })

    /** 1.0.1: what has the focus now, for the log line when an app has really gone. */
    fun whatIsInFront(): String = Build72cRules.focusedPkg(String(ShizukuShell.run("dumpsys window").out))

    /** The last pad used (card name, card files), so developer commands can pick folders and files. */
    @Volatile var lastPad: Pad? = null
    /** The user's choices about empty games folders (ES-DE's for every system; ours for the main ones). */
    @Volatile var esdeFolders = false
    @Volatile var makeFolders = true

    /** Why the last script had nothing to do; "" = it ran. */
    @Volatile var lastSkipped: String = ""
    /** What the last script left out, as told to [onNote]. */
    @Volatile var lastNotes: List<String> = emptyList()
        private set
    /** The failing app's on-screen text when the last script stopped ("" if it succeeded, or types a login). */
    @Volatile var lastScreen: String = ""
    /** A script that types a login is running: nothing on screen goes into a log. */
    @Volatile private var sensitiveNow = false
    /** The package of the script running now (null before a script opens): openOverflow and closeCrashDialogs (findings 21, 26). */
    @Volatile var runningPkg: String? = null

    /** Set by the run: copies a settings file into this run's backups before a script edits it by file (review finding 9). Throws if it can't. */
    @Volatile var backupFile: ((java.io.File) -> Unit)? = null

    /**
     * ES-DE's data folder on the card (the one holding settings/es_settings.xml): "ES-DE" on the
     * golden card, but some cards keep it inside "Roms" (Konkr). Null if ES-DE hasn't been set up.
     */
    fun esdeDataDir(cardRoot: String): java.io.File? {
        val root = java.io.File(cardRoot)
        val tops = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        return (tops + java.io.File(root, AppHome.NAME).listFiles()?.filter { it.isDirectory }.orEmpty() + listOfNotNull(RomFolders.romsRoot(cardRoot)))
            .firstOrNull { java.io.File(it, "settings/es_settings.xml").isFile }
    }

    /** Golden Card's RetroAchievements login (username, password) for [Step.FillRaLogin]; null = not signed in. */
    @Volatile var raCredentials: (() -> Pair<String, String>?)? = null

    /** The user's RetroAchievements mode for the typed-login scripts (true = hardcore). */
    @Volatile var raHardcore: Boolean = false

    private val devOn: Boolean get() = com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS

    private fun devScriptFile(pkg: String): java.io.File? =
        if (!devOn) null else java.io.File("/sdcard/Download/tap/$pkg.txt").takeIf { it.isFile }

    /**
     * One-line step language (developer use), steps separated by "|" or new lines:
     * press <regex> | press? <regex> (optional) | pressid <idSuffix> | wait <regex> [ms] | wait? <regex> [ms]
     * | gone <regex> [ms] | pause <ms> | swipe | dump | folder a/b | file <KEY> | key <keycode>
     * | seek <regex> | top <regex> | totop (the row finder)
     */
    fun parse(text: String): List<Step> = text.split('|', '\n').map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
        val verb = line.substringBefore(' ').lowercase()
        val arg = line.substringAfter(' ', "").trim()
        fun regexAndMs(def: Long): Pair<String, Long> {
            val last = arg.substringAfterLast(' ', "")
            return if (last.toLongOrNull() != null && arg.contains(' ')) arg.substringBeforeLast(' ').trim() to last.toLong() else arg to def
        }
        when (verb) {
            "press" -> Step.Press(arg, scroll = false)
            "spress" -> Step.Press(arg)
            "press?" -> Step.Press(arg, scroll = false, optional = true)
            "pressid" -> Step.PressId(arg)
            "wait" -> regexAndMs(10_000).let { (r, ms) -> Step.WaitFor(r, ms) }
            "wait?" -> regexAndMs(10_000).let { (r, ms) -> Step.WaitFor(r, ms, optional = true) }
            "gone" -> regexAndMs(10_000).let { (r, ms) -> Step.WaitGone(r, ms) }
            "pause" -> Step.Pause(arg.toLongOrNull() ?: 1_000)
            "swipe" -> Step.SwipeUp
            "tab" -> Step.PressTab(arg)
            "find" -> Step.Find(arg)
            "seek" -> Step.Seek(arg, "not found")
            "top" -> Step.Top(arg)
            "totop" -> Step.ScrollToStart
            "dump" -> Step.Dump
            "folder" -> Step.PickFolder(arg.split('/').filter { it.isNotBlank() })
            "file" -> Step.PickFile(arg)
            "key" -> Step.GamepadKey(arg.toInt())
            else -> throw IllegalArgumentException("unknown step: $line")
        }
    }

    /**
     * Developer commands (debug builds, from adb via the tap helper's test broadcast):
     *   steps:<pkg>:<steps>   run steps in the app as it is now (no relaunch)
     *   dump                  log the screen
     *   crawl:<pkg>           clear-launch the app and walk its first-run wizard, logging every page
     *   crawl:<pkg>:resume    the same, from the page that is showing now
     */
    fun devCommand(cmd: String) {
        if (!devOn) return
        TapHelper.arm(15 * 60_000L)
        lastPad?.let { cardLabel = it.cardLabel; internalLabels = it.internalLabels; removableLabels = it.removableLabels; volumeLabels = it.volumeLabels; files = it.files }
        Log.i(TAG, "dev: $cmd")
        when {
            cmd == "dump" -> TapHelper.dumpToLog()
            cmd.startsWith("steps:") -> {
                val rest = cmd.removePrefix("steps:")
                val pkg = rest.substringBefore(':')
                TapHelper.allowFolderGrantFor = rest.substringAfter("grant=", "").substringBefore(':').ifBlank { null }
                    ?: TapHelper.allowFolderGrantFor
                val err = try { runSteps(parse(rest.substringAfter(':')), pkg) } catch (e: Exception) { e.message }
                if (err != null) TapHelper.dumpToLog(pkg)
                Log.i(TAG, "dev steps: ${err ?: "ok"}")
            }
            cmd.startsWith("grant:") -> TapHelper.allowFolderGrantFor = cmd.removePrefix("grant:").ifBlank { null }
            cmd.startsWith("crawl:") -> {
                val rest = cmd.removePrefix("crawl:")
                crawl(rest.substringBefore(':'), resume = rest.endsWith(":resume"))
            }
        }
    }

    private val FORWARD_IDS = Regex("(?i):id/(next\\w*|continue\\w*|finish\\w*|done\\w*|skip\\w*|button1)$")
    private val FORWARD_LABELS = Regex("(?i)^\\s*(next|next step|continue|get started|start|finish|done|ok|got it|skip|later|not now|accept|i agree|let'?s go)\\s*$")
    private val NEVER = Regex("(?i)delete|remove|reset|clear|erase|format|overwrite|uninstall|sign in|log in|login|buy|donate|update|download|install|import|restore|move")
    private val DANGER_PAGE = Regex("(?i)delete|erase|overwrite|format")

    /**
     * Walks a first-run wizard (developer mapping): each page is logged with a screenshot in
     * Download/tap/crawl/<pkg>/, then the safest forward button is pressed. Stops at anything that
     * isn't the app (a picker or permission screen), a page that didn't change, no forward button,
     * a nearly empty screen (native UI), or 25 pages. Never presses delete/install/sign-in-type buttons.
     */
    /** The screen an app opens on. With two launcher icons (Daijishō's Rescue Mode) Android names none, so the first real one. */
    internal fun launcherOf(pkg: String): String? {
        fun ask(c: String) = String(ShizukuShell.run("cmd package $c --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER $pkg").out)
            .lines().map { it.trim() }.filter { it.startsWith("$pkg/") }
        return ask("resolve-activity").lastOrNull() ?: ask("query-activities").let { all -> all.firstOrNull { !it.contains("rescue", ignoreCase = true) } ?: all.firstOrNull() }
    }

    private fun crawl(pkg: String, resume: Boolean) {
        if (!resume) {
            ShizukuShell.run("am force-stop $pkg")
            val launcher = String(ShizukuShell.run("cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $pkg").out)
                .lines().map { it.trim() }.lastOrNull { it.startsWith("$pkg/") }
            if (launcher != null) MainScreen.start("--activity-clear-task -n $launcher")
            else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
            TapHelper.waitForApp(pkg, 30_000)
            Thread.sleep(4_000)
        }
        val dir = "/sdcard/Download/tap/crawl/$pkg"
        ShizukuShell.run("mkdir -p $dir")
        var last = ""
        for (n in 1..25) {
            Thread.sleep(1_500)
            val top = TapHelper.screen()
            val mine = top.filter { it.pkg == pkg }
            val others = top.filter { it.pkg != pkg && it.pkg.isNotBlank() && !it.pkg.contains("systemui") && it.pkg != com.example.sdcardautoloadforandroidsetup.BuildConfig.APPLICATION_ID }
            ShizukuShell.run("screencap -p $dir/%02d.png".format(n))
            Log.i(TAG, "crawl page $n ($dir/%02d.png)".format(n))
            TapHelper.dumpToLog()
            if (others.isNotEmpty()) { Log.i(TAG, "crawl stop: another app is showing (${others.first().pkg}), e.g. a picker"); return }
            if (mine.size <= 2) { Log.i(TAG, "crawl stop: almost nothing readable (native UI): use screenshots and keys"); return }
            val sig = mine.joinToString("|") { it.text + it.viewId }
            if (sig == last) { Log.i(TAG, "crawl stop: the page didn't change after the last press"); return }
            last = sig
            if (mine.any { DANGER_PAGE.containsMatchIn(it.text) }) { Log.i(TAG, "crawl stop: page mentions delete/erase/overwrite/format"); return }
            val cands = mine.filter { it.clickable && it.enabled && !NEVER.containsMatchIn(it.text) &&
                (FORWARD_IDS.containsMatchIn(it.viewId) || FORWARD_LABELS.matches(it.text)) }
            // Compose buttons often have the label on a child: also take labels whose parent is clickable.
            val labelOnly = mine.filter { !it.clickable && FORWARD_LABELS.matches(it.text) && !NEVER.containsMatchIn(it.text) }
            val pick = (cands + labelOnly).maxWithOrNull(compareBy({ it.bounds.bottom }, { it.bounds.right }))
            if (pick == null) {
                Log.i(TAG, "crawl stop: no forward button. Clickable: " + mine.filter { it.clickable }.joinToString { "${it.text.ifBlank { it.viewId }}${if (!it.enabled) "(disabled)" else ""}" })
                return
            }
            Log.i(TAG, "crawl press: ${pick.text.ifBlank { pick.viewId }}")
            if (pick.viewId.isNotBlank() && FORWARD_IDS.containsMatchIn(pick.viewId)) TapHelper.pressId(pick.viewId.substringAfter(pkg), pkg)
            else if (!TapHelper.press(Regex.escape(pick.text), exact = true, pkg = pkg, scroll = false))
                TapHelper.tapAt(pick.bounds.exactCenterX(), pick.bounds.exactCenterY())
        }
        Log.i(TAG, "crawl stop: 25 pages")
    }

    /**
     * In a folder picker already on screen: open the roots menu, choose the root matching [rootRegex]
     * (e.g. "RetroArch" for RetroArch's own documents provider), then "Use this folder". The Allow
     * that follows is pressed for [TapHelper.allowFolderGrantFor].
     */
    fun pickRoot(rootRegex: String, startsThere: Boolean = false): String? {
        if (!TapHelper.waitFor("Use this folder|Show roots", 15_000, PICKER)) return "the picker didn't open"
        Thread.sleep(800)
        // Only in the side menu: the card may also have a folder of the same name (Konkr test 61: the card's RetroArch/ was
        // pressed, "That wasn't RetroArch's folder"), so the main list is never used. Looked for 3 times with fresh reads.
        var found = false
        for (i in 1..3) {
            TapHelper.freshen()
            if (!TapHelper.press("Show roots", pkg = PICKER)) { if (i == 1 && !startsThere) return "couldn't open the picker's menu"; break }
            Thread.sleep(900)
            TapHelper.freshen()
            if (TapHelper.pressRoot(rootRegex, PICKER)) { found = true; break }
            MainScreen.input("keyevent 4") // close the menu, open it again
            Thread.sleep(900)
        }
        // Opened inside that root already (its start place was given): its own folder is what is shown.
        if (!found && !startsThere) return "couldn't find $rootRegex in the picker's menu"
        if (!found) Log.i(TAG, "pickRoot: $rootRegex not in the menu; the picker opened inside it, so its folder is used")
        Thread.sleep(1_500)
        if (!useFolder()) return "couldn't find \"Use this folder\""
        return null
    }

    /**
     * Screen on and past a swipe lock screen (not a PIN). Some handhelds turn the screen off within
     * seconds and ignore Golden Card's keep-awake (Konkr Pocket Block): with the screen off the tap
     * helper sees nothing, so every script and picker starts with this.
     */
    /**
     * 76y75: DuckStation's cover download froze on one game every time on the RG DDS ("Downloading cover for Final Fantasy VII..."
     * at 20/57, n=3; the same cover address answers at once from a PC). Waits while its "N/M" count moves; when the count hasn't
     * moved for 3 minutes (or after 10 minutes in all) it presses Cancel. The covers already fetched stay; the log names the game.
     */
    private fun coversWait(name: String, pkg: String, stuckMs: Long = 180_000, limitMs: Long = 600_000): String? {
        val open = "^Cancel$|specify the URLs|Downloading"
        val start = System.currentTimeMillis(); var last = ""; var lastGame = ""; var since = start
        while (true) {
            if (RunControl.stopRequested) return STOPPED
            TapHelper.freshen()
            if (!TapHelper.sees(open, pkg)) return null
            val texts = TapHelper.screen(pkg).map { it.text.trim() }
            // Progress: its "N/M" count, or the game named in its "Downloading cover for ..." line (76y75 review: NetherSX2 may show no count).
            val count = texts.firstOrNull { Regex("^\\d+ ?/ ?\\d+$").matches(it) }.orEmpty()
            val gameNow = texts.firstOrNull { it.startsWith("Downloading cover for") }.orEmpty()
            val now = System.currentTimeMillis()
            // Only a NEW count or a NEW game line is progress; a read that misses one of them is not (RG DDS 21 Dec: 10 minutes, not 3, twice).
            if (count.isNotEmpty() && count != last) { last = count; since = now }
            if (gameNow.isNotEmpty() && gameNow != lastGame) { lastGame = gameNow; since = now }
            if (now - since > stuckMs || now - start > limitMs) {
                // 76y75 review: no count ever shown, or still on the address page: the download never started. That is a failure, not a partial download.
                if ((last.isEmpty() && lastGame.isEmpty()) || TapHelper.sees("specify the URLs", pkg)) { TapHelper.press("^Cancel$", pkg = pkg); return "its cover download didn't start" }
                val game = lastGame.removePrefix("Downloading cover for").trim().trimEnd('.').ifEmpty { null } ?: "one game"
                if (!TapHelper.press("^Cancel$", pkg = pkg)) return "\"$open\" didn't close"
                Thread.sleep(1_500)
                // 76y75 review: a cancelled download is a failed step (no once-per-install mark), so the next run tries again.
                val got = Regex("\\d+ ?/ ?\\d+").find(last)?.value ?: "some covers"
                return "$COVERS_FROZE on $game after $got, so RGF Setup cancelled it (the covers it got are kept; Download Covers in $name fetches the rest)"
            }
            Thread.sleep(1_000)
        }
    }

    /** Told about things a script had to leave out, so they reach the log. */
    @Volatile var onNote: ((String, Boolean) -> Unit)? = null
    /** Asks Android to index a file the run put in Download, so its file picker lists it (set by MainViewModel). */
    @Volatile var indexFile: ((String) -> Unit)? = null

    /** [problem] false: worth knowing, but nothing went wrong. */
    private fun note(text: String, problem: Boolean = true) {
        lastNotes = lastNotes + text
        onNote?.invoke(text, problem)
    }

    /** [TapHelper.waitFor] in short stretches, so a stop by the user ends a long wait. */
    private fun waitFor(regex: String, timeoutMs: Long, pkg: String, mayBeLong: Boolean = true): Boolean {
        val start = System.currentTimeMillis()
        val end = start + timeoutMs
        // Long waits (downloads, imports, compiles; owner 27 Nov): alive while the app's progress text moves, so a slow
        // job isn't cut off; given up only once nothing has moved for 4 minutes (or after an hour in all).
        val long = mayBeLong && timeoutMs >= LONG_WAIT_MS
        var seen = if (long) progressText(pkg) else ""
        var moved = start
        lastWaitProgress = ""
        while (!RunControl.stopRequested) {
            val now = System.currentTimeMillis()
            if (!long && now >= end) return false
            if (long && (now - moved > minOf(STALL_MS, timeoutMs) || now - start > 60 * 60_000L)) {
                lastWaitProgress = seen
                return false
            }
            val left = if (long) 2_000L else minOf(end - now, 2_000L)
            if (TapHelper.waitFor(regex, left, pkg)) return true
            // Not there after 2 s: the next stretch reads afresh (Android 14+ can keep showing a cached page; RG557 test 57).
            TapHelper.freshen()
            closeUpdateBox(pkg)
            ownAnrWait() // 72u: RGF's own "isn't responding" box would hide the page being waited for
            if (long) {
                val p = progressText(pkg)
                if (p != seen) {
                    seen = p; moved = System.currentTimeMillis(); lastProgress = moved
                    if (p.isNotEmpty()) Log.i(TAG, "still moving: $p")
                }
            }
        }
        return false
    }

    /** Waits at least this long count as a job (download, import, compile) that may run past its time while it moves. */
    private const val LONG_WAIT_MS = 60_000L
    /** A job whose progress hasn't moved for this long has stalled (owner, 27 Nov: stop after 4 minutes). */
    internal const val STALL_MS = 4 * 60_000L
    /** The progress text a long wait last saw when it gave up ("Downloading… 83 / 115"), for the finish-by-hand line. */
    @Volatile internal var lastWaitProgress = ""

    /** The texts on the app's screen that hold a number (counts, percentages): they change while a job runs. */
    internal fun progressText(pkg: String): String = try {
        // A fresh read (Android 14+ node cache, Duo): a cached count would look frozen and trip the 4-minute rule.
        TapHelper.freshen()
        // 72s (RP6 72r 1): a clock ("8:37 AM") or a button label ("R1") is never progress.
        val screen = TapHelper.screen(pkg).map { it.text.trim() }.filter { t -> Build72cRules.progressWorthy(t) }.distinct().take(8).joinToString(" | ")
        // Build 72o: RPCSX's firmware compile can show nothing new on screen for ~10 minutes; its notification and its log's
        // compiled-module count are its progress.
        if (pkg == "com.armsx3") listOf(screen, Build75pRules.armsx3Progress(armsx3Log()).let { if (it.isEmpty()) "" else "log $it" }).filter { it.isNotEmpty() }.joinToString(" | ") // 75p
        else if (pkg != RPCSX) screen else listOf(screen, rpcsxNotification(), "modules " + Build72cRules.rpcsxCompiled(rpcsxLog())).filter { it.isNotEmpty() }.joinToString(" | ")
    } catch (_: Exception) { "" }

    /** Seconds since RPCSX.log last changed (newest of files/cache and cache), or a large number when unknown. */
    private fun rpcsxLogAgeMs(): Long = try {
        val base = "/sdcard/Android/data/$RPCSX"
        val t = String(ShizukuShell.run("f=\$(ls -t $base/files/cache/RPCSX.log $base/cache/RPCSX.log 2>/dev/null | head -1); [ -n \"\$f\" ] && stat -c %Y \"\$f\"").out).trim().toLongOrNull()
        if (t == null) Long.MAX_VALUE else System.currentTimeMillis() - t * 1000L
    } catch (_: Exception) { Long.MAX_VALUE }

    /**
     * "Update Available" over an app's own screen (Azahar, Vita3K): its OK only opens a web page, and it can pop up at
     * any moment, so it is closed wherever something isn't found. Set Up always installs the newest version it found.
     */
    private fun closeUpdateBox(pkg: String): Boolean = handleWindow(pkg)

    /**
     * Build 72 (BUILD72_SPEC 6): the one shared handler, called where a step can't find what it wants (and by the waits):
     * [WindowRules] decides; this presses (or sends Back for the Play wall and the "Open with" chooser) and logs one line.
     */
    private fun handleWindow(pkg: String): Boolean {
        val items = try { TapHelper.screen().map { WindowRules.Seen(it.text.trim(), it.pkg) } } catch (_: Exception) { return false }
        val act = WindowRules.decide(items, pkg) ?: return false
        val name = Build72cRules.appWord(pkg)
        if (act.button == null) MainScreen.input("keyevent 4")
        else if (!TapHelper.press(Regex.escape(act.button), exact = true, pkg = act.inPkg, scroll = false)) return false
        Thread.sleep(1_200)
        if (act.gone != null) {
            val end = System.currentTimeMillis() + act.waitGoneMs
            while (System.currentTimeMillis() < end && !RunControl.stopRequested) { TapHelper.freshen(); if (!TapHelper.sees(act.gone, act.inPkg)) break; Thread.sleep(1_000) }
        }
        // Build 72c C13 (Classic 72d: "ERROR pro: Google Play asks to buy it"): the Play wall is the user's licence step, an info
        // line with what to do, never an ERROR.
        note("$name: " + act.line + if (act.window == "Google Play wall") ". " + Build72cRules.playWallByHand(name) else "", problem = false)
        Log.i(TAG, "window handled: " + act.window + " over " + pkg)
        return true
    }

    // ---------------- 1.1 slice 1: a box in the way (BoxRules; PLAN_1.1_INTELLIGENT_SETUP.md section 3) ----------------

    /** Apps where the general box closer stays off (none; as [OLD_ROW_FINDER]). */
    private val BOX_OFF = emptySet<String>()
    /** The next steps of the running list: a box they name is the script's own business. */
    @Volatile private var ahead: List<Step> = emptyList()
    /** Set once a login is being typed: from then on nothing is read for a box, pressed or saved. */
    @Volatile private var secretTyped = false
    private var boxesThisStep = 0
    private var boxesThisApp = 0
    private val boxesPressed = mutableSetOf<String>()
    /** A box that was left alone, for the failure line. */
    @Volatile private var lastBoxLine: String? = null
    private var boxFiles = 0

    private fun resetBoxes() { boxesThisStep = 0; boxesThisApp = 0; boxesPressed.clear(); lastBoxLine = null; secretTyped = false; ahead = emptyList() }

    /** 23 Dec (OCR): why a screen-reading step stopped (plain words come from PlainWords for the "didn't appear" form). */
    private fun ocrMiss(regex: String): String = when {
        RunControl.stopRequested -> STOPPED
        !ScreenText.usable() -> "couldn't read its screen (${ScreenText.whyNot()})"
        else -> "\"$regex\" didn't appear".also { note("screen reader: \"$regex\" not found; it read: ${ScreenText.lastSeen.take(300)}", problem = false) }
    }

    /** The patterns the steps ahead look for. */
    private fun regexesOf(s: Step): List<String> = when (s) {
        is Step.WaitFor -> listOf(s.regex)
        is Step.IfShown -> listOf(s.regex)
        is Step.IfNotShown -> listOf(s.regex)
        is Step.Press -> listOf(if (s.exact) "^\\s*(?:${s.regex})\\s*$" else s.regex)
        is Step.Find -> listOf("^\\s*(?:${s.regex})\\s*$")
        is Step.PressFar -> listOf("^\\s*(?:${s.regex})\\s*$")
        is Step.PressLast -> listOf("^\\s*(?:${s.regex})\\s*$")
        else -> emptyList()
    }

    /**
     * Called only where a step is about to fail: is a box in the way that can safely be closed? True = it was closed, try the
     * step once more. A passing run never gets here (except an optional wait that ran out: [optional], where the steps ahead are
     * asked first). Never throws.
     */
    private fun boxCheck(pkg: String, optional: Boolean = false): Boolean = try { boxCheckNow(pkg, optional) } catch (e: Exception) { android.util.Log.w(TAG, "box: ${e.javaClass.simpleName}"); false }

    private fun boxCheckNow(pkg: String, optional: Boolean): Boolean {
        val offFile = lastPad?.cardRoot?.takeIf { it.isNotBlank() }?.let { java.io.File(it, "AutoSetup/no-box-closer.txt").exists() } == true
        val off = when { BoxRules.mode == BoxRules.Mode.OFF -> "switched off"; offFile -> "no-box-closer.txt"; pkg in BOX_OFF -> "this app"; else -> null }
        if (off != null) { Log.i(TAG, "box: off ($off)"); return false }
        if (RunControl.stopRequested || RunControl.skipScript || !TapHelper.isArmed || secretTyped || nextIsPicker) return false
        if (TapHelper.screen(PICKER).isNotEmpty()) return false
        // One Android window can lie over an app's own box (76y48, tablet and phone shapes on the virtual handheld): both are closed.
        val named = handleWindow(pkg)
        return boxUnder(pkg, optional) || named || (!optional && waitWhileBusy(pkg))
    }

    /**
     * 76y64 (NetherSX2, RG DDS: "Scanning '...' 37% 19/51" lay over the button a step wanted): the app is busy and its numbers move, so
     * it is waited for (up to 5 min, or 15 s without a move), then the step is tried once more. Only where a step is about to fail.
     */
    private fun waitWhileBusy(pkg: String): Boolean {
        fun read(): String? { TapHelper.freshen(); return BoxRules.progressOf(BoxRules.top(TapHelper.windows())?.takeIf { it.pkg == pkg }) }
        var last = read() ?: return false
        var moved = System.currentTimeMillis(); val began = moved; var moves = 0
        while (System.currentTimeMillis() - began < 300_000 && !RunControl.stopRequested && !RunControl.skipScript) {
            Thread.sleep(1_500)
            TapHelper.arm(5 * 60_000L)
            val t = read()
            if (t == null) {
                if (moves == 0) return false
                Thread.sleep(1_500)
                Log.i(TAG, "busy: $pkg was working for ${(System.currentTimeMillis() - began) / 1000} s, trying the step again")
                return true
            }
            if (t != last) { last = t; moves++; moved = System.currentTimeMillis() } else if (System.currentTimeMillis() - moved > 15_000) return false
        }
        return false
    }

    private fun boxUnder(pkg: String, optional: Boolean): Boolean {
        val m = MainScreen.size()
        fun look(): Pair<List<BoxRules.Win>, BoxRules.Verdict> { TapHelper.freshen(); val w = TapHelper.windows(); return w to BoxRules.classify(w, pkg, m.width, m.height) }
        val v1 = look().second
        if (v1.kind == BoxRules.Kind.NOT_A_BOX) { Log.i(TAG, "box: none (${v1.reason})"); return false }
        Thread.sleep(1_500)
        val (wins, v) = look()
        if (v.print != v1.print) { Log.i(TAG, "box: still changing"); return false }
        if (optional) BoxRules.scriptKnows(v.body.lines() + v.body + v.buttons, ahead.flatMap(::regexesOf))?.let { Log.i(TAG, "box: the script handles it ($it)"); return false }
        Log.i(TAG, "box: seen kind=${v.kind} title=\"${v.title}\" buttons=${v.buttons} over $pkg at ${trace.lastOrNull()}")
        val what = "\"${v.title}\" ${v.buttons}"
        val press = v.press
        val watch = BoxRules.mode == BoxRules.Mode.WATCH
        val full = boxesThisStep >= 2 || boxesThisApp >= 6 || v.print in boxesPressed
        val act = press != null && !watch && !full
        val file = boxFile(pkg, v, BoxRules.top(wins), if (act) press!!.text else null)
        if (!act) {
            Log.i(TAG, when { press == null -> "box: unknown, left alone (${v.reason})"; watch -> "box: watch only, would press \"${press.text}\""; else -> "box: limit" })
            // 76y52: an unknown page is in the log only; Results called Peanuts' own step page "a box in the way".
            if (press != null) lastBoxLine = what
            return false
        }
        boxesThisStep++; boxesThisApp++; boxesPressed += v.print
        TapHelper.tapAt((press!!.l + press.r) / 2f, (press.t + press.b) / 2f)
        Log.i(TAG, "box: pressed \"${press.text}\" (${v.kind})")
        var gone = false
        for (ms in listOf(1_200L, 1_500L)) { Thread.sleep(ms); if (look().second.print != v.print) { gone = true; break } }
        try { file?.appendText("\ngone: $gone\n") } catch (_: Exception) {}
        Log.i(TAG, if (gone) "box: gone" else "box: still there, left alone")
        if (gone) note("${Build72cRules.appWord(pkg)}: closed its ${v.kind.words} box (${press.text}) and carried on", problem = false) else lastBoxLine = what
        return gone
    }

    /** What the box was, in AutoSetup/popups on the card, written before anything is pressed. A sign-in leaves text only, and nothing once it types. */
    private fun boxFile(pkg: String, v: BoxRules.Verdict, w: BoxRules.Win?, pressed: String?): java.io.File? {
        val root = lastPad?.cardRoot.orEmpty()
        if (root.isBlank() || secretTyped || boxFiles >= 20) return null
        return try {
            val dir = java.io.File(root, "AutoSetup/popups").apply { mkdirs() }
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(60)?.forEach { it.delete() }
            val m = MainScreen.size()
            val stem = pkg + "-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
            fun hide(s: String) = Redact.text(s).replace(Regex("(?i)\\b[0-9a-f]{4}-[0-9a-f]{4}\\b"), "(card)")
            val f = java.io.File(dir, "$stem.txt")
            f.writeText(hide("$pkg\nmain screen ${m.width}x${m.height} ${m.dpi} dpi, mode ${BoxRules.mode}\nkind: ${v.kind} (${v.reason})\ntitle: ${v.title}\nbody: ${v.body.take(600)}\nbuttons: ${v.buttons}\npressing: ${pressed ?: "nothing"}\n" +
                trace.toList().takeLast(5).joinToString("\n") + "\n\n" + w?.els.orEmpty().take(80).joinToString("\n") {
                    "${it.cls.substringAfterLast('.')} | ${it.viewId} | ${it.text.take(120)} | ${it.l},${it.t},${it.r},${it.b} | ${listOfNotNull("press".takeIf { _ -> it.pressable }, "tick".takeIf { _ -> it.checkable }, "off".takeIf { _ -> !it.enabled }).joinToString(" ")}" }))
            boxFiles++
            if (!sensitiveNow) {
                val own = String(ShizukuShell.run("dumpsys window").out).lineSequence().any { it.contains("mCurrentFocus") && it.contains(" $pkg/") }
                // 23 Dec (owner): pictures only in test builds; release keeps the text note alone.
                if (own && com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS) MainScreen.screenshotTo(java.io.File(dir, "$stem.png"))
            }
            f
        } catch (_: Exception) { null }
    }

    /** Test hook ("boxtest:<package>"): the box check on the app in front, as a failing step would call it. */
    internal fun boxTest(pkg: String): Boolean { resetBoxes(); TapHelper.arm(60_000L); return boxCheck(pkg) }

    /** A step that just failed: once more if a box was in its way and is now closed. */
    private fun afterBox(pkg: String, again: () -> Boolean): Boolean = boxCheck(pkg) && again()

    /** Tries again while a page is still drawing or sliding in: a press that is too early finds nothing. */
    private fun retry(times: Int, gapMs: Long, act: () -> Boolean): Boolean {
        for (i in 1..times) { if (i > 1) { Thread.sleep(gapMs); TapHelper.freshen() }; if (act()) return true } // a fresh read before each retry (Android 14+ node cache)
        return false
    }

    private fun tick(regex: String, pkg: String?, done: String?): Boolean {
        val already = done?.let { Regex("^\\s*(?:" + it + ")\\s*$", RegexOption.IGNORE_CASE) }
        val re = Regex("^\\s*(?:" + regex + ")\\s*$", RegexOption.IGNORE_CASE)
        fun row() = TapHelper.screen(pkg).firstOrNull { re.matches(it.text) }
        fun attempt(): Boolean {
            if (already != null && TapHelper.screen(pkg).any { already.matches(it.text) }) return true
            val r = row() ?: return false
            if (r.checked == true) return true
            repeat(2) {
                if (!TapHelper.press(regex, exact = true, pkg = pkg, scroll = false)) return false
                Thread.sleep(350)
                if (row()?.checked != false) return true
            }
            return false
        }
        fun down(pages: Int): Int { // pages moved, or -1 once ticked
            for (moved in 0..pages) {
                if (attempt()) return -1
                if (moved == pages || !TapHelper.scrollForward(pkg)) return moved
                Thread.sleep(350)
            }
            return pages
        }
        if (down(6) < 0) return true
        TapHelper.scrollAllToStart(pkg, 60)
        Thread.sleep(500)
        val moved = down(60)
        if (moved < 0) return true
        if (moved > 0) return false // the whole list was seen
        repeat(45) {
            MainScreen.input("keyevent 20 20 20")
            Thread.sleep(250)
            if (attempt()) return true
        }
        return false
    }

    fun wakeScreen() {
        try { MainScreen.input("keyevent KEYCODE_WAKEUP"); ShizukuShell.run("wm dismiss-keyguard") } catch (_: Exception) {}
        Thread.sleep(400)
    }

    /**
     * Opens the app, runs the steps, closes the app. Returns null on success, or what went wrong. Null with
     * [lastSkipped] set = there was nothing to do, and the app wasn't opened.
     */
    /** Build 72b item 9: the package the last script opened, and the packages to leave running (parked apps). */
    @Volatile var lastOpened: String? = null
    @Volatile var keepOpen: Set<String> = emptySet()
    /** 75k: every package any path of this run started (monkey / am start -n), whether by a script or not; closed at the run end. */
    val launchedThisRun: MutableSet<String> = java.util.Collections.synchronizedSet(linkedSetOf())
    /** 72r: the apps this run's scripts opened (closed in the background before a heavy emulator). Cleared at the start of a run. */
    val openedThisRun: MutableSet<String> = java.util.Collections.synchronizedSet(linkedSetOf())

    fun run(script: Script, pad: Pad): String? {
        lastSkipped = ""
        lastScreen = ""
        lastNotes = emptyList()
        if (RunControl.stopRequested) return STOPPED
        if (!TapHelper.isOn) return "the tap helper is off"
        cardLabel = pad.cardLabel
        internalLabels = pad.internalLabels
        removableLabels = pad.removableLabels
        volumeLabels = pad.volumeLabels
        files = pad.files
        lastPad = pad
        freshBlackbox(script.packageName, pad.cardRoot)
        // Developer builds: /sdcard/Download/tap/<package>.txt replaces the built-in steps (no rebuild needed).
        val override = devScriptFile(script.packageName)?.let { f -> parse(f.readText()).also { Log.i(TAG, "Using ${f.path}") } }
        // A chosen emulator whose games folder is missing gets one (owner, 27 Nov): its setup then points it there as usual.
        try {
            RomFolders.ensureFor(script.packageName, pad.cardRoot).forEach { d ->
                note("folder ready: made " + d.absolutePath.removePrefix(pad.cardRoot).trimStart('/') + " for " + script.name.substringBefore(' ') + ": add games there", problem = false)
            }
        } catch (_: Exception) {}
        if (override == null) script.skip(pad)?.let { lastSkipped = it; return null }
        val steps = override ?: script.steps(pad)
        if (steps.isEmpty()) { lastSkipped = "nothing to do on this card"; return null }
        // 76o Duo (MEASURED n=1): Retroid Launcher is a home app; opened by RGF it hands the screen back to the default home
        // app, so "did it open" failed although its database write had worked. Write-only scripts never open their app.
        if (script.noOpen) { for (s in steps) if (s is Step.Do) s.act()?.let { return it }; return null }
        TapHelper.arm(5 * 60_000L)
        wakeScreen()
        if (pad.cardRoot.isNotBlank()) script.cardFolders.forEach { AppHome.dir(pad.cardRoot, it).mkdirs() }
        // Build 72b item 9 (RP6 low-memory kill): the app the last script opened is closed first, to free memory, unless
        // it is parked (a compile going on by itself) or is this one.
        Build72bRules.toClose(lastOpened, script.packageName, keepOpen + keepRunning + Build75rRules.KEEP_UNTIL_END)?.let { ShizukuShell.run("am force-stop $it") } // 72c: never an RPCSX compile
        lastOpened = script.packageName
        // 72r (RP6-72q 6: RGF killed by low memory as DuckStation opened, with PPSSPP/RPCSX/CL/iiSU/Eden still resident): before
        // a heavy emulator, every app this run opened is force-stopped, never a parked or compiling one, never one it didn't open.
        // 30 Dec (Retroid Pocket Flip, 4 GB: Android closed RGF Setup itself mid-run): also before every app when memory is short.
        if (script.packageName in Build72cRules.HEAVY_APPS || RecoveryRules.lowMemory(try { java.io.File("/proc/meminfo").readText() } catch (_: Exception) { "" })) for (p in Build72cRules.toFreeBefore(openedThisRun, script.packageName, keepOpen + keepRunning + Build75rRules.KEEP_UNTIL_END))
            ShizukuShell.run("am force-stop $p") // 72s (RP6 72r 3): force-stopped, not only killed in the background; never one the run didn't open
        openedThisRun += script.packageName
        TapHelper.allowFolderGrantFor = script.grantLabel
        // 72c: RPCSX still compiling its firmware (from an earlier run) is never force-stopped (the compile wouldn't resume).
        if (!(script.packageName == RPCSX && rpcsxNotification().isNotEmpty())) ShizukuShell.run("am force-stop ${script.packageName}")
        // A crash dialog left by an earlier app (Konkr test 61: Eden's, 13:23-13:28, over Daijishō's pickers) is closed first.
        if (!script.blind) closeCrashDialogs()
        // Saves a "skip notifications?" detour in first-run wizards (Android 13+; harmless elsewhere).
        ShizukuShell.run("pm grant ${script.packageName} android.permission.POST_NOTIFICATIONS")
        clearPermissionReview(script.packageName) // 74v (RP4 Pro): no "Choose what to allow ... to access" screen in front
        for (p in script.permissions) ShizukuShell.run("pm grant ${script.packageName} android.permission.$p")
        // Open it with its task cleared: force-stop leaves another app's screen (e.g. a file picker it
        // had opened) in its task, and a plain launch would bring that back instead of the app.
        val launcher = launcherOf(script.packageName)
        val r = if (launcher != null) MainScreen.start("--activity-clear-task -n $launcher")
            else ShizukuShell.run("monkey -p ${script.packageName} -c android.intent.category.LAUNCHER 1")
        if (!r.ok) return "couldn't open it"
        moveToMainScreen(script.packageName) // 72q (Thor 72o: Console Launcher's real page opened on screen 2, under AYN's panel)
        val opened = if (script.blind || script.pictureFirst) {
            // Native UI has nothing readable: check which window has focus instead.
            val end = System.currentTimeMillis() + 20_000
            var up = false
            while (!up && System.currentTimeMillis() < end) {
                up = String(ShizukuShell.run("dumpsys window").out).lines()
                    .any { it.contains("mCurrentFocus") && it.contains(script.packageName) }
                if (!up) Thread.sleep(500)
            }
            up
        } else TapHelper.waitForApp(script.packageName) || Build72cRules.stillFront({ String(ShizukuShell.run("dumpsys window").out).lines()
            .any { it.contains("mCurrentFocus") && it.contains(script.packageName) } }, { Thread.sleep(it) }) // native screen, nothing readable;
            // 1.0.1 (Odin 3 Portal run 2: Flycast had opened, but the Odin's game assistant panel had the focus at the one look)
        // 30 Dec (Retroid Pocket Flip, Android 11, Flycast): Android's full-screen hint had the focus: closed, then looked at again.
        val openedNow = opened || (whatIsInFront().contains("ImmersiveModeConfirmation") && run {
            for (i in 1..3) { TapHelper.freshen(); if (handleWindow(script.packageName)) break; Thread.sleep(1_000) }
            Thread.sleep(1_000)
            if (script.blind || script.pictureFirst) stillInFront(script.packageName) else TapHelper.waitForApp(script.packageName) || stillInFront(script.packageName)
        })
        if (!openedNow) { val front = whatIsInFront(); ShizukuShell.run("am force-stop ${script.packageName}"); return "it didn't open ($front is in front)" }
        blindPkg = if (script.blind) script.packageName else null
        runningPkg = script.packageName
        sensitiveNow = script.sensitive
        resetBoxes()
        trace.clear(); picksWanted.clear() // 72q: the folders this script picks, checked against its grants at the end
        pickerReached = false
        // Sign-ins: no step finishing for 60 s means it is stuck (RG557, 26 Nov: 6 minutes on one page). Give up on this app only.
        // 76y75: 150 s, above the 2-minute sign-in waits (RetroAchievements can take over a minute to answer; owner, RG DDS 21 Dec).
        val stallMs = if (script.name.endsWith("RetroAchievements")) 150_000L else 0L
        lastProgress = System.currentTimeMillis()
        val watch = if (stallMs <= 0) null else Thread {
            try {
                while (true) {
                    Thread.sleep(2_000)
                    if (System.currentTimeMillis() - lastProgress > stallMs) {
                        android.util.Log.w(TAG, "${script.name}: no step finished for ${stallMs / 1000} s, giving up on it")
                        RunControl.skipScript = true
                        // A step running inside the helper (a search that scrolls) doesn't see the flag: ending the helper ends it.
                        try { ShellTap.stop() } catch (_: Exception) {}
                        break
                    }
                }
            } catch (_: InterruptedException) {}
        }.apply { isDaemon = true; start() }
        lastParked = null
        val err0 = try { runSteps(steps, script.packageName) } catch (p: ParkSignal) {
            // A long job is running: leave it running in the background (Home, never force-stopped) and come back later.
            lastParked = Parked(script, pad, p.rest, p.done, p.what, progressText(script.packageName), System.currentTimeMillis(), lastNotes)
            PARKED
        } finally { watch?.interrupt(); blindPkg = null; sensitiveNow = false; runningPkg = null }
        if (err0 == PARKED && !RunControl.skipScript) {
            Log.i(TAG, "${script.name}: its ${lastParked?.what} goes on in the background (${lastParked?.progress})")
            MainScreen.input("keyevent 3"); Thread.sleep(1_000)
            return PARKED
        }
        val stalled = RunControl.skipScript
        RunControl.skipScript = false
        // 31 Dec: stopped on a page it doesn't know that asks for the games folder: given here, and the next try goes on from there.
        if (err0 != null && err0 != STOPPED && err0 != RERUN && !stalled && !script.sensitive && !script.blind) try { folderPage(script, pad, steps) } catch (e: Exception) { android.util.Log.w(TAG, "${script.name}: reading its page failed", e) }
        val err = (if (!stalled) err0 else {
            ShizukuShell.run("am force-stop ${script.packageName}")
            if (stallMs > 0) "it stopped moving for over ${stallMs / 1000} s, so it was skipped" else "its file picker was still busy after ${RecoveryRules.PICKER_GIVE_UP_MS / 60_000} minutes"
        }) ?.let { if (it == STOPPED || it == RERUN || lastBoxLine == null) it else "$it; a box was in the way: $lastBoxLine" }
            ?: pickGrantProblem(script.packageName) // 72q (Thor 72o): the folder the app really holds, never the one meant
        if (err != null && err != STOPPED && err != RERUN && !script.sensitive) {
            // What the app showed when it stopped (before it is closed), for the log a tester sends back.
            lastScreen = try {
                TapHelper.screen(script.packageName).map { it.text.trim() }.filter { it.isNotEmpty() }.distinct().take(40).joinToString(" | ")
            } catch (_: Exception) { "" }
            TapHelper.dumpToLog(script.packageName)
            blackBox(script, pad, err)
        }
        if (err == null) okTrace(script, pad)
        // Left with Home first: some apps only save what was set when they go to the background (Azahar, Cemu).
        if (err == null) { MainScreen.input("keyevent 3"); Thread.sleep(1_500) }
        if (script.packageName !in keepRunning) ShizukuShell.run("am force-stop ${script.packageName}") // 72c: RPCSX compiling: left running
        return err
    }

    /** What the running script did, for the black box. */
    private val trace = java.util.Collections.synchronizedList(mutableListOf<String>())
    private fun traceStep(s: Step) {
        val text = when (s) {
            is Step.SetText -> "SetText ${s.idSuffix}"
            is Step.FillRaLogin -> "FillRaLogin"
            is Step.TypeText -> "TypeText"
            is Step.IfShown -> "IfShown ${s.regex}"
            is Step.IfNotShown -> "IfNotShown ${s.regex}"
            is Step.IfButtonBelow -> "IfButtonBelow ${s.heading}"
            is Step.Do -> "Do"
            is Step.PickFolder, is Step.PickFile, is Step.PickDownload -> s.javaClass.simpleName
            is Step.Try -> "Try"
            is Step.IfNoGrant -> "IfNoGrant ${s.system}"
            is Step.When -> "When ${s.what}"
            else -> s.toString().take(110)
        }
        trace += java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date()) + " " + text
        if (trace.size > 120) trace.removeAt(0)
    }

    /** Firmware scripts whose steps are kept even when they pass (fix 18). */
    private val KEEP_OK_TRACE = setOf("org.vita3k.emulator", "aenu.aps3e", "com.armsx3")

    /**
     * Run 69 (fix 18): a firmware script that ends without an error keeps its steps (no picture) in
     * AutoSetup/blackbox/<package>.ok.txt, so a "done" can be looked at afterwards. Card ids are hidden as in [blackBox].
     */
    private fun okTrace(script: Script, pad: Pad) {
        // Build 72n (Rotate 72m: no Cocoon file after Set Up): every app a run opens leaves this run's trace, also when it passed.
        if (pad.cardRoot.isBlank() || script.sensitive) return
        try {
            val dir = java.io.File(pad.cardRoot, "AutoSetup/blackbox").apply { mkdirs() }
            val m = MainScreen.size()
            java.io.File(dir, script.packageName + ".ok.txt").writeText(
                "${script.name}: ended without an error\nwritten " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()) + "\nmain screen ${m.width}x${m.height} ${m.dpi} dpi, screens ${MainScreen.count()}\n" +
                    (trace.toList().joinToString("\n") + "\n").replace(Regex("(?i)\\b[0-9a-f]{4}-[0-9a-f]{4}\\b"), "(card)"))
        } catch (_: Exception) {}
    }

    /**
     * Build 72n (Rotate 72m: older runs' files were still in the folder after Set Up): at a Set Up run's start every file in
     * AutoSetup/blackbox moves into AutoSetup/blackbox/previous (which first loses the run before that), so the folder holds only
     * this run's files.
     */
    fun newBlackboxRun(cardRoot: String) {
        boxFiles = 0
        if (cardRoot.isBlank()) return
        Build72cRules.rotateBlackbox(java.io.File(cardRoot, "AutoSetup/blackbox"))
    }

    /** Build 72l/72m: packages whose old blackbox files were cleared this Set Up run (cleared by the run's start). */
    val blackboxThisRun: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /**
     * Build 72m (Rotate 72l: Cocoon's blackbox was still the 72j file): the first time a Set Up run opens an app, its blackbox
     * files from earlier runs are removed, so whatever is there afterwards is this run's.
     */
    private fun freshBlackbox(pkg: String, cardRoot: String) {
        if (cardRoot.isBlank() || !blackboxThisRun.add(pkg)) return
        try {
            val dir = java.io.File(cardRoot, "AutoSetup/blackbox")
            for (end in listOf(".txt", ".png", ".ok.txt")) java.io.File(dir, pkg + end).delete()
        } catch (_: Exception) {}
    }

    /** A stopped script's steps and a picture of the main screen, in AutoSetup/blackbox on the card (never for a sign-in). */
    private fun blackBox(script: Script, pad: Pad, err: String) {
        if (pad.cardRoot.isBlank()) return
        try {
            val dir = java.io.File(pad.cardRoot, "AutoSetup/blackbox").apply { mkdirs() }
            val m = MainScreen.size()
            java.io.File(dir, script.packageName + ".txt").writeText(
                "${script.name}: $err\nwritten " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()) + "\nmain screen ${m.width}x${m.height} ${m.dpi} dpi, screens ${MainScreen.count()}, keys go to screen ${keysTo()}\n" +
                    (trace.toList().joinToString("\n") + "\non screen: " + lastScreen + "\n").replace(Regex("(?i)\\b[0-9a-f]{4}-[0-9a-f]{4}\\b"), "(card)"))
            // Build 72c P10b: an old picture from an earlier run is never left to look like this run's (RP6 72d: a 72c image).
            java.io.File(dir, script.packageName + ".png").delete()
            // Only of the app itself: a folder picker or Android's own windows may show private names.
            val ownWindow = String(ShizukuShell.run("dumpsys window").out).lineSequence()
                .any { it.contains("mCurrentFocus") && it.contains(" " + script.packageName + "/") }
            // 72s (RP6 72r 3: RGF killed by low memory): the PNG bytes go straight to the file, no Bitmap decoded and re-encoded.
            if (ownWindow && com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS && TapHelper.screen(PICKER).isEmpty()) MainScreen.screenshotTo(java.io.File(dir, script.packageName + ".png"))
        } catch (_: Exception) {}
        closeLeftoverPicker()
    }

    /**
     * Build 72c P10b (RP6 72d: an unanswered "Allow redream to access files in dreamcast?" was left on the handheld): when a
     * script gives up with Android's folder picker or its Allow box still open, CANCEL (else Back) closes it. Never ALLOW here.
     */
    private fun closeLeftoverPicker() {
        try {
            for (i in 1..3) {
                val open = TapHelper.screen().filter { it.pkg.contains("documentsui") }
                if (open.isEmpty()) return
                val pkg = open.first().pkg
                if (!TapHelper.press("^Cancel$", exact = true, pkg = pkg, scroll = false)) MainScreen.input("keyevent 4")
                Log.i(TAG, "closed a picker left open by a stopped script")
                Thread.sleep(800)
            }
        } catch (_: Exception) {}
    }

    /** When the last step started: a script that stops moving is given up (see [run]). */
    @Volatile private var lastProgress = 0L

    /**
     * Apps that keep the old way of looking down a list (finger swipes, no top first, a fixed number of swipes) for Seek, Find
     * and Top: the switch back if the row finder ever does worse in one app. Also read from the card's
     * AutoSetup/old-row-finder.txt (one package per line), so a tester can switch it off without a new build.
     */
    private val OLD_ROW_FINDER = emptySet<String>()
    private fun oldFinder(pkg: String): Boolean = pkg in OLD_ROW_FINDER || try {
        java.io.File(lastPad?.cardRoot.orEmpty(), "AutoSetup/old-row-finder.txt").takeIf { it.isFile }?.readLines()?.any { it.trim() == pkg } == true
    } catch (_: Exception) { false }

    /**
     * The row finder (test 31): brings a row matching [re] (case ignored) into view in [pkg]'s page.
     * 1. Reads the screen first: a row already showing costs no movement and no wait.
     * 2. Goes to the true top (only lists that scroll up and down: a sideways tab pager is never moved, which once flipped
     *    NetherSX2's settings to its General tab), because pages can open where they were left.
     * 3. Pages down with the list's own scroll action (nothing flings past a row; a row cut by the edge shows on both pages),
     *    or, for a list without one, a finger swipe; a found row cut by the edge is brought fully into view.
     * 4. Stops at the real end of the list: when the list says it can't go further, or nothing new appeared.
     * At most [maxPages] moves. True if the row is on screen.
     */
    /** Row finder lines: the log, and in developer builds Download/tap/rowfinder.log too (the Duo's log keeps only errors, 27 Nov). */
    private fun finderLog(m: String) {
        Log.i(TAG, m)
        if (devOn) try {
            val d = java.io.File("/sdcard/Download/tap").apply { mkdirs() }
            java.io.File(d, "rowfinder.log").appendText(java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date()) + " " + m + "\n")
        } catch (_: Exception) {}
    }

    /**
     * 76x7e (Odin 3 Portal 7 Dec: Xendroid's folder browser lists "Xbox360" near the top, capitals first, and its Compose list
     * ignored the jump to the top, so the row finder started part-way down and missed it). Second try after [findRow]: finger
     * swipes back up until the list stops moving (its real top), then finger swipes down to its end. Names match with case
     * ignored, so this works for lists sorted capitals-first and for A-Z lists alike. True if the row is on screen.
     */
    private fun findRowByFingerFromTop(re: String, pkg: String, maxSwipes: Int): Boolean {
        var sig = TapHelper.settle(pkg, 900)
        for (i in 0 until maxSwipes) {
            if (RunControl.stopRequested) return false
            TapHelper.swipeDown(pkg)
            val now = TapHelper.settle(pkg, 1_200)
            if (TapHelper.sees(re, pkg)) { TapHelper.showFully(re, pkg); finderLog("row finder (from the top by finger): $re found going up"); return true }
            if (now == sig) break
            sig = now
        }
        for (i in 0 until maxSwipes) {
            if (RunControl.stopRequested) return false
            if (TapHelper.sees(re, pkg)) { TapHelper.showFully(re, pkg); finderLog("row finder (from the top by finger): $re found after $i swipe(s)"); return true }
            TapHelper.swipeUp(pkg)
            val now = TapHelper.settle(pkg, 1_200)
            if (now == sig && !TapHelper.sees(re, pkg)) break
            sig = now
        }
        return TapHelper.sees(re, pkg).also { if (!it) finderLog("row finder (from the top by finger): $re not in the list") }
    }

    private fun findRow(re: String, pkg: String, maxPages: Int): Boolean {
        val t0 = System.currentTimeMillis()
        fun took() = "" + (System.currentTimeMillis() - t0) / 100 / 10.0 + " s"
        if (TapHelper.sees(re, pkg)) { finderLog("row finder: $re already on screen, no movement"); return true }
        TapHelper.scrollAllToStart(pkg, 40)
        var sig = TapHelper.settle(pkg, 900)
        if (TapHelper.sees(re, pkg)) { TapHelper.showFully(re, pkg); finderLog("row finder: $re found at the top (" + took() + ")"); return true }
        var pages = 0
        var swipes = 0
        var bySwipe = false
        var end = "the most it may move"
        while (pages + swipes < maxPages) {
            if (RunControl.stopRequested) return false
            val r = if (bySwipe) -1 else TapHelper.pageDown(pkg)
            if (r == 0) {
                // The list says this is its end. Only a page that hasn't moved at all gets one finger swipe, in case the list
                // that answered isn't the one that holds the rows.
                // Run 69 (fix 6): Dolphin's Graphics Settings list says it has ended while GPU Driver (row 12 of 12) is still
                // under the screen edge. A list's "end" is only believed once a finger swipe shows nothing new: from here on
                // it goes by finger, and the swipe loop below stops when a swipe changes nothing.
                if (bySwipe) { end = "the end of the list"; break }
                bySwipe = true
                continue
            }
            if (r > 0) pages++ else { TapHelper.swipeUp(pkg); swipes++ }
            var now = TapHelper.settle(pkg, 1_200)
            // Compose lists start their animated scroll a moment later (Xendroid, RG557): look again before calling it the end.
            if (now == sig) { Thread.sleep(500); now = TapHelper.settle(pkg, 1_200) }
            if (TapHelper.sees(re, pkg)) {
                TapHelper.showFully(re, pkg)
                finderLog("row finder: $re found after $pages page(s) and $swipes swipe(s) (" + took() + ")")
                return true
            }
            if (now == sig && r > 0) {
                // The list took its scroll action but didn't move (Xendroid's folder browser, Compose, RG557): try a finger once,
                // and if that moves it, go on by finger.
                TapHelper.swipeUp(pkg); swipes++
                now = TapHelper.settle(pkg, 1_200)
                if (now != sig) bySwipe = true
                if (TapHelper.sees(re, pkg)) {
                    TapHelper.showFully(re, pkg)
                    finderLog("row finder: $re found after $pages page(s) and $swipes swipe(s) (" + took() + ")")
                    return true
                }
            }
            if (now == sig) { end = "the end of the list (nothing new appeared)"; break }
            sig = now
        }
        finderLog("row finder: $re not found: stopped at $end after $pages page(s) and $swipes swipe(s) (" + took() + ")")
        return TapHelper.sees(re, pkg)
    }

    /**
     * After a folder pick: waits for [next] in 5 s rounds (up to 25 s), answering Android's "Allow … to access files" box again
     * if it is still up (ES-DE on the RG557: the first answer was logged but the box stayed).
     */
    /** Taps the centre of the item labelled [regex] like a finger (ES-DE's buttons answer an accessibility click twice). */
    /**
     * Build 72b item 16 (maps/org.es_de.frontend/ESDE_CRAWL_3.5.0-65_rotate.md page 4): ES-DE's pages slide in; a tap made
     * while the Games (ROMs) page still moved opened nothing on the Rotate. The label is tapped (never clicked by
     * accessibility: two pickers on the RG557) up to 3 times, each followed by up to 6 s for the picker.
     */
    private fun tapUntilPicker(regex: String, pkg: String): String? {
        for (i in 1..3) {
            if (RunControl.stopRequested) return STOPPED
            Thread.sleep(if (i == 1) 1_200L else 1_500L)
            if (TapHelper.sees("Use this folder|Show roots", PICKER)) return null
            tapLabel(regex, pkg)?.let { if (i == 3) return it }
            if (TapHelper.waitFor("Use this folder|Show roots", 6_000, PICKER)) return null
            note("ES-DE: its picker didn't open on tap $i, tapping again", problem = false)
        }
        return NO_PICKER
    }

    private fun tapLabel(regex: String, pkg: String): String? = tapLabelOnce(regex, pkg)?.let { if (boxCheck(pkg)) tapLabelOnce(regex, pkg) else it }
    private fun tapLabelOnce(regex: String, pkg: String): String? {
        TapHelper.freshen() // 75x: a no-op below Android 14; there the tap used the old tree's spot
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val hit = TapHelper.screen(pkg).firstOrNull { re.containsMatchIn(it.text) } ?: return "couldn't find \"$regex\""
        TapHelper.tapAt(hit.bounds.exactCenterX(), hit.bounds.exactCenterY())
        Log.i(TAG, "tapped \"${hit.text}\"")
        return null
    }

    /**
     * 76y51: a login row that is not a text box until it is pressed (Joey64 0.2.16). Press the row under [label], wait for a text box
     * with the focus, fill it, close the keyboard. Up to 3 tries. Never logs what is typed. [other]: the value that must not be overwritten.
     */
    private fun fillRow(label: String, value: String, other: String, pkg: String): Boolean {
        for (attempt in 1..3) {
            if (RunControl.stopRequested) return false
            TapHelper.freshen()
            val row = TapHelper.rowOf(label, pkg)
            android.util.Log.i(TAG, "login row \"$label\": ${row?.toShortString() ?: "not found"} (try $attempt)")
            if (row == null) { TapHelper.closeKeyboard(); Thread.sleep(700); continue }
            TapHelper.tapAt(row.exactCenterX(), row.exactCenterY())
            val end = System.currentTimeMillis() + 4_000
            while (System.currentTimeMillis() < end) {
                Thread.sleep(500); TapHelper.freshen()
                if (TapHelper.setFocusedText(value, other, pkg)) { Thread.sleep(400); TapHelper.closeKeyboard(); Thread.sleep(600); return true }
            }
            TapHelper.closeKeyboard(); Thread.sleep(500)
        }
        return false
    }

    private fun allowedThen(next: String, pkg: String): String? {
        for (i in 1..6) {
            if (RunControl.stopRequested) return STOPPED
            moveToMainScreen(pkg, if (i == 1) 3_000 else 0) // 72r (Thor-72q 3): Console Launcher only; others return at once
            if (TapHelper.sees(next, pkg)) return null
            // Android's "Allow … to access files in …?" box: let it settle, then ALLOW, as by hand (worked in 1 s on the RG557).
            val box = TapHelper.screen().firstOrNull { it.pkg.contains("documentsui") && Regex("(?i)^\\s*allow\\s*$").matches(it.text) }
            if (box != null) {
                Thread.sleep(1_200)
                if (!TapHelper.pressId("android:id/button1", box.pkg)) TapHelper.press("Allow", exact = true, pkg = box.pkg, scroll = false)
                Log.i(TAG, "pressed Allow for the folder")
            }
            if (waitFor(next, 5_000, pkg)) return null
        }
        return "\"$next\" didn't appear"
    }

    /** When an IfShown last matched (a page's title read): the reads right after it may come before the page has settled. */
    @Volatile private var pageMatchedAt = 0L

    /**
     * Build 72l engine rule (Cocoon 3.12, Rotate 72j: "Data folder" matched at .711, "No folder chosen yet" read 100 ms later
     * while the page was still sliding in, so the branch was skipped): a branch decision (IfShown / IfNotShown) whose text isn't
     * there, read within [Build72cRules.BRANCH_SETTLE_MS] of a page match, is read again (fresh reads) until that time has passed.
     */
    private fun settledSees(regex: String, pkg: String?): Boolean {
        TapHelper.freshen() // 72q: a branch decision is a fresh read on every Android version (RG557 72o, Android 14)
        if (TapHelper.sees(regex, pkg)) return true
        var left = Build72cRules.branchSettleLeft(pageMatchedAt, System.currentTimeMillis())
        while (left > 0 && !RunControl.stopRequested) {
            Thread.sleep(minOf(300L, left))
            TapHelper.freshen()
            if (TapHelper.sees(regex, pkg)) { Log.i(TAG, "branch text \"$regex\" showed once its page settled"); return true }
            left = Build72cRules.branchSettleLeft(pageMatchedAt, System.currentTimeMillis())
        }
        return false
    }

    private fun runSteps(steps: List<Step>, pkg: String): String? {
        // The step after a nested list's last step is the outer list's next one: its look-ahead is passed down.
        val outer = nextIsPicker
        try {
            for ((i, s) in steps.withIndex()) {
                nextIsPicker = if (i == steps.lastIndex) outer else opensPickerNext(steps, i)
                ahead = steps.subList(i + 1, minOf(steps.size, i + 5)); boxesThisStep = 0; lastBoxLine = null
                try { runStep(s, pkg)?.let { return if (it == NEXT) null else it } }
                catch (p: ParkSignal) { throw ParkSignal(p.done, p.what, p.rest + steps.drop(i + 1)) }
            }
        } finally { nextIsPicker = outer }
        return if (TapHelper.isOn) null else HELPER_GONE
    }

    /** Set while the step being run is followed by a picker step (review finding 7): its press is never tapped twice. */
    @Volatile private var nextIsPicker = false

    private fun isPickerStep(s: Step?) = s is Step.PickFolder || s is Step.PickRomFolder || s is Step.PickFile || s is Step.PickDownload

    /** True when step [i] is followed by a picker step, directly or after a pause (pure; unit-tested). */
    internal fun opensPickerNext(steps: List<Step>, i: Int): Boolean {
        return PickRules.pickerNext(steps.subList(i, minOf(steps.size, i + 3)).map { if (isPickerStep(it)) "picker" else if (it is Step.Pause) "pause" else "" }, 0)
    }

    /** [runStep]'s "go on" when a step returned early (no error). */
    private const val NEXT = "\u0000next"

    /** One step: null = go on, else what went wrong. */
    private fun runStep(s: Step, pkg: String): String? {
        run {
            lastProgress = System.currentTimeMillis()
            if (RunControl.stopRequested) return STOPPED
            // Without it every screen reads as empty, and waits for something to go away would pass.
            if (!TapHelper.isOn) return HELPER_GONE
            TapHelper.arm(5 * 60_000L) // long waits (firmware installs) must not outlast the arm
            // 72r (Thor-72q 3): Console Launcher's second-screen copy takes focus again after the picker: moved back before
            // each wait or branch (waited for right after a picker step), not only at launch.
            if (pkg in Build72cRules.MOVE_TO_MAIN_SCREEN && (s is Step.WaitFor || s is Step.IfShown || s is Step.IfNotShown))
                moveToMainScreen(pkg, if (afterPicker) 3_000 else 0)
            afterPicker = isPickerStep(s) || s is Step.PickRomFolder
            // The screen may have gone off since the last step (some handhelds sleep after 60 s and
            // ignore keep-awake); with it off the tap helper sees nothing.
            if (!TapHelper.screenOn()) wakeScreen()
            if (!sensitiveNow) traceStep(s)
            when (s) {
                is Step.Press -> if (!retry(if (s.optional) 1 else 4, 900) { pressVerified(s.regex, s.exact, s.inPkg ?: pkg, s.scroll) || (closeUpdateBox(pkg) && pressVerified(s.regex, s.exact, s.inPkg ?: pkg, s.scroll)) } && !s.optional && !afterBox(pkg) { pressVerified(s.regex, s.exact, s.inPkg ?: pkg, s.scroll) }) return "couldn't find \"${s.regex}\""
                is Step.PressId -> if (!retry(8, 700) { TapHelper.pressId(s.idSuffix, pkg) } && !afterBox(pkg) { TapHelper.pressId(s.idSuffix, pkg) }) return "couldn't find button \"${s.idSuffix}\""
                is Step.Pause -> Thread.sleep(s.ms)
                is Step.Dump -> if (!sensitiveNow) TapHelper.dumpToLog(pkg)
                is Step.ClearPasswordPopup -> clearPasswordPopup()?.let { note(it, problem = false) } // 76w2: info, not an ERROR
                is Step.SwipeUp -> TapHelper.swipeUp(pkg)
                is Step.PickDownload -> pickDownload(s.name)?.let { return it }
                is Step.PickRomFolder -> {
                    val card = lastPad?.cardRoot.orEmpty()
                    val dir = RomFolders.find(card, s.system) ?: return "no folder for ${s.system} on the card or internal storage"
                    pickFolder(RomFolders.relPath(dir), root = RomFolders.rootOf(dir))?.let { return it }
                }
                is Step.PressIdAnywhere -> if (!TapHelper.pressId(s.idSuffix, pkg) && !TapHelper.clickIdAnywhere(s.idSuffix, pkg)) return "couldn't find button \"${s.idSuffix}\""
                is Step.PressLast -> if (!retry(6, 700) { TapHelper.pressLast(s.regex, pkg) } && !afterBox(pkg) { TapHelper.pressLast(s.regex, pkg) }) return "couldn't find \"${s.regex}\""
                is Step.PressFar -> {
                    fun go(times: Int) = (1..times).any { i -> if (i > 1) Thread.sleep(800); TapHelper.press(s.regex, exact = true, pkg = pkg) }
                    var ok = go(if (s.onward) 2 else s.tries)
                    if (!ok && s.onward) {
                        TapHelper.scrollAllToStart(pkg, strips = true) // a strip of names (Daijisho's platforms) is what it walks
                        Thread.sleep(600)
                        ok = go(s.tries)
                    }
                    if (!ok) return "couldn't find \"${s.regex}\""
                }
                is Step.Tick -> if (!tick(s.regex, pkg, s.done)) note("${s.what} wasn't in the list, so it was left out")
                is Step.Do -> s.act()?.let { return it }
                is Step.When -> if (s.test()) runSteps(s.then, pkg)?.let { return it }
                is Step.ScrollToStart -> { TapHelper.scrollAllToStart(pkg); if (oldFinder(pkg)) Thread.sleep(600) else TapHelper.settle(pkg, 900) }
                is Step.Top -> if (oldFinder(pkg)) {
                    if (!TapHelper.sees(s.regex, pkg)) { TapHelper.scrollAllToStart(pkg); Thread.sleep(600) }
                    var n = 0
                    while (!TapHelper.sees(s.regex, pkg) && n < s.maxSwipes && !RunControl.stopRequested) { TapHelper.swipeDown(pkg); n++ }
                    if (RunControl.stopRequested) return STOPPED
                    if (!TapHelper.sees(s.regex, pkg)) return "couldn't get back to the top of the page"
                    Log.i(TAG, "top of the page after $n swipe(s)")
                } else {
                    // Read first; then the true top with the lists' own action (up-and-down lists only); a finger only if that wasn't enough.
                    val t0 = System.currentTimeMillis()
                    var n = 0
                    if (!TapHelper.sees(s.regex, pkg)) {
                        TapHelper.scrollAllToStart(pkg, 40)
                        var sig = TapHelper.settle(pkg, 900)
                        while (!TapHelper.sees(s.regex, pkg) && n < s.maxSwipes && !RunControl.stopRequested) {
                            TapHelper.swipeDown(pkg); n++
                            val now = TapHelper.settle(pkg, 1_000)
                            if (now == sig) break // nothing moved: this is the top
                            sig = now
                        }
                    }
                    if (RunControl.stopRequested) return STOPPED
                    if (!TapHelper.sees(s.regex, pkg)) { finderLog("row finder: top of the page not found (${s.regex}) after $n swipe(s)"); return "couldn't get back to the top of the page" }
                    finderLog("row finder: top of the page (${s.regex}) after $n swipe(s), " + (System.currentTimeMillis() - t0) + " ms")
                }
                is Step.SwitchIs -> {
                    // The preference switch has no label and isn't clickable, so screen() leaves it out: read it from its row.
                    fun state(): Boolean? = when (TapHelper.switchState(s.title, pkg)) { "on" -> true; "off" -> false; else -> null }
                    Thread.sleep(800)
                    if (state() != s.on) {
                        TapHelper.setSwitch(s.title, s.on, pkg)
                        Thread.sleep(1_200)
                        val now = state()
                        val was = if (now == null) "not found" else if (now) "on" else "off"
                        if (now != s.on) return "\"${s.title}\" is still $was after switching it ${if (s.on) "on" else "off"} twice"
                    }
                    Log.i(TAG, "\"${s.title}\" is ${if (s.on) "on" else "off"} (read back)")
                }
                is Step.SetText -> { if (!TapHelper.setTextById(s.idSuffix, s.text, pkg)) return "couldn't find the text box"; Thread.sleep(500) }
                is Step.SetSwitch -> {
                    val ok = retry(3, 700) { TapHelper.setSwitch(s.title, s.on, pkg) || (s.absentOk && !TapHelper.sees("^ *" + Regex.escape(s.title) + " *$", pkg)) }
                    if (!ok) note("couldn't switch \"${s.title}\" ${if (s.on) "on" else "off"} in $pkg, set it by hand")
                    Thread.sleep(600)
                }
                is Step.Seek -> if (!oldFinder(pkg)) {
                    // Read first. Only a page with nothing drawn yet is waited for; a row that is simply further down isn't.
                    val seen = TapHelper.sees(s.regex, pkg) || (TapHelper.screen(pkg).isEmpty() && waitFor(s.regex, 3_000, pkg)) ||
                        findRow(s.regex, pkg, s.maxSwipes)
                    if (!seen) return if (RunControl.stopRequested) STOPPED else s.why
                } else {
                    var seen = waitFor(s.regex, 3_000, pkg)
                    var n = 0
                    while (!seen && n < s.maxSwipes && !RunControl.stopRequested) {
                        TapHelper.swipeUp(pkg)
                        n++
                        seen = TapHelper.sees(s.regex, pkg)
                    }
                    if (!seen) return if (RunControl.stopRequested) STOPPED else s.why
                }
                is Step.PressTab -> if (!TapHelper.pressTab(s.label, pkg) && !afterBox(pkg) { TapHelper.pressTab(s.label, pkg) }) return "couldn't find the \"${s.label}\" tab"
                is Step.FillRaLogin -> {
                    secretTyped = true // nothing is read for a box or saved from here on
                    val (u, p) = raCredentials?.invoke() ?: return "not signed in to RetroAchievements in RGF Setup"
                    TapHelper.hideKeyboard(true) // on small screens it covers the password box
                    try { run fill@{
                        clearPasswordPopup()
                        if (!TapHelper.setTextById(s.userId, u, pkg) && !(clearPasswordPopup() != null && TapHelper.setTextById(s.userId, u, pkg))) {
                            // 76y51: rows that turn into text boxes only when pressed (Joey64 0.2.16): both are filled that way.
                            if (!s.userId.startsWith("box#") || !fillRow("username$", u, "\u0000", pkg)) return "couldn't find the username box"
                            if (!fillRow("password$", p, u, pkg)) return "couldn't find the password box"
                            return@fill
                        }
                        clearPasswordPopup() // focusing the box can bring up "Use saved password?"
                        Thread.sleep(300)
                        TapHelper.hideKeyboard(true) // without the accessibility service it only closes, so close it after each box
                        // 76y38 (owner 12 Dec, Joey64): numbered boxes. In landscape the full-screen keyboard keeps the second box out of
                        // reach, so close the keyboard and press D-pad down from the username box; the password box gets the focus.
                        var viaPad = false
                        // 76y53 (PokeDaisy on the RG DDS): the keys below moved the focus to the page's Back arrow and pressed it. A password box that
                        // is there to be filled, or a row that opens as one, is filled directly; the keys are only for pages where neither works.
                        if (s.passId.startsWith("box#")) viaPad = TapHelper.setTextById(s.passId, p, pkg) || fillRow("password$", p, u, pkg)
                        if (!viaPad && s.passId.startsWith("box#")) {
                            TapHelper.closeKeyboard(); Thread.sleep(500)
                            TapHelper.setTextById(s.userId, u, pkg) // focus back on the username box (same text)
                            TapHelper.closeKeyboard(); Thread.sleep(500)
                            // Owner: "push down on the dpad then press a to get the keyboard to pop up again". Down once, then open the box.
                            MainScreen.input("keyevent KEYCODE_DPAD_DOWN"); Thread.sleep(900)
                            viaPad = TapHelper.setFocusedText(p, u, pkg)
                            for (key in listOf("KEYCODE_DPAD_CENTER", "KEYCODE_BUTTON_A", "KEYCODE_ENTER")) {
                                if (viaPad) break
                                MainScreen.input("keyevent $key"); Thread.sleep(1_200)
                                viaPad = TapHelper.setFocusedText(p, u, pkg)
                                android.util.Log.i(TapHelperService.TAG, "password box after $key: $viaPad")
                            }
                            android.util.Log.i(TapHelperService.TAG, "password box by D-pad down: $viaPad")
                        }
                        if (!viaPad && !TapHelper.setTextById(s.passId, p, pkg)) {
                            // Clipped login box (small screens): scroll the box itself, then try again.
                            TapHelper.hideKeyboard(true)
                        repeat(3) { TapHelper.scrollWindowContaining("RetroAchievements Login"); Thread.sleep(500) }
                            // Still cut off: move focus there from the username box and fill the focused field.
                            if (!TapHelper.setTextById(s.passId, p, pkg) && !TapHelper.setTextByFocus(s.userId, s.passId, p, pkg) &&
                                !(s.passId.startsWith("box#") && fillRow("password$", p, u, pkg)))
                                return "couldn't find the password box"
                        }
                        repeat(3) { TapHelper.scrollWindowContaining("RetroAchievements Login"); Thread.sleep(300) } // bring the buttons up too
                        Thread.sleep(300)
                    } } finally { TapHelper.hideKeyboard(false) }
                }
                is Step.TypeText -> {
                    val safe = s.text.filter { it.isLetterOrDigit() || it in "-_." }
                    if (safe.isNotEmpty()) MainScreen.input("text $safe")
                    Thread.sleep(800)
                }
                is Step.PadButton -> {
                    keysToMain(pkg)
                    blindPkg?.let { if (!stillInFront(it)) return "$it is no longer in front (${whatIsInFront()} is), so its key presses were stopped" }
                    blindPressed = true
                    // Build 72c P1: the result is checked (SELinux denies the shell's write to input nodes on the Rotate/RG557).
                    sendPad(s.linuxCode)?.let { return it }
                    Thread.sleep(600)
                }
                is Step.WaitCardPath -> {
                    val end = System.currentTimeMillis() + s.timeoutMs
                    while (!cardPathThere(lastPad?.cardRoot.orEmpty(), s.rel)) {
                        if (RunControl.stopRequested) return STOPPED
                        if (System.currentTimeMillis() > end) return "${s.rel} didn't appear on the card"
                        Thread.sleep(500)
                    }
                }
                is Step.Find -> {
                    val re = "^\\s*(?:" + s.regex + ")\\s*$"
                    var n = 0
                    closeUpdateBox(pkg)
                    if (oldFinder(pkg)) while (!TapHelper.sees(re, pkg) && n < s.maxSwipes) { TapHelper.swipeUp(pkg); n++ }
                    else if (!findRow(re, pkg, s.maxSwipes)) findRowByFingerFromTop(re, pkg, minOf(s.maxSwipes, 60))
                    if (RunControl.stopRequested) return STOPPED
                    if (!TapHelper.press(s.regex, exact = true, pkg = pkg, scroll = false) &&
                        !(closeUpdateBox(pkg) && TapHelper.press(s.regex, exact = true, pkg = pkg, scroll = true)) &&
                        !afterBox(pkg) { findRow(re, pkg, s.maxSwipes); TapHelper.press(s.regex, exact = true, pkg = pkg, scroll = true) }) return "couldn't find \"" + s.regex + "\""
                }
                is Step.IfShown -> if (settledSees(s.regex, s.inPkg ?: pkg)) { pageMatchedAt = System.currentTimeMillis(); runSteps(s.then, pkg)?.let { return it } }
                is Step.PickFolder -> pickFolder(s.path, root = s.root)?.let { return it }
                is Step.PickFile -> {
                    val p = files[s.key] ?: return "${s.key} wasn't found on this handheld"
                    // Run 69 (fix 2): a handheld with no card has no internal-storage entry in Android's FILE picker; its
                    // "Downloads" entry is always there, and the file was put straight into Download for it (buildPad).
                    if (RomFolders.isInternal(lastPad?.cardRoot.orEmpty())) pickDownload(p.last())?.let { return it }
                    else pickFolder(p.dropLast(1), file = p.last())?.let { err ->
                        // 23 Dec (Fable review; RG DDS aPS3e: the picker opens in Downloads and its side menu never opened, so the
                        // card couldn't be reached): only after that failure, a copy is put in Download and picked there.
                        if (err == STOPPED || err == NO_PICKER) return err
                        val src = java.io.File(lastPad!!.cardRoot.trimEnd('/') + "/" + p.joinToString("/"))
                        val dst = java.io.File("/storage/emulated/0/Download", p.last())
                        val copied = src.isFile && (dst.isFile && dst.length() == src.length() ||
                            ShizukuShell.run("cp " + ShizukuShell.q(src.absolutePath) + " " + ShizukuShell.q(dst.absolutePath)).ok && dst.length() == src.length())
                        if (!copied) return err
                        indexFile?.invoke(dst.absolutePath); Thread.sleep(1_000)
                        onNote?.invoke("  ${p.last()}: the card couldn't be reached in the picker ($err); a copy in Download is picked instead", false)
                        MainScreen.input("keyevent 4"); Thread.sleep(800); TapHelper.freshen()
                        if (!TapHelper.sees("Show roots", PICKER)) return err
                        pickDownload(p.last())?.let { e2 -> onNote?.invoke("  ${p.last()}: the copy in Download couldn't be picked either ($e2)", false); return err }
                    }
                }
                is Step.IfFile -> if (files.containsKey(s.key)) runSteps(s.then, pkg)?.let { return it }
                is Step.IfButtonBelow -> {
                    val headRe = "^\\s*(?:${s.heading})\\s*$"
                    var item: TapHelper.Item? = null
                    var saysDone = false
                    var seenHead = false
                    for (i in 0 until 10) {
                        item = TapHelper.findBelow(s.heading, s.target, s.headings, pkg)
                        if (item != null) break
                        if (TapHelper.sees(headRe, pkg)) {
                            seenHead = true
                            saysDone = TapHelper.findBelow(s.heading, s.done, s.headings, pkg) != null
                            if (saysDone) break
                        } else if (seenHead) {
                            // Its heading has just gone off the top: the button is the first one above the next heading.
                            val on = TapHelper.screen(pkg)
                            val next = on.filter { Regex("^\\s*(?:${s.headings})\\s*$", RegexOption.IGNORE_CASE).matches(it.text) }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
                            item = on.filter { Regex("^\\s*(?:${s.target})\\s*$", RegexOption.IGNORE_CASE).matches(it.text) && it.bounds.top < next }.minByOrNull { it.bounds.top }
                            break
                        }
                        TapHelper.swipeUp(pkg); Thread.sleep(400); TapHelper.freshen() // Android 14+: read the moved list, not a cached one (RG557 Vita3K, test 57)
                    }
                    // Not there: only right if it says so itself. Anything else is a page this script doesn't know.
                    if (item == null && !saysDone && TapHelper.findBelow(s.heading, s.done, s.headings, pkg) == null)
                        return "couldn't find \"${s.target}\" under \"${s.heading}\""
                    if (item != null) {
                        TapHelper.tapAt(item.bounds.exactCenterX(), item.bounds.exactCenterY())
                        android.util.Log.i(TapHelperService.TAG, "Pressed \"${s.target}\" under \"${s.heading}\"")
                        runSteps(s.then, pkg)?.let { return it }
                    }
                }
                // 72s (RP6 72r 1): an optional page wait (a minute or less) is never a "long" one (Cocoon's Home clock kept it alive an hour).
                is Step.WaitFor -> if (!waitFor(s.regex, s.timeoutMs, pkg, mayBeLong = Build72cRules.waitMayBeLong(s.optional, s.timeoutMs)) &&
                    !(s.timeoutMs >= 5_000 && !RunControl.stopRequested && boxCheck(pkg, s.optional) && waitFor(s.regex, minOf(s.timeoutMs, 20_000L), pkg, mayBeLong = false))) {
                    if (RunControl.stopRequested) return STOPPED
                    if (!s.optional) return s.why ?: "\"${s.regex}\" didn't appear"
                } else pageMatchedAt = System.currentTimeMillis() // 72p (Flip 2 melonDS): a page just matched by a wait settles too
                is Step.WaitGone -> {
                    var end = System.currentTimeMillis() + s.timeoutMs; var asked = false
                    while (TapHelper.freshen().let { TapHelper.sees(s.regex, pkg) }) { // 72q: fresh reads on every Android version
                        if (RunControl.stopRequested) return STOPPED
                        if (System.currentTimeMillis() > end) {
                            if (asked || s.timeoutMs < 5_000 || !boxCheck(pkg)) return s.why ?: "\"${s.regex}\" didn't close"
                            asked = true; end = System.currentTimeMillis() + minOf(s.timeoutMs, 20_000L)
                        }
                        Thread.sleep(300)
                    }
                    if (!TapHelper.isOn) return HELPER_GONE
                }
                is Step.IfNotChecked -> {
                    if (TapHelper.screen(pkg).any { it.viewId.endsWith(s.idSuffix) && it.checked == false }) runSteps(s.then, pkg)?.let { return it }
                }
                is Step.IfChecked -> {
                    if (TapHelper.screen(pkg).any { it.viewId.endsWith(s.idSuffix) && it.checked == true }) runSteps(s.then, pkg)?.let { return it }
                }
                is Step.Try -> runSteps(s.then, pkg)?.let {
                    if (it == STOPPED) return it
                    android.util.Log.i(TAG, "optional step skipped: $it")
                    // Run 69 (fix 3): a failed pick left the picker open over the app, so nothing of the app could be read.
                    for (i in 0 until 6) {
                        if (!TapHelper.sees("(?i)use this folder|show roots", PICKER)) break
                        MainScreen.input("keyevent 4"); Thread.sleep(900)
                    }
                }
                is Step.IfEnabled -> {
                    val re = Regex(s.regex, RegexOption.IGNORE_CASE)
                    if (TapHelper.screen(pkg).any { it.enabled && re.containsMatchIn(it.text) }) runSteps(s.then, pkg)?.let { return it }
                }
                is Step.IfNotShown -> if (!settledSees(s.regex, pkg)) runSteps(s.then, pkg)?.let { return it }
                is Step.GamepadKey -> {
                    keysToMain(pkg)
                    blindPkg?.let { if (!stillInFront(it)) return "$it is no longer in front (${whatIsInFront()} is), so its key presses were stopped" }
                    blindPressed = true
                    MainScreen.input("keyevent ${s.keyCode}"); Thread.sleep(500)
                }
                is Step.SeeText -> if (ScreenText.waitFor(s.regex, s.timeoutMs) == null) return ocrMiss(s.regex)
                is Step.TapText -> {
                    blindPkg?.let { if (!stillInFront(it)) return "$it is no longer in front (${whatIsInFront()} is), so nothing was tapped" }
                    var at = ScreenText.findLookingAround(s.regex, s.timeoutMs) ?: return ocrMiss(s.regex) // scrolls on small screens
                    blindPressed = true
                    MainScreen.input("tap ${at.x} ${at.y}"); Thread.sleep(1_200)
                    if (s.next != null && ScreenText.waitFor(s.next, s.timeoutMs) == null) {
                        if (RunControl.stopRequested) return STOPPED
                        at = ScreenText.findLookingAround(s.regex, 2_000) ?: return ocrMiss(s.next)
                        MainScreen.input("tap ${at.x} ${at.y}"); Thread.sleep(1_200)
                        if (ScreenText.waitFor(s.next, s.timeoutMs) == null) return ocrMiss(s.next)
                    }
                }
                is Step.IfNoGrant -> if (PostChecks.holdsGamesFolder(pkg, lastPad?.cardRoot.orEmpty(), s.system) == false) {
                    Log.i(TAG, "no saved access to the ${s.system} games folder yet: trying its other route")
                    runSteps(s.then, pkg)?.let { return it }
                }
                is Step.Park -> if (ParkRules.parkNow(parkDone(s.done, 3_000, pkg))) {
                    Log.i(TAG, "park: \"${s.done}\" not up (or not pressable) after 3 s, so its ${s.what} goes on in the background")
                    throw ParkSignal(s.done, s.what, emptyList())
                }
            }
        }
        return null
    }

    /** A parked job's "done" sign: shown and pressable ([ParkRules.doneShown]), looked for with fresh reads for up to [ms]. */
    private fun parkDone(done: String, ms: Long, pkg: String): Boolean {
        val end = System.currentTimeMillis() + ms
        while (true) {
            TapHelper.freshen()
            if (ParkRules.doneShown(TapHelper.screen(pkg).map { it.text to it.enabled }, done)) return true
            if (System.currentTimeMillis() >= end) return false
            Thread.sleep(400)
        }
    }

    /** Build 72m: apps whose launcher made a new page over the old one when RGF re-opened them (logged once each). */
    val freshPageApps: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /**
     * Build 72m (Cocoon-72l: `am start -n .../.MainActivity` on a parked Cocoon made a NEW onboarding page at its saved step, over
     * the old one that said "Imported 3846 games!"): a parked app's own task is brought back, not its launcher started fresh.
     * First its top activity with REORDER_TO_FRONT (0x10020000), then the launcher intent as Android's home screen sends it
     * (MAIN/LAUNCHER, NEW_TASK|RESET_TASK_IF_NEEDED 0x10200000), then the old ways. dumpsys tells whether a new page was made.
     */
    private fun bringBack(pkg: String): Boolean {
        fun dump() = try { String(ShizukuShell.run("dumpsys activity activities").out) } catch (_: Exception) { "" }
        fun ok(r: ShizukuShell.Result) = r.ok && !Regex("(?i)^Error|Exception|Permission Denial").containsMatchIn(r.text)
        val before = dump()
        val pages = Build72cRules.histCount(before, pkg)
        val top = Build72cRules.topActivityOf(before, pkg)
        val launcher = launcherOf(pkg)
        val tries = listOfNotNull(
            top?.let { "-n $it -f 0x10020000" },
            launcher?.let { "-a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $it" })
        var opened = false
        for (t in tries) { if (ok(MainScreen.start(t)) && TapHelper.waitForApp(pkg, 10_000)) { opened = true; break } }
        if (!opened) {
            val r = if (launcher != null) MainScreen.start("-n $launcher") else ShizukuShell.run("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
            if (!r.ok || !TapHelper.waitForApp(pkg)) return false
        }
        val now = Build72cRules.histCount(dump(), pkg)
        if (Build72cRules.newPageMade(pages, now) && freshPageApps.add(pkg))
            note("$pkg: re-opening it made a new page over its old one (its launcher starts a fresh page), so its old page's text can't be read", problem = false)
        return true
    }

    /**
     * Opens a parked app again (its job kept running in the background) and, when its job is done, does the rest of its
     * steps. Returns [PARKED] while the job still moves, else null (done) or what went wrong. Not force-stopped first:
     * that would end the job.
     */
    fun resume(p: Parked, stayInFront: Boolean = false): String? {
        lastSkipped = ""; lastScreen = ""; lastParked = null
        if (RunControl.stopRequested) return STOPPED
        if (!TapHelper.isOn) return "the tap helper is off"
        val pkg = p.script.packageName
        cardLabel = p.pad.cardLabel; internalLabels = p.pad.internalLabels; removableLabels = p.pad.removableLabels; volumeLabels = p.pad.volumeLabels; files = p.pad.files; lastPad = p.pad
        lastNotes = p.notes
        TapHelper.arm(5 * 60_000L)
        wakeScreen()
        TapHelper.allowFolderGrantFor = p.script.grantLabel
        freshBlackbox(pkg, p.pad.cardRoot)
        if (!bringBack(pkg)) return "it didn't open again after its ${p.what}"
        // ARMSX3's compile: its own check (library up, no "Compiling"), and 20 s in front each time in case it only
        // compiles while it is on screen.
        val done = if (p.done != ARMSX3_COMPILED) parkDone(p.done, 4_000, pkg) else {
            val until = System.currentTimeMillis() + 20_000
            var ok = armsx3Compiled(pkg)
            while (!ok && System.currentTimeMillis() < until && !RunControl.stopRequested) { Thread.sleep(2_000); ok = armsx3Compiled(pkg) }
            ok
        }
        if (!done) {
            val now = progressText(pkg)
            val t = System.currentTimeMillis()
            val look = ParkRules.look(t, now, p.progress, p.moved, p.lastLook, p.parkedAt, STALL_MS)
            p.moved = look.moved; p.lastLook = t; p.progress = now
            if (look.verdict != null) {
                lastScreen = TapHelper.screen(pkg).map { it.text.trim() }.filter { it.isNotEmpty() }.distinct().take(40).joinToString(" | ")
                val why = if (look.verdict == "overdue") "its ${p.what} was still going after 3 hours" + (if (now.isNotEmpty()) " (\"$now\")" else "") + ", so finish it by hand"
                    else "its ${p.what} stopped moving for 4 minutes" + (if (now.isNotEmpty()) " at \"$now\"" else "") + ", so finish it by hand"
                if (!p.script.sensitive) blackBox(p.script, p.pad, why) // 72m: this run's blackbox (Cocoon 72l kept the 72j one)
                ShizukuShell.run("am force-stop $pkg")
                return why
            }
            if (!stayInFront) MainScreen.input("keyevent 3") // 74p: the last app waiting stays on screen
            lastParked = p
            return PARKED
        }
        blindPkg = null; sensitiveNow = p.script.sensitive
        runningPkg = pkg
        resetBoxes()
        trace.clear()
        val err = try { runSteps(p.rest, pkg) } catch (s: ParkSignal) {
            lastParked = Parked(p.script, p.pad, s.rest, s.done, s.what, progressText(pkg), System.currentTimeMillis(), lastNotes)
            if (!stayInFront) MainScreen.input("keyevent 3")
            return PARKED
        } finally { sensitiveNow = false; runningPkg = null }
        if (err != null && err != STOPPED && !p.script.sensitive) {
            lastScreen = try { TapHelper.screen(pkg).map { it.text.trim() }.filter { it.isNotEmpty() }.distinct().take(40).joinToString(" | ") } catch (_: Exception) { "" }
            TapHelper.dumpToLog(pkg)
            blackBox(p.script, p.pad, err)
        }
        if (err == null) okTrace(p.script, p.pad)
        if (err == null) { MainScreen.input("keyevent 3"); Thread.sleep(1_500) }
        ShizukuShell.run("am force-stop $pkg")
        return err
    }
}
