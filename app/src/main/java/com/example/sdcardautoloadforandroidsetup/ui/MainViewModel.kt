package com.example.sdcardautoloadforandroidsetup.ui

import android.Manifest
import androidx.core.content.edit
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdcardautoloadforandroidsetup.data.ApkInstallerManager
import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import com.example.sdcardautoloadforandroidsetup.data.AppEntry
import com.example.sdcardautoloadforandroidsetup.data.AppManifest
import com.example.sdcardautoloadforandroidsetup.data.ObtainiumApp
import com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
import com.example.sdcardautoloadforandroidsetup.data.SwitchInstaller
import com.example.sdcardautoloadforandroidsetup.data.RetroArchSetup
import com.example.sdcardautoloadforandroidsetup.data.BiosDeployer
import com.example.sdcardautoloadforandroidsetup.data.ConfigDeployer
import com.example.sdcardautoloadforandroidsetup.data.DirectoryStructureBuilder
import com.example.sdcardautoloadforandroidsetup.data.PostChecks
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import com.example.sdcardautoloadforandroidsetup.data.ResolutionScale
import com.example.sdcardautoloadforandroidsetup.data.RunControl
import com.example.sdcardautoloadforandroidsetup.data.RunService
import com.example.sdcardautoloadforandroidsetup.data.ShizukuShell
import com.example.sdcardautoloadforandroidsetup.data.StorageAccess
import com.example.sdcardautoloadforandroidsetup.data.StorageManagerHelper
import com.example.sdcardautoloadforandroidsetup.model.ApkInfo
import com.example.sdcardautoloadforandroidsetup.model.AppRowState
import com.example.sdcardautoloadforandroidsetup.model.BiosStatus
import com.example.sdcardautoloadforandroidsetup.model.CascadeStep
import com.example.sdcardautoloadforandroidsetup.model.ConsoleLogEntry
import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import com.example.sdcardautoloadforandroidsetup.model.ShizukuState
import com.example.sdcardautoloadforandroidsetup.model.StepStatus
import com.example.sdcardautoloadforandroidsetup.model.TodoItem
import com.example.sdcardautoloadforandroidsetup.model.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.sdcardautoloadforandroidsetup.data.CardTidy
import com.example.sdcardautoloadforandroidsetup.data.DeviceInfo
import com.example.sdcardautoloadforandroidsetup.data.GpuDriver
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One row of the keys and firmware question: [path] is used, [options] are all that were found. */
data class KeyChoice(val key: String, val label: String, val apps: String, val path: String?, val options: List<String>, val warn: String = "")

/** A system with games on internal storage and on the card: how many in each. */
data class RomAsk(val system: String, val label: String, val internal: Int, val card: Int)

data class DashboardUiState(
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val selectedVolume: StorageVolumeInfo? = null,
    val hasAllFilesAccess: Boolean = false,
    val hasInstallPackagesAccess: Boolean = false,
    val shizukuState: ShizukuState = ShizukuState.NOT_RUNNING,
    val deviceProfile: String = AppManifest.deviceProfileName(),
    val manifestSource: String = "",
    /** true = "Set up from scratch" (download the newest apps), false = "Copy my setup" (apps from the card). */
    val fromScratch: Boolean = true,
    /** Saves and save states on the SD card (true) or internal storage. */
    val savesOnCard: Boolean = true,
    val steps: List<CascadeStep> = defaultSteps(true),
    val apps: List<AppRowState> = emptyList(),
    val apks: List<ApkInfo> = emptyList(),
    val biosReport: List<BiosStatus> = emptyList(),
    /** Keys and firmware the app will use (FirmwareFinder key -> path). */
    val firmware: Map<String, String> = emptyMap(),
    /** Our app may write into RetroArch's private folder (to install cores). */
    val retroArchAccess: Boolean = false,
    /** Bumped when Set Up wants the screen to open the RetroArch folder picker (the tap helper then picks it). */
    val requestRetroArchFolder: Int = 0,
    /** Where that picker opens: RetroArch's own storage root (its documents provider), when the shell could name it. */
    val retroArchStart: String? = null,
    /** RetroAchievements: signed-in username (null = not signed in), a sign-in in progress, and its result message. */
    val raUser: String? = null,
    val raBusy: Boolean = false,
    val raMessage: String = "",
    /** Paid emulators Set Up just installed from the owner's APKs: ask "Update to default settings?" (owner, 27 Nov). */
    val paidAsk: List<String> = emptyList(),
    val paidMessage: String = "",
    /** A run is waiting for the user to confirm (or go without) their RetroAchievements login. */
    val raAsk: Boolean = false,
    /** APKs the user already has, while a run waits to be told whether it may use them (0 = not asking). */
    val ownApkAsk: Int = 0,
    /** 76y36: paid Play Store apps in this run that are older than the newest version RGF Setup has tested (pre-run pop-up). */
    val playAsk: List<com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.Behind> = emptyList(),
    /** The keys and firmware question before a run (empty = not asked). */
    val keysAsk: List<KeyChoice> = emptyList(),
    val keysMessage: String = "",
    /** Apps the user already had (not installed by Golden Card), while a run waits to be told whether to change them. */
    val ownedAsk: List<AppEntry> = emptyList(),
    /** Those of [ownedAsk] (packages) the user wants set up too; the rest are left alone. */
    val ownedTicked: Set<String> = emptySet(),
    /** 72u: a games-folder walk is running off the main thread ("Looking at your games…"). */
    val lookingAtGames: Boolean = false,
    /** 72s (S2): the games/BIOS folder box before a run of only the picked apps (null = not shown). */
    val folderAsk: MainViewModel.FolderAsk? = null,
    /** 26 Dec: why a folder picked with Change isn't used as it is ("" = nothing to say). */
    val folderNote: String = "",
    /** Systems with games in both places, while the wizard asks which to use (owner, 26 Nov). */
    val romAsk: List<RomAsk> = emptyList(),
    /** The answers so far: system -> true = internal storage. */
    val romPlaces: Map<String, Boolean> = emptyMap(),
    /** The wizard page to go to once [romAsk] is answered. */
    val romAskNext: Int = -1,
    /** Systems whose games are taken from internal storage (the rest: the card), for the Ready page. */
    val romInside: List<String> = emptyList(),
    /** A run is waiting to be told whether Cannoli may use the shared games folder. */
    val cannoliAsk: Boolean = false,
    /** A run is waiting for "Accept these apps' first-run terms for you?" (owner item 5). */
    val termsAsk: Boolean = false,
    /** The apps that question is about (names). */
    val termsApps: List<String> = emptyList(),
    /** Owner (test 68): "Update to default settings?" asked in the same box before Start: the apps (packages), the answer so far. */
    val termsPaid: List<String> = emptyList(),
    val termsPaidYes: Boolean? = null,
    /** Cannoli was given the games folder this session: other apps may need to rescan. */
    val rescanNote: Boolean = false,
    /** RetroAchievements hardcore mode (false = softcore, save states work). */
    val raHardcore: Boolean = false,
    /** Scraped media (artwork) folder every front end should use; "" = ES-DE's own default. */
    val mediaFolder: String = "",
    /** Setups saved on the card by Capture (AutoSetup/configs/<name>), and the one chosen to restore. */
    val savedSetups: List<String> = emptyList(),
    val restoreProfile: String = "",
    /** Wireless debugging is off mid-run: the Run page shows "Open Wireless debugging". */
    val wdOff: Boolean = false,
    /** What games each storage holds, for the Welcome page (owner item 7a); "" = not looked yet. */
    val gamesSummary: String = "",
    /** No analog sticks on this handheld (known model, or set by the user). */
    val dpadOnly: Boolean = false,
    /** Build 71 (M6): ask "Does your handheld have analogue sticks?" (model not in the table, not answered yet). */
    val askSticks: Boolean = false,
    /** 76w: the "How will you play?" pop-up (no controller found, or only a Bluetooth/USB one on a phone or tablet). */
    val askPlay: Boolean = false,
    /** 76w: "A controller" was chosen but none is connected yet. */
    val padMissing: Boolean = false,
    /** 75m: the face-button layout id ("nintendo" or "xbox"): the saved choice, else the default for this handheld. */
    val buttonLayout: String = "nintendo",
    /** Build 71 (M16): the "Your folders" rows (games, BIOS, keys and firmware). */
    val yourFolders: List<MainViewModel.FolderRow> = emptyList(),
    /** The tap helper (accessibility service) is switched on. */
    val tapHelperOn: Boolean = false,
    /** Not switched on, but a run can press buttons through Shizuku or Wireless debugging instead. */
    val tapHelperAuto: Boolean = false,
    /** A Set Up was stopped part-way (app closed or force-stopped) and can be continued. */
    val interrupted: Boolean = false,
    val logs: List<ConsoleLogEntry> = emptyList(),
    val isRunning: Boolean = false,
    val runningLabel: String = "",
    /** Stop was pressed; the run ends after its current step. */
    val stopping: Boolean = false,
    val pickerOpen: Boolean = false,
    val pickerLoading: Boolean = false,
    val pickerRows: List<PickerRow> = emptyList(),
    val pickerSelected: Set<String> = emptySet(),
    /** "Set up only the ticked apps": the rest of the handheld is left as it is. */
    val pickerOnly: Boolean = false,
    val pickerMessage: String = "",
    // ---- The step-by-step wizard ----
    /** Show the old all-in-one dashboard ("Advanced") instead of the wizard. */
    val showAdvanced: Boolean = false,
    val wizardPage: Int = 0,
    /** The power level worked out for this handheld (the chosen one is [tier]). */
    val detectedTier: Int = 0,
    /** What the last power-level change did to the ticked systems ("Strong: added GameCube and Wii"). */
    val tierNote: String = "",
    /** What this handheld is, and the power level used to suggest systems (1-4, see DeviceInfo). */
    val deviceName: String = "",
    val deviceChip: String = "",
    /** 76i: "RGF Setup doesn't know this handheld yet. It looks closest to ..." (empty when the model is known). */
    val handheldGuess: String = "",
    val tier: Int = 2,
    /** System groups (DeviceInfo.SYSTEMS keys) and front ends (packages) ticked in the wizard. */
    val systemsOn: Set<String> = emptySet(),
    val frontEndsOn: Set<String> = emptySet(),
    val pickerForPlan: Boolean = false,
    /** Tidy the card: sort loose games / BIOS, how many would move, and whether an undo is possible. */
    val tidyRoms: Boolean = false,
    val tidyBios: Boolean = false,
    val tidyRomCount: Int = 0,
    val tidyBiosCount: Int = 0,
    val tidyCanUndo: Boolean = false,
    /** 31 Dec: the games are one folder too deep (ROMs/Roms): from and to as words, moved up by this run when [liftOn]; and whether it can be undone. */
    val liftFrom: String = "",
    val liftTo: String = "",
    val liftOn: Boolean = false,
    val liftCanUndo: Boolean = false,
    /** Apply the look choices this run (off = leave every app's own as it is). */
    val lookApply: Boolean = true,
    /** Screen shape, RetroArch shaders, Select + R2 fast forward, and resolutions that fit the chip and screen. */
    val lookShape: RetroArchSetup.Shape = RetroArchSetup.Shape.INHERIT,
    val lookShaderSet: RetroArchSetup.ShaderSet = RetroArchSetup.ShaderSet.LIGHT,
    val lookFastForward: Boolean = true,
    val lookResolution: Boolean = true,
    /** Download game covers in the emulators that have a cover downloader. */
    val gameCovers: Boolean = true,
    /** test 74q: this handheld is a Retroid Pocket 5 or Flip 2, so the JamesDSP speaker EQ can be offered; and the user's answer (off unless switched on). */
    val speakerEqOffered: Boolean = false,
    /** 76y91: a two-screen handheld: the app list shows the Dual screen pick. */
    val dualScreenOffered: Boolean = false,
    val speakerEq: Boolean = false,
    /** Set Up adds a games folder for each main system the card has none for. */
    val makeFolders: Boolean = true,
    /** ES-DE's own question, "Create system directories": a folder for every system it knows. */
    val esdeFolders: Boolean = false,
    /** ES-DE gets the Art Book Next theme (downloaded from its repo at Set Up), unless the user chose a theme of their own. */
    val esdeTheme: Boolean = true,
    val gpuDriver: com.example.sdcardautoloadforandroidsetup.data.GpuDriver = com.example.sdcardautoloadforandroidsetup.data.GpuDriver.PURPLE,
    /** Drivers to choose from, the recommended first; empty on other GPUs. */
    val gpuDrivers: List<com.example.sdcardautoloadforandroidsetup.data.GpuDriver> = emptyList(),
    /** The black "hands off" cover over the apps while Set Up runs. */
    val coverOn: Boolean = true,
    /** 1.0.1: a newer RGF Setup release ("" = none known) and its page; [updateCheck] = the Info page switch. */
    val updateAvailable: String = "",
    val updateUrl: String = "",
    val updateCheck: Boolean = true,
    /** The user's choice: Google Play Protect doesn't scan the apps RGF Setup installs during a run (put back after). */
    val skipScan: Boolean = true,
    /** A run finished in this session. */
    val runFinished: Boolean = false,
    /** A setup run has the handheld (not Capture): its progress page is shown, wherever it was started. */
    val settingUp: Boolean = false,
    /** The Results page and the Log page, over the wizard or Advanced. */
    val resultsOpen: Boolean = false,
    val logOpen: Boolean = false,
    /** The tab on screen: each feature can be used by itself, whatever was done before. */
    val tab: AppTab = AppTab.SETUP,
    /** The Artwork page: after Set Up, never part of it. */
    val art: ArtUi = ArtUi(),
    /** Like [results]: kept (and saved) until the next run starts. [resultSteps]: the steps as that run left them. */
    val resultSteps: List<CascadeStep> = emptyList(),
    val todo: List<TodoItem> = emptyList(),
    val resultsTime: String = "",
    val runSeconds: Long = 0,
    /** What the last run did, one row per app and part; and why it ended early ("" = it ran to the end). */
    val results: List<RunResult> = emptyList(),
    val runStopped: String = ""
) {
    val shizukuReady: Boolean get() = shizukuState == ShizukuState.READY
    val canRun: Boolean get() = !isRunning && selectedVolume != null && hasAllFilesAccess &&
        shizukuReady
    /** Packages RGF Setup has steps for. */
    val knownApps: Set<String> get() = apps.map { it.packageName }.toSet()
    /** There is a last run to look at. */
    val hasResults: Boolean get() = !isRunning && resultsTime.isNotEmpty()
}

/** One system's games and how many pictures of each kind were found, and are on the card already. */
data class ArtRow(val folder: String, val key: String, val games: Int, val found: Map<com.example.sdcardautoloadforandroidsetup.data.ArtType, Int>, val have: Map<com.example.sdcardautoloadforandroidsetup.data.ArtType, Int>)

enum class AppTab(val label: String) { SETUP("Set up"), APPS("Apps"), ARTWORK("Artwork"), RA("RetroAchievements"), EXTRAS("Fan Translations, Hacks & Recomps"), INFO("Info") }

/** A front end on the Artwork page: what connecting it does, and how it went ("" = not tried; [done] null = for the user to do). */
data class ArtFront(val pkg: String, val name: String, val how: String, val byHand: Boolean = false, val done: Boolean? = null, val result: String = "", val installed: Boolean = true)

data class ArtUi(
    val open: Boolean = false,
    /** Looking through the card: what it is looking at. */
    val scanning: String = "",
    val scanned: Boolean = false,
    val rows: List<ArtRow> = emptyList(),
    /** Folders with no pictures to be had (Switch, ports...). */
    val uncovered: List<String> = emptyList(),
    /** Folders left out by the user. */
    val off: Set<String> = emptySet(),
    val types: Set<com.example.sdcardautoloadforandroidsetup.data.ArtType> = setOf(com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER, com.example.sdcardautoloadforandroidsetup.data.ArtType.SCREEN),
    val small: Boolean = true,
    val dest: String = "",
    val free: Long = 0,
    /** What one small file takes up on this card. */
    val block: Long = 4096,
    val metered: Boolean = false,
    val running: Boolean = false,
    val done: Int = 0, val total: Int = 0, val bytes: Long = 0, val perSecond: Double = 0.0, val label: String = "",
    /** How the last go ended; "" = none this session. */
    val ended: String = "",
    /** Front ends on this handheld that can be connected to the pictures, those ticked, and what came of it. */
    val fronts: List<ArtFront> = emptyList(),
    val frontsOn: Set<String> = emptySet(),
    val connecting: Boolean = false,
    val problem: String = ""
) {
    /** Pictures still to get with these choices, and how big they are likely to be (to download, and on the card). */
    fun toGet(): Int = rows.filter { it.folder !in off }.sumOf { r -> types.sumOf { t -> ((r.found[t] ?: 0) - (r.have[t] ?: 0)).coerceAtLeast(0) } }
    fun download(): Long = rows.filter { it.folder !in off }.sumOf { r -> types.sumOf { t -> ((r.found[t] ?: 0) - (r.have[t] ?: 0)).coerceAtLeast(0) * t.typicalBytes } }
    fun onCard(): Long = rows.filter { it.folder !in off }.sumOf { r -> types.sumOf { t ->
        val one = if (small && t == com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER) 200_000L else t.typicalBytes
        ((r.found[t] ?: 0) - (r.have[t] ?: 0)).coerceAtLeast(0) * ((one + block - 1) / block * block)
    } }
}

/** ES-DE's package (confirmed from ES-DE 3.5.0-65). It's paid, so it is installed from the user's own APK. */
const val ESDE_ID = "org.es_de.frontend"
private const val FRAME_GEN = "frame generation file"
/** 76w: the answer to "How will you play?": touch, pad (Bluetooth/USB controller) or handheld. */
const val PLAY_MODE = "play_mode"
const val ESDE_CUSTOM_ID = com.example.sdcardautoloadforandroidsetup.data.AppSections.ESDE_CUSTOM
/** Part of StorageAccess.LockedSettings' message: a handheld's own copy that keeps its settings private. */
const val LOCKED_TEXT = "keeps its settings private"
/** Item 8: Dolphin's touch overlay on a handheld's own copy (RG557) can only be switched off inside a game. */
const val DOLPHIN_OVERLAY_HAND = "switch off the on-screen controls in Dolphin's in-game menu the first time you play"
const val ESDE_CUSTOM_REPO = "GlazedBelmont/es-de-android-custom-systems"
/** [RunResult.part] of an app that was only installed. */
const val INSTALL_ONLY = "install only"

/** Eden and the emulators made from it that RGF Setup sets up the same way (76y56). */
private val EDEN_FAMILY = linkedMapOf("dev.eden.eden_emulator" to "Eden", "dev.igawa6.edenduo" to "Eden Duo", "dev.lemon.lemon_emulator" to "Lemon",
    com.example.sdcardautoloadforandroidsetup.data.PackExtras.EDEN_NIGHTLY to "Eden Nightly")
/** [TodoItem.pkg] for Android's Accessibility page. */
const val ACCESSIBILITY_PAGE = "settings:accessibility"
private const val NEOSTATION = "com.neogamelab.neostation"
private const val RETROHRAI = "com.retrohrai.launcher"
private const val IISU_PKG = "com.iisulauncher" // build 72c route #2
private const val RPCSX_PKG = "net.rpcsx"
private const val COCOON_PKG = "rip.moth.cocoonshell" // build 72c F2
/** Test 72a: the most time the Welcome page's games count may take per storage. */
private const val GAMES_SCAN_MS = 4000L
/** 29 Dec: the look for games by file type: at most this long per storage, and one this old is still used. */
private const val GAMES_LOOK_MS = 20_000L
private const val GAMES_LOOK_AGE_MS = 5 * 60_000L

/** 76y8: the Apps page heading for the two-screen apps (GBA DS, GBA Duo, Retro DS, Cemu Plus). */
const val DUAL_SCREEN_SECTION = com.example.sdcardautoloadforandroidsetup.data.AppSections.DUAL_SCREEN

/** One row in the "choose apps" list. */
data class PickerRow(
    val id: String,
    val name: String,
    val about: String,
    val installed: Boolean,
    val onGoldenList: Boolean,
    /** Golden Card knows how to set this app up (it is in the manifest). Others are shown greyed out. */
    val supported: Boolean = true,
    /** The heading it sits under: Emulators, Front ends, Other, Install only. */
    val section: String = "",
    /** It can be downloaded and installed, but there are no steps to set it up. */
    val installOnly: Boolean = false,
    /** Its package, for its icon. */
    val pkg: String = "",
    /** What it plays, in a beginner's words ("3DS"); "" = not known. */
    val plays: String = ""
)

fun defaultSteps(fromScratch: Boolean): List<CascadeStep> = listOfNotNull(
    CascadeStep("card", "Prepare SD card", "Create ROM, BIOS and AutoSetup folders"),
    CascadeStep("bios_check", "Check BIOS files", "Match the files in /BIOS against what each console needs"),
    if (fromScratch) CascadeStep("download", "Download and install apps",
        "Get the newest version of each ticked app from its official source and install it") else null,
    if (!fromScratch) CascadeStep("install", "Install apps from the card", "Install every app in /AutoSetup/apks that isn't installed yet") else null,
    CascadeStep("first_run", "Permissions and first launch", "Grant file access and open each emulator once (Shizuku)"),
    CascadeStep("bios_copy", "Copy BIOS and keys", "Give each emulator the BIOS and key files it needs"),
    CascadeStep("settings", "Apply saved settings", "Restore controls, folders and graphics settings from the card"),
    CascadeStep("apps", "Set up each app", "Game folders, controls and sign-ins inside the apps (tap helper)"),
    CascadeStep("retroarch", "Set up RetroArch", "Menu assets, controller profiles, cheats, databases, overlays and shaders; your ROMs, saves and states folders")
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val storageHelper = StorageManagerHelper(application)
    private val directoryBuilder = DirectoryStructureBuilder()
    private val biosDeployer = BiosDeployer()
    private val configDeployer = ConfigDeployer()
    private val apkManager = ApkInstallerManager(application).also { m ->
        m.onNeedsUserTap = {
            addLog("Google Play Protect stopped a silent install. On its warning, tap More details, then Install anyway (your choice; RGF Setup never taps it)", true)
            _uiState.update { it.copy(runningLabel = "On Google's warning: More details, then Install anyway") }
        }
    }
    private val access = StorageAccess()
    private val ra by lazy { com.example.sdcardautoloadforandroidsetup.data.RetroAchievements(prefs) }
    private val downloader = AppDownloader()
    private val retroArch = RetroArchSetup(access, downloader)
    private val switchInstaller = SwitchInstaller(access)
    private val retroArchCores = com.example.sdcardautoloadforandroidsetup.data.RetroArchCores(application, downloader)

    private var manifest: AppManifest = AppManifest.parse(AppManifest.bundledText(application))

    // Process-wide, so a run keeps going (and its steps and log stay visible) when the screen is closed and reopened.
    private val _uiState = sharedState
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val log: (String, Boolean) -> Unit = { msg, isError -> addLog(msg, isError) }

    private val binderReceived = Shizuku.OnBinderReceivedListener { refreshShizuku() }
    private val binderDead = Shizuku.OnBinderDeadListener { refreshShizuku() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refreshShizuku() }

    init {
        com.example.sdcardautoloadforandroidsetup.data.RunRestore.installCrashHandler(application)
        // Test 74u: Retroid's root service works through files in RGF's own cache folder.
        com.example.sdcardautoloadforandroidsetup.data.PServer.dir = File(application.cacheDir, "pserver").apply { mkdirs() }
        com.example.sdcardautoloadforandroidsetup.data.AppLocale.prefs = application.getSharedPreferences("golden_card", android.content.Context.MODE_PRIVATE)
        com.example.sdcardautoloadforandroidsetup.data.AppLocale.context = application
        // 1.0.1 language support (plan F5): apps a cut-off run left in English are put back as soon as the shell is there.
        Thread { try { Thread.sleep(4_000); if (ShizukuShell.isReady) com.example.sdcardautoloadforandroidsetup.data.AppLocale.restoreAll { addLog(it) } } catch (_: Exception) {} }.apply { isDaemon = true }.start()
        // The scan safety timer (data/ScanTimer.kt) logs here when it fires while RGF Setup is open.
        com.example.sdcardautoloadforandroidsetup.data.RunRestore.logSink = { line, err -> addLog(line, err) }
        // Review finding 9: tap scripts that edit a settings file by hand (Cannoli, Flycast) back it up through here first.
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.backupFile = { f -> backupOnce(f) }
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
            Shizuku.addRequestPermissionResultListener(permissionResult)
        } catch (_: Throwable) {
        }
        refreshStorageAndPermissions()
        // Wireless debugging connects by itself, often after the screen is drawn: show it when it does.
        viewModelScope.launch {
            com.example.sdcardautoloadforandroidsetup.data.AdbWireless.state.map { it.status }.distinctUntilChanged().collect { refreshStorageAndPermissions() }
        }
    }

    override fun onCleared() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permissionResult)
        } catch (_: Throwable) {
        }
        super.onCleared()
    }

    // ---------------- state refresh ----------------

    private fun refreshShizuku() {
        val s = ShizukuShell.state()
        _uiState.update { it.copy(shizukuState = s) }
    }

    fun requestShizukuPermission() = ShizukuShell.requestPermission()

    fun setSkipScan(on: Boolean) {
        prefs.edit().putBoolean("skip_scan", on).apply()
        _uiState.update { it.copy(skipScan = on) }
    }

    /**
     * Google Play Protect blocks some emulators and tools installed over Wireless debugging ("Harmful app blocked", RAOfflineProxy on the
     * RG557, Citra MMJ on the Konkr) until the user taps through. When the user chose [DashboardUiState.skipScan], Android's
     * verifier_verify_adb_installs is set to 0 for the INSTALLS only (owner, 27 Nov, final 69; decisions in data/ScanTiming.kt):
     * [beginInstallPhase] before the first install, [endInstallPhase] straight after the last one (before the setup scripts),
     * and any install outside that phase goes through [installApk], which pauses it for that one install. The value it had is
     * kept in prefs and put back by [restoreScan]; a 2-hour safety alarm (data/ScanTimer.kt) puts it back even if RGF Setup is killed.
     */
    @Volatile private var installPhase = false

    /** Pauses the scan for [forWhat] when the user chose it. True when THIS call paused it. */
    private fun pauseScan(forWhat: String): Boolean {
        val rr = com.example.sdcardautoloadforandroidsetup.data.RunRestore
        val already = rr.scanStillOff(app)
        if (!com.example.sdcardautoloadforandroidsetup.data.ScanTiming.pauseBeforeInstall(_uiState.value.skipScan, ShizukuShell.isReady, already)) {
            if (already) rr.pauseScan(app, forWhat) // still off: only restarts the 2-hour timer
            return false
        }
        val r = try { rr.pauseScan(app, forWhat) } catch (e: Exception) { "Couldn't pause Google's scan (${why(e)})" to true } ?: return false
        addLog(r.first, r.second)
        return !r.second && rr.scanStillOff(app)
    }

    /** The run's installs begin: the scan is paused (if chosen) until [endInstallPhase]. */
    private fun beginInstallPhase() {
        installPhase = true
        pauseScan("the installs")
    }

    /** Straight after the run's last install, before the setup scripts: the scan goes back on. */
    private fun endInstallPhase() {
        if (!installPhase) return
        installPhase = false
        if (com.example.sdcardautoloadforandroidsetup.data.ScanTiming.restoreAtPhaseEnd(com.example.sdcardautoloadforandroidsetup.data.RunRestore.scanStillOff(app)))
            restoreScan("after the last install")
    }

    /**
     * Every APK install goes through here. Inside the install phase it only makes sure the scan is still paused (the safety
     * timer may have put it back on a very long phase); outside it, the scan is paused for this install and put back right after.
     */
    private suspend fun installApk(apk: ApkInfo, shizuku: Boolean): String? {
        // GammaOS fork (owner rule): never install over an app GammaOS put on the handheld.
        if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isProtected(app, apk.packageName.orEmpty())) return "it came with GammaOS, so RGF Setup leaves it as GammaOS set it"
        // Build 72c C16 pre-check (Rotate: Android keeps a 500 MB reserve, lowBytes=524288000, and needs about twice the APK while
        // installing): not even tried when it can't fit; the callers make it a skipped row with the "free some space" line.
        run {
            val size = try { apk.allPaths.sumOf { File(it).length() } } catch (_: Exception) { 0L }
            val free = try { android.os.StatFs(android.os.Environment.getDataDirectory().path).availableBytes } catch (_: Exception) { -1L }
            val data = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.setupDataBytes(apk.packageName) // 72j: RPCSX ~207 MB
            if (free >= 0 && !com.example.sdcardautoloadforandroidsetup.data.Build72cRules.spaceForInstall(free, size, data))
                return com.example.sdcardautoloadforandroidsetup.data.Build72cRules.installNoSpace(free, size, data)
        }
        val inPhase = installPhase
        val pausedNow = pauseScan(if (inPhase) "the installs" else "installing ${shownName(apk)}")
        try {
            val err = apkManager.install(apk, shizuku)
            // Owner, 27 Nov (final 69): low space said plainly. Android needs about twice the APK's size while installing.
            if (err != null && err.contains("INSUFFICIENT_STORAGE", true)) {
                val size = apk.allPaths.sumOf { File(it).length() }
                val free = try { android.os.StatFs(android.os.Environment.getDataDirectory().path).availableBytes } catch (_: Exception) { 0L }
                // Build 72c C16: Android also keeps its own reserve free (Rotate: refused with 754 MB free for a 219 MB APK), so
                // the line says Android refused, not a sum that looks wrong.
                return com.example.sdcardautoloadforandroidsetup.data.Build72cRules.installNoSpace(free, size)
            }
            return err
        } finally {
            if (com.example.sdcardautoloadforandroidsetup.data.ScanTiming.restoreAfterInstall(inPhase, pausedNow)) restoreScan("after installing ${shownName(apk)}")
        }
    }

    /** Puts Google's scan back as it was before the pause (also at start-up, if RGF Setup was closed mid-run). */
    private fun restoreScan(whenText: String = "") {
        // Directly (WRITE_SECURE_SETTINGS, no connection needed), else through the shell; read back before the mark goes.
        // Not "prefs": this runs from the constructor, before [prefs] (declared further down) exists (crash on start, RG557 21:04).
        val r = try { com.example.sdcardautoloadforandroidsetup.data.RunRestore.restoreScan(app, whenText) } catch (_: Exception) { null } ?: return
        addLog(r.first, r.second) // when still off, logResults also shows it on Results
    }

    /**
     * App start / return, no run going: grant the settings permission the first time there's a connection, put Google's
     * scan back, and clear build 69's Wi-Fi mark (fix 11: the mode itself is gone).
     */
    private fun startupRestore() {
        val rr = com.example.sdcardautoloadforandroidsetup.data.RunRestore
        if (!rr.grantTried && ShizukuShell.isReady && !rr.hasSecureGrant(app)) rr.also { it.grantTried = true }.ensureSecureGrant(app)?.let { android.util.Log.i("GoldenCard", "Secure-settings grant: $it") }
        rr.takeNote(app)?.let { (line, err) -> addLog(line, err) } // what the safety timer did while RGF Setup was closed
        if (rr.scanStillOff(app)) restoreScan("RGF Setup opened")
        try { rr.clearOldWifiMark(app) } catch (_: Exception) {}
    }

    fun refreshStorageAndPermissions() {
        // Not mid-run: coming back to RGF Setup during a run (it brings itself to the front) must not turn the scan back on early.
        if (!_uiState.value.isRunning && !_uiState.value.settingUp) viewModelScope.launch(Dispatchers.IO) {
            if (!_uiState.value.isRunning && !_uiState.value.settingUp) try { startupRestore() } catch (_: Exception) {}
        }
        viewModelScope.launch(Dispatchers.IO) {
            // Test 72a (Rotate, test 72: page 1 "No SD card found"): the games count used to run here, before this update, and
            // on a big card it never finished. Now the storage and permissions are shown first, always; the games count runs
            // on its own afterwards (scanGamesOnStorage) with a time limit, and can only change the summary and the auto pick.
            val volumes = try { storageHelper.getStorageVolumes() } catch (t: Throwable) {
                android.util.Log.e("GoldenCard", "refresh: storage list failed", t); emptyList() }
            val current = _uiState.value.selectedVolume
            // A run keeps the card it was started on, even if the card is away for a moment.
            val preferred = volumes.firstOrNull { it.path.absolutePath == current?.path?.absolutePath }
                ?: current?.takeIf { _uiState.value.isRunning }
                ?: try { storageHelper.getPreferredSetupVolume() } catch (t: Throwable) {
                    android.util.Log.e("GoldenCard", "refresh: preferred storage failed", t); volumes.firstOrNull() }
            val running = _uiState.value.isRunning
            val selected = preferred

            val hasAllFiles = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Environment.isExternalStorageManager()
                } else {
                    ContextCompat.checkSelfPermission(app, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                        PackageManager.PERMISSION_GRANTED
                }
            } catch (t: Throwable) { android.util.Log.e("GoldenCard", "refresh: all-files check failed", t); false }
            val hasInstall = try { app.packageManager.canRequestPackageInstalls() } catch (_: Throwable) { false }

            val shell = try { ShizukuShell.state() } catch (t: Throwable) {
                android.util.Log.e("GoldenCard", "refresh: shell state failed", t); _uiState.value.shizukuState }
            _uiState.update {
                it.copy(
                    volumes = volumes,
                    selectedVolume = selected,
                    hasAllFilesAccess = hasAllFiles,
                    hasInstallPackagesAccess = hasInstall,
                    shizukuState = shell
                )
            }
            android.util.Log.i("GoldenCard", "refresh: ${volumes.size} storage(s), selected ${selected?.path}, all files $hasAllFiles")
            // Owner item 7a: storage found by itself. Not looked at during a run (it keeps its card).
            if (!running) scanGamesOnStorage(volumes, autoPick = current == null && preferred != null, hasAllFiles)
            refreshRetroArchAccess()
            // Coming back to the app must not wipe a running or finished run's results.
            prefs.getBoolean("from_scratch", true).let { fs -> _uiState.update {
                if (it.isRunning || it.runFinished) it else it.copy(fromScratch = fs, steps = defaultSteps(fs), lookApply = if (it.fromScratch != fs) fs else it.lookApply)
            } }
            _uiState.update { it.copy(mediaFolder = prefs.getString("media_folder", "").orEmpty()) }
            applyConfirmedFolders() // build 71 (M16)
            _uiState.update { it.copy(raUser = ra.login?.user, raHardcore = ra.hardcore,
                dpadOnly = isDpadOnly(null), askSticks = com.example.sdcardautoloadforandroidsetup.data.Controllers.shouldAsk(userHasSticks(), android.os.Build.MODEL), askPlay = shouldAskPlay(),
                buttonLayout = buttonLayout().id) }
            _uiState.update { it.copy(tapHelperOn = com.example.sdcardautoloadforandroidsetup.data.TapHelper.isOn,
                tapHelperAuto = com.example.sdcardautoloadforandroidsetup.data.TapHelper.service == null && shell == ShizukuState.READY) }
            initWizard()
            if (!_uiState.value.isRunning && prefs.getBoolean("run_in_progress", false)) {
                _uiState.update { it.copy(interrupted = true) }
            }
            if (selected != null && hasAllFiles) {
                // Mid-run only the instructions are read (a new screen needs them); the run re-reads the card at its end.
                if (_uiState.value.isRunning) {
                    try { manifest = AppManifest.load(app, selected.path).first } catch (_: Exception) {}
                } else reloadCard(selected.path)
            }
        }
    }

    /** One games count at a time: refreshes that come while one runs don't start another. */
    private val gamesScanBusy = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Test 72a: the Welcome page's games line (owner item 7a), off the refresh's path. Each storage gets [GAMES_SCAN_MS] at
     * most (what was counted by then is shown); any error is logged and that storage shows "no games yet". With [autoPick]
     * (nothing chosen yet), when the chosen storage has no games and another has some, that one is chosen instead.
     */
    private fun scanGamesOnStorage(volumes: List<StorageVolumeInfo>, autoPick: Boolean, hasAllFiles: Boolean) {
        if (!gamesScanBusy.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val t0 = System.currentTimeMillis()
                val games = volumes.associate { v ->
                    v.path.absolutePath to try {
                        RomFolders.gamesOn(v.path.absolutePath, System.currentTimeMillis() + GAMES_SCAN_MS)
                    } catch (t: Throwable) { android.util.Log.e("GoldenCard", "games count failed on ${v.path}", t); emptyMap() }
                }
                android.util.Log.i("GoldenCard", "games count: ${System.currentTimeMillis() - t0} ms, " +
                    games.entries.joinToString { "${it.key} ${it.value.values.sum()}" })
                if (_uiState.value.isRunning) return@launch
                fun words(all: Map<String, Map<String, Int>>) = volumes.joinToString("; ") { v ->
                    val g = all[v.path.absolutePath].orEmpty()
                    val top = g.entries.sortedByDescending { it.value }.take(6).joinToString { "${romLabel(it.key).substringBefore(" (")} ${it.value}" }
                    v.label + ": " + if (g.isEmpty()) "no games yet"
                        else "systems: ${g.size}, games: ${g.values.sum()} ($top${if (g.size > 6) ", …" else ""})"
                }
                val summary = words(games)
                val now = _uiState.value.selectedVolume
                // 76y5 (owner, 7 Dec, Odin 3 Portal: "Games found on Internal Storage: chose it" with 24789 games on the card, its
                // count cut off by the time limit): a storage with its own games folder is never swapped away silently.
                val better = if (!autoPick || now == null || games[now.path.absolutePath].orEmpty().isNotEmpty() ||
                    RomFolders.romsRoot(now.path.absolutePath) != null) null
                    else volumes.filter { v -> games[v.path.absolutePath].orEmpty().isNotEmpty() }
                        .maxByOrNull { v -> games[v.path.absolutePath].orEmpty().values.sum() }
                _uiState.update { s ->
                    // Only if nothing was chosen meanwhile.
                    val pick = better?.takeIf { s.selectedVolume?.path?.absolutePath == now?.path?.absolutePath && !s.isRunning }
                    s.copy(gamesSummary = summary, selectedVolume = pick ?: s.selectedVolume)
                }
                if (better != null && hasAllFiles && _uiState.value.selectedVolume?.path?.absolutePath == better.path.absolutePath) {
                    addLog("Games found on ${better.label}: chose it")
                    reloadCard(better.path)
                }
                // 29 Dec (owner: know where all the games are before anything starts): the whole storage by the files in it, right after
                // the quick count, while the user is still on the first pages. The Welcome line then counts what it found too.
                if (hasAllFiles && !_uiState.value.isRunning) {
                    lookForGames(GAMES_LOOK_AGE_MS)
                    val all = volumes.associate { v -> v.path.absolutePath to try { RomFolders.gamesOn(v.path.absolutePath, System.currentTimeMillis() + GAMES_SCAN_MS) } catch (_: Exception) { emptyMap() } }
                    _uiState.update { s -> if (s.isRunning) s else s.copy(gamesSummary = words(all)) }
                }
            } catch (t: Throwable) {
                android.util.Log.e("GoldenCard", "games count failed", t)
            } finally { gamesScanBusy.set(false) }
        }
    }

    /**
     * 29 Dec: looks through every storage for games by the files in them ([com.example.sdcardautoloadforandroidsetup.data.GameScan]); a look younger than
     * [maxAgeMs] is kept. Waits for one already going. Each storage has [limitMs] at most.
     */
    private fun lookForGames(maxAgeMs: Long, limitMs: Long = GAMES_LOOK_MS) {
        val roots = (_uiState.value.volumes.map { it.path } + File(RomFolders.INTERNAL)).distinctBy { it.absolutePath }
        for (r in roots) try {
            val res = com.example.sdcardautoloadforandroidsetup.data.GameScan.look(r, limitMs, maxAgeMs)
            android.util.Log.i("GoldenCard", "games by file type on ${r.path}: ${res.found.entries.joinToString { "${it.key} ${it.value.games} ${it.value.dir.path}" }} (${res.folders} folders, ${res.ms} ms, complete ${res.complete})")
        } catch (t: Throwable) { android.util.Log.e("GoldenCard", "games by file type failed on ${r.path}", t) }
    }

    /** 29 Dec: the second look, while the run downloads its apps ([recheckGames]). */
    @Volatile private var gamesRecheck: kotlinx.coroutines.Job? = null

    /** Looks again with plenty of time while apps download; a console whose folder is now known gets it before its app is set up. */
    private fun recheckGames(card: String) {
        gamesRecheck = viewModelScope.launch(Dispatchers.IO) {
            try {
                val gs = com.example.sdcardautoloadforandroidsetup.data.GameScan
                fun folders() = com.example.sdcardautoloadforandroidsetup.data.FolderMap.systemsFor(folderMapPackages()).associateWith { RomFolders.findIn(RomFolders.chosenRoots[it] ?: card, it)?.absolutePath }
                val before = folders()
                lookForGames(0, 120_000)
                val changed = folders().filter { (s, d) -> d != before[s] && gs.folder(RomFolders.chosenRoots[s] ?: card, s)?.absolutePath == d }
                if (changed.isEmpty()) addLog("Games looked for again during the downloads: nothing new")
                else { addLog("Games looked for again during the downloads: " + changed.entries.joinToString { "${romLabel(it.key)} is in ${it.value}" }); buildFolderMap(card) }
            } catch (e: Exception) { android.util.Log.e("GoldenCard", "second games look failed", e) }
        }
    }

    fun selectVolume(volume: StorageVolumeInfo) {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(selectedVolume = volume) }
        addLog("Selected ${volume.label} (${volume.path.absolutePath})")
        viewModelScope.launch(Dispatchers.IO) { reloadCard(volume.path) }
    }

    /** Re-reads the manifest, APKs, saved settings and BIOS report from the card. */
    private fun reloadCard(sdRoot: File) {
        try {
            val (m, source) = AppManifest.load(app, sdRoot)
            manifest = m
            // Build 72b item 1: a card APK of a manifest app is shown by the manifest's name, never its own label ("Xemu Android").
            val apks = apkManager.scanApks(sdRoot).map { a -> m.apps.firstOrNull { it.packageName == a.packageName }?.name?.let { a.copy(appName = it) } ?: a }
            val profile = AppManifest.deviceProfileName()
            val saved = File(sdRoot, "AutoSetup/configs").listFiles()?.filter { it.isDirectory && (it.list()?.isNotEmpty() == true) }
                ?.map { it.name }?.sorted().orEmpty()
            _uiState.update { s ->
                s.copy(savedSetups = saved, restoreProfile = (prefs.getString("restore_profile", null) ?: s.restoreProfile).takeIf { it in saved }
                    ?: saved.firstOrNull { it.equals(profile, true) } ?: saved.firstOrNull { it != "default" } ?: saved.firstOrNull().orEmpty())
            }
            val found = keyFiles(sdRoot)
            val rows = m.apps.map { a ->
                AppRowState(
                    id = a.id,
                    name = a.name,
                    packageName = a.packageName,
                    isInstalled = apkManager.isPackageInstalled(a.packageName),
                    apkFound = apks.any { it.packageName == a.packageName },
                    hasSavedSettings = configDeployer.hasSavedSettings(sdRoot, a.id, profile),
                    installOnly = a.installOnly,
                    manualSteps = if (tapDone(a.packageName)) emptyList() else a.manual.map { FirmwareFinder.fill(it, found) }
                )
            }
            val bios = biosDeployer.scan(sdRoot, m).report
            _uiState.update { it.copy(manifestSource = source, apps = rows, apks = apks, biosReport = bios,
                firmware = found.mapValues { e -> e.value.absolutePath }) }
        } catch (e: Exception) {
            addLog("Couldn't read the card: ${e.localizedMessage}", true)
        }
    }

    // ---------------- The step-by-step wizard ----------------

    @Volatile private var wizardReady = false

    /** 76j: the handheld's closest known profile, when the model is not known (or the dev hook pretends so). Null/false = behave exactly as before. */
    @Volatile private var guessPlan: com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Plan? = null

    /** Reads the fingerprint, finds the nearest known handheld and (for an unknown one) keeps the plan the steps follow; returns the plain sentence. */
    private fun computeHandheldGuess(tier: Int, log: Boolean): String = try {
        val hm = com.example.sdcardautoloadforandroidsetup.data.HandheldMatch
        val pretend = prefs.getBoolean("force_unknown", false)
        com.example.sdcardautoloadforandroidsetup.data.Controllers.pretendUnknown = pretend
        val cfg = app.resources.configuration
        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MANUFACTURER.orEmpty() else ""
        val makerMali = listOf("mediatek", "unisoc", "spreadtrum", "rockchip", "allwinner", "amlogic").any { soc.contains(it, true) || Build.HARDWARE.contains(it, true) || Build.MANUFACTURER.contains(it, true) }
        // The GPU from its own name when it can be read; else the chip maker (Qualcomm = Adreno, MediaTek/Unisoc/Rockchip/... = Mali).
        val gl = com.example.sdcardautoloadforandroidsetup.data.GlRenderer.read()
        val gpu = hm.gpuFamily(gl, isAdrenoHeuristic).let { if (it == com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Gpu.OTHER && makerMali) com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Gpu.MALI else it }
        val pads = try { android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }.map { padInfo(it) } } catch (_: Exception) { emptyList() }
        val pad = com.example.sdcardautoloadforandroidsetup.data.Controllers.choose(pads)
        val su = listOf("/system/xbin/su", "/system/bin/su", "/sbin/su", "/product/bin/su").any { java.io.File(it).exists() }
        val access = when { com.example.sdcardautoloadforandroidsetup.data.PServer.available() -> "root service (PServer)"; su -> "su present"; else -> "none" }
        // 23 Dec (Duo Lite after its GammaOS update: ro.product.model "GammaOS Next Lite" was guessed as a Classic): on GammaOS the
        // handheld's own name (ro.gammaos.device) is what the profiles are matched on.
        val model = if (pretend) "" else com.example.sdcardautoloadforandroidsetup.data.GammaOs.deviceName()?.substringBefore(" (GammaOS")?.takeIf { !it.endsWith("handheld") } ?: Build.MODEL.orEmpty()
        val fp = com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Fingerprint(model, Build.VERSION.SDK_INT, gpu, tier, cfg.smallestScreenWidthDp * cfg.densityDpi / 160,
            dpadOnly = com.example.sdcardautoloadforandroidsetup.data.Controllers.dpadOnlyByModel(Build.MODEL.orEmpty()),
            builtInPad = pad != null && !pad.external, hasCard = null, access = access,
            touch = app.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN))
        val m = hm.nearest(fp)
        val plan = hm.plan(fp, m)
        guessPlan = if (hm.actOnGuess(m)) plan else null
        if (log) {
            addLog(hm.fingerprintLine(fp) + if (gl.isNotEmpty()) " [GPU: $gl]" else "")
            if (guessPlan != null) hm.decisionLines(fp, m, plan).forEach { addLog(it) } else addLog("Handheld known: ${m.profile.name}; steps run as before")
        }
        hm.plainLine(fp, m).orEmpty()
    } catch (_: Exception) { guessPlan = null; "" }

    /** First time only: what this handheld is, its power level, and the remembered wizard choices. */
    private fun initWizard() {
        if (wizardReady) return
        wizardReady = true
        loadResults()
        val d = DeviceInfo.detect(app)
        val tier = prefs.getInt("wizard_tier", d.tier)
        // 76i/76j: a handheld RGF Setup does not know is set up like the closest known one, and the pages and the log say so.
        val guess = computeHandheldGuess(d.tier, log = false)
        _uiState.update {
            it.copy(deviceName = d.name, deviceChip = d.chip + if (d.knownChip) "" else " (not in RGF Setup's list)", handheldGuess = guess, tier = tier, detectedTier = d.tier,
                showAdvanced = prefs.getBoolean("show_advanced", false),
                lookShape = savedShape(), lookShaderSet = savedShaderSet(tier), lookResolution = prefs.getBoolean("look_resolution", true),
                gameCovers = prefs.getBoolean("game_covers", true),
                speakerEqOffered = com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.offered(Build.MODEL),
                dualScreenOffered = com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.offered(Build.MODEL, try { (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).displays.size } catch (_: Exception) { 1 }),
                speakerEq = com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.offered(Build.MODEL) && prefs.getBoolean("speaker_eq", false),
                makeFolders = prefs.getBoolean("make_folders", true),
                esdeFolders = prefs.getBoolean("esde_folders", false),
                esdeTheme = prefs.getBoolean("esde_theme", true),
                gpuDriver = GpuDriver.saved(prefs.getString("gpu_driver", null)), gpuDrivers = if (isAdreno) GpuDriver.choices() else emptyList(),
                lookFastForward = prefs.getBoolean("look_ff", true), coverOn = prefs.getBoolean("cover_on", true), skipScan = prefs.getBoolean("skip_scan", true),
                updateCheck = prefs.getBoolean("update_check", true))
        }
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.onNote = { text, problem -> addLog(text, problem) }
        // 23 Dec: a file copied into Download by a script is indexed so Android's picker lists it (as showInDownloads).
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.indexFile = { path ->
            val done = java.util.concurrent.CountDownLatch(1)
            try {
                android.media.MediaScannerConnection.scanFile(app, arrayOf(path), null) { _, _ -> done.countDown() }
                done.await(5, java.util.concurrent.TimeUnit.SECONDS)
            } catch (_: Exception) {}
        }
        addLog("RGF Setup $appVersion")
        computeHandheldGuess(d.tier, log = true)
        if (guess.isNotEmpty()) addLog(guess)
        addLog("This handheld: ${d.name}, ${d.chip} (${DeviceInfo.TIER_NAMES[tier]} power${if (d.knownChip) "" else ", guessed"})")
        checkForUpdate()
        suggestSystems(tier)
    }

    private fun installed(pkg: String) = apkManager.isPackageInstalled(pkg)

    /** Ticks the systems this power level plays well (or already has an app installed) and the usual front ends. */
    private fun suggestSystems(tier: Int) {
        val sys = prefs.getStringSet("wizard_systems", null) ?: DeviceInfo.SYSTEMS
            .filter { g -> (g.tier <= tier && !DeviceInfo.needsMoreMemory(g.key, DeviceInfo.ramGb(app))) || g.packages.any(::installed) }.map { it.key }.toSet()
        // No front end is ticked for the user (owner, 26 Nov): they pick their own; ES-DE then asks for its APK.
        val fe = prefs.getStringSet("wizard_frontends", null) ?: emptySet()
        _uiState.update { it.copy(systemsOn = sys, frontEndsOn = fe) }
    }

    /**
     * The setup log with this handheld's make, model, chip, Android version and installed emulators, for a tester
     * to send. The RetroAchievements name, gamer name and card ids are taken out; there are no passwords or tokens
     * in it. Null if it failed.
     */
    /** 72u: [exportLog] off the main thread; [then] runs on the main thread with the file. */
    fun exportLogThen(then: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = exportLog() ?: return@launch
            withContext(Dispatchers.Main) { then(f) }
        }
    }

    fun exportLog(): File? = try {
        val dir = File(app.cacheDir, "export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        File(dir, "RGFSetup-log-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.txt").apply { writeText(exportText()) }
    } catch (e: Exception) { addLog("Couldn't export the log (${e.localizedMessage})", true); null }

    /**
     * 1.0.1 (REMOTE_TRIAGE_TOOLKIT tool 1): "Export diagnostics". One zip with summary.txt, the run log, the device report and
     * the blackbox traces (text only, no pictures), every file redacted by [com.example.sdcardautoloadforandroidsetup.data.Redact].
     * It is saved to the Download folder and handed to [then] for Android's share list. If the zip can't be made, the plain
     * log is shared as before.
     */
    fun exportDiagnosticsThen(then: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = exportDiagnostics() ?: exportLog() ?: return@launch
            withContext(Dispatchers.Main) { then(f) }
        }
    }

    fun exportDiagnostics(): File? = try {
        val diag = com.example.sdcardautoloadforandroidsetup.data.Diagnostics
        val known = redactKnown()
        fun part(what: String, make: () -> String): String = try { make() } catch (e: Exception) { "$what: couldn't be read (${e.localizedMessage})\n" }
        val entries = mutableListOf<Pair<String, String>>()
        entries += "summary.txt" to part("summary") { diag.summaryText(diagSummary()) }
        entries += "run-log.txt" to part("run log") { exportText() }
        // No shell command while Set Up is running or when nothing is connected: the report then uses what is already known.
        entries += "device-report.txt" to part("device report") { deviceReportText(shell = !_uiState.value.isRunning && ShizukuShell.backendName.isNotEmpty()) }
        val roots = (_uiState.value.volumes.map { it.path } + File(RomFolders.INTERNAL)).distinctBy { it.absolutePath }
        for (root in roots) for (sub in listOf("", "previous/")) {
            val files = try { File(root, "AutoSetup/blackbox/$sub").listFiles() } catch (_: Exception) { null } ?: continue
            for (f in files.filter { it.isFile && it.name.endsWith(".txt") }.sortedBy { it.name })
                entries += "blackbox/$sub${f.name}" to part(f.name) { f.readText().takeLast(200_000) }
        }
        // 1.1 slice 1: what each box in an app's way said (text only, the newest 30).
        for (root in roots) (try { File(root, "AutoSetup/popups").listFiles() } catch (_: Exception) { null }).orEmpty()
            .filter { it.isFile && it.name.endsWith(".txt") }.sortedByDescending { it.lastModified() }.take(30)
            .forEach { f -> entries += "popups/${f.name}" to part(f.name) { f.readText().takeLast(20_000) } }
        val dir = File(app.cacheDir, "export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val zip = File(dir, diag.zipName())
        diag.zip(zip.outputStream(), entries, known)
        try {
            val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
            zip.copyTo(File(downloads, zip.name), overwrite = true)
            addLog("Saved ${zip.name} to the Download folder")
        } catch (e: Exception) { addLog("Couldn't save ${zip.name} to the Download folder (${e.localizedMessage}). It can still be shared.", true) }
        zip
    } catch (e: Exception) { addLog("Couldn't export the diagnostics (${e.localizedMessage})", true); null }

    /** What summary.txt of [exportDiagnostics] is made from. Reads only what Android gives any app: no shell command. */
    private fun diagSummary(): com.example.sdcardautoloadforandroidsetup.data.Diagnostics.Summary {
        val diag = com.example.sdcardautoloadforandroidsetup.data.Diagnostics
        val s = _uiState.value
        val displays = try {
            (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).displays
                .map { "${it.displayId} ${it.name} ${it.mode.physicalWidth}x${it.mode.physicalHeight}" }
        } catch (_: Exception) { emptyList() }
        val roots = (s.volumes.map { it.path } + File(RomFolders.INTERNAL)).distinctBy { it.absolutePath }
        val installed = try { app.packageManager.getInstalledPackages(0).map { it.packageName } } catch (_: Exception) { emptyList() }
        val accessibility = try {
            android.provider.Settings.Secure.getString(app.contentResolver, "enabled_accessibility_services").orEmpty().split(':').filter { it.isNotBlank() }
        } catch (_: Exception) { emptyList() }
        return com.example.sdcardautoloadforandroidsetup.data.Diagnostics.Summary(
            rgfVersion = appVersion, maker = Build.MANUFACTURER, model = Build.MODEL, device = Build.DEVICE, product = Build.PRODUCT,
            android = Build.VERSION.RELEASE, sdk = Build.VERSION.SDK_INT, buildDisplay = Build.DISPLAY, fingerprint = Build.FINGERPRINT,
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(), gpu = gpuRenderer(), displays = displays,
            storages = roots.map { com.example.sdcardautoloadforandroidsetup.data.Diagnostics.Storage(it.absolutePath, try { it.usableSpace } catch (_: Exception) { 0L }, try { it.totalSpace } catch (_: Exception) { 0L }) },
            apps = s.apps.map { com.example.sdcardautoloadforandroidsetup.data.Diagnostics.AppVersion(it.name, it.packageName, if (apkManager.isPackageInstalled(it.packageName)) installedVersion(it.packageName) else null) },
            overlays = diag.overlays(installed), accessibility = accessibility,
        )
    }

    /**
     * The GPU's maker, name and driver version as OpenGL reports them, read on a 1x1 off-screen surface of its own
     * (no shell, no permission). The display connection is shared with the app's own drawing, so it is never closed here.
     */
    private fun gpuRenderer(): String = try {
        val egl = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY)
        val ver = IntArray(2)
        check(android.opengl.EGL14.eglInitialize(egl, ver, 0, ver, 1))
        val configs = arrayOfNulls<android.opengl.EGLConfig>(1); val n = IntArray(1)
        android.opengl.EGL14.eglChooseConfig(egl, intArrayOf(android.opengl.EGL14.EGL_RENDERABLE_TYPE, android.opengl.EGL14.EGL_OPENGL_ES2_BIT,
            android.opengl.EGL14.EGL_SURFACE_TYPE, android.opengl.EGL14.EGL_PBUFFER_BIT, android.opengl.EGL14.EGL_NONE), 0, configs, 0, 1, n, 0)
        check(n[0] > 0)
        val ctx = android.opengl.EGL14.eglCreateContext(egl, configs[0], android.opengl.EGL14.EGL_NO_CONTEXT,
            intArrayOf(android.opengl.EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, android.opengl.EGL14.EGL_NONE), 0)
        val surface = android.opengl.EGL14.eglCreatePbufferSurface(egl, configs[0],
            intArrayOf(android.opengl.EGL14.EGL_WIDTH, 1, android.opengl.EGL14.EGL_HEIGHT, 1, android.opengl.EGL14.EGL_NONE), 0)
        try {
            check(android.opengl.EGL14.eglMakeCurrent(egl, surface, surface, ctx))
            listOf(android.opengl.GLES20.GL_VENDOR, android.opengl.GLES20.GL_RENDERER, android.opengl.GLES20.GL_VERSION)
                .joinToString(", ") { android.opengl.GLES20.glGetString(it).orEmpty() }
        } finally {
            android.opengl.EGL14.eglMakeCurrent(egl, android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_CONTEXT)
            android.opengl.EGL14.eglDestroySurface(egl, surface)
            android.opengl.EGL14.eglDestroyContext(egl, ctx)
        }
    } catch (_: Throwable) { "not read" }

    /** The text of [exportLog]: also what a run leaves on the card. */
    /**
     * Build 71 (RUN70 M15): the handheld block every exported log starts with, so a log can answer the next question: each
     * storage and where its games, BIOS and Download folders are; the games and BIOS folders this run uses; each input device
     * with its gamepad source, buttons and sticks, and which one is the pad; the sticks answer.
     */
    private fun handheldBlock(): String = try {
        buildString {
            val roots = (_uiState.value.volumes.map { it.path } + File(RomFolders.INTERNAL)).distinctBy { it.absolutePath }
            for (r in roots) {
                val roms = RomFolders.romsRoot(r.absolutePath)
                val bios = com.example.sdcardautoloadforandroidsetup.data.BiosFolders.dirOn(r)
                val dl = com.example.sdcardautoloadforandroidsetup.data.BiosFolders.child(r, "Download")
                appendLine("storage ${r.absolutePath}: games ${roms?.absolutePath ?: "none"}${roms?.let { " (${RomFolders.gamesIn(it)} games)" } ?: ""} | bios ${bios?.absolutePath ?: "none"} | Download ${if (dl != null) "yes" else "no"}")
            }
            val sd = _uiState.value.selectedVolume?.path
            if (sd != null) {
                appendLine("folders used: games ${RomFolders.frontEndRoot(sd.absolutePath)?.absolutePath ?: "none"} | BIOS ${com.example.sdcardautoloadforandroidsetup.data.BiosFolders.dir(sd)?.absolutePath ?: "none"} | keys and firmware ${prefs.getString("confirmed_fw", null) ?: "found where they are"}" + (if (prefs.getString("confirmed_games", null) != null || prefs.getString("confirmed_bios", null) != null) " (confirmed on Your folders)" else ""))
            }
            val pad = builtInPad()
            for (d in android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }.filter { !it.isVirtual }) {
                val i = padInfo(d)
                val js = android.view.InputDevice.SOURCE_JOYSTICK
                val sticks = listOf(android.view.MotionEvent.AXIS_X to "X", android.view.MotionEvent.AXIS_Y to "Y", android.view.MotionEvent.AXIS_Z to "Z", android.view.MotionEvent.AXIS_RZ to "RZ")
                    .filter { d.getMotionRange(it.first, js) != null }.joinToString("") { it.second }
                if (!i.gamepadSource && i.face == 0 && !i.dpad) continue
                appendLine("input \"${d.name}\": gamepad ${i.gamepadSource}, face ${i.face}, shoulders ${i.shoulders}, start/select ${i.startSelect}, d-pad ${i.dpad}, axes ${sticks.ifEmpty { "none" }}, external ${android.os.Build.VERSION.SDK_INT >= 29 && d.isExternal}${if (pad?.id == d.id) " <- the pad" else ""}")
            }
            appendLine("model ${Build.MODEL}: D-pad only ${isDpadOnly(pad)} (table ${com.example.sdcardautoloadforandroidsetup.data.Controllers.dpadOnlyByModel(Build.MODEL) ?: "not listed"}, answer ${prefs.getString("has_sticks", null) ?: "none"})")
        }
    } catch (e: Exception) { "handheld block: ${why(e)}\n" }

    private fun exportText(): String {
        val s = _uiState.value
        return scrub(buildString {
            appendLine("RGF Setup log, ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}")
            val info = try { app.packageManager.getPackageInfo(app.packageName, 0) } catch (_: Exception) { null }
            appendLine("app ${info?.versionName} updated ${info?.lastUpdateTime?.let { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(it)) }}")
            appendLine("${s.deviceName} | ${s.deviceChip} | ${DeviceInfo.TIER_NAMES[s.tier]} | Android ${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT})")
            appendLine("${Build.MANUFACTURER} ${Build.MODEL} | board ${Build.BOARD} | hardware ${Build.HARDWARE} | memory ${String.format(Locale.US, "%.1f", ramGb)} GB")
            val dm = com.example.sdcardautoloadforandroidsetup.data.MainScreen.known
            appendLine("main screen ${dm?.let { "${it.width}x${it.height}, ${it.dpi} dpi" } ?: "not read yet"}, font ${app.resources.configuration.fontScale}")
            val language = try { android.content.res.Resources.getSystem().configuration.locales.get(0)?.toLanguageTag() } catch (_: Exception) { null }
            val displays = try {
                (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).displays
                    .joinToString { "${it.displayId} ${it.name} ${it.mode.physicalWidth}x${it.mode.physicalHeight}" }
            } catch (_: Exception) { "?" }
            appendLine("system language $language | displays $displays")
            appendLine("connection ${ShizukuShell.backendName.ifEmpty { "none" }} | all files ${s.hasAllFilesAccess} | accessibility helper ${s.tapHelperOn}")
            appendLine("installed: " + s.apps.filter { it.isInstalled }.joinToString { it.name })
            append(handheldBlock())
            appendLine("steps: " + s.steps.joinToString { "${it.title}=${it.status} ${it.details}".trim() })
            appendLine()
            for (name in listOf("setup-log.old.txt", "setup-log.txt")) {
                val f = File(app.getExternalFilesDir(null), name)
                if (f.isFile) appendLine(f.readText().takeLast(1_000_000))
            }
        })
    }

    /**
     * [text] as it may leave the handheld. 1.0.1: every exported text (log, device report, blackbox traces, diagnostics) goes
     * through the one redaction function, [com.example.sdcardautoloadforandroidsetup.data.Redact.text].
     */
    private fun scrub(text: String): String = com.example.sdcardautoloadforandroidsetup.data.Redact.text(text, redactKnown())

    /** What this handheld knows to be private, for [scrub]; also kept in Redact.known for code without the app's state. */
    private fun redactKnown(): com.example.sdcardautoloadforandroidsetup.data.Redact.Known {
        val s = _uiState.value
        return com.example.sdcardautoloadforandroidsetup.data.Redact.Known(
            deviceName = try { android.provider.Settings.Global.getString(app.contentResolver, "device_name") } catch (_: Exception) { null },
            modelNames = listOf(Build.MODEL, Build.MANUFACTURER, Build.BRAND, Build.DEVICE, Build.PRODUCT, s.deviceName, "${Build.MANUFACTURER} ${Build.MODEL}").filter { !it.isNullOrBlank() },
            raUser = ra.login?.user, raToken = ra.login?.token, gamerName = prefs.getString("gamertag", null),
            cardIds = s.volumes.filter { it.isSdCard }.map { it.path.name },
            keepVersions = (s.apps.map { installedVersion(it.packageName) } + appVersion).filter { it.isNotBlank() }.toSet(),
        ).also { com.example.sdcardautoloadforandroidsetup.data.Redact.known = it }
    }

    /**
     * 1.0.0 (owner, 1 Dec): this app's version as installed ("1.0.0" on the release). BuildConfig's version name is not used:
     * the release's version is set on its output, so BuildConfig still says the test name.
     */
    val appVersion: String by lazy {
        try { app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty() } catch (_: Exception) { "" }
    }

    /**
     * 1.0.1 (owner, 1 Dec): at most once a day, asks GitHub whether a newer RGF Setup is out (UpdateCheck). A newer one is kept
     * so the banner shows on every launch until the app is updated; nothing is shown when the check is off or finds nothing.
     */
    private fun checkForUpdate(force: Boolean = false) {
        if (!prefs.getBoolean("update_check", true)) { _uiState.update { it.copy(updateAvailable = "", updateUrl = "") }; return }
        val known = prefs.getString("update_tag", null).orEmpty()
        if (com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.newer(appVersion, known))
            _uiState.update { it.copy(updateAvailable = known.removePrefix("v"), updateUrl = prefs.getString("update_url", null) ?: com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.PAGE) }
        val now = System.currentTimeMillis()
        if (!force && !com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.due(prefs.getLong("update_checked_at", 0L), now)) return
        viewModelScope.launch(Dispatchers.IO) {
            val got = com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.latest() ?: return@launch
            prefs.edit().putLong("update_checked_at", now).putString("update_tag", got.first).putString("update_url", got.second).apply()
            if (com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.newer(appVersion, got.first)) {
                addLog("RGF Setup ${got.first.removePrefix("v")} is available: ${got.second}")
                _uiState.update { it.copy(updateAvailable = got.first.removePrefix("v"), updateUrl = got.second) }
            } else _uiState.update { it.copy(updateAvailable = "", updateUrl = "") }
        }
    }

    /** The Info page switch for the daily update check. */
    fun setUpdateCheck(on: Boolean) {
        prefs.edit().putBoolean("update_check", on).apply()
        _uiState.update { it.copy(updateCheck = on) }
        checkForUpdate(force = on)
    }

    /** This handheld's memory, as Android reports it. */
    private val ramGb: Double by lazy {
        try {
            val mi = android.app.ActivityManager.MemoryInfo()
            (app.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
            mi.totalMem / (1024.0 * 1024 * 1024)
        } catch (_: Exception) { 0.0 }
    }

    /**
     * "This isn't my handheld": saves what Android reports about this device (maker, model, chip codes,
     * screen, RAM, controllers) to AutoSetup/device-report.txt on the card, so it can be added to
     * Golden Card's list. Nothing personal (no serial numbers, accounts or IDs) is written.
     */
    fun saveDeviceReport() {
        val sd = _uiState.value.selectedVolume?.path ?: run { addLog("No SD card found", true); return }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                File(sd, "AutoSetup").mkdirs(); File(sd, "AutoSetup/device-report.txt").writeText(scrub(deviceReportText(shell = true)))
                addLog("Saved this handheld's details to AutoSetup/device-report.txt on the card. Send it to add it to RGF Setup's list.")
            } catch (e: Exception) { addLog("Couldn't save the device report (${e.localizedMessage})", true) }
        }
    }

    /** The text of the device report. [shell] false: nothing is asked of the shell (screen as last read, no chip properties). */
    private fun deviceReportText(shell: Boolean): String {
        val dm = if (shell) com.example.sdcardautoloadforandroidsetup.data.MainScreen.size() else com.example.sdcardautoloadforandroidsetup.data.MainScreen.known
            val mi = android.app.ActivityManager.MemoryInfo().also {
                (app.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(it)
            }
            val pads = android.view.InputDevice.getDeviceIds().toList().mapNotNull { id -> android.view.InputDevice.getDevice(id) }
                .filter { d -> (d.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD }
                .joinToString { "${it.name} (${it.vendorId}:${it.productId})" }
        fun p(k: String) = if (!shell) "not read" else try { ShizukuShell.run("getprop $k").text.trim() } catch (_: Exception) { "" }
            val s = _uiState.value
        return buildString {
                appendLine("RGF Setup device report (${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())})")
                appendLine("Detected as: ${s.deviceName} · ${s.deviceChip} · ${DeviceInfo.TIER_NAMES[s.tier]}")
                appendLine("manufacturer=${Build.MANUFACTURER} brand=${Build.BRAND} model=${Build.MODEL} device=${Build.DEVICE} product=${Build.PRODUCT}")
                appendLine("board=${Build.BOARD} hardware=${Build.HARDWARE} android=${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT})")
                if (Build.VERSION.SDK_INT >= 31) appendLine("soc=${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
                appendLine("ro.soc.model=${p("ro.soc.model")} ro.board.platform=${p("ro.board.platform")} ro.hardware.chipname=${p("ro.hardware.chipname")}")
                appendLine("screen=${dm?.let { "${it.width}x${it.height} px, ${it.dpi} dpi" } ?: "not read yet"}, font scale ${app.resources.configuration.fontScale}")
                appendLine("ram=%.1f GB".format(mi.totalMem / (1024.0 * 1024 * 1024)))
                appendLine("controllers=$pads")
        }
    }

    fun setAdvanced(on: Boolean) {
        prefs.edit().putBoolean("show_advanced", on).apply()
        _uiState.update { it.copy(showAdvanced = on, pickerOpen = false) }
    }

    // ---------------- Game artwork (a step of its own, after Set Up) ----------------

    /** What the last look at the card found, by folder. */
    private val artPlan = java.util.concurrent.ConcurrentHashMap<String, List<com.example.sdcardautoloadforandroidsetup.data.ArtJob>>()
    @Volatile private var artMissing: Map<String, List<String>> = emptyMap()

    // ---------------- Tabs ----------------

    fun setTab(tab: AppTab) {
        val s = _uiState.value
        if (s.settingUp || s.art.running || s.art.connecting || s.tab == tab) return
        if (s.isRunning && s.art.scanning.isEmpty()) return
        if (s.art.scanning.isNotEmpty()) RunControl.requestStop() // a look at the card starts again next time
        _uiState.update { it.copy(tab = tab, resultsOpen = false, logOpen = false, pickerOpen = false) }
        openArt(tab == AppTab.ARTWORK)
        if (tab == AppTab.APPS) loadApps()
    }

    @Volatile private var appsFetched = false

    /** The Apps tab's list: the saved one at once, then the newest (once a session). */
    fun loadApps() {
        if (_uiState.value.settingUp) return
        viewModelScope.launch(Dispatchers.IO) {
            fun show(list: PickerList) {
                if (_uiState.value.isRunning) return
                pickerApps = list.apps
                _uiState.update { s -> s.copy(pickerLoading = false, pickerRows = list.apps.filterNot { com.example.sdcardautoloadforandroidsetup.data.AppSections.hidden(categoryOf(it), it.id) }.map { pickerRow(it, list.golden) }) }
            }
            try {
                show(pickerList(cachedPack()))
                if (!appsFetched) {
                    val text = downloader.fetchLatestPack(log)
                    if (text != null) {
                        appsFetched = true
                        try { packCache()?.writeText(text) } catch (_: Exception) {}
                        show(pickerList(text))
                    }
                }
            } catch (e: Exception) { addLog("Couldn't read the app list: ${e.localizedMessage}", true) }
        }
    }

    /**
     * ES-DE's APK has been chosen. 1.0.0 (StrictMode, RP6 72u: 40 disk reads from drawing the front-end page): the answer is
     * kept and refreshed only when the file is copied ([esdeChanged]), so drawing reads no disk.
     */
    fun esdeReady(): Boolean = esdeHave ?: esdeFile.isFile.also { esdeHave = it }

    @Volatile private var esdeHave: Boolean? = null

    /** After the chosen ES-DE file is written or removed. */
    private fun esdeChanged() { esdeHave = try { esdeFile.isFile } catch (_: Exception) { null } }

    /** Build 72b item 7 (RP6): an installed ES-DE is tickable without a file (only a new install needs the user's APK). */
    fun esdeInstalled(): Boolean = installed(ESDE_ID)

    /** One app from the Apps tab: installed, and set up too if [setUp]. */
    /** Extras tab: installs an app from its GitHub page (Recompa, UniPatcher) the same way as a link added in Choose apps. */
    fun installExtra(url: String) {
        val s = _uiState.value
        if (s.isRunning) return
        if (!s.canRun) { _uiState.update { it.copy(pickerMessage = "Connect first: press Connect above.") }; return }
        _uiState.update { it.copy(pickerMessage = "Finding the newest version…") }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val a = downloader.fromLink(url)
                if (pickerApps.none { it.id == a.id }) {
                    pickerApps = inListOrder(pickerApps + a)
                    prefs.edit().putStringSet("links", prefs.getStringSet("links", emptySet()).orEmpty() + a.url).apply()
                }
                withContext(Dispatchers.Main) { installApp(a.id, false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(pickerMessage = "Couldn't find it at ${url.removePrefix("https://")} (${e.localizedMessage})") }
            }
        }
    }

    /**
     * "Update this handheld" (owner, 27 Nov; GoldenCardBuild/ENGINE_UPDATE_MODE.md): every installed app on the list is updated
     * to its newest release (nightlies too), then its best-practice settings are applied again (its steps repeated, settings the
     * owner changed by hand reset). Nothing new is installed, nothing uninstalled, saves never touched; [UPDATE_NEVER] apps
     * aren't touched at all.
     */
    fun updateHandheld() {
        val s = _uiState.value
        if (s.isRunning) return
        if (!s.canRun) { _uiState.update { it.copy(pickerMessage = "Connect first: finish the Access page.") }; return }
        runScope.launch {
            _uiState.update { it.copy(pickerMessage = "Looking at the apps on this handheld…") }
            try { loadPicker(ticks = false) } catch (e: Exception) { addLog("Couldn't read the app list (${why(e)})", true); return@launch }
            val ids = pickerApps.filter { a -> val p = pkgForId(a.id); installed(p) && p !in UPDATE_NEVER }.map { it.id }.toSet()
            if (ids.isEmpty()) { _uiState.update { it.copy(pickerMessage = "None of the apps on the list is installed here.") }; return@launch }
            setFromScratch(true)
            _uiState.update { it.copy(pickerSelected = ids, pickerOnly = true, pickerForPlan = false, pickerMessage = "") }
            installOnlyRun = false
            useOwnApks = false
            updateRun = true
            addLog("Update this handheld: ${ids.size} installed app(s) on the list")
            // The user's own installs are ticked "set up too" from the start: this mode puts best practice back on all of them.
            askRaThen(false, ownedApps().map { it.packageName }.toSet(), { _uiState.value.pickerSelected }) { confirmPickerNow() }
        }
    }

    /**
     * Updates one installed app to its newest release: same signer only (another key would need an uninstall = data lost: never),
     * newer version code, or for a nightly the same code with a different APK. `pm install -r` keeps its data and install time.
     */
    private suspend fun updateOne(a: ObtainiumApp, shown: String, dir: File, shizuku: Boolean): RunStatus {
        val pkg = pkgForId(a.id)
        if (a.id == ESDE_ID || a.id.startsWith("link:")) {
            result(shown, pkg, "update", RunStatus.LEFT_ALONE, "update it from your own APK"); return RunStatus.LEFT_ALONE }
        if (pkg in FROM_PLAY) { result(shown, pkg, "update", RunStatus.LEFT_ALONE, "the Play Store keeps it updated"); return RunStatus.LEFT_ALONE }
        val pm = app.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val have = pm.getPackageInfo(pkg, flags)
        val nightly = a.raw.optJSONObject("additionalSettings")?.optBoolean("useLatestAssetDateAsReleaseDate", false) == true ||
            a.raw.optString("additionalSettings").contains("\"useLatestAssetDateAsReleaseDate\":true")
        _uiState.update { it.copy(runningLabel = "Looking for an update to ${a.name}") }
        val res = downloader.resolve(a)
        fun norm(v: String) = v.lowercase().removePrefix("v").replace(Regex("[^0-9a-z.]"), "")
        if (!nightly && res.version.isNotBlank() && norm(res.version) == norm(have.versionName.orEmpty())) {
            result(shown, pkg, "update", RunStatus.DONE, "up to date (${have.versionName})"); return RunStatus.DONE }
        val file = File(dir, safeFileName(a.name) + "-update.apk")
        try {
            val total = try { downloader.remoteSize(res.url) } catch (_: Exception) { -1L }
            var done = 0L
            downloader.downloadWithRetry(res.url, file) { n ->
                checkStop(); done += n
                _uiState.update { it.copy(runningLabel = "Downloading ${a.name}: ${done / (1024 * 1024)}${if (total > 0) " of ${total / (1024 * 1024)}" else ""} MB") }
            }
            val info = apkManager.readApkFile(file)
            val arch = pm.getPackageArchiveInfo(file.absolutePath, flags)
            if (info?.packageName != pkg || arch == null) {
                result(shown, pkg, "update", RunStatus.FAILED, "the download isn't ${a.name}"); return RunStatus.FAILED }
            val newCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(arch)
            val haveCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(have)
            val numbered = com.example.sdcardautoloadforandroidsetup.data.Build75uRules.numberedBuild(res.version, have.versionName.orEmpty())
            val same = newCode == haveCode && (!(nightly || numbered) || sha256(file) == try { sha256(File(have.applicationInfo!!.sourceDir)) } catch (_: Exception) { "" })
            if (newCode < haveCode || same) {
                result(shown, pkg, "update", RunStatus.DONE, if (same) "up to date (${have.versionName})" else "yours is newer (${have.versionName})")
                return RunStatus.DONE
            }
            fun signers(p: android.content.pm.PackageInfo) = p.signingInfo?.apkContentsSigners.orEmpty().map { sha256Bytes(it.toByteArray()) }.toSet()
            val mine = signers(have)
            if (mine.isEmpty() || signers(arch) != mine) {
                addLog("${a.name}: the newest release is signed by someone else, so it wasn't updated (that would need an uninstall, which deletes its data): update it by hand", updateRun) // 75x: a stale stock copy outside Update mode is a plain note, not red
                result(shown, pkg, "update", RunStatus.SKIPPED, "different signer: update it by hand"); return RunStatus.SKIPPED
            }
            checkStop()
            _uiState.update { it.copy(runningLabel = "Updating ${a.name}") }
            ShizukuShell.run("am force-stop $pkg")
            val err = installApk(info, shizuku)
            return if (err == null) {
                val now = (arch.versionName ?: res.version) + if (numbered) " (${res.version})" else ""
                addLog("Updated ${a.name}: ${have.versionName} -> $now")
                result(shown, pkg, "update", RunStatus.DONE, "${have.versionName} -> $now"); RunStatus.DONE
            } else {
                addLog("${a.name}: the update didn't install ($err)", true)
                result(shown, pkg, "update", RunStatus.FAILED, err); RunStatus.FAILED
            }
        } finally { file.delete() }
    }

    private fun sha256(f: File): String = f.inputStream().use { s ->
        val d = java.security.MessageDigest.getInstance("SHA-256"); val b = ByteArray(1 shl 16)
        while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) }
        d.digest().joinToString("") { "%02x".format(it) }
    }
    private fun sha256Bytes(b: ByteArray): String = java.security.MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /**
     * 1.0.0 (owner, 1 Dec): several apps ticked on the Apps tab, started with one button. Each is installed if missing and set up
     * where RGF Setup can (install-only apps are installed only), the same as "Install and set up" for one app.
     */
    fun installApps(ids: Set<String>) {
        if (ids.isEmpty()) return
        if (ids.size == 1) { val id = ids.first(); installApp(id, isSupported(id) && manifest.apps.none { it.id == id && it.installOnly }); return }
        val s = _uiState.value
        if (s.isRunning) return
        if (!s.canRun) { _uiState.update { it.copy(pickerMessage = "Connect first: press Connect above.") }; return }
        setFromScratch(true)
        _uiState.update { it.copy(pickerSelected = ids, pickerOnly = true, pickerForPlan = false, pickerMessage = "", art = it.art.copy(open = false)) }
        installOnlyRun = false
        sheetPick = ids.filter { isSupported(it) }.map(::pkgForId).toSet()
        confirmPicker()
    }

    fun installApp(id: String, setUp: Boolean) {
        val s = _uiState.value
        if (s.isRunning) return
        if (!s.canRun) { _uiState.update { it.copy(pickerMessage = "Connect first: press Connect above.") }; return }
        setFromScratch(true)
        val only = !setUp || !isSupported(id)
        _uiState.update { it.copy(pickerSelected = setOf(id), pickerOnly = true, pickerForPlan = false, pickerMessage = "", art = it.art.copy(open = false)) }
        installOnlyRun = only
        sheetPick = if (only) emptySet() else setOf(pkgForId(id))
        if (only) { useOwnApks = false; confirmPickerNow() } else confirmPicker()
    }

    fun openArt(open: Boolean) {
        _uiState.update { it.copy(art = it.art.copy(open = open, small = prefs.getBoolean("art_small", true),
            types = prefs.getStringSet("art_types", null)?.mapNotNull { n -> com.example.sdcardautoloadforandroidsetup.data.ArtType.entries.firstOrNull { t -> t.name == n } }?.toSet() ?: it.art.types)) }
        if (!open) return
        // A look that was just stopped by leaving the page may still be ending.
        runScope.launch {
            val end = System.currentTimeMillis() + 10_000
            while (_uiState.value.isRunning && System.currentTimeMillis() < end) kotlinx.coroutines.delay(150)
            if (_uiState.value.art.open && !_uiState.value.isRunning && !_uiState.value.art.scanned) scanArt()
        }
    }

    fun setArtType(type: com.example.sdcardautoloadforandroidsetup.data.ArtType, on: Boolean) {
        _uiState.update { it.copy(art = it.art.copy(types = if (on) it.art.types + type else it.art.types - type)) }
        prefs.edit().putStringSet("art_types", _uiState.value.art.types.map { it.name }.toSet()).apply()
    }

    fun setArtSmall(on: Boolean) {
        prefs.edit().putBoolean("art_small", on).apply()
        _uiState.update { it.copy(art = it.art.copy(small = on)) }
    }

    fun setArtFolder(folder: String, on: Boolean) = _uiState.update { it.copy(art = it.art.copy(off = if (on) it.art.off - folder else it.art.off + folder)) }

    fun setArtAll(on: Boolean) = _uiState.update { s -> s.copy(art = s.art.copy(off = if (on) emptySet() else s.art.rows.map { it.folder }.toSet())) }

    /** Where the pictures go: the folder the user chose, else the one ES-DE is set to, else ES-DE's own on the card. */
    private fun artDest(sd: File): File {
        prefs.getString("media_folder", null)?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isDirectory }?.let { return com.example.sdcardautoloadforandroidsetup.data.ArtFolder.inside(it) }
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sd.absolutePath)
        if (esde != null) {
            val set = try { Regex("<string name=\"MediaDirectory\" value=\"([^\"]*)\"").find(File(esde, "settings/es_settings.xml").readText())?.groupValues?.get(1)
                ?.replace("&quot;", "\"")?.replace("&amp;", "&").orEmpty() } catch (_: Exception) { "" }
            if (set.isNotBlank() && File(set).isDirectory) return File(set)
        }
        // 76w (owner, 6 Dec): ES-DE there = its own downloaded_media, even when still empty. Every front end RGF Setup connects
        // (NeoStation, RetroHrai, iiSU, Cocoon, Cannoli, Daijisho) reads an ES-DE folder, so one folder serves them all.
        val own = esde ?: sd.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("ES-DE", true) }
        if (own != null) return File(own, "downloaded_media")
        // No ES-DE: the folder with pictures already (Game Artwork, or RGF Artwork from before 76w), else a new Game Artwork.
        com.example.sdcardautoloadforandroidsetup.data.ArtFolder.existing(sd)?.let { return File(it, "downloaded_media") }
        return com.example.sdcardautoloadforandroidsetup.data.ArtFolder.media(sd)
    }

    /** The front ends on this handheld, and how each gets the pictures. */
    private fun artFronts(old: List<ArtFront>, cardRoot: File): List<ArtFront> = listOf(
        ArtFront(ESDE_ID, "ES-DE", "Sets its media folder to this one"),
        ArtFront(cannoliPkg, "Cannoli", "Copies box art into its Art folder (takes up space again)"),
        ArtFront(NEOSTATION, "NeoStation", "Runs its own Import from ES-DE. Nothing is copied"),
        ArtFront(DAIJISHO, "Daijishō", "Imports box art for each system by pressing its buttons: about half a minute a system, and it needs Wireless debugging. Leave the handheld alone meanwhile"),
        ArtFront(RETROHRAI, "RetroHrai", "Sets its external media folder. Nothing is copied"),
        // 76x5 (owner 7 Dec 2026): DigiBit Play keeps its own picture folder, so the pictures are copied in (as its own Import does).
        ArtFront(com.example.sdcardautoloadforandroidsetup.data.TapScripts.DIGIBIT, "DigiBit Play", "Copies the pictures into its own folder (takes up space again)"),
        // Build 72c route #2 (F1): iiSU's ES-DE link to the artwork folder (needs iiSU set up first, and the gamelists the Artwork step writes).
        ArtFront(IISU_PKG, "iiSU", "Links its ES-DE metadata to this folder, then reloads it. Nothing is copied"),
        // Build 72c F2: Cocoon's own ES-DE link to the artwork folder. Build 72o (owner-approved release plan): by hand for 1.0.0
        // (never passed inside RGF); the official route (cocoon-shell.com/wiki/es-de-migration, WEB_RESEARCH_28NOV.md).
        // next: the official route runs only with manifest.json "artLinkAuto": true on Cocoon (off until proven in RGF).
        if (manifest.apps.any { it.packageName == COCOON_PKG && it.artLinkAuto })
            ArtFront(COCOON_PKG, "Cocoon", "Links its ES-DE integration to the folder that holds the pictures (ES-DE's own, or the artwork folder), then Save & resync. Nothing is copied")
        else ArtFront(COCOON_PKG, "Cocoon", com.example.sdcardautoloadforandroidsetup.data.Build72cRules.COCOON_ART_BY_HAND, byHand = true)
    ).map { it.copy(installed = installed(it.pkg)) }.map { f -> old.firstOrNull { it.pkg == f.pkg && it.result.isNotEmpty() }?.let { f.copy(done = it.done, result = it.result) } ?: f }

    /** The folder NeoStation is shown for its ES-DE import: it holds gamelists, and its media folder leads to the pictures. */
    private fun artImportRoot(cardRoot: File): File? {
        val media = artDest(cardRoot)
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(cardRoot.absolutePath)
        if (esde != null && File(esde, "gamelists").isDirectory) return esde
        return media.parentFile?.takeIf { media.name == "downloaded_media" }
    }

    fun setArtFront(pkg: String, on: Boolean) = _uiState.update { it.copy(art = it.art.copy(frontsOn = if (on) it.art.frontsOn + pkg else it.art.frontsOn - pkg)) }

    /** Connects the ticked front ends to the pictures, one after the other; a problem in one leaves the others be. */
    fun connectArt() {
        val sd = _uiState.value.selectedVolume?.path ?: return
        val todo = _uiState.value.art.fronts.filter { it.pkg in _uiState.value.art.frontsOn && !it.byHand && it.installed }
        if (todo.isEmpty()) return
        runExclusive("Connecting front ends") {
            _uiState.update { it.copy(art = it.art.copy(connecting = true)) }
            val dest = artDest(sd)
            addLog("=== CONNECT FRONT ENDS to ${dest.path} ===")
            // 72s (RP6 72r 4: iiSU "found no gamelists" with 11 systems of pictures from an older build): the gamelists are written
            // first, from the pictures on disk (it merges), not only after Get.
            try { writeArtGamelists(sd, dest) } catch (e: Exception) { addLog("Artwork: couldn't write its gamelists (${why(e)})") }
            try {
                for (f in todo) {
                    if (RunControl.stopRequested) break
                    _uiState.update { it.copy(runningLabel = "Connecting ${f.name}") }
                    val (ok, text) = try {
                        when (f.pkg) {
                            ESDE_ID -> true to connectEsde(sd, dest)
                            cannoliPkg -> connectCannoli(sd, dest)
                            DAIJISHO -> connectDaijisho(sd, dest)
                            NEOSTATION -> true to runArtScript(com.example.sdcardautoloadforandroidsetup.data.TapScripts.neoStationArt(artImportRoot(sd)?.let { cardPath(sd, it) }
                                ?: throw IllegalStateException("the pictures aren't in a folder called downloaded_media, so it can't import them")),
                                "connected. " + com.example.sdcardautoloadforandroidsetup.data.Build72cRules.NEOSTATION_READING + ". Box art is on a game's second tab") // build 72c F5
                            COCOON_PKG -> true to runArtScript(com.example.sdcardautoloadforandroidsetup.data.TapScripts.cocoonArt(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.cocoonLinkFolder(dest)
                                ?: throw IllegalStateException("the pictures aren't in a folder called downloaded_media, so it can't link them")), "connected (its ES-DE Integration reads this folder)")
                                .let { t -> com.example.sdcardautoloadforandroidsetup.data.TapScripts.cocoonAlreadyLinked?.takeIf { t.startsWith("connected") }?.let { "connected (already linked to $it)" } ?: t } // 72w
                            IISU_PKG -> true to runArtScript(com.example.sdcardautoloadforandroidsetup.data.TapScripts.iisuArt(dest.takeIf { it.name.equals("downloaded_media", true) }?.parentFile
                                ?: throw IllegalStateException("the pictures aren't in a folder called downloaded_media, so it can't link them")), "connected (its ES-DE link reads this folder). Box art shows in iiSU")
                            RETROHRAI -> true to runArtScript(com.example.sdcardautoloadforandroidsetup.data.TapScripts.retroHraiArt(dest.takeIf { it.name.equals("downloaded_media", true) }?.parentFile?.let { cardPath(sd, it) }
                                ?: throw IllegalStateException("the pictures aren't in a folder called downloaded_media, so it can't find them")), "connected")
                            com.example.sdcardautoloadforandroidsetup.data.TapScripts.DIGIBIT -> true to com.example.sdcardautoloadforandroidsetup.data.TapScripts.digibitArtFrom(sd.absolutePath,
                                (dest.takeIf { it.name.equals("downloaded_media", true) }?.parentFile
                                    ?: throw IllegalStateException("the pictures aren't in a folder called downloaded_media, so it can't find them")).absolutePath)
                            else -> null to ""
                        }
                    } catch (e: Throwable) { false to (e.message ?: why(e)) }
                    addLog("${f.name}: $text", ok == false)
                    _uiState.update { s -> s.copy(art = s.art.copy(fronts = s.art.fronts.map { if (it.pkg == f.pkg) it.copy(done = ok, result = text) else it })) }
                }
            } finally { _uiState.update { it.copy(art = it.art.copy(connecting = false)) } }
        }
    }

    private fun connectEsde(sd: File, dest: File): String {
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sd.absolutePath)
            ?: throw IllegalStateException("its settings aren't on this card. In ES-DE: Menu, Other settings, Game media directory, then choose ${dest.path}")
        val xml = File(esde, "settings/es_settings.xml")
        val value = if (dest.canonicalPath == File(esde, "downloaded_media").canonicalPath) "" else dest.absolutePath
        val re = Regex("<string name=\"MediaDirectory\" value=\"([^\"]*)\"\\s*/>")
        fun now() = re.find(xml.readText())?.groupValues?.get(1)?.replace("&quot;", "\"")?.replace("&amp;", "&").orEmpty()
        if (now() == value) return "its media folder is this one already. Restart it to see new pictures"
        // It writes its settings when it closes, so it has to be closed first.
        if (ShizukuShell.isReady) ShizukuShell.run("am force-stop $ESDE_ID")
        else try { app.getSystemService(android.app.ActivityManager::class.java).killBackgroundProcesses(ESDE_ID) } catch (_: Exception) {}
        Thread.sleep(1_200)
        val old = backupOnce(xml)?.let { String(it) } ?: throw IllegalStateException("its settings can't be read")
        val line = "<string name=\"MediaDirectory\" value=\"${value.replace("&", "&amp;").replace("\"", "&quot;")}\" />"
        val new = if (re.containsMatchIn(old)) old.replace(re, Regex.escapeReplacement(line))
            else old.replace("</config>", "    $line\n</config>").takeIf { it != old } ?: (old.trimEnd() + "\n" + line + "\n")
        xml.writeText(new)
        if (now() != value) throw IllegalStateException("its setting didn't stay")
        return "connected. It shows the pictures the next time it starts"
    }

    private fun cardPath(sd: File, f: File): List<String> = f.absolutePath.removePrefix(sd.absolutePath).trim('/').split('/').filter { it.isNotEmpty() }
        .also { if (it.isEmpty() || !f.absolutePath.startsWith(sd.absolutePath + "/")) throw IllegalStateException("that folder isn't on the card") }

    /** Runs a script that connects a front end; [done] is what to say. */
    private fun runArtScript(script: com.example.sdcardautoloadforandroidsetup.data.TapScripts.Script, done: String): String {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        if (!ShizukuShell.isReady) throw IllegalStateException("not connected. Turn Wireless debugging on, then try again")
        // Build 72o (C4, H7): the same version and language gate as Set Up's screen scripts.
        screenGate(script.packageName, nameOf(script.packageName))?.let { return "by hand: $it, so link it in the app yourself" } // never red
        helperStarts = 0
        com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(60 * 60_000L)
        if (com.example.sdcardautoloadforandroidsetup.data.TapHelper.service == null) startHelper()?.let { throw IllegalStateException("the tap helper couldn't start ($it)") }
        try {
            val err = taps.run(script, buildPad(builtInPad()))
            // 72s (RP6 72r 4): a front end whose own setup isn't finished is said plainly, never red.
            if (err == null) return taps.lastSkipped.takeIf { it.isNotEmpty() }?.let { "by hand: $it" } ?: done
            if (taps.lastScreen.isNotEmpty()) addLog("  on screen: ${taps.lastScreen.take(500)}")
            throw IllegalStateException(if (RunControl.stopRequested) "stopped. Connect starts it again" else "stopped ($err)${untestedSuffix(script.packageName)}")
        } finally {
            com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
            com.example.sdcardautoloadforandroidsetup.data.TapHelper.disarm()
            try { bringSelfToFront() } catch (_: Exception) {}
        }
    }

    private fun neoStationReturnOn(): Boolean = try {
        android.provider.Settings.Secure.getString(app.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().contains(NEOSTATION + "/")
    } catch (_: Exception) { false }

    private fun connectDaijisho(sd: File, dest: File): Pair<Boolean?, String> {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        if (!dest.absolutePath.startsWith(sd.absolutePath + "/")) throw IllegalStateException("the pictures aren't on the card, so they can't be picked from it")
        val systems = taps.daijishoArt(sd.absolutePath, dest).size
        if (systems == 0) throw IllegalStateException("none of its systems has box art yet")
        if (!ShizukuShell.isReady) throw IllegalStateException("not connected. Turn Wireless debugging on, then try again")
        screenGate(DAIJISHO, "Daijishō")?.let { return null to "by hand: $it, so import the box art in the app yourself" } // 72o (C4, H7), never red
        helperStarts = 0
        com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(60 * 60_000L)
        if (com.example.sdcardautoloadforandroidsetup.data.TapHelper.service == null) startHelper()?.let { throw IllegalStateException("the tap helper couldn't start ($it)") }
        try {
            val err = taps.run(taps.daijishoArtScript(sd.absolutePath, dest) { i, n -> _uiState.update { it.copy(runningLabel = "Daijishō: system $i of $n") } }, buildPad(builtInPad()))
            if (err != null) {
                val seen = taps.lastScreen
                if (seen.isNotEmpty()) addLog("  on screen: ${seen.take(500)}")
                if (RunControl.stopRequested) return null to "stopped. Connect starts it again"
                throw IllegalStateException("stopped ($err)")
            }
            return true to "box art imported for $systems systems"
        } finally {
            com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
            com.example.sdcardautoloadforandroidsetup.data.TapHelper.disarm()
            try { bringSelfToFront() } catch (_: Exception) {}
        }
    }

    private fun connectCannoli(sd: File, dest: File): Pair<Boolean?, String> {
        val art = File(sd, "Cannoli/Art")
        if (!art.isDirectory) throw IllegalStateException("its folder isn't on this card. Open Cannoli once, then try again")
        val systems = _uiState.value.art.rows.associate { com.example.sdcardautoloadforandroidsetup.data.ArtSystems.mediaName(it.folder, it.key) to it.key }
        val copies = com.example.sdcardautoloadforandroidsetup.data.ArtFolder.forCannoli(dest, art, systems)
        if (copies.isEmpty()) return true to "it has all the box art there is"
        val block = _uiState.value.art.block
        val need = copies.sumOf { (it.first.length() + block - 1) / block * block }
        val cardFree = android.os.StatFs(sd.absolutePath).availableBytes
        if (need > cardFree - 200_000_000) throw IllegalStateException(com.example.sdcardautoloadforandroidsetup.data.GamesFolder.noSpace("the card", cardFree, need + 200_000_000))
        var n = 0
        for ((from, to) in copies) {
            if (RunControl.stopRequested) return null to "stopped: $n of ${copies.size} copied. Connect does the rest"
            to.parentFile?.mkdirs()
            val part = File(to.parentFile, "art-0.rgfpart")
            try {
                from.copyTo(part, overwrite = true)
                if (!to.exists() && !part.renameTo(to)) throw java.io.IOException("couldn't save ${to.name}")
            } finally { if (part.exists()) part.delete() }
            if (++n % 25 == 0) _uiState.update { it.copy(runningLabel = "Cannoli: $n of ${copies.size}") }
        }
        if (ShizukuShell.isReady) ShizukuShell.run("am force-stop $cannoliPkg") // it reads the folder once, when it starts
        return true to "$n pictures copied. It shows them the next time it starts"
    }

    /** Looks through the games folders and matches them with the picture lists in the app. No internet needed. */
    fun scanArt() {
        // 72u: its games-folder walk never on the main thread.
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) { runScope.launch { scanArt() }; return }
        val sd = _uiState.value.selectedVolume?.path
        val roms = sd?.let { com.example.sdcardautoloadforandroidsetup.data.RomFolders.romsRoot(it.absolutePath) }
        if (sd == null || roms == null) {
            _uiState.update { it.copy(art = it.art.copy(problem = if (sd == null) "No SD card found" else "No Roms folder on ${_uiState.value.selectedVolume?.label}", scanned = false, rows = emptyList())) }
            return
        }
        runExclusive("Looking for games") {
            val all = com.example.sdcardautoloadforandroidsetup.data.ArtType.entries
            _uiState.update { it.copy(art = it.art.copy(scanning = "Looking for games", scanned = false, problem = "", rows = emptyList())) }
            try {
                val began = System.currentTimeMillis()
                val dest = artDest(sd)
                val rows = mutableListOf<ArtRow>(); val uncovered = mutableListOf<String>(); val missing = mutableMapOf<String, List<String>>()
                artPlan.clear()
                var lastIndexes: List<com.example.sdcardautoloadforandroidsetup.data.ArtIndex> = emptyList()
                val folders = roms.listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") }
                    .map { it to com.example.sdcardautoloadforandroidsetup.data.ArtSystems.keyFor(it.name) }
                    .sortedBy { (f, _) -> f.name.lowercase() }
                for ((folder, key) in folders) {
                    if (RunControl.stopRequested) break
                    val repos = key?.let { com.example.sdcardautoloadforandroidsetup.data.ArtSystems.REPOS[it] }
                    if (key == null || repos == null) { if (folder.list()?.any { !it.startsWith(".") } == true) uncovered += folder.name; continue }
                    _uiState.update { it.copy(art = it.art.copy(scanning = folder.name), runningLabel = "Looking through ${folder.name}") }
                    val games = com.example.sdcardautoloadforandroidsetup.data.ArtScan.games(folder, key) { RunControl.stopRequested }
                    if (games.isEmpty()) continue
                    run {
                        val stems = games.map { it.stem }
                        lastIndexes = emptyList()
                        lastIndexes = repos.mapNotNull { r -> com.example.sdcardautoloadforandroidsetup.data.ArtIndex.load(r, stems) { n -> try { app.assets.open("artwork/$n") } catch (_: java.io.IOException) { null } } }
                    }
                    val media = File(dest, com.example.sdcardautoloadforandroidsetup.data.ArtSystems.mediaName(folder.name, key))
                    val there = all.associateWith { t -> artThere(File(media, t.esde)) }
                    val found = all.associateWith { 0 }.toMutableMap(); val have = all.associateWith { 0 }.toMutableMap()
                    val jobs = ArrayList<com.example.sdcardautoloadforandroidsetup.data.ArtJob>(); val none = ArrayList<String>()
                    for (g in games) {
                        if (RunControl.stopRequested) break
                        val need = all.toMutableSet()
                        for (ix in lastIndexes) {
                            if (need.isEmpty()) break
                            for ((t, n) in ix.findAll(g.stem, need)) {
                                need -= t
                                found[t] = found.getValue(t) + 1
                                val d = File(media, t.esde + "/" + g.rel)
                                if (g.rel.lowercase() in there.getValue(t)) have[t] = have.getValue(t) + 1
                                else jobs += com.example.sdcardautoloadforandroidsetup.data.ArtJob(t, ix.repo, ix.branch, n, d)
                            }
                        }
                        if (com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER in need && g.rel.lowercase() !in there.getValue(com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER)) none += g.rel
                    }
                    artPlan[folder.name] = jobs
                    if (none.isNotEmpty()) missing[folder.name] = none
                    rows += ArtRow(folder.name, key, games.size, found, have)
                    _uiState.update { it.copy(art = it.art.copy(rows = rows.sortedBy { r -> r.folder.lowercase() })) }
                }
                artMissing = missing
                val fs = try { android.os.StatFs((generateSequence(dest) { it.parentFile }.firstOrNull { it.isDirectory } ?: sd).absolutePath) } catch (_: Exception) { null }
                val net = app.getSystemService(android.net.ConnectivityManager::class.java)
                val fronts = artFronts(_uiState.value.art.fronts, sd)
                _uiState.update { it.copy(art = it.art.copy(fronts = fronts, frontsOn = if (it.art.fronts.isEmpty()) fronts.filter { f -> f.installed && !f.byHand && f.pkg != DAIJISHO }.map { f -> f.pkg }.toSet() else it.art.frontsOn)) }
                _uiState.update { it.copy(art = it.art.copy(scanned = !RunControl.stopRequested, uncovered = uncovered.sorted(), dest = dest.absolutePath, free = fs?.availableBytes ?: 0,
                    block = (fs?.blockSizeLong ?: 4096).coerceAtLeast(512), metered = try { net.isActiveNetworkMetered } catch (_: Exception) { false })) }
                addLog("Artwork: ${rows.sumOf { it.games }} games in ${rows.size} systems, box art known for ${rows.sumOf { it.found.getValue(com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER) }} (${(System.currentTimeMillis() - began) / 1000} s to look)")
                rows.forEach { r -> addLog("  ${r.key}: ${r.games} games, box art ${r.found.getValue(com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER)}, screens ${r.found.getValue(com.example.sdcardautoloadforandroidsetup.data.ArtType.SCREEN)}") }
            } finally { _uiState.update { it.copy(art = it.art.copy(scanning = "")) } }
        }
    }

    /** The pictures in [dir], by game ("sub/name" in small letters, without extension). Read once, not per game. */
    private fun artThere(dir: File): Set<String> {
        if (!dir.isDirectory) return emptySet()
        val base = dir.path.length + 1
        return dir.walkTopDown().filter { it.isFile && it.extension.lowercase() in com.example.sdcardautoloadforandroidsetup.data.ArtFetcher.EXTENSIONS }
            .map { it.path.substring(base).substringBeforeLast('.').lowercase() }.toHashSet()
    }

    private val artDecoding = java.util.concurrent.Semaphore((Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4))

    /** Box art made smaller for handheld screens: at most 800 pixels on its long side. Anything else, or on any doubt, as it came. */
    private fun shrinkArt(job: com.example.sdcardautoloadforandroidsetup.data.ArtJob, b: ByteArray): Pair<ByteArray, String> {
        val asItIs = b to if (b[0] == 0xFF.toByte()) "jpg" else "png"
        if (job.type != com.example.sdcardautoloadforandroidsetup.data.ArtType.COVER || b.size < 130_000) return asItIs
        artDecoding.acquire()
        try {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, o)
            val long = maxOf(o.outWidth, o.outHeight)
            if (long <= 0 || long > 8_000) return asItIs
            var sample = 1
            while (long / (sample * 2) >= 800) sample *= 2
            val bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) ?: return asItIs
            try {
                val scale = minOf(1.0, 800.0 / maxOf(bmp.width, bmp.height))
                // Straight onto black: JPEG has no see-through.
                val w = (bmp.width * scale).toInt().coerceAtLeast(1); val h = (bmp.height * scale).toInt().coerceAtLeast(1)
                if (bmp.hasAlpha() && seesThrough(bmp)) return asItIs
                val small = if (scale < 1.0) android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true) else bmp
                val s = java.io.ByteArrayOutputStream(120_000)
                val ok = small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, s)
                if (small !== bmp) small.recycle()
                return if (ok && s.size() < b.size) s.toByteArray() to "jpg" else asItIs
            } finally { bmp.recycle() }
        } catch (_: Throwable) { return asItIs } finally { artDecoding.release() }
    }

    private fun seesThrough(b: android.graphics.Bitmap): Boolean =
        listOf(0 to 0, b.width - 1 to 0, 0 to b.height - 1, b.width - 1 to b.height - 1, b.width / 2 to 0, 0 to b.height / 2).any { (x, y) -> android.graphics.Color.alpha(b.getPixel(x, y)) < 250 }

    /** Downloads the pictures chosen on the Artwork page. Stop, or a lost connection, loses nothing: the next go does the rest. */
    fun startArt() {
        val art = _uiState.value.art
        if (!art.scanned || _uiState.value.isRunning) return
        val jobs = artPlan.filterKeys { it !in art.off }.toSortedMap(String.CASE_INSENSITIVE_ORDER).values.flatten().filter { it.type in art.types }
            .sortedBy { it.type.ordinal } // box art of every system first
        if (jobs.isEmpty()) return
        val sd = _uiState.value.selectedVolume?.path ?: return
        runExclusive("Getting artwork") {
            val began = System.currentTimeMillis()
            _uiState.update { it.copy(art = it.art.copy(running = true, done = 0, total = jobs.size, bytes = 0, perSecond = 0.0, ended = "", problem = "")) }
            addLog("=== ARTWORK: ${jobs.size} pictures (${art.types.joinToString { it.label }}${if (art.small) ", smaller box art" else ""}) ===")
            val pm = app.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
            val awake = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "GoldenCard:artwork")
            val wifi = try {
                @Suppress("DEPRECATION")
                (app.getSystemService(android.content.Context.WIFI_SERVICE) as android.net.wifi.WifiManager).createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "GoldenCard:artwork")
            } catch (_: Exception) { null }
            var ended = "Stopped"
            try {
                try { awake.acquire(4 * 60 * 60_000L); wifi?.acquire() } catch (_: Exception) {}
                val dest = File(art.dest)
                if (dest.name == com.example.sdcardautoloadforandroidsetup.data.ArtFolder.MEDIA && !File(dest.parentFile, "settings").isDirectory)
                    dest.parentFile?.let { com.example.sdcardautoloadforandroidsetup.data.ArtFolder.make(it) }
                dest.mkdirs()
                // Keeps them out of the gallery, and shows that the folder can be written to.
                try { File(dest, ".nomedia").let { if (!it.exists()) it.createNewFile() } } catch (e: Exception) { throw java.io.IOException("can't save to ${dest.path}: ${e.message}") }
                com.example.sdcardautoloadforandroidsetup.data.ArtFetcher.cleanUp(dest)
                val small = art.small
                val f = com.example.sdcardautoloadforandroidsetup.data.ArtFetcher(16, { RunControl.stopRequested }, { j, b -> if (small) shrinkArt(j, b) else b to if (b[0] == 0xFF.toByte()) "jpg" else "png" })
                var shown = 0L
                f.run(jobs, { j -> j.dest.path.removePrefix(art.dest).trim('/').substringBefore('/') }) { p ->
                    val now = System.currentTimeMillis()
                    if (now - shown > 400 || p.done == p.total) {
                        shown = now
                        _uiState.update { it.copy(runningLabel = "Artwork: ${p.done} of ${p.total}", art = it.art.copy(done = p.done, bytes = p.bytes, label = p.label,
                            perSecond = p.done * 1000.0 / (now - began).coerceAtLeast(1))) }
                    }
                }
                val seconds = ((System.currentTimeMillis() - began) / 1000).coerceAtLeast(1)
                val time = if (seconds >= 60) "${seconds / 60} min ${seconds % 60} s" else "$seconds s"
                val numbers = "${f.got} pictures in $time" + (if (f.failed.get() > 0) ", ${f.failed} failed" else "") + (if (f.missing.get() > 0) ", ${f.missing} not there any more" else "")
                ended = when {
                    f.whyStopped.isNotEmpty() -> "Stopped: ${f.whyStopped}. $numbers"
                    RunControl.stopRequested -> "Stopped by you. $numbers. Get does the rest"
                    else -> "Done: $numbers"
                }
                addLog("Artwork: $ended (${f.bytes.get() / 1_000_000} MB downloaded, ${f.written.get() / 1_000_000} MB saved, ${f.got.get() / seconds} a second)", f.whyStopped.isNotEmpty())
                f.gone.take(6).forEach { addLog("  not there: $it") }
                f.errors.entries.sortedByDescending { it.value }.take(5).forEach { addLog("  ${it.value} x ${it.key}") }
                writeArtMissing(sd)
                writeArtGamelists(sd, dest) // build 72c route #2 (F1): iiSU / NeoStation need gamelists beside the pictures
            } catch (e: Throwable) {
                ended = "Stopped: ${why(e)}"
                addLog("Artwork: $ended", true)
            } finally {
                try { if (awake.isHeld) awake.release(); if (wifi?.isHeld == true) wifi.release() } catch (_: Exception) {}
                _uiState.update { it.copy(art = it.art.copy(running = false, ended = ended, scanned = false)) }
            }
        }
        // Count again, so the page shows what is there now.
        runScope.launch {
            while (_uiState.value.isRunning) kotlinx.coroutines.delay(300)
            // 76w (Moto G57, owner 6 Dec: ES-DE never pointed at the pictures): the ticked front ends are connected straight after
            // (ES-DE first; Daijisho stays a choice of its own: it takes minutes). Only after a finished download.
            if (_uiState.value.art.ended.startsWith("Done") && _uiState.value.art.frontsOn.isNotEmpty()) {
                connectArt()
                kotlinx.coroutines.delay(500)
                while (_uiState.value.isRunning) kotlinx.coroutines.delay(300)
            }
            if (_uiState.value.art.open) scanArt()
        }
    }

    /**
     * Build 72c route #2 (F1): <artwork root>/gamelists/<system>/gamelist.xml for the games that have pictures, so iiSU's ES-DE
     * link and NeoStation's ES-DE import can match them (data/Gamelists: an existing file is merged, never replaced). Only when the
     * pictures are in a downloaded_media folder (its parent is the artwork root).
     */
    private fun writeArtGamelists(sd: File, dest: File) {
        if (!dest.name.equals(com.example.sdcardautoloadforandroidsetup.data.ArtFolder.MEDIA, true)) return
        val root = dest.parentFile ?: return
        val roms = com.example.sdcardautoloadforandroidsetup.data.RomFolders.romsRoot(sd.absolutePath) ?: return
        val g = com.example.sdcardautoloadforandroidsetup.data.Gamelists
        var files = 0; var games = 0
        for (row in _uiState.value.art.rows) {
            try {
                val name = com.example.sdcardautoloadforandroidsetup.data.ArtSystems.mediaName(row.folder, row.key)
                val media = File(dest, name).takeIf { it.isDirectory } ?: continue
                val list = g.withPictures(g.romFiles(File(roms, row.folder)), g.pictureStems(media))
                val xml = File(root, "gamelists/$name/gamelist.xml")
                val new = g.merge(if (xml.isFile) xml.readText() else null, list) ?: continue
                if (xml.isFile) backupOnce(xml)
                xml.parentFile?.mkdirs()
                xml.writeText(new)
                files++; games += list.size
            } catch (e: Exception) { addLog("Artwork: couldn't write the gamelist for ${row.folder} (${why(e)})", true) }
        }
        if (files > 0) addLog("Artwork: gamelists for $files system(s), $games games with pictures, in ${File(root, "gamelists").path} (for iiSU and NeoStation)")
    }

    /** The games no box art was found for, for the user (on their card only, not in the log). */
    private fun writeArtMissing(sd: File) {
        try {
            val m = artMissing
            File(sd, "AutoSetup").mkdirs()
            File(sd, "AutoSetup/artwork-missing.txt").writeText("Games with no box art found (${m.values.sumOf { it.size }}). Names like libretro's (No-Intro or Redump) are found best.\n" +
                m.toSortedMap(String.CASE_INSENSITIVE_ORDER).entries.joinToString("") { (k, v) -> "\n[$k] ${v.size}\n" + v.joinToString("\n") + "\n" })
        } catch (_: Exception) {}
    }

    fun openResults(open: Boolean) = _uiState.update { it.copy(resultsOpen = open, logOpen = false) }

    fun openLog(open: Boolean) = _uiState.update { it.copy(logOpen = open) }

    /** The end of the saved log (it outlives the app being closed). Call off the main thread. */
    fun logTail(lines: Int = 1_000): List<String> = try {
        File(app.getExternalFilesDir(null), "setup-log.txt").readLines().takeLast(lines)
    } catch (_: Exception) { _uiState.value.logs.map { it.timestamp + " " + it.message } }

    // ---------------- The last run's results, kept if Android closes the app ----------------

    private val resultsFile get() = File(app.filesDir, "last-run.json")

    /**
     * [live] (build 72b item 9): saved after every result while a run goes on, marked as cut off, so a run Android closes
     * (low memory) still has its Results, Continue and To do by hand when RGF Setup is opened again. The run's end overwrites it.
     */
    private fun saveResults(live: Boolean = false) {
        val s = _uiState.value
        try {
            fun <T> arr(list: List<T>, one: (T) -> List<String>) = org.json.JSONArray(list.map { org.json.JSONArray(one(it)) })
            val time = if (live) SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date()) else s.resultsTime
            val o = org.json.JSONObject().put("time", time).put("seconds", s.runSeconds)
                .put("stopped", if (live) s.runStopped.ifEmpty { com.example.sdcardautoloadforandroidsetup.data.Build72bRules.KILLED } else s.runStopped).put("rescan", s.rescanNote)
                .put("results", arr(s.results) { listOf(it.app, it.pkg, it.part, it.status.name, it.note) })
                .put("steps", arr(if (live) s.steps else s.resultSteps) { listOf(it.id, it.title, it.description, it.status.name, it.details) })
                .put("todo", arr(s.todo) { listOf(it.app, it.pkg, it.text) })
            val part = File(resultsFile.path + ".part")
            part.writeText(o.toString())
            part.renameTo(resultsFile)
            if (!live) addToHistory(o)
        } catch (e: Exception) { addLog("Couldn't keep this run's results (${e.localizedMessage})", true) }
    }

    // ---------------- Past runs (owner, 1 Dec): the Log page's other half ----------------

    /** One past run as the Log page shows it: what was run, and the results it ended with. */
    data class PastRun(val time: String, val title: String, val seconds: Long, val stopped: String,
                       val results: List<RunResult>, val todo: List<TodoItem>)

    private val historyFile get() = File(app.filesDir, "run-history.json")

    /** What this run was: a full setup, or the apps "Only some apps" set up. */
    private fun runTitle(): String {
        // 1.0.1 (RP6 final run: a wizard run passes its app list too, and showed "Only: …"): the wizard is always a full setup.
        if (prefs.getBoolean("run_wizard", false)) return "Full setup"
        val only = onlyPackages ?: return "Full setup"
        val names = only.map { p -> manifest.apps.firstOrNull { it.packageName == p }?.name ?: p }.sorted()
        return "Only: " + names.take(4).joinToString() + if (names.size > 4) " and ${names.size - 4} more" else ""
    }

    /** Adds the run that just ended ([o], as saveResults wrote it) at the top; only the last [RunHistoryRules.KEEP] runs are kept. */
    private fun addToHistory(o: org.json.JSONObject) {
        try {
            val entry = org.json.JSONObject(o.toString()).put("title", runTitle())
            val old = try { org.json.JSONArray(historyFile.readText()) } catch (_: Exception) { org.json.JSONArray() }
            val all = org.json.JSONArray().put(entry)
            for (i in 0 until minOf(old.length(), com.example.sdcardautoloadforandroidsetup.data.RunHistoryRules.KEEP - 1)) all.put(old.get(i))
            val part = File(historyFile.path + ".part")
            part.writeText(all.toString())
            part.renameTo(historyFile)
        } catch (_: Exception) {}
    }

    /** The past runs, newest first. Call off the main thread. */
    fun runHistory(): List<PastRun> = try {
        val a = org.json.JSONArray(historyFile.readText())
        (0 until a.length()).mapNotNull { i ->
            try {
                val o = a.getJSONObject(i)
                fun rows(key: String): List<List<String>> = o.getJSONArray(key).let { r ->
                    (0 until r.length()).map { j -> r.getJSONArray(j).let { x -> (0 until x.length()).map(x::getString) } }
                }
                PastRun(o.optString("time"), o.optString("title", "Setup"), o.optLong("seconds"), o.optString("stopped"),
                    rows("results").map { RunResult(it[0], it[1], it[2], RunStatus.valueOf(it[3]), it[4]) },
                    rows("todo").map { TodoItem(it[0], it[1], it[2]) })
            } catch (_: Exception) { null }
        }
    } catch (_: Exception) { emptyList() }

    private fun loadResults() {
        if (_uiState.value.resultsTime.isNotEmpty() || _uiState.value.isRunning) return
        try {
            if (!resultsFile.isFile) return
            val o = org.json.JSONObject(resultsFile.readText())
            fun rows(key: String): List<List<String>> = o.getJSONArray(key).let { a ->
                (0 until a.length()).map { i -> a.getJSONArray(i).let { r -> (0 until r.length()).map(r::getString) } }
            }
            val results = rows("results").map { RunResult(it[0], it[1], it[2], RunStatus.valueOf(it[3]), it[4]) }
            val steps = rows("steps").map { CascadeStep(it[0], it[1], it[2], StepStatus.valueOf(it[3]), it[4]) }
            val todo = rows("todo").map { TodoItem(it[0], it[1], it[2]) }
            // Build 72b item 9: a run Android closed part-way is shown as stopped, with Continue (Results opens by itself).
            val killed = com.example.sdcardautoloadforandroidsetup.data.Build72bRules.wasKilled(o.getString("stopped"), prefs.getBoolean("run_in_progress", false))
            val stoppedSteps = if (killed) steps.map { if (it.status == StepStatus.PENDING || it.status == StepStatus.IN_PROGRESS)
                it.copy(status = StepStatus.FAILED, details = "Not finished: ${com.example.sdcardautoloadforandroidsetup.data.Build72bRules.KILLED}") else it } else steps
            _uiState.update { it.copy(results = results, resultSteps = stoppedSteps, todo = todo, resultsTime = o.getString("time"),
                runSeconds = o.getLong("seconds"), runStopped = o.getString("stopped"), rescanNote = o.getBoolean("rescan"),
                interrupted = it.interrupted || killed, resultsOpen = it.resultsOpen || killed) }
            if (killed) {
                addLog("The last run was cut off (${com.example.sdcardautoloadforandroidsetup.data.Build72bRules.KILLED}). Its log is on the card: AutoSetup/setup-log-live.txt. Continue does what is left", true)
                // Item 10: its To do by hand list, from the apps installed so far.
                val sd = _uiState.value.selectedVolume?.path
                if (todo.isEmpty() && sd != null) viewModelScope.launch(Dispatchers.IO) {
                    try { buildTodo(sd, manifest.apps.filter { apkManager.isPackageInstalled(it.packageName) && mayChange(it.packageName) }) } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {} // from another version: no results to show
    }

    fun wizardGo(page: Int) {
        _uiState.update { it.copy(wizardPage = page.coerceAtLeast(0)) }
        if (page == 3) refreshTidyPlan()
    }

    fun setTier(tier: Int) {
        val before = _uiState.value.systemsOn
        prefs.edit().putInt("wizard_tier", tier).remove("wizard_systems").apply()
        _uiState.update { it.copy(tier = tier, lookShaderSet = savedShaderSet(tier)) }
        suggestSystems(tier)
        // Said in words: on a small screen the tiles that changed are often out of sight (RG Rotate, 720x720).
        val after = _uiState.value.systemsOn
        fun names(keys: Set<String>) = DeviceInfo.SYSTEMS.filter { it.key in keys }.joinToString { it.label }
        val said = listOfNotNull((after - before).takeIf { it.isNotEmpty() }?.let { "added " + names(it) },
            (before - after).takeIf { it.isNotEmpty() }?.let { "removed " + names(it) }).joinToString("; ").ifEmpty { "the same systems" }
        _uiState.update { it.copy(tierNote = "${DeviceInfo.TIER_NAMES[tier]}: $said") }
    }

    /** The screen shape chosen before; "stretch" chosen in an older build counts, everything else is "leave as it is". */
    private fun savedShape(): RetroArchSetup.Shape =
        RetroArchSetup.Shape.entries.firstOrNull { it.name == prefs.getString("look_shape", null) }
            ?: if (prefs.getBoolean("look_stretch", false)) RetroArchSetup.Shape.STRETCH else RetroArchSetup.Shape.INHERIT

    /** The shaders chosen before (or "none" in an older build), else the ones that suit this power level. */
    private fun savedShaderSet(tier: Int): RetroArchSetup.ShaderSet =
        RetroArchSetup.ShaderSet.entries.firstOrNull { it.name == prefs.getString("look_shader_set", null) }
            ?: if (!prefs.getBoolean("look_shaders", true)) RetroArchSetup.ShaderSet.NONE else RetroArchSetup.ShaderSet.defaultFor(tier)

    fun setMakeFolders(on: Boolean) {
        prefs.edit().putBoolean("make_folders", on).apply()
        _uiState.update { it.copy(makeFolders = on) }
    }

    fun setEsdeTheme(on: Boolean) {
        prefs.edit().putBoolean("esde_theme", on).apply()
        _uiState.update { it.copy(esdeTheme = on) }
    }

    fun setEsdeFolders(on: Boolean) {
        prefs.edit().putBoolean("esde_folders", on).apply()
        _uiState.update { it.copy(esdeFolders = on) }
    }

    /** test 74q: the speaker EQ opt-in (Retroid Pocket 5 / Flip 2 only). Off until the user switches it on. */
    fun setSpeakerEq(on: Boolean) {
        val yes = on && com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.offered(Build.MODEL)
        prefs.edit().putBoolean("speaker_eq", yes).apply()
        _uiState.update { it.copy(speakerEq = yes) }
    }

    fun setGameCovers(on: Boolean) {
        prefs.edit().putBoolean("game_covers", on).apply()
        _uiState.update { it.copy(gameCovers = on) }
    }

    fun setGpuDriver(d: GpuDriver) {
        prefs.edit().putString("gpu_driver", d.name).apply()
        _uiState.update { it.copy(gpuDriver = d) }
    }

    /** Wizard system groups -> the games folders' systems ([com.example.sdcardautoloadforandroidsetup.data.RomFolders] keys). Retro: every system the others don't name. */
    private fun romSystems(groups: Set<String>): Set<String> {
        val named = mapOf("gc" to listOf("gc", "wii"), "vita" to listOf("psvita"), "pc" to listOf("windows"))
        val others = DeviceInfo.SYSTEMS.map { it.key }.filter { it != "retro" }.flatMap { named[it] ?: listOf(it) }.toSet()
        return groups.flatMap { g -> if (g == "retro") com.example.sdcardautoloadforandroidsetup.data.RomFolders.ALIASES.keys - others else named[g] ?: listOf(g) }.toSet()
    }

    private fun romLabel(s: String) = mapOf("psx" to "PlayStation", "ps2" to "PlayStation 2", "ps3" to "PlayStation 3", "psp" to "PSP",
        "psvita" to "PS Vita", "switch" to "Switch", "wiiu" to "Wii U", "wii" to "Wii", "gc" to "GameCube", "n64" to "Nintendo 64",
        "nds" to "DS", "n3ds" to "3DS", "xbox" to "Xbox", "xbox360" to "Xbox 360", "arcade" to "Arcade (FinalBurn Neo)", "mame" to "MAME",
        "genesis" to "Mega Drive", "dreamcast" to "Dreamcast", "windows" to "PC", "zxspectrum" to "ZX Spectrum", "amiga" to "Amiga", "saturn" to "Saturn", "mastersystem" to "Master System",
        "gamegear" to "Game Gear", "atari2600" to "Atari 2600", "neogeo" to "Neo Geo", "gb" to "Game Boy", "gbc" to "Game Boy Color", "gba" to "Game Boy Advance",
        "pcengine" to "PC Engine", "segacd" to "Sega CD", "msx" to "MSX", "fbneo" to "Arcade (FinalBurn Neo)").getOrElse(s) { s.uppercase() }

    private fun romPicks(): Map<String, Boolean> = prefs.getStringSet("rom_places", null).orEmpty()
        .mapNotNull { e -> e.split('=').takeIf { it.size == 2 }?.let { it[0] to (it[1] == "internal") } }.toMap()

    /** Where each system's games come from, for every step after this (scripts, settings files, checks). */
    /**
     * 72u (REVIEW_FABLE_29NOV.md): the run's storage answers (wizard Systems page) and the games folder its "Use this"
     * confirmed, kept in prefs so a Continue after Android closed RGF and a Try again use the same rule. A new run's own
     * questions (the Systems page, the S2 box) set them afresh. Saved rom_places are only the Systems page's defaults.
     */
    private var romPlacesThisRun: Map<String, Boolean>
        get() = prefs.getStringSet(RUN_ROM_PLACES, null).orEmpty().mapNotNull { e -> e.split('=').takeIf { it.size == 2 }?.let { it[0] to (it[1] == "internal") } }.toMap()
        set(v) { prefs.edit().putStringSet(RUN_ROM_PLACES, v.map { "${it.key}=${if (it.value) "internal" else "card"}" }.toSet()).apply() }
    private var runGamesFolder: String?
        get() = prefs.getString(RUN_GAMES_FOLDER, null)?.takeIf { File(it).isDirectory }
        set(v) { prefs.edit().apply { if (v == null) remove(RUN_GAMES_FOLDER) else putString(RUN_GAMES_FOLDER, v) }.apply() }

    /** 72u: the mark left in the app's own data folder with its one try is still there (null = can't tell: the guard stands). */
    private fun blindMarkThere(pkg: String): Boolean? = try {
        val r = ShizukuShell.run("ls /sdcard/Android/data/$pkg/files/" + com.example.sdcardautoloadforandroidsetup.data.Build72cRules.BLIND_TRY_MARK)
        if (r.ok) true else if (r.err.contains("No such file", true) || r.text.contains("No such file", true)) false else null
    } catch (_: Exception) { null }

    /**
     * 1.0.0: where a blind-setup app (PPSSPP) already keeps its data folder, null if none is found anywhere, or
     * [BLIND_UNKNOWN] when it couldn't be checked (then nothing is pressed).
     */
    private fun blindDataFolder(pkg: String): String? = try {
        val sub = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.blindDataSub(pkg)
        if (sub == null || !waitForShell()) BLIND_UNKNOWN
        else {
            val out = ShizukuShell.run(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.blindDataFindCommand(pkg, sub)).text
            if (!com.example.sdcardautoloadforandroidsetup.data.Build72cRules.blindDataRan(out)) BLIND_UNKNOWN
            else com.example.sdcardautoloadforandroidsetup.data.Build72cRules.blindDataFound(out)
        }
    } catch (_: Exception) { BLIND_UNKNOWN }

    private val BLIND_UNKNOWN = "?"

    private fun applyRomPlaces() {
        val card = _uiState.value.selectedVolume?.path?.absolutePath.orEmpty()
        // 72t (RP6 72s): the confirmed games folder's storage wins for every system, unless this run chose another for it.
        val confirmed = prefs.getString("confirmed_games", null)?.takeIf { File(it).isDirectory } ?: runGamesFolder
        val onCard = confirmed != null && card.isNotBlank() && com.example.sdcardautoloadforandroidsetup.data.RomFolders.rootOf(File(confirmed)).trimEnd('/') == card.trimEnd('/')
        val roots = com.example.sdcardautoloadforandroidsetup.data.RomFolders.resolve(card, romPlacesThisRun, confirmedOnCard = onCard,
            confirmedInternal = confirmed != null && !onCard && com.example.sdcardautoloadforandroidsetup.data.RomFolders.isInternal(confirmed))
        com.example.sdcardautoloadforandroidsetup.data.RomFolders.chosenRoots = roots
        _uiState.update { it.copy(romInside = roots.keys.map(::romLabel).sorted()) }
    }

    fun refreshRomPlaces() { viewModelScope.launch(Dispatchers.IO) { applyRomPlaces() } }

    /** Next on the systems page: a chosen system with games on internal storage and on the card is asked about (owner, 26 Nov). */
    fun systemsNext(next: Int) {
        val card = _uiState.value.selectedVolume?.path?.absolutePath.orEmpty()
        romPlacesThisRun = emptyMap(); runGamesFolder = null // 72u: a new wizard run's own answers
        val systems = romSystems(_uiState.value.systemsOn)
        viewModelScope.launch(Dispatchers.IO) {
            lookForGames(GAMES_LOOK_AGE_MS) // 29 Dec
            val saved = romPicks()
            val asks = com.example.sdcardautoloadforandroidsetup.data.RomFolders.inBoth(card, systems).map { (s, i, c) -> RomAsk(s, romLabel(s), i, c) }.sortedBy { it.label }
            _uiState.update {
                if (asks.isEmpty()) it.copy(wizardPage = next)
                else it.copy(romAsk = asks, romAskNext = next, romPlaces = asks.associate { a -> a.system to (saved[a.system] ?: false) })
            }
        }
    }

    fun setRomPlace(system: String, internal: Boolean) = _uiState.update { it.copy(romPlaces = it.romPlaces + (system to internal)) }

    fun setAllRomPlaces(internal: Boolean) = _uiState.update { s -> s.copy(romPlaces = s.romAsk.associate { it.system to internal }) }

    /** [ok]: the answers are kept and the wizard goes on; otherwise it stays on the systems page. */
    fun romAskDone(ok: Boolean) {
        val s = _uiState.value
        // 1.0.0 (owner, 1 Dec; known issue 2): the same question asked by "Only some apps" after Use this. Its answers are for this
        // run (and saved as the Systems page's defaults); Back cancels the run, like the folder box.
        pendingRomAsk?.let { go ->
            pendingRomAsk = null
            _uiState.update { it.copy(romAsk = emptyList()) }
            if (!ok) { addLog("Set Up wasn't started (Back on the storage question)"); return }
            prefs.edit().putStringSet("rom_places", (romPicks() + s.romPlaces).map { "${it.key}=${if (it.value) "internal" else "card"}" }.toSet()).apply()
            romPlacesThisRun = romPlacesThisRun + s.romPlaces
            addLog("Games per system: " + s.romAsk.joinToString { a -> "${a.label} from " + if (s.romPlaces[a.system] == true) "internal storage" else "the SD card" })
            _uiState.update { it.copy(lookingAtGames = true) }
            runScope.launch { try { applyRomPlaces() } finally { _uiState.update { it.copy(lookingAtGames = false) } }; go.invoke() }
            return
        }
        if (ok) prefs.edit().putStringSet("rom_places", (romPicks() + s.romPlaces).map { "${it.key}=${if (it.value) "internal" else "card"}" }.toSet()).apply()
        if (ok) romPlacesThisRun = romPlacesThisRun + s.romPlaces // 72t: applied for this run only
        _uiState.update { it.copy(romAsk = emptyList(), wizardPage = if (ok) it.romAskNext else it.wizardPage) }
        if (ok) refreshRomPlaces()
    }

    fun toggleSystem(key: String) = _uiState.update { s ->
        val on = if (key in s.systemsOn) s.systemsOn - key else s.systemsOn + key
        // Build 72j: a system card pressed after the app list was changed goes back to the cards' own picks.
        prefs.edit().putStringSet("wizard_systems", on).putBoolean(PICKS_EXACT, false).apply()
        s.copy(systemsOn = on)
    }

    fun toggleFrontEnd(pkg: String) = _uiState.update { s ->
        val on = if (pkg in s.frontEndsOn) s.frontEndsOn - pkg else s.frontEndsOn + pkg
        prefs.edit().putStringSet("wizard_frontends", on).apply()
        s.copy(frontEndsOn = on)
    }

    fun setLook(apply: Boolean? = null, shape: RetroArchSetup.Shape? = null, shaderSet: RetroArchSetup.ShaderSet? = null,
                fastForward: Boolean? = null, resolution: Boolean? = null, cover: Boolean? = null) {
        _uiState.update { s ->
            s.copy(lookApply = apply ?: s.lookApply, lookShape = shape ?: s.lookShape, lookShaderSet = shaderSet ?: s.lookShaderSet,
                lookFastForward = fastForward ?: s.lookFastForward, lookResolution = resolution ?: s.lookResolution, coverOn = cover ?: s.coverOn)
        }
        val s = _uiState.value
        val edit = prefs.edit().putBoolean("look_ff", s.lookFastForward).putBoolean("look_resolution", s.lookResolution)
            .putBoolean("cover_on", s.coverOn)
        // Only a choice the user made: until then the shaders follow the power level.
        if (shape != null) edit.putString("look_shape", shape.name)
        if (shaderSet != null) edit.putString("look_shader_set", shaderSet.name)
        edit.apply()
    }

    fun setTidy(roms: Boolean? = null, bios: Boolean? = null) =
        _uiState.update { it.copy(tidyRoms = roms ?: it.tidyRoms, tidyBios = bios ?: it.tidyBios) }

    /** Counts what "tidy the card" would move (nothing moves yet). */
    fun refreshTidyPlan() {
        val sd = _uiState.value.selectedVolume?.path ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val p = try { CardTidy.plan(sd, manifest) } catch (_: Exception) { CardTidy.Plan(emptyList(), emptyList()) }
            _uiState.update { it.copy(tidyRomCount = p.roms.size, tidyBiosCount = p.bios.size, tidyCanUndo = CardTidy.canUndo(sd)) }
        }
    }

    /** Moves a file or folder on the card: by RGF Setup itself, else through the shell (some cards refuse the app; 74w). Never over anything. */
    private val cardRename: (File, File) -> Boolean = { a, b ->
        b.parentFile?.mkdirs()
        a.renameTo(b) || (ShizukuShell.isReady && !b.exists() && run { ShizukuShell.run("mv -n ${ShizukuShell.q(a.absolutePath)} ${ShizukuShell.q(b.absolutePath)}"); !a.exists() && b.exists() })
    }

    /** Looks (off the main thread) whether the games are one folder too deep. */
    private fun refreshLift(card: File) {
        val lift = com.example.sdcardautoloadforandroidsetup.data.GamesLift
        val p = if (_uiState.value.isRunning) null else try { lift.plan(card) } catch (_: Exception) { null }
        val undo = try { lift.canUndo(card) } catch (_: Exception) { false }
        _uiState.update { it.copy(liftFrom = p?.from.orEmpty(), liftTo = p?.to.orEmpty(), liftOn = it.liftOn && p != null, liftCanUndo = undo) }
    }

    fun setLift(on: Boolean) = _uiState.update { it.copy(liftOn = on && it.liftFrom.isNotEmpty()) }

    /** The folders the user confirmed and what was found before, after the games moved. */
    private fun gamesMoved(card: File) {
        val m = com.example.sdcardautoloadforandroidsetup.data.GamesLift.moved(card)
        if (m != null) for (k in listOf("confirmed_games", "confirmed_bios", "confirmed_fw")) prefs.getString(k, null)?.let { old ->
            com.example.sdcardautoloadforandroidsetup.data.GamesLift.nowAt(old, m)?.let { prefs.edit().putString(k, it).apply() } ?: if (old.equals(m.first, true)) prefs.edit().remove(k).apply() else Unit
        }
        RomFolders.confirmed = emptyMap(); com.example.sdcardautoloadforandroidsetup.data.FolderMap.current = emptyMap()
        com.example.sdcardautoloadforandroidsetup.data.BiosFolders.confirmed = null
        RomFolders.forgetDeeper(); applyConfirmedFolders()
    }

    /** At the start of a run: finishes off a move a power cut stopped, then moves the games up one folder when the user switched that on. */
    private fun runLift(card: File): Boolean {
        val lift = com.example.sdcardautoloadforandroidsetup.data.GamesLift
        if (lift.recover(card, cardRename)) { addLog("Games folder: a move that was cut off was put back"); gamesMoved(card) }
        if (!_uiState.value.liftOn) return false
        _uiState.update { it.copy(liftOn = false) }
        applyConfirmedFolders()
        val p = lift.plan(card) ?: run { addLog("Games folder: left as it is (the same file is in both places, or it was moved already)"); return false }
        ShizukuShell.run("am force-stop $ESDE_ID")
        val t0 = System.currentTimeMillis()
        // Android goes through every file of a moved folder for its own media list (46,661 files: 3.5 minutes), so the screen says how far it is.
        var n = 0
        val why = lift.apply(card, p) { a, b -> n++; _uiState.update { it.copy(runningLabel = "Setting up ${p.to} (${n.coerceAtMost(p.moves.size)}/${p.moves.size})") }; cardRename(a, b) }
        gamesMoved(card)
        if (why != null) { addLog("Games folder: $why", true); return false }
        // Older versions made these at the card's top and the apps never used them (their data is internal): only an empty one goes.
        val empty = listOf("ARMSX1", "ARMSX2", "ARMSX3").filter { File(card, it).let { d -> d.isDirectory && d.list()?.isEmpty() == true && d.delete() } }
        if (empty.isNotEmpty()) addLog("Empty folders removed: " + empty.joinToString())
        addLog("Games folder: ${p.moves.size} folders and files moved from ${p.from} up to ${p.to} in ${(System.currentTimeMillis() - t0) / 1000} s. Nothing was copied or replaced")
        return true
    }

    /** "Put back": the games go back one folder down. */
    fun undoLift() {
        val card = _uiState.value.selectedVolume?.path ?: return
        if (_uiState.value.isRunning) return
        viewModelScope.launch(Dispatchers.IO) {
            val why = com.example.sdcardautoloadforandroidsetup.data.GamesLift.undo(card, cardRename)
            gamesMoved(card)
            if (why != null) addLog("Games folder: $why", true) else addLog("Games folder: put back as it was. Run Set Up again so your apps find the games")
            refreshYourFolders()
        }
    }

    /**
     * Settings files that name a games folder by its full path, after the games moved ([GamesLift], by this handheld or another one with the same
     * card): only paths that are gone and are there in the new place. Folder permissions can't be rewritten: those apps' steps run again.
     */
    private fun repointMovedGames(sdRoot: File) {
        val lift = com.example.sdcardautoloadforandroidsetup.data.GamesLift
        val m = try { lift.moved(sdRoot) } catch (_: Exception) { null } ?: return
        val files = mutableListOf<Triple<String, String, File>>()
        fun add(pkg: String, f: File) { if (installed(pkg) && mayChange(pkg)) files += Triple(nameOf(pkg), pkg, f) }
        for ((pkg, rels) in com.example.sdcardautoloadforandroidsetup.data.Build75tRules.CONFIG_FILES) for (r in rels) add(pkg, access.resolve("Android/data/$pkg/files/$r"))
        add(RetroArchSetup.PACKAGE, access.resolve(RetroArchSetup.CFG))
        try { access.resolve("RetroArch/playlists").listFiles() } catch (_: Exception) { null }.orEmpty().filter { it.extension == "lpl" }.forEach { add(RetroArchSetup.PACKAGE, it) }
        add("org.ppsspp.ppsspp", File(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP"), "SYSTEM/ppsspp.ini"))
        add("org.dolphinemu.dolphinemu", access.resolve("Android/data/org.dolphinemu.dolphinemu/files/Config/Dolphin.ini"))
        add("info.cemu.cemu", access.resolve("Android/data/info.cemu.cemu/files/settings.xml"))
        add("com.flycast.emulator", access.resolve("Android/data/com.flycast.emulator/files/emu.cfg"))
        add(DOLPHIN_HANDHELD, access.resolve("DolphinForHandheld/Config/Dolphin.ini"))
        listOfNotNull(com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath), File("/storage/emulated/0/ES-DE")).forEach { d ->
            add(ESDE_ID, File(d, "settings/es_settings.xml")); add(ESDE_ID, File(d, "custom_systems/es_systems.xml")) }
        val done = mutableListOf<String>()
        for ((name, pkg, f) in files.distinctBy { it.third.absolutePath }) attempt(name, pkg, "games folder") {
            if (!isThere(f) || access.size(f) > 8L * 1024 * 1024) return@attempt
            val old = String(access.readBytes(f), Charsets.UTF_8)
            var new = lift.repoint(old, m)
            // After "Put back" the outer folder is still there, so ES-DE's own games folder is told apart by where the games are now.
            if (f.name == "es_settings.xml" && RomFolders.romsRoot(sdRoot.absolutePath)?.absolutePath.equals(m.second, true))
                new = Regex("(name=\"ROMDirectory\"\\s+value=\")" + Regex.escape(m.first) + "(/?\")", RegexOption.IGNORE_CASE).replace(new) { it.groupValues[1] + m.second + it.groupValues[2] }
            if (new == old) return@attempt
            ShizukuShell.run("am force-stop ${ShizukuShell.q(pkg)}")
            backupOnce(f)
            access.writeBytes(f, new.toByteArray(Charsets.UTF_8))
            if (String(access.readBytes(f), Charsets.UTF_8) != new) throw java.io.IOException("${f.name} didn't read back")
            done += "$name (${f.name})"
        }
        if (done.isNotEmpty()) addLog("Games folder: now ${m.second} in " + done.joinToString() + " (read back)")
    }

    fun undoTidy() {
        if (!com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS) return // "Tidy the card" moves files: developer builds only
        val sd = _uiState.value.selectedVolume?.path ?: return
        viewModelScope.launch(Dispatchers.IO) { CardTidy.undo(sd, log); refreshTidyPlan(); if (!_uiState.value.isRunning) reloadCard(sd) }
    }

    private fun runTidy(sd: File) {
        if (!com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS) return // "Tidy the card" moves files: developer builds only
        val s = _uiState.value
        if (!s.tidyRoms && !s.tidyBios) return
        val p = try { CardTidy.plan(sd, manifest) } catch (_: Exception) { return }
        CardTidy.apply(sd, (if (s.tidyRoms) p.roms else emptyList()) + (if (s.tidyBios) p.bios else emptyList()), log)
    }

    /** Test commands skip the questions. */
    @Volatile private var raAskOff = false

    /**
     * Every run started by hand goes through here: the RetroAchievements login is confirmed first.
     * [ownedTicked]: the user's own apps that start out ticked "set up too" (a continued run's earlier answer).
     */
    private fun askRaThen(cannoli: Boolean, ownedTicked: Set<String> = emptySet(), scope: (() -> Set<String>)? = null, start: () -> Unit) {
        if (_uiState.value.isRunning) return
        if (raAskOff) { keepAnswers(); start(); return } // build 72c: a Continue of this run reuses these, never asks
        // 72r (Cocoon-72p finding 3): a run of picked apps only asks what applies to them (RetroAchievements, terms, defaults).
        // Only for a run of exactly the picked apps ("only these"): a wizard run may set up more than its list.
        askScope = if (!_uiState.value.pickerOnly) null else try { scope?.invoke()?.map(::pkgForId)?.toSet() } catch (_: Exception) { null }
        // 72r (finding 2): "Set it up again" on an app's own sheet starts with that app ticked in "You already have…".
        val ticked = ownedTicked + sheetPick.also { sheetPick = emptySet() }
        pendingRun = { askOwnedThen(ticked, scope) { askCannoliThen(cannoli) { askTermsThen { keepAnswers(); start() } } } }
        if (!com.example.sdcardautoloadforandroidsetup.data.Build72cRules.raAskApplies(askScope)) { val run = pendingRun; pendingRun = null; run?.invoke(); return }
        _uiState.update { it.copy(raAsk = true, raMessage = "") }
    }

    /**
     * 72s (S1, Odin 3: a Xendroid-only run asked "Update to default settings?" for PPSSPP Gold and Mupen64Plus FZ Pro): the apps
     * a run of only the picked apps covers, also when it didn't come through the RetroAchievements question; null = a whole run.
     */
    private fun beforeStartScope(): Set<String>? = askScope ?: _uiState.value.let { st ->
        if (st.pickerOnly && st.pickerSelected.isNotEmpty()) st.pickerSelected.map(::pkgForId).toSet() else null }

    /** 72r: the packages a run of picked apps covers (null = a whole run), for the questions before Start. */
    @Volatile private var askScope: Set<String>? = null
    /** 72r: the app whose own sheet said "Set it up again" (ticked in "You already have some of these apps"). */
    @Volatile private var sheetPick: Set<String> = emptySet()

    /**
     * 72s (S2, PROBLEM_LOG.md "Odin 3 Xendroid-only test"): a run of only the picked apps goes straight to the Run page, so the
     * Ready page's "Your folders" never showed. Before it starts, one box says which games folder it uses ("Games folder:
     * <path> (N games)") with Use this / Change (the Your folders picker), plus the BIOS folder only when a ticked app needs
     * BIOS. No games folder found: said plainly, with Change or "Make <storage>/Roms".
     */
    private fun askFoldersThen(start: () -> Unit) {
        romPlacesThisRun = emptyMap(); runGamesFolder = null // 72u: a new picker run's own answers
        _uiState.update { it.copy(lookingAtGames = true, folderNote = "") }
        runScope.launch {
            val ask = try { folderAskNow() } catch (_: Exception) { null } finally { _uiState.update { it.copy(lookingAtGames = false) } }
            if (ask == null) { start(); return@launch }
            pendingFolders = start
            _uiState.update { it.copy(folderAsk = ask) }
        }
    }

    /** The folder box's rows for this run's picks, or null when there is nothing to show (no storage chosen). */
    private fun folderAskNow(): FolderAsk? {
        applyConfirmedFolders()
        lookForGames(GAMES_LOOK_AGE_MS) // 29 Dec: the console folders in this box are where the games are, whatever the folders are called
        val card = _uiState.value.selectedVolume?.path ?: return null
        val games = RomFolders.frontEndRoot(card.absolutePath) ?: RomFolders.romsRoot(RomFolders.INTERNAL)
        val count = games?.let { RomFolders.gamesIn(it) } ?: 0
        val picked = _uiState.value.pickerSelected.map(::pkgForId).toSet()
        val needBios = manifest.apps.any { it.packageName in picked && it.biosSets.isNotEmpty() }
        val bios = if (needBios) com.example.sdcardautoloadforandroidsetup.data.BiosFolders.dir(card) else null
        val found = games?.let { g -> com.example.sdcardautoloadforandroidsetup.data.Build72cRules.foundHow(g.absolutePath, RomFolders.rootOf(g),
            prefs.getString("confirmed_games", null)) }.orEmpty()
        // 26 Dec (owner, RG 55G1, ARMSX2 on its own): which console folder the picked apps get, said before the run (up to 4).
        val apps = if (games == null) emptyList() else picked.flatMap { RomFolders.PACKAGE_SYSTEMS[it].orEmpty() }.distinct().take(4).mapNotNull { s ->
            RomFolders.find(card.absolutePath, s)?.let { d -> AskFolder(romLabel(s), d.absolutePath, RomFolders.gameCount(d) == 0) } }
        // 72t: a system still taken from another storage is said (only one this run chose).
        val inside = RomFolders.chosenRoots.keys.filter { it in picked.flatMap { p -> RomFolders.PACKAGE_SYSTEMS[p].orEmpty() } }.joinToString { s -> romLabel(s) }
        return FolderAsk(
            count = count, apps = apps, inside = inside, bios = bios?.absolutePath.orEmpty(),
            games = games?.absolutePath.orEmpty(),
            gamesLine = (if (games == null) "No games folder was found on ${storageWords(card.absolutePath)}" else
                "Games folder: ${games.absolutePath} ($count games)" + if (found.isEmpty()) "" else " ($found)") +
                (if (inside.isEmpty()) "" else "; from internal storage: $inside"),
            biosLine = if (!needBios) null else if (bios == null) "BIOS folder: none found yet (a ticked app needs BIOS)" else "BIOS folder: ${bios.absolutePath}",
            makeAt = if (games == null) File(card, "Roms").absolutePath else null,
            appLines = apps.map { a -> "${a.label}: ${a.path}" + if (a.empty) " (no games in it yet)" else "" })
    }

    /** The folder box's answer: "use" goes on, "make" makes <storage>/Roms first, anything else cancels the run. */
    fun folderAskAnswer(answer: String) {
        val start = pendingFolders
        val ask = _uiState.value.folderAsk
        if (answer == "make" && ask?.makeAt != null) {
            val made = File(ask.makeAt).let { it.isDirectory || it.mkdirs() }
            addLog(if (made) "Your folders: made ${ask.makeAt} for your games" else "Your folders: couldn't make ${ask.makeAt}", !made)
            if (made) { runScope.launch { _uiState.update { it.copy(folderAsk = try { folderAskNow() } catch (_: Exception) { null }) } }; return }
        }
        pendingFolders = null
        _uiState.update { it.copy(folderAsk = null) }
        if (answer == "use" && start != null) {
            ask?.let { addLog(it.gamesLine + it.appLines.joinToString("") { l -> "; $l" } + (it.biosLine?.let { b -> "; $b" } ?: "")) }
            runGamesFolder = ask?.games?.takeIf { it.isNotBlank() } // 72t: its storage wins for every system this run
            // 72u (Thor 72t: "isn't responding" twice right after Use this): the storage walk runs off the main thread.
            _uiState.update { it.copy(lookingAtGames = true) }
            runScope.launch {
                val asks = try { applyRomPlaces(); onlyRomAsks() } catch (_: Exception) { emptyList() } finally { _uiState.update { it.copy(lookingAtGames = false) } }
                if (asks.isEmpty()) start.invoke()
                else {
                    // 1.0.0 (known issue 2): a ticked app's system with games on both storages is asked about, as the wizard does.
                    // Each starts on its saved answer, else the storage with more of its games (RP6 73b: 16 internal vs 1 on the card).
                    val saved = romPicks() // the saved answer, else the SD card ticked first (76y11, owner 7 Dec: no "more games wins")
                    pendingRomAsk = start
                    _uiState.update { it.copy(romAsk = asks, romPlaces = asks.associate { a -> a.system to (saved[a.system] ?: false) }) }
                }
            }
        }
    }

    /** 1.0.0: the ticked apps' systems that have games on internal storage and on the card. */
    private fun onlyRomAsks(): List<RomAsk> {
        val card = _uiState.value.selectedVolume?.path?.absolutePath.orEmpty()
        val picked = _uiState.value.pickerSelected.map(::pkgForId).toSet()
        val systems = picked.flatMap { RomFolders.PACKAGE_SYSTEMS[it].orEmpty() }.toSet()
        return RomFolders.inBoth(card, systems).map { (s, i, c) -> RomAsk(s, romLabel(s), i, c) }.sortedBy { it.label }
    }

    @Volatile private var pendingRomAsk: (() -> Unit)? = null

    /** The folder box is open and a folder was changed with its picker: its rows read again. */
    fun folderAskChanged(kind: String, uri: android.net.Uri) {
        runScope.launch { confirmFolderNow(kind, uri); val a = try { folderAskNow() } catch (_: Exception) { null }; _uiState.update { it.copy(folderAsk = a) } }
    }

    data class FolderAsk(val games: String, val gamesLine: String, val biosLine: String?, val makeAt: String?, val appLines: List<String> = emptyList(),
        val count: Int = 0, val apps: List<AskFolder> = emptyList(), val inside: String = "", val bios: String = "")

    /** One console's folder in the folder box: [empty] = no games in it yet. */
    data class AskFolder(val label: String, val path: String, val empty: Boolean)

    @Volatile private var pendingFolders: (() -> Unit)? = null

    @Volatile private var foldersOk = false

    /** Installed apps Golden Card knows that it didn't install itself: the user's own setups. */
    private fun ownedApps(): List<AppEntry> = manifest.apps.filter {
        apkManager.isPackageInstalled(it.packageName) && it.packageName != AppDownloader.OBTAINIUM_PACKAGE &&
            !com.example.sdcardautoloadforandroidsetup.data.GammaOs.isProtected(app, it.packageName) &&
            prefs.getLong("gcinstall_${it.packageName}", -1L) != installTime(it.packageName)
    }

    private fun askOwnedThen(ticked: Set<String>, scope: (() -> Set<String>)? = null, start: () -> Unit) {
        protectedApps = emptySet()
        allowedOwned = emptySet()
        runScope.launch {
            // Only apps this run will set up: one the user left unticked is not asked about (GameNative on the Duo, 26 Nov).
            val only = try { scope?.invoke() } catch (_: Exception) { null }
            val own = try { ownedApps().filter { only == null || it.id in only || it.packageName in only } } catch (_: Exception) { emptyList() }
            if (own.isEmpty()) start()
            else {
                pendingOwned = start
                _uiState.update { it.copy(ownedAsk = own, ownedTicked = ticked.filter { p -> own.any { a -> a.packageName == p } }.toSet()) }
            }
        }
    }

    /** Ticks or unticks one of the user's own apps in the question (ticked = set it up too). */
    fun toggleOwned(pkg: String) = _uiState.update {
        it.copy(ownedTicked = if (pkg in it.ownedTicked) it.ownedTicked - pkg else it.ownedTicked + pkg)
    }

    /** true = go on: the ticked apps are set up too and the others left as they are. false = cancel the run. */
    fun ownedAnswer(go: Boolean) {
        val start = pendingOwned
        pendingOwned = null
        val asked = _uiState.value.ownedAsk
        val ticked = _uiState.value.ownedTicked
        _uiState.update { it.copy(ownedAsk = emptyList(), ownedTicked = emptySet()) }
        if (!go || start == null) return
        allowedOwned = ticked
        val left = asked.filter { it.packageName !in ticked }
        protectedApps = left.map { it.packageName }.toSet()
        if (left.isNotEmpty()) addLog("Left as they are: " + left.joinToString { it.name })
        val too = asked.filter { it.packageName in ticked }
        if (too.isNotEmpty()) addLog("Yours, set up too because you ticked them: " + too.joinToString { it.name })
        start.invoke()
    }

    /** May this run change [pkg]? (ticked, when only some apps are set up; never one the user wants left alone) */
    private fun mayChange(pkg: String): Boolean = pkg !in protectedApps && onlyPackages?.contains(pkg) != false &&
        !com.example.sdcardautoloadforandroidsetup.data.GammaOs.isProtected(app, pkg) // GammaOS fork (owner rule): GammaOS's own apps are never changed

    private val cannoliPkg = "dev.cannoli.scorza"

    /** Asks before Cannoli is given the shared games folder, unless it already has one. */
    private fun askCannoliThen(coming: Boolean, start: () -> Unit) {
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliRoms = false
        val card = _uiState.value.selectedVolume?.path?.absolutePath
        // GammaOS fork (Duo Lite, 2 Dec): Cannoli left as it is in "You already have these apps" isn't set up, so nothing to ask.
        if (!coming || card == null || (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs && cannoliPkg in protectedApps) || com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliHasRoms(card)) { start(); return }
        pendingCannoli = start
        _uiState.update { it.copy(cannoliAsk = true) }
    }

    /** Apps whose first page is a terms page a script can accept (only with the user's yes): YabaSanshiro's START. */
    private fun termsApps(): List<String> {
        // Build 72m (Classic 72l: only DuckStation + RPCSX ticked, yet the terms box named YabaSanshiro 2 Pro): same scope as
        // the "Update to default settings?" part of the box.
        val off = preStartOff()
        return com.example.sdcardautoloadforandroidsetup.data.Build72cRules.paidAskList(YABA_PKGS.toList(), off) {
            com.example.sdcardautoloadforandroidsetup.data.Build72cRules.inScope(it, beforeStartScope()) && mayChange(it) && (apkManager.isPackageInstalled(it) || paidApkThere(it)) }.map { nameOf(it) }.distinct()
    }

    /**
     * Build 72l/72m: the questions before Start come before the run's own scope is set, so with exact picks the wizard's choice
     * decides which apps they may name: every package it leaves alone is left out.
     */
    private fun preStartOff(): Set<String> =
        if (prefs.getBoolean(PICKS_EXACT, false)) try { wizardChoiceNow().off } catch (_: Exception) { emptySet() } else emptySet()

    private fun paidApkThere(pkg: String): Boolean = try {
        paidApkDir(pkg).listFiles().orEmpty().any { it.name.endsWith(".apk", true) }
    } catch (_: Exception) { false }

    /**
     * Download/PaidAPKs/<package>: the owner's quiet extra for the test handhelds (owner, 27 Nov 11:5x). Review finding 15:
     * in a build without the developer hooks a PAID app (PLAY_PAID) is never taken from there, only from the Play Store, so
     * its folder reads as absent. Other own-APK apps (not sold on the Play Store) still use the user's own copy.
     */
    private fun paidApkDir(pkg: String): File =
        if (com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS || pkg !in PLAY_PAID) File("/storage/emulated/0/Download/PaidAPKs", pkg)
        else File("/storage/emulated/0/Download/PaidAPKs/.not-used-in-this-build", pkg)

    /**
     * Asked before Start when an app on the list has first-run terms (owner item 5): "Accept these apps' first-run terms for
     * you?". Yes: their scripts press the terms page's button; No: that page is left to the user (a "by hand" line). A test
     * run (no one to answer) uses the last answer, "no" until one is given.
     */
    private fun askTermsThen(start: () -> Unit) {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        taps.acceptTerms = prefs.getBoolean("accept_terms", false)
        paidPreYes = emptySet(); paidPreNo = emptySet()
        prefs.edit().remove("ans_paid_yes").remove("ans_paid_no").apply()
        if (raAskOff) { start(); return }
        runScope.launch {
            val apps = try { termsApps() } catch (_: Exception) { emptyList() }
            val paid = try { paidPreApps() } catch (_: Exception) { emptyList() }
            if (apps.isEmpty() && paid.isEmpty()) start()
            else { pendingTerms = start; _uiState.update { it.copy(termsAsk = true, termsApps = apps, termsPaid = paid, termsPaidYes = null) } }
        }
    }

    /**
     * Ticked paid or own-APK apps with "Update to default settings?" that are installed or will be (their APK is in
     * Download/PaidAPKs): asked before Start (owner, test 68; Konkr, Duo, Classic only saw it on Results).
     */
    private fun paidPreApps(): List<String> {
        // Build 72l (Classic 72k: PPSSPP Gold, Mupen64Plus FZ Pro, Redream, Dolphin for Handheld, YabaSanshiro listed though none
        // was ticked): this box comes before the run's own scope is set, so with exact picks the wizard's choice decides.
        val off = preStartOff()
        return com.example.sdcardautoloadforandroidsetup.data.Build72cRules.paidAskList(PAID_DEFAULTS, off) {
            com.example.sdcardautoloadforandroidsetup.data.Build72cRules.inScope(it, beforeStartScope()) && mayChange(it) && (apkManager.isPackageInstalled(it) || paidApkThere(it)) }
    }

    /** Answered before Start: yes = applied at the end of the run by itself; no = not asked again on Results. */
    @Volatile private var paidPreYes: Set<String> = emptySet()
    @Volatile private var paidPreNo: Set<String> = emptySet()

    /** The "Update to default settings?" part of the box before Start (only when it also asks about terms; else it answers). */
    fun paidPreAnswer(yes: Boolean) {
        _uiState.update { it.copy(termsPaidYes = yes) }
        if (_uiState.value.termsApps.isEmpty()) termsAnswer(_uiState.value.let { prefs.getBoolean("accept_terms", false) })
    }

    /** The answers given before Start, applied once the run's own steps are done (the tap helper is still up). */
    private fun applyPaidPreAnswered() {
        val pkgs = paidPreYes.filter { apkManager.isPackageInstalled(it) && mayChange(it) }
        if (pkgs.isEmpty()) return
        _uiState.update { it.copy(paidAsk = it.paidAsk - pkgs.toSet(), runningLabel = "Updating to default settings") }
        addLog("Update to default settings (you said yes before Start): " + pkgs.joinToString { paidName(it) })
        for (pkg in pkgs) try { paidDefaults(pkg)?.let { addLog(it) } } catch (e: Exception) { addLog(paidName(pkg) + ": default settings couldn't be set (" + why(e) + ")", true) }
    }

    /** true = accept their first-run terms for the user, false = leave those pages to the user, null = cancel the run. */
    fun termsAnswer(accept: Boolean?) {
        val start = pendingTerms
        pendingTerms = null
        val st = _uiState.value
        _uiState.update { it.copy(termsAsk = false) }
        if (accept == null) return
        if (st.termsApps.isNotEmpty()) {
            prefs.edit().putBoolean("accept_terms", accept).apply()
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.acceptTerms = accept
            addLog(if (accept) "First-run terms: you said RGF Setup may accept them for you (" + st.termsApps.joinToString() + ")"
                else "First-run terms: left for you to accept in each app")
        }
        if (st.termsPaid.isNotEmpty()) when (st.termsPaidYes) {
            true -> { paidPreYes = st.termsPaid.toSet(); prefs.edit().putStringSet("ans_paid_yes", paidPreYes).putStringSet("ans_paid_no", emptySet()).apply(); addLog("Update to default settings: yes, for " + st.termsPaid.joinToString { paidName(it) } + " (done at the end of the run)") }
            false -> { paidPreNo = st.termsPaid.toSet(); prefs.edit().putStringSet("ans_paid_no", paidPreNo).putStringSet("ans_paid_yes", emptySet()).apply(); addLog("Update to default settings: no, their own settings are kept (" + st.termsPaid.joinToString { paidName(it) } + ")") }
            null -> addLog("Update to default settings: not answered before Start, so it is asked on Results")
        }
        start?.invoke()
    }

    /**
     * The answers to the questions before a run, kept on disk so Continue (even after RGF Setup was closed or the handheld
     * restarted) doesn't ask again: Cannoli's games folder, using own APKs, the user's own apps left alone, the terms.
     */
    private fun keepAnswers() {
        answersKept = true
        prefs.edit().putBoolean("answers_kept", true)
            .putBoolean("ans_cannoli", com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliRoms)
            .putBoolean("ans_own_apks", useOwnApks)
            .putStringSet("ans_protected", protectedApps).putStringSet("ans_allowed", allowedOwned).apply()
    }

    private fun restoreAnswers() {
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliRoms = prefs.getBoolean("ans_cannoli", false)
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.acceptTerms = prefs.getBoolean("accept_terms", false)
        useOwnApks = prefs.getBoolean("ans_own_apks", false)
        protectedApps = prefs.getStringSet("ans_protected", emptySet()).orEmpty().toSet()
        allowedOwned = prefs.getStringSet("ans_allowed", emptySet()).orEmpty().toSet()
        paidPreYes = prefs.getStringSet("ans_paid_yes", emptySet()).orEmpty().toSet()
        paidPreNo = prefs.getStringSet("ans_paid_no", emptySet()).orEmpty().toSet()
    }

    /** "No" to "Carry on where you left off?": the stopped run is forgotten and the next Start begins fresh. */
    fun forgetStoppedRun() {
        answersKept = false
        prefs.edit().putBoolean("run_in_progress", false).putBoolean("answers_kept", false).remove("ans_paid_yes").remove("ans_paid_no").apply()
        _uiState.update { it.copy(interrupted = false) }
    }

    /** true = Cannoli may use the shared games folder, false = set it up without, null = cancel the run. */
    fun cannoliAnswer(allow: Boolean?) {
        val start = pendingCannoli
        pendingCannoli = null
        _uiState.update { it.copy(cannoliAsk = false) }
        if (allow == null) return
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliRoms = allow
        start?.invoke()
    }

    /** [look] with the waiting box up, so nothing can be pressed (or look dead) between two questions. */
    private inline fun <T> looking(look: () -> T): T {
        _uiState.update { it.copy(lookingAtGames = true) }
        return try { look() } finally { _uiState.update { it.copy(lookingAtGames = false) } }
    }

    /** If there are APKs on the handheld or card for apps this run would download ([ids]), asks whether it may use them. */
    private fun askOwnApksThen(ids: () -> Set<String>, start: () -> Unit) {
        useOwnApks = false
        if (raAskOff) { start(); return }
        runScope.launch {
            val n = try { looking { ownApksFor(ids()) } } catch (_: Exception) { 0 }
            val next = { askKeysThen(ids) { askPlayUpdatesThen(ids().map(::pkgForId).toSet(), start) } }
            if (n == 0) { prefs.edit().putBoolean("ans_own_apks", false).apply(); next() } else { pendingOwn = next; _uiState.update { it.copy(ownApkAsk = n) } }
        }
    }

    @Volatile private var pendingKeys: (() -> Unit)? = null
    @Volatile private var keysIds: Set<String> = emptySet()

    /** For ticked apps that need keys or firmware (Eden, Vita3K, PS3): shows what was found and lets the user choose (owner's rule). */
    private fun askKeysThen(ids: () -> Set<String>, start: () -> Unit) {
        runScope.launch {
            keysIds = ids()
            val rows = try { looking { keyChoices() } } catch (_: Exception) { emptyList() }
            // Lossless.dll is optional: with nothing else to show and no file found, it is offered once, not before every run.
            val onlyOffer = rows.all { it.key == FirmwareFinder.LOSSLESS && it.path == null } && prefs.getBoolean("lossless_asked", false)
            if (rows.isEmpty() || onlyOffer) start() else { pendingKeys = start; _uiState.update { it.copy(keysAsk = rows, keysMessage = "") } }
        }
    }

    private fun keyChoices(): List<KeyChoice> {
        val sd = _uiState.value.selectedVolume?.path ?: return emptyList()
        val pkgs = keysIds.map(::pkgForId).filter { it in FirmwareFinder.NEEDS && mayChange(it) }.toSet()
        if (pkgs.isEmpty()) return emptyList()
        val all = FirmwareFinder.all(sd)
        val used = FirmwareFinder.scan(all, firmwareOverrides(), knownFirmware())
        return FirmwareFinder.LABELS.mapNotNull { (key, label) ->
            val apps = pkgs.filter { key in FirmwareFinder.NEEDS.getValue(it) }
            if (apps.isEmpty()) null else KeyChoice(key, label,
                apps.map { p -> manifest.apps.firstOrNull { it.packageName == p }?.name ?: p }.distinct().joinToString(),
                used[key]?.absolutePath, (listOfNotNull(used[key]) + all[key].orEmpty()).map { it.absolutePath }.distinct(),
                if (key == FirmwareFinder.LOSSLESS && used[key]?.let { FirmwareFinder.hasReadyShaders(it) } == false) FirmwareFinder.LOSSLESS_OLD else "")
        }
    }

    /** The user picked one of the files found for [key]. */
    fun keysPick(key: String, path: String) {
        prefs.edit().putString("fw_$key", path).putStringSet("fw_known_$key", _uiState.value.keysAsk.firstOrNull { it.key == key }?.options.orEmpty().toSet()).apply()
        runScope.launch { refreshKeys("") }
    }

    /** The keys and firmware files there were when the user chose one (29 Dec): only a newer one added since then replaces it. */
    private fun knownFirmware(): Map<String, Set<String>> = FirmwareFinder.LABELS.keys.associateWith { prefs.getStringSet("fw_known_$it", emptySet()).orEmpty().toSet() }

    /** The user's keys and firmware files this run uses: their choice, or something newer added since. */
    private fun keyFiles(sd: File): Map<String, File> = FirmwareFinder.scan(FirmwareFinder.all(sd), firmwareOverrides(), knownFirmware())

    private fun refreshKeys(message: String) {
        if (_uiState.value.keysAsk.isEmpty()) return
        val rows = try { keyChoices() } catch (_: Exception) { return }
        _uiState.update { if (it.keysAsk.isEmpty()) it else it.copy(keysAsk = rows, keysMessage = message) }
    }

    /** true = go on with these files, false = cancel the run. */
    fun keysAnswer(go: Boolean) {
        val start = pendingKeys
        pendingKeys = null
        val rows = _uiState.value.keysAsk
        _uiState.update { it.copy(keysAsk = emptyList(), keysMessage = "") }
        if (!go) return
        if (rows.any { it.key == FirmwareFinder.LOSSLESS }) prefs.edit().putBoolean("lossless_asked", true).apply()
        rows.forEach { r -> addLog("${r.label}: " + (r.path?.let { File(it).name } ?: "none")) }
        start?.invoke()
    }

    /** How many of the user's own APKs are for an app in [ids] that isn't installed yet. */
    private fun ownApksFor(ids: Set<String>): Int {
        val wanted = ids.filter { !it.startsWith("link:") && it != ESDE_ID }.map(::pkgForId).filter { !installed(it) }.toSet()
        if (wanted.isEmpty()) return 0
        return ownApks().count { f -> apkManager.readApkFile(f)?.packageName?.let { it in wanted } == true }
    }

    /** true = use matching APKs, false = download everything, null = cancel the run. */
    // ---------------- 76y36: paid Play Store apps behind the tested version ----------------

    @Volatile private var pendingPlay: (() -> Unit)? = null

    /**
     * 76y36 (owner, 12 Dec): the paid Play Store apps (OwnApps.PLAY_PAID; free apps such as PPSSPP come from GitHub during the run)
     * in [packages] (null = all of them) that were installed by the Play Store and are older than the newest version in
     * manifest.json provenVersions. None: [go] at once. Tests ("only:") never ask.
     */
    private fun playBehind(packages: Set<String>?): List<com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.Behind> {
        val pm = app.packageManager
        val names = com.example.sdcardautoloadforandroidsetup.data.OwnApps.OWN_APK_APPS.toMap()
        return FROM_PLAY.filter { packages == null || it in packages }.mapNotNull { pkg ->
            val have = installedVersion(pkg).ifEmpty { return@mapNotNull null }
            val from = try {
                if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
                else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
            } catch (_: Exception) { null }
            if (from != com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.PLAY_STORE) return@mapNotNull null
            val proven = manifest.apps.firstOrNull { it.packageName == pkg }?.provenVersions.orEmpty()
            val tested = com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.behind(have, proven) ?: return@mapNotNull null
            com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.Behind(pkg,
                manifest.apps.firstOrNull { it.packageName == pkg }?.name ?: names[pkg] ?: pkg, have, tested)
        }.sortedBy { it.name }
    }

    private fun askPlayUpdatesThen(packages: Set<String>?, go: () -> Unit) {
        if (raAskOff) { go(); return }
        runScope.launch {
            val behind = {
                val b = try { playBehind(packages) } catch (_: Exception) { emptyList() }
                if (b.isEmpty()) go() else { pendingPlay = go; _uiState.update { it.copy(playAsk = b) } }
            }
            // 76y99zu: free apps only the Play Store has come first (DuckStation ticked, but not installed).
            val missing = playMissing(packages)
            if (missing.isEmpty()) { behind(); return@launch }
            pendingPlay = behind
            _uiState.update { it.copy(playAsk = missing) }
        }
    }

    /** Ticked free Play Store apps that aren't installed; none on a handheld without the Play Store (the run then says so). */
    private fun playMissing(packages: Set<String>?): List<com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.Behind> =
        com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.missing(packages, { installed(it) },
            { pkg -> manifest.apps.firstOrNull { it.packageName == pkg }?.name ?: pkg })

    /** "Update now": opens the Play Store page of the first app still behind; when none are left, the run starts. */
    fun playUpdateNext() {
        runScope.launch {
            val now = _uiState.value.playAsk
            val pkgs = now.map { it.pkg }.toSet()
            val left = if (now.any { it.notInstalled }) playMissing(pkgs) else try { playBehind(pkgs) } catch (_: Exception) { emptyList() }
            _uiState.update { it.copy(playAsk = left) }
            val next = left.firstOrNull() ?: run { playAnswer(true); return@launch }
            val c = app.applicationContext
            val open = { u: String -> c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            try { open(com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.storeLink(next.pkg)) }
            catch (_: Exception) { try { open(com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.webLink(next.pkg)) } catch (_: Exception) {} }
        }
    }

    /** [start]: the run starts (apps still behind are noted in the log); otherwise Set Up isn't started. */
    fun playAnswer(start: Boolean) {
        val go = pendingPlay
        val left = _uiState.value.playAsk
        pendingPlay = null
        _uiState.update { it.copy(playAsk = emptyList()) }
        if (!start) { addLog("Set Up wasn't started (Back on the Play Store question)"); return }
        left.filterNot { it.notInstalled }.forEach { addLog("${it.name}: ${it.installed} is older than the version RGF Setup tested (${it.tested}); update it in the Play Store") }
        go?.invoke()
    }

    fun ownApkAnswer(use: Boolean?) {
        val start = pendingOwn
        pendingOwn = null
        _uiState.update { it.copy(ownApkAsk = 0) }
        // Review finding 13: kept on disk once given (keepAnswers ran before this question).
        if (use != null) { useOwnApks = use; prefs.edit().putBoolean("ans_own_apks", use).apply(); start?.invoke() }
    }

    /** The answer: [go] starts the waiting run, otherwise nothing happens. */
    fun raAnswer(go: Boolean) {
        val start = pendingRun
        pendingRun = null
        _uiState.update { it.copy(raAsk = false) }
        if (go) start?.invoke()
    }

    private fun chosenLook(): RetroArchSetup.Look? = _uiState.value.let { s ->
        if (!s.lookApply) null else RetroArchSetup.Look(
            stretch = s.lookShape == RetroArchSetup.Shape.STRETCH, shaders = s.lookShaderSet != RetroArchSetup.ShaderSet.NONE,
            fastForward = s.lookFastForward, shape = s.lookShape, shaderSet = s.lookShaderSet)
    }

    /** This run's look as text: the first three fields are what older builds saved. */
    private fun lookText(look: RetroArchSetup.Look?): String =
        look?.let { "${it.stretch},${it.shaders},${it.fastForward},${it.effectiveShape.name},${it.effectiveShaders.name},$runResolution" }.orEmpty()

    /** Sets [runLook] and [runResolution] from [lookText]'s text (or an older build's three fields). */
    private fun readLook(text: String) {
        val f = text.split(",")
        runLook = if (f.size != 3 && f.size != 6) null else RetroArchSetup.Look(f[0] == "true", f[1] == "true", f[2] == "true",
            shape = RetroArchSetup.Shape.entries.firstOrNull { it.name == f.getOrNull(3) },
            shaderSet = RetroArchSetup.ShaderSet.entries.firstOrNull { it.name == f.getOrNull(4) })
        runResolution = f.size == 6 && f[5] == "true"
    }

    /** Takes the one "something is running" slot and runs [work] in it; false if a run already has it. */
    private fun runExclusive(label: String, work: suspend () -> Unit): Boolean {
        if (!busy.compareAndSet(false, true)) return false
        RunControl.reset()
        _uiState.update { it.copy(isRunning = true, runningLabel = label, stopping = false) }
        RunService.start(app, label) // Golden Card is on screen now; the notification goes when the run ends
        runScope.launch {
            val notify = runScope.launch {
                _uiState.map { it.runningLabel to it.stopping }.distinctUntilChanged().collect { (text, stopping) ->
                    // Stop can also come from the notification itself.
                    if (RunControl.stopRequested && !stopping) _uiState.update { it.copy(stopping = true) }
                    RunService.update(if (RunControl.stopRequested) STOPPING else text.ifBlank { label })
                }
            }
            try {
                work()
            } catch (e: Throwable) {
                addLog("Stopped: ${e.localizedMessage ?: e.javaClass.simpleName}", true)
            } finally {
                notify.cancel()
                RunService.stop(app)
                _uiState.update { it.copy(isRunning = false, runningLabel = "", pickerLoading = false, stopping = false) }
                RunControl.reset()
                busy.set(false)
            }
        }
        return true
    }

    /**
     * The wizard's Start. "new": the apps for the ticked systems and front ends (on top of the card's
     * list), then Set up from scratch; unticked systems' apps are left alone. "restore": the chosen saved setup.
     */
    fun wizardStart(mode: String) {
        val sd = _uiState.value.selectedVolume?.path ?: run { addLog("No SD card found", true); return }
        if (!_uiState.value.canRun) { addLog("Finish the Access page first", true); return }
        askRaThen(if (mode == "restore") installed(cannoliPkg) else cannoliPkg in _uiState.value.frontEndsOn, scope = if (mode == "restore") null else ({ wizardChoiceNow().ids.toSet() })) { if (mode == "restore") askRomPlacesThen(null) { wizardStartNow(mode, sd) } else askOwnApksThen({ wizardChoiceNow().ids }) {
            askRomPlacesThen(wizardChoiceNow().ids.map(::pkgForId).toSet()) { wizardStartNow(mode, sd) } } }
    }

    /**
     * 76y7 (owner, 7 Dec, Odin 3 Portal: a from-scratch run sent Switch to internal Roms/Switch and no question came up; the
     * Systems page's question only shows when that page is passed): right before Start, a system of these [packages] (null =
     * every system) with games on internal storage and its folder on the card, not answered this run, is asked about. The
     * answer goes through [romAskDone] (pendingRomAsk), like "Only some apps"; Back cancels the run.
     */
    private fun askRomPlacesThen(packages: Set<String>?, go: () -> Unit) {
        val card = _uiState.value.selectedVolume?.path?.absolutePath.orEmpty()
        val answered = romPlacesThisRun.keys
        _uiState.update { it.copy(lookingAtGames = true) }
        runScope.launch {
            val asks = try {
                val systems = packages?.flatMap { RomFolders.PACKAGE_SYSTEMS[it].orEmpty() }?.toSet() ?: RomFolders.ALIASES.keys
                RomFolders.inBoth(card, systems.filter { it !in answered }).map { (s, i, c) -> RomAsk(s, romLabel(s), i, c) }.sortedBy { it.label }
            } catch (_: Exception) { emptyList() } finally { _uiState.update { it.copy(lookingAtGames = false) } }
            if (asks.isEmpty()) { go(); return@launch }
            val saved = romPicks() // the saved answer, else the SD card (no "fuller wins" guess)
            pendingRomAsk = go
            _uiState.update { it.copy(romAsk = asks, romPlaces = asks.associate { a -> a.system to (saved[a.system] ?: false) }) }
        }
    }

    private fun wizardStartNow(mode: String, sd: File) {
        setFromScratch(mode != "restore")
        runExclusive("Getting ready") {
            installOnlyRun = false
            _uiState.update { it.copy(wizardPage = WIZARD_RUN_PAGE, runFinished = false) }
            runLook = chosenLook()
            runResolution = _uiState.value.lookApply && _uiState.value.lookResolution
            onlyPackages = null
            redoScripts = false
            plannedSkips = emptyList()
            if (mode != "restore") {
                loadPicker()
                val s = _uiState.value
                val c = wizardChoice(pickerApps, s.pickerSelected)
                // For this run only: the ticks remembered for the app picker stay as the user left them.
                _uiState.update { it.copy(pickerSelected = c.ids, pickerOnly = false) }
                // Only the scope: which scripts are repeated is [redoScripts].
                onlyPackages = if (c.off.isEmpty()) null
                    else (manifest.apps.map { it.packageName } + bundledPackages + c.ids.map(::pkgForId)).toSet() - c.off
                plannedSkips = c.skipped
                addLog("Wizard: ${c.ids.size} app(s) for ${s.systemsOn.size} system group(s) and ${s.frontEndsOn.size} front end(s)")
            }
            runTidy(sd)
            rememberRun(wizard = mode != "restore")
            runCascade()
        }
    }

    /** What a wizard run covers: picker ids to install, packages to leave alone, and ticked apps it can't install. */
    private class WizardChoice(val ids: Set<String>, val off: Set<String>, val skipped: List<RunResult>)

    private fun wizardChoice(apps: List<ObtainiumApp>, selected: Set<String>): WizardChoice {
        val s = _uiState.value
        // Build 72j (Classic 72i: None + 5 ticks + 2 front ends ran 16 apps, Obtainium came back after None): once the app list
        // was changed in the wizard, its ticks (and the front ends chosen) are exactly what runs: no card picks, no Obtainium
        // added, and every other app (installed or not) is left alone.
        val exact = prefs.getBoolean(PICKS_EXACT, false)
        val r72 = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val supported = apps.map { it.id }.filter(::usable).toSet()
        val byPkg = supported.associateBy(::pkgForId)
        val sel = selected.toMutableSet()
        val off = mutableSetOf<String>()
        val skipped = mutableListOf<RunResult>()
        for (g in DeviceInfo.SYSTEMS) {
            val ids = g.packages.mapNotNull { byPkg[it] }
            if (g.key !in s.systemsOn) { sel.removeAll(ids.toSet()); off += g.packages; continue }
            // Build 72b item 2 (X360 Mobile came back after its untick): the card ticks an app only if the user never unticked it.
            val unticked = prefs.getStringSet("unticked", emptySet()).orEmpty()
            if (r72.cardPicksAllowed(exact) && ids.none { it in sel } && g.packages.none(::installed)) com.example.sdcardautoloadforandroidsetup.data.Build72bRules.cardPick(ids, unticked)?.let { sel.add(it) }
        }
        for ((pkg, name) in DeviceInfo.FRONT_ENDS) {
            if (pkg !in s.frontEndsOn) off += pkg
            val id = byPkg[pkg] ?: continue
            if (pkg !in s.frontEndsOn) sel.remove(id)
            // Its APK looked for here too (Classic test 59: ticked by Choose apps > All, which never ran the look, so "left out"
            // with ES-DE_3.5.0-65.apk in Download). Only off the main thread: it copies the APK.
            else if (pkg != ESDE_ID || esdeFile.isFile || installed(pkg) ||
                (android.os.Looper.myLooper() != android.os.Looper.getMainLooper() && findEsdeApk())) sel.add(id)
            else {
                sel.remove(id)
                skipped += RunResult(name, pkg, "install", RunStatus.SKIPPED, "ticked, but no ES-DE APK was chosen")
            }
        }
        if (r72.cardPicksAllowed(exact)) byPkg[AppDownloader.OBTAINIUM_PACKAGE]?.let { sel.add(it) }
        // test 74q: the speaker EQ runs only with its switch on (Retroid Pocket 5 / Flip 2); off = never installed or opened.
        if (com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.wanted(s.speakerEq, Build.MODEL)) byPkg[com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.PACKAGE]?.let { sel.add(it) }
        else { byPkg[com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.PACKAGE]?.let { sel.remove(it) }; off += com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.PACKAGE }
        val ids = sel.filter { it in supported || it in selected && installable(it) }.toSet()
        if (exact) off += r72.exactOff(manifest.apps.map { it.packageName } + bundledPackages + apps.map { pkgForId(it.id) } +
            DeviceInfo.SYSTEMS.flatMap { it.packages } + DeviceInfo.FRONT_ENDS.map { it.first }, ids.map(::pkgForId))
        return WizardChoice(ids, off, skipped)
    }

    /** [wizardChoice] from the saved app list, without the network. Reads files: not on the main thread. */
    private fun wizardChoiceNow(list: PickerList = pickerList(cachedPack())): WizardChoice = wizardChoice(list.apps, list.selected)

    /** The names of the apps a wizard run would install or set up with the choices made so far. Never uses the network. */
    suspend fun wizardPlan(): List<String> = withContext(Dispatchers.IO) {
        try {
            val list = pickerList(cachedPack())
            val c = wizardChoiceNow(list)
            val names = linkedMapOf<String, String>()
            list.apps.filter { it.id in c.ids }.forEach { names[pkgForId(it.id)] = shownName(it) }
            for (a in manifest.apps) if (a.packageName !in names && a.packageName !in c.off && installed(a.packageName)) names[a.packageName] = a.name
            names.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
        } catch (_: Exception) { emptyList() }
    }

    /** Ticked apps a wizard run would leave out, and why (ES-DE without an APK, Turnip builds on other chips). */
    suspend fun wizardSkipped(): List<RunResult> = withContext(Dispatchers.IO) {
        try { wizardChoiceNow().skipped } catch (_: Exception) { emptyList() }
    }

    private fun shownName(a: ObtainiumApp): String = if (a.id == ESDE_ID) "ES-DE" else TURNIP_BUILDS[a.id]?.first ?: a.name

    /** Saves what this run covers, so Continue after a stop covers exactly the same. */
    private fun rememberRun(wizard: Boolean = false) {
        prefs.edit().putBoolean("run_has_only", onlyPackages != null).putStringSet("run_only", onlyPackages ?: emptySet())
            .putStringSet("run_ids", _uiState.value.pickerSelected).putString("run_profile", _uiState.value.restoreProfile)
            .putString("run_look", lookText(runLook)).putStringSet("run_owned", allowedOwned)
            .putBoolean("run_scratch", _uiState.value.fromScratch).putBoolean("run_saved", true)
            .putBoolean("run_redo", redoScripts).putBoolean("run_picker_only", _uiState.value.pickerOnly)
            .putBoolean("run_saves_card", _uiState.value.savesOnCard).putBoolean("run_wizard", wizard)
            .remove("run_done").putInt("auto_resumes", 0).apply()
    }

    /** Continues a stopped run with the same apps, saved setup and look it was started with. */
    fun continueRun() {
        if (!_uiState.value.canRun) { addLog("Finish the Access page first", true); return }
        if (!prefs.getBoolean("run_saved", false)) { addLog("Can't tell what the stopped run covered, so start it again", true); return }
        // Continue after a stop (connection lost, Stop pressed): the answers already given this session are kept, so the
        // questions aren't asked again (Konkr, 27 Nov: every dialog came back).
        // Build 72c (RP6 72c: force-stop + Continue asked the RetroAchievements question again): a run that was cut off also
        // continues with its first answers, even when it was started without the questions (a test command).
        if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.continueReusesAnswers(answersKept || prefs.getBoolean("answers_kept", false),
                prefs.getBoolean("run_in_progress", false)) && !_uiState.value.isRunning) {
            restoreAnswers()
            addLog("Continuing with the answers you gave before")
            continueRunNow(); return
        }
        askRaThen(installed(cannoliPkg) || cannoliPkg in prefs.getStringSet("run_ids", emptySet()).orEmpty(),
            prefs.getStringSet("run_owned", emptySet()).orEmpty().toSet(), { prefs.getStringSet("run_ids", emptySet()).orEmpty().toSet() }) { if (prefs.getBoolean("run_scratch", true)) askOwnApksThen({ prefs.getStringSet("run_ids", emptySet()).orEmpty().toSet() }) { continueRunNow() } else continueRunNow() }
    }

    private fun continueRunNow() {
        setFromScratch(prefs.getBoolean("run_scratch", true))
        runExclusive("Getting ready") {
            _uiState.update { it.copy(wizardPage = WIZARD_RUN_PAGE, runFinished = false,
                pickerOnly = prefs.getBoolean("run_picker_only", false), savesOnCard = prefs.getBoolean("run_saves_card", it.savesOnCard)) }
            redoScripts = prefs.getBoolean("run_redo", false)
            plannedSkips = emptyList()
            onlyPackages = if (prefs.getBoolean("run_has_only", false)) prefs.getStringSet("run_only", emptySet()).orEmpty().toSet() else null
            readLook(prefs.getString("run_look", "").orEmpty())
            prefs.edit().putStringSet("run_owned", allowedOwned).apply()
            if (_uiState.value.fromScratch) {
                loadPicker()
                if (prefs.getBoolean("run_wizard", false)) plannedSkips = wizardChoice(pickerApps, _uiState.value.pickerSelected).skipped
                _uiState.update { it.copy(pickerSelected = prefs.getStringSet("run_ids", emptySet()).orEmpty().toSet()) }
            } else prefs.getString("run_profile", "").orEmpty().let { p -> if (p.isNotBlank()) _uiState.update { it.copy(restoreProfile = p) } }
            runCascade()
        }
    }

    // ---------------- Set Up ----------------

    fun startCascadeSetup() {
        if (_uiState.value.selectedVolume == null) { addLog("Choose a storage volume first", true); return }
        askRaThen(installed(cannoliPkg)) { askPlayUpdatesThen(null) { startCascadeNow() } }
    }

    /** [only]: limit the run to these packages; [redo]: repeat their scripts ("only the ticked apps"). */
    private fun startCascadeNow(only: Set<String>? = null, redo: Boolean = false) {
        runExclusive("Setting up") {
            onlyPackages = only
            redoScripts = redo
            plannedSkips = emptyList()
            runLook = null // the dashboard and the app picker leave every app's look as it is
            runResolution = false
            rememberRun()
            runCascade()
        }
    }

    /** Asks the run in progress to stop; it does so after the step it is on, and can be continued. */
    fun stopRun() {
        if (!_uiState.value.isRunning) return
        RunControl.requestStop()
        addLog("Stop pressed: stopping after the current step")
        _uiState.update { it.copy(runningLabel = STOPPING, stopping = true) }
    }

    /** Ends a run early on purpose (the user's Stop, or a lost connection); it can be continued. */
    private class RunStopped(message: String) : Exception(message)

    private fun checkStop() {
        if (RunControl.stopRequested) throw RunStopped(RunControl.stopReason ?: "stopped by you")
    }

    /** A handheld's own copy that keeps its settings files private (StorageAccess.LockedSettings). */
    private fun isLocked(e: Throwable): Boolean = e is com.example.sdcardautoloadforandroidsetup.data.StorageAccess.LockedSettings ||
        e.cause is com.example.sdcardautoloadforandroidsetup.data.StorageAccess.LockedSettings

    /** Dolphin's touch overlay couldn't be switched off (private settings): a by-hand line, not a failure (item 8). */
    @Volatile private var dolphinOverlayByHand = false
    /** Build 72b item 14: by-hand lines found during the run (an APK this Android is too old for). */
    private val runTodoExtra = java.util.Collections.synchronizedList(mutableListOf<TodoItem>())

    private fun why(e: Throwable): String = (e as? com.example.sdcardautoloadforandroidsetup.data.StorageAccess.LockedSettings ?: e.cause as? com.example.sdcardautoloadforandroidsetup.data.StorageAccess.LockedSettings)?.message
        ?: e.localizedMessage ?: e.cause?.localizedMessage ?: e.javaClass.simpleName

    /**
     * Build 72 (BUILD72_SPEC 22): an APK's name for the user is the manifest's, never its own label (X1 Box's APK calls
     * itself by its project's name), else the APK's label.
     */
    private fun shownName(apk: ApkInfo): String = manifest.apps.firstOrNull { it.packageName == apk.packageName }?.name ?: apk.appName

    /**
     * Build 72b item 14 (Rotate 72a: PPSSPP Gold INSTALL_FAILED_OLDER_SDK, APK needs SDK 32, Rotate has 31): the APK's minSdk
     * is read before installing. Too new for this Android = skipped (never red) with a To do by hand line, no install tried.
     */
    private fun tooOldHere(apk: ApkInfo, shown: String, pkg: String = apk.packageName.orEmpty()): Boolean {
        val min = try { app.packageManager.getPackageArchiveInfo(apk.filePath, 0)?.applicationInfo?.minSdkVersion ?: 0 } catch (_: Exception) { 0 }
        val why = com.example.sdcardautoloadforandroidsetup.data.Build72bRules.tooOld(min, Build.VERSION.SDK_INT) ?: return false
        addLog("$shown: not installed: $why")
        result(shown, pkg, "install", RunStatus.SKIPPED, why)
        runTodoExtra += TodoItem(shown, pkg, "This version $why. Install it by hand on a newer handheld, or use the other build of it")
        return true
    }

    private fun nameOf(pkg: String): String = manifest.apps.firstOrNull { it.packageName == pkg }?.name ?: pkg

    /** Records what this run did for one part of one app (a later result for the same part replaces it). */
    private fun result(app: String, pkg: String, part: String, status: RunStatus, note0: String = "") {
        // 23 Dec (owner): a sign-in that didn't go through says plainly what to do, in every language (rt_sign_in_to_retroachievements_by_hand_in_x).
        val note = (if (part == "sign-in" && app.isNotBlank() && (status == RunStatus.FAILED || status == RunStatus.SKIPPED) && !note0.contains("RetroAchievements by hand"))
            listOf(note0, "sign in to RetroAchievements by hand in $app").filter { it.isNotBlank() }.joinToString("; ") else note0)
            .let { full -> Companion.shortReason(full).also { if (it != full) addLog("$app, $part: full reason: $full") } }
        // Build 72: a by-hand app is never shown in red (its steps are under To do by hand).
        val row = com.example.sdcardautoloadforandroidsetup.data.ByHandRules.soften(RunResult(app, pkg, part, status, note),
            pkg.isNotBlank() && manifest.apps.any { it.packageName == pkg && (it.byHand || it.byHandIfFails) }) // 72c: byHandIfFails too
        _uiState.update { s -> s.copy(results = s.results.filterNot { it.app == app && it.pkg == pkg && it.part == part } + row) }
        if (liveLog != null) saveResults(live = true) // build 72b item 9: kept as it goes, for a run Android closes
    }
    /**
     * 75n (owner, 4 Dec): Bachata S4 (PS4) and CapyPS5 (PS5). RGF Setup can't read their screens, so the games folder is looked at
     * from outside: the card's ps4 / ps5 folder is made, and with no game in it (no eboot.bin or package) the app is done and checked,
     * with the To do line "Add your games to the PS4 Roms folder". An empty games folder is never a failure.
     */
    private fun experimentalGames(sdRoot: File) {
        val rules = com.example.sdcardautoloadforandroidsetup.data.GamesFolder
        for (e in com.example.sdcardautoloadforandroidsetup.data.OwnApps.EXPERIMENTAL.filter { it.system.startsWith("ps") }) {
            if (!installed(e.pkg) || !mayChange(e.pkg)) continue
            try { com.example.sdcardautoloadforandroidsetup.data.RomFolders.ensureFor(e.pkg, sdRoot.absolutePath) } catch (_: Exception) {}
            val dir = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, e.system)
            val names = dir?.walkTopDown()?.onEnter { it == dir || !it.name.startsWith(".") }?.maxDepth(4)?.filter { it.isFile }?.map { it.name }?.toList().orEmpty()
            if (dir == null) { result(e.name, e.pkg, "games folder", RunStatus.SKIPPED, "no ${e.systemName} folder on the card"); continue }
            if (rules.hasPsGame(names)) {
                addLog("${e.name}: ${e.systemName} games found in ${dir.absolutePath}")
                result(e.name, e.pkg, "games folder", RunStatus.CHECKED, "${e.systemName} games found in ${dir.name}")
            } else {
                addLog("${e.name}: ${rules.emptyLine(e.systemName, dir.absolutePath)}")
                result(e.name, e.pkg, "games folder", RunStatus.DONE, rules.emptyLine(e.systemName, dir.absolutePath))
                val t = rules.emptyTodo(e.systemName, dir.absolutePath)
                if (runTodoExtra.none { it.pkg == e.pkg && it.text == t }) runTodoExtra += TodoItem(e.name, e.pkg, t)
            }
        }
    }


    /**
     * Build 72b items 3c/3d: ES-DE's alternative emulator for cps1/cps2/cps3 (FinalBurn Neo), switch (Eden, the Obtainium
     * build), xbox (hakuX) and xbox360 (X360 Mobile), in ES-DE/gamelists/<system>/gamelist.xml as ES-DE writes it (data/EsdeAltRules).
     * The labels are read from the installed ES-DE's own es_systems.xml (its APK; ES-DE Custom Systems' copy first when it
     * has that system). Only systems with games, and only when the app or core it needs is there. Read back after writing.
     */
    /**
     * 76w8 (RP Nova core test, 7 Dec 2026): the RetroArch cores ES-DE will ask for. For each ES-DE system whose games folder
     * (under the games root) has games: its alternative emulator if one is set, else its first command, read from the installed
     * ES-DE's own es_systems.xml (Custom Systems' copy first). Returns (cores to add, "system (core)" left out for size).
     */
    private fun esdeAskedCores(sdRoot: File, listed: Map<String, com.example.sdcardautoloadforandroidsetup.data.CoreRules.Listed>?): Pair<List<String>, List<String>> {
        val none = emptyList<String>() to emptyList<String>()
        if (!installed(ESDE_ID)) return none
        val rules = com.example.sdcardautoloadforandroidsetup.data.CoreRules
        val alts = com.example.sdcardautoloadforandroidsetup.data.EsdeAltRules
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath)
            ?: File("/storage/emulated/0/ES-DE").takeIf { File(it, "settings/es_settings.xml").isFile }
        val bundled = try {
            java.util.zip.ZipFile(app.packageManager.getApplicationInfo(ESDE_ID, 0).sourceDir).use { z ->
                z.getEntry("assets/systems/android/es_systems.xml")?.let { e -> z.getInputStream(e).bufferedReader().use { it.readText() } }
            }
        } catch (_: Exception) { null } ?: return none
        val custom = esde?.let { File(it, "custom_systems/es_systems.xml") }?.takeIf { it.isFile }?.let { try { it.readText() } catch (_: Exception) { null } }
        val roms = com.example.sdcardautoloadforandroidsetup.data.RomFolders.romsRoot(sdRoot.absolutePath) ?: return none
        val add = mutableListOf<String>(); val big = mutableListOf<String>()
        val systems = (custom?.let { rules.esdeSystems(it) }.orEmpty() + rules.esdeSystems(bundled)).distinctBy { it.first }
        for ((sys, folder) in systems) {
            if (com.example.sdcardautoloadforandroidsetup.data.RomFolders.gameCount(File(roms, folder)) == 0) continue
            val alt = esde?.let { d -> File(d, "gamelists/$sys/gamelist.xml").takeIf { it.isFile }?.let { f -> alts.altOf(try { f.readText() } catch (_: Exception) { null }) } }
            val text = if (custom != null && alts.labelsFor(custom, sys).isNotEmpty()) custom else bundled
            val core = rules.esdeCore(text, sys, alt) ?: continue
            if (rules.mayAutoAdd(core, listed)) add += core else big += "$sys ($core)"
        }
        return add.distinct() to big.distinct()
    }

    /** 31 Dec 2026: Pantas starts games with its own choice of cores, so RetroArch gets those too when Pantas is ticked or installed. */
    private fun frontEndCores() {
        val p = com.example.sdcardautoloadforandroidsetup.data.PantasRules
        com.example.sdcardautoloadforandroidsetup.data.CoreRules.frontEndCores = if (installed(p.PACKAGE) || p.PACKAGE in _uiState.value.frontEndsOn) p.CORES else emptyList()
    }

    /**
     * 31 Dec 2026 (owner): the user's Lossless.dll goes into the data folder of each emulator that reads it there. One that is already
     * there is kept, and frame generation is never turned on. The emulators that keep it inside the app are named once, to do by hand.
     */
    private val LOSSLESS_OLD = FirmwareFinder.LOSSLESS_OLD
    private fun copyLossless(sdRoot: File) {
        val src = keyFiles(sdRoot)[FirmwareFinder.LOSSLESS] ?: return
        val q = com.example.sdcardautoloadforandroidsetup.data.ShizukuShell::q
        val usable = FirmwareFinder.hasReadyShaders(src)
        for ((pkg, name) in FirmwareFinder.LOSSLESS_BY_FILE) {
            if (!installed(pkg) || !mayChange(pkg)) continue
            val files = "/storage/emulated/0/Android/data/$pkg/files"
            val to = "$files/lossless/${FirmwareFinder.LOSSLESS}"
            fun size() = String(com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("stat -c %s " + q(to) + " 2>/dev/null").out).trim().toLongOrNull()
            val config = if (pkg == com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.CEMU_PLUS) "" else String(com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("grep -E '^frame_gen' " + q("$files/config/config.ini") + " 2>/dev/null").out)
            if (!FirmwareFinder.losslessReady(pkg, config)) { addLog("$name: this version can't use Lossless.dll yet"); continue }
            // Thor, 31 Dec: a folder made as root is closed to the app itself (drwx--S--- root). It gets the owner of the app's own
            // folder where that is allowed, and is opened for reading either way. The app's files folder keeps everyone else out.
            fun openUp(): Boolean {
                val dir = q("$files/lossless"); val file = q(to)
                com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("chown -R \$(stat -c %u:%g " + q(files) + ") " + dir + " 2>/dev/null; chmod 2777 " + dir + " 2>/dev/null; chmod 666 " + file + " 2>/dev/null")
                val modes = String(com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("stat -c %a " + dir + " " + file).out).lines().map { it.trim() }.filter { it.isNotEmpty() }
                val owners = String(com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("stat -c %u " + q(files) + " " + dir + " " + file).out).lines().map { it.trim() }.filter { it.isNotEmpty() }
                return FirmwareFinder.appCanRead(modes, owners)
            }
            if (size() != null) {
                if (openUp()) result(name, pkg, FRAME_GEN, RunStatus.SKIPPED, "it already has a Lossless.dll")
                else result(name, pkg, FRAME_GEN, RunStatus.FAILED, "Lossless.dll is there, but the app can't open it")
                continue
            }
            if (!usable) { result(name, pkg, FRAME_GEN, RunStatus.SKIPPED, LOSSLESS_OLD); continue }
            // No data folder yet: the app was never opened. It has to make that folder itself.
            if (!com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("[ -d " + q(files) + " ]").ok) { result(name, pkg, FRAME_GEN, RunStatus.SKIPPED, "open $name once, then run Set Up again"); continue }
            com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("mkdir -p " + q("$files/lossless") + " && cp " + q(src.absolutePath) + " " + q(to))
            if (size() == src.length() && openUp()) result(name, pkg, FRAME_GEN, RunStatus.DONE, "Lossless.dll is in. Frame generation stays off until you turn it on")
            else result(name, pkg, FRAME_GEN, RunStatus.FAILED, "Lossless.dll couldn't be copied")
        }
        val bones = com.example.sdcardautoloadforandroidsetup.data.TapScripts.BONES
        if (!usable && installed(bones) && mayChange(bones)) result("360 Bones", bones, FRAME_GEN, RunStatus.SKIPPED, LOSSLESS_OLD)
        for (pkg in FirmwareFinder.LOSSLESS_BY_HAND) if (installed(pkg) && mayChange(pkg) && !prefs.getBoolean("lossless_told_$pkg", false)) {
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.unproven += "$pkg:lossless"
            prefs.edit().putBoolean("lossless_told_$pkg", true).apply()
        }
    }

    /** Pantas's own RetroArch settings files get the BIOS, saves and save-state folders RetroArch itself uses (read back). */
    private fun linkPantas() {
        val p = com.example.sdcardautoloadforandroidsetup.data.PantasRules
        if (!installed(p.PACKAGE) || !mayChange(p.PACKAGE) || !installed(RetroArchSetup.PACKAGE)) return
        val files = access.resolve(p.CONFIG).listFiles().orEmpty().filter { it.isFile && p.isConfig(it.name) }
        if (files.isEmpty()) { result("Pantas", p.PACKAGE, "RetroArch folders", RunStatus.SKIPPED, "Pantas hasn't made its settings files yet: open it once, then run Set Up again"); return }
        val ra = String(access.readBytes(access.resolve(RetroArchSetup.CFG)))
        if (p.value(ra, "system_directory") == null) { result("Pantas", p.PACKAGE, "RetroArch folders", RunStatus.NOT_CHECKED, "RetroArch's own settings couldn't be read"); return }
        var changed = 0; val bad = mutableListOf<String>()
        for (f in files) {
            val old = String(access.readBytes(f))
            if (p.linked(old, ra)) continue
            access.writeBytes(f, p.link(old, ra).toByteArray())
            if (p.linked(String(access.readBytes(f)), ra)) changed++ else bad += f.name
        }
        result("Pantas", p.PACKAGE, "RetroArch folders", if (bad.isEmpty()) RunStatus.DONE else RunStatus.FAILED,
            if (bad.isEmpty()) "BIOS, saves and save states as in RetroArch ($changed of ${files.size} file(s) changed)" else "not kept in ${bad.joinToString()}")
    }

    /**
     * 76w9: starts the missing cores' downloads at the start of a run (only when RGF already has access to RetroArch's folder,
     * so it knows which are missing). Same list as the RetroArch step: the guide's, the systems with games', ES-DE's.
     */
    private fun startCorePrefetch(sdRoot: File): com.example.sdcardautoloadforandroidsetup.data.RetroArchCores.Prefetch? {
        frontEndCores()
        val tree = prefs.getString("ra_tree", null)?.let { android.net.Uri.parse(it) }
        if (tree == null || !retroArchCores.hasAccess(tree)) return null
        addLog("RetroArch cores: missing ones start downloading now, while the run goes on")
        return retroArchCores.startPrefetch(tree, File(app.getExternalFilesDir(null), "downloads/cores-early")) {
            val rules = com.example.sdcardautoloadforandroidsetup.data.CoreRules
            val asked = try { esdeAskedCores(sdRoot, retroArchCores.listing()).first } catch (_: Exception) { emptyList() }
            rules.coresFor(rules.systemsWithGames(sdRoot.absolutePath)) + asked
        }
    }

    private fun esdeAltEmulators(sdRoot: File) {
        if (!installed(ESDE_ID) || !mayChange(ESDE_ID)) return
        val name = "ES-DE"
        firstRunFailed[ESDE_ID]?.let { r -> result(name, ESDE_ID, "alternative emulators", RunStatus.SKIPPED, "skipped (ES-DE isn't set up yet: $r)"); return }
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath)
            ?: File("/storage/emulated/0/ES-DE").takeIf { File(it, "settings/es_settings.xml").isFile }
        if (esde == null) { result(name, ESDE_ID, "alternative emulators", RunStatus.SKIPPED, "ES-DE's data folder wasn't found"); return }
        val bundled = try {
            java.util.zip.ZipFile(app.packageManager.getApplicationInfo(ESDE_ID, 0).sourceDir).use { z ->
                z.getEntry("assets/systems/android/es_systems.xml")?.let { e -> z.getInputStream(e).bufferedReader().use { it.readText() } }
            }
        } catch (e: Exception) { null }
        if (bundled == null) { addLog("$name: couldn't read its own es_systems.xml, so the alternative emulators weren't set", true)
            result(name, ESDE_ID, "alternative emulators", RunStatus.SKIPPED, "couldn't read ES-DE's es_systems.xml"); return }
        val customFile = File(esde, "custom_systems/es_systems.xml")
        var custom = customFile.takeIf { it.isFile }?.let { try { it.readText() } catch (_: Exception) { null } }
        val rules = com.example.sdcardautoloadforandroidsetup.data.EsdeAltRules
        val withGames = com.example.sdcardautoloadforandroidsetup.data.CoreRules.systemsWithGames(sdRoot.absolutePath)
        val raCores = prefs.getString("ra_core_sizes", null).orEmpty()
        var closed = false
        val set = mutableListOf<String>(); val notes = mutableListOf<String>()
        for ((system, want) in rules.WANTED) {
            if (system !in withGames) continue
            // 31 Dec (RG 47G1): PS1, PS2 and Xbox start with the app that was ticked (else the first installed), not only with the standard one.
            val picked = if (system in rules.CHOICES) rules.pick(system, onlyPackages, ::installed) else null
            val (labels, needs) = picked?.let { listOf(it.first) to it.second } ?: want
            // 76w8: a core RGF installs in this same run (the RetroArch step comes after this one) counts as there.
            val haveIt = if (needs.contains('.')) installed(needs) else installed(RetroArchSetup.PACKAGE) &&
                (raCores.isEmpty() || "$needs=" in raCores || needs in com.example.sdcardautoloadforandroidsetup.data.CoreRules.coresFor(withGames))
            if (!haveIt) { notes += "$system: ${if (needs.contains('.')) nameOf(needs) else "the $needs core"} isn't installed"; continue }
            var offered = custom?.let { rules.labelsFor(it, system) }?.takeIf { it.isNotEmpty() } ?: rules.labelsFor(bundled, system)
            if (system in rules.CHOICES) {
                val now = File(esde, "gamelists/$system/gamelist.xml").let { if (it.isFile) rules.altOf(it.readText()) else null }
                if (rules.keep(now, offered, system, onlyPackages, ::installed)) { set += "$system $now (kept, already chosen)"; continue }
                // The card's own systems file can be older than this app: ES-DE's own line for it is added there, the rest untouched.
                val more = custom?.takeIf { rules.choose(offered, labels) == null }?.let { rules.withCommand(it, bundled, system, labels.first()) }
                if (more != null) {
                    if (!closed) { ShizukuShell.run("am force-stop $ESDE_ID"); closed = true }
                    backupOnce(customFile)
                    access.writeBytes(customFile, more.toByteArray())
                    if (rules.choose(rules.labelsFor(customFile.readText(), system), labels) != null) {
                        custom = more; offered = rules.labelsFor(more, system); addLog("$name: added \"${labels.first()}\" for $system to custom_systems/es_systems.xml (read back)")
                    }
                }
            }
            val label = rules.choose(offered, labels)
            if (label == null) { notes += "$system: this ES-DE has no \"${labels.first()}\" choice (it offers ${offered.joinToString().ifEmpty { "nothing" }})"; continue }
            val f = File(esde, "gamelists/$system/gamelist.xml")
            val before = if (f.isFile) f.readText() else null
            if (rules.altOf(before) == label) { set += "$system $label (already)"; continue }
            // 76w8: for these, a choice the user (or a pack) already made in ES-DE is kept.
            if (system in rules.FILL_ONLY && system !in rules.CHOICES && rules.altOf(before) != null) { set += "$system ${rules.altOf(before)} (kept, already chosen)"; continue }
            if (!closed) { ShizukuShell.run("am force-stop $ESDE_ID"); closed = true } // it writes its gamelists when it closes
            if (before != null) backupOnce(f)
            val after = rules.withAlt(before, label)
            if (!rules.keptRest(before, after)) { notes += "$system: not written (the rest of its gamelist wouldn't stay the same)"; continue }
            f.parentFile?.mkdirs(); access.writeBytes(f, after.toByteArray()) // 74w: shell retry on a card EPERM (RP4 Pro)
            val back = rules.altOf(if (f.isFile) f.readText() else null)
            if (back == label) set += "$system $label (read back)" else notes += "$system: written, but it reads back as \"${back ?: "nothing"}\""
        }
        notes.forEach { addLog("$name alternative emulator: $it") }
        if (set.isEmpty() && notes.isEmpty()) return
        addLog("$name alternative emulators: " + set.joinToString().ifEmpty { "none set" })
        result(name, ESDE_ID, "alternative emulators", if (notes.any { it.contains("reads back") }) RunStatus.FAILED else RunStatus.DONE,
            (set + notes).joinToString("; "))
    }

    /**
     * Build 72b item 23 (owner): Flycast's Graphics API is Vulkan, always: emu.cfg [config] pvr.rend = 4 (data/Build72bRules,
     * key from maps/com.flycast.emulator/crawl-2.7-portal/settings), Flycast closed first, a backup kept, read back.
     */
    private fun flycastVulkan() {
        val pkg = "com.flycast.emulator"
        if (!installed(pkg) || !mayChange(pkg)) return
        val cfg = access.resolve("Android/data/$pkg/files/emu.cfg")
        val rules = com.example.sdcardautoloadforandroidsetup.data.Build72bRules
        // 76x7 (owner rule, 7 Dec 2026): Vulkan on Snapdragon 865 and stronger, OpenGL on every other chip.
        val gfx = com.example.sdcardautoloadforandroidsetup.data.GraphicsApi
        val vulkan = com.example.sdcardautoloadforandroidsetup.data.DeviceInfo.let { it.vulkanStandard(it.chipCodes()) }
        val api = gfx.name(vulkan)
        ShizukuShell.run("am force-stop $pkg")
        val old = backupOnce(cfg)?.let { String(it) }
        if (old == null) { addLog("Flycast: no emu.cfg yet, so $api wasn't set (open Flycast once, then run Set Up again)")
            result("Flycast", pkg, "renderer", RunStatus.SKIPPED, "no emu.cfg yet"); return }
        val cur = rules.flycastRenderer(old)
        val want = gfx.flycastRend(cur, vulkan) ?: run { addLog("Flycast: renderer pvr.rend = $cur is not OpenGL or Vulkan, kept")
            result("Flycast", pkg, "renderer", RunStatus.DONE, "own choice kept"); return }
        if (cur == want) { addLog("Flycast: renderer $api (already $api, read back)")
            result("Flycast", pkg, "renderer", RunStatus.DONE, "$api (already)"); return }
        val new = rules.flycastRend(old, want) ?: run { addLog("Flycast: its emu.cfg has no [config] part yet, so $api wasn't set")
            result("Flycast", pkg, "renderer", RunStatus.SKIPPED, "emu.cfg has no [config] yet"); return }
        access.writeBytes(cfg, new.toByteArray())
        val back = try { rules.flycastRenderer(String(access.readBytes(cfg))) } catch (_: Exception) { null }
        if (back == want) { addLog("Flycast: renderer $api (pvr.rend = $want, read back)"); result("Flycast", pkg, "renderer", RunStatus.DONE, "$api (read back)") }
        else { addLog("Flycast: $api didn't read back in emu.cfg (pvr.rend = ${back ?: "nothing"})", true); result("Flycast", pkg, "renderer", RunStatus.FAILED, "$api didn't read back") }
    }

    private fun failedNow(): Int = _uiState.value.results.count { it.status == RunStatus.FAILED }

    /** True when Android says there is a working internet connection (fix 16: before a download is tried again). */
    private fun networkUp(): Boolean = try {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) { false }

    /**
     * Run 69 (fix 16): the Results page's "Try again" on one "Didn't work" row: a run of that app only, its steps repeated.
     * Same Access check as Continue.
     */
    fun retryApp(pkg: String) {
        val s = _uiState.value
        if (s.isRunning || pkg.isBlank()) return
        if (!s.canRun) { addLog("Finish the Access page first", true); return }
        val id = if (pkg == RetroArchSetup.PACKAGE) pickerApps.firstOrNull { pkgForId(it.id) == pkg }?.id ?: pkg else pkg
        addLog("Try again pressed: $pkg only")
        // 72u (RP6 72t: Try again went back to the old saved places): its run's games folder and Systems answers are in prefs (applyRomPlaces).
        // 72t (RP6 72s): Try again is the user's own go-ahead: a blind script's one-try guard never stops it.
        prefs.edit().remove("blindtried_$pkg").apply()
        _uiState.update { it.copy(pickerSelected = it.pickerSelected + id, resultsOpen = false, wizardPage = WIZARD_RUN_PAGE, runFinished = false) }
        startCascadeNow(only = setOf(pkg), redo = true)
    }

    /** Runs one part of a run: a problem in it is recorded and the run carries on. */
    private inline fun attempt(app: String, pkg: String, part: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RunStopped) {
            throw e
        } catch (e: Exception) {
            noteDropped()
            addLog("$app: $part stopped (${why(e)})", true)
            result(app, pkg, part, RunStatus.FAILED, why(e))
        }
    }

    /** Remembers that the paired connection (or Shizuku) went away during a run that started with it. */
    private fun noteDropped() {
        if (runHadShell && !ShizukuShell.isReady) connectionDropped = true
    }

    /** The shell is there, waiting up to a minute for it to come back (Wireless debugging reconnects by itself). */
    private fun waitForShell(): Boolean {
        if (ShizukuShell.isReady) return true
        // Review finding 12: only a connection that did NOT come back marks the run as dropped (a recovered run finishes).
        val adb = com.example.sdcardautoloadforandroidsetup.data.AdbWireless
        // Switched off (Konkr, 27 Nov, at Start): no use waiting a minute for a reconnect; straight to the long wait.
        val off = try { Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && adb.isPaired(app) && !adb.wirelessDebuggingOn(app) } catch (_: Exception) { false }
        if (!off) {
            addLog("The connection to this handheld dropped: waiting for it to come back", true)
            _uiState.update { it.copy(runningLabel = "Waiting for the connection to come back") }
            repeat(60) {
                checkStop()
                Thread.sleep(1_000)
                if (ShizukuShell.isReady) { addLog("The connection is back"); return true }
            }
        }
        // Wireless debugging: wait for it (10 minutes and more once it is back on), reconnecting with the saved pairing.
        val back = try { Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && adb.isPaired(app) && waitForConnection("Set Up") } catch (e: RunStopped) { connectionDropped = true; throw e } catch (_: Exception) { false }
        if (!back) connectionDropped = true
        return back
    }

    /** The shell or the tap helper went away ([err]: what a script said, if it says so). */
    private fun lostConnection(err: String? = null): Boolean = !ShizukuShell.isReady ||
        !com.example.sdcardautoloadforandroidsetup.data.TapHelper.isOn ||
        err != null && Regex("helper (ended|stopped|is off)|connection", RegexOption.IGNORE_CASE).containsMatchIn(err)

    /** The tap helper is running, starting it again if it ended (a few times a run at most). */
    private fun helperReady(): Boolean {
        val tap = com.example.sdcardautoloadforandroidsetup.data.TapHelper
        if (tap.isOn) return true
        if (helperStarts >= MAX_HELPER_STARTS) return false
        helperStarts++
        val err = startHelper()
        if (err == null) addLog("Tap helper: started again") else addLog("Tap helper: couldn't start ($err)", true)
        return tap.isOn
    }

    /**
     * Owner, 27 Nov: the file Obtainium imports is the LATEST release JSON of RJNY/Obtainium-Emulation-Pack, downloaded now by
     * RGF Setup itself into Download under its own release name (never a file that just happens to be there, and not the old
     * bundled copy). API first, then the release web pages; offline: the newest pack saved on the card, said in the log.
     */
    private fun placeObtainiumPack(): Boolean {
        cleanOldObtainiumLists()
        val fresh = downloader.fetchLatestPack(log)?.also { t -> try { packCache()?.writeText(t) } catch (_: Exception) {} }
        val text = fresh ?: cachedPack()
        val n = text?.let { t -> try { downloader.parseApps(t).size } catch (_: Exception) { 0 } } ?: 0
        if (text == null || n < 2) {
            addLog("Obtainium: couldn't download the Emulation Pack's newest list from GitHub, so its import can't be done now", true)
            return false
        }
        // Owner, 27 Nov: Obtainium can't use RGF Setup's own golden-card-obtainium.json; it imports RJNY's release file, by its own name.
        val name = (if (fresh != null) downloader.lastPackName else null)?.takeIf { it.endsWith(".json", true) && '/' !in it } ?: "obtainium-emulation-pack.json"
        val dest = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), name)
        return try {
            dest.parentFile?.mkdirs()
            dest.writeText(text)
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.obtainiumFile = name
            obtainiumPackFile = dest.absolutePath
            addLog("Obtainium: ${if (fresh != null) "downloaded the Emulation Pack's newest release file" else "no connection to GitHub, so the Emulation Pack file saved on the card this run"} ($n apps) to Download/$name")
            true
        } catch (e: Exception) {
            addLog("Obtainium: couldn't write Download/$name (${e.localizedMessage})", true)
            false
        }
    }

    /**
     * Build 72c (RG557 72c proof): a golden-card-obtainium.json left by an older version (card AutoSetup/obtainium, or Download)
     * can still hold bare {"id": pkg} entries that make Obtainium refuse the whole file. Whenever RGF writes the Obtainium
     * files, those copies are rewritten without them (a backup kept once), so nobody imports the broken one by hand.
     */
    private fun cleanOldObtainiumLists() {
        val sd = _uiState.value.selectedVolume?.path
        val files = listOfNotNull(sd?.let { File(it, "AutoSetup/obtainium/${AppManifest.OBTAINIUM_FILE_NAME}") },
            File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), AppManifest.OBTAINIUM_FILE_NAME))
        for (f in files) try {
            if (!f.isFile) continue
            val fixed = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.cleanedList(f.readText()) ?: continue
            backupOnce(f)
            f.writeText(fixed)
            addLog("Obtainium: ${f.name} in ${f.parentFile?.name} rewritten without the entries Obtainium can't import")
        } catch (e: Exception) {
            addLog("Obtainium: couldn't clean ${f.absolutePath} (${e.localizedMessage}); don't import that file by hand", true)
        }
    }

    /** The Emulation Pack file placed in Download/ for Obtainium's import (for the picker's index). */
    @Volatile private var obtainiumPackFile: String? = null

    /** Android's picker lists Download from its own index, which can miss files written directly (Retroid Pocket Duo). */
    private fun showInDownloads(zip: String) {
        val dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
        val files = (listOf(File(dir, AppManifest.OBTAINIUM_FILE_NAME), File(dir, zip)) + listOfNotNull(obtainiumPackFile?.let { File(it) })).filter { it.isFile }.map { it.absolutePath }
        if (files.isEmpty()) return
        val done = java.util.concurrent.CountDownLatch(files.size)
        try {
            android.media.MediaScannerConnection.scanFile(app, files.toTypedArray(), null) { _, _ -> done.countDown() }
            done.await(4, java.util.concurrent.TimeUnit.SECONDS)
        } catch (_: Exception) {}
    }

    /** Null, or why the shell tap helper couldn't start. */
    private fun startHelper(): String? =
        try { com.example.sdcardautoloadforandroidsetup.data.ShellTap.start(app) } catch (e: Exception) { why(e) }

    private fun markUnfinished(reason: String) = _uiState.update { s ->
        s.copy(steps = s.steps.map {
            if (it.status == StepStatus.PENDING || it.status == StepStatus.IN_PROGRESS) it.copy(status = StepStatus.FAILED, details = "Not finished: $reason") else it
        })
    }

    /** Things to know about an app that a finished script can't show ("" = none). */
    private fun caution(pkg: String): String = when {
        pkg == GOPHER64 -> "can't be checked from outside. On some handhelds (Retroid Pocket Mini V2) it closes when a game starts: try a game"
        pkg in EDEN_FAMILY && ramGb > 0 && ramGb < 7 ->
            "this handheld has about ${kotlin.math.ceil(ramGb).toInt()} GB of memory: Android may close ${EDEN_FAMILY[pkg]} while a game runs"
        else -> ""
    }

    private fun logResults() {
        val rows = _uiState.value.results
        if (rows.isEmpty()) return
        addLog("What this run did:")
        for (s in RunStatus.entries) for (x in rows.filter { it.status == s })
            addLog("  ${s.name.lowercase().replace('_', ' ')}: ${x.app}, ${x.part}${if (x.note.isEmpty()) "" else " (${x.note})"}", s == RunStatus.FAILED)
    }

    /**
     * Copies [file] to AutoSetup/backups/<this run>/edits before it is changed, once per run, and returns what is
     * in it now (null = there is no such file yet). Throws if it can't be read or saved: then it must not be changed.
     */
    private fun backupOnce(file: File): ByteArray? {
        if (!isThere(file)) return null
        val bytes = access.readBytes(file)
        val size = access.size(file)
        if (size != bytes.size.toLong()) throw java.io.IOException("couldn't read all of ${file.name}")
        val sd = _uiState.value.selectedVolume?.path ?: throw java.io.IOException("no card to keep a backup on")
        val dir = File(sd, "AutoSetup/backups/${runStamp.ifEmpty { configDeployer.newBackupStamp() }}/edits")
        // Each folder its own, so files with the same name never share a backup.
        val copy = File(dir, (file.parent ?: "").trim('/').replace('/', '_') + "/" + file.name)
        if (!copy.isFile) {
            copy.parentFile?.mkdirs()
            val part = File(copy.parentFile, copy.name + ".part")
            val ok = try { part.writeBytes(bytes); part.length() == size && part.renameTo(copy) } catch (_: java.io.IOException) { false }
            if (!ok) { // 76r (RP4 Pro card: "close failed: EPERM"): the shell writes it instead, read back by size
                try { part.delete() } catch (_: Exception) {}
                try { access.writeByShell(copy, bytes) } catch (e: java.io.IOException) { throw java.io.IOException("couldn't back up ${file.name}: ${e.message}") }
            }
        }
        return bytes
    }

    /** Whether [file] exists, for certain: a dropped connection throws instead of looking like "no such file". */
    /** ARMSX2's PCSX2-Android.ini under the card's Android/data/com.armsx2/files (3 levels), or null. */
    private fun armsx2DataIni(sdRoot: File): File? = try {
        val dir = File(sdRoot, "Android/data/com.armsx2/files").absolutePath
        ShizukuShell.run("find " + ShizukuShell.q(dir) + " -maxdepth 3 -name PCSX2-Android.ini 2>/dev/null | head -1").text.trim().takeIf { it.isNotEmpty() }?.let { File(it) }
    } catch (_: Exception) { null }

    private fun isThere(file: File): Boolean {
        if (!access.needsShizuku(file)) return file.exists()
        val res = ShizukuShell.run("if [ -e ${ShizukuShell.q(file.absolutePath)} ]; then echo yes; else echo no; fi")
        return when (res.text.trim()) {
            "yes" -> true
            "no" -> false
            else -> throw java.io.IOException("couldn't look at ${file.name} (${res.err.ifBlank { "no answer" }})")
        }
    }

    private suspend fun runCascade() {
        val volume = _uiState.value.selectedVolume ?: run { addLog("Choose a storage volume first", true); return }
        val sdRoot = volume.path
        kotlinx.coroutines.coroutineScope {
            val scratch = _uiState.value.fromScratch
            // Build 72c (RP6 72b): read before this run marks itself: was the last run cut off, or is this its Continue?
            val lastRunCut = prefs.getBoolean("run_in_progress", false)
            val continuing = _uiState.value.interrupted
            _uiState.update { it.copy(isRunning = true, interrupted = false, runningLabel = "Setting up", steps = defaultSteps(scratch),
                results = plannedSkips, runStopped = "", settingUp = true, resultsOpen = false, logOpen = false, rescanNote = false, todo = emptyList(), resultSteps = emptyList(), resultsTime = "") }
            try { resultsFile.delete() } catch (_: Exception) {} // the last run's results are not this run's
            runStamp = configDeployer.newBackupStamp()
            connectionDropped = false
            helperStarts = 0
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.lastOpened = null // build 72b item 9
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.keepRunning.clear() // build 72c: RPCSX compile (this run only)
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.launchedThisRun.clear() // 75k: apps this run starts are closed at its end
            runStartedMs = System.currentTimeMillis() // 75q: the safety net closes listed apps whose process started after this
            // 1.0.1 language support: a run that was cut off left some apps in English; put them back before this one starts.
            languageLogged.clear()
            try { com.example.sdcardautoloadforandroidsetup.data.SystemWords.load(app).takeIf { it.isNotEmpty() }?.let { addLog(it) } } catch (_: Exception) {}
            try { if (ShizukuShell.isReady) com.example.sdcardautoloadforandroidsetup.data.AppLocale.restoreAll { addLog(it) } } catch (_: Exception) {}
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.proven.clear(); com.example.sdcardautoloadforandroidsetup.data.ScreenText.reset(); com.example.sdcardautoloadforandroidsetup.data.TapScripts.armsx3BoxCloses = 0; com.example.sdcardautoloadforandroidsetup.data.TapScripts.unproven.clear(); com.example.sdcardautoloadforandroidsetup.data.TapScripts.openedThisRun.clear(); RomFolders.forgetDeeper() /* 72u: one fresh look per run */ // build 72c/72q: proofs (and misses) read this run
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.blackboxThisRun.clear() // build 72m: each run writes its own blackbox
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.clearedThisRun.clear() // 74r: one clear per app per run
            refreshStorageRoots() // 72p: BIOS/keys/firmware on every storage, before the BIOS step
            _uiState.value.selectedVolume?.path?.absolutePath?.let { com.example.sdcardautoloadforandroidsetup.data.TapScripts.newBlackboxRun(it) } // 72n: earlier runs' files move to blackbox/previous
            legacyEntriesSeen.clear(); clearedThisRun.clear(); versionLogged.clear(); untestedHint.clear() // build 72k/72l: old markers are judged afresh each run, on the data as it was before its scripts opened the app
            parkedApps.clear() // review finding 4: nothing parked by an earlier run is resumed
            firstRunFailed.clear()
            runHadShell = ShizukuShell.isReady
            prefs.edit().putBoolean("run_in_progress", true).apply()
            laterSpentMs = 0L
            startWatcher()
            runTodoExtra.clear()
            // Build 72b item 9: the log goes to the card line by line from here (a killed run still leaves it).
            liveLog = try {
                File(sdRoot, "AutoSetup").mkdirs()
                File(sdRoot, "AutoSetup/setup-log-live.txt").also { f ->
                    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                    val ver = appVersion // 1.0.0: not BuildConfig's version name (says the test name on the release)
                    // Build 72c: a relaunch after a cut-off run (or its Continue) adds to the same log, with a marker.
                    if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.appendLiveLog(f.isFile, lastRunCut, continuing))
                        f.appendText(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.continuedMarker(ver, stamp) + "\n")
                    else f.writeText("RGF Setup $ver live log, $stamp\n") }
            } catch (_: Exception) { null }
            installPhase = false // Google's scan is paused only for the installs (runSetup: beginInstallPhase / endInstallPhase)

            val lifted = runLift(sdRoot) // 31 Dec: before anything looks for a folder
            lookForGames(if (lifted) 0L else GAMES_LOOK_AGE_MS) // 29 Dec: before any folder is chosen
            applyRomPlaces()
            if (com.example.sdcardautoloadforandroidsetup.data.RomFolders.chosenRoots.isNotEmpty()) addLog("Games on internal storage: " + com.example.sdcardautoloadforandroidsetup.data.RomFolders.chosenRoots.keys.sorted().joinToString())
            com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(60 * 60_000L)
            // Keep the screen on for the whole run: many handhelds have no "stay awake" option, and a
            // screen that turns off mid-run stops the tap scripts and the emulators they drive.
            @Suppress("DEPRECATION")
            val awake = (app.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager)
                .newWakeLock(android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP, "GoldenCard:setup")
            try { awake.acquire(2 * 60 * 60_000L) } catch (_: Exception) {}
            // GammaOS fork (RG DS, 3 Dec): GammaOS's own sleep (nano-dosleep, after its 4-minute screen timeout) turns both screens
            // off despite the lock above. A WAKEUP key once a minute counts as use (apps never get that key), so it stays on.
            if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs) Thread {
                while (awake.isHeld) {
                    // First one at once: GammaOS ignores the lock's own wake-up (Duo Lite 3 Dec: asleep at the start of a run).
                    try { if (ShizukuShell.isReady) com.example.sdcardautoloadforandroidsetup.data.MainScreen.input("keyevent 224"); Thread.sleep(60_000) } catch (_: Exception) {}
                }
            }.apply { isDaemon = true; name = "gammaos-awake" }.start()
            val wifi = com.example.sdcardautoloadforandroidsetup.data.WifiWatch(app) { addLog(it) }
            wifi.start()
            try { com.example.sdcardautoloadforandroidsetup.data.MainScreen.size() } catch (_: Exception) {} // kept for the log's first lines
            addLog("=== SET UP ${if (!scratch) "RESTORING A SAVED SETUP" else if (onlyPackages != null && !prefs.getBoolean("run_wizard", false)) "OF SOME APPS" else "FROM SCRATCH"} on ${volume.label} as ${AppManifest.deviceProfileName()} ===")
            applyConfirmedFolders() // build 71 (M16): the confirmed folders, before anything looks for one
            handheldBlock().lines().filter { it.isNotBlank() }.forEach { addLog(it) } // build 71 (M15): storages, folders used, pads
            // Build 72c C12 (owner): one folder map for the run, in the confirmed games folder (after applyConfirmedFolders): every
            // missing system folder of the ticked apps is made under RGF's standard name; nothing is ever asked of the user.
            (listOf(sdRoot.absolutePath, RomFolders.INTERNAL).distinct()).flatMap { try { com.example.sdcardautoloadforandroidsetup.data.GameScan.logLines(it) } catch (_: Exception) { emptyList() } }.forEach { addLog(it) }
            buildFolderMap(sdRoot.absolutePath)
            recheckGames(sdRoot.absolutePath) // 29 Dec (owner): checked again in the time the downloads take
            plannedSkips.forEach { addLog("${it.app}: left out, ${it.note}", true) }
            val started = System.currentTimeMillis()
            _uiState.update { it.copy(runFinished = false) }
            // Presses buttons inside the emulators: the accessibility tap helper if it's on, else a helper process
            // through Shizuku or Wireless debugging (no accessibility permission, nothing for Android to restrict).
            try { com.example.sdcardautoloadforandroidsetup.data.AdbWireless.recheck() } catch (_: Exception) {} // 75i: a Wireless debugging that switched off is forgotten, the root service takes over
            gammaNoScreens = com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs && ShizukuShell.isReady && !com.example.sdcardautoloadforandroidsetup.data.GammaFiles.screenReading()
            if (gammaNoScreens) addLog("GammaOS: this mode has no screen reading, so apps are set up through their files (as root) and the rest is listed to do by hand")
            else if (com.example.sdcardautoloadforandroidsetup.data.TapHelper.service == null) {
                _uiState.update { it.copy(runningLabel = "Starting the tap helper") }
                var why = startHelper()
                for (i in 2..3) { if (why == null) break; addLog("Tap helper: try $i ($why)"); Thread.sleep(3_000); why = startHelper() }
                if (why == null) addLog("Tap helper: running through ${ShizukuShell.backendName}")
                else addLog("Tap helper: couldn't start through the paired connection ($why). Steps inside the emulators will be skipped unless it's turned on in Accessibility", true)
                _uiState.update { it.copy(runningLabel = "Setting up") }
            } else try { com.example.sdcardautoloadforandroidsetup.data.ShellTap.start(app, screen = false)?.let { addLog("Commands stay on the paired connection ($it)") } } catch (_: Exception) {}
            // 76q (owner, 5 Dec, RG 55G1): an Anbernic key-mapper left on a removed app can stop the built-in controller.
            com.example.sdcardautoloadforandroidsetup.data.AnbernicKeymap.repairIfStale()?.let { addLog(it) }
            // The "hands off" cover follows the run's current step; it steps aside when the user must act.
            // Without Shizuku or Wireless debugging, Android asks the user to press Install, so nothing may cover it.
            val cover = com.example.sdcardautoloadforandroidsetup.data.CoverScreen
            cover.begin()
            val coverJob = if (_uiState.value.coverOn && com.example.sdcardautoloadforandroidsetup.data.TapHelper.service != null && ShizukuShell.isReady) runScope.launch {
                _uiState.map { s ->
                    val step = s.steps.indexOfFirst { it.status == StepStatus.IN_PROGRESS }
                    (if (step >= 0) "Step ${step + 1} of ${s.steps.size} · " else "") + s.runningLabel.ifBlank { "Setting up" }
                }.distinctUntilChanged().collect { text ->
                    // Google's install warning needs the user's own tap, so the cover steps aside for it.
                    if (text.contains("Google's warning", true)) com.example.sdcardautoloadforandroidsetup.data.CoverScreen.hide()
                    else com.example.sdcardautoloadforandroidsetup.data.CoverScreen.show(text)
                }
            } else null
            var stopped = ""
            try {
                runSetup(sdRoot)
                applyPaidPreAnswered()
            } catch (e: RunStopped) {
                stopped = e.message.orEmpty()
            } catch (e: Throwable) {
                stopped = "a problem (${why(e)})"
                addLog("Setup stopped: ${why(e)}", true)
            } finally {
                installPhase = false
                restoreScan(if (stopped.isEmpty()) "run ended" else "run stopped")
                closeAppsAfterRun()
                // 1.0.1 language support: every app RGF switched to English for the run gets its own language back.
                try { com.example.sdcardautoloadforandroidsetup.data.AppLocale.restoreAll(skip = com.example.sdcardautoloadforandroidsetup.data.TapScripts.keepRunning + parkedApps.map { it.p.script.packageName }) { addLog(it) } } catch (e: Exception) { addLog("Language: couldn't put the apps back (${why(e)})", true) }

                packFetch?.stop()
                packFetch = null
                corePrefetch?.stop()
                corePrefetch = null
                com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
                coverJob?.cancel()
                cover.end()
                com.example.sdcardautoloadforandroidsetup.data.TapHelper.disarm()
                try { if (awake.isHeld) awake.release() } catch (_: Exception) {}
                wifi.stop()
            }
            if (stopped.isEmpty() && connectionDropped) stopped = "the connection to this handheld dropped part-way, so some steps may have been missed"
            if (stopped.isNotEmpty()) markUnfinished(stopped)
            // Build 72b item 10: a stopped or part-finished run still gets its "To do by hand" section.
            if (stopped.isNotEmpty() && _uiState.value.todo.isEmpty()) try {
                buildTodo(sdRoot, manifest.apps.filter { apkManager.isPackageInstalled(it.packageName) && mayChange(it.packageName) })
            } catch (e: Exception) { addLog("Couldn't make the To do by hand list (${why(e)})", true) }
            // Build 71 (RUN70 M8): every run ends with RGF Setup in front (Results on screen with no touch), one log line either way.
            try {
                bringSelfToFront()
                if (waitSelfInFront(5_000)) addLog("RGF Setup is in front")
                else addLog("RGF Setup didn't come to the front by itself: open it to see the results", true)
            } catch (_: Exception) {}
            stopWatcher()
            logResults()
            _uiState.update { it.copy(runFinished = true, runStopped = stopped, interrupted = stopped.isNotEmpty(),
                runSeconds = (System.currentTimeMillis() - started) / 1000, settingUp = false, resultsOpen = true, wizardPage = 0,
                resultSteps = it.steps, resultsTime = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date())) }
            saveResults()
            // 72t: this run's answers never go into a later run. 72u: the games folder the user confirmed with "Use this" is kept for
            // the Results page's Try again (the same rule as the run it retries); a new run starts over with the S2 box.
            // 72u: this run's games folder and Systems answers stay for its Try again (and a Continue); a new run sets them afresh.
            if (stopped.isEmpty()) addLog("=== SET UP FINISHED ===")
            else addLog("=== SET UP STOPPED: $stopped. Continue does what is left ===", true)
            onlyPackages = null
            redoScripts = false
            installOnlyRun = false
            updateRun = false
            plannedSkips = emptyList()
            runStamp = ""
            // A copy of the log on the card, so testers can send it without adb (same text as Export log).
            try {
                File(sdRoot, "AutoSetup").mkdirs()
                File(sdRoot, "AutoSetup/setup-log.txt").writeText(exportText())
            } catch (_: Exception) {}
            liveLog = null // build 72b item 9: setup-log.txt (above) is the full copy now
            prefs.edit().putBoolean("run_in_progress", stopped.isNotEmpty()).apply()
            if (stopped.isEmpty()) { answersKept = false; prefs.edit().putBoolean("answers_kept", false).remove("ans_paid_yes").remove("ans_paid_no").apply() }
            reloadCard(sdRoot)
        }
    }

    private suspend fun runSetup(sdRoot: File) {
        // Without the connection every install would ask and nothing inside the emulators could be pressed: don't begin.
        if (!ShizukuShell.isReady && !waitForShell()) throw RunStopped(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !com.example.sdcardautoloadforandroidsetup.data.AdbWireless.isPaired(app))
                "not paired any more. Pair again on the Access page, then answer Yes to Carry on where you left off"
            else "not connected. Switch Wireless debugging on, then answer Yes to Carry on where you left off")
        val shizuku = true

        checkStop()
        // 1. Folders
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeFolders = _uiState.value.esdeFolders
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.makeFolders = _uiState.value.makeFolders
        step("card", StepStatus.IN_PROGRESS)
        val cardOk = directoryBuilder.ensureGoldenStructure(
            // 72s (S4): a run of only the picked apps makes only their systems' folders (whole runs: all, as before).
            sdRoot, if (_uiState.value.makeFolders) com.example.sdcardautoloadforandroidsetup.data.Build72cRules.foldersToMake(manifest.romFolders,
                onlyPackages?.takeIf { _uiState.value.pickerOnly }?.let { com.example.sdcardautoloadforandroidsetup.data.FolderMap.systemsFor(it) }) else emptyList(), AppManifest.bundledText(app), AppManifest.bundledObtainiumText(app), log
        )
        manifest = AppManifest.load(app, sdRoot).first
        step("card", if (cardOk) StepStatus.COMPLETED else StepStatus.FAILED,
            if (cardOk) "Folders ready" else "Some folders couldn't be created")

        // 2. BIOS report
        step("bios_check", StepStatus.IN_PROGRESS)
        val scan = biosDeployer.scan(sdRoot, manifest)
        addLog("BIOS looked for in: " + biosDeployer.lastSearched.joinToString().ifEmpty { "no BIOS folder found" }) // build 71 (M1)
        _uiState.update { it.copy(biosReport = scan.report) }
        val missingRequired = scan.report.filter { it.required && !it.satisfied }
        missingRequired.forEach { addLog("Missing: ${it.name} (${it.missing.joinToString()})", true) }
        step("bios_check", if (missingRequired.isEmpty()) StepStatus.COMPLETED else StepStatus.FAILED,
            if (missingRequired.isEmpty()) "All required BIOS found" else "${missingRequired.size} required BIOS set(s) missing")

        // Apps this run leaves alone.
        // 1 Jan 2027 (owner, RG 47G1, 360 Bones alone: 30 other apps on the end screen, "confusing data"): on every handheld and in every
        // kind of run, an app the user didn't tick isn't mentioned at all. One they had before, or GammaOS's own, still is when it was in this run.
        // GammaOS fork (owner, 1 Dec): Results is about this run's apps only. A run of chosen apps (NetherSX2 alone) no longer lists
        // every other installed app as "not ticked for this run"; a full run still says which ones it left alone and why.
        for (a in manifest.apps) if (!mayChange(a.packageName) && apkManager.isPackageInstalled(a.packageName) && onlyPackages?.contains(a.packageName) != false) {
            val why = when {
                com.example.sdcardautoloadforandroidsetup.data.GammaOs.isProtected(app, a.packageName) -> "came with GammaOS: left as GammaOS set it"
                a.packageName in protectedApps -> "you already had it"
                else -> null
            }
            if (why != null) result(a.name, a.packageName, "app", RunStatus.LEFT_ALONE, why)
        }

        checkStop()
        // RetroArch's packs are over 40,000 small files: start them now so they overlap with everything below.
        val retroArchComing = mayChange(RetroArchSetup.PACKAGE) && shizuku && (
            apkManager.isPackageInstalled(RetroArchSetup.PACKAGE) ||
            (if (_uiState.value.fromScratch) _uiState.value.pickerSelected.any { pkgForId(it) == RetroArchSetup.PACKAGE }
             else apkManager.scanApks(sdRoot).any { it.packageName == RetroArchSetup.PACKAGE }))
        packFetch = if (retroArchComing) retroArch.startPacks(File(app.getExternalFilesDir(null), "downloads")) else null
        if (packFetch != null) addLog("RetroArch: fetching its files in the background")
        // 76w9 (owner 7 Dec 2026): its missing cores start downloading now too, while the apps install.
        corePrefetch?.stop()
        corePrefetch = if (retroArchComing) startCorePrefetch(sdRoot) else null

        // 3a. Download and install the ticked apps (Set up from scratch only). Google's scan is paused for the installs only
        // and put back straight after the last one, before any setup script (owner, 27 Nov, final 69).
        beginInstallPhase()
        if (_uiState.value.fromScratch) downloadAndInstall(shizuku)
        if (installOnlyRun) {
            endInstallPhase()
            _uiState.update { s -> s.copy(steps = s.steps.map { if (it.status == StepStatus.PENDING) it.copy(status = StepStatus.SKIPPED, details = "Install only") else it }) }
            return
        }

        // 3. Install from the card (Copy my setup only: from scratch installs just the ticked apps)
        if (!_uiState.value.fromScratch) installFromCard(sdRoot, shizuku)
        endInstallPhase()

        val installedApps = manifest.apps.filter { apkManager.isPackageInstalled(it.packageName) && mayChange(it.packageName) }
        continueAfterInstall(sdRoot, shizuku, installedApps, scan)
    }

    private suspend fun installFromCard(sdRoot: File, shizuku: Boolean) {
        step("install", StepStatus.IN_PROGRESS)
        // Loose files in the card's top folder: only apps Golden Card sets up, never whatever else lies there.
        val known = manifest.apps.map { it.packageName }.toSet()
        val apks = apkManager.scanApks(sdRoot).filter { !it.isInstalled }
            .filter { a -> File(a.filePath).parentFile != sdRoot || a.packageName?.let { it in known } == true }
        var installed = 0
        var failed = 0
        for ((i, apk) in apks.withIndex()) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Installing ${shownName(apk)} (${i + 1}/${apks.size})") }
            val error = try { installApk(apk, shizuku) } catch (e: Exception) { noteDropped(); why(e) }
            result(shownName(apk), apk.packageName.orEmpty(), "install",
                if (error == null) RunStatus.DONE else RunStatus.FAILED, error.orEmpty())
            if (error == null) {
                installed++; addLog("Installed ${shownName(apk)}")
                // Golden Card made this install, so its own first-run steps (blind presses, Obtainium import) may run.
                apk.packageName?.let { pkg -> prefs.edit().putLong("gcinstall_$pkg", installTime(pkg)).apply() }
            } else { failed++; addLog("${shownName(apk)}: $error", true) }
        }
        step("install", if (failed == 0) StepStatus.COMPLETED else StepStatus.FAILED,
            if (apks.isEmpty()) "Everything already installed" else "$installed installed, $failed failed")
        _uiState.update { it.copy(runningLabel = "Setting up") }
    }

    private suspend fun continueAfterInstall(
        sdRoot: File,
        shizuku: Boolean,
        installedApps: List<AppEntry>,
        scan: BiosDeployer.ScanResult
    ) {
        dolphinOverlayByHand = false

        // 4. Permissions + first launch
        if (!shizuku) {
            step("first_run", StepStatus.SKIPPED, "Needs Shizuku")
        } else {
            step("first_run", StepStatus.IN_PROGRESS)
            val before = failedNow()
            for (a in installedApps) attempt(a.name, a.packageName, "permissions") { grantPermissions(a) }
            // Build 72c P10 (owner: Redream in Lite mode): its redream.cfg is written before Redream is ever opened, when it has none.
            attempt("Redream Premium", "io.recompiled.redream", "settings file") { redreamCfgIfMissing() }
            val needLaunch = installedApps.filter { !it.installOnly && needsFirstLaunch(it) }
            for ((i, a) in needLaunch.withIndex()) {
                checkStop()
                _uiState.update { it.copy(runningLabel = "First launch: ${a.name} (${i + 1}/${needLaunch.size})") }
                attempt(a.name, a.packageName, "first run") { firstLaunch(a) }
            }
            if (needLaunch.isNotEmpty()) try { bringSelfToFront() } catch (_: Exception) { noteDropped() }
            val bad = failedNow() - before
            step("first_run", if (bad == 0) StepStatus.COMPLETED else StepStatus.FAILED,
                "Permissions granted to ${installedApps.size} app(s), opened ${needLaunch.size} once" + if (bad == 0) "" else ", $bad problem(s)")
            _uiState.update { it.copy(runningLabel = "Setting up") }
        }

        // 5. BIOS and keys
        checkStop()
        step("bios_copy", StepStatus.IN_PROGRESS)
        val beforeBios = failedNow()
        var biosFiles = 0
        for (a in installedApps) attempt(a.name, a.packageName, "BIOS and keys") {
            biosFiles += biosDeployer.deployForApp(a, scan, access, log, sdRoot)
            biosFiles += biosDeployer.deployKeysForApp(a, sdRoot, access, log)
            biosFiles += biosDeployer.deployFilesForApp(a, sdRoot, access, log)
        }
        // Switch keys and firmware, installed into each Yuzu-based emulator (Eden, Citron).
        if (shizuku) {
            val fwFound = keyFiles(sdRoot)
            for (pkg in SwitchInstaller.PACKAGES.filter { apkManager.isPackageInstalled(it) && mayChange(it) }) {
                val name = manifest.apps.firstOrNull { it.packageName == pkg }?.name ?: pkg
                if (com.example.sdcardautoloadforandroidsetup.data.Build75sRules.keysTodoNeeded(fwFound) && runTodoExtra.none { it.pkg == pkg && it.text == com.example.sdcardautoloadforandroidsetup.data.Build75sRules.KEYS_TODO }) runTodoExtra += TodoItem(name, pkg, com.example.sdcardautoloadforandroidsetup.data.Build75sRules.KEYS_TODO)
                biosFiles += try {
                    switchInstaller.install(pkg, name, fwFound, File(app.getExternalFilesDir(null), "downloads"), log) { s ->
                        _uiState.update { it.copy(runningLabel = s) }
                    }
                } catch (e: Exception) {
                    noteDropped()
                    result(name, pkg, "keys and firmware", RunStatus.FAILED, why(e))
                    addLog("$name: keys/firmware install stopped (${why(e)})", true); 0
                }
                if (pkg in switchInstaller.keysTooOld) runTodoExtra += TodoItem(name, pkg, com.example.sdcardautoloadforandroidsetup.data.Build75sRules.KEYS_OLD_TODO)
            }
            _uiState.update { it.copy(runningLabel = "Setting up") }
        }
        if (shizuku) biosFiles += repointStaleCards(sdRoot)
        if (shizuku) repointMovedGames(sdRoot) // 31 Dec
        if (shizuku) for ((pkg, name) in listOf("info.cemu.cemu" to "Cemu", com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.WATERMELONU to "WatermelonU"))
            attempt(name, pkg, "controls") { biosFiles += writeCemuControls(pkg, name) }
        if (shizuku) for ((p, n) in com.example.sdcardautoloadforandroidsetup.data.PackExtras.DOLPHINS) attempt(n, p, "controls") { biosFiles += writeDolphinControls(p, n) }
        // 27 Dec 2026: Amiga games but no Kickstart (the core's built-in stand-in starts only some of them).
        if (mayChange(RetroArchSetup.PACKAGE) && installed(RetroArchSetup.PACKAGE)) {
            val rules = com.example.sdcardautoloadforandroidsetup.data.AmigaRules
            val have = scan.matches[rules.SET].orEmpty().map { it.targetName }.toSet()
            if (rules.kickstartMissing(rules.folders(RomFolders.find(sdRoot.absolutePath, "amiga")), have) && runTodoExtra.none { it.text == rules.TODO })
                runTodoExtra += TodoItem("RetroArch", RetroArchSetup.PACKAGE, rules.TODO)
        }
        // 75m: emulators that map their own buttons can't follow the button layout choice: said under To do.
        com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.todos(
            com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.OWN_MAPPING.keys.filter { apkManager.isPackageInstalled(it) && mayChange(it) && builtInPad() != null }, buttonLayout()) // 76x4: no controller, nothing to swap
            .forEach { (p, t) -> if (runTodoExtra.none { it.pkg == p && it.text == t }) runTodoExtra += TodoItem(nameOf(p), p, t) }
        // Review finding 8: only set up by itself when RGF Setup installed it and it was never set up (no Dolphin.ini yet).
        // A "yes" to "Update to default settings?" is done at the end (applyPaidPreAnswered); "No" or no answer leaves it.
        val dhFresh = apkManager.isPackageInstalled(DOLPHIN_HANDHELD) && prefs.getLong("gcinstall_$DOLPHIN_HANDHELD", -1L) == installTime(DOLPHIN_HANDHELD) &&
            !isThere(access.resolve("DolphinForHandheld/Config/Dolphin.ini"))
        if (shizuku && apkManager.isPackageInstalled(DOLPHIN_HANDHELD) && mayChange(DOLPHIN_HANDHELD) && !dhFresh && DOLPHIN_HANDHELD !in paidPreYes) {
            val why = if (DOLPHIN_HANDHELD in paidPreNo) "left as it is (you chose to keep its settings)"
                else "left as it is (its settings are only changed if you say yes to Update to default settings)"
            addLog("Dolphin for Handheld: $why")
            result("Dolphin for Handheld", DOLPHIN_HANDHELD, "setup", RunStatus.LEFT_ALONE, why)
        }
        if (shizuku && dhFresh && mayChange(DOLPHIN_HANDHELD) && DOLPHIN_HANDHELD !in paidPreYes) attempt("Dolphin for Handheld", DOLPHIN_HANDHELD, "setup") {
            val r = writeDolphinHandheld(sdRoot, userSaidYes = false)
            if (r.startsWith("ok: ")) {
                addLog("Dolphin for Handheld: " + r.removePrefix("ok: "))
                result("Dolphin for Handheld", DOLPHIN_HANDHELD, "setup", RunStatus.DONE, r.removePrefix("ok: "))
            } else {
                addLog("Dolphin for Handheld: $r", true)
                result("Dolphin for Handheld", DOLPHIN_HANDHELD, "setup", RunStatus.SKIPPED, r)
            }
        }
        // 29 Dec: Dolphin MMJR2 (from the pack) takes the same keys in its own folder. What the user set is kept (folders added, a mapped pad left).
        com.example.sdcardautoloadforandroidsetup.data.PackExtras.DOLPHIN_MMJR2.let { mm -> if (shizuku && apkManager.isPackageInstalled(mm) && mayChange(mm)) attempt("Dolphin MMJR2", mm, "setup") {
            val extras = com.example.sdcardautoloadforandroidsetup.data.PackExtras
            fun write(dir: String) = writeDolphinHandheld(sdRoot, userSaidYes = false, pkg = mm, folder = dir, appName = "Dolphin MMJR2")
            fun old() = isThere(access.resolve("${extras.DOLPHIN_MMJR2_OLD_DIR}/Config")) && !isThere(access.resolve("${extras.DOLPHIN_MMJR2_DIR}/Config"))
            var r = write(if (old()) extras.DOLPHIN_MMJR2_OLD_DIR else extras.DOLPHIN_MMJR2_DIR)
            if (!r.startsWith("ok: ") && old()) r = write(extras.DOLPHIN_MMJR2_OLD_DIR) // its first start made that one
            addLog("Dolphin MMJR2: " + r.removePrefix("ok: "), !r.startsWith("ok: "))
            result("Dolphin MMJR2", mm, "setup", if (r.startsWith("ok: ")) RunStatus.DONE else RunStatus.FAILED, r.removePrefix("ok: "))
        } }
        // YabaSanshiro: its BIOS copy needs its first start (its terms page): before that the in-app steps press START
        // (with the user's yes) and then call this.
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.afterYabaStart = { yaba ->
            val (st, r) = try { writeYaba(sdRoot, yaba) } catch (e: Exception) { RunStatus.FAILED to why(e) }
            addLog("YabaSanshiro: $r", st != RunStatus.DONE)
            if (st == RunStatus.DONE) null else r
        }
        if (shizuku) for (yaba in YABA_PKGS.filter { apkManager.isPackageInstalled(it) && mayChange(it) }) attempt("YabaSanshiro", yaba, "setup") {
            if (!isThere(access.resolve("Android/data/$yaba/files/yabause/bios"))) {
                addLog("YabaSanshiro: its first start (terms page) comes with the in-app steps, then its BIOS is copied")
                return@attempt
            }
            val (st, r) = writeYaba(sdRoot, yaba)
            addLog("YabaSanshiro: $r", st != RunStatus.DONE)
            result(nameOf(yaba), yaba, "setup", st, r)
        }
        // D-pad-only handhelds (owner item 6): PPSSPP's analog stick also on the D-pad, by file. The handheld's own
        // "D-pad as stick" setting is never touched; NetherSX2/ARMSX2 keep the D-pad as the D-pad (owner).
        if (shizuku && isDpadOnly(builtInPad())) attempt("PPSSPP", "org.ppsspp.ppsspp", "D-pad") { ppssppDpadOnly(sdRoot) }
        val badBios = failedNow() - beforeBios
        step("bios_copy", if (badBios == 0) StepStatus.COMPLETED else StepStatus.FAILED,
            "$biosFiles file(s) copied" + if (badBios == 0) "" else ", $badBios problem(s)")
        checkStop()
        // 6. Saved settings (Restore: the chosen saved setup), applied BEFORE Golden Card's own steps so its
        // RetroAchievements sign-in, controls and RetroArch folder checks win over copied device-specific values.
        step("settings", StepStatus.IN_PROGRESS)
        val stamp = configDeployer.newBackupStamp()
        // Restoring: the saved setup chosen on the Run card (by default this handheld's own model).
        val profile = _uiState.value.restoreProfile.takeIf { !_uiState.value.fromScratch && it.isNotBlank() }
            ?: AppManifest.deviceProfileName()
        if (!_uiState.value.fromScratch) addLog("Restoring the saved setup \"$profile\"")
        var settingsFiles = 0
        var appsWithSettings = 0
        val beforeSettings = failedNow()
        for (a in installedApps.filter { !it.installOnly }) attempt(a.name, a.packageName, "saved settings") {
            val n = configDeployer.apply(a, sdRoot, profile, access, stamp, log)
            settingsFiles += n
            if (n > 0) { appsWithSettings++; result(a.name, a.packageName, "saved settings", RunStatus.DONE, "$n file(s)") }
        }
        step("settings", if (failedNow() > beforeSettings) StepStatus.FAILED else if (appsWithSettings > 0) StepStatus.COMPLETED else StepStatus.SKIPPED,
            if (appsWithSettings > 0) "$appsWithSettings app(s), $settingsFiles file(s). Backups in AutoSetup/backups/$stamp"
            else "No saved settings on the card yet. Set the apps up, then use Capture.")
        // 7. Inside the apps
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        if (!shizuku) step("apps", StepStatus.SKIPPED, "Needs Shizuku or Wireless debugging")
        else {
            step("apps", StepStatus.IN_PROGRESS)
            val before = failedNow()
            attempt("Set Up", "", "controls") { runControlScripts() }
            checkStop()
            if (_uiState.value.savesOnCard) attempt("Vita3K", VITA3K, "data folder on the card") { moveVita3KToCard(sdRoot) }
            attempt("Set Up", "", "Turnip driver") { prepareTurnip() }
            if (gammaNoScreens) attempt("Set Up", "", "GammaOS files") { gammaFileSetups(sdRoot) }
            attempt("ES-DE", ESDE_ID, "artwork folder") { applyMediaFolder(sdRoot) } // before front ends that import from ES-DE (NeoStation)
            attempt("Set Up", "", "setup") { runSetupScripts() }
            // 31 Dec: ARMSX1's Vulkan crashes on the Snapdragon G1 Gen 2, so it is set to OpenGL there.
            if (!gammaNoScreens && com.example.sdcardautoloadforandroidsetup.data.Armsx1Rules.needsOpenGl(com.example.sdcardautoloadforandroidsetup.data.DeviceInfo.chipCodes()))
                attempt("ARMSX1", com.example.sdcardautoloadforandroidsetup.data.Armsx1Rules.PKG, "renderer") { runTapScripts(listOf(taps.ARMSX1_OPENGL), controls = false, marker = "a1gl_", part = "renderer") }
            // Build 72c P10 part 2: Redream in Lite mode with its games folder, by the pad's own device (never red; by-hand line otherwise).
            attempt("Redream Premium", REDREAM_PKG, "setup") { redreamLiteMode() }
            attempt("ES-DE Custom Systems", ESDE_CUSTOM_ID, "files") { installEsdeCustomSystems(sdRoot) }
            attempt("ES-DE theme", ESDE_ID, "theme") { installEsdeTheme(sdRoot) } // after its setup script made es_settings.xml
            attempt("ES-DE", ESDE_ID, "alternative emulators") { esdeAltEmulators(sdRoot) } // build 72b 3c/3d (fbneo is a guide core: always installed with RetroArch)
            attempt("PS4 / PS5 emulators", "", "games folder") { experimentalGames(sdRoot) } // 75n
            attempt("Lossless.dll", "", FRAME_GEN) { copyLossless(sdRoot) }
            checkStop()
            attempt("Set Up", "", "extras") { runTapScripts(taps.EXTRAS, controls = false, marker = "extra_", part = "touch buttons") }
            for ((p, n) in com.example.sdcardautoloadforandroidsetup.data.PackExtras.DOLPHINS) attempt(n, p, "touch buttons") { dolphinTouchButtonsOff(p, n) }
            attempt("Citra (MMJ)", "org.citra.emu", "settings") { citraSettings(sdRoot) }
            checkStop()
            if (_uiState.value.gameCovers) attempt("Set Up", "", "covers") { runTapScripts(taps.COVERS, controls = false, marker = "covers_", part = "covers") }
            attempt("Azahar", "org.azahar_emu.azahar", "two screens") { azaharTwoScreens(sdRoot) }
            attempt("Azahar RF", com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_RF, "two screens") { azaharTwoScreens(sdRoot, com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_RF) }
            attempt("AzaharPlus", com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_PLUS, "two screens") { azaharTwoScreens(sdRoot, com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_PLUS) }
            attempt("Azahar (older)", com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_LIME, "two screens") { azaharTwoScreens(sdRoot, com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_LIME) }
            dualScreenFiles(sdRoot) // 76y: GBA DS and Retro DS games folders by file (two-screen apps)
            attempt("Set Up", "", "Dual-Stack Display") { gammaDualStack(sdRoot) }
            checkStop()
            if (turnipZip.isNotBlank()) attempt("Set Up", "", "Turnip") {
                runTapScripts(taps.TURNIP, controls = false, marker = "turnip_${turnipZip}_", part = "Turnip")
            } else if (taps.adreno && !gammaNoScreens && apkManager.isPackageInstalled(taps.AZAHAR_RF)) attempt("Azahar RF", taps.AZAHAR_RF, "Turnip") {
                // Not on GammaOS's no-screens mode: GammaFiles.azahar keeps its own driver selected there (Duo Lite, 2 Dec).
                // GammaOS fork: Azahar RF's own driver is selected even when no other Turnip was chosen or downloaded.
                runTapScripts(listOf(taps.AZAHAR_RF_TURNIP), controls = false, marker = "turnip_own_", part = "Turnip")
            }
            checkStop()
            attempt("Set Up", "", "sign-in") { runRaLogins() }
            attempt("PPSSPP", "org.ppsspp.ppsspp", "touch buttons") { ppssppTouchControlsOff(sdRoot) }
            guideDefaults(sdRoot) // test 74n (GAP_FIX_PLAN M1 to M4): the guide's settings that go in by file
            attempt("Flycast", "com.flycast.emulator", "renderer") { flycastVulkan() } // build 72b item 23
            attempt("Set Up", "", "RetroAchievements") { applyRetroAchievements(sdRoot) }
            // The wizard's screen shape for the standalone emulators (RetroArch gets it in its own step).
            val look = runLook
            if (look != null) attempt("Set Up", "", "screen shape") {
                com.example.sdcardautoloadforandroidsetup.data.StandaloneLook.apply(sdRoot, look, access, { pkg -> apkManager.isPackageInstalled(pkg) && mayChange(pkg) }, log)
            }
            // Build 72c (owner): touch overlay off as the very last file step (after Turnip and the screen shape, which open or edit
            // these apps), for the apps that keep it in a file; Eden and ES-DE closed first, backed up once, read back.
            // Build 72c route #3: Pegasus' collections file, after every app is set up (it lists the emulator set up for each system).
            attempt("Pegasus", com.example.sdcardautoloadforandroidsetup.data.PegasusMeta.PKG, "setup") { pegasusMeta(sdRoot) }
            // 76w (Moto G57, owner 6 Dec: ES-DE had no touch buttons on a phone): off only on a handheld with its own controls.
            // A phone or tablet (no controller, or only a Bluetooth/USB one) keeps them.
            if (hasOwnControls()) {
                for ((p, n) in EDEN_FAMILY) attempt(n, p, "touch buttons") { edenOverlayOff(p, n) }
                attempt("ES-DE", ESDE_ID, "touch buttons") { esdeOverlayOff(sdRoot) }
            } else {
                addLog("Touch buttons kept on in Eden and ES-DE (a phone or tablet: ${if (builtInPad() == null) "no controller" else "a Bluetooth/USB controller"})")
                // 76x (owner 7 Dec 2026, Moto G57): a phone played by touch needs them ON; a run before 76w turned them off.
                if (builtInPad() == null && prefs.getString(PLAY_MODE, null) != "pad") attempt("Set Up", "", "touch buttons on") { touchButtonsOn(sdRoot) }
            }
            val bad = failedNow() - before
            step("apps", if (bad == 0) StepStatus.COMPLETED else StepStatus.FAILED, if (bad == 0) "" else "$bad problem(s)")
        }
        checkStop()

        // 5b. RetroArch (both modes: Capture can't save cores, and copied folders may not exist on this handheld).
        if (!mayChange(RetroArchSetup.PACKAGE)) step("retroarch", StepStatus.SKIPPED, if (RetroArchSetup.PACKAGE in protectedApps) "Left as it was" else "Not ticked")
        else run {
            if (!apkManager.isPackageInstalled(RetroArchSetup.PACKAGE)) {
                step("retroarch", StepStatus.SKIPPED, "RetroArch isn't installed")
            } else if (!shizuku) {
                step("retroarch", StepStatus.SKIPPED, "Needs Shizuku")
            } else {
                step("retroarch", StepStatus.IN_PROGRESS)
                val beforeRetroArch = failedNow()
                val r = try {
                    retroArch.apply(
                        sdRoot = sdRoot,
                        savesOnCard = _uiState.value.savesOnCard,
                        controllers = connectedControllers(),
                        dpadOnly = isDpadOnly(builtInPad()),
                        workDir = File(app.getExternalFilesDir(null), "downloads"),
                        backupDir = File(sdRoot, "AutoSetup/backups/${configDeployer.newBackupStamp()}/retroarch"),
                        log = log,
                        // Only called while waiting for the packs, before anything is written: a safe place to stop.
                        status = { s -> checkStop(); _uiState.update { it.copy(runningLabel = s) } },
                        look = runLook,
                        packs = packFetch,
                        layout = buttonLayout()
                    )
                } catch (e: RunStopped) {
                    throw e
                } catch (e: Exception) {
                    noteDropped()
                    addLog("RetroArch setup stopped: ${why(e)}", true); null
                }
                result("RetroArch", RetroArchSetup.PACKAGE, "RetroArch packs", if (r == null || r.packsFailed > 0) RunStatus.FAILED else RunStatus.DONE,
                    if (r == null) "stopped" else if (r.packsFailed > 0) "${r.packsFailed} pack(s) failed" else "${r.packsUpdated} updated, ${r.settingsChanged} setting(s)")
                checkStop()
                var tree = prefs.getString("ra_tree", null)?.let { android.net.Uri.parse(it) }
                // No access to RetroArch's folder yet (a new install): open the picker and let the tap
                // helper choose RetroArch's folder and press Allow, instead of a step left to the user.
                if ((tree == null || !retroArchCores.hasAccess(tree)) && com.example.sdcardautoloadforandroidsetup.data.TapHelper.isOn) attempt("RetroArch", RetroArchSetup.PACKAGE, "folder access") {
                    _uiState.update { it.copy(runningLabel = "Allowing RetroArch's folder") }
                    bringSelfToFront()
                    kotlinx.coroutines.delay(1_500)
                    // Run 69: the picker is launched by RGF Setup's own screen, so it only opens once RGF Setup is in front.
                    if (!waitSelfInFront(5_000)) addLog("RetroArch folder: RGF Setup couldn't come to the front, so its picker can't open", true)
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(5 * 60_000L)
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.allowFolderGrantFor =
                        app.packageManager.getApplicationLabel(app.applicationInfo).toString()
                    // Konkr test 61: "That wasn't RetroArch's folder": the side menu's RetroArch root wasn't found, and the press
                    // fell through to the card's own RetroArch/ folder. Now the picker opens inside RetroArch's root itself
                    // (its provider's root, read through the shell), the card list is never used for it, and a wrong
                    // choice gets one more go.
                    val start = retroArchRootUri()
                    _uiState.update { it.copy(retroArchStart = start) }
                    if (start != null) addLog("RetroArch folder: the picker opens in RetroArch's own storage")
                    val picker = com.example.sdcardautoloadforandroidsetup.data.TapScripts.PICKER
                    val tap = com.example.sdcardautoloadforandroidsetup.data.TapHelper
                    for (round in 1..2) {
                        if (round > 1) { bringSelfToFront(); kotlinx.coroutines.delay(1_500); waitSelfInFront(5_000) }
                        _uiState.update { it.copy(requestRetroArchFolder = it.requestRetroArchFolder + 1) }
                        val err = com.example.sdcardautoloadforandroidsetup.data.TapScripts.pickRoot("^RetroArch", startsThere = start != null)
                        if (err != null) addLog("RetroArch folder: couldn't choose it ($err)", true)
                        // Press Allow straight away (waiting on the automatic Allow raced with later steps).
                        if (err == null && tap.waitFor("(?i)allow .* access", 8_000, picker)) tap.pressId("android:id/button1", picker)
                        for (i in 0 until 40) {
                            tree = prefs.getString("ra_tree", null)?.let { android.net.Uri.parse(it) }
                            if (tree != null && retroArchCores.hasAccess(tree!!)) break
                            kotlinx.coroutines.delay(500)
                        }
                        if (tree != null && retroArchCores.hasAccess(tree!!)) break
                        if (err != null && !tap.sees("(?i)use this folder|show roots", picker)) break
                        // Still open after a miss: Back out of it before the next go.
                        for (i in 0 until 6) {
                            if (!tap.sees("(?i)use this folder|allow .* access|show roots", picker)) break
                            com.example.sdcardautoloadforandroidsetup.data.MainScreen.input("keyevent 4"); kotlinx.coroutines.delay(900)
                        }
                    }
                    // Never leave the picker open: on top, it stops every later app from opening (Konkr, 23 Nov).
                    if (tap.sees("(?i)use this folder|allow .* access", picker)) {
                        for (i in 0 until 12) {
                            if (!tap.sees("(?i)use this folder|allow .* access|show roots", picker)) break
                            com.example.sdcardautoloadforandroidsetup.data.MainScreen.input("keyevent 4"); kotlinx.coroutines.delay(900)
                        }
                        addLog("RetroArch folder: the picker didn't finish, so it was closed (cores can be added by running Set Up again)", true)
                    }
                }
                val coresText = if (tree != null && retroArchCores.hasAccess(tree!!)) {
                    val c = try {
                        // Build 72b item 3/3b: the guide group always, plus a core for each system with games; old cores updated.
                        frontEndCores()
                        val systems = com.example.sdcardautoloadforandroidsetup.data.CoreRules.systemsWithGames(sdRoot.absolutePath)
                        val listed = retroArchCores.listing()
                        // 76w8 (RP Nova core test): plus the core ES-DE itself will ask for on each of its systems with games.
                        val (asked, tooBig) = try { esdeAskedCores(sdRoot, listed) } catch (e: Exception) {
                            addLog("RetroArch cores: couldn't read ES-DE's choices (${e.localizedMessage})", true); emptyList<String>() to emptyList() }
                        val wanted = (com.example.sdcardautoloadforandroidsetup.data.CoreRules.coresFor(systems) + asked).distinct()
                        val extra = wanted - RetroArchSetup.GUIDE_CORES.values.flatten().toSet()
                        addLog("RetroArch cores: ${wanted.size} wanted (the guide's ${wanted.size - extra.size}" +
                            (if (extra.isEmpty()) "" else " + ${extra.joinToString()} for systems with games and the cores your front ends ask for") + ")")
                        if (tooBig.isNotEmpty()) addLog("RetroArch cores: not added, over ${com.example.sdcardautoloadforandroidsetup.data.CoreRules.ESDE_MAX_KB / 1000} MB: ${tooBig.joinToString()} (ES-DE asks for them; those games won't start from ES-DE until another emulator is chosen there)")
                        retroArchCores.install(
                            tree!!, wanted,
                            File(app.getExternalFilesDir(null), "downloads"), log,
                            { s -> _uiState.update { it.copy(runningLabel = s) } },
                            listed, com.example.sdcardautoloadforandroidsetup.data.CoreRules.readSizes(prefs.getString("ra_core_sizes", null)),
                            early = corePrefetch
                        ).also { r -> prefs.edit().putString("ra_core_sizes", com.example.sdcardautoloadforandroidsetup.data.CoreRules.writeSizes(r.sizes)).apply() }
                    } catch (e: Exception) {
                        addLog("RetroArch cores stopped: ${e.localizedMessage}", true); null
                    }
                    result("RetroArch", RetroArchSetup.PACKAGE, "cores", if (c == null || c.failed > 0) RunStatus.FAILED else RunStatus.DONE,
                        if (c == null) "stopped" else "${c.installed} installed, ${c.updated} updated, ${c.alreadyThere} already there, ${c.failed} failed")
                    if (c == null) "Cores: stopped" else "Cores: ${c.installed} installed, ${c.updated} updated, ${c.alreadyThere} already there, ${c.failed} failed"
                } else {
                    addLog("RetroArch cores: tap Allow RetroArch folder (Run card) so Set Up can install them", true)
                    result("RetroArch", RetroArchSetup.PACKAGE, "cores", RunStatus.FAILED, "RGF Setup has no access to RetroArch's folder yet")
                    "Cores: allow RetroArch folder first"
                }
                if (r != null) {
                    // What RetroArch was left with: its folders and cores.
                    _uiState.update { it.copy(runningLabel = "Checking RetroArch") }
                    PostChecks.invalidate()
                    val check = PostChecks.check(RetroArchSetup.PACKAGE, sdRoot, access, context = app, retroArchTree = tree)
                    when (check.verdict) {
                        PostChecks.Verdict.OK -> result("RetroArch", RetroArchSetup.PACKAGE, "check", RunStatus.CHECKED, check.detail)
                        PostChecks.Verdict.UNKNOWN -> result("RetroArch", RetroArchSetup.PACKAGE, "check", RunStatus.NOT_CHECKED, check.detail)
                        PostChecks.Verdict.NOT_SET -> {
                            result("RetroArch", RetroArchSetup.PACKAGE, "check", RunStatus.FAILED, "$NOT_THERE (${check.detail})")
                            addLog("RetroArch: $NOT_THERE (${check.detail})", true)
                        }
                    }
                }
                _uiState.update { it.copy(runningLabel = "Setting up") }
                step("retroarch", if (r != null && failedNow() == beforeRetroArch) StepStatus.COMPLETED else StepStatus.FAILED,
                    if (r == null) "Stopped" else "${r.packsUpdated} pack(s) updated, ${r.packsFailed} failed, ${r.settingsChanged} setting(s) changed. $coresText")
            }
        }
        checkStop()
        // 28 Dec 2026: some Amiga games hang or crash on the core's Android default. Not part of the resolution choice: games need it to start.
        if (shizuku && apkManager.isPackageInstalled(RetroArchSetup.PACKAGE) && mayChange(RetroArchSetup.PACKAGE)) try {
            val tier = _uiState.value.tier
            if (ResolutionScale.amigaAccuracy(tier, access)) addLog("RetroArch: Amiga accuracy set (${com.example.sdcardautoloadforandroidsetup.data.AmigaRules.accuracy(tier)})")
        } catch (e: Exception) { addLog("RetroArch: couldn't set the Amiga accuracy (${why(e)})", true) }
        if (shizuku) attempt("Pantas", com.example.sdcardautoloadforandroidsetup.data.PantasRules.PACKAGE, "RetroArch folders") { linkPantas() }
        // After RetroArch: cores that have a shader are left at their own resolution.
        if (runResolution && shizuku) attempt("Set Up", "", "resolution") { setResolutions(sdRoot) }
        if (shizuku) attempt("Set Up", "", "graphics") { setGraphicsApi(sdRoot) }
        checkStop()
        buildTodo(sdRoot, installedApps)
    }

    /**
     * The "To do by hand" list (and its log lines). Build 72b item 10: also made for a stopped or part-finished run
     * (runCascade), from the apps installed so far, so Results always has it.
     */
    private fun buildTodo(sdRoot: File, installedApps: List<AppEntry>) {
        val found = keyFiles(sdRoot)
        // Build 72c C18: an app with its own line in runTodoExtra (Redream's combined Lite-mode line) doesn't also show its manifest steps.
        val ownLine = runTodoExtra.map { it.pkg }.toSet()
        val manual = installedApps.filter { !tapDone(it.packageName) && !(it.byHand && it.packageName in ownLine) }.flatMap { a ->
            // Its firmware is in, but its first compile didn't finish: installing it again wouldn't help.
            if (a.packageName == "com.armsx3" && PostChecks.hasArmsx3Firmware(sdRoot, access))
                listOf(TodoItem(a.name, a.packageName, "Open ARMSX3 and leave it open until \"Compiling firmware\" has finished. Its PS3 firmware is already installed"))
            else a.manual.map { TodoItem(a.name, a.packageName, FirmwareFinder.fill(it, found)) }
        } + byHandLineItems(installedApps, found) +
            // 72q (RP6 29 Nov: Mupen and YabaSanshiro): the Play licence line only for an app whose buy page was seen this run.
            installedApps.filter { "${it.packageName}:playwall" in com.example.sdcardautoloadforandroidsetup.data.TapScripts.unproven }
                .map { TodoItem(it.name, it.packageName, com.example.sdcardautoloadforandroidsetup.data.Build72cRules.playWallLine(it.name)) }
        // Sign-ins left to the user (RetroAchievements is done by Set Up when signed in on the RetroAchievements card).
        // RetroAchievements: token-based emulators are signed in by Set Up once the user has signed in on
        // the RetroAchievements card; the rest still need their own sign-in for now.
        val raByToken = setOf("com.retroarch.aarch64", "org.dolphinemu.dolphinemu", "com.flycast.emulator", "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold", "com.armsx2")
        val raApps = listOf(
            "com.retroarch.aarch64" to "RetroArch", "com.github.stenzek.duckstation" to "DuckStation",
            "org.ppsspp.ppsspp" to "PPSSPP", "org.ppsspp.ppssppgold" to "PPSSPP Gold", "org.dolphinemu.dolphinemu" to "Dolphin", "com.flycast.emulator" to "Flycast",
            "com.armsx2" to "ARMSX2", "com.nanodata.armsx" to "ARMSX1", "com.armsx3" to "ARMSX3", "me.magnum.melonds" to "MelonDS", "me.magnum.melondualds" to "WatermelonDS"
        ).filter { apkManager.isPackageInstalled(it.first) && onlyPackages?.contains(it.first) != false } // owner, 1 Dec: only apps in this run
        // Typed logins (DuckStation, NetherSX2...) count as done once their script succeeded for this install, user and mode.
        val raLoginDone = { pkg: String -> ra.login?.let { l ->
            prefs.getLong("ralogin_${l.user}_${if (ra.hardcore) "hard" else "soft"}_$pkg", -1L) == installTime(pkg) } == true }
        val raLeft = if (ra.login == null) emptyList() else raApps.filter { it.first !in raByToken && !raLoginDone(it.first) }.map { it.second }
        val signIns = listOf("app.gamenative" to "GameNative (Steam)", "com.droiddeck.launcher" to "DroidDeck (Steam)",
            "gamehub.lite" to "GameHub Lite", "emu.x360mobile.com" to "X360 Mobile (account)"
        ).filter { apkManager.isPackageInstalled(it.first) && onlyPackages?.contains(it.first) != false } // owner, 1 Dec: GameNative's line stayed after runs without it
        // NeoStation asks for this on its own (the dock on a second screen). An accessibility service sees and controls the
        // screen, so it is never switched on here: the user is told, and shown where.
        val screenReturn = if (installed(NEOSTATION) && mayChange(NEOSTATION) && (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).displays.size > 1 &&
            !neoStationReturnOn()) TodoItem("NeoStation", ACCESSIBILITY_PAGE, "To open apps from its dock on the second screen, turn on NeoStation under Accessibility (Screen Return). Optional: it lets NeoStation see and control the screen") else null
        val raNote = when {
            raApps.isEmpty() -> null
            ra.login == null -> "Sign in once on RGF Setup's RetroAchievements card, then run Set Up again; it signs in " + raApps.joinToString { it.second }
            raLeft.isNotEmpty() -> "Sign in yourself in " + raLeft.joinToString()
            else -> null
        }
        // Build 72c RPCSX: its firmware compile still running at the end of the run is said plainly (never stopped by RGF).
        val rpcsxLeft = if (installed("net.rpcsx")) com.example.sdcardautoloadforandroidsetup.data.TapScripts.rpcsxNotification() else ""
        if (rpcsxLeft.isNotEmpty()) addLog("RPCSX: still preparing its firmware ($rpcsxLeft)")
        val rpcsxTodo = rpcsxLeft.takeIf { it.isNotEmpty() }?.let { TodoItem("RPCSX", "net.rpcsx", com.example.sdcardautoloadforandroidsetup.data.Build72cRules.rpcsxStillPreparing(it)) }
        // 75s (owner): a run that failed or crashed with more than one front end in it.
        // 76x4 (owner 7 Dec 2026): only when a front end itself failed, named, in a run with more than one front end.
        val feIds = DeviceInfo.FRONT_ENDS.map { it.first }.toSet()
        val feInRun = _uiState.value.results.filter { it.pkg in feIds && it.status != RunStatus.LEFT_ALONE && it.status != RunStatus.SKIPPED }.map { it.pkg }.toSet()
        val oneAtATime = if (feInRun.size < 2) null else _uiState.value.results.filter { it.pkg in feIds && it.status == RunStatus.FAILED }
            .map { it.pkg }.distinct().map { p -> TodoItem(nameOf(p), p, com.example.sdcardautoloadforandroidsetup.data.Build76xRules.frontEndFailedTodo(nameOf(p))) }
        val todo = manual + listOfNotNull(rpcsxTodo) + listOfNotNull(screenReturn) + listOfNotNull(raNote?.let { TodoItem("RetroAchievements", "", it) }) +
            listOfNotNull(if (dolphinOverlayByHand) TodoItem("Dolphin", DOLPHIN, DOLPHIN_OVERLAY_HAND.replaceFirstChar { it.uppercase() }) else null) +
            signIns.map { (pkg, name) -> TodoItem(name, pkg, "Sign in yourself (the app never types that password)") } +
            listOfNotNull(if (com.example.sdcardautoloadforandroidsetup.data.RunRestore.scanStillOff(app))
                TodoItem("Google's scan", "", "Google's scan is still off: it is turned back on as soon as RGF Setup is opened, or by its 2-hour safety timer") else null) +
            oneAtATime.orEmpty() + runTodoExtra.toList()
        // 76x4 (owner 7 Dec 2026): one entry per app with dot points, no repeated names, no line twice.
        val signInPkgs = signIns.map { it.first }.toSet()
        val grouped = com.example.sdcardautoloadforandroidsetup.data.Build76xRules.groupTodo(
            todo.filterNot { it.pkg in signInPkgs && it.text.startsWith("Installed. Open it and follow its own first-run pages") }
                .filterNot { it.pkg == ESDE_ID && it.text.startsWith("On first launch, choose an ES-DE folder") && esdeUsesItsFolder(sdRoot) }
                .map { Triple(it.app, it.pkg, it.text) }).map { TodoItem(it.first, it.second, it.third) }
        if (grouped.isNotEmpty()) addLog("Still to do by hand:")
        grouped.forEach { t -> t.text.lines().forEach { l -> addLog("  - ${t.app}: ${l.removePrefix("• ")}") } }
        _uiState.update { it.copy(todo = grouped) }
    }

    /**
     * Build 72 (BUILD72_SPEC 2.2): each installed app's AUTO-PARTIAL lines ("byHandLines" in manifest.json), by their
     * "when": always; a result part, shown unless that part was done or checked this run; "ra" with a RetroAchievements
     * sign-in; "twoScreens" on a handheld with a second screen; "Turnip" only when a Turnip zip was used. A data change only.
     */
    /** 76x4: ES-DE has been opened with RGF's folder as its data folder (its own log file is in that folder). */
    private fun esdeUsesItsFolder(sdRoot: File): Boolean = listOf(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "ES-DE"), File(RomFolders.INTERNAL, "ES-DE"))
        .any { File(it, "logs/es_log.txt").isFile || File(it, "es_log.txt").isFile }

    private fun byHandLineItems(apps: List<AppEntry>, found: Map<String, java.io.File>): List<TodoItem> {
        val results = _uiState.value.results
        val twoScreens = try {
            (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).displays.size > 1
        } catch (_: Exception) { false }
        val ownControls = hasOwnControls()
        return apps.filter { !it.byHand }.flatMap { a ->
            a.byHandLines.filter { l -> com.example.sdcardautoloadforandroidsetup.data.ByHandRules.shown(l.whenShown, a.packageName, results, ra.login != null, twoScreens, turnipZip.isNotBlank(),
                com.example.sdcardautoloadforandroidsetup.data.TapScripts.unproven.toSet(), ownControls) }
                .map { TodoItem(a.name, a.packageName, FirmwareFinder.fill(it.text, found)) }
        }.distinctBy { it.pkg to it.text }
    }

    /** By-hand apps' names, for the Info page's "Coming in an update" (BUILD72_SPEC 2.5). */
    fun byHandNames(): List<String> = manifest.apps.filter { it.byHand }.map { it.name }.sortedWith(String.CASE_INSENSITIVE_ORDER)

    /** How sharply the emulators draw, from the chip's power level and the screen ([ResolutionScale]: never Eden). */
    private fun setResolutions(sdRoot: File) {
        _uiState.update { it.copy(runningLabel = "Setting resolutions for this chip") }
        val mode = (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager)
            .getDisplay(android.view.Display.DEFAULT_DISPLAY)?.mode
        val problems = mutableListOf<String>()
        val privateDefaults = mutableListOf<String>()
        val n = ResolutionScale.apply(
            tier = _uiState.value.tier,
            screenHeightPx = mode?.physicalHeight ?: 0,
            screenWidthPx = mode?.physicalWidth ?: 0,
            sdRoot = sdRoot,
            access = access,
            // Stop pressed: no further app is touched (the run ends right after this).
            installed = { !RunControl.stopRequested && apkManager.isPackageInstalled(it) && mayChange(it) },
            backup = { f -> try { backupOnce(f) != null } catch (e: Exception) { noteDropped(); addLog("Backup: ${why(e)}", true); false } },
            log = { text, isError ->
                // Owner, 27 Nov: an app whose settings this handheld keeps private (Anbernic's own Dolphin, RetroArch) stays at its
                // 1x default: noted, not a failure.
                if (isError && text.contains(LOCKED_TEXT)) {
                    val who = text.substringBefore(':').trim()
                    addLog("$who: left at its 1x default (this handheld keeps its settings private)")
                    privateDefaults += who
                } else { addLog(text, isError); if (isError) problems += text }
            }
        )
        if (privateDefaults.isNotEmpty() && problems.isEmpty() && n == 0)
            result("Set Up", "", "resolution", RunStatus.DONE, privateDefaults.joinToString() + " left at the 1x default (this handheld keeps their settings private)")
        if (problems.isNotEmpty()) result("Set Up", "", "resolution", RunStatus.FAILED, problems.joinToString("; "))
        else if (n > 0) result("Set Up", "", "resolution", RunStatus.DONE, "$n setting(s) changed")
        _uiState.update { it.copy(runningLabel = "Setting up") }
    }

    /** 76x7 (owner rule, 7 Dec 2026): Vulkan on Snapdragon 865 and stronger, OpenGL on every other chip (PPSSPP, Dolphin, Azahar). */
    private fun setGraphicsApi(sdRoot: File) {
        val info = com.example.sdcardautoloadforandroidsetup.data.DeviceInfo
        val vulkan = info.vulkanStandard(info.chipCodes())
        val gfxProblems = mutableListOf<String>()
        val g = com.example.sdcardautoloadforandroidsetup.data.GraphicsApi.apply(
            vulkan = vulkan, sdRoot = sdRoot, access = access,
            installed = { !RunControl.stopRequested && apkManager.isPackageInstalled(it) && mayChange(it) },
            backup = { f -> try { backupOnce(f) != null } catch (e: Exception) { noteDropped(); addLog("Backup: ${why(e)}", true); false } },
            log = { text, isError ->
                if (isError && text.contains(LOCKED_TEXT)) addLog(text.substringBefore(':').trim() + ": graphics left as they are (this handheld keeps its settings private)")
                else { addLog(text, isError); if (isError) gfxProblems += text }
            }
        )
        val api = com.example.sdcardautoloadforandroidsetup.data.GraphicsApi.name(vulkan)
        if (gfxProblems.isNotEmpty()) result("Set Up", "", "graphics", RunStatus.FAILED, gfxProblems.joinToString("; "))
        else if (g > 0) result("Set Up", "", "graphics", RunStatus.DONE, "$api in $g app(s)")
        _uiState.update { it.copy(runningLabel = "Setting up") }
    }

    /** The scraped-media folder the user chose (a folder-picker tree link -> a file path). */
    fun setMediaFolder(uri: android.net.Uri) {
        val id = try { android.provider.DocumentsContract.getTreeDocumentId(uri) } catch (_: Exception) { return }
        val vol = id.substringBefore(':'); val rel = id.substringAfter(':', "")
        val path = (if (vol == "primary") "/storage/emulated/0" else "/storage/$vol") + (if (rel.isNotEmpty()) "/$rel" else "")
        prefs.edit().putString("media_folder", path).apply()
        _uiState.update { it.copy(mediaFolder = path) }
        addLog("Scraped media folder: $path (Set Up points the front ends at it)")
    }

    /**
     * Points ES-DE at the scraped media folder the user chose in Golden Card (es_settings.xml MediaDirectory; empty =
     * its own downloaded_media). Other front ends read it during their own setup (NeoStation imports from ES-DE).
     * Never on an ES-DE that must be left alone, nor without a chosen folder; a folder already set in ES-DE is never emptied.
     */
    /** ES-DE Custom Systems (GlazedBelmont/es-de-android-custom-systems): set when it was ticked on the list (it has no APK). */
    @Volatile private var esdeCustomWanted = false

    /**
     * Owner, 27 Nov: ES-DE Custom Systems is a repo of two ES-DE files (es_systems.xml, es_find_rules.xml: Game Boy/GBC/GBA/Genesis/
     * NES/SNES hacks and Switch). Its README: they go in ES-DE/custom_systems, and ES-DE is closed fully so it loads them. Only
     * when it was ticked and ES-DE is set up here; the latest release's files; a file of the user's own is backed up first.
     */
    private fun installEsdeCustomSystems(sdRoot: File) {
        if (!esdeCustomWanted) return
        esdeCustomWanted = false
        val name = "ES-DE Custom Systems"
        firstRunFailed[ESDE_ID]?.let { r ->
            addLog("$name: skipped (ES-DE isn't set up yet: $r)")
            result(name, ESDE_CUSTOM_ID, "files", RunStatus.SKIPPED, "skipped (ES-DE isn't set up yet: $r)"); return
        }
        if (!installed(ESDE_ID) || !mayChange(ESDE_ID)) {
            addLog("$name: ES-DE isn't set up on this handheld, so its files weren't added")
            result(name, ESDE_CUSTOM_ID, "files", RunStatus.SKIPPED, "ES-DE isn't set up here"); return
        }
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath)
            ?: File("/storage/emulated/0/ES-DE").takeIf { it.isDirectory }
        // Build 71 (M12): only where ES-DE's own settings file exists (Rotate: no files in an unused ES-DE folder).
        if (esde != null && !File(esde, "settings/es_settings.xml").isFile) {
            addLog("$name: ES-DE hasn't made its settings in ${esde.absolutePath} yet, so its files weren't added (open ES-DE once, then run Set Up again)")
            result(name, ESDE_CUSTOM_ID, "files", RunStatus.SKIPPED, "ES-DE isn't set up yet"); return
        }
        if (esde == null) {
            addLog("$name: ES-DE's data folder wasn't found (open ES-DE once, then run Set Up again)", true)
            result(name, ESDE_CUSTOM_ID, "files", RunStatus.FAILED, "ES-DE's data folder wasn't found"); return
        }
        val tag = downloader.latestTag(ESDE_CUSTOM_REPO)
        val dir = File(esde, "custom_systems").apply { mkdirs() }
        var wrote = 0
        for (file in listOf("es_systems.xml", "es_find_rules.xml")) {
            val text = downloader.fetchText("https://raw.githubusercontent.com/$ESDE_CUSTOM_REPO/${java.net.URLEncoder.encode(tag, "UTF-8")}/$file")
            if (!text.contains("<")) throw IllegalStateException("$file of $tag isn't an XML file")
            val f = File(dir, file)
            if (f.isFile && f.readText() == text) continue
            if (f.isFile) backupOnce(f)
            f.writeText(text); wrote++
        }
        if (wrote > 0) ShizukuShell.run("am force-stop $ESDE_ID") // it reads custom_systems when it starts
        addLog("$name: ${if (wrote > 0) "copied its $tag files" else "its $tag files were already"} in ${dir.absolutePath}")
        result(name, ESDE_CUSTOM_ID, "files", RunStatus.DONE, "custom_systems ($tag)")
    }

    /**
     * Owner, 27 Nov (final 69): ES-DE's default theme, Art Book Next (data/EsdeTheme.kt). Its README has no licence, so it is
     * fetched from its official repo like ES-DE's own downloader does (never packed in the APK), unpacked while it downloads
     * into RGF Setup's own folder, then moved by the shell to Android/data/org.es_de.frontend/files/themes/art-book-next-es-de.
     * es_settings.xml gets the owner's theme settings after a backup, with ES-DE closed, only when no theme of the user's own
     * is set. Skipped (and logged) when it's switched off, ES-DE isn't set up here, there's under 500 MB free, or the download fails.
     */
    private fun installEsdeTheme(sdRoot: File) {
        val t = com.example.sdcardautoloadforandroidsetup.data.EsdeTheme
        val name = "ES-DE theme"
        if (!installed(ESDE_ID) || !mayChange(ESDE_ID)) return
        if (!_uiState.value.esdeTheme) { addLog("$name: ${t.LABEL} switched off, ES-DE keeps its own theme"); return }
        firstRunFailed[ESDE_ID]?.let { r -> addLog("$name: skipped (ES-DE isn't set up yet: $r)"); result(name, ESDE_ID, "theme", RunStatus.SKIPPED, "skipped (ES-DE isn't set up yet: $r)"); return }
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath)
            ?: File("/storage/emulated/0/ES-DE").takeIf { File(it, "settings/es_settings.xml").isFile }
        val xml = esde?.let { File(it, "settings/es_settings.xml") }
        if (xml == null || !xml.isFile) {
            addLog("$name: ES-DE's settings file wasn't found, so ${t.LABEL} wasn't added (open ES-DE once, then run Set Up again)", true)
            result(name, ESDE_ID, "theme", RunStatus.SKIPPED, "ES-DE's settings file wasn't found"); return
        }
        if (!t.themeIsDefault(xml.readText())) {
            addLog("$name: you chose ${t.currentTheme(xml.readText())} already, so it was left as it is")
            result(name, ESDE_ID, "theme", RunStatus.LEFT_ALONE, "your own theme kept"); return
        }
        val themes = access.resolve(t.THEMES_DIR)
        val target = File(themes, t.FOLDER)
        if (!access.isDirectory(target)) {
            val internal = android.os.Environment.getExternalStorageDirectory()
            val free = try { android.os.StatFs(internal.absolutePath).availableBytes } catch (_: Exception) { 0L }
            if (free < t.NEED_BYTES) {
                val line = com.example.sdcardautoloadforandroidsetup.data.GamesFolder.noSpace("internal storage", free, t.NEED_BYTES)
                addLog("$name: ${t.LABEL} skipped. $line", true)
                result(name, ESDE_ID, "theme", RunStatus.SKIPPED, line); return
            }
            val stageRoot = File(app.getExternalFilesDir(null), "esde-theme")
            val stage = File(stageRoot, t.FOLDER)
            try {
                val tag = try { downloader.latestTag(t.REPO) } catch (_: Exception) { null }
                var why = ""
                var got = false
                for (url in t.urls(tag)) {
                    checkStop()
                    stageRoot.deleteRecursively(); stage.mkdirs()
                    try {
                        var done = 0L
                        var shown = 0L
                        downloader.stream(url) { input, total ->
                            val counted = object : java.io.FilterInputStream(input) {
                                override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { n ->
                                    if (n > 0) done += n
                                    if (done - shown > 5_000_000) {
                                        shown = done
                                        checkStop()
                                        _uiState.update { it.copy(runningLabel = "Downloading ES-DE's theme (${t.LABEL}): ${done / 1_000_000}" +
                                            (if (total > 0) " of ${total / 1_000_000}" else " of about 424") + " MB") }
                                    }
                                }
                            }
                            java.util.zip.ZipInputStream(counted.buffered(256 * 1024)).use { zin ->
                                while (true) {
                                    val e = zin.nextEntry ?: break
                                    val rel = t.entryPath(e.name) ?: continue
                                    val f = File(stage, rel)
                                    if (!f.canonicalPath.startsWith(stage.canonicalPath + File.separator)) continue
                                    if (e.isDirectory) { f.mkdirs(); continue }
                                    f.parentFile?.mkdirs()
                                    f.outputStream().use { zin.copyTo(it, 256 * 1024) }
                                }
                            }
                        }
                        if (!File(stage, "theme.xml").isFile && !File(stage, "capabilities.xml").isFile) throw IllegalStateException("the download isn't an ES-DE theme")
                        got = true
                        break
                    } catch (e: RunStopped) { throw e } catch (e: Exception) { why = why(e); addLog("$name: ${url.substringAfter("://")} didn't work ($why)") }
                }
                if (!got) {
                    addLog("$name: ${t.LABEL} couldn't be downloaded ($why), so ES-DE keeps its own theme", true)
                    result(name, ESDE_ID, "theme", RunStatus.SKIPPED, "download failed: $why"); return
                }
                _uiState.update { it.copy(runningLabel = "Putting ES-DE's theme in place") }
                val part = File(themes, t.FOLDER + ".rgfpart").absolutePath
                access.mkdirsForApp(themes) // 72i: folders the shell makes are opened for ES-DE
                var moved = ShizukuShell.run("mv ${ShizukuShell.q(stage.absolutePath)} ${ShizukuShell.q(part)}").ok
                if (!moved) {
                    val size = stage.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                    val freeNow = try { android.os.StatFs(internal.absolutePath).availableBytes } catch (_: Exception) { 0L }
                    if (freeNow < size + 50_000_000) {
                        val line = com.example.sdcardautoloadforandroidsetup.data.GamesFolder.noSpace("internal storage", freeNow, size + 50_000_000)
                        addLog("$name: ${t.LABEL} skipped. $line", true)
                        result(name, ESDE_ID, "theme", RunStatus.SKIPPED, line); return
                    }
                    moved = ShizukuShell.run("cp -r ${ShizukuShell.q(stage.absolutePath)} ${ShizukuShell.q(part)}").ok
                }
                if (!moved || !ShizukuShell.run("mv ${ShizukuShell.q(part)} ${ShizukuShell.q(target.absolutePath)}").ok) {
                    ShizukuShell.run("rm -rf ${ShizukuShell.q(part)}") // only our own half-copied folder, never a theme of ES-DE's
                    addLog("$name: ${t.LABEL} couldn't be put in ES-DE's themes folder, so ES-DE keeps its own theme", true)
                    result(name, ESDE_ID, "theme", RunStatus.FAILED, "couldn't write ES-DE's themes folder"); return
                }
                access.openTree(target) // 72i: the copied theme must be ES-DE's to read and change (folders 2777, files 666)
                addLog("$name: ${t.LABEL} downloaded from github.com/${t.REPO} into ${target.absolutePath}")
            } finally { try { stageRoot.deleteRecursively() } catch (_: Exception) {} }
        } else addLog("$name: ${t.LABEL} is already in ES-DE's themes folder")
        // Settings: ES-DE closed first (it writes its settings when it quits), backed up, then the theme keys.
        ShizukuShell.run("am force-stop $ESDE_ID")
        val old = backupOnce(xml)?.let { String(it) } ?: return
        val new = t.applySettings(old)
        if (new == null) { addLog("$name: you chose another theme, so it was left as it is"); return }
        if (new != old) access.writeBytes(xml, new.toByteArray()) // 76r: shell retry (RP4 Pro card EPERM)
        addLog("$name: ES-DE set to ${t.LABEL} (" + t.SETTINGS.drop(1).joinToString { "${it.first} ${it.second}" } + ")")
        // 72p (Flip 2 72o: "done: ES-DE theme" AND the by-hand "Theme downloader" line): its settings are read back and its folder
        // looked at; checked = the by-hand theme line (manifest "when": "theme") is hidden, else it shows.
        val back = try { xml.readText() } catch (_: Exception) { "" }
        val proven = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.themeProven(back.isNotEmpty() && t.applySettings(back) == back,
            access.isDirectory(target))
        result(name, ESDE_ID, "theme", if (proven) RunStatus.CHECKED else RunStatus.NOT_CHECKED,
            t.LABEL + if (proven) " (es_settings theme read back, its folder in ES-DE's themes)" else " (its settings or folder didn't read back)")
    }

    private fun applyMediaFolder(sdRoot: File) {
        if (!installed(ESDE_ID) || !mayChange(ESDE_ID)) return
        val media = prefs.getString("media_folder", null)?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isDirectory }?.let { com.example.sdcardautoloadforandroidsetup.data.ArtFolder.inside(it) } ?: return
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath) ?: return
        val xml = File(esde, "settings/es_settings.xml")
        val value = if (media.canonicalPath == File(esde, "downloaded_media").canonicalPath) "" else media.absolutePath
        val line = "<string name=\"MediaDirectory\" value=\"${value.replace("&", "&amp;").replace("\"", "&quot;")}\" />"
        val re = Regex("<string name=\"MediaDirectory\" value=\"([^\"]*)\"\\s*/>")
        val now = re.find(xml.readText())?.groupValues?.get(1).orEmpty()
        if (value.isEmpty() && now.isNotEmpty()) { addLog("ES-DE: its own artwork folder setting was kept"); return }
        ShizukuShell.run("am force-stop $ESDE_ID")
        val old = backupOnce(xml)?.let { String(it) } ?: return
        val new = if (re.containsMatchIn(old)) old.replace(re, Regex.escapeReplacement(line))
            else old.replace("</config>", "    $line\n</config>").takeIf { it != old } ?: (old.trimEnd() + "\n" + line + "\n")
        if (new == old) return
        xml.writeText(new)
        addLog("ES-DE: artwork folder set to ${value.ifEmpty { "its own downloaded_media" }}")
        result("ES-DE", ESDE_ID, "artwork folder", RunStatus.DONE)
    }

    /** Which saved setup (captured on another handheld) "Restore a saved setup" uses. */
    fun setRestoreProfile(name: String) {
        if (_uiState.value.isRunning) return
        prefs.edit().putString("restore_profile", name).apply()
        _uiState.update { it.copy(restoreProfile = name) }
    }

    fun setFromScratch(fromScratch: Boolean) {
        if (_uiState.value.isRunning) return
        prefs.edit().putBoolean("from_scratch", fromScratch).apply()
        _uiState.update { it.copy(fromScratch = fromScratch, steps = defaultSteps(fromScratch),
            // A restored setup brings its own look: only changed if the user asks for it.
            lookApply = if (it.fromScratch != fromScratch) fromScratch else it.lookApply) }
    }

    /** Keys/firmware files the user chose in the app (FirmwareFinder key -> path). */
    private fun firmwareOverrides(): Map<String, String> =
        confirmedFirmware() + FirmwareFinder.LABELS.keys.mapNotNull { k -> prefs.getString("fw_$k", null)?.let { k to it } }.toMap() // build 71: the confirmed folder, then single picks

    /**
     * The user picked a keys/firmware file with Android's file picker. The app has All files
     * access, so it uses the file where it is (no copy): the picker's document id is turned
     * back into a normal path.
     */
    fun setFirmwareFile(key: String, uri: android.net.Uri?) {
        if (uri == null) return
        val path = try {
            val id = android.provider.DocumentsContract.getDocumentId(uri)
            val vol = id.substringBefore(':')
            val rel = id.substringAfter(':', "")
            when {
                id.startsWith("raw:") -> id.removePrefix("raw:")
                vol.equals("primary", true) -> "${android.os.Environment.getExternalStorageDirectory().absolutePath}/$rel"
                else -> "/storage/$vol/$rel"
            }
        } catch (_: Exception) { null }
        if (path == null || !File(path).exists()) {
            addLog("Couldn't use that file from where it is; pick it from the SD card or internal storage", true)
            return
        }
        FirmwareFinder.problem(key, File(path), _uiState.value.selectedVolume?.path)?.let { why ->
            addLog("${FirmwareFinder.LABELS[key] ?: key}: not used, $why", true)
            runScope.launch { refreshKeys("${FirmwareFinder.LABELS[key] ?: key}: $why") }
            return
        }
        val there = try { _uiState.value.selectedVolume?.path?.let { FirmwareFinder.all(it)[key] }.orEmpty().map { it.absolutePath }.toSet() } catch (_: Exception) { emptySet() }
        prefs.edit().putString("fw_$key", path).putStringSet("fw_known_$key", there).apply()
        addLog("${FirmwareFinder.LABELS[key] ?: key}: using $path")
        runScope.launch { refreshKeys("") }
        _uiState.value.selectedVolume?.let { v -> viewModelScope.launch(Dispatchers.IO) { if (!_uiState.value.isRunning) reloadCard(v.path) } }
    }

    /** Debug test hook (see MainActivity): runs Set Up from scratch or Capture without tapping. */
    fun runTest(action: String) {
        if (!com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS) return // developer builds only (release: compiled out of use)
        runScope.launch {
            addLog("Test run requested over adb: $action")
            // 76h (RG 55G1: only:org.citra.emu sat for 3 min; the same happened to me on the RG405V): a results page left open from the last run swallowed the hook's Choose apps page.
            if (_uiState.value.resultsOpen) openResults(false)
            raAskOff = true // nobody is there to answer
            repeat(40) { if (_uiState.value.selectedVolume == null || !_uiState.value.hasAllFilesAccess) kotlinx.coroutines.delay(500) }
            // 75u (Nova 75t: the hook stalled silently twice on "Choose apps", RGF had no All files access): with a root service or a
            // shell, RGF grants itself All files access and reads it back; without one the log says so plainly and the hook stops.
            if (!_uiState.value.hasAllFilesAccess) {
                repeat(20) { if (!ShizukuShell.isReady) kotlinx.coroutines.delay(1_000) }
                if (ShizukuShell.isReady) {
                    // 76u (RP2+, Android 9): All files access is Android 11+; before that it is the old storage permission.
                    val back = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        ShizukuShell.run("pm grant ${app.packageName} android.permission.READ_EXTERNAL_STORAGE")
                        ShizukuShell.run("pm grant ${app.packageName} android.permission.WRITE_EXTERNAL_STORAGE")
                        if (ContextCompat.checkSelfPermission(app, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) "storage permission granted" else ""
                    } else {
                        ShizukuShell.run("appops set ${app.packageName} MANAGE_EXTERNAL_STORAGE allow")
                        String(ShizukuShell.run("appops get ${app.packageName} MANAGE_EXTERNAL_STORAGE").out).trim()
                    }
                    addLog("All files access for RGF Setup: asked the root service/shell to allow it, read back: ${back.ifBlank { "nothing" }}")
                    refreshStorageAndPermissions()
                    repeat(20) { if (_uiState.value.selectedVolume == null || !_uiState.value.hasAllFilesAccess) kotlinx.coroutines.delay(500) }
                }
                if (!_uiState.value.hasAllFilesAccess) {
                    addLog("Test run stopped: RGF Setup has no All files access and no root service or shell to grant it. Allow it in Settings > Apps > RGF Setup > All files access, then run the test again.", true)
                    return@launch
                }
            }
            val taps = action.substringBefore(":") in setOf("controls", "ralogin", "turnip", "firstrun", "press", "dump", "cannoli", "extras", "covers")
            if (taps) {
                repeat(40) { if (!ShizukuShell.isReady) kotlinx.coroutines.delay(1_000) }
                com.example.sdcardautoloadforandroidsetup.data.ShellTap.start(app, screen = com.example.sdcardautoloadforandroidsetup.data.TapHelper.service == null)?.let { addLog("Tap helper: $it", true) }
            }
            if (!_uiState.value.isRunning) RunControl.reset() // a Stop from an earlier run mustn't stop a test
            try { when (action) {
                "shelltap" -> {
                    val why = com.example.sdcardautoloadforandroidsetup.data.ShellTap.start(app)
                    addLog("Shell tap helper test: ${why ?: "running, ${com.example.sdcardautoloadforandroidsetup.data.TapHelper.screen().size} item(s) on screen"}", why != null)
                    com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
                }
                "setup" -> {
                    setFromScratch(true)
                    openPicker(remembered = true)
                    kotlinx.coroutines.delay(500)
                    repeat(120) { if (_uiState.value.pickerLoading) kotlinx.coroutines.delay(500) }
                    // Test runs include ES-DE whenever an ES-DE APK has been chosen.
                    if (esdeFile.isFile) _uiState.update { it.copy(pickerSelected = it.pickerSelected + ESDE_ID) }
                    confirmPicker()
                }
                "capture" -> captureSettings()
                "controls" -> {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(10 * 60_000L)
                    for ((p, n) in com.example.sdcardautoloadforandroidsetup.data.PackExtras.DOLPHINS) writeDolphinControls(p, n)
                    runControlScripts(force = true)
                }
                "gamertag" -> {}
                "covers" -> {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(15 * 60_000L)
                    runTapScripts(com.example.sdcardautoloadforandroidsetup.data.TapScripts.COVERS, controls = false, force = true)
                    bringSelfToFront()
                }
                "extras" -> {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(15 * 60_000L)
                    runTapScripts(com.example.sdcardautoloadforandroidsetup.data.TapScripts.EXTRAS, controls = false, force = true)
                    for ((p, n) in com.example.sdcardautoloadforandroidsetup.data.PackExtras.DOLPHINS) dolphinTouchButtonsOff(p, n)
                }
                "cannoli" -> { // the owner agreed to its games folder
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(30 * 60_000L)
                    com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliRoms = true
                    runSetupScripts(cannoliPkg)
                }
                "ralogin" -> {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(10 * 60_000L)
                    if (ra.login == null) addLog("RetroAchievements: not signed in on the RetroAchievements card", true) else {
                        _uiState.value.selectedVolume?.path?.let { applyRetroAchievements(it) }
                        runRaLogins(force = true)
                    }
                    bringSelfToFront()
                }
                "turnip" -> {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(15 * 60_000L)
                    prepareTurnip()
                    if (turnipZip.isNotBlank()) runTapScripts(com.example.sdcardautoloadforandroidsetup.data.TapScripts.TURNIP, controls = false, force = true)
                    bringSelfToFront()
                }
                "pad" -> {
                    applyRomPlaces()
                    com.example.sdcardautoloadforandroidsetup.data.TapScripts.lastPad = buildPad(builtInPad())
                    addLog("Tap pad ready: card ${com.example.sdcardautoloadforandroidsetup.data.TapScripts.lastPad?.cardLabel}")
                }
                "update" -> updateHandheld()
                "boxes:on", "boxes:watch", "boxes:off" -> { // 1.1 slice 1: the box closer for test runs (watch = only says what it would press)
                    com.example.sdcardautoloadforandroidsetup.data.BoxRules.mode = com.example.sdcardautoloadforandroidsetup.data.BoxRules.Mode.valueOf(action.substringAfter(":").uppercase())
                    addLog("Box closer for this test run: " + action.substringAfter(":"))
                }
                "terms:on", "terms:off" -> { // the answer a test run uses (no one there to answer)
                    prefs.edit().putBoolean("accept_terms", action == "terms:on").apply()
                    com.example.sdcardautoloadforandroidsetup.data.TapScripts.acceptTerms = action == "terms:on"
                    addLog("First-run terms for test runs: " + if (action == "terms:on") "accepted for you" else "left to you")
                }
                "firstrun" -> {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(15 * 60_000L)
                    runSetupScripts()
                    bringSelfToFront()
                }
                "dump" -> {
                    kotlinx.coroutines.delay(4000) // time to bring the app to read to the front
                    addLog("Tap helper: ${if (com.example.sdcardautoloadforandroidsetup.data.TapHelper.isOn) "on" else "OFF (switch it on in Accessibility)"}")
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.dumpToLog()
                }
                else -> if (action.startsWith("gamertag:")) {
                    prefs.edit().putString("gamertag", action.removePrefix("gamertag:").filter { it.isLetterOrDigit() || it in "-_." }).apply()
                    addLog("Gamer name saved")
                } else if (action.startsWith("playask:")) {
                    // Test 76y36: shows the Play Store update pop-up for one installed app as if "tested" were newer ("playask:<pkg>=<tested>").
                    val pkg = action.removePrefix("playask:").substringBefore("=")
                    val tested = action.substringAfter("=", "") // empty (76y99zu): the "get it from the Play Store" question instead
                    pendingPlay = { addLog("Play Store pop-up test: the run would start now") }
                    _uiState.update { it.copy(playAsk = listOf(com.example.sdcardautoloadforandroidsetup.data.PlayUpdates.Behind(pkg,
                        com.example.sdcardautoloadforandroidsetup.data.OwnApps.OWN_APK_APPS.toMap()[pkg] ?: manifest.apps.firstOrNull { it.packageName == pkg }?.name ?: pkg, if (tested.isEmpty()) "" else installedVersion(pkg), tested))) }
                } else if (action.startsWith("boxtest:")) {
                    // 1.1 slice 1: opens the app, waits for it, and runs the box check on what it shows.
                    val pkg = action.removePrefix("boxtest:")
                    com.example.sdcardautoloadforandroidsetup.data.TapScripts.lastPad = buildPad(builtInPad())
                    val why = if (com.example.sdcardautoloadforandroidsetup.data.TapHelper.isOn) null else com.example.sdcardautoloadforandroidsetup.data.ShellTap.start(app)
                    app.packageManager.getLaunchIntentForPackage(pkg)?.let { app.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    kotlinx.coroutines.delay(12_000)
                    val closed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.example.sdcardautoloadforandroidsetup.data.TapScripts.boxTest(pkg) }
                    addLog("Box test on " + pkg + ": " + (why ?: if (closed) "a box was closed" else "nothing was pressed"))
                } else if (action.startsWith("only:") || action.startsWith("onlyask:")) {
                    // Test: "Set up only the ticked apps" with these comma-separated picker ids. 76y10 "onlyask:": the same, with
                    // the questions left on (folder box, games-in-two-places question), to prove them on a device by tapping.
                    if (action.startsWith("onlyask:")) raAskOff = false
                    setFromScratch(true)
                    openPicker(remembered = true)
                    kotlinx.coroutines.delay(500)
                    repeat(120) { if (_uiState.value.pickerLoading) kotlinx.coroutines.delay(500) }
                    _uiState.update { it.copy(pickerSelected = action.substringAfter(":").split(",").toSet(), pickerOnly = true) }
                    confirmPicker()
                } else if (action.startsWith("updateonly:")) {
                    // Test (29 Dec): "Update this handheld" for these comma-separated picker ids only (installed ones are updated, missing ones installed).
                    setFromScratch(true)
                    openPicker(remembered = true)
                    kotlinx.coroutines.delay(500)
                    repeat(120) { if (_uiState.value.pickerLoading) kotlinx.coroutines.delay(500) }
                    _uiState.update { it.copy(pickerSelected = action.substringAfter(":").split(",").toSet(), pickerOnly = true, pickerForPlan = false) }
                    installOnlyRun = false; useOwnApks = false; updateRun = true
                    askRaThen(false, ownedApps().map { it.packageName }.toSet(), { _uiState.value.pickerSelected }) { confirmPickerNow() }
                } else if (action.startsWith("app:")) {
                    // Test (GammaOS fork, 1 Dec): the Apps tab's "Install and set up" / "Set it up again" for one package, from the PC.
                    val pkg = action.removePrefix("app:")
                    // A run still finishing (its last few seconds) would make installApp return without doing anything.
                    repeat(120) { if (_uiState.value.isRunning) kotlinx.coroutines.delay(500) }
                    openPicker(remembered = false)
                    kotlinx.coroutines.delay(500)
                    repeat(120) { if (_uiState.value.pickerLoading) kotlinx.coroutines.delay(500) }
                    val id = pickerApps.firstOrNull { pkgForId(it.id) == pkg }?.id
                    if (id == null) addLog("Test: $pkg isn't on the app list", true)
                    else { addLog("Test: Install and set up $pkg ($id)"); installApp(id, true) }
                } else if (action.startsWith("unknown:")) { // 76j dev hook: pretend this handheld's model is not on the list (on|off), to prove the guess on a real device
                    val on = action.removePrefix("unknown:") == "on"
                    prefs.edit().putBoolean("force_unknown", on).commit()
                    addLog("Unknown-handheld test: ${if (on) "on (this handheld pretends its model is not known)" else "off"}")
                    val guess = computeHandheldGuess(_uiState.value.detectedTier.takeIf { it > 0 } ?: _uiState.value.tier, log = true)
                    _uiState.update { it.copy(handheldGuess = guess, gpuDrivers = if (isAdreno) GpuDriver.choices() else emptyList(), dpadOnly = isDpadOnly(null), askSticks = com.example.sdcardautoloadforandroidsetup.data.Controllers.shouldAsk(userHasSticks(), android.os.Build.MODEL), askPlay = shouldAskPlay()) }
                } else if (action == "lift:on") { // 31 Dec: the Ready page's "Move my games up one folder", for test runs
                    viewModelScope.launch(Dispatchers.IO) { _uiState.value.selectedVolume?.path?.let { refreshLift(it) }; setLift(true); _uiState.value.let { addLog("Lift: ${it.liftFrom} -> ${it.liftTo}, on = ${it.liftOn}, undo = ${it.liftCanUndo}") } }
                } else if (action == "lift:undo") { undoLift()
                } else if (action.startsWith("layout:")) { // test 75m: the Ready page's Button layout choice, for test runs
                    setButtonLayout(action.removePrefix("layout:"))
                    addLog("Button layout: ${buttonLayout().label}")
                } else if (action.startsWith("look:")) { // test 76x7: the look page's shader choice (a ShaderSet name), for test runs
                    val set = RetroArchSetup.ShaderSet.entries.firstOrNull { it.name == action.removePrefix("look:").uppercase() }
                    if (set != null) { setLook(apply = true, shaderSet = set); addLog("Look for test runs: on, shaders ${set.label}") }
                } else if (action.startsWith("langtest:")) { // test 74y: lift the language gate for every app (the run that proves LANGUAGE_PROVEN)
                    val on = action.removePrefix("langtest:") == "on"
                    prefs.edit().putBoolean("lang_test_all", on).commit()
                    addLog("Language test: every app ${if (on) "treated as proven in another language (test builds only)" else "back to the proven list"}")
                } else if (action.startsWith("racores:")) { // test 76w7 dev hook: list | backup | wipe RetroArch's cores (adb can't reach that folder)
                    val tree = prefs.getString("ra_tree", null)?.let { android.net.Uri.parse(it) }
                    if (!retroArchCores.hasAccess(tree)) addLog("RetroArch cores: RGF has no access to RetroArch's folder", true)
                    else when (action.removePrefix("racores:")) {
                        "list" -> {
                            val files = retroArchCores.coreFiles(tree!!)
                            addLog("RetroArch cores: ${files?.size ?: 0} files, ${(files ?: emptyList()).sumOf { it.second.coerceAtLeast(0) } / 1_048_576} MB")
                            files?.forEach { addLog("racore ${it.first} ${it.second}") }
                        }
                        "backup" -> {
                            val dest = java.io.File(android.os.Environment.getExternalStorageDirectory(),
                                "Download/RGF-core-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()))
                            val (ok, bad) = retroArchCores.backupCores(tree!!, dest) { m, e -> addLog(m, e) }
                            addLog("RetroArch cores: backed up $ok, failed $bad, to ${dest.path}", bad > 0)
                        }
                        "wipe" -> {
                            val (ok, bad) = retroArchCores.wipeCores(tree!!) { m, e -> addLog(m, e) }
                            addLog("RetroArch cores: deleted $ok, failed $bad", bad > 0)
                        }
                        else -> addLog("RetroArch cores: unknown command", true)
                    }
                } else if (action.startsWith("ls:")) { // test 74u: read-only file list through RGF's shell (RP3+: adb's shell can't see storage)
                    val p = action.removePrefix("ls:")
                    val r = com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("ls -ln ${com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.q(p)}")
                    r.text.lines().filter { it.isNotBlank() }.take(40).forEach { addLog("ls $p: $it") }
                    if (!r.ok) addLog("ls $p: code ${r.code} ${r.err.take(200)}", true)
                } else if (action == "pserver") { // test 74t: does Retroid's PServerBinder run commands for RGF? Read-only commands.
                    val ps = com.example.sdcardautoloadforandroidsetup.data.PServer
                    addLog("PServer probe: PServerBinder ${if (ps.available()) "found" else "not found"}")
                    for (c in listOf("id", "getenforce", "ls /storage", "ls /storage/emulated/0/Android/data | head -3"))
                        ps.run(c).fold({ addLog("PServer probe: $c -> ${it ?: "(no output)"}") }, { addLog("PServer probe: $c failed: ${it.javaClass.simpleName} ${it.message}", true) })
                    // 74u: full output, input and exit code through files, then the tap helper started as root through it.
                    val e = ps.exec("ls /storage; cat; exit 3", "line from RGF\n".byteInputStream())
                    addLog("PServer exec: code ${e.code}, ${e.text.lines().filter { it.isNotBlank() }.size} lines: ${e.text.replace('\n', '|').take(200)}")
                    addLog("PServer backend: ShizukuShell says ${com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.backendName.ifEmpty { "none" }}")
                    val why = com.example.sdcardautoloadforandroidsetup.data.ShellTap.start(app)
                    addLog("PServer helper: ${why ?: "running"}", why != null)
                    if (why == null) {
                        val r = com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run("id; seq 1 5 | wc -l")
                        addLog("PServer helper shell: code ${r.code}: ${r.text.replace('\n', '|').take(200)}")
                        addLog("PServer helper screen: ${com.example.sdcardautoloadforandroidsetup.data.TapHelper.screen().size} items on screen")
                        com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
                    }
                } else if (action.startsWith("ralogin:")) { // test: one app's in-app sign-in only (e.g. ralogin:com.armsx2)
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(10 * 60_000L)
                    if (ra.login == null) addLog("RetroAchievements: not signed in on the RetroAchievements card", true)
                    else runRaLogins(force = true, only = action.removePrefix("ralogin:"))
                    bringSelfToFront()
                } else if (action.startsWith("firstrun:")) {
                    com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(15 * 60_000L)
                    runSetupScripts(action.removePrefix("firstrun:"))
                    bringSelfToFront()
                } else if (action.startsWith("press:")) {
                    kotlinx.coroutines.delay(4000)
                    val ok = com.example.sdcardautoloadforandroidsetup.data.TapHelper.press(action.removePrefix("press:"))
                    addLog("Tap helper press '${action.removePrefix("press:")}': ${if (ok) "pressed" else "not found"}", !ok)
                } else addLog("Unknown test action: $action", true)
            } } catch (e: Exception) { addLog("Test stopped: ${why(e)}", true) }
            if (taps) { com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop(); addLog("Test finished: $action") }
        }
    }

    /**
     * RetroArch's storage root as its documents provider names it (content://com.retroarch.aarch64.documents/...), read with
     * the shell's content query; null if the shell can't read it (the picker then opens where it likes).
     */
    private fun retroArchRootUri(): String? = try {
        val out = com.example.sdcardautoloadforandroidsetup.data.ShizukuShell.run(
            "content query --uri content://" + com.example.sdcardautoloadforandroidsetup.data.RetroArchCores.AUTHORITY + "/root").text
        val doc = Regex("document_id=([^,]+)").find(out)?.groupValues?.get(1)?.trim()
        if (doc.isNullOrEmpty() || doc == "NULL") null
        else android.provider.DocumentsContract.buildDocumentUri(com.example.sdcardautoloadforandroidsetup.data.RetroArchCores.AUTHORITY, doc).toString()
    } catch (_: Exception) { null }

    /** The user picked RetroArch's folder in Android's folder picker (to install cores). */
    fun setRetroArchFolder(uri: android.net.Uri?) {
        if (uri == null) return
        if (uri.authority != com.example.sdcardautoloadforandroidsetup.data.RetroArchCores.AUTHORITY) {
            addLog("That wasn't RetroArch's folder. In the picker, open the menu and choose RetroArch, then Use this folder.", true)
            return
        }
        try {
            app.contentResolver.takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            prefs.edit().putString("ra_tree", uri.toString()).apply()
            _uiState.update { it.copy(retroArchAccess = true) }
            addLog("RetroArch folder allowed: Set Up can now install cores")
        } catch (e: Exception) {
            addLog("Couldn't keep access to RetroArch's folder: ${e.localizedMessage}", true)
        }
    }

    private fun refreshRetroArchAccess() {
        val tree = prefs.getString("ra_tree", null)?.let { android.net.Uri.parse(it) }
        _uiState.update { it.copy(retroArchAccess = retroArchCores.hasAccess(tree)) }
    }

    fun setSavesOnCard(onCard: Boolean) {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(savesOnCard = onCard) }
    }

    // ---------------- app picker (Set up from scratch) ----------------

    private val prefs by lazy { app.getSharedPreferences("golden_card", android.content.Context.MODE_PRIVATE) }
    private var pickerApps: List<ObtainiumApp>
        get() = sharedPickerApps
        set(v) { sharedPickerApps = v }

    /** The ids on the card's golden list (or the built-in one): ticked by default. */
    private fun goldenIds(): Set<String> {
        val sd = _uiState.value.selectedVolume?.path
        val onCard = sd?.let { File(it, "AutoSetup/obtainium/${AppManifest.OBTAINIUM_FILE_NAME}") }
        val text = if (onCard?.isFile == true) onCard.readText() else AppManifest.bundledObtainiumText(app)
        return (downloader.parseApps(text).map { it.id } + AppDownloader.OBTAINIUM_PACKAGE).toSet()
    }

    /** Opens the app list: the newest Emulation Pack, one row per app, plus Obtainium. */
    /** What the picker showed when opened from the Ready page, with the remembered ticks; null when opened anywhere else. */
    @Volatile private var planAtOpen: Pair<Set<String>, Set<String>>? = null

    /** [forPlan]: opened from the Ready page, so it shows exactly what the run would cover. */
    /** [remembered] false: nothing is ticked to start with (owner, 26 Nov). The wizard's list always shows its plan. */
    fun openPicker(forPlan: Boolean = false, remembered: Boolean = false) {
        if (_uiState.value.isRunning) return
        installOnlyRun = false
        planAtOpen = null
        _uiState.update { it.copy(pickerOpen = true, pickerLoading = true, pickerForPlan = forPlan, pickerOnly = if (forPlan) false else it.pickerOnly) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                loadPicker(ticks = forPlan || remembered)
                if (forPlan) {
                    val before = _uiState.value.pickerSelected
                    val shown = wizardChoice(pickerApps, before).ids
                    planAtOpen = before to shown
                    _uiState.update { it.copy(pickerSelected = shown) }
                }
            } catch (e: Exception) {
                addLog("Couldn't read the app list: ${e.localizedMessage}", true)
                _uiState.update { it.copy(pickerLoading = false, pickerMessage = "Couldn't read the app list on the card.") }
            }
        }
    }

    /** The last Emulation Pack list saved on the card, or null. */
    private fun cachedPack(): String? = try { packCache()?.takeIf { it.isFile }?.readText() } catch (_: Exception) { null }

    private fun packCache(): File? = _uiState.value.selectedVolume?.path?.let { File(it, "AutoSetup/obtainium/obtainium-emulation-pack-latest.json") }

    private class PickerList(val apps: List<ObtainiumApp>, val golden: Set<String>, val selected: Set<String>)

    /** Reads the newest list (network) and shows it in the picker. */
    private fun loadPicker(ticks: Boolean = true) {
        val packText = downloader.fetchLatestPack(log)?.also { t ->
            try { packCache()?.writeText(t) } catch (_: Exception) {}
        } ?: cachedPack()
        val list = pickerList(packText)
        pickerApps = list.apps
        _uiState.update { s ->
            s.copy(pickerLoading = false, pickerSelected = if (ticks) list.selected else emptySet(), pickerMessage = "",
                pickerRows = list.apps.filterNot { com.example.sdcardautoloadforandroidsetup.data.AppSections.hidden(categoryOf(it), it.id) }.map { pickerRow(it, list.golden) })
        }
    }

    /** The app list from the pack's text (null = the golden list alone): reads files, no network, changes nothing. */
    private fun pickerList(packText: String?): PickerList {
        val sd = _uiState.value.selectedVolume?.path
        val golden = try { goldenIds() } catch (_: Exception) { downloader.parseApps(AppManifest.bundledObtainiumText(app)).map { it.id }.toSet() + AppDownloader.OBTAINIUM_PACKAGE }
        val packApps = packText?.let { t -> try { downloader.parseApps(t) } catch (_: Exception) { null } }
        // Pack first (1:1, in its order); apps on the golden list but not in the pack are added after it.
        val goldenApps = try {
            val sdText = sd?.let { File(it, "AutoSetup/obtainium/${AppManifest.OBTAINIUM_FILE_NAME}") }?.takeIf { it.isFile }?.readText()
            val bundled = downloader.parseApps(AppManifest.bundledObtainiumText(app))
            val card = sdText?.let { t -> try { downloader.parseApps(t) } catch (_: Exception) { null } }.orEmpty()
            // 1.0.1 (Fable review 1 Dec, H1): in a release, an app RGF Setup knows always uses its own built-in entry (address,
            // filters); the card's list only adds apps of its own and chooses the ticks (goldenIds). Developer builds as before.
            if (com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS) card + bundled.filter { b -> card.none { it.id == b.id } }
            else bundled + card.filter { c -> bundled.none { it.id == c.id } }
        } catch (_: Exception) { emptyList() }
        // test 74q: the JamesDSP speaker EQ is listed on a Retroid Pocket 5 or Flip 2 only (never ticked by the list itself:
        // it isn't on the golden list), and on no other model, whatever a pack or a card list says.
        val speakerEq = if (!com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.offered(Build.MODEL)) emptyList() else try { downloader.parseApps(com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.LIST_ENTRY) } catch (_: Exception) { emptyList() }
        // 76y (owner, 7 Dec): the four apps made for two screens (GBA DS, GBA Duo, Retro DS, Cemu Plus), never ticked by the list itself.
        // 76y17 (owner, 7 Dec 23:00, Odin 3 Portal: they only appeared once a second screen was plugged in, which looked like they
        // were missing): always listed, on every handheld, and they stay that way. Users plug in a second screen or Retroid's
        // dual-screen add-on at any time.
        val dual = com.example.sdcardautoloadforandroidsetup.data.DualScreenApps
        val dualApps = if (!dual.ALWAYS_LISTED) emptyList() else try { downloader.parseApps(dual.LIST_ENTRY) } catch (_: Exception) { emptyList() }
        val base = ((packApps ?: goldenApps).let { b -> b + goldenApps.filter { g -> b.none { it.id == g.id } } }
            .filter { it.id !in NEVER_LISTED && it.id != com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.PACKAGE && it.id !in dual.PACKAGES }) + speakerEq + dualApps
        // Apps added from a pasted link (remembered), unless the list already has that link.
        val links = prefs.getStringSet("links", emptySet()).orEmpty()
            .map { downloader.fromLink(it) }
            .filter { l -> base.none { it.url.equals(l.url, ignoreCase = true) } }
        // Apps Golden Card sets up come first; the rest of the pack follows, greyed out.
        // NetherSX2-Turnip: one GitHub release holds two builds. Each row must take its own APK.
        for (a in base) TURNIP_BUILDS[a.id]?.let { (_, filter, _) -> a.settings.put("apkFilterRegEx", filter) }
        // Own-APK emulators (paid, or from other sources): listed when their APKs are in Download/PaidAPKs/<package>/ or the app is installed.
        // Paid ones always (the Play Store has them); the rest only when installed or their APK is here.
        val own = OWN_APK_APPS.filter { (pkg, _) -> base.none { it.id == pkg } && (pkg in PLAY_PAID || pkg in com.example.sdcardautoloadforandroidsetup.data.OwnApps.ALWAYS_LISTED || paidApkDir(pkg).isDirectory || installed(pkg)) }
            .map { (pkg, name) -> ObtainiumApp(pkg, name, "", "LOCAL", JSONObject().put("about",
                if (pkg in PLAY_PAID) "Paid app: buy and install it from the Play Store; RGF Setup sets it up once it is installed"
                else if (pkg == com.example.sdcardautoloadforandroidsetup.data.OwnApps.DIGIBITPLAY && !installed(pkg) && !paidApkDir(pkg).isDirectory)
                    "Free front end, not on the Play Store: " + com.example.sdcardautoloadforandroidsetup.data.OwnApps.DIGIBIT_WHERE + ", then RGF Setup sets it up"
                else "Your own copy of the app"), JSONObject().put("id", pkg)) }
        // Build 72b item 1 (RG557: "Xemu Android" in Choose apps, Ready and the log): a list entry for an app in manifest.json
        // takes the manifest's name; the pack's (or the APK's) own name is never shown.
        // 75n: experimental PS4 / PS5 emulators: listed, never ticked by the list itself.
        val experimental = com.example.sdcardautoloadforandroidsetup.data.OwnApps.EXPERIMENTAL.filter { e -> base.none { it.id == e.pkg } && (!e.adrenoOnly || (isAdreno && android.os.Build.VERSION.SDK_INT >= 33)) }.map { e ->
            val raw = com.example.sdcardautoloadforandroidsetup.data.OwnApps.experimentalRaw(e)
            ObtainiumApp(e.pkg, e.name, "https://github.com/${e.repo}", "GitHub", org.json.JSONObject(raw.getString("additionalSettings")), raw) }
        // Duo Lite, 10 Dec: Azahar RF came twice (pack and GammaOS list), and the Apps tab crashed on scrolling to it
        // ("Key io.github.rfandango.azahar was already used"). One row per id, the first kept.
        val apps = inListOrder((listOf(downloader.obtainiumItself(), esdeApp) + links + base + experimental + own).distinctBy { it.id }).map { a ->
            com.example.sdcardautoloadforandroidsetup.data.Build72bRules.userName(a.id, a.name, manifest.apps.firstOrNull { it.packageName == pkgForId(a.id) }?.name,
                keep = a.id == ESDE_ID || a.id in TURNIP_BUILDS)?.let { a.copy(name = it) } ?: a }.onEach { a ->
            a.settings.optString("about").takeIf { it.isNotEmpty() }?.let { t ->
                com.example.sdcardautoloadforandroidsetup.data.Build72bRules.scrub(t).takeIf { it != t }?.let { a.settings.put("about", it) } } }
        val saved = prefs.getStringSet("selected", null)
        // The user's own ticks may include apps that are only installed; the list's own never do.
        // 76y74 (Fable review): a tick saved on a row the list now hides (Track Only) is dropped, so nothing hidden is set up.
        val selected = (saved ?: golden).filter { id -> apps.any { it.id == id && !com.example.sdcardautoloadforandroidsetup.data.AppSections.hidden(categoryOf(it), it.id) } }
            .filter { it != ESDE_ID || esdeFile.isFile || installed(ESDE_ID) }.filter { saved != null || isSupported(it) }.toSet()
        return PickerList(apps, golden, selected)
    }

    // ES-DE is paid, so it can't be downloaded: the user points at their own APK instead.
    private val esdeApp = ObtainiumApp(ESDE_ID, "ES-DE (paid: choose your own APK)", "", "LOCAL", JSONObject(), JSONObject())
    // 1.0.0 (StrictMode: getExternalFilesDir + mkdirs on every use, 30 main-thread reads): the folder is found once.
    private val esdeDir: File by lazy { File(app.getExternalFilesDir(null), "downloads").apply { mkdirs() } }
    private val esdeFile: File get() = File(esdeDir, "ES-DE-chosen.apk")

    private fun esdeAbout(): String =
        if (esdeFile.isFile) "Using ${prefs.getString("esdeName", "your ES-DE APK")}"
        else "Tick to choose your ES-DE APK (from the SD card, Download or anywhere)"

    /**
     * The owner's own ES-DE APK, found without asking: Download, every storage's root and its "Emulator APKs…" folders. Newest version
     * (from the file name) first; only a file whose package is org.es_de.frontend is used. Copies it like a picked file. Blocking (IO).
     */
    fun findEsdeApk(): Boolean {
        if (esdeFile.isFile) return true
        val places = mutableListOf(File("/storage/emulated/0/Download"), File("/storage/emulated/0"))
        File("/storage").listFiles()?.filter { it.isDirectory && it.name != "emulated" && it.name != "self" }?.forEach { root ->
            places += root
            places += File(root, "Download") // 76t (Odin 3 Portal, 6 Dec): the card's own Download folder was not looked in
            root.listFiles()?.filter { it.isDirectory && it.name.startsWith("Emulator APKs", true) }?.let { places += it }
        }
        File("/storage/emulated/0").listFiles()?.filter { it.isDirectory && it.name.startsWith("Emulator APKs", true) }?.let { places += it }
        fun version(n: String): List<Int> = Regex("(\\d+(?:\\.\\d+)+)(?:-(\\d+))?").find(n)?.let { m ->
            m.groupValues[1].split('.').mapNotNull { it.toIntOrNull() } + listOfNotNull(m.groupValues[2].toIntOrNull())
        } ?: emptyList()
        val cmp = Comparator<File> { a, b ->
            val x = version(a.name); val y = version(b.name)
            (0 until maxOf(x.size, y.size)).map { (x.getOrNull(it) ?: -1).compareTo(y.getOrNull(it) ?: -1) }.firstOrNull { it != 0 } ?: a.lastModified().compareTo(b.lastModified())
        }
        val found = places.distinctBy { it.absolutePath }.flatMap { p -> p.listFiles()?.filter { f ->
            f.isFile && f.name.endsWith(".apk", true) && Regex("(?i)es[-_ ]?de").containsMatchIn(f.name) } ?: emptyList() }
            .distinctBy { it.name + it.length() }.sortedWith(cmp.reversed())
        for (f in found) {
            val pkg = try { apkManager.readApkFile(f)?.packageName } catch (_: Exception) { null }
            if (pkg != ESDE_ID) continue
            return try {
                val tmp = File(esdeFile.parentFile, "ES-DE-chosen.part")
                f.inputStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
                esdeFile.delete(); tmp.renameTo(esdeFile); esdeChanged()
                prefs.edit().putString("esdeName", f.name).apply()
                addLog("ES-DE: using your own APK ${f.name} (found in ${f.parent})")
                true
            } catch (e: Exception) { addLog("ES-DE: couldn't copy ${f.name} (${e.localizedMessage})", true); false }
        }
        return false
    }

    /** Ticking ES-DE: use the owner's APK if one is found, else [ask] (the picker). */
    fun autoFindEsde(ask: () -> Unit) {
        _uiState.update { it.copy(pickerMessage = "Looking for your ES-DE APK…") }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = findEsdeApk()
            withContext(Dispatchers.Main) {
                if (ok) _uiState.update { s ->
                    s.copy(pickerMessage = "ES-DE ready: ${prefs.getString("esdeName", "your APK")}.", pickerSelected = s.pickerSelected + ESDE_ID,
                        pickerRows = s.pickerRows.map { if (it.id == ESDE_ID) it.copy(about = esdeAbout()) else it })
                } else { _uiState.update { it.copy(pickerMessage = "") }; ask() }
            }
        }
    }

    /** Called with the file the user picked for ES-DE, or null if they cancelled. */
    fun setEsdeFile(uri: android.net.Uri?) {
        if (uri == null) {
            _uiState.update { it.copy(pickerMessage = "No ES-DE file chosen, so ES-DE stays unticked.", pickerSelected = it.pickerSelected - ESDE_ID,
                frontEndsOn = (it.frontEndsOn - ESDE_ID).also { on -> prefs.edit().putStringSet("wizard_frontends", on).apply() }) }
            return
        }
        _uiState.update { it.copy(pickerMessage = "Copying your ES-DE APK…") }
        viewModelScope.launch(Dispatchers.IO) {
            val msg = try {
                val name = app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "ES-DE APK"
                val tmp = File(esdeFile.parentFile, "ES-DE-chosen.part")
                (app.contentResolver.openInputStream(uri) ?: throw IllegalStateException("couldn't open it")).use { input ->
                    tmp.outputStream().use { input.copyTo(it) }
                }
                val pkg = apkManager.readApkFile(tmp)?.packageName
                if (pkg != ESDE_ID) {
                    tmp.delete()
                    _uiState.update { it.copy(pickerSelected = it.pickerSelected - ESDE_ID) }
                    "$name isn't ES-DE (${pkg ?: "not an app file"}), so it wasn't used."
                } else {
                    esdeFile.delete(); tmp.renameTo(esdeFile); esdeChanged()
                    prefs.edit().putString("esdeName", name).apply()
                    _uiState.update { s ->
                        s.copy(pickerSelected = s.pickerSelected + ESDE_ID,
                            pickerRows = s.pickerRows.map { if (it.id == ESDE_ID) it.copy(about = esdeAbout()) else it })
                    }
                    "ES-DE ready: $name."
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(pickerSelected = it.pickerSelected - ESDE_ID) }
                "Couldn't read that file (${e.localizedMessage})."
            }
            _uiState.update { it.copy(pickerMessage = msg) }
        }
    }

    /** NetherSX2-Turnip builds (same GitHub release): id -> (picker name, APK filter, what it is for). Adreno only. */
    private val TURNIP_BUILDS = mapOf(
        "xyz.aethersx2.cturnip" to Triple("NetherSX2-Turnip Classic 3668", "Classic",
            "Older AetherSX2 base, usually faster on mid and low-power Snapdragons. Turnip GPU driver built in: Adreno (Snapdragon) only."),
        "xyz.aethersx2.tturnip" to Triple("NetherSX2-Turnip 4248", "4248",
            "Newer AetherSX2 base, better compatibility. Turnip GPU driver built in: Adreno (Snapdragon) only.")
    )

    /** This handheld has a Qualcomm Adreno GPU (Turnip builds only work there). */
    /** 76j: for an unknown handheld the Turnip gate follows the guess (the GPU read from its own name); a known one is decided as before. */
    private val isAdreno: Boolean get() = guessPlan?.turnip ?: isAdrenoHeuristic

    private val isAdrenoHeuristic: Boolean by lazy {
        val soc = if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MANUFACTURER else ""
        soc.contains("qti", true) || soc.contains("qualcomm", true) ||
            android.os.Build.HARDWARE.contains("qcom", true) || android.os.Build.BOARD.matches(Regex("(?i)(kona|lahaina|taro|kalama|pineapple|sun|msmnile|sm\\d+).*"))
    }

    private fun pickerRow(a: ObtainiumApp, golden: Set<String>, about: String? = null) = PickerRow(
        id = a.id, name = TURNIP_BUILDS[a.id]?.first ?: com.example.sdcardautoloadforandroidsetup.data.AppSystems.shownName(pkgForId(a.id), a.name),
        plays = com.example.sdcardautoloadforandroidsetup.data.AppSystems.plays(pkgForId(a.id)),
        about = about ?: TURNIP_BUILDS[a.id]?.let { if (isAdreno) it.third else it.third.substringBefore(" Turnip GPU driver") + " Its Turnip driver isn't used on this handheld's GPU." }
            ?: if (a.id == ESDE_ID) esdeAbout() else a.settings.optString("about").ifEmpty {
            if (a.id.startsWith("link:")) "Added from ${a.url}" else a.raw.optJSONArray("categories")?.optString(0) ?: ""
        },
        installed = apkManager.isPackageInstalled(a.id) ||
            (a.id == "487343354" && apkManager.isPackageInstalled("com.retroarch.aarch64")),
        onGoldenList = a.id in golden,
        supported = installable(a.id),
        section = com.example.sdcardautoloadforandroidsetup.data.AppSections.ORDER[sectionOf(a)],
        // 76y74 (Fable review): a manifest app marked installOnly (Polar and 34 more) is installed only, not set up.
        installOnly = (!isSupported(a.id) && a.id != ESDE_CUSTOM_ID) || a.id.startsWith("link:") || manifest.apps.any { it.packageName == pkgForId(a.id) && it.installOnly },
        pkg = pkgForId(a.id)
    )

    /** 76y61: five sections (AppSections). Each tile says if RGF Setup sets the app up, so an app that is only installed needs no section of its own. */
    private fun sectionOf(a: ObtainiumApp): Int {
        val own = com.example.sdcardautoloadforandroidsetup.data.OwnApps
        val pkg = pkgForId(a.id)
        val s = com.example.sdcardautoloadforandroidsetup.data.AppSections
        return s.ORDER.indexOf(s.of(categoryOf(a),
            dual = pkg in com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.SECTION_PACKAGES,
            // Beacon (75g), DigiBit Play (76x7, owner) and every launcher (76y47, owner: "any launcher ... moved to its section").
            frontEnd = a.id == own.BEACON || a.id == own.DIGIBITPLAY || DeviceInfo.FRONT_ENDS.any { it.first == a.id },
            tool = a.id == AppDownloader.OBTAINIUM_PACKAGE || a.id == "com.raofflineproxy" || a.id == "com.xgdtool.android" ||
                a.id == com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.PACKAGE || a.id.startsWith("link:")))
    }

    private fun categoryOf(a: ObtainiumApp): String = a.raw.optJSONArray("categories")?.optString(0).orEmpty()

    /** The app list's order: by section, then alphabetically by the name shown. */
    private fun inListOrder(apps: List<ObtainiumApp>): List<ObtainiumApp> =
        apps.sortedWith(compareBy<ObtainiumApp> { sectionOf(it) }.thenBy(String.CASE_INSENSITIVE_ORDER) { TURNIP_BUILDS[it.id]?.first ?: it.name })

    /**
     * Apps Golden Card actually sets up: everything in the manifest, plus Obtainium, ES-DE and links
     * the user pasted. The Emulation Pack lists RetroArch by its store id and the Turnip build of
     * NetherSX2 under the name of the older build, so those are mapped. Every other pack app is
     * greyed out: it would install but nothing would be configured.
     */
    private fun isSupported(id: String): Boolean {
        if (id == ESDE_ID || id.startsWith("link:") || id == AppDownloader.OBTAINIUM_PACKAGE) return true
        val pkg = when (id) { "487343354" -> "com.retroarch.aarch64"; else -> id }
        return manifest.apps.any { it.packageName == pkg } || bundledPackages.contains(pkg)
    }

    /** Can be downloaded and installed here, set up afterwards or not. */
    @Suppress("UNUSED_PARAMETER") private fun installable(id: String): Boolean = true

    /** [isSupported], and it runs on this handheld's GPU. */
    private fun usable(id: String): Boolean = isSupported(id)

    private val bundledPackages: Set<String> by lazy {
        try { AppManifest.parse(AppManifest.bundledText(app)).apps.map { it.packageName }.toSet() } catch (_: Exception) { emptySet() }
    }

    /**
     * Like Obtainium's "Add app": takes a pasted GitHub (or download page) link, finds the newest
     * APK there to prove it works, then adds the app to the list, ticked, and remembers the link.
     */
    fun addLink(text: String) {
        val link = text.trim()
        if (link.isEmpty()) return
        _uiState.update { it.copy(pickerMessage = "Checking $link…") }
        viewModelScope.launch(Dispatchers.IO) {
            val msg = try {
                val a = downloader.fromLink(link)
                val existing = pickerApps.firstOrNull { it.url.equals(a.url, ignoreCase = true) }
                if (existing != null) {
                    _uiState.update { it.copy(pickerSelected = it.pickerSelected + existing.id) }
                    "${existing.name} is already in the list, so it's been ticked."
                } else {
                    val r = downloader.resolve(a)
                    pickerApps = inListOrder(pickerApps + a)
                    prefs.edit().putStringSet("links", prefs.getStringSet("links", emptySet()).orEmpty() + a.url).apply()
                    val row = pickerRow(a, emptySet(), "Added from ${a.url} · newest: ${r.fileName}")
                    _uiState.update { s ->
                        s.copy(pickerRows = (s.pickerRows + row).associateBy { it.id }.let { m -> pickerApps.mapNotNull { m[it.id] } }, pickerSelected = s.pickerSelected + a.id)
                    }
                    "Added ${a.name}: found ${r.fileName}${if (r.version.isNotEmpty()) " (${r.version})" else ""}."
                }
            } catch (e: Exception) {
                "Couldn't find an APK at that link (${e.localizedMessage})."
            }
            _uiState.update { it.copy(pickerMessage = msg) }
        }
    }

    fun closePicker() {
        val s = _uiState.value
        val plan = planAtOpen
        planAtOpen = null
        if (!s.pickerLoading && !s.pickerOnly && s.pickerRows.isNotEmpty()) {
            // A list that started empty isn't the wizard's: its ticks aren't kept.
            if (plan != null) {
                val (remembered, shown) = plan
                val changed = (s.pickerSelected - shown) + (shown - s.pickerSelected)
                // Run 69 (fix 8): what the list shows is what is saved; a tick it could show but didn't is dropped.
                val listed = s.pickerRows.map { it.id }.toSet()
                prefs.edit().putStringSet("selected", com.example.sdcardautoloadforandroidsetup.data.PickerRules.saved(remembered, listed, s.pickerSelected))
                    .apply { if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.picksBecomeExact(changed)) putBoolean(PICKS_EXACT, true) }.apply()
                followPicks(changed.map(::pkgForId).toSet(), s.pickerSelected.map(::pkgForId).toSet())
            }
        }
        _uiState.update { it.copy(pickerOpen = false) }
    }

    /** Systems and front ends follow what was ticked or unticked in the list, or an unticked app would come straight back. */
    private fun followPicks(changed: Set<String>, ticked: Set<String>) = _uiState.update { s ->
        var sys = s.systemsOn
        for (g in DeviceInfo.SYSTEMS) if (g.packages.any { it in changed }) sys = if (g.packages.any { it in ticked }) sys + g.key else sys - g.key
        var fe = s.frontEndsOn
        for ((pkg, _) in DeviceInfo.FRONT_ENDS) if (pkg in changed) fe = if (pkg in ticked) fe + pkg else fe - pkg
        prefs.edit().putStringSet("wizard_systems", sys).putStringSet("wizard_frontends", fe).apply()
        s.copy(systemsOn = sys, frontEndsOn = fe)
    }

    fun togglePick(id: String) = _uiState.update {
        if (it.pickerRows.firstOrNull { r -> r.id == id }?.supported == false) return@update it
        // Build 72b item 2: an untick in Choose apps is remembered, so a system card never ticks that app again by itself.
        val un = prefs.getStringSet("unticked", emptySet()).orEmpty().toMutableSet()
        if (id in it.pickerSelected) un += id else un -= id
        prefs.edit().putStringSet("unticked", un).apply()
        it.copy(pickerSelected = if (id in it.pickerSelected) it.pickerSelected - id else it.pickerSelected + id)
    }

    /** "all", "none" or "golden" (the card's list). */
    fun pickPreset(which: String) = _uiState.update { s ->
        // Run 69 (fix 7): in the wizard's list the front ends are chosen on the Front end page, so All / None / My list
        // leave their rows as they were (a single front-end row can still be ticked or unticked by itself).
        val frontEnds = DeviceInfo.FRONT_ENDS.map { it.first }.toSet()
        val keep: (String) -> Boolean = { id -> s.pickerForPlan && pkgForId(id) in frontEnds }
        val rows = s.pickerRows.map { com.example.sdcardautoloadforandroidsetup.data.PickerRules.Row(it.id, it.supported, it.onGoldenList,
            neverAuto = it.pkg in com.example.sdcardautoloadforandroidsetup.data.PickerRules.NEVER_AUTO_TICK) }
        // 76y91 (owner, 22 Dec): "Dual screen" adds the two-screen apps and front ends to the ticks (front ends too: recommended).
        if (which == "dual") { val pk = s.pickerRows.associate { it.id to it.pkg }
            return@update s.copy(pickerSelected = com.example.sdcardautoloadforandroidsetup.data.Build76y91Rules.dualPick(rows, s.pickerSelected) { pk[it] }) }
        s.copy(pickerSelected = com.example.sdcardautoloadforandroidsetup.data.PickerRules.preset(which, rows, s.pickerSelected, keep))
    }

    /** Remembers the ticks and runs Set Up with them. */
    fun setPickerOnly(on: Boolean) { _uiState.update { it.copy(pickerOnly = on) } }

    private fun pkgForId(id: String): String = when (id) { "487343354" -> "com.retroarch.aarch64"; else -> id }

    fun confirmPicker() {
        if (_uiState.value.pickerForPlan) { closePicker(); return }
        if (!_uiState.value.canRun) {
            _uiState.update { it.copy(pickerMessage = "Finish the Access page first (all files access, and Wireless debugging or Shizuku connected).") }
            return
        }
        askRaThen(cannoliPkg in _uiState.value.pickerSelected, scope = { _uiState.value.pickerSelected }) { askOwnApksThen({ _uiState.value.pickerSelected }) { confirmPickerNow() } }
    }

    private fun confirmPickerNow() {
        val ticked = _uiState.value.pickerOnly
        // 72s (S2): a run of only the picked apps says which games (and BIOS) folder it uses first.
        if (ticked && !installOnlyRun && !raAskOff && !foldersOk) { askFoldersThen { foldersOk = true; confirmPickerNow() }; return }
        foldersOk = false
        if (ticked) addLog("Setting up only: " + _uiState.value.pickerSelected.joinToString { id -> pickerApps.firstOrNull { it.id == id }?.name ?: id })
        // 1 Jan 2027 (owner, RG 47G1: "brought me back to this tab, then this pop up came up"): the questions come up over the page
        // the button was pressed on; the Set up tab opens only now that the run starts. Cancel leaves the user where they were.
        _uiState.update { it.copy(pickerOpen = false, wizardPage = WIZARD_RUN_PAGE, tab = AppTab.SETUP) }
        startCascadeNow(if (ticked) _uiState.value.pickerSelected.map(::pkgForId).toSet() else null, redo = ticked)
    }

    /**
     * For each ticked app that isn't installed: find its newest APK, download it to this
     * handheld's internal storage, install it, then delete the APK to free the space.
     */
    /** Folders where the user may already have APKs: both Download folders, and top-level folders named for APKs. */
    private fun ownApks(): List<File> {
        val sd = _uiState.value.selectedVolume?.path
        val dirs = listOfNotNull(File("/storage/emulated/0/Download"), sd, sd?.let { File(it, "Download") }, sd?.let { File(it, "AutoSetup/apks") }) +
            sd?.listFiles().orEmpty().filter { it.isDirectory && it.name.contains("apk", ignoreCase = true) }
        return dirs.flatMap { d -> d.listFiles().orEmpty().filter { it.isFile && it.extension.equals("apk", ignoreCase = true) } }
    }

    /**
     * An APK the user already has that is the same file as [url] would give: same name (ignoring a
     * browser's " (1)" or Obtainium's "12345-" prefix), exactly the same size, and the right app inside.
     * Older versions never match, so the newest is still downloaded.
     */
    private fun findDownloaded(url: String, fileName: String, pkg: String?): File? = try {
        fun norm(n: String) = n.lowercase().replace(Regex("^\\d+-"), "").replace(Regex(" ?\\(\\d+\\)(?=\\.apk$)"), "")
        val same = if (pkg == null) emptyList() else ownApks().filter { norm(it.name) == norm(fileName) }
        val size = if (same.isEmpty()) -1L else downloader.remoteSize(url)
        if (size <= 0) null else same.firstOrNull { it.length() == size && apkManager.readApkFile(it)?.packageName == pkg }
    } catch (_: Exception) { null }

    /** "Downloading Winlator (12/40): 230 of 600 MB (38 %)": the run line (and every 100 MB a log line) of a download. */
    private fun downloadLine(label: String, done: Long, total: Long): String {
        val mb = done / (1024 * 1024)
        return if (total > 0) "Downloading $label: $mb of ${total / (1024 * 1024)} MB (${done * 100 / total} %)" else "Downloading $label: $mb MB"
    }

    private suspend fun downloadAndInstall(shizuku: Boolean) {
        step("download", StepStatus.IN_PROGRESS)
        val selected = _uiState.value.pickerSelected
        val ticked = pickerApps.filter { it.id in selected }
        // Installed and set up as usual; the run ends with a note that its Turnip driver isn't used here.
        if (!isAdreno) for (a in ticked) if (a.id in TURNIP_BUILDS)
            result(shownName(a), pkgForId(a.id), "driver", RunStatus.DONE, NO_TURNIP)
        val apps = ticked.filter { installable(it.id) }
        if (apps.isEmpty()) { step("download", StepStatus.SKIPPED, "No apps ticked"); return }

        val dir = File(app.getExternalFilesDir(null), "downloads").apply { mkdirs() }
        var got = 0; var skipped = 0; var failed = 0
        // Two downloads at once (owner, 26 Nov): the next app downloads quietly while this one downloads and installs.
        // A failed early download is simply done again the usual way.
        val ahead = HashMap<String, java.util.concurrent.FutureTask<Pair<com.example.sdcardautoloadforandroidsetup.data.ResolvedApk, File>>>()
        // Bytes so far and size of each early download (id -> [done, total]): shown while the run waits for one (owner, RG557
        // test 57: 5 silent minutes while a 600 MB Winlator came down ahead).
        val aheadBytes = java.util.concurrent.ConcurrentHashMap<String, LongArray>()
        fun fetchAhead(n: ObtainiumApp) {
            if (n.id == ESDE_ID || n.source == "LOCAL" || useOwnApks || n.id.startsWith("link:") || n.id in ahead || apkManager.isPackageInstalled(pkgForId(n.id))) return
            val t = java.util.concurrent.FutureTask {
                val res = downloader.resolve(n)
                val f = File(dir, safeFileName(n.name) + ".apk")
                val size = try { downloader.remoteSize(res.url) } catch (_: Exception) { -1L }
                val p = longArrayOf(0L, size).also { aheadBytes[n.id] = it }
                downloader.downloadWithRetry(res.url, f) { b -> checkStop(); p[0] += b }
                res to f
            }
            ahead[n.id] = t
            Thread(t, "download-ahead").apply { isDaemon = true }.start()
        }
        // Run 69 (fix 16): apps whose download failed on the network get one more go at the end of the installs.
        val netFailed = mutableListOf<ObtainiumApp>()
        var queue: List<ObtainiumApp> = apps
        var again = false
        while (true) {
        for ((i, a) in queue.withIndex()) {
            checkStop()
            val label = "${a.name} (${i + 1}/${queue.size})"
            val shown = shownName(a)
            if (again) { failed--; addLog("${a.name}: trying the download again") }
            if (apkManager.isPackageInstalled(pkgForId(a.id)) && (updateRun || staleStock(pkgForId(a.id))) && mayChange(pkgForId(a.id))) {
                try {
                    when (updateOne(a, shown, dir, shizuku)) { RunStatus.FAILED -> failed++; else -> skipped++ }
                } catch (e: RunStopped) { throw e } catch (e: Exception) {
                    failed++; noteDropped()
                    addLog("${a.name}: couldn't look for an update (${why(e)})", true)
                    result(shown, pkgForId(a.id), "update", RunStatus.FAILED, why(e))
                    if (!again && com.example.sdcardautoloadforandroidsetup.data.NetRetry.isNetwork(e)) netFailed += a // 30 Dec: Dolphin's server said HTTP 500 for a moment
                }
                continue
            }
            if (apkManager.isPackageInstalled(pkgForId(a.id))) {
                skipped++
                askPaid(pkgForId(a.id))
                if (mayChange(pkgForId(a.id))) result(shown, pkgForId(a.id), "install", RunStatus.DONE, "already installed")
                grantAllFilesNow(pkgForId(a.id), shizuku) // 75p: already there: All files access still granted and read back
                continue
            }
            // Paid apps come from the Play Store: not installed means skipped, with a note (owner, 27 Nov). Test handhelds may hold the APKs below.
            val paidDir = paidApkDir(pkgForId(a.id))
            if (pkgForId(a.id) in FROM_PLAY && !paidDir.isDirectory) {
                skipped++
                result(shown, pkgForId(a.id), "install", RunStatus.SKIPPED, "install it from the Play Store, then run Set Up again")
                addLog("${a.name}: not installed: install it from the Play Store, then run Set Up again")
                continue
            }
            // Build 71 (RUN70 M14): the reader can't always name the package of a split set on Android 12 (PPSSPP Gold: "couldn't be
            // read"). A folder named for the wanted package with a base.apk is then handed to the installer, which decides; the
            // package is checked afterwards.
            val paid = (if (paidDir.isDirectory) try { apkManager.readApkDir(paidDir) } catch (_: Exception) { null } else null)?.let { p ->
                if (p.packageName == null && File(paidDir, "base.apk").isFile) p.copy(packageName = pkgForId(a.id)).also {
                    addLog("${a.name}: its APK in Download/PaidAPKs couldn't be read here, so the installer is asked to decide")
                } else p
            }
            if (paid != null && paid.packageName == pkgForId(a.id)) {
                if (tooOldHere(paid, shown)) { skipped++; continue }
                _uiState.update { it.copy(runningLabel = "Installing $label from your own APKs") }
                val error = (try { installApk(paid, shizuku) } catch (e: Exception) { noteDropped(); why(e) })
                    ?: if (!apkManager.isPackageInstalled(pkgForId(a.id))) "the installer finished, but ${pkgForId(a.id)} isn't installed" else null
                if (error == null) {
                    got++
                    prefs.edit().putLong("gcinstall_${paid.packageName}", installTime(paid.packageName!!)).apply()
                    addLog("Installed ${a.name} from your own APKs (Download/PaidAPKs, ${paid.splitPaths.size + 1} file(s))")
                    askPaid(paid.packageName!!)
                    result(shown, paid.packageName!!, "install", RunStatus.DONE, "your own APKs")
                } else if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.lowSpace(error)) {
                    skipped++ // build 72c C16: never red
                    addLog("${a.name}: not installed: $error")
                    result(shown, paid.packageName!!, "install", RunStatus.SKIPPED, error)
                    runTodoExtra += TodoItem(shown, paid.packageName!!, com.example.sdcardautoloadforandroidsetup.data.Build72cRules.lowSpaceTodo(shown))
                } else if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.olderSdk(error) != null) {
                    // Build 72c (Rotate 72b, PPSSPP Gold): its minSdk couldn't be read before the install (split set the reader can't
                    // open), so the installer said it: too new for this handheld = skipped with a by-hand line, never red.
                    val why = com.example.sdcardautoloadforandroidsetup.data.Build72bRules.tooOld(
                        com.example.sdcardautoloadforandroidsetup.data.Build72cRules.olderSdk(error)!!, Build.VERSION.SDK_INT) ?: "needs a newer Android"
                    skipped++
                    addLog("${a.name}: not installed: $why")
                    result(shown, paid.packageName!!, "install", RunStatus.SKIPPED, why)
                    runTodoExtra += TodoItem(shown, paid.packageName!!, "This version $why. Install it by hand on a newer handheld, or use the other build of it")
                } else {
                    failed++
                    addLog("${a.name}: your own APKs didn't install ($error)", true)
                    result(shown, paid.packageName!!, "install", RunStatus.FAILED, error)
                }
                continue
            }
            // An own-APK app (no download source) whose Download/PaidAPKs copy wasn't usable: never handed to the downloader
            // (Konkr test 61: PPSSPP Gold "couldn't download or install (no protocol: )").
            if (a.source == "LOCAL" && a.id != ESDE_ID) {
                skipped++
                val why = if (paidDir.isDirectory) "its APKs in Download/PaidAPKs/${pkgForId(a.id)} couldn't be read or are another app"
                    else if (pkgForId(a.id) in FROM_PLAY) "install it from the Play Store, then run Set Up again"
                    else if (pkgForId(a.id) == com.example.sdcardautoloadforandroidsetup.data.OwnApps.DIGIBITPLAY) com.example.sdcardautoloadforandroidsetup.data.OwnApps.DIGIBIT_WHERE + ", then run Set Up again"
                    else "install it from your own APK, then run Set Up again"
                result(shown, pkgForId(a.id), "install", RunStatus.SKIPPED, why)
                addLog("${a.name}: not installed: $why")
                continue
            }
            // 76u (RP2+, Android 9): every ES-DE for Android needs Android 10 (3.4 and 3.5 both minSdk 29), and Android 9 can't even
            // read a too-new APK, so it was a red "no ES-DE APK found" with the APK right there. Now a plain skip.
            if (a.id == ESDE_ID && Build.VERSION.SDK_INT < 29) {
                skipped++
                val why = com.example.sdcardautoloadforandroidsetup.data.Build72bRules.tooOld(29, Build.VERSION.SDK_INT) ?: "needs Android 10 or newer"
                result(shown, ESDE_ID, "install", RunStatus.SKIPPED, why)
                addLog("${a.name}: not installed: $why")
                continue
            }
            if (dir.usableSpace > 2L * 1024 * 1024 * 1024) queue.getOrNull(i + 1)?.let { fetchAhead(it) }
            // 76x1 (fast mode A3, owner 7 Dec 2026): a second app ahead too (three at once), when there is room for it.
            if (dir.usableSpace > 3L * 1024 * 1024 * 1024) queue.getOrNull(i + 2)?.let { fetchAhead(it) }
            val early = ahead.remove(a.id)?.let { t ->
                // Still coming down: the run line and the log say how far (every 2 s / every 100 MB).
                var logged = 0L
                var broken = false
                while (!t.isDone && !broken) {
                    checkStop()
                    try { t.get(2, java.util.concurrent.TimeUnit.SECONDS) } catch (_: java.util.concurrent.TimeoutException) {} catch (_: Exception) { broken = true }
                    val p = aheadBytes[a.id]
                    if (p != null && !t.isDone) {
                        val line = downloadLine(label, p[0], p[1])
                        _uiState.update { it.copy(runningLabel = line) }
                        if (p[0] - logged >= 100L * 1024 * 1024) { logged = p[0]; addLog("  $line", false) }
                    }
                }
                aheadBytes.remove(a.id)
                try { t.get() } catch (_: Exception) { null }
            }
            _uiState.update { it.copy(runningLabel = "Finding newest $label") }
            var file: File? = null
            var keepFile = false // the user's own copy: never deleted
            try {
                val r = if (a.id == ESDE_ID) {
                    // The user's own copy, chosen in the list or found by itself (a copy of it; their original is untouched).
                    if (!esdeFile.isFile && !findEsdeApk()) throw IllegalStateException("no ES-DE APK found (put yours in Download or on the card)")
                    file = esdeFile
                    com.example.sdcardautoloadforandroidsetup.data.ResolvedApk(a, "", prefs.getString("esdeName", "ES-DE") ?: "ES-DE", "")
                } else if (early != null) {
                    file = early.second
                    early.first
                } else {
                    val res = downloader.resolve(a)
                    if (dir.usableSpace < 1024L * 1024 * 1024) throw IllegalStateException(com.example.sdcardautoloadforandroidsetup.data.GamesFolder.noSpace("internal storage", dir.usableSpace, 1024L * 1024 * 1024))
                    val own = if (!useOwnApks) null else findDownloaded(res.url, res.fileName, pkgForId(a.id).takeIf { !a.id.startsWith("link:") })
                    if (own != null) {
                        file = own; keepFile = true
                        addLog("${a.name}: using the copy you already have (${own.absolutePath})")
                    } else {
                        file = File(dir, safeFileName(a.name) + ".apk")
                        val total = try { downloader.remoteSize(res.url) } catch (_: Exception) { -1L }
                        var done = 0L
                        var logged = 0L
                        downloader.downloadWithRetry(res.url, file) { n ->
                            checkStop()
                            done += n
                            val line = downloadLine(label, done, total)
                            _uiState.update { it.copy(runningLabel = line) }
                            if (done - logged >= 100L * 1024 * 1024) { logged = done; addLog("  $line", false) }
                        }
                    }
                    res
                }
                val info = apkManager.readApkFile(file)
                // A pasted link's real id (its package name) is only known now; Obtainium needs it.
                if (a.id.startsWith("link:") && info?.packageName != null) a.raw.put("id", info.packageName)
                // 1.0.1 (security review H1): the download must be the app that was asked for (a pasted link has no id to check).
                // Checked first (Fable 1 Dec), so a wrong download is never reported as "already installed".
                val wanted = if (a.id.startsWith("link:")) null else pkgForId(a.id)
                if (!com.example.sdcardautoloadforandroidsetup.data.SecurityRules.installMatches(wanted, info?.packageName)) {
                    failed++
                    addLog("${a.name}: the download wasn't ${a.name} (it was ${info?.packageName}), so it wasn't installed", true)
                    result(shown, wanted ?: info?.packageName.orEmpty(), "install", RunStatus.FAILED, "the download wasn't this app, so it wasn't installed")
                    if (!keepFile) try { file.delete() } catch (_: Exception) {}
                    continue
                }
                if (info?.packageName != null && apkManager.isPackageInstalled(info.packageName)) {
                    skipped++; addLog("${a.name} is already installed")
                    grantAllFilesNow(info.packageName, shizuku) // 75p: an install-only app already there still gets All files access
                    if (mayChange(info.packageName)) result(shown, info.packageName, "install", RunStatus.DONE, "already installed")
                    continue
                }
                checkStop()
                _uiState.update { it.copy(runningLabel = "Installing $label") }
                val apkInfo = info ?: ApkInfo(fileName = file.name, filePath = file.absolutePath, appName = a.name)
                if (tooOldHere(apkInfo, shown, info?.packageName ?: pkgForId(a.id))) { skipped++; if (!keepFile) try { file.delete() } catch (_: Exception) {}; continue }
                var err = installApk(apkInfo, shizuku)
                // Wireless debugging dropped (RG557, 26 Nov): wait for it, then carry on from this app instead of losing it.
                if (err != null && err.contains("helper ended") && waitForConnection(a.name)) {
                    val pkg = info?.packageName
                    err = if (pkg != null && installed(pkg)) null else installApk(apkInfo, shizuku)
                }
                if (err == null) {
                    got++
                    // Remember that Golden Card installed it (fresh), for scripts that may only run on such installs.
                    // The package is the one in the APK; the list's id only if the APK couldn't be read.
                    (info?.packageName ?: installedPackageFor(a.id))?.takeIf { installed(it) }?.let { pkg -> prefs.edit().putLong("gcinstall_$pkg", installTime(pkg)).apply() }
                    // 75p: all-files access the moment it is installed (an only: run stops before the permissions step).
                    (info?.packageName ?: installedPackageFor(a.id))?.let { grantAllFilesNow(it, shizuku) }
                    addLog(("Installed ${a.name} ${r.version}" + com.example.sdcardautoloadforandroidsetup.data.ByHandRules.fileNote(a.name, r.fileName)).replace("  ", " "))
                    result(shown, info?.packageName ?: pkgForId(a.id), "install", RunStatus.DONE, r.version)
                    if (installOnlyRun) result(shown, info?.packageName ?: pkgForId(a.id), INSTALL_ONLY, RunStatus.DONE)
                } else if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.lowSpace(err)) {
                    // Build 72c C16 (Rotate 72d run 2, Cocoon): a too-full handheld is the user's to sort: skipped + by-hand line, never red.
                    skipped++
                    addLog("${a.name}: not installed: $err")
                    result(shown, info?.packageName ?: pkgForId(a.id), "install", RunStatus.SKIPPED, err)
                    runTodoExtra += TodoItem(shown, info?.packageName ?: pkgForId(a.id), com.example.sdcardautoloadforandroidsetup.data.Build72cRules.lowSpaceTodo(shown))
                } else {
                    val sdk = Regex("Requires newer sdk version #(\\d+)").find(err)?.groupValues?.get(1)?.toIntOrNull()
                    if (sdk == null) failed++
                    // Too new for this handheld (Gopher64 on the Konkr's Android 12): skipped, not a failure.
                    result(shown, info?.packageName ?: pkgForId(a.id), "install", if (sdk != null) RunStatus.SKIPPED else RunStatus.FAILED,
                        if (sdk != null) "needs Android ${androidVersionFor(sdk)} or newer" else err)
                    if (sdk != null) addLog("${a.name}: needs Android ${androidVersionFor(sdk)} or newer (this handheld has Android ${android.os.Build.VERSION.RELEASE}), so it was skipped", false)
                    else addLog("${a.name}: downloaded but didn't install ($err)", true)
                }
            } catch (e: RunStopped) {
                throw e
            } catch (e: Exception) {
                // A list entry that has no app at all (the emulation pack's driver repos, ES-DE Custom Systems, the pack
                // itself; Duo, 27 Nov): skipped, not a failure.
                val msg = e.message.orEmpty()
                // Never for a real app (test 62 rule): one on RGF Setup's own app list, or installed here, is a failure with its reason.
                val realApp = manifest.apps.any { it.packageName == pkgForId(a.id) } || installed(pkgForId(a.id))
                if (a.id == ESDE_CUSTOM_ID) {
                    // Owner, 27 Nov: not an app, a repo of ES-DE system files: copied into ES-DE's custom_systems after ES-DE is set up.
                    esdeCustomWanted = true
                    addLog("${a.name}: not an app; its files go into ES-DE's custom_systems folder once ES-DE is set up")
                } else if (msg.startsWith("no APK in its") && !realApp) {
                    addLog("${a.name}: not an app to install (its GitHub release has no APK), so it was skipped")
                    result(shown, pkgForId(a.id), "install", RunStatus.SKIPPED, "not an app: its release has no APK")
                } else if (e is AppDownloader.CpuTooOld) {
                    // GammaOS fork (Duo Lite, 1 Dec): ARMSX3's builds all need ARMv8.1+, the Snapdragon 665 is ARMv8.0. Not a fault.
                    skipped++
                    addLog("${a.name}: not installed: $msg")
                    result(shown, pkgForId(a.id), "install", RunStatus.SKIPPED, msg)
                } else if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.lowSpace(msg)) {
                    // Build 72c C16: too little room to download or install: skipped + by-hand line, never red.
                    skipped++
                    addLog("${a.name}: not installed: $msg")
                    result(shown, pkgForId(a.id), "install", RunStatus.SKIPPED, msg)
                    runTodoExtra += TodoItem(shown, pkgForId(a.id), com.example.sdcardautoloadforandroidsetup.data.Build72cRules.lowSpaceTodo(shown))
                } else if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.rateLimited(msg) || e is AppDownloader.RateLimited) {
                    // Build 72c (Classic + RP6 + Rotate 72b, Cocoon): GitHub's hourly limit (API and web pages both refused) is
                    // shared by every handheld on the network: never red, a "run Set Up again in an hour" line instead.
                    skipped++
                    addLog("${a.name}: not installed now: GitHub's hourly download limit was reached; run Set Up again in an hour")
                    result(shown, pkgForId(a.id), "install", RunStatus.SKIPPED, "GitHub's hourly limit reached: run Set Up again in an hour")
                    runTodoExtra += TodoItem(shown, pkgForId(a.id), com.example.sdcardautoloadforandroidsetup.data.Build72cRules.rateLimitTodo(shown))
                } else {
                    failed++
                    noteDropped()
                    addLog("${a.name}: couldn't download or install (${why(e)})", true)
                    result(shown, pkgForId(a.id), "install", RunStatus.FAILED, why(e))
                    if (!again && a.id != ESDE_ID && com.example.sdcardautoloadforandroidsetup.data.NetRetry.isNetwork(e)) netFailed += a
                }
            } finally {
                // The ES-DE copy stays until ES-DE is installed: it can't be downloaded again.
                if (!keepFile && (a.id != ESDE_ID || installed(ESDE_ID))) file?.delete()
            }
        }
        if (again || netFailed.isEmpty()) break
        // Wait up to 60 s for the network to come back, then try each of them once more.
        _uiState.update { it.copy(runningLabel = "Waiting for the network to try ${netFailed.size} download(s) again") }
        for (w in 0 until 60) { if (networkUp()) break; checkStop(); kotlinx.coroutines.delay(1_000) }
        queue = netFailed.toList()
        again = true
        }
        kotlinx.coroutines.withTimeoutOrNull(60_000) { gamesRecheck?.join() } // 29 Dec: the second look is in before any app is set up
        _uiState.update { it.copy(runningLabel = "Setting up") }
        step("download", if (failed == 0) StepStatus.COMPLETED else StepStatus.FAILED,
            "$got installed, $skipped already installed, $failed failed")

        // The ticked apps become the card's golden list. Set Up then copies it to Download/ for
        // Obtainium (manifest "files" rule), so Obtainium keeps exactly these apps updated.
        if (onlyPackages == null || !_uiState.value.pickerOnly) _uiState.value.selectedVolume?.path?.let { sd -> // "only some apps" never replaces the list
            try {
                val listFile = File(sd, "AutoSetup/obtainium/${AppManifest.OBTAINIUM_FILE_NAME}")
                backupOnce(listFile)
                listFile.parentFile?.mkdirs()
                access.writeBytes(listFile, // 75e: shell retry on a card EPERM (RP4 Pro)
                    downloader.importFileFor(AppManifest.bundledObtainiumText(app), DeviceInfo.FRONT_ENDS.map { it.first }.toSet(), apps.filter {
                        it.id != AppDownloader.OBTAINIUM_PACKAGE && it.id != ESDE_ID && !it.raw.optString("id").startsWith("link:")
                    }).toByteArray()
                )
                addLog("Saved your app list to the card (AutoSetup/obtainium/${AppManifest.OBTAINIUM_FILE_NAME})")
            } catch (e: Exception) {
                addLog("Couldn't save the app list to the card: ${e.localizedMessage}", true)
            }
        }
        cleanOldObtainiumLists() // build 72c: a run that keeps the old list (only some apps) still never leaves a broken one
    }

    /**
     * Cemu keeps its controller mapping in a file (controllerProfiles/controller0.xml). The
     * template was mapped once by hand on a Retroid (Wii U Pro Controller, standard Android
     * button codes); only the controller's id (Android's input descriptor) and name differ per
     * handheld. Never replaces a profile that's already there. Returns files written (0 or 1).
     */
    /**
     * 75t (AYANEO Pocket Air Mini 75): aPS3e and hakuX kept the old card's id (9C33-6BBD) in their config files. Any /storage/ID/ or
     * content tree ID that isn't a mounted storage is changed to the card in use, after a backup, and read back. Game data is never opened.
     */
    private fun repointStaleCards(sdRoot: File): Int {
        val rules = com.example.sdcardautoloadforandroidsetup.data.Build75tRules
        val current = rules.cardId(sdRoot.absolutePath) ?: return 0
        val mounted = try {
            getApplication<android.app.Application>().getSystemService(android.os.storage.StorageManager::class.java).storageVolumes
                .mapNotNull { it.uuid }.map { it.uppercase() }.toSet()
        } catch (_: Exception) { emptySet() }
        if (current !in mounted) return 0 // can't tell which storages are real: change nothing
        var n = 0
        for ((pkg, files) in rules.CONFIG_FILES) {
            if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) continue
            val name = nameOf(pkg)
            for (rel in files) attempt(name, pkg, "card id") {
                val f = access.resolve("Android/data/$pkg/files/$rel")
                if (!isThere(f) || access.size(f) > rules.MAX_BYTES) return@attempt
                val text = String(access.readBytes(f), Charsets.UTF_8)
                val stale = rules.staleIds(text, mounted)
                if (stale.isEmpty()) return@attempt
                backupOnce(f)
                // 76k: only where the same folder is on the card in use (a stale id with no such folder here is left alone and said so)
                val fixed = rules.repointExisting(text, mounted, current) { rel -> File(sdRoot, rel).exists() }
                if (fixed == text) { addLog("$name: $rel names a card that isn't in this handheld (${stale.sorted().joinToString()}), but its folder isn't on this card, so it was left as it is"); return@attempt }
                access.writeBytes(f, fixed.toByteArray(Charsets.UTF_8))
                val back = String(access.readBytes(f), Charsets.UTF_8)
                if (back != fixed) throw java.io.IOException("$rel didn't read back with the new card id")
                if (rules.hasContentTree(fixed) && runTodoExtra.none { it.pkg == pkg && it.text.startsWith("$name: its game folder now points") }) runTodoExtra += TodoItem(name, pkg, rules.grantTodo(name, "Roms/" + (if (pkg == "dev.eden.eden_emulator") "switch" else "games")))
                addLog(rules.line(name, rel, stale, current))
                result(name, pkg, "card id", RunStatus.DONE, rules.line(name, rel, stale, current))
                n++
            }
        }
        return n
    }

    private fun writeCemuControls(pkg: String, name: String): Int {
        if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) return 0
        val dest = access.resolve("Android/data/$pkg/files/controllerProfiles/controller0.xml")
        val pad = builtInPad()
        if (isThere(dest)) {
            // Build 71 (M6): a profile written for a device that isn't a pad now (run 70 Konkr Advance: "mtk-kpd") is written again.
            val old = try { String(access.readBytes(dest)) } catch (_: Exception) { "" }
            val mappedTo = Regex("<display_name>([^<]*)</display_name>").find(old)?.groupValues?.get(1)
            if (pad == null || !com.example.sdcardautoloadforandroidsetup.data.Controllers.isStale(mappedTo, padNames(), otherInputNames())) {
                // 31 Dec (Flip): RGF Setup's own mapping in the other button layout is turned, as for Dolphin; only the four face buttons change.
                val b = com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules
                val want = keyLayout(); val had = b.cemuLayout(old)
                if (pad == null || had == null || had == want || mappedTo?.trim() != pad.name.trim()) { result(name, pkg, "controls", RunStatus.DONE, "already there"); return 0 }
                return try {
                    ShizukuShell.run("am force-stop $pkg")
                    backupOnce(dest)
                    access.writeBytes(dest, b.cemuXml(old, want).toByteArray())
                    if (b.cemuLayout(String(access.readBytes(dest))) != want) throw java.io.IOException("controller0.xml face buttons didn't read back")
                    addLog("$name: its buttons were in the other layout, so they were turned (A=${b.keyFor(want, 'A')} B=${b.keyFor(want, 'B')} X=${b.keyFor(want, 'X')} Y=${b.keyFor(want, 'Y')}, read back)")
                    result(name, pkg, "controls", RunStatus.DONE, ""); 1
                } catch (e: Exception) {
                    noteDropped(); result(name, pkg, "controls", RunStatus.FAILED, why(e)); addLog("$name: couldn't write controls (${why(e)})", true); 0
                }
            }
            addLog("$name: its controller profile was for \"$mappedTo\", which isn't a controller here, so it is written again for ${pad.name}")
            try { backupOnce(dest) } catch (_: Exception) {}
        }
        if (pad == null) {
            addLog("$name: no controller found, so its touch buttons are used (connect a controller and run Set Up again to map one)")
            result(name, pkg, "controls", RunStatus.SKIPPED, "no built-in controller found")
            return 0
        }
        return try {
            val esc = { s: String -> s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") }
            // Test 74n (GAP_FIX_PLAN M4): the Wii U GamePad on a handheld with two screens (games that need the GamePad start, and
            // its view can go to the second screen); the template is what Cemu 0.5.2's own "Setup all inputs" wrote on the Duo.
            val guide = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults
            val two = hasTwoScreens()
            val range = guide.cemuStickRange(android.os.Build.MODEL.orEmpty())
            val xml0 = app.assets.open(guide.cemuTemplate(two)).bufferedReader().use { it.readText() }
                .replace("{{UUID}}", esc(pad.descriptor)).replace("{{NAME}}", esc(pad.name)).replace("{{STICK_RANGE}}", range)
            val bl = keyLayout(); val rules75m = com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules
            val xml = rules75m.cemuXml(xml0, bl)
            access.writeBytes(dest, xml.toByteArray())
            val back = try { String(access.readBytes(dest)) } catch (_: Exception) { "" }
            if (rules75m.cemuLayout(back) != bl) throw java.io.IOException("controller0.xml face buttons didn't read back as ${bl.label}")
            if (guide.cemuProfileType(back) != guide.cemuType(two) || back.contains("{{")) throw java.io.IOException("controller0.xml didn't read back")
            addLog("$name: set up controls for ${pad.name} (${guide.cemuType(two)}, ${bl.label}: A=${rules75m.keyFor(bl, 'A')} B=${rules75m.keyFor(bl, 'B')} X=${rules75m.keyFor(bl, 'X')} Y=${rules75m.keyFor(bl, 'Y')}${if (two && range != "1") ", stick range ${range}" else ""}; controller0.xml read back)")
            result(name, pkg, "controls", RunStatus.DONE, guide.cemuType(two))
            1
        } catch (e: Exception) {
            noteDropped()
            result(name, pkg, "controls", RunStatus.FAILED, why(e))
            addLog("$name: couldn't write controls (${why(e)})", true); 0
        }
    }

    /** The user's answer to "Does your handheld have analogue sticks?" (true/false), or null if never answered. */
    private fun userHasSticks(): Boolean? = when (prefs.getString("has_sticks", null)) { "yes" -> true; "no" -> false; else -> null }

    /**
     * True if the handheld is D-pad only (build 71, M6): the user's answer, then the model table of confirmed handhelds
     * (Controllers.MODELS: Konkr Pocket Advance and Block, RG Rotate, Retroid Pocket Classic), then the old switch, then the
     * pad's axes (unreliable: the Konkr Advance's pad lists sticks it doesn't have, so the table comes first).
     */
    private fun isDpadOnly(dev: android.view.InputDevice?): Boolean {
        val js = android.view.InputDevice.SOURCE_JOYSTICK
        val noAxes = dev != null && dev.getMotionRange(android.view.MotionEvent.AXIS_X, js) == null && dev.getMotionRange(android.view.MotionEvent.AXIS_Y, js) == null
        return com.example.sdcardautoloadforandroidsetup.data.Controllers.dpadOnly(userHasSticks(), android.os.Build.MODEL, prefs.getBoolean("dpad_only", false), noAxes, guessPlan?.dpadOnly)
    }

    /** 75m: the face-button layout: the user's saved choice, else Xbox on the Odin 2 / 3 Portal and Nintendo everywhere else. */
    private fun buttonLayout(): com.example.sdcardautoloadforandroidsetup.data.ButtonLayout =
        com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.resolve(prefs.getString(com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.PREF, null), android.os.Build.MODEL)

    /** [buttonLayout] as the keys this handheld's own pad sends (a Retroid in its Retro style sends the printed letters). */
    private fun keyLayout(): com.example.sdcardautoloadforandroidsetup.data.ButtonLayout =
        com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.keyLayout(buttonLayout(), builtInPad()?.name)

    /** The Ready page's "Button layout" choice: remembered, used by every emulator RGF Setup maps from now on. */
    fun setButtonLayout(id: String) {
        val l = com.example.sdcardautoloadforandroidsetup.data.ButtonLayout.byId(id) ?: return
        prefs.edit().putString(com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.PREF, l.id).apply()
        _uiState.update { it.copy(buttonLayout = l.id) }
    }

    /** The wizard's sticks question, answered (can be changed later on the Run card). */
    fun answerSticks(hasSticks: Boolean) = setDpadOnly(!hasSticks)

    /** "My handheld has no analog sticks": the D-pad then also drives the left stick in every emulator. */
    fun setDpadOnly(on: Boolean) {
        prefs.edit().putBoolean("dpad_only", on).apply()
        prefs.edit { putString("has_sticks", if (on) "no" else "yes") } // build 71: the switch is the answer to the sticks question
        _uiState.update { it.copy(dpadOnly = isDpadOnly(null), askSticks = false) }
    }

    /**
     * Owner's rule: every emulator that takes a custom GPU driver gets the newest Mr Purple Turnip
     * (github.com/MrPurple666/purple-turnip, "turnip_mrpurple_Tnn-toasted.adpkg.zip"). Turnip is a
     * driver for Qualcomm Adreno GPUs only, so it is skipped on other chips.
     */
    private fun prepareTurnip() {
        turnipZip = ""
        // GammaOS fork (owner, 30 Nov): GammaOS's own Turnip goes into Download for Azahar RF's driver list (and the user's choice).
        com.example.sdcardautoloadforandroidsetup.data.GammaOs.prepareTurnip(
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)).let {
            if (it.isNotEmpty()) addLog("Turnip: GammaOS's own driver ready ($it in Download)")
        }
        fun none(status: RunStatus, note: String) = com.example.sdcardautoloadforandroidsetup.data.TapScripts.TURNIP
            .filter { apkManager.isPackageInstalled(it.packageName) && mayChange(it.packageName) }
            .forEach { result(nameOf(it.packageName), it.packageName, "Turnip", status, note) }
        val vk = String(ShizukuShell.run("getprop ro.hardware.vulkan").out).trim()
        if (vk.isBlank()) noteDropped()
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.adreno = vk.contains("adreno", ignoreCase = true)
        if (!vk.contains("adreno", ignoreCase = true)) { none(RunStatus.SKIPPED, "not an Adreno GPU"); addLog("Turnip: not an Adreno GPU (${vk.ifBlank { "unknown" }}), drivers left at default"); return }
        val driver = _uiState.value.gpuDriver
        if (driver == GpuDriver.OWN) { none(RunStatus.SKIPPED, "the handheld's own driver was chosen"); addLog("Turnip: the handheld's own driver is kept"); return }
        val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
        try {
            val (tag, url) = driver.latest() ?: (if (driver == GpuDriver.PURPLE) latestTurnip() else null) ?: run {
                // No network or GitHub is busy: a copy of the same driver already in Download will do.
                val own = if (driver == GpuDriver.DUO) downloads.listFiles().orEmpty().filter { it.isFile && it.name.startsWith("Turnip-Duo", true) && it.name.endsWith(".zip", true) }.maxByOrNull { it.name.lowercase() } else null
                if (own != null) { turnipZip = own.name; addLog("Turnip: using ${own.name} from Download"); return }
                none(RunStatus.FAILED, "couldn't find the newest driver"); addLog("Turnip: couldn't find the newest release (${driver.label})", true); return }
            val name = url.substringAfterLast('/')
            val dest = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), name)
            if (!dest.isFile || dest.length() < 100_000) {
                _uiState.update { it.copy(runningLabel = "Downloading Turnip $tag") }
                val tmp = File(dest.parentFile, name + ".part")
                (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    instanceFollowRedirects = true; connectTimeout = 20_000; readTimeout = 60_000
                }.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                if (!tmp.renameTo(dest)) { tmp.copyTo(dest, true); tmp.delete() }
            }
            turnipZip = name
            addLog("Turnip: ${driver.label} $tag ready ($name in Download)")
        } catch (e: Exception) { none(RunStatus.FAILED, "driver download failed"); addLog("Turnip: download failed (${e.localizedMessage})", true) }
    }

    /** Newest purple-turnip release: (tag, zip download URL). GitHub API first, the release page if rate-limited. */
    private fun latestTurnip(): Pair<String, String>? {
        try {
            val json = (java.net.URL("https://api.github.com/repos/MrPurple666/purple-turnip/releases/latest").openConnection() as java.net.HttpURLConnection)
                .apply { setRequestProperty("Accept", "application/vnd.github+json"); connectTimeout = 15_000; readTimeout = 15_000 }
                .inputStream.bufferedReader().use { it.readText() }
            val o = org.json.JSONObject(json)
            val assets = o.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".zip")) return o.getString("tag_name") to a.getString("browser_download_url")
            }
        } catch (_: Exception) {}
        return try {
            val c = (java.net.URL("https://github.com/MrPurple666/purple-turnip/releases/latest").openConnection() as java.net.HttpURLConnection)
                .apply { instanceFollowRedirects = false; connectTimeout = 15_000 }
            val tag = c.getHeaderField("Location")?.substringAfterLast("/tag/")?.trim() ?: return null
            // Tags look like "vturnip_mrpurple_T30-toasted.adpkg"; the asset is the tag without "v" plus ".zip".
            tag to "https://github.com/MrPurple666/purple-turnip/releases/download/$tag/${tag.removePrefix("v")}.zip"
        } catch (_: Exception) { null }
    }

    /** Signs in to RetroAchievements (the user types it on the handheld). The password is never logged. */
    fun raSignIn(user: String, password: String) {
        if (_uiState.value.raBusy) return
        _uiState.update { it.copy(raBusy = true, raMessage = "Signing in…") }
        // Run 69 (fix 10): every attempt leaves a line (never the name or the password).
        addLog("RetroAchievements: signing in…")
        viewModelScope.launch(Dispatchers.IO) {
            val err = ra.signIn(user, password)
            _uiState.update { it.copy(raBusy = false, raUser = ra.login?.user,
                raMessage = err ?: "Signed in. Set Up signs every emulator in with it.") }
            if (err == null) addLog("RetroAchievements: signed in") // no name: the log is sent to others
            else {
                var why: String = err
                if (user.isNotBlank()) why = why.replace(user.trim(), "(your RetroAchievements name)", ignoreCase = true)
                if (password.isNotEmpty()) why = why.replace(password, "(password)")
                addLog("RetroAchievements: sign-in didn't work ($why)", true)
            }
        }
    }

    /** Typed RetroAchievements logins (DuckStation, ...), once per install and username. */
    private fun runRaLogins(force: Boolean = false, only: String? = null) {
        val login = ra.login ?: return
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.raCredentials = {
            ra.login?.let { l -> ra.passwordForScripts()?.let { p -> l.user to p } }
        }
        try {
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.raHardcore = ra.hardcore
            // Once per install, username and mode: changing hardcore/softcore runs them again.
            runTapScripts(com.example.sdcardautoloadforandroidsetup.data.TapScripts.RA_LOGINS.filter { only == null || it.packageName == only }, controls = false, force = force, part = "sign-in",
                marker = "ralogin_${login.user}_${if (ra.hardcore) "hard" else "soft"}_")
        } finally { com.example.sdcardautoloadforandroidsetup.data.TapScripts.raCredentials = null }
    }

    /** Hardcore or softcore for every emulator; Set Up applies it. */
    fun raSetHardcore(on: Boolean) {
        ra.hardcore = on
        _uiState.update { it.copy(raHardcore = on, raMessage = if (on) "Hardcore: no save states, cheats or slow motion. Set Up applies it to every emulator."
            else "Softcore: save states work. Set Up applies it to every emulator.") }
    }

    /**
     * The connection to Wireless debugging dropped mid-run. Waits up to 10 minutes for it to come back (Android may have
     * switched it off when Wi-Fi changed band: then it waits for the user to turn it on again), restarts the helper and
     * says true so the caller carries on where it was. False: it didn't come back.
     */
    private fun waitForConnection(what: String): Boolean {
        // GammaOS fork: GammaOS's root adb (5555) has nothing to switch back on, so no Wireless debugging question
        // (Duo Lite, 30 Nov: the helper failing made a run ask for Wireless debugging and wait 10 minutes). Reconnect, restart
        // the helper, 2 minutes at most.
        if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.openAdb || com.example.sdcardautoloadforandroidsetup.data.AdbWireless.viaGammaOs) {
            addLog("The GammaOS connection or the tap helper stopped during $what: connecting again", true)
            _uiState.update { it.copy(runningLabel = "Connecting to GammaOS again") }
            try { com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop() } catch (_: Exception) {}
            val until = System.currentTimeMillis() + 2 * 60_000L
            while (System.currentTimeMillis() < until) {
                checkStop()
                com.example.sdcardautoloadforandroidsetup.data.AdbWireless.reconnectAsync(force = true)
                Thread.sleep(5_000)
                if (ShizukuShell.isReady && startHelper() == null) { addLog("Connected to GammaOS again: carrying on with $what"); return true }
            }
            addLog("Couldn't connect to GammaOS again within 2 minutes", true)
            return false
        }
        addLog("Wireless debugging dropped during $what: waiting up to 10 minutes for it to come back", true)
        _uiState.update { it.copy(runningLabel = "Wireless debugging turned off: switch it back on in Developer options, Set Up will carry on") }
        try { com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop() } catch (_: Exception) {}
        val adb = com.example.sdcardautoloadforandroidsetup.data.AdbWireless
        var end = System.currentTimeMillis() + 10 * 60_000L
        var asked = false
        var backOn = false
        try {
            while (System.currentTimeMillis() < end) {
                checkStop()
                // Switched off (not just dropped): it won't come back by itself, so the user is asked, and the wait starts again once it's on.
                val off = try { !adb.wirelessDebuggingOn(app) } catch (_: Exception) { false }
                _uiState.update { if (it.wdOff == off) it else it.copy(wdOff = off) }
                if (off && !asked) { asked = true; addLog("Android turned Wireless debugging off: asked for it to be turned on again", true); adb.turnBackOnNote(app, true) }
                // Back on: at least 3 more minutes to connect again with the saved pairing (it took 20 s on the Konkr).
                if (!off && !backOn) { backOn = true; end = maxOf(end, System.currentTimeMillis() + 3 * 60_000L); addLog("Wireless debugging is on again: connecting") }
                if (off) backOn = false
                if (!off) adb.reconnectAsync(force = true)
                Thread.sleep(5_000)
                if (ShizukuShell.isReady && startHelper() == null) { addLog("Wireless debugging is back: carrying on with $what"); return true }
            }
        } finally { if (asked) adb.turnBackOnNote(app, false); _uiState.update { it.copy(wdOff = false) } }
        addLog("Wireless debugging didn't come back within 10 minutes", true)
        return false
    }

    /** Signs the installed emulators in to RetroAchievements without a Set Up run: for anyone who skipped it or signs in later. */
    /** Stops "Sign my emulators in" (the app on screen is closed by its script's end). */
    fun raStop() {
        RunControl.requestStop()
        // A step running inside the helper doesn't see the stop: ending the helper ends it.
        try { com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop() } catch (_: Exception) {}
    }

    fun raSignInEmulators() {
        if (_uiState.value.isRunning || _uiState.value.raBusy) return
        if (ra.login == null) { _uiState.update { it.copy(raMessage = "Sign in above first.") }; return }
        if (!ShizukuShell.isReady) { _uiState.update { it.copy(raMessage = "Connect Wireless debugging first (Set up tab, Access page).") }; return }
        _uiState.update { it.copy(raBusy = true, raMessage = "Signing your emulators in. Leave the handheld alone until this says it's finished.") }
        // In the foreground (notification with Stop), started while RGF Setup is on screen: without it Android froze the app
        // once an emulator was in front, the 60 s stall limit included (RG557, 26 Nov 22:17).
        RunService.start(app, "Signing your emulators in to RetroAchievements")
        runScope.launch {
            val msg = try {
                RunControl.reset()
                helperStarts = 0
                com.example.sdcardautoloadforandroidsetup.data.TapHelper.arm(20 * 60_000L)
                if (com.example.sdcardautoloadforandroidsetup.data.TapHelper.service == null) startHelper()?.let { throw IllegalStateException("the tap helper couldn't start ($it)") }
                addLog("RetroAchievements: signing the emulators in")
                _uiState.value.selectedVolume?.path?.let { applyRetroAchievements(it) }
                runRaLogins(force = true)
                addLog("RetroAchievements: finished signing in")
                "Finished. The Log says which emulators were signed in and which need it by hand."
            } catch (e: Exception) {
                addLog("RetroAchievements sign-in stopped: ${why(e)}", true); "Stopped: ${why(e)}"
            } finally {
                com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
                com.example.sdcardautoloadforandroidsetup.data.TapHelper.disarm()
                RunService.stop(app)
                try { bringSelfToFront() } catch (_: Exception) {}
            }
            _uiState.update { it.copy(raBusy = false, raMessage = msg) }
        }
    }

    fun raSignOut() {
        ra.signOut()
        _uiState.update { it.copy(raUser = null, raMessage = "Signed out (password and token removed from RGF Setup)") }
    }

    /**
     * Writes the RetroAchievements login (username + token, never the password) into each installed
     * emulator that takes a token in its settings, with achievements switched on (softcore).
     */
    private fun applyRetroAchievements(sdRoot: File) {
        val login = ra.login ?: return
        val hard = ra.hardcore
        val done = mutableListOf<String>()
        fun edit(pkg: String, file: File, name: String, change: (String) -> String) {
            if (!apkManager.isPackageInstalled(pkg)) return
            if (!mayChange(pkg)) return
            try {
                ShizukuShell.run("am force-stop $pkg")
                val old = backupOnce(file)?.let { String(it) } ?: ""
                val new = change(old)
                if (new.isBlank()) return // no settings file to change yet
                if (new != old) access.writeBytes(file, new.toByteArray())
                done += name
                result(name, pkg, "sign-in", RunStatus.DONE)
            } catch (e: Exception) {
                noteDropped()
                result(name, pkg, "sign-in", RunStatus.FAILED, why(e))
                addLog("RetroAchievements: couldn't set up $name (${why(e)})", true)
            }
        }
        edit("com.retroarch.aarch64", access.resolve(RetroArchSetup.CFG), "RetroArch") {
            if (it.isBlank()) it else ra.setCfgKeys(it, mapOf("cheevos_enable" to "true", "cheevos_username" to login.user,
                "cheevos_token" to login.token, "cheevos_password" to "", "cheevos_hardcore_mode_enable" to hard.toString()))
        }
        for ((p, n) in com.example.sdcardautoloadforandroidsetup.data.PackExtras.DOLPHINS) edit(p, access.resolve("Android/data/$p/files/Config/RetroAchievements.ini"), n) {
            ra.setIniKeys(it, "Achievements", mapOf("Enabled" to "True", "Username" to login.user, "ApiToken" to login.token,
                "HardcoreEnabled" to if (hard) "True" else "False"))
        }
        edit("com.flycast.emulator", access.resolve("Android/data/com.flycast.emulator/files/emu.cfg"), "Flycast") {
            ra.setIniKeys(it, "achievements", mapOf("Enabled" to "yes", "UserName" to login.user, "Token" to login.token,
                "HardcoreMode" to if (hard) "yes" else "no"))
        }
        // PPSSPP and PPSSPP Gold: each keeps a PSP folder of its own choosing (plain PPSSPP the card
        // PSP folder; on the Konkr, Gold used Roms/PSP/PSP). Every PSP/SYSTEM/ppsspp.ini on the card gets
        // the login, and the token goes in the ppsspp_retroachievements.dat file it reads (seen in its log, 23 Nov).
        val pspDirs = (listOf(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP")) + (sdRoot.listFiles().orEmpty().filter { it.isDirectory } +
            listOfNotNull(com.example.sdcardautoloadforandroidsetup.data.RomFolders.romsRoot(sdRoot.absolutePath))
                .flatMap { it.listFiles().orEmpty().filter { d -> d.isDirectory } })
            .map { File(it, "PSP") }).distinctBy { it.absolutePath.lowercase() }
            .filter { File(it, "SYSTEM/ppsspp.ini").isFile }
        // A second PSP folder is another handheld's unless PPSSPP Gold is here or it's the only one: leave it alone.
        val hasMain = pspDirs.any { it.absolutePath.equals(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP").absolutePath, ignoreCase = true) }
        for (psp in pspDirs) {
            if (hasMain && !psp.absolutePath.equals(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP").absolutePath, ignoreCase = true) && !apkManager.isPackageInstalled("org.ppsspp.ppssppgold")) continue
            val main = psp.absolutePath.equals(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP").absolutePath, ignoreCase = true)
            val pkg = if (main || !apkManager.isPackageInstalled("org.ppsspp.ppssppgold")) "org.ppsspp.ppsspp" else "org.ppsspp.ppssppgold"
            val name = if (pkg == "org.ppsspp.ppsspp") "PPSSPP" else "PPSSPP Gold"
            val before = done.size
            edit(pkg, File(psp, "SYSTEM/ppsspp.ini"), name) {
                if (it.isBlank()) it else ra.setIniKeys(it, "Achievements", mapOf("AchievementsEnable" to "True",
                    "AchievementsUserName" to login.user, "AchievementsToken" to login.token,
                    "AchievementsChallengeMode" to if (hard) "True" else "False"))
            }
            if (done.size > before) try {
                val dat = File(psp, "SYSTEM/ppsspp_retroachievements.dat")
                backupOnce(dat)
                access.writeBytes(dat, login.token.toByteArray())
            } catch (ex: Exception) { addLog("RetroAchievements: couldn't write $name's token file (${ex.localizedMessage})", true) }
        }
        // ARMSX2 1.7.x with "SD Card" keeps it in the card's Android/data/com.armsx2/files (Duo test 58: "no settings file").
        val armsx2 = File(sdRoot, "ARMSX2/PCSX2-Android.ini").takeIf { it.isFile } ?: armsx2DataIni(sdRoot)
            // Fix 14: its own folder on internal storage (Konkr).
            ?: (if (sdRoot.absolutePath != com.example.sdcardautoloadforandroidsetup.data.RomFolders.INTERNAL) armsx2DataIni(File(com.example.sdcardautoloadforandroidsetup.data.RomFolders.INTERNAL)) else null)
            ?: File(sdRoot, "ARMSX2/PCSX2-Android.ini")
        // 1.0.1 (Odin 3 Portal): ARMSX2 3.0+ is signed in on its own RetroAchievements page (TapScripts.ARMSX2_RA), not here.
        val armsx2InApp = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.armsx2SignsInInApp(installedVersion("com.armsx2"))
        val armsx2There = !armsx2InApp && (armsx2.isFile || isThere(armsx2))
        if (!armsx2InApp && !armsx2There && apkManager.isPackageInstalled("com.armsx2") && mayChange("com.armsx2")) {
            result("ARMSX2", "com.armsx2", "sign-in", RunStatus.FAILED, "it hasn't saved its settings on the card yet: open it once, then run Set Up again")
            addLog("RetroAchievements: ARMSX2 has no settings file yet, so it wasn't signed in", true)
        }
        armsx2.takeIf { armsx2There }?.let { f ->
            edit("com.armsx2", f, "ARMSX2") {
                ra.setIniKeys(it, "Achievements", mapOf("Enabled" to "true", "Username" to login.user,
                    "Token" to login.token, "ChallengeMode" to hard.toString(), "LoginTimestamp" to (System.currentTimeMillis() / 1000).toString()))
            }
        }
        if (done.isNotEmpty()) addLog("RetroAchievements: signed in (${if (hard) "hardcore" else "softcore"}) in ${done.joinToString()}")
    }

    /**
     * PPSSPP (Retro Game Corps guide): on-screen touch controls off, since the handheld has buttons.
     * Its settings live in the card PSP/SYSTEM/ppsspp.ini after its first-run script (data folder on the card).
     */
    /** Never opened, updated or set up by "Update this handheld": GameNative (Duo, owner), the owner's own Eden builds (Portal). */
    val UPDATE_NEVER = setOf("app.gamenative", "dev.eden.nx2", "dev.eden.nx2.relWithDebInfo")
    /** Never on the app list, whatever the Emulation Pack says (owner, 27 Nov: melonDS Nightly, last updated 6 months ago). */
    val NEVER_LISTED = setOf("me.magnum.melonds.nightly", "org.citron.citron_emu") // Citron Neo: its GitHub project is gone (owner, 27 Nov)
    /** Paid apps sold on the Play Store: never downloaded by RGF Setup (owner, 27 Nov). */
    val PLAY_PAID = com.example.sdcardautoloadforandroidsetup.data.OwnApps.PLAY_PAID
    /** Paid or free, only the Play Store has them (76y99zu: DuckStation). */
    val FROM_PLAY = com.example.sdcardautoloadforandroidsetup.data.OwnApps.FROM_PLAY

    /** Its Play Store page (to buy, install or reinstall it there). */
    fun openPlayStore(pkg: String) {
        val c = getApplication<android.app.Application>()
        for (u in listOf("market://details?id=$pkg", "https://play.google.com/store/apps/details?id=$pkg")) try {
            c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return
        } catch (_: Exception) {}
    }

    /** Emulators installed only from the owner's own APK (paid or other sources): package -> name shown. */
    private val OWN_APK_APPS = com.example.sdcardautoloadforandroidsetup.data.OwnApps.OWN_APK_APPS

    /** Paid emulators with "Update to default settings?" (Retro Game Corps Android Emulation Starter Guide; PAID_EMU_DEFAULTS.md). */
    // Also Dolphin for Handheld and YabaSanshiro (owner, RG557 test 57: asked for PPSSPP Gold only), installed here or by RGF Setup.
    val PAID_DEFAULTS = setOf("org.ppsspp.ppssppgold", "org.mupen64plusae.v3.fzurita.pro", "io.recompiled.redream", "org.dolphinemu.handheld",
        "org.devmiyax.yabasanshioro2.pro", "org.uoyabause.uranus.pro", "org.uoyabause.android")

    /** The name the "Update to default settings?" question shows. */
    fun paidName(pkg: String): String = when (pkg) {
        "org.ppsspp.ppssppgold" -> "PPSSPP Gold"; "io.recompiled.redream" -> "Redream"; "org.mupen64plusae.v3.fzurita.pro" -> "Mupen64Plus FZ Pro"
        "org.dolphinemu.handheld" -> "Dolphin for Handheld"; "org.devmiyax.yabasanshioro2.pro" -> "YabaSanshiro 2 Pro"; else -> "YabaSanshiro"
    }

    /** A ticked default-settings app already on the handheld (its own built-in copy, the Play Store): asked about on Results too. */
    private fun askPaid(pkg: String) {
        // Answered before Start: not asked again on Results (that card is only the fallback now).
        if (pkg in paidPreYes || pkg in paidPreNo) return
        if (pkg in PAID_DEFAULTS && mayChange(pkg)) _uiState.update { it.copy(paidAsk = (it.paidAsk + pkg).distinct()) }
    }

    fun dismissPaidAsk() = _uiState.update { it.copy(paidAsk = emptyList()) }

    /** "Update to default settings?" answered yes for [pkgs]. Never touches saves, RetroAchievements or the licence (game folders are only added to). */
    fun applyPaidDefaults(pkgs: List<String>) {
        // Review finding 22: as its own short run (busy lock, run notification with Stop, never beside "Sign my emulators in"),
        // and the tap helper is stopped and disarmed afterwards.
        if (_uiState.value.raBusy) { _uiState.update { it.copy(paidMessage = "Wait until signing in has finished, then press Yes again.") }; return }
        val asked = _uiState.value.paidAsk
        _uiState.update { it.copy(paidAsk = emptyList(), paidMessage = "Updating to default settings…") }
        val started = runExclusive("Updating to default settings") {
            try {
                val lines = pkgs.mapNotNull { pkg -> try { paidDefaults(pkg) } catch (e: Exception) { "${pkg}: couldn't (${why(e)})" } }
                lines.forEach { addLog(it) }
                _uiState.update { it.copy(paidMessage = lines.joinToString("\n")) }
            } finally {
                com.example.sdcardautoloadforandroidsetup.data.ShellTap.stop()
                com.example.sdcardautoloadforandroidsetup.data.TapHelper.disarm()
            }
        }
        if (!started) _uiState.update { it.copy(paidAsk = asked, paidMessage = "Something else is running: press Yes again when it has finished.") }
    }

    /**
     * D-pad-only handheld: PPSSPP (and Gold) get the PSP analog stick (An.Up/Down/Left/Right) on the D-pad keys too
     * (controls.ini "10-19".."10-22", added beside any binding already there), so games that need the stick work and
     * D-pad games still see the D-pad. Each PSP/SYSTEM folder's controls.ini, backed up first, app closed.
     */
    private fun ppssppDpadOnly(sdRoot: File) {
        val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
        val inis = look.ppssppInis(sdRoot, ::installed).filter { apkManager.isPackageInstalled(it.first) && mayChange(it.first) }
        for ((pkg, ini) in inis) {
            val name = if (pkg == "org.ppsspp.ppssppgold") "PPSSPP Gold" else "PPSSPP"
            ShizukuShell.run("am force-stop $pkg")
            val controls = File(ini.parentFile, "controls.ini")
            var c = backupOnce(controls)?.let { String(it) } ?: (Char(0xFEFF) + "[ControlMapping]\n")
            var changed = false
            for ((k, code) in listOf("An.Up" to 19, "An.Down" to 20, "An.Left" to 21, "An.Right" to 22)) {
                val have = look.getKey(c, "ControlMapping", k)?.trim().orEmpty()
                val bind = "10-$code"
                if (have.split(',').any { it.trim() == bind }) continue
                c = look.setKey(c, "ControlMapping", k, if (have.isEmpty()) bind else "$have,$bind")
                changed = true
            }
            if (changed) access.writeBytes(controls, c.toByteArray())
            addLog("$name: D-pad-only handheld, the PSP analog stick also works on the D-pad" + if (changed) "" else " (already set)")
            result(name, pkg, "D-pad", RunStatus.DONE, "analog stick also on the D-pad")
        }
    }

    private val REDREAM_PKG = "io.recompiled.redream"

    /**
     * Build 72c P10 part 2: Redream's Lite mode + games folder by the pad's own device (TapScripts.REDREAM_LITE), run even
     * though Redream is a by-hand app (force). A failure is softened to "by hand" (never red) and the owner's by-hand line
     * for the Lite-mode route is added; a Redream that already has its games folder is left alone.
     */
    private fun redreamLiteMode() {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        if (!installed(REDREAM_PKG) || !mayChange(REDREAM_PKG)) return
        // Build 72o (review H2/M2, owner-approved release plan): the Lite-mode screen route never passed inside RGF, and it
        // presses next to UPGRADE by a colour test: demoted to by hand for 1.0.0. Its redream.cfg write (proven) still runs.
        if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.REDREAM_LITE_DEMOTED) {
            addLog("Redream Premium: its Lite mode and games folder are by hand in this version (its settings file is written)")
            result("Redream Premium", REDREAM_PKG, "setup", RunStatus.SKIPPED, "by hand in this version: Lite mode and games folder (its settings file is written)")
            runTodoExtra += TodoItem("Redream Premium", REDREAM_PKG, taps.REDREAM_BY_HAND)
            return
        }
        runTapScripts(listOf(taps.REDREAM_LITE), controls = false, force = true, part = "setup")
        val row = _uiState.value.results.lastOrNull { it.pkg == REDREAM_PKG && it.part == "setup" }
        if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.redreamNeedsByHandLine(row?.status?.name, row?.note))
            runTodoExtra += TodoItem("Redream Premium", REDREAM_PKG, taps.REDREAM_BY_HAND)
    }

    /**
     * Build 72c P10 (PROBLEM_LOG.md P10, proven on the RP6: Redream logs "read .../redream.cfg" and keeps port0): when
     * Android/data/io.recompiled.redream/files/redream.cfg isn't there, RGF's template (assets/redream/rgf-minimal-redream.cfg:
     * every key of a real 1.2.12 file, gamedir= and profile0= empty, port0 = the controller) is written there, the files folder
     * made first, and read back. An existing file is never replaced here (paidDefaults changes only its port0, with a backup).
     * Returns the log line, or null when Redream isn't installed or may not be changed.
     */
    private fun redreamCfgIfMissing(): String? {
        val pkg = "io.recompiled.redream"
        if (!installed(pkg) || !mayChange(pkg)) return null
        val cfg = access.resolve("Android/data/$pkg/files/redream.cfg")
        if (isThere(cfg)) return null
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val template = app.assets.open(r.REDREAM_TEMPLATE).bufferedReader().use { it.readText() }
        ShizukuShell.run("am force-stop $pkg")
        access.mkdirsForApp(cfg.parentFile!!) // 72i
        access.writeBytes(cfg, template.toByteArray())
        // P10 part 2 (RP6): written by the shell it is mode 644 and Redream can't save it (gamedir, its own changes): made writable.
        ShizukuShell.run("chmod 666 ${ShizukuShell.q(cfg.absolutePath)}")
        val back = try { String(access.readBytes(cfg)) } catch (_: Exception) { "" }
        return if (r.redreamCfgOk(back)) {
            addLog("Redream: redream.cfg written before its first start (controller on port A, touch pad off; read back)")
            result("Redream Premium", pkg, "settings file", RunStatus.CHECKED, "redream.cfg written, controller on port A (read back)")
            "ok"
        } else {
            addLog("Redream: redream.cfg didn't read back after writing it", true)
            result("Redream Premium", pkg, "settings file", RunStatus.FAILED, "redream.cfg didn't read back")
            null
        }
    }

    private fun paidDefaults(pkg: String): String? {
        if (!apkManager.isPackageInstalled(pkg)) return null
        val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
        when (pkg) {
            "org.dolphinemu.handheld" -> {
                val sd = _uiState.value.selectedVolume?.path ?: return "Dolphin for Handheld: choose the card first"
                val r = writeDolphinHandheld(sd, userSaidYes = true)
                result("Dolphin for Handheld", pkg, "default settings", if (r.startsWith("ok: ")) RunStatus.DONE else RunStatus.SKIPPED, r.removePrefix("ok: "))
                return "Dolphin for Handheld: " + r.removePrefix("ok: ")
            }
            in YABA_PKGS -> {
                val sd = _uiState.value.selectedVolume?.path ?: return "${paidName(pkg)}: choose the card first"
                val (st, r) = writeYaba(sd, pkg)
                result(paidName(pkg), pkg, "default settings", st, r)
                return "${paidName(pkg)}: $r"
            }
            "org.ppsspp.ppssppgold" -> {
                val sd = _uiState.value.selectedVolume?.path ?: return "PPSSPP Gold: choose the card first"
                val inis = look.ppssppInis(sd, ::installed).filter { it.first == pkg }.map { it.second }
                if (inis.isEmpty()) return "PPSSPP Gold: open it once (its PSP folder on the card), then run this again"
                ShizukuShell.run("am force-stop $pkg")
                val short = com.example.sdcardautoloadforandroidsetup.data.MainScreen.size().let { minOf(it.width, it.height) }
                val res = (Math.round(short / 272.0).toInt()).coerceIn(1, 10)
                for (ini in inis) {
                    var t = backupOnce(ini)?.let { String(it) } ?: continue
                    for ((s, k, v) in listOf(Triple("Graphics", "FrameSkip", "0"), Triple("Graphics", "AutoFrameSkip", "False"),
                            Triple("Graphics", "SkipBufferEffects", "False"), Triple("Graphics", "InternalResolution", res.toString()),
                            Triple("Control", "ShowTouchControls", "False"), Triple("Control", "AllowMappingCombos", "True")))
                        t = look.setKey(t, s, k, v)
                    access.writeBytes(ini, t.toByteArray())
                    val controls = File(ini.parentFile, "controls.ini")
                    var c = backupOnce(controls)?.let { String(it) } ?: "\uFEFF[ControlMapping]\n"
                    // Test 74n: controls.ini starts with a byte-order mark, which hid [ControlMapping] from setKey (a second section was added).
                    c = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults.iniSet(c, "ControlMapping", "Pause", "10-106")
                    c = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults.iniSet(c, "ControlMapping", "Exit App", "10-109:10-108")
                    // Test 74n (GAP_FIX_PLAN M1): the save and load state chords too, where they have no line yet.
                    c = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults.ppssppHotkeys(c)?.text ?: c
                    access.writeBytes(controls, c.toByteArray())
                }
                result("PPSSPP Gold", pkg, "default settings", RunStatus.DONE, "frameskip off, ${res}x, touch controls off, Pause = L3, Exit = Select+Start")
                return "PPSSPP Gold: default settings (frame skip off, ${res}x resolution, buffered rendering, touch controls off, Pause = L3, Exit = Select+Start)"
            }
            "io.recompiled.redream" -> {
                val cfg = access.resolve("Android/data/$pkg/files/redream.cfg")
                // Build 72c P10: no file yet = RGF's template is written (never "open it once").
                if (!isThere(cfg)) return if (redreamCfgIfMissing() != null) "Redream: default settings (redream.cfg written, controller on port A, touch pad off)" else "Redream: couldn't write redream.cfg"
                ShizukuShell.run("am force-stop $pkg") // it rewrites redream.cfg when it closes
                val t = backupOnce(cfg)?.let { String(it) } ?: return "Redream: couldn't read redream.cfg"
                val port = Regex("(?m)^port0=.*$").find(t)?.value.orEmpty()
                if (port.contains("type:controller")) return "Redream: already on the handheld's controls (touch pad off)"
                val out = if (port.isEmpty()) t.trimEnd() + "\nport0=dev:0,desc:auto,type:controller\n" else t.replace(port, "port0=dev:0,desc:auto,type:controller")
                access.writeBytes(cfg, out.toByteArray())
                ShizukuShell.run("chmod 666 ${ShizukuShell.q(cfg.absolutePath)}") // build 72c P10: Redream must be able to save it
                result("Redream", pkg, "default settings", RunStatus.DONE, "controller on port A, touch pad off")
                return "Redream: default settings (controller on port A, touch pad off). Game folder: add it in Redream (Library > Add Directory)"
            }
            "org.mupen64plusae.v3.fzurita.pro" -> {
                // Its settings are private: set by taps (Portal dumps, 27 Nov) when the tap helper can run.
                val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
                val tap = com.example.sdcardautoloadforandroidsetup.data.TapHelper
                if (ShizukuShell.isReady && (tap.isOn || startHelper() == null)) {
                    tap.arm(10 * 60_000L)
                    val short = com.example.sdcardautoloadforandroidsetup.data.MainScreen.size().let { minOf(it.width, it.height) }
                    runTapScripts(listOf(taps.mupenDefaults(pkg, short)), controls = false, force = true, marker = "paiddef_", part = "default settings")
                    try { bringSelfToFront() } catch (_: Exception) {}
                    val set = taps.mupenSet
                    if (set.isNotEmpty()) return "Mupen64Plus FZ Pro: default settings: " + set.joinToString() +
                        if (set.size < 3) " (the rest by hand: in-game menu = slide gesture, Rendered resolution, Emulation profile = Glide64-Accurate)" else ""
                }
                result("Mupen64Plus FZ Pro", pkg, "default settings", RunStatus.NOT_CHECKED, "set by hand")
                return "Mupen64Plus FZ Pro: its settings are private to the app: set by hand: Settings > Input > Show in-game menu = When slide gesture is used; " +
                    "Settings > Display > Rendered Resolution = the highest up to your screen; Emulation profile = Glide64-Accurate"
            }
        }
        return null
    }

    /** Handhelds with two built-in screens, for the ones Android reports as having an outside second screen. */
    private val twoScreenModels = Regex("""(?i)\b(Thor|RG ?DS|Pocket DS|Pocket Duo)\b""")

    /** Two screens built in: Android says so, or the model is known. A TV or a screen share doesn't count. */
    private fun hasTwoScreens(): Boolean {
        val out = ShizukuShell.run("dumpsys display").text
        val ids = Regex("""DisplayDeviceInfo[{].*?uniqueId="([^"]+)".*type INTERNAL""").findAll(out).map { it.groupValues[1] }.toSet()
        return ids.size >= 2 || twoScreenModels.containsMatchIn(android.os.Build.MODEL.orEmpty() + " " + _uiState.value.deviceName)
    }

    /**
     * GammaOS fork (owner OK, 30 Nov): on a two-screen GammaOS handheld, the dual-screen emulators this run may change get
     * GammaOS's "Dual-Stack Display" (persist.gammaos.dualstack.pkgs), so the Control Center leaves them the bottom screen.
     * Only adds; when the list is full, a by-hand line says where to switch it on.
     */
    private fun gammaDualStack(sdRoot: File) {
        val g = com.example.sdcardautoloadforandroidsetup.data.GammaOs
        if (!g.isGammaOs || !hasTwoScreens() || !ShizukuShell.isReady) return
        for (pkg in g.DUAL_SCREEN_APPS) {
            if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) continue
            val r = g.enableDualStack(pkg)
            if ((r == "on" || r == "already on") && pkg in AZAHAR_FAMILY) try { azaharDualStackLayout(sdRoot, pkg) } catch (e: Exception) {
                addLog("${nameOf(pkg)}: two-screen layout not set (${e.message})", true) }
            when (r) {
                "on" -> { result(nameOf(pkg), pkg, "two screens", RunStatus.DONE, "Dual-Stack Display on"); addLog("${nameOf(pkg)}: GammaOS Dual-Stack Display switched on (its bottom screen shows the game)") }
                "already on" -> addLog("${nameOf(pkg)}: GammaOS Dual-Stack Display already on")
                "no room" -> { result(nameOf(pkg), pkg, "two screens", RunStatus.NOT_CHECKED, "by hand: GammaOS menu > ${nameOf(pkg)} > X Options > Dual-Stack Display > Enabled")
                    addLog("${nameOf(pkg)}: GammaOS's Dual-Stack list is full; switch it on by hand: GammaOS menu > ${nameOf(pkg)} > X Options > Dual-Stack Display > Enabled") }
                else -> { result(nameOf(pkg), pkg, "two screens", RunStatus.NOT_CHECKED, "Dual-Stack Display: $r"); addLog("${nameOf(pkg)}: Dual-Stack Display not set ($r)", true) }
            }
        }
    }

    private val AZAHAR_FAMILY = setOf("org.azahar_emu.azahar", com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_RF, com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_PLUS)

    /**
     * GammaOS fork (owner, 30 Nov: "Yes it is now correct" on the RG DS): Azahar's custom portrait layout matching GammaOS's
     * Dual-Stack split ([GammaOs.dualStackPortraitLayout]), so the 3DS bottom screen fills the bottom screen exactly. Only while
     * Azahar's portrait layout is still its default (a user's own custom layout is kept); the file is backed up first.
     */
    private fun azaharDualStackLayout(sdRoot: File, pkg: String) {
        val g = com.example.sdcardautoloadforandroidsetup.data.GammaOs
        val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
        val (top, bottom) = g.screenSizes(app) ?: return
        // Only two same-size screens (RG DS: the case seen wrong and confirmed fixed). The Duo Lite (1920x1080 over 1280x960)
        // already shows both 3DS screens right with Azahar's default layout (owner, 30 Nov), so it is left alone.
        if (top != bottom) { addLog("${nameOf(pkg)}: its default two-screen layout already fits this handheld"); return }
        val ini = look.azaharConfig(sdRoot, access) ?: return
        val cur = look.getKey(String(access.readBytes(ini)), "Layout", "portrait_layout_option").orEmpty().trim()
        if (cur.isNotEmpty() && cur != "0") { addLog("${nameOf(pkg)}: its portrait layout is already chosen, so it's left as it is"); return }
        ShizukuShell.run("am force-stop $pkg")
        val latest = backupOnce(ini)?.let { String(it) } ?: return
        var out = latest
        for ((k, v) in g.dualStackPortraitLayout(top.x, top.y, bottom.x, bottom.y)) out = look.setKey(out, "Layout", k, v.toString())
        access.writeBytes(ini, out.toByteArray())
        result(nameOf(pkg), pkg, "two screens", RunStatus.DONE, "3DS screens fitted to GammaOS's two screens")
        addLog("${nameOf(pkg)}: 3DS top and bottom screens fitted to the ${top.x}x${top.y} and ${bottom.x}x${bottom.y} screens (custom portrait layout)")
    }

    /** Set at the start of a run: GammaOS without an accessibility service (its nano mode), so screen scripts can't run. */
    @Volatile private var gammaNoScreens = false

    /** GammaOS fork (owner, 30 Nov: "set up by files only"): each app with a files recipe ([com.example.sdcardautoloadforandroidsetup.data.GammaFiles]). */
    private fun gammaFileSetups(sdRoot: File) {
        val files = com.example.sdcardautoloadforandroidsetup.data.GammaFiles
        val apk = app.applicationInfo.sourceDir
        val turnip = if (com.example.sdcardautoloadforandroidsetup.data.TapScripts.adreno && com.example.sdcardautoloadforandroidsetup.data.GammaOs.turnipZip.isNotBlank())
            File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), com.example.sdcardautoloadforandroidsetup.data.GammaOs.turnipZip) else null
        for (pkg in listOf("org.azahar_emu.azahar", com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_RF, com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_PLUS)) {
            if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) continue
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(pkg)} (files)") }
            val r = files.azahar(pkg, apk, sdRoot, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "n3ds"), turnip)
            result(nameOf(pkg), pkg, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done && r.note.contains("touch buttons off")) result(nameOf(pkg), pkg, "touch buttons", RunStatus.DONE, "off")
            else if (r.done && r.note.contains("touch buttons already off")) result(nameOf(pkg), pkg, "touch buttons", RunStatus.DONE, "already off") // Duo Lite, 2 Dec
            if (r.done) prefs.edit().putLong("tapdone_$pkg", installTime(pkg)).apply() // its "by hand" picker lines are done too
            addLog("${nameOf(pkg)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // ARMSX1 and ARMSX2 (1 Dec): their wizard's settings (games folder, BIOS, on-screen controls off), through their files.
        for ((ps1, sys) in listOf(files.ARMSX1 to "psx", files.ARMSX2 to "ps2")) if (apkManager.isPackageInstalled(ps1) && mayChange(ps1)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(ps1)} (files)") }
            val games = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, sys)
            val r = if (ps1 == files.ARMSX2) files.armsx2(apk, games) else files.armsx1(apk, games)
            result(nameOf(ps1), ps1, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done && r.note.contains("on-screen controls off")) result(nameOf(ps1), ps1, "touch buttons", RunStatus.DONE, "off (Never)")
            if (r.done) prefs.edit().putLong("tapdone_$ps1", installTime(ps1)).apply()
            addLog("${nameOf(ps1)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // Cemu (1 Dec): games folder and GammaOS's Turnip (chosen when RGF's GPU driver choice is Turnip), through settings.xml.
        val wiiu = files.CEMU
        if (apkManager.isPackageInstalled(wiiu) && mayChange(wiiu)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(wiiu)} (files)") }
            val useTurnip = com.example.sdcardautoloadforandroidsetup.data.TapScripts.adreno && _uiState.value.gpuDriver != GpuDriver.OWN
            val r = files.cemu(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "wiiu"), useTurnip)
            result(nameOf(wiiu), wiiu, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done && r.note.contains("GammaOS Turnip chosen")) result(nameOf(wiiu), wiiu, "Turnip", RunStatus.DONE, "GammaOS Turnip")
            if (r.done) prefs.edit().putLong("tapdone_$wiiu", installTime(wiiu)).apply()
            addLog("${nameOf(wiiu)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // hakuX (1 Dec): games folder and GammaOS's Turnip (chosen when RGF's GPU driver choice is Turnip), through its files.
        val xb = files.HAKUX
        if (apkManager.isPackageInstalled(xb) && mayChange(xb)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(xb)} (files)") }
            val useTurnip = com.example.sdcardautoloadforandroidsetup.data.TapScripts.adreno && _uiState.value.gpuDriver != GpuDriver.OWN
            val r = files.hakux(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "xbox"), turnip, useTurnip)
            result(nameOf(xb), xb, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done && r.note.contains("GammaOS Turnip chosen")) result(nameOf(xb), xb, "Turnip", RunStatus.DONE, "GammaOS Turnip")
            if (r.done) prefs.edit().putLong("tapdone_$xb", installTime(xb)).apply()
            addLog("${nameOf(xb)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // melonDS and WatermelonDS (1 Dec): games folder and DS BIOS folder, through their prefs.
        for (ds in listOf(files.MELONDS, files.WATERMELONDS)) if (apkManager.isPackageInstalled(ds) && mayChange(ds)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(ds)} (files)") }
            val r = files.melonds(ds, apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "nds"),
                com.example.sdcardautoloadforandroidsetup.data.BiosFolders.dir(sdRoot), ra.login, ra.hardcore)
            if ((r.done || r.waiting) && r.note.contains("RetroAchievements signed in")) {
                result(nameOf(ds), ds, "sign-in", RunStatus.DONE, "")
                ra.login?.let { l -> prefs.edit().putLong("ralogin_${l.user}_${if (ra.hardcore) "hard" else "soft"}_$ds", installTime(ds)).apply() }
            }
            result(nameOf(ds), ds, "setup", if (r.done) RunStatus.DONE else if (r.waiting) RunStatus.NOT_CHECKED else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$ds", installTime(ds)).apply()
            addLog("${nameOf(ds)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done && !r.waiting)
        }
        // X1 Box (1 Dec): its wizard's games folder (default hakuX core), through its prefs.
        val x1 = files.X1BOX
        if (apkManager.isPackageInstalled(x1) && mayChange(x1)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(x1)} (files)") }
            val r = files.x1box(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "xbox"))
            result(nameOf(x1), x1, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$x1", installTime(x1)).apply()
            addLog("${nameOf(x1)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // Xendroid (1 Dec): its games folder, a plain path in its DataStore.
        val x360 = files.XENDROID
        if (apkManager.isPackageInstalled(x360) && mayChange(x360)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(x360)} (files)") }
            val r = files.xendroid(com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "xbox360"))
            result(nameOf(x360), x360, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$x360", installTime(x360)).apply()
            addLog("${nameOf(x360)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // ES-DE (1 Dec): its data folder (the card's existing ES-DE folder, else a new one) and the games folder, in its DataStore.
        val esde = files.ESDE
        if (apkManager.isPackageInstalled(esde) && mayChange(esde)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(esde)} (files)") }
            val card = sdRoot.absolutePath
            val data = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(card) ?: com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(card, "ES-DE")
            val r = files.esde(data, com.example.sdcardautoloadforandroidsetup.data.RomFolders.frontEndRoot(card))
            result(nameOf(esde), esde, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$esde", installTime(esde)).apply()
            addLog("${nameOf(esde)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // Cannoli (1 Dec): its storage choice in its prefs, then (only with the user's yes) the shared games folder.
        val can = files.CANNOLI
        if (apkManager.isPackageInstalled(can) && mayChange(can)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(can)} (files)") }
            val r = files.cannoli(sdRoot.absolutePath, com.example.sdcardautoloadforandroidsetup.data.TapScripts.cannoliRoms)
            result(nameOf(can), can, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$can", installTime(can)).apply()
            addLog("${nameOf(can)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // RetroHrai (1 Dec): by hand on GammaOS (BY_HAND_STEPS); its artwork folder on the card is made for it (a folder is only added).
        val rh = "com.retrohrai.launcher"
        if (apkManager.isPackageInstalled(rh) && mayChange(rh) && !com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "RetroHrai").isDirectory)
            ShizukuShell.run("mkdir -p ${ShizukuShell.q(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "RetroHrai").absolutePath)}")
        // NeoStation (1 Dec): games folder, "setup completed" and the System Art Pack in its own SQLite settings file.
        val neo = files.NEOSTATION
        if (apkManager.isPackageInstalled(neo) && mayChange(neo)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(neo)} (files)") }
            val r = files.neostation(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.frontEndRoot(sdRoot.absolutePath), app.cacheDir)
            result(nameOf(neo), neo, "setup", if (r.done) RunStatus.DONE else if (r.waiting) RunStatus.NOT_CHECKED else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$neo", installTime(neo)).apply()
            addLog("${nameOf(neo)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done && !r.waiting)
        }
        // Cocoon FE (2 Dec): its own first-run pages, driven by keys and checked against the page it saves (GammaFiles.cocoon).
        val coc = files.COCOON
        if (apkManager.isPackageInstalled(coc) && mayChange(coc)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(coc)} (its first-run pages and games import)") }
            val title = try { app.getSystemService(android.os.storage.StorageManager::class.java)?.getStorageVolume(sdRoot)?.getDescription(app) } catch (_: Exception) { null } ?: "SD card"
            val r = files.cocoon(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.frontEndRoot(sdRoot.absolutePath), sdRoot, title)
            result(nameOf(coc), coc, "setup", if (r.done) RunStatus.DONE else if (r.waiting) RunStatus.NOT_CHECKED else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$coc", installTime(coc)).apply()
            addLog("${nameOf(coc)}: " + (if (r.done) "set up: " else "setup didn't finish: ") + r.note, !r.done && !r.waiting)
        }
        // Dolphin (1 Dec): the card's GameCube and Wii folders in Dolphin.ini (its other settings are written by RGF's Dolphin steps).
        val dol = files.DOLPHIN
        if (apkManager.isPackageInstalled(dol) && mayChange(dol)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(dol)} (files)") }
            val dirs = listOf("gc", "wii").mapNotNull { com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, it) }
            val r = files.dolphin(apk, dirs)
            result(nameOf(dol), dol, "setup", if (r.done) RunStatus.DONE else RunStatus.FAILED, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$dol", installTime(dol)).apply()
            addLog("${nameOf(dol)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done)
        }
        // DuckStation (1 Dec): games folder, controls, touch buttons off and RetroAchievements, all through its prefs.
        val ds = files.DUCKSTATION
        if (apkManager.isPackageInstalled(ds) && mayChange(ds)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(ds)} (files)") }
            val r = files.duckstation(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "psx"), builtInPad(), ra.login, ra.hardcore)
            result(nameOf(ds), ds, "setup", if (r.done) RunStatus.DONE else if (r.waiting) RunStatus.NOT_CHECKED else RunStatus.FAILED, r.note)
            if ((r.done || r.waiting) && r.note.contains("controls mapped")) result(nameOf(ds), ds, "controls", RunStatus.DONE, r.note.substringAfter("controls mapped to ").substringBefore(";"))
            if ((r.done || r.waiting) && r.note.contains("RetroAchievements signed in")) {
                result(nameOf(ds), ds, "sign-in", RunStatus.DONE, "")
                ra.login?.let { l -> prefs.edit().putLong("ralogin_${l.user}_${if (ra.hardcore) "hard" else "soft"}_$ds", installTime(ds)).apply() }
            }
            if ((r.done || r.waiting) && r.note.contains("touch buttons off")) result(nameOf(ds), ds, "touch buttons", RunStatus.DONE, "off")
            if (r.done) prefs.edit().putLong("tapdone_$ds", installTime(ds)).apply()
            addLog("${nameOf(ds)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done && !r.waiting)
        }
        // NetherSX2 builds (1 Dec): games folder, controls, touch buttons off, Vulkan and RetroAchievements, through their prefs.
        for (nx in files.NETHERSX2) if (apkManager.isPackageInstalled(nx) && mayChange(nx)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(nx)} (files)") }
            val r = files.nethersx2(nx, apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "ps2"), builtInPad(), ra.login, ra.hardcore)
            result(nameOf(nx), nx, "setup", if (r.done) RunStatus.DONE else if (r.waiting) RunStatus.NOT_CHECKED else RunStatus.FAILED, r.note)
            if ((r.done || r.waiting) && r.note.contains("controls mapped")) result(nameOf(nx), nx, "controls", RunStatus.DONE, r.note.substringAfter("controls mapped to ").substringBefore(";"))
            if ((r.done || r.waiting) && r.note.contains("RetroAchievements signed in")) {
                result(nameOf(nx), nx, "sign-in", RunStatus.DONE, "")
                ra.login?.let { l -> prefs.edit().putLong("ralogin_${l.user}_${if (ra.hardcore) "hard" else "soft"}_$nx", installTime(nx)).apply() }
            }
            if ((r.done || r.waiting) && r.note.contains("touch buttons off")) result(nameOf(nx), nx, "touch buttons", RunStatus.DONE, "off")
            if (r.done) prefs.edit().putLong("tapdone_$nx", installTime(nx)).apply()
            addLog("${nameOf(nx)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done && !r.waiting)
        }
        // Eden (1 Dec): games folder (deep scan), controls for players 1 and handheld, its wizard marked done.
        val eden = files.EDEN
        if (apkManager.isPackageInstalled(eden) && mayChange(eden)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(eden)} (files)") }
            val r = files.eden(apk, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "switch"), builtInPad())
            result(nameOf(eden), eden, "setup", if (r.done) RunStatus.DONE else if (r.waiting) RunStatus.NOT_CHECKED else RunStatus.FAILED, r.note)
            if ((r.done || r.waiting) && r.note.contains("controls mapped")) result(nameOf(eden), eden, "controls", RunStatus.DONE, r.note.substringAfter("controls mapped to ").substringBefore(";"))
            if (r.done) prefs.edit().putLong("tapdone_$eden", installTime(eden)).apply()
            addLog("${nameOf(eden)}: " + (if (r.done) "set up through its files: " else "files setup didn't finish: ") + r.note, !r.done && !r.waiting)
        }
        // aPS3e (1 Dec): games folder, firmware (a copy kept on the card) and its welcome pages, through its files.
        val ps3 = files.APS3E
        if (apkManager.isPackageInstalled(ps3) && mayChange(ps3)) {
            checkStop()
            _uiState.update { it.copy(runningLabel = "Setting up ${nameOf(ps3)} (files)") }
            val r = files.aps3e(apk, sdRoot, com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "ps3"))
            // Three outcomes (Fable review 1): done; waiting (no unpacked firmware yet: aPS3e asks for PS3UPDAT.PUP itself, not a
            // failure); failed (its folder, settings or firmware copy didn't work: red, with the reason).
            result(nameOf(ps3), ps3, "setup", when { r.done -> RunStatus.DONE; r.waiting -> RunStatus.NOT_CHECKED; else -> RunStatus.FAILED }, r.note)
            if (r.done) prefs.edit().putLong("tapdone_$ps3", installTime(ps3)).apply()
            addLog("${nameOf(ps3)}: " + when { r.done -> "set up through its files: "; r.waiting -> "partly set up through its files: "; else -> "files setup didn't finish: " } + r.note,
                !r.done && !r.waiting)
        }
    }

    /** 76y: how many screens Android shows (DisplayManager: no shell needed, so the app list can ask it too). */
    private fun builtInScreens(): Int = try {
        (app.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).displays.size
    } catch (_: Exception) { 1 }

    /**
     * 76y (owner, 7 Dec; crawled on the AYN Thor, maps/<package>/crawl-thor-7dec): GBA DS and Retro DS are drawn by the app
     * (nothing readable), so their games folders go in by file ([com.example.sdcardautoloadforandroidsetup.data.DualScreenApps]):
     * GBA DS/gba-ds.cfg rom_dir (+ states/prefs.cfg language_asked = 1, so its first start opens on the game list) and
     * RetroDS/retrods.cfg rom_dir / rom_dir_psx. Each app closed first, each file backed up once, then read back.
     * A folder the user already chose (one that is there) is kept.
     */
    private fun dualScreenFiles(sdRoot: File) {
        val dual = com.example.sdcardautoloadforandroidsetup.data.DualScreenApps
        val card = sdRoot.absolutePath
        fun edit(pkg: String, rel: String, change: (String?) -> com.example.sdcardautoloadforandroidsetup.data.DualScreenApps.Change): String? {
            val f = access.resolve(rel)
            val now = if (isThere(f)) String(access.readBytes(f)) else null
            val c = change(now)
            val text = c.text ?: return null.also { addLog("${nameOf(pkg)}: $rel left as it is (${c.why})") }
            ShizukuShell.run("am force-stop $pkg")
            backupOnce(f)
            access.writeBytes(f, text.toByteArray())
            if (String(access.readBytes(f)) != text) throw java.io.IOException("$rel didn't read back as written")
            addLog("${nameOf(pkg)}: $rel: ${c.why}")
            return c.why
        }
        fun exists(p: String) = try { File(p).isDirectory } catch (_: Exception) { false }
        if (installed(dual.GBA_DS) && mayChange(dual.GBA_DS)) attempt(nameOf(dual.GBA_DS), dual.GBA_DS, "setup") {
            val gba = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(card, "gba")
            if (gba == null) { result(nameOf(dual.GBA_DS), dual.GBA_DS, "setup", RunStatus.SKIPPED, "no GBA folder on the card"); return@attempt }
            val did = edit(dual.GBA_DS, dual.GBA_DS_CFG) { dual.gbaDsCfg(it, gba.absolutePath, ::exists) }
            edit(dual.GBA_DS, dual.GBA_DS_PREFS) { dual.gbaDsPrefs(it) }
            val set = dual.getKey(String(access.readBytes(access.resolve(dual.GBA_DS_CFG))), "rom_dir")
            result(nameOf(dual.GBA_DS), dual.GBA_DS, "setup", if (did != null) RunStatus.DONE else RunStatus.CHECKED, "games folder $set (gba-ds.cfg, read back)")
        }
        if (installed(dual.RETRO_DS) && mayChange(dual.RETRO_DS)) attempt(nameOf(dual.RETRO_DS), dual.RETRO_DS, "setup") {
            val snes = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(card, "snes")
            val psx = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(card, "psx")
            if (snes == null && psx == null) { result(nameOf(dual.RETRO_DS), dual.RETRO_DS, "setup", RunStatus.SKIPPED, "no SNES or PS1 folder on the card"); return@attempt }
            val did = edit(dual.RETRO_DS, dual.RETRO_DS_CFG) { dual.retroDsCfg(it, snes?.absolutePath, psx?.absolutePath, ::exists) }
            edit(dual.RETRO_DS, dual.RETRO_DS_PREFS) { dual.retroDsPrefs(it) }
            val t = String(access.readBytes(access.resolve(dual.RETRO_DS_CFG)))
            result(nameOf(dual.RETRO_DS), dual.RETRO_DS, "setup", if (did != null) RunStatus.DONE else RunStatus.CHECKED,
                "SNES ${dual.getKey(t, "rom_dir") ?: "-"}, PS1 ${dual.getKey(t, "rom_dir_psx") ?: "-"} (retrods.cfg, read back)")
        }
    }

    /** Azahar on a two-screen handheld: Landscape Screen Layout = Single Screen (owner, 24 Nov). Only if it was never set. */
    private fun azaharTwoScreens(sdRoot: File, pkg: String = "org.azahar_emu.azahar") {
        if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg) || !hasTwoScreens()) return
        val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
        val ini = look.azaharConfig(sdRoot, access) ?: return
        if (!look.getKey(String(access.readBytes(ini)), "Layout", "layout_option").isNullOrEmpty()) return
        ShizukuShell.run("am force-stop $pkg")
        // Read again now it is closed (it may have saved on the way out), and backed up first.
        val latest = backupOnce(ini)?.let { String(it) } ?: return
        if (!look.getKey(latest, "Layout", "layout_option").isNullOrEmpty()) return
        access.writeBytes(ini, look.setKey(latest, "Layout", "layout_option", "1").toByteArray())
        result(nameOf(pkg), pkg, "two screens", RunStatus.DONE, "Single Screen layout")
        addLog("${nameOf(pkg)}: two screens found, so its landscape layout is Single Screen")
    }

    /**
     * Test 74n (GAP_FIX_PLAN.md M1 to M4, [com.example.sdcardautoloadforandroidsetup.data.GuideDefaults]): PPSSPP's Select
     * hotkeys, Dolphin's Compile Shaders Before Starting, Azahar's two graphics switches and the chosen Turnip in Cemu, each
     * by file, only where never set, read back. Hotkeys only where the handheld has its own controls; Azahar from tier 2;
     * Cemu only when a Turnip zip was chosen for this run. Nothing of Eden's is touched.
     */
    private fun guideDefaults(sdRoot: File) {
        val guide = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults
        val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
        val host = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults.Host(access, { apkManager.isPackageInstalled(it) && mayChange(it) }, ::backupOnce, ::addLog,
            { pkg, part, status, note -> result(nameOf(pkg), pkg, part, status, note) }, ::nameOf)
        if (builtInPad() != null) {
            // Test 74s (owner, 2 Dec): PPSSPP Gold gets the same hotkeys, in its own PSP folder.
            val owners = guide.ppssppOwners(look.ppssppInis(sdRoot, ::installed), ::installed)
            for (pkg in listOf(guide.PPSSPP, guide.PPSSPP_GOLD)) owners[pkg]?.let { inis ->
                attempt(nameOf(pkg), pkg, guide.PART) { guide.ppsspp(host, pkg, inis) }
            }
        }
        attempt("Dolphin", guide.DOLPHIN, guide.PART) { guide.dolphin(host) }
        for (pkg in listOf("org.azahar_emu.azahar", "io.github.lime3ds.android", com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_RF, com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_PLUS))
            attempt(nameOf(pkg), pkg, guide.PART) { guide.azahar(host, pkg, look.azaharConfig(sdRoot, access), _uiState.value.tier) }
        for ((pkg, name) in guide.CEMU_FAMILY) if (turnipZip.isNotBlank()) attempt(name, pkg, guide.TURNIP) {
            guide.cemuTurnip(host, pkg, name, File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), turnipZip))
        }
    }

    /**
     * 76x (owner 7 Dec 2026, Moto G57 phone with no controller): touch buttons back ON in Eden (config.ini [Overlay]), ES-DE
     * (es_settings.xml InputTouchOverlay) and PPSSPP (ppsspp.ini ShowTouchControls), where an earlier run turned them off.
     * Each app closed first, its file backed up once, read back. RetroArch's overlay is already on (its default).
     */
    private fun touchButtonsOn(sdRoot: File) {
        val r = com.example.sdcardautoloadforandroidsetup.data.Build76xRules
        fun flip(name: String, pkg: String, file: File?, isOn: (String) -> Boolean, on: (String) -> String) {
            if (file == null || !installed(pkg) || !mayChange(pkg) || !isThere(file)) return
            val now = try { String(access.readBytes(file)) } catch (_: Exception) { return }
            if (isOn(now)) return
            ShizukuShell.run("am force-stop $pkg")
            val old = backupOnce(file)?.let { String(it) } ?: return
            val new = on(old)
            if (new != old) access.writeBytes(file, new.toByteArray())
            if (isOn(try { String(access.readBytes(file)) } catch (_: Exception) { "" })) {
                addLog("$name: touch buttons turned back on (a phone with no controller; read back)")
                result(name, pkg, "touch buttons", RunStatus.CHECKED, "touch buttons on (read back)")
            } else {
                addLog("$name: couldn't turn its touch buttons back on", true)
                result(name, pkg, "touch buttons", RunStatus.FAILED, "touch buttons on didn't read back")
            }
        }
        for ((p, n) in EDEN_FAMILY) flip(n, p, access.resolve("Android/data/$p/files/config/config.ini"), r::edenOverlayIsOn, r::edenOverlayOn)
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath)
            ?: File("/storage/emulated/0/ES-DE").takeIf { File(it, "settings/es_settings.xml").isFile }
        flip("ES-DE", ESDE_ID, esde?.let { File(it, "settings/es_settings.xml") }, r::esdeOverlayIsOn, r::esdeOverlayOn)
        flip("PPSSPP", "org.ppsspp.ppsspp", File(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP"), "SYSTEM/ppsspp.ini"), r::ppssppTouchIsOn, r::ppssppTouchOn)
    }

    /** Dolphin's touch buttons off (Dolphin.ini [Android] ShowInputOverlay), where the handheld has its own controls. Only if never set. */
    private fun dolphinTouchButtonsOff(pkg: String, name: String) {
        if (pkg == DOLPHIN) dolphinOverlayByHand = false
        if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg) || builtInPad() == null) return
        try {
            val ini = access.resolve("Android/data/$pkg/files/Config/Dolphin.ini")
            if (!isThere(ini)) return
            val text = try { String(access.readBytes(ini)) } catch (e: Exception) {
                if (!isLocked(e)) throw e
                // Item 8 (owner, 27 Nov): a handheld's own copy (RG557) keeps Dolphin.ini private, and its touch overlay can only
                // be switched off inside a game (no such setting outside one: maps/dumps/dolphin-rg557). A by-hand line, not a failure.
                if (pkg == DOLPHIN) dolphinOverlayByHand = true
                result(name, pkg, "touch buttons", RunStatus.NOT_CHECKED, "by hand: " + DOLPHIN_OVERLAY_HAND)
                addLog("$name: its touch controls are left to you (this handheld's own copy keeps its settings private): $DOLPHIN_OVERLAY_HAND")
                return
            }
            val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
            // Build 72 (BUILD72_SPEC 10; maps/org.dolphinemu.dolphinemu/DOLPHIN_CRAWL_2609b_rp6.md): the usage statistics question
            // answered No by file too ([Analytics] Enabled = False, PermissionAsked = True).
            fun unset(t: String) = listOf(Triple("Android", "ShowInputOverlay", "False"), // 76x7: GFXBackend is per chip now (GraphicsApi)
                Triple("Analytics", "Enabled", "False"), Triple("Analytics", "PermissionAsked", "True"),
                com.example.sdcardautoloadforandroidsetup.data.GuideDefaults.DOLPHIN_SAVE_STATES) // test 74n (GAP_FIX_PLAN M2): save states on, where never set
                .filter { look.getKey(t, it.first, it.second) == null }
            // Build 72b item 12: said in the log, so a run that changes nothing still shows the file was read.
            if (unset(text).isEmpty()) { addLog("$name: Dolphin.ini already has these settings (read back)"); return }
            ShizukuShell.run("am force-stop $pkg")
            // Read again now it is closed (it may have saved on the way out), and backed up first.
            val latest = backupOnce(ini)?.let { String(it) } ?: return
            val todo = unset(latest)
            if (todo.isEmpty()) return
            var out = latest
            for ((s, k, v) in todo) out = look.setKey(out, s, k, v)
            access.writeBytes(ini, out.toByteArray())
            if (todo.any { it.second == "ShowInputOverlay" }) addLog("$name: on-screen touch controls turned off (the handheld's buttons are mapped)")
            val back = try { String(access.readBytes(ini)) } catch (_: Exception) { "" }
            if (todo.all { look.getKey(back, it.first, it.second) == it.third }) addLog("$name: Dolphin.ini " + todo.joinToString { "[" + it.first + "] " + it.second + " = " + it.third } + " (read back)")
            else addLog("$name: Dolphin.ini didn't read back as written", true)
        } catch (e: Exception) {
            noteDropped()
            result(name, pkg, "touch buttons", RunStatus.FAILED, why(e))
            addLog("$name: couldn't turn off its touch controls (${why(e)})", true)
        }
    }

    /**
     * Build 72c (owner; OVERLAY_AUDIT.md "Overlay defaults read on handhelds": Eden ON on the Duo): Eden's touch overlay off in
     * Android/data/dev.eden.eden_emulator/files/config/config.ini [Overlay] show_input_overlay=false (and its \default partner
     * false), Eden closed first, backed up once, read back. Left alone when Eden has no config.ini yet.
     */
    private fun edenOverlayOff(pkg: String, name: String) {
        if (!installed(pkg) || !mayChange(pkg)) return
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val ini = access.resolve("Android/data/$pkg/files/config/config.ini")
        if (!isThere(ini)) { addLog("$name: touch overlay not changed (it has no config.ini yet: open it once, then run Set Up again)"); result(name, pkg, "touch buttons", RunStatus.SKIPPED, "no config.ini yet"); return }
        ShizukuShell.run("am force-stop $pkg") // it writes config.ini when it closes
        val old = backupOnce(ini)?.let { String(it) } ?: run { result(name, pkg, "touch buttons", RunStatus.NOT_CHECKED, "config.ini couldn't be read"); return }
        val new = r.edenOverlayOff(old)
        if (new != old) access.writeBytes(ini, new.toByteArray())
        val back = try { String(access.readBytes(ini)) } catch (_: Exception) { "" }
        if (r.edenOverlayIsOff(back)) {
            addLog("$name: touch overlay off (config.ini [Overlay] show_input_overlay=false, read back)")
            result(name, pkg, "touch buttons", RunStatus.CHECKED, "touch overlay off (read back)")
        } else {
            addLog("$name: show_input_overlay=false didn't read back in config.ini", true)
            result(name, pkg, "touch buttons", RunStatus.FAILED, "show_input_overlay=false didn't read back")
        }
    }

    /**
     * Build 72c (OVERLAY_AUDIT.md: ES-DE InputTouchOverlay = true in a fresh es_settings.xml): ES-DE/settings/es_settings.xml
     * `<bool name="InputTouchOverlay" value="false" />`, ES-DE closed first (it writes the file when it quits), backed up once, read back.
     */
    private fun esdeOverlayOff(sdRoot: File) {
        if (!installed(ESDE_ID) || !mayChange(ESDE_ID)) return
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val esde = com.example.sdcardautoloadforandroidsetup.data.TapScripts.esdeDataDir(sdRoot.absolutePath)
            ?: File("/storage/emulated/0/ES-DE").takeIf { File(it, "settings/es_settings.xml").isFile }
        val xml = esde?.let { File(it, "settings/es_settings.xml") }
        if (xml == null || !xml.isFile) { addLog("ES-DE: touch overlay not changed (its settings file isn't there yet)"); result("ES-DE", ESDE_ID, "touch buttons", RunStatus.SKIPPED, "es_settings.xml isn't there yet"); return }
        ShizukuShell.run("am force-stop $ESDE_ID")
        val old = backupOnce(xml)?.let { String(it) } ?: return
        val new = r.esdeOverlayOff(old)
        if (new != old) access.writeBytes(xml, new.toByteArray()) // 75e: shell retry on a card EPERM (RP4 Pro)
        if (r.esdeOverlayIsOff(try { String(access.readBytes(xml)) } catch (_: Exception) { "" })) {
            addLog("ES-DE: touch overlay off (es_settings.xml InputTouchOverlay false, read back)")
            result("ES-DE", ESDE_ID, "touch buttons", RunStatus.CHECKED, "touch overlay off (read back)")
        } else {
            addLog("ES-DE: InputTouchOverlay false didn't read back", true)
            result("ES-DE", ESDE_ID, "touch buttons", RunStatus.FAILED, "InputTouchOverlay false didn't read back")
        }
    }

    /**
     * Build 72c route #3 (AUTOMATION_QUEUE.md "Pegasus", file route proven on the Rotate): rgf.metadata.pegasus.txt in Pegasus'
     * metafiles folder (data/PegasusMeta): one collection per system with games (the folder map's folders, names as on disk) and
     * the start command of the emulator RGF set up for it this run (else RetroArch with a core RGF installs). chmod 666, read
     * back; then Pegasus is opened once and its lastrun.log must say it found the file; every start command must resolve to its
     * emulator (cmd package resolve-activity). Nothing is pressed in Pegasus and nothing is written in the games folders.
     */
    /** 72s (Odin 3: Xendroid's native crash came from one ISO in Roms/Xbox360): what to do, under To do by hand. */
    /**
     * Test 75h (Thor 75e): a crash that is the emulator's own bug is said plainly (not a red ERROR) and gets a To do line.
     * ARMSX3: its native crash as its firmware compile finished (read from its ARMSX3.old.log). Xendroid: its stack overflow
     * while reading a game file (the file named from its own logcat). Returns the log line and the To do text, or null.
     */
    /** 76e: apps whose step ended after a crash on both opens (a plain note, not an error). */
    private val crashedTwice: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun knownOwnCrash(pkg: String, crash: String): Pair<String, String>? = try {
        val b = com.example.sdcardautoloadforandroidsetup.data.Build75hRules
        when (pkg) {
            "com.armsx3" -> {
                // 23 Dec (Classic, ARMSX3 1.9.8): no ARMSX3.old.log any more; the crashed session is ARMSX3.log.
                val d = "/sdcard/Android/data/com.armsx3/files/cache"
                val tail = String(ShizukuShell.run("if [ -f $d/ARMSX3.old.log ]; then tail -n 80 $d/ARMSX3.old.log; else tail -n 80 $d/ARMSX3.log; fi").out)
                if (b.armsx3CrashAfterCompile(tail)) b.ARMSX3_OWN_CRASH_LINE + " ($crash)" to b.ARMSX3_OWN_CRASH_TODO else null
            }
            "xendroid.compose" -> {
                val file = b.xendroidCrashFile(String(ShizukuShell.run("cat /sdcard/Android/data/xendroid.compose/files/compose/logs/logcat-current.txt").out))
                b.xendroidCrashLine(file) + " ($crash)" to b.xendroidCrashTodo(file)
            }
            else -> null
        }
    } catch (_: Exception) { null }

    /** Test 75h: To do lines a script left for Set Up (iiSU sent to the background) join the run's list. */
    private fun drainScriptTodos() {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        val items = synchronized(taps.pendingTodos) { taps.pendingTodos.toList().also { taps.pendingTodos.clear() } }
        items.forEach { (p, t) -> if (runTodoExtra.none { it.pkg == p && it.text == t }) runTodoExtra += TodoItem(nameOf(p), p, t) }
    }

    private fun xendroidCrashTodo(pkg: String) {
        if (pkg != "xendroid.compose" || runTodoExtra.any { it.pkg == pkg && it.text == com.example.sdcardautoloadforandroidsetup.data.Build72cRules.XENDROID_CRASH_LINE }) return
        runTodoExtra += TodoItem("Xendroid", pkg, com.example.sdcardautoloadforandroidsetup.data.Build72cRules.XENDROID_CRASH_LINE)
    }

    private fun pegasusMeta(sdRoot: File) {
        val pm = com.example.sdcardautoloadforandroidsetup.data.PegasusMeta
        if (!installed(pm.PKG) || !mayChange(pm.PKG)) return
        val card = sdRoot.absolutePath
        val failed = _uiState.value.results.filter { it.status == RunStatus.FAILED && it.part != "install" }.map { it.pkg }.toSet()
        val usable = { pkg: String -> installed(pkg) && pkg !in failed }
        val systems = com.example.sdcardautoloadforandroidsetup.data.CoreRules.systemsWithGames(card)
        val cores = if (installed(RetroArchSetup.PACKAGE)) com.example.sdcardautoloadforandroidsetup.data.CoreRules.coresFor(systems).toSet() else emptySet()
        // Build 72c Pegasus-72f: a start command is written only for an installed emulator whose component resolves (compared as
        // components: resolve-activity --brief prints "pkg/.Activity"); else the RetroArch core line; else the system is left out.
        val resolved = HashMap<String, Boolean>()
        fun resolves(comp: String) = resolved.getOrPut(comp) {
            String(ShizukuShell.run("cmd package resolve-activity --brief --user 0 -n ${ShizukuShell.q(comp)}").out).lines()
                .any { com.example.sdcardautoloadforandroidsetup.data.Build72cRules.sameComponent(it, comp) }
        }
        val dropped = mutableSetOf<String>()
        val cols = systems.sorted().mapNotNull { s ->
            val dir = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(card, s) ?: return@mapNotNull null
            var l = pm.launchFor(s, { pkg -> usable(pkg) && pkg !in dropped }, cores)
            while (l != null && !resolves(l.component)) {
                addLog("Pegasus: ${l.label}'s start command didn't resolve on this handheld, so it isn't used for ${pm.NAMES[s] ?: s}")
                dropped += l.pkg
                l = pm.launchFor(s, { pkg -> usable(pkg) && pkg !in dropped }, cores)
            }
            if (l == null) { addLog("Pegasus: ${pm.NAMES[s] ?: s} not listed (no emulator here)"); return@mapNotNull null }
            com.example.sdcardautoloadforandroidsetup.data.PegasusMeta.Collection(s, dir.absolutePath, l)
        }
        if (cols.isEmpty()) { result("Pegasus", pm.PKG, "setup", RunStatus.SKIPPED, "no system with games has an emulator set up yet"); return }
        val text = pm.file(cols)
        val file = access.resolve("${pm.DIR}/metafiles/${pm.FILE}")
        access.mkdirsForApp(file.parentFile!!) // 72i
        // Pegasus-72f: folders the shell makes are 2770 shell:ext_data_rw, which Pegasus (its own uid, no ext_data_rw) can't open:
        // 2777 on pegasus-frontend and metafiles (proven: it then reads the file and writes lastrun.log with the shell-readable group).
        ShizukuShell.run("chmod 2777 ${ShizukuShell.q(file.parentFile!!.parentFile!!.absolutePath)} ${ShizukuShell.q(file.parentFile!!.absolutePath)}")
        if (isThere(file)) backupOnce(file)
        access.writeBytes(file, text.toByteArray())
        ShizukuShell.run("chmod 666 ${ShizukuShell.q(file.absolutePath)}")
        if ((try { String(access.readBytes(file)) } catch (_: Exception) { "" }) != text) {
            addLog("Pegasus: ${pm.FILE} didn't read back", true); result("Pegasus", pm.PKG, "setup", RunStatus.FAILED, "${pm.FILE} didn't read back"); return
        }
        val bad = emptyList<String>() // every start command written resolves (checked above); none is ever a red line
        // Pegasus reads the file at every start: opened once, its lastrun.log read, then closed (nothing pressed).
        val log = access.resolve("${pm.DIR}/lastrun.log")
        val before = try { String(access.readBytes(log)) } catch (_: Exception) { "" }
        ShizukuShell.run("monkey -p ${pm.PKG} -c android.intent.category.LAUNCHER 1")
        var read = false; var complaint: String? = null
        val end = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < end && !RunControl.stopRequested) {
            Thread.sleep(2_000)
            val now = try { String(access.readBytes(log)) } catch (_: Exception) { "" }
            if (now != before && pm.readByPegasus(now)) { read = true; complaint = pm.complaint(now); break }
        }
        ShizukuShell.run("am force-stop ${pm.PKG}")
        try { bringSelfToFront() } catch (_: Exception) {}
        val r72 = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        // 72q (Pegasus-launch, RP6: every launch failed with a SecurityException: {file.documenturi} needs Pegasus to hold a
        // folder grant for exactly each collection folder): its row says what is listed, never that games start; each folder
        // Pegasus doesn't hold yet goes under To do by hand with Pegasus' own route.
        val held = PostChecks.treeGrantsOf(pm.PKG)
        val missing = r72.pegasusMissingGrants(cols.map { it.dir }, held)
        val line = pm.resultLine(cols) + if (missing.isEmpty() && held != null) "; Pegasus has access to every collection folder" else ""
        if (missing.isNotEmpty()) {
            addLog("Pegasus: its games start only once it has access to each games folder (${missing.size} of ${cols.size} not yet): see To do by hand")
            runTodoExtra += TodoItem("Pegasus", pm.PKG, r72.pegasusGrantLine(missing.map { java.io.File(it).name }))
        }
        when {
            read && complaint == null && bad.isEmpty() -> { addLog("$line; Pegasus read ${pm.FILE} (lastrun.log)"); result("Pegasus", pm.PKG, "setup", RunStatus.CHECKED, line) }
            complaint != null -> { addLog("Pegasus: it warned about ${pm.FILE}: $complaint", true); result("Pegasus", pm.PKG, "setup", RunStatus.FAILED, "it warned about ${pm.FILE}") }
            else -> { addLog("$line; " + (if (!read) "its lastrun.log didn't show it reading the file in 30 s" else "${bad.size} start command(s) didn't resolve")); result("Pegasus", pm.PKG, "setup", RunStatus.NOT_CHECKED, line) }
        }
    }

    /**
     * Citra MMJ (citra-emu/config/config-mmj.ini; keys read from the app and tried on the Retroid Pocket Duo, 25 Nov):
     * its games folder (its own picker can land on /storage, which makes it search everything), no touch buttons, and
     * on a two-screen handheld the 3DS top screen on the top display. Only what was never set.
     */
    private fun citraSettings(sdRoot: File) {
        val pkg = "org.citra.emu"
        if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) return
        try {
            val ini = access.resolve("citra-emu/config/config-mmj.ini")
            // GammaOS fork (1 Dec): a fresh Citra makes config-mmj.ini only when a folder is added in its own browser (which can't
            // be pressed on GammaOS), so once it has opened (its config folder exists) an empty one is made for the keys below.
            // Only on GammaOS (elsewhere its own browser makes the file), and with Citra closed (Fable review 2 L11).
            if (gammaNoScreens && !isThere(ini) && isThere(access.resolve("citra-emu/config"))) {
                ShizukuShell.run("am force-stop $pkg")
                access.writeBytes(ini, "[Core]\n".toByteArray())
            }
            if (!isThere(ini)) return
            val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
            val games = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "n3ds")
            ShizukuShell.run("am force-stop $pkg")
            val old = backupOnce(ini)?.let { String(it) } ?: return
            var out = old
            val did = mutableListOf<String>()
            val now = look.getKey(out, "Core", "game_storage_path").orEmpty().trim(';').trimEnd('/')
            if (games != null && now in setOf("", "/storage", "/")) { out = look.setKey(out, "Core", "game_storage_path", games.absolutePath + ";"); did += "games folder" }
            if (builtInPad() != null && look.getKey(out, "Controls", "input_overlay_hide") == null) { out = look.setKey(out, "Controls", "input_overlay_hide", "True"); did += "touch buttons off" }
            if (hasTwoScreens() && look.getKey(out, "Layout", "landscape_swap_screen") == null) { out = look.setKey(out, "Layout", "landscape_swap_screen", "True"); did += "top screen on the top display" }
            if (did.isNotEmpty()) access.writeBytes(ini, out.toByteArray())
            // GammaOS fork (RG DS check, 1 Dec): MMJ's library scans only folders it holds a persisted Android folder grant
            // for (game_storage_path alone gave an empty list), so the folder in its settings is handed over too (root).
            val dir = look.getKey(out, "Core", "game_storage_path").orEmpty().split(';').map { it.trim().trimEnd('/') }.firstOrNull { it.startsWith("/storage/") }
            // Fable review (10 Dec): asked only on GammaOS, so other handhelds run no extra command here.
            val launcher = if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs) com.example.sdcardautoloadforandroidsetup.data.GammaFiles.launcher(pkg) else null
            if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs && dir != null && File(dir).isDirectory && launcher != null) {
                val f = File(dir)
                val root = com.example.sdcardautoloadforandroidsetup.data.GammaFiles.storageRoot(f)
                val uri = com.example.sdcardautoloadforandroidsetup.data.RootGrant.treeUri(
                    com.example.sdcardautoloadforandroidsetup.data.RootGrant.volumeId(root), f.absolutePath.removePrefix(root.absolutePath))
                if (!com.example.sdcardautoloadforandroidsetup.data.GammaFiles.grantedTo(pkg, uri)) {
                    val err = com.example.sdcardautoloadforandroidsetup.data.RootGrant.grant(app.applicationInfo.sourceDir, pkg, launcher, uri)
                    ShizukuShell.run("am force-stop $pkg")
                    if (err == null) did += "games folder access" else addLog("Citra (MMJ): couldn't hand it its games folder ($err)", true)
                }
            }
            // RG DS check (1 Dec): in its legacy-storage mode MMJ's refresh rescans only its own folders and the folders of games
            // already in citra-emu/gamelist.bin (a gzip of three lines; line 1 = game paths, each ending in ";"). With an empty
            // list it never finds the card's games, so the folder's games go in line 1; its other two lines are kept.
            if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs && dir != null && File(dir).isDirectory) {
                val listFile = access.resolve("citra-emu/gamelist.bin")
                val lines = (if (isThere(listFile)) try {
                    java.util.zip.GZIPInputStream(java.io.ByteArrayInputStream(access.readBytes(listFile))).readBytes().toString(Charsets.UTF_8)
                } catch (_: Exception) { null } else "")?.split("\n")
                val games = File(dir).listFiles().orEmpty().filter { it.isFile && it.extension.lowercase() in setOf("3ds", "cci", "cxi", "3dsx") }
                    .sortedBy { it.name.lowercase() }
                if (lines != null && lines.first().isBlank() && games.isNotEmpty()) {
                    val text = games.joinToString("") { it.absolutePath + ";" } + "\n" + lines.getOrElse(1) { "" } + "\n" + lines.getOrElse(2) { "" }
                    val gz = java.io.ByteArrayOutputStream().also { o -> java.util.zip.GZIPOutputStream(o).use { it.write(text.toByteArray()) } }.toByteArray()
                    ShizukuShell.run("am force-stop $pkg")
                    access.writeBytes(listFile, gz)
                    did += "game list (${games.size})"
                }
            }
            if (did.isEmpty()) return
            result("Citra (MMJ)", pkg, "settings", RunStatus.DONE, did.joinToString())
            addLog("Citra (MMJ): ${did.joinToString()}")
        } catch (e: Exception) {
            noteDropped()
            result("Citra (MMJ)", pkg, "settings", RunStatus.FAILED, why(e))
            addLog("Citra (MMJ): couldn't change its settings (${why(e)})", true)
        }
    }

    /** PPSSPP: the card's PSP games as its games folder (CurrentDirectory), touch buttons off. */
    private fun ppssppTouchControlsOff(sdRoot: File) {
        val ini = File(com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "PSP"), "SYSTEM/ppsspp.ini")
        if (!ini.isFile || !apkManager.isPackageInstalled("org.ppsspp.ppsspp") || !mayChange("org.ppsspp.ppsspp")) return
        try {
            val text = ini.readText()
            val touch = Regex("(?m)^ShowTouchControls = True")
            val noDir = Regex("(?m)^CurrentDirectory =[ \\t]*$")
            val games = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "psp")
            // 76x (Moto G57 phone): touch controls off only on a handheld with its own controls.
            val ownControls = hasOwnControls()
            fun wants(t: String) = (ownControls && touch.containsMatchIn(t)) || (games != null && noDir.containsMatchIn(t))
            if (!wants(text)) return
            ShizukuShell.run("am force-stop org.ppsspp.ppsspp")
            val latest = (backupOnce(ini)?.let { String(it) } ?: return).replace("\r\n", "\n")
            var out = latest
            if (ownControls && touch.containsMatchIn(out)) {
                out = out.replace(touch, "ShowTouchControls = False")
                addLog("PPSSPP: on-screen touch controls turned off (the handheld's buttons are mapped)")
            }
            if (games != null && noDir.containsMatchIn(out)) {
                out = noDir.replace(out) { "CurrentDirectory = " + games.absolutePath }
                addLog("PPSSPP: games folder set to ${games.absolutePath}")
                result("PPSSPP", "org.ppsspp.ppsspp", "games folder", RunStatus.DONE)
            }
            ini.writeText(out)
        } catch (e: Exception) {
            noteDropped()
            result("PPSSPP", "org.ppsspp.ppsspp", "touch buttons", RunStatus.FAILED, why(e))
            addLog("PPSSPP: couldn't change its settings (${why(e)})", true)
        }
    }



    /**
     * YabaSanshiro (any build; owner, 27 Nov): its game list animates without end, so nothing on it can be read or pressed reliably.
     * By file: the games folder (saturn, else ss, the fuller one; "saturn" made if neither) and the card's Saturn BIOS copied into
     * its own bios folder (Android/data/<pkg>/files/yabause/bios, made by its first start). Its choices (Bios file, games folder in
     * its Add tab, resolution) are private settings: one "set by hand" line names them.
     */
    private fun writeYaba(sdRoot: File, pkg: String): Pair<RunStatus, String> {
        try { com.example.sdcardautoloadforandroidsetup.data.RomFolders.ensureFor(pkg, sdRoot.absolutePath) } catch (_: Exception) {}
        val games = com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "saturn")
        val dir = access.resolve("Android/data/$pkg/files/yabause/bios")
        if (!isThere(dir)) return RunStatus.SKIPPED to com.example.sdcardautoloadforandroidsetup.data.Build72cRules.YABA_FIRST_OPEN // 72q: says the Play licence step too
        val biosRoot = com.example.sdcardautoloadforandroidsetup.data.BiosFolders.dir(sdRoot) // build 71 (M1)
        val bios = biosRoot?.walkTopDown()?.maxDepth(2)?.filter { it.isFile && YABA_BIOS.matches(it.name) }?.toList().orEmpty()
        var copied = 0
        for (f in bios) {
            val dest = File(dir, f.name)
            if (isThere(dest)) continue
            try { access.copyFrom(f, dest); copied++ } catch (e: Exception) { noteDropped(); addLog("YabaSanshiro: couldn't copy ${f.name} (${why(e)})", true) }
        }
        val have = bios.joinToString { it.name }.ifEmpty { "none found in the card's bios folder" }
        val where = games?.absolutePath?.removePrefix(sdRoot.absolutePath)?.trimStart('/') ?: "Roms/saturn"
        return RunStatus.DONE to "Saturn BIOS: $have${if (copied > 0) " ($copied copied)" else ""}; next, Set Up chooses the BIOS in its Settings and adds the games folder $where in its Add tab" // 76y15: both done by its script now
    }

    /**
     * Dolphin for Handheld (org.dolphinemu.handheld 1.2.1, MMJR2-based, project ended: one fixed setup; owner, 27 Nov). Plain files in
     * its user folder DolphinForHandheld/Config (shared storage, it has all-files access): games folders gc + wii in Dolphin.ini
     * [General] ISOPath0.., usage statistics question answered No ([Analytics]), and the built-in pad bound to GameCube pad 1 the
     * old Dolphin-Android way (its dex: [Android] InputA_0 … = "Device '<descriptor>'-Button <code>" / "-Axis <n>±"), same layout
     * as our Dolphin template: A B X Y, Z = R1, L/R = L2/R2 (+ analog triggers), main stick = left stick (D-pad on D-pad-only
     * handhelds), C-stick = right stick. No custom GPU driver in this build, so no Turnip. Needs its first start (makes Config).
     */
    /** [userSaidYes]: "Update to default settings?" answered yes (its bindings are then set even if it has some already). */
    private fun writeDolphinHandheld(sdRoot: File, userSaidYes: Boolean, pkg: String = DOLPHIN_HANDHELD, folder: String = "DolphinForHandheld", appName: String = "Dolphin for Handheld"): String {
        val ini = access.resolve("$folder/Config/Dolphin.ini")
        // Portal and Konkr (test 61): never opened yet, so no settings folder. It is opened once here (all-files access
        // granted first, as its first page asks for it), given up to 40 s to make its folder, then closed.
        var fresh = false
        // 29 Dec (Thor, Dolphin MMJR2): its settings folder can outlive a reinstall, so the storage permission is given every time, not only
        // with a new folder. Without it the app shows Android's question and no games.
        if (pkg != DOLPHIN_HANDHELD) {
            for (perm in listOf("READ", "WRITE")) ShizukuShell.run("pm grant ${ShizukuShell.q(pkg)} android.permission.${perm}_EXTERNAL_STORAGE")
            if (app.packageManager.checkPermission(Manifest.permission.READ_EXTERNAL_STORAGE, pkg) != PackageManager.PERMISSION_GRANTED)
                return "couldn't give it the storage permission: open it and tap Allow, then run Set Up again"
        }
        if (!isThere(ini)) {
            val p = ShizukuShell.q(pkg)
            ShizukuShell.run("appops set $p MANAGE_EXTERNAL_STORAGE allow")
            ShizukuShell.run("pm grant $p android.permission.READ_EXTERNAL_STORAGE")
            ShizukuShell.run("pm grant $p android.permission.WRITE_EXTERNAL_STORAGE")
            val launcher = com.example.sdcardautoloadforandroidsetup.data.TapScripts.launcherOf(pkg)
            val r = if (launcher != null) com.example.sdcardautoloadforandroidsetup.data.MainScreen.start("-n ${ShizukuShell.q(launcher)}")
                else ShizukuShell.run("monkey -p $p -c android.intent.category.LAUNCHER 1")
            if (!r.ok) return "couldn't open it once to make its settings folder (${r.err.trim().take(80)})"
            addLog("$appName: opened it once so it makes its settings folder")
            val until = System.currentTimeMillis() + 40_000
            while (!isThere(ini) && System.currentTimeMillis() < until) Thread.sleep(1_500)
            if (!isThere(ini)) Thread.sleep(3_000) // its folder may come first, the file a moment later
            com.example.sdcardautoloadforandroidsetup.data.MainScreen.input("keyevent 3")
            Thread.sleep(1_500)
            ShizukuShell.run("am force-stop $p")
            prefs.edit().putLong("launched_$pkg", installTime(pkg)).apply()
            if (!isThere(ini)) {
                // The folder is there but Dolphin writes Dolphin.ini only when it saves: a new one holding just these keys
                // is what it reads (everything else stays at its defaults).
                if (!isThere(ini.parentFile!!)) return "opened it once, but its settings folder ($folder/Config) still isn't there: open it yourself, then run Set Up again"
                fresh = true
            }
        }
        ShizukuShell.run("am force-stop $pkg")
        var t = if (fresh) "" else backupOnce(ini)?.let { String(it) } ?: return "couldn't read its Dolphin.ini"
        val look = com.example.sdcardautoloadforandroidsetup.data.StandaloneLook
        try { com.example.sdcardautoloadforandroidsetup.data.RomFolders.ensureFor(pkg, sdRoot.absolutePath) } catch (_: Exception) {}
        val dirs = listOfNotNull(com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "gc"), com.example.sdcardautoloadforandroidsetup.data.RomFolders.find(sdRoot.absolutePath, "wii")).distinct()
        // Review finding 8: the user's own game folders are kept; the card's gc/wii folders that are missing are added.
        val had = (look.getKey(t, "General", "ISOPaths")?.trim()?.toIntOrNull() ?: 0).coerceIn(0, 64)
        val paths = (0 until had).mapNotNull { look.getKey(t, "General", "ISOPath$it")?.trim()?.takeIf { p -> p.isNotEmpty() } }.toMutableList()
        // 72p (Flip 2 proof, maps/org.dolphinemu.handheld/proof-1.2.1-flip2b: ISOPath0 = content://…tree/primary%3AROMs%2Fgc and
        // ISOPath1 = /storage/emulated/0/ROMs/gc listed the GameCube game twice): a content:// tree folder and the same folder as a
        // plain path are one folder; the plain path is kept, the list renumbered (old extra keys removed) and read back.
        val r72 = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val merged = r72.dolphinIsoPaths(paths, dirs.map { it.absolutePath })
        val added = merged.filter { d -> paths.none { r72.sameFolder(it, d) } }
        t = r72.dropIniKeys(t, "General", Regex("^ISOPath\\d+$"))
        t = look.setKey(t, "General", "ISOPaths", merged.size.toString())
        merged.forEachIndexed { i, d -> t = look.setKey(t, "General", "ISOPath$i", d) }
        t = look.setKey(t, "General", "RecursiveISOPaths", "True")
        t = look.setKey(t, "Analytics", "PermissionAsked", "True")
        t = look.setKey(t, "Analytics", "Enabled", "False")
        val pad = builtInPad()
        var controls = "no built-in controller found, controls left as they are"
        val mapped = !look.getKey(t, "Android", "InputA_0").isNullOrBlank()
        // 75m: RGF Setup's own mapping in the other button layout is mapped again; the user's own face buttons are kept.
        val bl75 = keyLayout(); val rules75 = com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules
        val hadLayout = rules75.dolphinHandheldLayout(listOf("InputA_0", "InputB_0", "InputX_0", "InputY_0").map { look.getKey(t, "Android", it) })
        val turn = mapped && hadLayout != null && hadLayout != bl75
        if (mapped && !userSaidYes && !turn) controls = "its controls were already mapped, so they were left as they are"
        else if (pad != null) {
            val dev = "Device '${pad.descriptor}'"
            fun b(code: Int) = "$dev-Button $code"
            fun ax(n: Int, plus: Boolean) = "$dev-Axis $n${if (plus) "+" else "-"}"
            val hat = pad.getMotionRange(android.view.MotionEvent.AXIS_HAT_X) != null
            val up = if (hat) ax(16, false) else b(19); val down = if (hat) ax(16, true) else b(20)
            val left = if (hat) ax(15, false) else b(21); val right = if (hat) ax(15, true) else b(22)
            val dpadOnly = isDpadOnly(pad)
            val binds = linkedMapOf(
                "InputA_0" to b(rules75.keyFor(bl75, 'A')), "InputB_0" to b(rules75.keyFor(bl75, 'B')), "InputX_0" to b(rules75.keyFor(bl75, 'X')), "InputY_0" to b(rules75.keyFor(bl75, 'Y')), "InputZ_0" to b(103),
                "InputStart_0" to b(108), "InputL_0" to b(104), "InputR_0" to b(105),
                "InputLAnalog_0" to ax(17, true), "InputRAnalog_0" to ax(18, true),
                "DPadUp_0" to up, "DPadDown_0" to down, "DPadLeft_0" to left, "DPadRight_0" to right,
                "MainUp_0" to if (dpadOnly) up else ax(1, false), "MainDown_0" to if (dpadOnly) down else ax(1, true),
                "MainLeft_0" to if (dpadOnly) left else ax(0, false), "MainRight_0" to if (dpadOnly) right else ax(0, true),
                "CStickUp_0" to ax(14, false), "CStickDown_0" to ax(14, true), "CStickLeft_0" to ax(11, false), "CStickRight_0" to ax(11, true))
            for ((k, v) in binds) t = look.setKey(t, "Android", k, v)
            controls = "GameCube pad 1 mapped to ${pad.name}" + ", ${bl75.label} face buttons" + if (dpadOnly) " (D-pad also drives the main stick)" else ""
        }
        access.writeBytes(ini, t.toByteArray())
        // 72p: read back: each games folder once, as written.
        val back = try { String(access.readBytes(ini)) } catch (_: Exception) { "" }
        val backPaths = (0 until (look.getKey(back, "General", "ISOPaths")?.trim()?.toIntOrNull() ?: 0)).mapNotNull { look.getKey(back, "General", "ISOPath$it")?.trim() }
        if (backPaths != merged) return "its Dolphin.ini didn't read back as written (games folders: ${backPaths.joinToString().ifEmpty { "none" }})"
        val dropped = paths.size + added.size - merged.size
        val games = if (dirs.isEmpty()) "no gc or wii folder on the card" else if (added.isEmpty()) "games folders already listed" else "games folders added: " + added.joinToString { File(it).name }
        return "ok: $games" + (if (dropped > 0) " ($dropped duplicate games folder entry removed, read back)" else "") + "; $controls; usage statistics off"
    }

    /**
     * Dolphin (GameCube + Wii): its "Default" on Android binds nothing for a handheld's built-in
     * pad, so the bindings files are written (verified on the Flip 2: Dolphin lists the pad's inputs
     * as `Button A`…`Button R3`, `Start`, `Select`, `Up`… and Android axes as `Axis N±`: X 0, Y 1,
     * Z 11, RZ 14, HAT 15/16, GAS 22 (R2), BRAKE 23 (L2)).
     * GameCube: labels match (A=A, B=B, X=X, Y=Y), Z=R1, L/R=L2/R2 (digital + analog), main stick =
     * left stick, C-stick = right stick, D-pad, Start.
     * Wii: Wii Remote + Nunchuk: A=A, B=R2, 1=X, 2=Y, -=Select, +=Start, Home=R3, pointer = right
     * stick, shake = B; Nunchuk C=L1, Z=L2, stick = left stick, shake = R1.
     * Only written while a file has no button bindings yet (a user's own mapping is kept).
     */
    private fun writeDolphinControls(pkg: String, name: String): Int {
        if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) return 0
        val pad = builtInPad() ?: run {
            result(name, pkg, "controls", RunStatus.SKIPPED, "no built-in controller found")
            addLog("$name: no controller found, so its touch buttons are used (connect a controller and run Set Up again to map one)"); return 0
        }
        var written = 0
        var problem = ""
        var lockedGc = false
        var lockedWii = false
        ShizukuShell.run("am force-stop $pkg")
        // D-pad-only handhelds get maps where the D-pad also drives the main / Nunchuk stick.
        val dpad = isDpadOnly(pad)
        if (dpad) addLog("$name: no analog sticks on ${pad.name}, so the D-pad also drives the main stick")
        val gcAsset = if (dpad) "controls/dolphin_gcpad_dpad.ini" else "controls/dolphin_gcpad.ini"
        for ((asset, file, section) in listOf(
            Triple(gcAsset, "GCPadNew.ini", "GCPad1"),
            Triple(if (dpad) "controls/dolphin_wiimote_dpad.ini" else "controls/dolphin_wiimote.ini", "WiimoteNew.ini", "Wiimote1"))) {
            try {
                val dest = access.resolve("Android/data/$pkg/files/Config/$file")
                val old = if (isThere(dest)) String(access.readBytes(dest)) else ""
                val oldSection = old.substringAfter("[$section]", "").substringBefore("\n[")
                // Build 71 (M6): a file written for a device that isn't a pad now (run 70 Konkr Advance: "mtk-kpd") is written again.
                val mappedTo = Regex("(?m)^Device\\s*=\\s*Android/\\d+/(.+)$").find(oldSection)?.groupValues?.get(1)?.trim()
                val stale = com.example.sdcardautoloadforandroidsetup.data.Controllers.isStale(mappedTo, padNames(), otherInputNames())
                if (stale) addLog("$name: $file was mapped to \"$mappedTo\", which isn't a controller here, so it is mapped again to ${pad.name}")
                // 75m: a mapping RGF Setup wrote in the other button layout is mapped again; the user's own face buttons are kept.
                val bl = keyLayout(); val had = com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.dolphinSectionLayout(oldSection)
                val turn = had != null && had != bl
                if (!stale && !turn && Regex("(?m)^Buttons/A\\s*=\\s*\\S").containsMatchIn(oldSection)) continue // already mapped
                if (!stale && turn) addLog("$name: $file has the ${had!!.label} face buttons, so it is mapped again for ${bl.label}")
                // Dolphin's own name for the pad if it has picked one, else Android/1/<name> (0 is the device sensors).
                val device = Regex("(?m)^Device\\s*=\\s*(Android/\\d+/.+)$").find(oldSection)?.groupValues?.get(1)?.trim()
                    ?.takeIf { it.endsWith(pad.name) } ?: "Android/1/${pad.name}"
                val text = app.assets.open(asset).bufferedReader().use { it.readText() }.replace("{{DEVICE}}", device)
                    .let { com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.dolphinIni(it, bl) }
                backupOnce(dest)
                access.writeBytes(dest, text.toByteArray())
                written++
            } catch (e: Exception) {
                // A handheld's own copy (RG557: Anbernic's Dolphin) keeps its files private: GameCube by taps below, Wii as it is.
                if (isLocked(e)) { if (file == "GCPadNew.ini") lockedGc = true else lockedWii = true; continue }
                noteDropped()
                problem = why(e)
                addLog("$name: couldn't write $file (${why(e)})", true)
            }
        }
        if (lockedWii) addLog("$name: Wii Remote 1 left as this handheld set it (its own copy keeps its settings private; the RG557's is an emulated Wii Remote with a Nunchuk)")
        if (lockedGc && problem.isEmpty() && pkg == DOLPHIN) {
            // Item 8 (owner, 27 Nov): read its GameCube Controller 1 page, change only the rows that differ from the template.
            val tpl = try { app.assets.open(gcAsset).bufferedReader().use { it.readText() } } catch (_: Exception) { "" }
            val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
            val tap = com.example.sdcardautoloadforandroidsetup.data.TapHelper
            if (ShizukuShell.isReady && (tap.isOn || startHelper() == null)) {
                tap.arm(10 * 60_000L)
                addLog("$name: this handheld's own copy keeps its controller files private, so its GameCube Controller 1 page is compared by taps")
                runTapScripts(listOf(taps.dolphinGcControls(tpl, pad.name)), controls = false, force = true, marker = "dolgc_", part = "controls (by taps)") // not "controls": its private files can't be checked
                try { bringSelfToFront() } catch (_: Exception) {}
                if (taps.dolphinGcSame) addLog(taps.DOLPHIN_ALREADY)
                else if (taps.dolphinGcSet.isNotEmpty()) addLog("$name: GameCube Controller 1 rows set by taps: " + taps.dolphinGcSet.joinToString())
                return written
            }
            result(name, pkg, "controls", RunStatus.NOT_CHECKED, "its own copy keeps its settings private and the tap helper isn't running: check Settings > GameCube Input > Controller 1 by hand")
            return written
        }
        result(name, pkg, "controls", if (problem.isEmpty()) RunStatus.DONE else RunStatus.FAILED,
            problem.ifEmpty { if (written == 0) "already mapped" else "" })
        if (written > 0) addLog("$name: set up GameCube and Wii (Wii Remote + Nunchuk) controls for ${pad.name}")
        return written
    }

    /**
     * Owner's rule: an emulator whose saves live in one combined data folder gets that folder on
     * the SD card, somewhere that survives an uninstall. Vita3K keeps it in config.yml
     * ("pref-path", which holds saves, firmware and installed games). Only changed while it is
     * still Vita3K's default (inside its own Android/data folder), so a user's choice is kept.
     */
    private fun moveVita3KToCard(sdRoot: File) {
        val pkg = "org.vita3k.emulator"
        if (!apkManager.isPackageInstalled(pkg) || !mayChange(pkg)) return
        val cfg = access.resolve("Android/data/$pkg/files/config.yml")
        if (!isThere(cfg)) return
        try {
            val text = String(access.readBytes(cfg))
            val line = Regex("(?m)^pref-path:.*$").find(text)?.value ?: return
            if (!line.contains("/Android/data/$pkg/")) return // already moved by the user
            val dest = com.example.sdcardautoloadforandroidsetup.data.AppHome.dir(sdRoot, "Vita3K")
            if (!dest.isDirectory && !dest.mkdirs()) {
                addLog("Vita3K: couldn't create ${dest.absolutePath}", true); return
            }
            ShizukuShell.run("am force-stop $pkg")
            val latest = backupOnce(cfg)?.let { String(it) } ?: return
            if (!latest.contains(line)) throw IllegalStateException("its settings changed meanwhile")
            access.writeBytes(cfg, latest.replace(line, "pref-path: ${dest.absolutePath}/").toByteArray())
            addLog("Vita3K: data folder (saves, firmware, games) moved to ${dest.absolutePath}")
        } catch (e: Exception) {
            noteDropped()
            result("Vita3K", pkg, "data folder on the card", RunStatus.FAILED, why(e))
            addLog("Vita3K: couldn't change its data folder (${why(e)})", true)
        }
    }

    /**
     * The handheld's pad (build 71, RUN70 M6): chosen by what it has (gamepad source, face buttons, shoulders, Start/Select,
     * D-pad; Controllers.choose), never by its name or by "external". Run 70 Konkr Advance: the keypad "mtk-kpd" is built in
     * but has no face buttons; the real controls ("Microsoft X-box 360 pad") are on USB, so Android calls them external.
     */
    private fun builtInPad(): android.view.InputDevice? {
        val devs = android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }
        val info = devs.map { padInfo(it) }
        val pick = com.example.sdcardautoloadforandroidsetup.data.Controllers.choose(info) ?: return null
        return devs[info.indexOf(pick)]
    }

    /**
     * 76w: the handheld has controls of its own (a pad that isn't Bluetooth/USB, a handheld in the controls table, or the user
     * said so). Phones and tablets (no pad, only an external one, or "Touch screen" / "A controller" answered) keep touch buttons.
     */
    private fun hasOwnControls(): Boolean =
        // 76x4 (owner, 7 Dec 2026): "when phone/tablet: on-screen overlay controls on; when it is a handheld from our handhelds
        // list, then and only then overlays off". Our list: retrocatalog.com's Android handhelds (HandheldList) and our proven controls table.
        com.example.sdcardautoloadforandroidsetup.data.Build76xRules.ownControls(prefs.getString(PLAY_MODE, null), inHandheldList())

    private fun inHandheldList(): Boolean =
        com.example.sdcardautoloadforandroidsetup.data.Controllers.dpadOnlyByModel(android.os.Build.MODEL) != null ||
            com.example.sdcardautoloadforandroidsetup.data.HandheldList.match(android.os.Build.MANUFACTURER, android.os.Build.MODEL) != null

    /**
     * 76w: ask "How will you play?" when it was never answered and either no controller is found, or the only one is a
     * Bluetooth/USB controller on a device that isn't a known handheld (a phone or tablet with its controller connected).
     */
    private fun shouldAskPlay(): Boolean {
        if (prefs.getString(PLAY_MODE, null) != null) return false
        val dev = builtInPad() ?: return true
        if (!padInfo(dev).external) return false
        // 76y85: Anbernic's own pad is "retrogame_joypad" and reports itself as external; its maker can read "QUALCOMM" (RG 55G1).
        if (dev.name.equals("retrogame_joypad", ignoreCase = true)) return false
        if (com.example.sdcardautoloadforandroidsetup.data.Controllers.dpadOnlyByModel(android.os.Build.MODEL) != null) return false
        return !com.example.sdcardautoloadforandroidsetup.data.Controllers.handheldBrand(android.os.Build.MANUFACTURER + " " + android.os.Build.BRAND)
    }

    /**
     * 76w: the "How will you play?" pop-up, answered: "touch" (phone/tablet, touch screen), "pad" (a Bluetooth/USB controller;
     * [dpadOnly] says whether it has sticks), "handheld" (its own controls).
     */
    fun answerPlay(mode: String, dpadOnly: Boolean? = null) {
        prefs.edit { putString(PLAY_MODE, mode) }
        if (dpadOnly != null) setDpadOnly(dpadOnly)
        _uiState.update { it.copy(askPlay = false, padMissing = mode == "pad" && builtInPad() == null) }
        addLog("How you play: " + when (mode) { "touch" -> "touch screen"; "pad" -> "a controller" + if (dpadOnly == true) " (D-pad only)" else " (with sticks)"; else -> "the handheld's own controls" + if (dpadOnly == true) " (D-pad only)" else " (with sticks)" })
    }

    /** 76w2: looks again (a controller connected or removed since); the wizard calls it on each page. */
    private var playLogged: Boolean? = null
    fun checkPlay() {
        val ask = shouldAskPlay()
        if (ask != playLogged) {
            playLogged = ask
            addLog("How you play: " + if (ask) "asking (no built-in controller found)" else
                "not asked (answer ${prefs.getString(PLAY_MODE, null) ?: "none"}, controller ${builtInPad()?.name ?: "none"})")
        }
        _uiState.update { it.copy(askPlay = ask) }
    }

    /** 76w: "Check again" after connecting a controller. */
    fun recheckPad() = _uiState.update { it.copy(padMissing = builtInPad() == null, dpadOnly = isDpadOnly(null)) }

    /** What an input device has, for Controllers.choose. */
    private fun padInfo(d: android.view.InputDevice): com.example.sdcardautoloadforandroidsetup.data.Controllers.Device {
        fun has(vararg codes: Int): Int = try { d.hasKeys(*codes).count { it } } catch (_: Exception) { 0 }
        val face = has(android.view.KeyEvent.KEYCODE_BUTTON_A, android.view.KeyEvent.KEYCODE_BUTTON_B, android.view.KeyEvent.KEYCODE_BUTTON_X, android.view.KeyEvent.KEYCODE_BUTTON_Y)
        val dpad = has(android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN) > 0 ||
            d.getMotionRange(android.view.MotionEvent.AXIS_HAT_X) != null
        return com.example.sdcardautoloadforandroidsetup.data.Controllers.Device(
            name = d.name, gamepadSource = (d.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD,
            face = face, shoulders = has(android.view.KeyEvent.KEYCODE_BUTTON_L1, android.view.KeyEvent.KEYCODE_BUTTON_R1),
            startSelect = has(android.view.KeyEvent.KEYCODE_BUTTON_START, android.view.KeyEvent.KEYCODE_BUTTON_SELECT),
            dpad = dpad, external = android.os.Build.VERSION.SDK_INT >= 29 && d.isExternal, // 76u: API 29 call, RP2+ is Android 9
            virtual = d.isVirtual)
    }

    /** Input devices Android lists now that aren't pads (keypads, power keys). */
    private fun otherInputNames(): List<String> = android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }
        .map { it.name }.filter { it !in padNames() }

    /** Every pad Android lists now (names), for spotting a controller file written for a device that isn't one. */
    private fun padNames(): List<String> = android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }
        .map { padInfo(it) }.let { com.example.sdcardautoloadforandroidsetup.data.Controllers.candidates(it) }.map { it.name }

    /**
     * Controls that need pressing buttons inside an emulator (auto-map), run by the tap helper.
     * Skipped with a note when the helper is off.
     */
    private fun runControlScripts(force: Boolean = false) = runTapScripts(com.example.sdcardautoloadforandroidsetup.data.TapScripts.CONTROLS, controls = true, force = force)

    /** First-run and firmware scripts (Vita3K firmware, …), after data folders are on the card. */
    private fun runSetupScripts(test: String? = null) = runTapScripts(
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.SETUP.filter { test == null || it.name.contains(test, ignoreCase = true) || it.packageName == test },
        controls = false, force = test != null)

    private fun daijishoMarker(taps: com.example.sdcardautoloadforandroidsetup.data.TapScripts, card: String): String =
        try { "daijisho_${taps.daijishoKey(card)}_" } catch (_: Exception) { "tapdone_" }

    private fun runTapScripts(all: List<com.example.sdcardautoloadforandroidsetup.data.TapScripts.Script>, controls: Boolean, force: Boolean = false,
                              marker: String? = null, part: String = if (controls) "controls" else "setup") {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        // Build 71 (release gate): an app marked "byHand": true in manifest.json is installed and gets its permissions and file
        // settings, but none of its screen scripts run; its "manual" lines are its By hand steps. A data change, no code change.
        val demoted = manifest.apps.filter { it.byHand }.map { it.packageName }.toSet()
        all.filter { !force && it.packageName in demoted && apkManager.isPackageInstalled(it.packageName) && mayChange(it.packageName) }.map { it.packageName }.distinct()
            .forEach { addLog("${nameOf(it)}: installed; its setup steps are under To do by hand in this version") }
        // 75l (owner, 3 Dec): iiSU is never set up inside a full run (its game indexing takes 10+ minutes); only its own run does it.
        val rules75l = com.example.sdcardautoloadforandroidsetup.data.Build75lRules
        taps.iisuOwnRun = rules75l.isIisuOwnRun(onlyPackages) || (force && all.size == 1 && all[0].packageName == rules75l.IISU_PKG)
        if (!force && !controls && marker == null && all.any { rules75l.skipIisuHere(it.packageName, onlyPackages) } && apkManager.isPackageInstalled(rules75l.IISU_PKG) && mayChange(rules75l.IISU_PKG)) {
            addLog(rules75l.IISU_SKIP_LINE)
            result(nameOf(rules75l.IISU_PKG), rules75l.IISU_PKG, part, RunStatus.SKIPPED, "set up on its own (Apps tab > iiSU > Set up)")
            if (runTodoExtra.none { it.pkg == rules75l.IISU_PKG && it.text == rules75l.IISU_SKIP_TODO }) runTodoExtra += TodoItem(nameOf(rules75l.IISU_PKG), rules75l.IISU_PKG, rules75l.IISU_SKIP_TODO)
        }
        val scripts = all.filter { apkManager.isPackageInstalled(it.packageName) && mayChange(it.packageName) && (force || it.packageName !in demoted) && (force || controls || marker != null || !rules75l.skipIisuHere(it.packageName, onlyPackages)) }
        if (gammaNoScreens) {
            scripts.map { it.packageName }.distinct().filter { it !in com.example.sdcardautoloadforandroidsetup.data.GammaFiles.HANDLED || part == "covers" ||
                (part == "Turnip" && it !in com.example.sdcardautoloadforandroidsetup.data.GammaFiles.TURNIP_BY_FILES) }.forEach { pkg ->
                val steps = if (part == "setup") com.example.sdcardautoloadforandroidsetup.data.GammaFiles.BY_HAND_STEPS[pkg] else null
                result(nameOf(pkg), pkg, part, RunStatus.NOT_CHECKED, if (steps != null) "by hand on GammaOS: $steps" else "by hand on GammaOS: RGF Setup can't press its screens here yet")
                addLog("${nameOf(pkg)}: its $part steps need its screens, which GammaOS's mode can't read: do them by hand for now")
            }
            return
        }
        // "Set up only the ticked apps" ([redoScripts]) repeats their steps, except blind key presses on an app that is
        // already set up. A run that only covers some apps (the wizard's) doesn't repeat anything.
        val redo = force || redoScripts
        val card = _uiState.value.selectedVolume?.path?.absolutePath.orEmpty()
        val dev = builtInPad()
        val pad by lazy { buildPad(dev) }
        var ran = false
        var helperNote = false
        // Review finding 4: a stop (or lost connection) while apps are parked gives each one its Results row and
        // empties the list, so a later Continue never resumes a stale entry.
        try {
        val queue = scripts.toMutableList() // build 72c: an app cut by a Wireless debugging drop is added once more
        val retriedAfterDrop = mutableSetOf<String>()
        val rec = com.example.sdcardautoloadforandroidsetup.data.RecoveryRules // 30 Dec: an app that stopped is tried again by itself
        val triedLater = mutableSetOf<String>()
        var qi = 0
        while (qi < queue.size) {
            val s = queue[qi++]
            checkStop()
            val pkg = s.packageName
            val name = nameOf(pkg)
            // First-run scripts: once per install (a blind script on an already set-up app could press the wrong thing).
            // Once per install: first-run scripts and control scripts (a re-run would overwrite the user's own mapping).
            // [marker]: scripts with their own once-per-install record (Turnip per driver version, RetroAchievements per user).
            // Daijisho: per set of systems on the card, so a later run adds the new ones.
            val daijisho = !controls && marker == null && pkg == DAIJISHO
            val beacon = !controls && marker == null && pkg == taps.BEACON // 75j: a new system or player runs Beacon's setup again
            val retroidL = !controls && marker == null && pkg == taps.RETROID_LAUNCHER // 76o: new systems with games write its folders again
            val digibit = !controls && marker == null && pkg == taps.DIGIBIT // 76o: a new system or player writes DigiBit Play's settings again
            // 76v: DuckStation on a D-pad-only handheld has its own marker, so handhelds set up before (DualShock) get the Digital Controller.
            val doneKey = (marker ?: if (controls) (if (dev == null) "ctldone_touch_" /* 76w: mapped again once a controller is there */ else if (pkg == "com.github.stenzek.duckstation" && isDpadOnly(builtInPad())) "ctldone_dpad_" else "ctldone_") else if (daijisho) daijishoMarker(taps, card) else if (beacon) (try { "beacon_${taps.beaconKey(card)}_" } catch (_: Exception) { "tapdone_" }) else if (digibit) (try { "digibit_${taps.digibitKey(card)}_" } catch (_: Exception) { "tapdone_" }) else if (retroidL) (try { "rlauncher_${taps.retroidLauncherKey(card)}_" } catch (_: Exception) { "tapdone_" }) else "tapdone_") + pkg
            val inst = installTime(pkg)
            // Build 72c (Classic 72g: iiSU "already done" after a pm clear, which keeps the install time): the app's own data
            // folders that existed when it was marked done must still be there, else it is set up again.
            // Build 72k (Classic 72j: Console Launcher "already done" with no data folder at all): an app whose proof is read inside
            // it never trusts its marker; its script runs and re-reads the proof (Console Launcher: Home > Library "N games").
            val isDone = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.trustsMarker(pkg) &&
                prefs.getLong(doneKey, -1L) == inst && appStateKept(pkg, doneKey) &&
                // 26 Dec (owner, RG 55G1): set up with another SD card and holding only that card's games folder = not done for this one.
                !(!controls && marker == null && com.example.sdcardautoloadforandroidsetup.data.OldCard.READDS[pkg]?.let { sys -> PostChecks.oldCardOnly(pkg, card, sys) } == true) &&
                // 31 Dec: its games folder moved up (GamesLift, on this handheld or another): it still has to be given the new place.
                !(marker == null && !s.blind && PostChecks.movedAway(pkg, card).also { if (it) addLog("${s.name}: its games folder moved, so its steps are done again") })
            // Cannoli set up before the user agreed to its games folder: it still has that to do.
            val more = pkg == cannoliPkg && taps.cannoliRoms && !taps.cannoliHasRoms(card)
            // A continued "only the ticked apps" run doesn't repeat what it did before it was stopped.
            val doneThisRun = !force && doneKey in prefs.getStringSet("run_done", emptySet()).orEmpty()
            if (!more && isDone && (!redo || doneThisRun)) {
                // Build 72k (Classic 72j second run): RPCSX says what it has, read from fw.json and its log.
                val rpcsxLine = if (pkg == RPCSX_PKG && !controls && marker == null) rpcsxDoneLine() else null
                addLog(rpcsxLine ?: "${s.name}: already done for this install")
                // 72o (H4): RPCSX still preparing is not checked; "installed and prepared (168 modules)" is its proof, read now.
                result(name, pkg, part, when {
                    pkg == GOPHER64 || rpcsxLine?.contains("still preparing") == true -> RunStatus.NOT_CHECKED
                    rpcsxLine?.contains("installed and prepared") == true -> RunStatus.CHECKED
                    else -> RunStatus.DONE },
                    listOf(rpcsxLine ?: "already done for this install", caution(pkg)).filter { it.isNotEmpty() }.joinToString("; "))
                continue
            }
            if (pkg == AppDownloader.OBTAINIUM_PACKAGE && !controls && marker == null) updateOldObtainium() // 75k: an old Obtainium (RP5 had 1.2.5) is updated first
            // Build 72o (review C4 version gate; H7 language): a screen script runs only on an app version it was proven on, and
            // only on an English handheld. Otherwise its screens are left alone and its steps go under To do by hand; the file
            // writes (done outside the scripts) still run. The version is logged either way.
            screenGate(pkg, name, s.blind)?.let { why ->
                addLog("${s.name}: $why, so its screens were left alone: its steps are under To do by hand")
                result(name, pkg, part, RunStatus.SKIPPED, why); continue
            }
            // Never on an app the user already had, not even when only the ticked apps are set up (a test command may).
            if (s.ownInstallOnly && !force && prefs.getLong("gcinstall_$pkg", -1L) != inst) {
                addLog("${s.name}: the app was already on this handheld, so it was left as it is")
                result(name, pkg, part, RunStatus.LEFT_ALONE, "it was already on this handheld"); continue
            }
            if (s.blind && !force) {
                // Only-mode never repeats blind key presses on an app that is already set up.
                if (prefs.getLong("tapdone_$pkg", -1L) == inst) {
                    addLog("${s.name}: already set up, so its key presses weren't repeated")
                    result(name, pkg, part, RunStatus.DONE, "already done for this install"); continue
                }
                // Key presses without reading the screen: only on an emulator Golden Card itself just
                // installed, and only one attempt per install (never on one the user set up).
                if (prefs.getLong("gcinstall_$pkg", -1L) != inst) {
                    // 1.0.0 (owner, 1 Dec; RP6 1.0.0 gate: the box said "Will be set up" but this was skipped): the user's own app,
                    // ticked in "You already have some of these apps". Its data folder there = its first run is already done.
                    // None anywhere = it was never opened, so its first-run screen is what the key presses expect.
                    if (pkg in allowedOwned) {
                        val there = blindDataFolder(pkg)
                        if (there == BLIND_UNKNOWN) {
                            addLog("${s.name}: couldn't check whether it was opened before, so its key presses weren't done; set it up in the app")
                            result(name, pkg, part, RunStatus.LEFT_ALONE, "couldn't check it; set it up in the app"); continue
                        }
                        if (there != null) {
                            addLog("${s.name}: already set up (its data folder is $there)")
                            result(name, pkg, part, RunStatus.CHECKED, "already set up (its data folder is there)"); continue
                        }
                        addLog("${s.name}: yours, ticked, and not opened yet (no data folder), so its first-run steps are done now")
                    } else {
                        addLog("${s.name}: skipped (only done on an install made by RGF Setup)") // build 72c: info, not an ERROR (RG557 72b)
                        result(name, pkg, part, RunStatus.LEFT_ALONE, "only done on an install made by RGF Setup"); continue
                    }
                }
                // 72u (RP6 72t: PPSSPP blocked after a pm clear, which keeps the install time): when the app's own settings file is
                // gone, its one try belonged to the old data and setup runs again. With the file there, the one try stands.
                if (prefs.getLong("blindtried_$pkg", -1L) == inst && com.example.sdcardautoloadforandroidsetup.data.Build72cRules.blindDataCleared(blindMarkThere(pkg))) {
                    prefs.edit().remove("blindtried_$pkg").remove("tapdone_$pkg").apply()
                    addLog("${nameOf(pkg)}'s settings were reset, so it is set up again")
                }
                // X55, 3 Dec: a script with nothing to do (its skip, e.g. PPSSPP with its PSP folder already there) says so instead.
                val nothingToDo = com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs && try { s.skip(pad) != null } catch (_: Exception) { false }
                if (!nothingToDo && prefs.getLong("blindtried_$pkg", -1L) == inst) {
                    addLog("${s.name}: RGF Setup already tried this once on this install and doesn't repeat its key presses; set it up in the app, or press Try again on the Results page", true)
                    result(name, pkg, part, RunStatus.FAILED, "tried once already; set it up in the app, or press Try again"); continue
                }
            }
            // Build 71 (RUN70 M12): touch buttons, Turnip and the like after a first-run script that failed in this run are skipped
            // with that reason (RP6: one Azahar reason, not three).
            if (!controls && marker != null && !force && firstRunFailed.containsKey(pkg)) {
                val why = "skipped (${nameOf(pkg)} isn't set up yet: ${firstRunFailed[pkg]})"
                addLog("${s.name}: $why")
                result(name, pkg, part, RunStatus.SKIPPED, why); continue
            }
            // 76w (Moto G57, owner 6 Dec): no controller = phone or tablet: the script still runs for its games folder and first-run
            // steps (TapScripts.Pad.noPad leaves the mapping out), so DuckStation and NetherSX2 find the games.
            if (controls && dev == null) addLog("${s.name}: no controller, so only its games folder and first-run steps are done (touch buttons stay on)")
            // Review finding 19: waitForShell already ends with the 10-minute waitForConnection (no second wait).
            if (!waitForShell()) throw RunStopped("the connection to this handheld was lost (Wireless debugging or Shizuku)")
            if (!helperReady() && !(lostConnection() && waitForConnection(s.name))) {
                if (!helperNote) addLog("The tap helper isn't running, so the steps inside the apps can't be done. Turn it on (Access card) or start Wireless debugging again", true)
                helperNote = true
                addLog("${s.name}: not done, the tap helper isn't running", true)
                result(name, pkg, part, RunStatus.FAILED, "the tap helper isn't running"); continue
            }
            if (s.blind && !force) {
                prefs.edit().putLong("blindtried_$pkg", inst).apply()
                // 72u: a mark in the app's own data folder with the try: a pm clear (same install time) removes it, so the next
                // run knows the try belonged to the old data. (PPSSPP's ppsspp.ini is on the card and survives a clear.)
                try { ShizukuShell.run("mkdir -p /sdcard/Android/data/$pkg/files && touch /sdcard/Android/data/$pkg/files/" + com.example.sdcardautoloadforandroidsetup.data.Build72cRules.BLIND_TRY_MARK) } catch (_: Exception) {}
            }
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.blindPressed = false
            _uiState.update { it.copy(runningLabel = "Setting up ${s.name}") }
            legacyEntries(pkg) // 72l: the app's data and grant as they were before this script opens it
            ran = true
            val began = System.currentTimeMillis()
            var lastTry = began // 76y61: a crash before the try that worked is not "set up, then closed by itself" (Jarngreipr, RG DDS)
            if (pkg == AppDownloader.OBTAINIUM_PACKAGE && !controls && marker == null && !placeObtainiumPack()) {
                result(name, pkg, part, RunStatus.FAILED, "couldn't download the Emulation Pack's release file from GitHub for its import"); continue
            }
            showInDownloads(pad.turnipZip)
            fun once() = try { taps.run(s, pad) } catch (e: Exception) {
                noteDropped()
                try { ShizukuShell.run("am force-stop $pkg") } catch (_: Exception) {}
                why(e)
            }
            fun finish(err: String?) {
                drainScriptTodos()
                val skipped = taps.lastSkipped
                // Stopped before any key was pressed: its one try isn't used up.
                if (s.blind && !force && err != null && !taps.blindPressed) prefs.edit().remove("blindtried_$pkg").apply()
                // 72r (RP6-72q 1: PPSSPP "already tried once" after a picker miss): its keys reached the picker, so the app is still on
                // its first page: the next run tries it again.
                if (s.blind && !force && err != null && taps.pickerReached) prefs.edit().remove("blindtried_$pkg").apply()
                if (err == null && skipped.isNotEmpty()) {
                    // Nothing was done: no done marker, and a blind script's one try isn't used up.
                    if (s.blind && !force) prefs.edit().remove("blindtried_$pkg").apply()
                    // Owner, 27 Nov (final 69): a set folder with no games is done, not a problem (it runs again once games are added).
                    val empty = com.example.sdcardautoloadforandroidsetup.data.GamesFolder.isEmptyLine(skipped)
                    // 72p (Flip 2 72o empty-library rule): a step that needs games/BIOS/firmware the handheld doesn't have is info
                    // with what to add ("..., then run Set Up again"), never red, and not marked done (it runs again next time).
                    val needsSomething = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.waitsForUser(skipped)
                    // 1.0.0 (Flip 2 72u: "ERROR DuckStation covers: skipped, no psx game on the card"): no game for a system is info.
                    val noGame = Regex("^no \\S+ game on the card$").matches(skipped)
                    addLog("${s.name}: ${if (empty) "" else "skipped, "}$skipped", !empty && !needsSomething && !noGame && !skipped.contains("already has a games folder") && !skipped.startsWith("already set up")) // 76y79: "already set up" is info too (PICO-8, Odin 3 Portal) // build 72c: info (RP6 72b)
                    result(name, pkg, part, if (empty) RunStatus.DONE else RunStatus.SKIPPED, skipped)
                    // 75n (owner, 4 Dec): an empty games folder is done; its To do line always reads "Add your games to the PS4 Roms folder".
                    if (empty) com.example.sdcardautoloadforandroidsetup.data.GamesFolder.emptyTodoFor(skipped)?.let { t -> if (runTodoExtra.none { it.pkg == pkg && it.text == t }) runTodoExtra += TodoItem(name, pkg, t) }
                    if (needsSomething && runTodoExtra.none { it.pkg == pkg && it.text.equals(skipped, true) }) runTodoExtra += TodoItem(name, pkg, skipped.replaceFirstChar { it.uppercase() })
                } else if (err == null) {
                    // Is the result really there? Only the games folder, data folder and controls can be looked at.
                    val check = if (card.isEmpty() || (part != "controls" && part != "setup")) null else {
                        _uiState.update { it.copy(runningLabel = "Checking $name") }
                        PostChecks.invalidate()
                        val asked = if (!daijisho) 0 else try { taps.daijishoCount(card) } catch (_: Exception) { 0 }
                        PostChecks.checkSince = began
                        PostChecks.check(pkg, File(card), access, asked = asked)
                    }
                    val missing = check?.verdict == PostChecks.Verdict.NOT_SET
                    // Set up, but the app's own code crashed meanwhile (Xendroid on the Duo, reading its games folder): say so.
                    val crash0 = if (check == null && part != "covers") null else PostChecks.crashedSince(pkg, lastTry)
                    // 75h: an emulator's own crash (ARMSX3 closing its compile, Xendroid reading a game file) is said plainly, with a To do line.
                    val own = crash0?.let { knownOwnCrash(pkg, it) }
                    val crash = if (own != null) null else crash0
                    if (own != null) { addLog("${s.name}: ${own.first}"); if (runTodoExtra.none { it.pkg == pkg && it.text == own.second }) runTodoExtra += TodoItem(name, pkg, own.second) }
                    if (missing && check?.detail?.contains(com.example.sdcardautoloadforandroidsetup.data.OldCard.WORDS) == true && runTodoExtra.none { it.pkg == pkg && it.text.contains("this SD card") })
                        runTodoExtra += TodoItem(name, pkg, "Add this SD card's games folder in its own settings: it still uses one on a card that isn't inserted")
                    if (missing) addLog("${s.name}: $NOT_THERE (${check?.detail.orEmpty()})", true)
                    // Fix 4: aPS3e is only "done" with its PS3 firmware seen; otherwise its steps finished, nothing more is claimed.
                    else if (crash == null && pkg == "aenu.aps3e" && check != null && check.verdict != PostChecks.Verdict.OK)
                        addLog("${s.name}: its steps finished, but the firmware isn't proven (${check.detail})")
                    else if (crash == null) addLog((if (controls && pad.noPad) "${s.name}: done, touch buttons (no controller)" else if (controls) "${s.name}: mapped to ${pad.name}" else "${s.name}: done") + if (check == null) "" else " (${check.detail})")
                    if (more && taps.cannoliHasRoms(card)) {
                        _uiState.update { it.copy(rescanNote = true) }
                        addLog("Cannoli uses the card's Roms folder. If a front end or emulator was already set up, rescan its games folders")
                    }
                    val notes = taps.lastNotes
                    taps.todoLines.remove(pkg)?.let { t -> if (runTodoExtra.none { it.pkg == pkg && it.text == t }) runTodoExtra += TodoItem(name, pkg, t) }
                    if (crash != null && !missing) addLog("$name: set up, but the app then closed by itself ($crash)", true)
                    if (crash != null) xendroidCrashTodo(pkg)
                    // Build 72o (review H4: "checked: RPCSX, setup (can't be checked; ... file 0 of 142)"): one status from one rule,
                    // and the row's text agrees with it (Build72cRules.partStatus / partText).
                    val r72 = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
                    val status = if (crash != null) RunStatus.FAILED else RunStatus.valueOf(r72.partStatus(check?.verdict?.name,
                        pkg in taps.proven, notes, pkg == GOPHER64))
                    // Build 72o (review H3): the part's marker (and sentinel) only when its proof was read (CHECKED) or it has no
                    // check at all (DONE). Not checked, skipped or "can't be checked" never marks it: the next run does it again.
                    // A part left out because the card lacks a folder or file gets none either (not for blind scripts: one try).
                    if ((r72.marksDone(status.name) || s.blind) && !missing && (s.blind || notes.none { MISSING_ON_CARD.containsMatchIn(it) })) {
                        val edit = prefs.edit().putLong(doneKey, inst).putStringSet("state_$doneKey", appStatePaths(pkg))
                        if (leaveDoneSentinel(pkg, doneKey)) edit.putBoolean("partsentinel_$doneKey", true) // 72k: this part, on success only
                        if ((controls && marker == null) || daijisho) edit.putLong("tapdone_$pkg", inst) // its "by hand" notes are done too
                        edit.putStringSet("run_done", prefs.getStringSet("run_done", emptySet()).orEmpty() + doneKey).apply()
                    }
                    result(name, pkg, part, status, r72.partText(status.name, listOfNotNull(
                        if (missing) "$NOT_THERE (${check?.detail.orEmpty()})" else check?.detail,
                        crash?.let { if (missing) "the app closed by itself ($it)" else "set up, but the app then closed by itself ($it)" }
                    ), notes + caution(pkg)).joinToString("; "))
                } else if (RunControl.stopRequested) {
                    addLog("${s.name}: stopped by you ($err)", true)
                    result(name, pkg, part, RunStatus.FAILED, "stopped by you")
                } else {
                    val crash = PostChecks.crashedSince(pkg, began)
                    if (crash != null) xendroidCrashTodo(pkg)
                    // 75h: Xendroid crashing by itself every time it opens (its stack overflow on a game file) is not a RGF failure: plain line, To do, skipped.
                    val ownErr = if (crash != null && pkg == "xendroid.compose") knownOwnCrash(pkg, crash)
                        else if (pkg in crashedTwice) com.example.sdcardautoloadforandroidsetup.data.Build75xRules.crashedOnOpen(name, pkg)
                        else null
                    if (ownErr != null && runTodoExtra.none { it.pkg == pkg && it.text == ownErr.second }) runTodoExtra += TodoItem(name, pkg, ownErr.second)
                    val reason = (if (crash == null) err else "$err; the app closed by itself ($crash)") + untestedSuffix(pkg)
                    untestedHint[pkg]?.let { h -> if (runTodoExtra.none { it.pkg == pkg && it.text == h }) runTodoExtra += TodoItem(name, pkg, h.replaceFirstChar { it.uppercase() }) }
                    // Build 72c: an app marked byHandIfFails gets a plain line (its steps go under To do by hand), not an ERROR.
                    if (ownErr != null) addLog("${s.name}: ${ownErr.first}; RGF Setup could not open it again to finish ($err)")
                    else addLog(if (com.example.sdcardautoloadforandroidsetup.data.Build72cRules.saysWhatToDo(reason)) "${s.name}: stopped ($reason)" else "${s.name}: stopped ($reason), set it by hand", manifest.apps.none { it.packageName == pkg && (it.byHand || it.byHandIfFails) })
                    // Build 71 (M12): its knock-on steps (touch buttons, Turnip) are skipped. Azahar has no setup script: its controls
                    // script is its first run (RP6, run 70).
                    if (ownErr == null && (part == "setup" || (part == "controls" && taps.SETUP.none { it.packageName == pkg }))) firstRunFailed[pkg] = reason
                    result(name, pkg, part, if (ownErr != null) RunStatus.SKIPPED else RunStatus.FAILED, if (ownErr != null) ownErr.second else com.example.sdcardautoloadforandroidsetup.data.PlainWords.of(reason))
                    // What was on screen when it stopped, for the log a tester sends back (AutoSetup/setup-log.txt).
                    val seen = taps.lastScreen
                    if (seen.isNotEmpty()) addLog("  on screen: ${seen.take(700)}")
                    // The helper or the connection going away is what stopped it: the run can be continued for it.
                    if (runHadShell && !com.example.sdcardautoloadforandroidsetup.data.TapHelper.isOn) connectionDropped = true
                }
            }
            taps.keepOpen = parkedApps.map { it.p.script.packageName }.toSet() // build 72b item 9: parked apps stay open
            var err = once()
            // Test 74r (D2a): Daijishō's restored data was cleared; its setup runs once more from a fresh app.
            if (err == taps.RERUN) { addLog("${s.name}: starting again on a fresh Daijishō"); err = once() }
            // 76e (RG 55G1, FIX 7: Citra MMJ's intermittent crash on open): an app that closed by itself while the steps used it is opened once more.
            // A second crash ends the step as a plain note (the app's own bug), never an RGF error.
            crashedTwice.remove(pkg)
            if (err != null && err != taps.STOPPED && err != taps.PARKED && !lostConnection(err) &&
                com.example.sdcardautoloadforandroidsetup.data.Build75xRules.retryAfterCrash(PostChecks.crashedSince(pkg, began) != null, false)) {
                addLog("${s.name}: the app closed by itself while RGF Setup was using it; opening it once more")
                lastTry = System.currentTimeMillis()
                err = once()
                // 76y58: Jarngreipr 4.5.1 crashed on its first two starts (RG DDS) and opened on the third.
                var more = if (pkg == taps.JARN) 2 else 0
                while (more-- > 0 && err != null && err != taps.STOPPED && !lostConnection(err)) { addLog("${s.name}: opening it again"); lastTry = System.currentTimeMillis(); err = once() }
                // 76f (RG 55G1: the second open did not even start, "launcher is in front", and left no new crash record): still failing after the retry,
                // with the crash on record since this step began, is the app's own crash: a plain note, whatever the second failure looks like.
                if (err != null && com.example.sdcardautoloadforandroidsetup.data.Build75xRules.stillBrokenAfterCrash(PostChecks.crashedSince(pkg, began) != null, err)) crashedTwice += pkg
            }
            // The connection dropped mid-steps: wait for it, then run the steps again. They look at each page first
            // (what is ticked or set already is passed over), so it carries on from where it was. Not blind key presses once pressed.
            var cut = false
            if (err != null && err != taps.STOPPED && lostConnection(err) && !(s.blind && taps.blindPressed)) {
                if (waitForConnection(s.name)) {
                    addLog("${s.name}: carrying on from where it was")
                    err = once()
                } else cut = true
            }
            // 30 Dec (owner): any other stop is dealt with on the spot: the app is closed and opened again and its steps run once more.
            // Still not: once more after the other apps of this group. Only the last try's result is reported.
            val lateTry = doneKey in triedLater
            fun mayRetry(e: String?) = !cut && !force && e != taps.STOPPED && e != taps.PARKED && !RunControl.stopRequested && pkg !in crashedTwice &&
                rec.again(e, s.sensitive, s.blind && taps.blindPressed && !taps.pickerReached)
            if (!lateTry && mayRetry(err)) {
                addLog("${s.name}: it stopped ($err); RGF Setup opens it again and tries once more")
                lastTry = System.currentTimeMillis()
                err = once()
                if (err == null) addLog("${s.name}: the second try worked")
            }
            if (!lateTry && mayRetry(err) && rec.later(laterSpentMs)) {
                addLog("${s.name}: stopped again ($err); it gets one more try after the other apps")
                if (s.blind) prefs.edit().remove("blindtried_$pkg").apply()
                triedLater += doneKey
                queue += s
                continue
            }
            if (lateTry) {
                laterSpentMs += System.currentTimeMillis() - began
                if (err == null) addLog("${s.name}: the try after the other apps worked")
            }
            val parked = taps.lastParked
            if (err == taps.PARKED && parked != null) {
                addLog("${s.name}: its ${parked.what} goes on by itself (${parked.progress.ifEmpty { "started" }}); RGF Setup comes back to it after the next app")
                parkedApps += ParkedApp(parked) { e -> finish(e) }
                continue
            }
            // Build 72c (RP6 + Classic 72b, ARMSX3): an app cut off by a Wireless debugging drop that didn't come back within
            // the wait is tried once more at the end of this group, once the connection is back (the next app's waitForShell).
            if (cut && !s.blind && com.example.sdcardautoloadforandroidsetup.data.Build72cRules.cutByDrop(err) && retriedAfterDrop.add(pkg)) {
                addLog("${s.name}: cut off by the Wireless debugging drop; it is tried once more when the connection is back")
                queue += s
                continue
            }
            finish(err)
            serviceParked(wait = false)
        }
        serviceParked(wait = true)
        } catch (e: RunStopped) {
            finishParkedStopped()
            throw e
        }
        if (ran) try { bringSelfToFront() } catch (_: Exception) { noteDropped() }
        _uiState.update { it.copy(runningLabel = "Setting up") }
    }

    /** An app whose long job runs in the background while the run goes on; [finish] records its result (owner, 27 Nov). */
    private class ParkedApp(var p: com.example.sdcardautoloadforandroidsetup.data.TapScripts.Parked, val finish: (String?) -> Unit) {
        var lastLogged = ""
    }
    private val parkedApps = mutableListOf<ParkedApp>()
    /** 30 Dec: time this run spent on tries after the other apps (RecoveryRules.LATER_BUDGET_MS). */
    @Volatile private var laterSpentMs = 0L
    /** 30 Dec: the file that keeps this run's watcher going (RecoveryRules.watcher); null = none. */
    @Volatile private var watchFlag: String? = null

    /** 30 Dec: a small shell loop outside RGF Setup opens it again if Android closes it mid-run. */
    private fun startWatcher() {
        stopWatcher()
        if (!ShizukuShell.isReady) return
        try {
            val flag = "/data/local/tmp/rgf_run_" + System.currentTimeMillis()
            val r = ShizukuShell.run(com.example.sdcardautoloadforandroidsetup.data.GammaOs.SHELL_ENV + com.example.sdcardautoloadforandroidsetup.data.RecoveryRules.watcher(app.packageName,
                com.example.sdcardautoloadforandroidsetup.data.MainScreen.run { startLine("-n ${selfComponent(app.packageName)} --ez ${com.example.sdcardautoloadforandroidsetup.data.RecoveryRules.RESUME_EXTRA} true") }, flag))
            if (r.ok) watchFlag = flag else addLog("Set Up can't carry on by itself if Android closes RGF Setup (${r.err.trim().take(80)})")
        } catch (e: Exception) { addLog("Set Up can't carry on by itself if Android closes RGF Setup (${why(e)})") }
    }

    private fun stopWatcher() {
        val f = watchFlag ?: return
        watchFlag = null
        try { ShizukuShell.run("rm -f $f") } catch (_: Exception) {}
    }

    /** 30 Dec: opened by the watcher: the run Android cut off carries on, with the answers already given. Not when the user closed it. */
    fun resumeAfterKill() {
        if (_uiState.value.isRunning || !prefs.getBoolean("run_in_progress", false)) return
        val reason = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) null else try {
            (app.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager)
                .getHistoricalProcessExitReasons(app.packageName, 0, 1).firstOrNull()?.reason
        } catch (_: Exception) { null }
        val sofar = prefs.getInt("auto_resumes", 0)
        if (!com.example.sdcardautoloadforandroidsetup.data.RecoveryRules.resumes(reason, sofar)) { addLog("Set Up was cut off (reason $reason); Carry on does what is left"); return }
        prefs.edit().putInt("auto_resumes", sofar + 1).apply()
        viewModelScope.launch {
            // Its card, the access and the connection are read first.
            for (i in 1..90) { if (_uiState.value.canRun && _uiState.value.interrupted) break; kotlinx.coroutines.delay(1_000) }
            if (_uiState.value.isRunning || !_uiState.value.canRun) return@launch
            addLog("Android closed RGF Setup part-way (reason $reason), so Set Up carries on by itself")
            continueRun()
        }
    }
    /** Build 71 (M12): apps whose first-run script failed in this run, with the reason (cleared at run start). */
    private val firstRunFailed = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * Goes back to each parked app: finishes it once its job is done, leaves it while its progress moves, gives up on one
     * whose progress hasn't moved for 4 minutes. [wait]: at the end of the run, keep at it (every 20 s) until none is left.
     */
    private fun serviceParked(wait: Boolean) {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        try {
            while (parkedApps.isNotEmpty()) {
                // 74p (Thor, ARMSX3 only): the last app waiting stays on screen, no swapping with RGF Setup every 20 s.
                val stay = com.example.sdcardautoloadforandroidsetup.data.ParkRules.stayInFront(wait, parkedApps.size)
                for (a in parkedApps.toList()) {
                    checkStop()
                    val name = nameOf(a.p.script.packageName)
                    _uiState.update { it.copy(runningLabel = "Waiting for $name: ${a.p.progress.ifEmpty { a.p.what }}") }
                    val r = try { taps.resume(a.p, stay) } catch (e: Exception) { why(e) }
                    if (r == taps.PARKED) {
                        taps.lastParked?.let { a.p = it }
                        // Review finding 23: a line only when the progress text changed (not every 20 s).
                        val shown = a.p.progress.ifEmpty { a.p.what }
                        if (wait && shown != a.lastLogged) { addLog("Waiting for $name: $shown"); a.lastLogged = shown }
                        continue
                    }
                    parkedApps.remove(a)
                    if (r == null) addLog("$name: its ${a.p.what} finished, so the rest of its setup was done")
                    a.finish(r)
                }
                if (!wait || parkedApps.isEmpty()) return
                if (stay) { checkStop(); Thread.sleep(1_000); continue } // its own look already waited (20 s for ARMSX3)
                try { bringSelfToFront() } catch (_: Exception) {}
                repeat(20) { checkStop(); Thread.sleep(1_000) }
            }
        } catch (e: RunStopped) {
            finishParkedStopped()
            throw e
        }
    }

    /**
     * Stopped (or the connection was lost) with apps still parked: each gets its Results row and leaves the list, to set by
     * hand. "stopped by you" only when the user pressed Stop (review finding 23), else the real reason.
     */
    private fun finishParkedStopped() {
        val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        parkedApps.toList().forEach { a ->
            parkedApps.remove(a)
            try { a.finish(if (RunControl.stopRequested && RunControl.stopReason == null) taps.STOPPED else "the run stopped before its ${a.p.what} finished") } catch (_: Exception) {}
        }
    }

    /** What tap scripts need to know: the built-in pad, its east button, the card's name, root and key/firmware files. */
    private fun buildPad(dev: android.view.InputDevice?): com.example.sdcardautoloadforandroidsetup.data.TapScripts.Pad {
        // 75m: the printed A button (Azahar asks for it to tell the layouts apart): from the controller's RetroArch profile in the
        // chosen layout (RetroPad "a" is the printed A), else the key the layout says.
        val layout = buttonLayout()
        val east = try {
            retroArch.findControllerProfile(access.resolve("RetroArch/autoconfig"), connectedControllers())
                ?.second?.let { com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.retroProfile(it, layout) }?.get("input_a_btn")?.toIntOrNull()
        } catch (_: Exception) { null } ?: com.example.sdcardautoloadforandroidsetup.data.ButtonLayoutRules.keyFor(layout, 'A')
        // The SD card's name as Android's folder picker shows it (e.g. "disk", "SD card"), for scripts that pick a card folder.
        val cardLabel = try {
            val root = _uiState.value.selectedVolume?.path
            val sm = getApplication<android.app.Application>().getSystemService(android.os.storage.StorageManager::class.java)
            root?.let { sm.getStorageVolume(it)?.getDescription(getApplication()) }
        } catch (_: Exception) { null } ?: _uiState.value.selectedVolume?.label.orEmpty()
        // Internal storage's name in the picker's side menu: the device's name on most handhelds, else "Internal storage".
        val internalLabels = try {
            val app = getApplication<android.app.Application>()
            val sm = app.getSystemService(android.os.storage.StorageManager::class.java)
            listOfNotNull(android.provider.Settings.Global.getString(app.contentResolver, "device_name"), android.os.Build.MODEL,
                sm.primaryStorageVolume.getDescription(app), "Internal storage")
        } catch (_: Exception) { listOf(android.os.Build.MODEL, "Internal storage") }.filter { it.isNotBlank() }.distinct()
        // Keys and firmware on the card, as folder names then file name, for scripts that pick a file.
        refreshStorageRoots() // 72p: every storage is looked through, whatever storage the games are on
        val sdRoot = _uiState.value.selectedVolume?.path
        // Review finding 17: only keys that an installed app this run may change needs (no 200 MB PS3 copy for nothing).
        val needed = FirmwareFinder.NEEDS.filter { (pkg, _) -> apkManager.isPackageInstalled(pkg) && mayChange(pkg) }.values.flatten().toSet()
        val files = if (sdRoot == null) emptyMap() else try {
            keyFiles(sdRoot).filterKeys { it !in FirmwareFinder.PICKED_ON_CARD || it in needed }.mapNotNull { (k, found) ->
                // 1 Jan 2027: 360 Bones takes Lossless.dll 3.3 but can't use it, so it isn't picked there (copyLossless says so).
                if (k == FirmwareFinder.LOSSLESS && !FirmwareFinder.hasReadyShaders(found)) return@mapNotNull null
                // Owner (test 68): PS3/Vita firmware from internal storage (Download, bios, a picked file) is used too; the
                // emulators' pickers then get a copy in the card's bios folder (the original stays where it is).
                val f = if (k !in FirmwareFinder.PICKED_ON_CARD) found
                    else if (com.example.sdcardautoloadforandroidsetup.data.RomFolders.isInternal(sdRoot.absolutePath)) firmwareInDownload(k, found, sdRoot) ?: return@mapNotNull null
                    else firmwareOnCard(k, found, sdRoot) ?: return@mapNotNull null
                val rel = f.absolutePath.removePrefix(sdRoot.absolutePath).trim('/')
                if (rel == f.absolutePath.trim('/') || rel.isEmpty()) null else k to rel.split('/')
            }.toMap()
        } catch (_: Exception) { emptyMap() } + xboxBiosForPicker(sdRoot)
        return com.example.sdcardautoloadforandroidsetup.data.TapScripts.Pad(dev?.name.orEmpty(), east, cardLabel, files, sdRoot?.absolutePath.orEmpty(),
            gamertag = prefs.getString("gamertag", "").orEmpty(), turnipZip = turnipZip, dpadOnly = isDpadOnly(dev), internalLabels = internalLabels,
            removableLabels = removableLabels(), volumeLabels = volumeLabels(), noPad = dev == null)
    }

    /** 72v (REVIEW_FABLE_29NOV_FLIP2 Fix A): each mounted removable volume's root -> its picker name, for a pick on a card that is not the games storage. */
    private fun volumeLabels(): Map<String, String> = try {
        val app = getApplication<android.app.Application>()
        app.getSystemService(android.os.storage.StorageManager::class.java).storageVolumes
            .filter { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }
            .mapNotNull { v ->
                val dir = (if (android.os.Build.VERSION.SDK_INT >= 30) v.directory else v.uuid?.let { File("/storage/$it") }) ?: return@mapNotNull null
                v.getDescription(app)?.takeIf { it.isNotBlank() }?.let { dir.absolutePath.trimEnd('/') to it }
            }.toMap()
    } catch (_: Exception) { emptyMap() }

    /** 72p (Flip 2 72o): every mounted removable volume's name as the picker shows it ("disk", "SD card"), chosen or not. */
    private fun removableLabels(): List<String> = try {
        val app = getApplication<android.app.Application>()
        app.getSystemService(android.os.storage.StorageManager::class.java).storageVolumes
            .filter { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }
            .mapNotNull { it.getDescription(app)?.takeIf { d -> d.isNotBlank() } }.distinct()
    } catch (_: Exception) { emptyList() }

    /**
     * 72p (Flip 2 72o: "BIOS looked for in: /storage/emulated/0/BIOS, /storage/emulated/0/Download" with the PS2 BIOS and Vita
     * PUPs on the card): BIOS, keys and firmware are looked for on internal storage AND every mounted removable volume, the
     * games storage first, whichever storage the user chose for the games.
     */
    private fun refreshStorageRoots() {
        val roots = try {
            val app = getApplication<android.app.Application>()
            val removable = app.getSystemService(android.os.storage.StorageManager::class.java).storageVolumes
                .filter { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }
                .mapNotNull { v -> (if (android.os.Build.VERSION.SDK_INT >= 30) v.directory else v.uuid?.let { File("/storage/$it") })?.takeIf { it.isDirectory } }
            com.example.sdcardautoloadforandroidsetup.data.Build72cRules.storageRoots(File("/storage/emulated/0"), removable)
        } catch (_: Exception) { listOf(File("/storage/emulated/0")) }
        com.example.sdcardautoloadforandroidsetup.data.BiosFolders.internalRoots = roots
        FirmwareFinder.internalRoots = roots
    }

    init { refreshStorageRoots() } // 72p: the Ready page's BIOS/firmware search sees every storage too

    /**
     * Build 71 (X1 Box): its MCPX and flash BIOS, both or neither (matched by MD5, set "xbox"), placed where Android's file
     * picker reaches them (the card as they are, or a copy in the card's bios folder; no card: a copy in Download), as
     * folder names then file name under [sdRoot]. Only when X1 Box is installed and may be changed this run.
     */
    private fun xboxBiosForPicker(sdRoot: File?): Map<String, List<String>> {
        val tp = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        if (sdRoot == null || !apkManager.isPackageInstalled(tp.X1BOX) || !mayChange(tp.X1BOX)) return emptyMap()
        return try {
            val m = biosDeployer.scan(sdRoot, manifest).matches["xbox"].orEmpty()
            val mcpx = m.firstOrNull { it.targetName.equals("mcpx_1.0.bin", true) }?.file
            val flash = m.firstOrNull { it.targetName.equals("Complex_4627.bin", true) }?.file
            if (mcpx == null || flash == null) return emptyMap()
            val inside = com.example.sdcardautoloadforandroidsetup.data.RomFolders.isInternal(sdRoot.absolutePath)
            val out = mapOf(tp.X1_MCPX to mcpx, tp.X1_FLASH to flash).mapNotNull { (k, f) ->
                val t = (if (inside) firmwareInDownload(k, f, sdRoot) else firmwareOnCard(k, f, sdRoot)) ?: return@mapNotNull null
                val rel = t.absolutePath.removePrefix(sdRoot.absolutePath).trim('/')
                if (rel.isEmpty() || rel == t.absolutePath.trim('/')) null else k to rel.split('/')
            }.toMap()
            if (out.size == 2) { addLog("X1 Box: Xbox BIOS found (${mcpx.absolutePath}, ${flash.absolutePath})"); out } else emptyMap()
        } catch (_: Exception) { emptyMap() }
    }

    /** Game controllers Android can see right now (the handheld's built-in controls included). */
    private fun connectedControllers(): List<RetroArchSetup.Controller> =
        android.view.InputDevice.getDeviceIds().toList().mapNotNull { android.view.InputDevice.getDevice(it) }
            .filter { d ->
                !d.isVirtual && ((d.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD ||
                    (d.sources and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK)
            }
            .let { l -> val pad = builtInPad()?.id; l.sortedBy { it.id != pad } } // build 71: the chosen pad first (M6)
            .map { RetroArchSetup.Controller(it.name, it.vendorId, it.productId) }

    /** When [pkg] was installed (changes on reinstall), so "opened once" is remembered per install. */
    /** The app's first-run tap script finished for its current install (its "by hand" steps are done). */
    /** [f] for [key] as a file on the card (copied into its bios folder when it is elsewhere), logged once per copy. */
    private fun firmwareOnCard(key: String, f: File, sdRoot: File): File? {
        if (f.absolutePath.startsWith(sdRoot.absolutePath.trimEnd('/') + "/")) return f
        val t = FirmwareFinder.toCard(f, sdRoot) { a, b ->
            try { a.copyTo(b, overwrite = false); true } catch (_: Exception) {
                // No direct write to the card: the shell copies it (never a move).
                ShizukuShell.run("cp ${ShizukuShell.q(a.absolutePath)} ${ShizukuShell.q(b.absolutePath)} && { chmod 666 ${ShizukuShell.q(b.absolutePath)}; true; }").ok
            }
        }
        if (t == null) { addLog("${FirmwareFinder.LABELS[key] ?: key}: couldn't copy ${f.absolutePath} to the card's bios folder" + (FirmwareFinder.lastProblem?.let { " ($it)" } ?: "") + ", so its emulators' pickers can't reach it", true); return null }
        if (prefs.getString("fwcopy_$key", null) != t.absolutePath) {
            prefs.edit().putString("fwcopy_$key", t.absolutePath).apply()
            addLog("${FirmwareFinder.LABELS[key] ?: key}: using ${f.absolutePath}; a copy is on the card at ${t.absolutePath.removePrefix(sdRoot.absolutePath)} for the emulators' pickers (the original stays)")
        }
        return t
    }

    /** No card (run 69, fix 2): [f] for [key] directly in internal Download, where the file pickers' "Downloads" entry finds it. */
    private fun firmwareInDownload(key: String, f: File, internalRoot: File): File? {
        val t = FirmwareFinder.toDownload(f, internalRoot) { a, b ->
            try { a.copyTo(b, overwrite = false); true } catch (_: Exception) {
                ShizukuShell.run("cp ${ShizukuShell.q(a.absolutePath)} ${ShizukuShell.q(b.absolutePath)} && { chmod 666 ${ShizukuShell.q(b.absolutePath)}; true; }").ok
            }
        }
        if (t == null) { addLog("${FirmwareFinder.LABELS[key] ?: key}: couldn't put ${f.absolutePath} in Download" + (FirmwareFinder.lastProblem?.let { " ($it)" } ?: "") + ", so its emulators' pickers can't reach it", true); return null }
        if (t.absolutePath != f.absolutePath && prefs.getString("fwdl_$key", null) != t.absolutePath) {
            prefs.edit { putString("fwdl_$key", t.absolutePath) }
            addLog("${FirmwareFinder.LABELS[key] ?: key}: using ${f.absolutePath}; a copy is in ${t.absolutePath} for the emulators' pickers (the original stays)")
        }
        return t
    }

    /** Build 72c: the app's own data folders that exist now (pm clear removes them; its install time stays). */
    private fun appStatePaths(pkg: String): Set<String> = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.stateCandidates(pkg)
        .filter { rel -> try { isThere(access.resolve(rel)) } catch (_: Exception) { false } }.toSet()

    /**
     * The part marked [doneKey] is still set up: the data folders recorded with it are all there, its sentinel (when one was
     * left) is there, and (build 72j, Classic 72i: markers from older builds said "already done" after pm clear) the app's own
     * proof holds (RPCSX fw.json Installed; the app's own files in Android/data|media for apps that keep data there).
     */
    private fun appStateKept(pkg: String, doneKey: String): Boolean {
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        // Build 72k (Classic 72j: DuckStation controls failed after a clear, yet "already done" next run): a marker found cleared
        // is dropped at once, so a part that then fails is never "done" from its old marker.
        fun cleared(): Boolean {
            addLog("${nameOf(pkg)}: its data was cleared since it was set up, so it is set up again")
            clearedThisRun += pkg // 72l: every other part of this app is set up again too
            // 72k (DuckStation-clear): its first-launch marker too, so the next run opens it once again like a fresh install.
            // 72t (RP6 72s: PPSSPP "already tried once" after a pm clear, which keeps the install time): its one blind try and
            // its by-hand notes belonged to the old data.
            prefs.edit().remove(doneKey).remove("state_$doneKey").remove("sentinel_$doneKey").remove("partsentinel_$doneKey").remove("launched_$pkg")
                .remove("blindtried_$pkg").remove("tapdone_$pkg").apply()
            return false
        }
        // Build 72l (Classic 72k: DuckStation covers "already done" after the clear, its controls already set up again): once
        // one part of an app was found cleared this run, all its parts are.
        if (pkg in clearedThisRun) return cleared()
        // 72s (RP6 72r 2): X1 Box makes its Android/data folder only when a BIOS is picked, so that folder proves nothing: its
        // script runs again and its own screen decides (Game Library = "already set up", nothing pressed). Never "data cleared".
        if (pkg in r.STATE_BY_SCREEN) return false
        prefs.getStringSet("state_$doneKey", null)?.let { saved -> if (!r.stateKept(saved, appStatePaths(pkg))) return cleared() }
        val seen = legacyEntries(pkg)
        // A part's own sentinel (72k: one per part, left only when that part succeeded): gone after pm clear.
        if (prefs.getBoolean("partsentinel_$doneKey", false)) {
            val here = try { isThere(access.resolve("Android/data/$pkg/files/${r.sentinelName(doneKey, pkg)}")) } catch (_: Exception) { false }
            return if (here && seen.grant != false) true else cleared()
        }
        // An older marker (no sentinel of its own; 72j's shared ".rgf-setup-done" isn't trusted): the app's own proof as it was
        // before this run's scripts opened it (snapshot: Classic 72j/72k, DuckStation's controls re-made files and its psx grant).
        val proof = r.dataProof(pkg, doneKey, rpcsxFwJson(pkg), seen.files, seen.media, keepsDataOutside(pkg), seen.grant)
        if (proof == false) return cleared()
        return true
    }

    /** Build 72k/72l: an app's data as first read this run, before any of its scripts ran (files, media entries, DuckStation's grant). */
    private class AppSnapshot(val files: List<String>, val media: List<String>, val grant: Boolean?)
    private val legacyEntriesSeen = java.util.concurrent.ConcurrentHashMap<String, AppSnapshot>()
    private val clearedThisRun: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    private fun legacyEntries(pkg: String): AppSnapshot = legacyEntriesSeen.getOrPut(pkg) {
        fun entries(rel: String): List<String> = try {
            val d = access.resolve(rel)
            if (access.needsShizuku(d)) ShizukuShell.run("ls -A ${ShizukuShell.q(d.absolutePath)}").text.lines() else d.list()?.toList().orEmpty()
        } catch (_: Exception) { emptyList() }
        AppSnapshot(entries("Android/data/$pkg/files"), entries("Android/media/$pkg"), duckGrant(pkg))
    }

    /** Build 72o: apps whose version was logged this run (once each). */
    private val versionLogged: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    /** 1.0.1 language support: one "shown in English for this run" line per app. */
    private val languageLogged: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /**
     * 75v (RG405V: Anbernic ships DuckStation 0.1-4196, NetherSX2 1.4-2953, Dolphin 5.0-17269, PPSSPP 1.11.3): an installed app older than
     * every proven version is updated by the same route as "Update this handheld" (updateOne: same signer only, pm install -r, data kept,
     * never an uninstall), because its screens differ from what its steps were tested on.
     */
    private fun staleStock(pkg: String): Boolean {
        val proven = manifest.apps.firstOrNull { it.packageName == pkg }?.provenVersions.orEmpty()
        if (proven.isEmpty() || pkg in UPDATE_NEVER) return false
        val pi = try { app.packageManager.getPackageInfo(pkg, 0) } catch (_: Exception) { return false }
        val system = (pi.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0
        return com.example.sdcardautoloadforandroidsetup.data.Build75vRules.staleStock(pi.versionName.orEmpty(), proven, system)
    }

    private fun installedVersion(pkg: String): String = try { app.packageManager.getPackageInfo(pkg, 0).versionName.orEmpty() } catch (_: Exception) { "" }

    /**
     * Build 72o (review C4, H7): why an app's screen scripts must not run now, or null. Its version is logged once per run.
     * Not English: RGF reads every page in English (H7). A version not in manifest.json provenVersions: its pages may have
     * changed (Cocoon 3.11 -> 3.12, Console Launcher 8.9 -> 8.10 broke scripts in one day) (C4). One To do line each.
     */
    /** 1.0.1 (owner, 1 Dec): apps whose untested version's steps are being tried this run, with what to do if they stop. */
    private val untestedHint: MutableMap<String, String> = java.util.concurrent.ConcurrentHashMap()

    /** "; what to do" for an app whose untested version's steps stopped, or "". */
    private fun untestedSuffix(pkg: String): String = untestedHint[pkg]?.let { "; $it" }.orEmpty()

    /**
     * 75k-close (owner, 3 Dec: "if its an old obtainium, uninstall it and run again"; RP5 had 1.2.5): an Obtainium older than the
     * version its steps were tested on is removed and the newest installed fresh (the import replaces its app list anyway).
     * The newest APK is downloaded and checked FIRST, so a failed download never leaves the handheld without Obtainium.
     */
    private fun updateOldObtainium() {
        val rules = com.example.sdcardautoloadforandroidsetup.data.Build75kRules
        val pkg = AppDownloader.OBTAINIUM_PACKAGE
        var file: File? = null
        try {
            val have = installedVersion(pkg)
            val tested = manifest.apps.firstOrNull { it.packageName == pkg }?.provenVersions.orEmpty()
            if (!rules.olderThanTested(have, tested)) return
            val dir = File(app.getExternalFilesDir(null), "downloads").apply { mkdirs() }
            val res = downloader.resolve(downloader.obtainiumItself())
            val f = File(dir, "Obtainium-fresh.apk").also { file = it }
            downloader.downloadWithRetry(res.url, f) { n -> checkStop() }
            val info = apkManager.readApkFile(f)
            if (info?.packageName != pkg) { addLog("Obtainium $have is older than the tested ${tested.joinToString()}, but the newest download isn't Obtainium: left as it is", true); return }
            addLog(rules.removedLine(have, tested))
            ShizukuShell.run("am force-stop $pkg")
            val un = ShizukuShell.run("pm uninstall $pkg")
            if (!un.ok || !String(un.out).contains("Success")) { addLog("Obtainium: couldn't remove the old version (${(String(un.out) + un.err).trim().take(100)})", true); return }
            val err = kotlinx.coroutines.runBlocking { installApk(info, true) }
            if (err == null) addLog("Obtainium: installed the newest, ${installedVersion(pkg).ifEmpty { "unknown" }}") else addLog("Obtainium: the fresh install didn't work ($err)", true)
        } catch (e: RunStopped) { throw e } catch (e: Exception) { addLog("Obtainium: couldn't replace the old version (${why(e)})", true) }
        finally { try { file?.delete() } catch (_: Exception) {} }
    }

    private fun screenGate(pkg: String, name: String, blind: Boolean = false): String? {
        val r = com.example.sdcardautoloadforandroidsetup.data.Build72cRules
        val al = com.example.sdcardautoloadforandroidsetup.data.AppLocale
        val lang = al.systemLocale().language // the handheld's, not RGF's own (plan F9)
        // 1.0.1 language support (plan F1): a proven app on Android 13+ is switched to English for the run, read back.
        fun langProven(p: String) = p in r.LANGUAGE_PROVEN || (com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS && prefs.getBoolean("lang_test_all", false))
        val passes = !r.englishSystem(lang) && r.screensInThisLanguage(false, al.perAppSupported, langProven(pkg),
            // GammaOS fork: GammaOS's own apps are never changed, their language included.
            langProven(pkg) && al.perAppSupported && !com.example.sdcardautoloadforandroidsetup.data.GammaOs.isProtected(app, pkg) && al.english(pkg).let { it != com.example.sdcardautoloadforandroidsetup.data.AppLocale.Switch.FAILED })
        if (passes && languageLogged.add(pkg)) addLog("$name: shown in English for this run (this handheld is in $lang; put back after the run)")
        if (!r.englishSystem(lang) && !passes) {
            if (runTodoExtra.none { it.pkg == "" && it.text.startsWith(r.NOT_ENGLISH_TODO.take(30)) }) runTodoExtra += TodoItem("Language", "", r.NOT_ENGLISH_TODO)
            return "this handheld's language isn't English ($lang): RGF Setup reads app screens in English only"
        }
        val v = installedVersion(pkg)
        val proven = manifest.apps.firstOrNull { it.packageName == pkg }?.provenVersions.orEmpty()
        val ok = r.versionProven(v, proven)
        if (versionLogged.add(pkg)) addLog("$name: version ${v.ifEmpty { "unknown" }} " + when {
            proven.isEmpty() -> "(no proven versions listed: its steps run as before)"
            ok -> "(proven)"
            else -> "(not proven: RGF Setup knows ${proven.joinToString()})" })
        if (ok) { untestedHint.remove(pkg); return null }
        // 1.0.1 (owner, 1 Dec): an untested version still gets its usual steps (not blind key presses); a stop says what to do.
        // 75y (RG405V): the handheld's stock NetherSX2 (1.4-2953, another signing key, so it cannot be updated) has different screens and a folder
        // picker that picks the wrong folder; RGF Setup installs its own NetherSX2-Turnip builds, which are set up. A plain by-hand line, never red.
        if (com.example.sdcardautoloadforandroidsetup.data.Build75xRules.skipOldStock(pkg, v, proven)) {
            val line = r.versionLine(name, v, proven)
            if (runTodoExtra.none { it.pkg == pkg && it.text == line }) runTodoExtra += TodoItem(name, pkg, "$line: do its steps here by hand")
            return line
        }
        if (r.tryUntested(blind)) {
            if (pkg !in untestedHint) addLog(r.tryingLine(name, v, proven))
            untestedHint[pkg] = r.untestedStopHint(name, v, proven) // GammaOS fork: pass canUpdate = !GammaOs.isProtected(app, pkg)
            return null
        }
        val line = r.versionLine(name, v, proven) // 72q: older, newer or not tested, compared (RG557 72o Mupen 3.0.294 < 3.0.332)
        if (runTodoExtra.none { it.pkg == pkg && it.text == line }) runTodoExtra += TodoItem(name, pkg, "$line: do its steps here by hand")
        return line
    }

    private fun rpcsxFwJson(pkg: String): String? = if (pkg != RPCSX_PKG) null
        else try { String(access.readBytes(access.resolve("Android/data/$pkg/files/fw.json"))) } catch (_: Exception) { "" }

    /** Build 72k: RPCSX already set up says what it has (fw.json + its log's compiled modules), not only "already done". */
    private fun rpcsxDoneLine(): String? = try {
        val log = com.example.sdcardautoloadforandroidsetup.data.TapScripts.rpcsxLogLines() // 72l: grep, newest of files/cache and cache
        com.example.sdcardautoloadforandroidsetup.data.Build72cRules.rpcsxDoneLine(rpcsxFwJson(RPCSX_PKG).orEmpty(), log,
            com.example.sdcardautoloadforandroidsetup.data.TapScripts.rpcsxNotification())
    } catch (_: Exception) { null }

    /** Apps that keep their data in Android/data|media, where RGF can read it (manifest config folders, iiSU, RPCSX). */
    private fun keepsDataOutside(pkg: String): Boolean = pkg == IISU_PKG || pkg == RPCSX_PKG ||
        manifest.apps.any { it.packageName == pkg && com.example.sdcardautoloadforandroidsetup.data.Build72cRules.onlyAndroidData(pkg, it.configs) }

    /**
     * Build 72k (DuckStation-clear: its settings are private; nothing useful in its files folder): its saved access to the psx
     * games folder (Android keeps the grant; pm clear drops it). Null for other apps, or when there is no psx folder.
     */
    private fun duckGrant(pkg: String): Boolean? = if (pkg != "com.github.stenzek.duckstation") null else try {
        _uiState.value.selectedVolume?.path?.absolutePath?.let { PostChecks.holdsGamesFolder(pkg, it, "psx") }
    } catch (_: Exception) { null }

    /** Build 72k: this part's own dot-file in the app's files folder (only when that folder exists), left when the part succeeded. */
    private fun leaveDoneSentinel(pkg: String, doneKey: String): Boolean = try {
        val dir = access.resolve("Android/data/$pkg/files")
        if (!keepsDataOutside(pkg) || !isThere(dir)) false
        else { access.writeBytes(File(dir, com.example.sdcardautoloadforandroidsetup.data.Build72cRules.sentinelName(doneKey, pkg)), "RGF Setup".toByteArray()); true }
    } catch (_: Exception) { false }

    private fun tapDone(pkg: String): Boolean =
        apkManager.isPackageInstalled(pkg) && (prefs.getLong("tapdone_$pkg", -1L) == installTime(pkg) || configuredByOwner(pkg))

    /**
     * Apps whose own settings show they're already set up (e.g. by the owner before Golden Card),
     * so they aren't listed as "do by hand". Flycast: a game folder in emu.cfg.
     */
    private fun configuredByOwner(pkg: String): Boolean = when (pkg) {
        "com.flycast.emulator" -> try {
            ShizukuShell.run("grep -E '^Dreamcast.ContentPath = .+' /sdcard/Android/data/com.flycast.emulator/files/emu.cfg").code == 0
        } catch (_: Exception) { false }
        else -> false
    }

    /** The package a picker/pack id installs (the pack uses another id for RetroArch). */
    private fun installedPackageFor(id: String): String? = when (id) {
        "487343354" -> "com.retroarch.aarch64"
        ESDE_ID -> "org.es_de.frontend"
        else -> if (id.startsWith("link:")) null else id
    }

    private fun installTime(pkg: String): Long = try {
        app.packageManager.getPackageInfo(pkg, 0).firstInstallTime
    } catch (_: Exception) { 0L }

    private fun safeFileName(name: String) = name.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')

    /** 75p: grants and reads back All files access for a just-installed app whose list entry asks for it. */
    private fun grantAllFilesNow(pkg: String, shizuku: Boolean) {
        val a = manifest.apps.firstOrNull { it.packageName == pkg && it.grantAllFiles }
        if (a == null) { android.util.Log.i("GoldenCard", "All files access: $pkg has no grantAllFiles entry"); return }
        try {
            grantPermissions(a)
            val q = ShizukuShell.q(pkg)
            val back = String(ShizukuShell.run("appops get $q MANAGE_EXTERNAL_STORAGE").out).trim().lineSequence().firstOrNull { it.contains("MANAGE_EXTERNAL_STORAGE") } ?: ""
            val declared = String(ShizukuShell.run("dumpsys package $q | grep -c MANAGE_EXTERNAL_STORAGE").out).trim().toIntOrNull() ?: 0
            addLog("${a.name}: All files access: " + (back.ifEmpty { "not set" }) + (if (declared == 0) " (the app does not ask for All files access; it uses its own folder picker)" else ""))
        } catch (e: Exception) { addLog("${a.name}: All files access not set (${e.message})", true) }
    }

    private fun grantPermissions(a: AppEntry) {
        val p = ShizukuShell.q(a.packageName)
        if (a.grantAllFiles) {
            ShizukuShell.run("appops set $p MANAGE_EXTERNAL_STORAGE allow")
            ShizukuShell.run("pm grant $p android.permission.READ_EXTERNAL_STORAGE")
            ShizukuShell.run("pm grant $p android.permission.WRITE_EXTERNAL_STORAGE")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ShizukuShell.run("pm grant $p android.permission.POST_NOTIFICATIONS")
        }
    }

    /** True if the app has never been opened (its Android/data folder doesn't exist yet). */
    private fun needsFirstLaunch(a: AppEntry): Boolean {
        // Some apps (Azahar, X360 Mobile) never make the folder checked below; remember instead.
        // (Older builds stored a yes/no here; reading that as a number throws, so treat it as "not yet".)
        val launchedAt = try { prefs.getLong("launched_${a.packageName}", -1L) } catch (_: ClassCastException) { -1L }
        // Build 72k (DuckStation-clear: pm clear keeps the install time, so the app was never opened once again and showed its
        // setup wizard): an app that keeps its data only in Android/data and whose files folder is gone was cleared: open it once.
        if (launchedAt == installTime(a.packageName)) {
            val cleared = com.example.sdcardautoloadforandroidsetup.data.Build72cRules.onlyAndroidData(a.packageName, a.configs) &&
                !access.exists(access.resolve("Android/data/${a.packageName}/files"))
            // 72l: its first launch now remakes its files, so every part of it is judged cleared this run (not on the new files).
            if (cleared) clearedThisRun += a.packageName
            return cleared
        }
        val usesPrivate = a.configs.any { it.startsWith("Android/data/") } ||
            a.biosDirs.any { it.startsWith("Android/data/") } ||
            a.keys.any { it.to.startsWith("Android/data/") }
        // 30 Dec (new RG 47G1): Anbernic's built-in RetroArch comes with its files folder already made (per-game settings) but was never
        // opened, so it had no retroarch.cfg and got no controller or menu settings: it is opened once too.
        val files = access.resolve("Android/data/${a.packageName}/files")
        if (com.example.sdcardautoloadforandroidsetup.data.Build75xRules.retroArchNeverOpened(a.packageName, access.exists(files), access.exists(files.resolve("retroarch.cfg")))) return true
        if (!usesPrivate) return false
        return !access.exists(files)
    }

    /** Opens the app briefly so Android creates its folders and it writes its default settings. */
    private suspend fun firstLaunch(a: AppEntry) {
        val p = ShizukuShell.q(a.packageName)
        com.example.sdcardautoloadforandroidsetup.data.TapScripts.clearPermissionReview(a.packageName) // 74v (RP4 Pro)
        val launcher = com.example.sdcardautoloadforandroidsetup.data.TapScripts.launcherOf(a.packageName)
        // Off GammaOS's Dual-Stack list while it's open (else GammaOS closes RGF Setup; RG DS check, 1 Dec).
        val ok = com.example.sdcardautoloadforandroidsetup.data.GammaOs.offDualStack(a.packageName) {
            val r = if (launcher != null) com.example.sdcardautoloadforandroidsetup.data.MainScreen.start("-n ${ShizukuShell.q(launcher)}")
                else ShizukuShell.run("monkey -p $p -c android.intent.category.LAUNCHER 1")
            if (r.ok) { delay(6000); ShizukuShell.run("am force-stop $p") }
            else { noteDropped(); result(a.name, a.packageName, "first run", RunStatus.FAILED, "couldn't open it"); addLog("${a.name}: couldn't open it (${r.err})", true) }
            r.ok
        }
        if (!ok) return
        prefs.edit().putLong("launched_${a.packageName}", installTime(a.packageName)).apply()
        result(a.name, a.packageName, "first run", RunStatus.DONE)
        addLog("Opened ${a.name} once")
    }

    /**
     * 75k-close (RP5 run 75g: Azahar, Citra, Xendroid, NeoStation and RetroArch were still running after "SET UP FINISHED"):
     * every app this run started, by any path (scripts, first-run opens, RetroArch core install, settings writes), is
     * force-stopped when the run ends to free memory. Never RGF, never an app the run didn't start, never keepRunning or
     * parked apps (RPCSX/ARMSX3 compiles, JamesDSP).
     */
    @Volatile private var runStartedMs = 0L

    private fun closeAppsAfterRun() {
        try {
            val taps = com.example.sdcardautoloadforandroidsetup.data.TapScripts
            val rules = com.example.sdcardautoloadforandroidsetup.data.Build75kRules
            val launched = synchronized(taps.launchedThisRun) { taps.launchedThisRun.toSet() }
            if (!ShizukuShell.isReady) return
            // 75q safety net: launches the recorder never saw (helper process, other paths) are found by process start time.
            // 76h (RG405V, RG 55G1: Cemu and X360 Mobile were left running, started 20-30 s before the run's own start time): a 60 s margin, still only apps on RGF's list.
            val runAge = (System.currentTimeMillis() - runStartedMs) / 1000 + com.example.sdcardautoloadforandroidsetup.data.Build75xRules.CLOSE_MARGIN_SEC
            val net = if (runStartedMs > 0) rules.startedDuringRun(String(ShizukuShell.run("ps -A -o ETIME,NAME").out), runAge) else emptySet()
            val listed = pickerApps.map { pkgForId(it.id) }.toSet()
            val thirdParty = String(ShizukuShell.run("pm list packages -3").out).lineSequence()
                .map { it.trim().removePrefix("package:") }.filter { it.isNotBlank() }.toSet()
            val keep = taps.keepRunning.toSet() + taps.keepOpen + parkedApps.map { it.p.script.packageName }
            val list = rules.closeAll(launched, net, listed, keep, thirdParty, app.packageName)
            if (list.isEmpty()) return
            list.forEach { ShizukuShell.run("am force-stop $it") }
            addLog(rules.closedLine(list))
            if (com.example.sdcardautoloadforandroidsetup.data.Build75rRules.KEEP_UNTIL_END.any { it in list }) addLog(com.example.sdcardautoloadforandroidsetup.data.Build75rRules.RETROARCH_LINE)
        } catch (e: Exception) { addLog("Couldn't close the apps this run opened (${why(e)})", true) }
    }

    private fun bringSelfToFront() {
        val ms = com.example.sdcardautoloadforandroidsetup.data.MainScreen
        val r = ms.start("-n ${ShizukuShell.q(ms.selfComponent(app.packageName))}")
        val said = (r.text + "\n" + r.err)
        if (said.contains("Error", ignoreCase = true) || said.contains("does not exist", ignoreCase = true)) {
            val why = said.lineSequence().firstOrNull { it.contains("rror") || it.contains("exist") }?.trim()?.take(160) ?: "am start refused"
            addLog("RGF Setup couldn't bring itself to the front ($why)", true)
        }
        com.example.sdcardautoloadforandroidsetup.data.GammaOs.moveSelfToMainScreen(app) // RG DS: onto GammaOS's main (top) screen
    }

    /** Waits up to [ms] until RGF Setup's own window has the input focus (not a picker, not another app). */
    private suspend fun waitSelfInFront(ms: Long = 5_000): Boolean {
        val end = System.currentTimeMillis() + ms
        while (true) {
            val yes = try { com.example.sdcardautoloadforandroidsetup.data.TapScripts.inFront(app.packageName, orPicker = false,
                mainDisplay = com.example.sdcardautoloadforandroidsetup.data.GammaOs.mainDisplay(app)) } catch (_: Exception) { false }
            if (yes) return true
            if (System.currentTimeMillis() >= end) return false
            kotlinx.coroutines.delay(400)
        }
    }

    // ---------------- Build 71 (RUN70 M16): "Your folders" ----------------

    /** One "Your folders" row: [kind] games, bios or fw; what was found, in plain words. */
    data class FolderRow(val kind: String, val title: String, val path: String, val detail: String, val confirmed: Boolean)

    private fun storageWords(path: String): String =
        if (RomFolders.isInternal(path)) "internal storage" else "the SD card"

    /** A folder the user picked with Android's folder picker, as a plain path (RGF Setup has All files access). */
    private fun treePath(uri: android.net.Uri): String? = try {
        val id = android.provider.DocumentsContract.getTreeDocumentId(uri)
        val vol = id.substringBefore(':'); val rel = id.substringAfter(':', "")
        (if (vol == "primary") RomFolders.INTERNAL else "/storage/$vol") + (if (rel.isNotEmpty()) "/$rel" else "")
    } catch (_: Exception) { null }

    /** "Change" on a "Your folders" row: that folder is used for [kind] from now on (searching stays as the fallback). */
    fun confirmFolder(kind: String, uri: android.net.Uri) { viewModelScope.launch(Dispatchers.IO) { confirmFolderNow(kind, uri) } }

    /** Off the main thread: a games pick is checked against the folder the search finds (a walk of the storage). */
    private fun confirmFolderNow(kind: String, uri: android.net.Uri) {
        var path = treePath(uri)
        _uiState.update { it.copy(folderNote = "") }
        if (path == null || !File(path).isDirectory) { addLog("Your folders: that folder can't be used from where it is; pick one on the SD card or internal storage", true); return }
        if (kind == "games") {
            val picked = File(path)
            val found = RomFolders.foundWithoutPick(RomFolders.rootOf(picked)) ?: _uiState.value.selectedVolume?.path?.absolutePath?.let { RomFolders.foundWithoutPick(it) }
            val pick = RomFolders.gamesPick(picked, found)
            if (pick.folder == null) {
                val note = if (pick.why == RomFolders.Why.APP_FOLDER) "${picked.name} is an emulator's own folder, not your games. Your games are still taken from ${found?.absolutePath}."
                    else "There are no games in ${picked.name}. Your games are still taken from ${found?.absolutePath}."
                prefs.edit { remove("confirmed_games") }
                addLog("Your folders: $path not used: $note")
                _uiState.update { it.copy(folderNote = note) }
                applyConfirmedFolders(); refreshYourFolders()
                return
            }
            if (pick.folder.absolutePath != picked.absolutePath) {
                addLog("Your folders: $path picked; the folder with all your systems is ${pick.folder.absolutePath}")
                path = pick.folder.absolutePath
            }
        }
        prefs.edit { putString("confirmed_$kind", path) }
        addLog("Your folders: ${when (kind) { "games" -> "games"; "bios" -> "BIOS"; else -> "keys and firmware" }} folder is now $path")
        applyConfirmedFolders()
        refreshYourFolders()
        _uiState.value.selectedVolume?.let { v -> viewModelScope.launch(Dispatchers.IO) { if (!_uiState.value.isRunning) reloadCard(v.path) } }
    }

    /** Puts the confirmed games and BIOS folders where every lookup goes through (RomFolders.romsRoot, BiosFolders). */
    @Synchronized private fun applyConfirmedFolders() {
        RomFolders.forgetDeeper() // 72s (S3): the deep search looks again (folders may have been made or moved)
        var g = prefs.getString("confirmed_games", null)?.takeIf { File(it).isDirectory }
        // 26 Dec: an emulator's own folder confirmed by an older version (1.0.4 took any folder) is let go when the games are elsewhere.
        if (g != null && RomFolders.isAppFolder(File(g).name)) {
            val found = try { RomFolders.foundWithoutPick(RomFolders.rootOf(File(g))) } catch (_: Exception) { null }
            if (RomFolders.gamesPick(File(g), found).folder == null) {
                prefs.edit { remove("confirmed_games") }
                addLog("Your folders: ${g} is an emulator's own folder; games are taken from ${found?.absolutePath} again")
                g = null
            }
        }
        RomFolders.confirmed = if (g == null) emptyMap() else mapOf(RomFolders.rootOf(File(g)) to g)
        com.example.sdcardautoloadforandroidsetup.data.BiosFolders.confirmed = prefs.getString("confirmed_bios", null)?.takeIf { File(it).isDirectory }
    }

    /** The confirmed keys and firmware folder's files (key -> path), or none. */
    private fun confirmedFirmware(): Map<String, String> {
        val d = prefs.getString("confirmed_fw", null)?.let { File(it) }?.takeIf { it.isDirectory } ?: return emptyMap()
        return try { FirmwareFinder.inFolder(d).mapValues { it.value.absolutePath } } catch (_: Exception) { emptyMap() }
    }

    /** Build 72c C12: the packages this run covers (its ticked apps, and the installed apps it may change). */
    private fun folderMapPackages(): Set<String> =
        (_uiState.value.pickerSelected + prefs.getStringSet("run_ids", emptySet()).orEmpty()).map(::pkgForId).toSet() +
            manifest.apps.filter { installed(it.packageName) && mayChange(it.packageName) }.map { it.packageName }

    /** Build 72c C12: builds (and logs once) the run's folder map; missing system folders are made empty. */
    private fun buildFolderMap(card: String) {
        val fm = com.example.sdcardautoloadforandroidsetup.data.FolderMap
        fm.current = emptyMap()
        val map = try { fm.build(card, fm.systemsFor(folderMapPackages()), create = true) } catch (e: Exception) { addLog("Folder map: couldn't be made (${why(e)})", true); return }
        fm.current = map
        if (map.isNotEmpty()) addLog(fm.logLine(map))
        fm.madeWords(map).forEach { addLog("Your folders: $it") }
    }

    /** Works out the three "Your folders" rows (games, BIOS, keys and firmware) for the Ready page. */
    fun refreshYourFolders() {
        viewModelScope.launch(Dispatchers.IO) {
            val rows = try {
                applyConfirmedFolders()
                val card = _uiState.value.selectedVolume?.path ?: return@launch
                val games = RomFolders.frontEndRoot(card.absolutePath) ?: RomFolders.romsRoot(RomFolders.INTERNAL)
                val systems = games?.let { g -> RomFolders.ALIASES.keys.associateWith { RomFolders.gameCount(RomFolders.findIn(RomFolders.rootOf(g), it)) }.filterValues { it > 0 } }.orEmpty()
                val gamesRow = FolderRow("games", "Games", games?.absolutePath.orEmpty(),
                    if (games == null) "No games folder found yet" else "${games.absolutePath.removePrefix(RomFolders.rootOf(games)).trim('/')} on ${storageWords(games.absolutePath)}: " +
                        (if (systems.isEmpty()) "no games in it yet" else "systems with games: ${systems.size} (" + systems.entries.sortedByDescending { it.value }.take(6).joinToString { "${romLabel(it.key).substringBefore(" (")} ${it.value}" } + ")"),
                    prefs.getString("confirmed_games", null) != null)
                val bios = com.example.sdcardautoloadforandroidsetup.data.BiosFolders.dir(card)
                val report = _uiState.value.biosReport
                val have = report.filter { it.satisfied }.map { it.name.substringBefore(" (") }
                val miss = report.filter { !it.satisfied && it.required }.map { it.name.substringBefore(" (") }
                val biosRow = FolderRow("bios", "BIOS", bios?.absolutePath.orEmpty(),
                    (if (bios == null) "No BIOS folder found" else "${bios.absolutePath.removePrefix(RomFolders.rootOf(bios)).trim('/')} on ${storageWords(bios.absolutePath)}") +
                        (if (have.isNotEmpty()) "; found: " + have.joinToString() else "") + (if (miss.isNotEmpty()) "; missing: " + miss.joinToString() else ""),
                    prefs.getString("confirmed_bios", null) != null)
                val found = keyFiles(card)
                val fwDir = prefs.getString("confirmed_fw", null)
                val fwFound = FirmwareFinder.LABELS.keys.filter { it in found }
                val fwMiss = FirmwareFinder.LABELS.keys.filter { it !in found && it != "title.keys" && it != FirmwareFinder.LOSSLESS }
                val fwRow = FolderRow("fw", "Keys and firmware", fwDir ?: found.values.firstOrNull()?.parent.orEmpty(),
                    (if (fwDir != null) "${fwDir.removePrefix(RomFolders.rootOf(File(fwDir))).trim('/')} on ${storageWords(fwDir)}" else if (found.isEmpty()) "None found yet" else "Found where they are (" + found.values.map { it.parent.orEmpty() }.distinct().take(2).joinToString { it.removePrefix(RomFolders.rootOf(File(it))).trim('/') } + ")") +
                        (if (fwFound.isNotEmpty()) "; found: " + fwFound.joinToString() else "") + (if (fwMiss.isNotEmpty()) "; missing: " + fwMiss.joinToString() else ""),
                    fwDir != null)
                // Build 72c C12: the system folders the ticked apps need that aren't there yet (made empty at Start).
                val fm = com.example.sdcardautoloadforandroidsetup.data.FolderMap
                val toMake = try { fm.madeWords(fm.build(card.absolutePath, fm.systemsFor(folderMapPackages()), create = false), "will make") } catch (_: Exception) { emptyList() }
                // 29 Dec: games found by their files, outside the console's own folder ("Switch: /storage/…/Secret console/GAMES").
                val byFiles = systems.keys.mapNotNull { s -> RomFolders.findIn(card.absolutePath, s)?.takeIf { it.absolutePath != RomFolders.findNamed(card.absolutePath, s)?.absolutePath }?.let { "${romLabel(s)}: ${it.absolutePath.removePrefix(RomFolders.rootOf(it)).trim('/')} on ${storageWords(it.absolutePath)}" } }
                val more = byFiles + toMake
                listOf(if (more.isEmpty()) gamesRow else gamesRow.copy(detail = gamesRow.detail + "; " + more.joinToString("; ")), biosRow, fwRow)
            } catch (e: Exception) { addLog("Your folders: couldn't look (${why(e)})", true); return@launch }
            _uiState.update { it.copy(yourFolders = rows) }
            _uiState.value.selectedVolume?.path?.let { refreshLift(it) }
        }
    }

    // ---------------- Capture ----------------

    fun captureSettings() {
        val volume = _uiState.value.selectedVolume ?: run { addLog("Choose a storage volume first", true); return }
        val sdRoot = volume.path
        val profile = AppManifest.deviceProfileName()

        runExclusive("Capturing") {
            addLog("=== CAPTURE apps and settings from this handheld as '$profile' ===")
            if (!ShizukuShell.isReady) addLog("Shizuku isn't running: settings inside Android/data will be skipped", true)
            var appsSaved = 0
            try {
                // Capture replaces this model's saved setup: keep the old one first. No copy, no capture.
                val before = File(sdRoot, "AutoSetup/configs/$profile")
                if (before.isDirectory) {
                    val keep = File(sdRoot, "AutoSetup/backups/${configDeployer.newBackupStamp()}/configs/$profile")
                    if (!before.copyRecursively(keep, overwrite = true)) throw IllegalStateException("couldn't back up the old saved setup")
                    addLog("Kept the old saved setup in ${keep.relativeTo(sdRoot).path}")
                }
                // Apps: copy every installed app from the list onto the card.
                val installed = manifest.apps.filter { apkManager.isPackageInstalled(it.packageName) }
                var apkCount = 0
                for ((i, a) in installed.withIndex()) {
                    checkStop()
                    _uiState.update { it.copy(runningLabel = "Saving app ${a.name} (${i + 1}/${installed.size})") }
                    val err = apkManager.saveInstalledApk(a.packageName, a.id, sdRoot)
                    if (err == null) apkCount++ else addLog("${a.name}: couldn't save APK: $err", true)
                }
                addLog("Saved $apkCount app(s) to AutoSetup/apks/")
                manifest.apps.filter { !apkManager.isPackageInstalled(it.packageName) }
                    .forEach { addLog("${it.name} isn't installed here, so its APK wasn't saved", true) }
                apkManager.saveSelf(sdRoot)?.let { addLog("Couldn't save this setup app to the card: $it", true) }
                    ?: addLog("Saved this setup app as RGFSetup.apk on the card")

                // Settings.
                for (a in manifest.apps.filter { !it.installOnly && apkManager.isPackageInstalled(it.packageName) }) {
                    checkStop()
                    _uiState.update { it.copy(runningLabel = "Capturing ${a.name}") }
                    if (ShizukuShell.isReady) ShizukuShell.run("am force-stop ${ShizukuShell.q(a.packageName)}")
                    if (configDeployer.capture(a, sdRoot, manifest, profile, access, log) > 0) appsSaved++
                }
                addLog("Saved settings for $appsSaved app(s) to AutoSetup/configs/$profile/")
                addLog("Tip: copy that folder to AutoSetup/configs/default/ to use it on handhelds with no profile of their own.")
            } catch (e: Exception) {
                addLog("Capture stopped: ${e.localizedMessage}", true)
            }
            reloadCard(sdRoot)
        }
    }

    // ---------------- helpers ----------------

    /** Android version name for an SDK level (33 -> "13"). */
    private fun androidVersionFor(sdk: Int): String = when (sdk) {
        29 -> "10"; 30 -> "11"; 31, 32 -> "12"; 33 -> "13"; 34 -> "14"; 35 -> "15"; 36 -> "16"; else -> "SDK $sdk" }

    /**
     * Adds a line to the on-screen log, to Android's log (tag GoldenCard, readable with adb logcat)
     * and to files/setup-log.txt in this app's folder, so it survives the app being closed.
     */
    /** Build 72b item 9: AutoSetup/setup-log-live.txt on the card while a run goes on (null = no run). */
    @Volatile private var liveLog: File? = null

    fun addLog(message: String, isError: Boolean = false) {
        val entry = ConsoleLogEntry(timeFormat.format(Date()), message, isError)
        _uiState.update { it.copy(logs = (it.logs + entry).takeLast(300)) } // 72s (RP6 72r 3): fewer lines held; the whole log is on file
        if (isError) android.util.Log.w(LOG_TAG, message) else android.util.Log.i(LOG_TAG, message)
        try {
            val f = File(app.getExternalFilesDir(null), "setup-log.txt")
            if (f.length() > 2L * 1024 * 1024) f.renameTo(File(f.parentFile, "setup-log.old.txt"))
            val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            f.appendText("$day ${entry.timestamp} ${if (isError) "ERROR " else ""}$message\n")
        } catch (_: Exception) {
        }
        // Build 72b item 9 (RP6: Android closed RGF Setup mid-run, no log on the card): during a run every line also goes
        // straight to the card, so a killed run still leaves its log there.
        liveLog?.let { f -> try { f.appendText(scrub("${entry.timestamp} ${if (isError) "ERROR " else ""}$message") + "\n") } catch (_: Exception) {} }
    }

    companion object {
        /**
         * 23 Dec (owner: the aPS3e reason was "way too long"): a result reason for the screen. Each "; " part is kept, but a screen
         * dump inside it (text joined with " | ") is cut off where its bracket or quote starts, and a part is never over 160 letters.
         * The full text goes to the log.
         */
        fun shortReason(full: String): String = full.split("; ").joinToString("; ") { part ->
            var s = part
            val bar = s.indexOf(" | ")
            if (bar > 0) {
                val cut = maxOf(s.lastIndexOf(" (", bar), s.lastIndexOf(" at \"", bar))
                s = if (cut > 20) s.substring(0, cut).trimEnd(',', ':') else s.substring(0, bar)
            }
            if (s.length > 160) s.take(157).substringBeforeLast(' ') + "…" else s
        }
        const val LOG_TAG = "GoldenCard"

        /** Screen state shared by every copy of the screen, for as long as the app process lives. */
        private val sharedState = MutableStateFlow(DashboardUiState())

        /** Set Up and Capture run here, not in the screen's scope, so closing the screen doesn't stop them. */
        /** True while Set Up or Capture has the handheld. */
        private val busy = java.util.concurrent.atomic.AtomicBoolean(false)

        private val runScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

        @Volatile private var sharedPickerApps: List<ObtainiumApp> = emptyList()

        // ---- The run in progress or being asked about: shared, so a re-created screen sees the same run. ----

        /** The run waiting on each question (RetroAchievements, the user's own apps, Cannoli, the user's own APKs). */
        @Volatile private var pendingRun: (() -> Unit)? = null
        @Volatile private var pendingOwned: (() -> Unit)? = null
        @Volatile private var pendingCannoli: (() -> Unit)? = null
        @Volatile private var pendingTerms: (() -> Unit)? = null
        @Volatile private var pendingOwn: (() -> Unit)? = null

        /** Apps this run must not change: the user had them before Golden Card and wants them left alone. */
        @Volatile private var protectedApps: Set<String> = emptySet()

        /** Set Up limited to these packages (its scope); null = the whole handheld. */
        @Volatile private var onlyPackages: Set<String>? = null
        /** Build 72j: the wizard's app list was changed by hand, so its ticks are exactly what a wizard run covers. */
        const val PICKS_EXACT = "picks_exact"

        /** "Set up only the ticked apps": scripts that were already done are run again. */
        @Volatile private var redoScripts = false

        /** This run only downloads and installs. */
        @Volatile private var installOnlyRun = false
        /** 72u: the run's own storage answers and confirmed games folder (prefs keys). */
        private const val RUN_ROM_PLACES = "run_rom_places"
        private const val RUN_GAMES_FOLDER = "run_games_folder"
        /** An "Update this handheld" run: installed apps on the list are updated, not skipped. */
        @Volatile private var updateRun = false

        /** This run's look choices, fixed at the start; null = leave every app's look as it is. */
        @Volatile private var runLook: RetroArchSetup.Look? = null

        /** This run also sets the emulators' resolutions for the chip and screen. */
        @Volatile private var runResolution = false

        /** The user's own apps they ticked to be set up too. */
        @Volatile private var allowedOwned: Set<String> = emptySet()

        /** This run may install matching APKs the user already has. Only after they said so. */
        @Volatile private var useOwnApks = false
        /** The questions before a run were answered in this session: Continue keeps those answers. */
        @Volatile private var answersKept = false

        /** File name in Download/ of the newest Mr Purple Turnip, once fetched this run ("" = none). */
        @Volatile private var turnipZip: String = ""

        /** RetroArch's packs being fetched in the background during this run. */
        @Volatile private var packFetch: RetroArchSetup.PackFetch? = null
        @Volatile private var corePrefetch: com.example.sdcardautoloadforandroidsetup.data.RetroArchCores.Prefetch? = null

        /** Ticked apps this run can't install, known before it starts. */
        @Volatile private var plannedSkips: List<RunResult> = emptyList()

        /** This run's backup folder name ("" = no run). */
        @Volatile private var runStamp: String = ""

        /** The run started with a shell (Shizuku or Wireless debugging), and it went away at some point. */
        @Volatile private var runHadShell = false
        @Volatile private var connectionDropped = false

        /** How often this run started the tap helper again. */
        @Volatile private var helperStarts = 0
        private const val MAX_HELPER_STARTS = 5

        /** Script notes that mean "run it again once this is on the card". */
        // An empty games folder counts as done on Results, but gets no marker either: the step runs again once games are added.
        private val MISSING_ON_CARD = Regex("folder wasn't set|isn't on the card|wasn't found on this handheld|Games folder empty: ")

        private const val STOPPING = "Stopping after the current step"
        private const val NOT_THERE = "ran, but the result isn't there"

        private const val DAIJISHO = "com.magneticchen.daijishou"
        private const val GOPHER64 = "io.github.gopher64.gopher64"
        private const val DOLPHIN = "org.dolphinemu.dolphinemu"
        private const val DOLPHIN_HANDHELD = "org.dolphinemu.handheld"
        /** YabaSanshiro builds: 2 Pro (Play Store), Pro and the free one (uoyabause). */
        private val YABA_PKGS = listOf("org.devmiyax.yabasanshioro2.pro", "org.uoyabause.uranus.pro", "org.uoyabause.android")
        private val YABA_BIOS = Regex("(?i)^(sega_101|mpr-17933|mpr-18100|sega1003|saturn_bios|sega_100)[.]bin$")
        private const val VITA3K = "org.vita3k.emulator"
        private const val NO_TURNIP = "installed and set up; no Turnip driver (this handheld's GPU isn't Adreno)"
    }

    private fun step(id: String, status: StepStatus, details: String = "") {
        _uiState.update { s ->
            s.copy(steps = s.steps.map { if (it.id == id) it.copy(status = status, details = details) else it })
        }
    }
}
