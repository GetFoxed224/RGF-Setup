package com.example.sdcardautoloadforandroidsetup.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.sdcardautoloadforandroidsetup.BuildConfig
import com.example.sdcardautoloadforandroidsetup.R
import com.example.sdcardautoloadforandroidsetup.data.AdbWireless
import com.example.sdcardautoloadforandroidsetup.data.DeviceInfo
import com.example.sdcardautoloadforandroidsetup.data.Preflight
import com.example.sdcardautoloadforandroidsetup.data.PServer
import com.example.sdcardautoloadforandroidsetup.data.RetroArchSetup
import com.example.sdcardautoloadforandroidsetup.data.ShizukuShell
import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import com.example.sdcardautoloadforandroidsetup.model.ShizukuState
import com.example.sdcardautoloadforandroidsetup.model.StepStatus
import com.example.sdcardautoloadforandroidsetup.ui.theme.AppIcon
import com.example.sdcardautoloadforandroidsetup.ui.theme.GlowBar
import com.example.sdcardautoloadforandroidsetup.ui.theme.GlowLine
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldChip
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldOutlinedButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTag
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldenTheme
import com.example.sdcardautoloadforandroidsetup.ui.theme.JetBrainsMono
import com.example.sdcardautoloadforandroidsetup.ui.theme.NightSky
import com.example.sdcardautoloadforandroidsetup.ui.theme.contentColumn
import com.example.sdcardautoloadforandroidsetup.ui.theme.focusRing
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink
import com.example.sdcardautoloadforandroidsetup.ui.theme.readableRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The run/done page; the ViewModel jumps here when a run starts. */
const val WIZARD_RUN_PAGE = 9

private const val PAGE_COUNT = 10
private val PAGE_TITLES = listOf("Welcome", "Access", "How", "Tidy the card", "Systems", "Look and feel",
    "Accounts and extras", "Front end", "Ready", "Setting up")
private val OPTIONAL_PAGES = setOf(3, 5, 6)

/** Tester builds leave out "Tidy the card" (page 3): it moves files and hasn't been tried on enough cards. */
private val SKIP_TIDY = !BuildConfig.TEST_HOOKS
private val SHOWN_PAGES = (0 until PAGE_COUNT).filterNot { SKIP_TIDY && it == 3 }

/** Next page after [page]; Restore skips Systems (4) and Front end (7). */
private fun nextPage(page: Int, restore: Boolean): Int = when {
    SKIP_TIDY && page == 2 -> if (restore) 5 else 4
    restore && page == 3 -> 5
    restore && page == 6 -> 8
    else -> page + 1
}

private fun prevPage(page: Int, restore: Boolean): Int = when {
    SKIP_TIDY && (page == 4 || restore && page == 5) -> 2
    restore && page == 5 -> 3
    restore && page == 8 -> 6
    else -> page - 1
}

@Composable
fun WizardScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    LocalView.current.keepScreenOn = state.isRunning
    // Set Up asks for RetroArch's folder during a run (the tap helper picks it in the picker).
    val retroArchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> viewModel.setRetroArchFolder(uri) }
    var asked by rememberSaveable { mutableStateOf(state.requestRetroArchFolder) }
    LaunchedEffect(state.requestRetroArchFolder) {
        if (state.requestRetroArchFolder > asked) { asked = state.requestRetroArchFolder; try { retroArchPicker.launch(state.retroArchStart?.let { android.net.Uri.parse(it) }) } catch (_: Exception) {} }
    }
    // The button presser sends Back during a run; one that lands here must not close Golden Card.
    BackHandler(enabled = state.isRunning) {}
    if (state.pickerOpen) {
        AppPickerScreen(state, viewModel)
        return
    }
    val page = if (state.isRunning && (state.settingUp || state.resultsOpen)) WIZARD_RUN_PAGE else state.wizardPage.coerceIn(0, PAGE_COUNT - 1)
    val restore = !state.fromScratch
    val onRunPage = page == WIZARD_RUN_PAGE

    BackHandler(enabled = page > 0 && !state.isRunning) {
        viewModel.wizardGo(if (onRunPage) 0 else prevPage(page, restore))
    }
    LaunchedEffect(page) { if (page == 3) viewModel.refreshTidyPlan(); if (page == 8) viewModel.refreshRomPlaces() }
    val preflight = if (page == 8) rememberPreflight(state, viewModel) else null
    val short = shortScreen()
    // Every page opens at its top (the one list kept the last page's scroll).
    val pageList = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(page) { pageList.scrollToItem(0) }

    Box(Modifier.fillMaxSize()) {
    NightSky(Modifier.fillMaxSize())
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Top bar: title, page dots, Advanced.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (short) 0.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.isRunning) {
                Text("RGF Setup", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(12.dp))
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in SHOWN_PAGES) {
                    val c = when {
                        i == page -> MaterialTheme.colorScheme.primary
                        i < page -> GoldenTheme.status.ok
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Box(Modifier.size(7.dp).background(c, CircleShape))
                }
                Spacer(Modifier.width(8.dp))
                Text("${SHOWN_PAGES.indexOf(page) + 1} / ${SHOWN_PAGES.size}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.hasResults) GoldTextButton(onClick = { viewModel.openResults(true) }) { Text("Results") }
            GoldTextButton(onClick = { viewModel.setAdvanced(true) }, enabled = !state.isRunning) { Text("Advanced") }
        }

        // 76w2 (Moto G57, owner 7 Dec: not shown in the flow tried): asked on every wizard page, looked at again on each page.
        // 76w6 (owner 7 Dec): straight after Start (the Access page), never on the welcome page itself.
        if (page in 1..8 && !state.isRunning) {
            androidx.compose.runtime.LaunchedEffect(page) { viewModel.checkPlay() }
            PlayDialogs(state, viewModel)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).contentColumn(),
            state = pageList,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = if (short) 6.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // A run's page opens with what it is doing.
            if (page != 0 && !(onRunPage && state.isRunning)) item {
                Text(PAGE_TITLES[page], style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            }
            // 1.0.1: a newer RGF Setup is out (checked once a day; Info page switch).
            if (page == 0 && state.updateAvailable.isNotEmpty()) item { UpdateBanner(state.updateAvailable, state.updateUrl) }
            // Owner: Ko-fi, YouTube and Patreon above the fold on short screens (Classic 1080x1240, Konkr 960x720).
            if (page == 0 && short) item {
                androidx.compose.foundation.layout.FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    SupportLine("Free to use.")
                    YouTubeLink(); PatreonLink()
                }
            }
            when (page) {
                0 -> item { WelcomePage(state, viewModel) }
                1 -> item { AccessPage(state, viewModel) }
                2 -> item { HowPage(state, viewModel) }
                3 -> item { TidyPage(state, viewModel) }
                4 -> item { SystemsPage(state, viewModel) }
                5 -> item { LookPage(state, viewModel) }
                6 -> item { AccountsPage(state, viewModel) }
                7 -> item { FrontEndPage(state, viewModel) }
                8 -> item { ReadyPage(state, viewModel, preflight) }
                else -> item { RunPage(state, viewModel) }
            }
            // Short screens: the Ko-fi line and YouTube link end the first page instead of taking a three-line bar.
        }

        // Bottom bar: Back, Skip (optional pages), Next. None on a short screen's first page (its Start button is on the page).
        if (!onRunPage && !(page == 0 && short)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (short) 2.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (page > 0) GoldOutlinedButton(onClick = { viewModel.wizardGo(prevPage(page, restore)) }) { Text("Back") }
                if (page == 0) Box(Modifier.weight(1f)) { SupportLine("Free to use.") }
                else Spacer(Modifier.weight(1f))
                if (page in OPTIONAL_PAGES) GoldTextButton(onClick = {
                    if (page == 3) viewModel.setTidy(roms = false, bios = false)
                    if (page == 5) viewModel.setLook(apply = false)
                    viewModel.wizardGo(nextPage(page, restore))
                }) { Text("Skip") }
                when (page) {
                    0 -> Column { YouTubeLink(); PatreonLink() } // its Start button is on the page
                    8 -> GoldButton(onClick = { viewModel.wizardStart(if (state.fromScratch) "new" else "restore") },
                        enabled = state.canRun && preflight?.canStart == true && (state.fromScratch || state.restoreProfile.isNotBlank())) { Text("Start setup") }
                    4 -> GoldButton(onClick = { viewModel.systemsNext(nextPage(page, restore)) }) { Text("Next") }
                    else -> GoldButton(onClick = { viewModel.wizardGo(nextPage(page, restore)) }) { Text("Next") }
                }
            }
        }
    }
    }
}

/**
 * "Export diagnostics" (1.0.1): one zip with the log, the device report, the blackbox traces and a summary, all redacted,
 * saved to Download; then Android's share list opens for it (messages, save to files...).
 */
internal fun shareLog(context: android.content.Context, viewModel: MainViewModel) {
    // 72u: the export (it looks at each storage's games folder) runs off the main thread; the share list opens when it is ready.
    viewModel.exportDiagnosticsThen { f -> shareLogFile(context, viewModel, f) }
}

private fun shareLogFile(context: android.content.Context, viewModel: MainViewModel, f: java.io.File) {
    try {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", f)
        val send = Intent(Intent.ACTION_SEND).setType(if (f.name.endsWith(".zip")) "application/zip" else "text/plain").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, f.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri(f.name, uri)
        context.startActivity(Intent.createChooser(send, "Export diagnostics"))
    } catch (e: Exception) { viewModel.addLog("Couldn't share the diagnostics (${e.localizedMessage})", true) }
}

// ---------------- shared pieces ----------------

@Composable
private fun Lede(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RowCard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceContainer, shadow = 0.dp, line = 2.dp).padding(horizontal = 14.dp, vertical = 10.dp)) { content() }
}

/** A label + detail line with something on the right (a tag, button or switch). */
@Composable
internal fun InfoRow(title: String, detail: String, readable: Boolean = false, trailing: @Composable () -> Unit = {}) {
    RowCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (readable) Modifier.fillMaxWidth().readableRow() else Modifier.fillMaxWidth()
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
internal fun SwitchRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    InfoRow(title, detail) { Switch(checked = checked, onCheckedChange = onChange, enabled = enabled) }
}

@Composable
private fun StatusTag(ok: Boolean, okText: String, notText: String) {
    val s = GoldenTheme.status
    GoldTag(if (ok) okText else notText, container = Color.Transparent, content = if (ok) s.ok else s.warn)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(label: String, options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { i, (text, selected) ->
                GoldChip(selected = selected, onClick = { onPick(i) }, label = { Text(text) })
            }
        }
    }
}

private fun appName(pkg: String): String = when (pkg) {
    "com.retroarch.aarch64" -> "RetroArch"
    "com.github.stenzek.duckstation" -> "DuckStation"
    "org.mupen64plusae.v3.fzurita.pro" -> "Mupen64Plus FZ"
    "io.github.gopher64.gopher64" -> "Gopher64"
    "org.ppsspp.ppsspp" -> "PPSSPP"
    "org.ppsspp.ppssppgold" -> "PPSSPP Gold"
    "me.magnum.melonds" -> "MelonDS"
    "me.magnum.melondualds" -> "WatermelonDS"
    "com.flycast.emulator" -> "Flycast"
    "org.azahar_emu.azahar" -> "Azahar"
    "io.github.rfandango.azahar" -> "Azahar RF"
    "io.github.lime3ds.android" -> "Azahar (older)"
    "org.citra.emu" -> "Citra"
    "xyz.aethersx2.android" -> "NetherSX2"
    "xyz.aethersx2.cturnip", "xyz.aethersx2.tturnip" -> "NetherSX2 Turnip"
    "com.armsx2" -> "ARMSX2"
    "com.nanodata.armsx" -> "ARMSX1"
    "org.dolphinemu.dolphinemu" -> "Dolphin"
    "org.vita3k.emulator" -> "Vita3K"
    "com.rfandango.haku_x" -> "hakuX"
    "com.izzy2lost.x1box" -> "X1 Box"
    "app.gamenative" -> "GameNative"
    "com.droiddeck.launcher" -> "DroidDeck"
    "dev.eden.eden_emulator" -> "Eden"
    "info.cemu.cemu" -> "Cemu"
    "aenu.aps3e" -> "aPS3e"
    "com.armsx3" -> "ARMSX3"
    "xendroid.compose" -> "Xendroid"
    "emu.x360mobile.com" -> "X360 Mobile"
    else -> pkg
}

// ---------------- checks before Start ----------------

/** The [Preflight] findings (null while the first check runs) and a way to check again. */
internal class PreflightState(val findings: List<Preflight.Finding>?, val recheck: () -> Unit) {
    val canStart: Boolean get() = findings != null && findings.none { it.level == Preflight.Level.BLOCK }
}

/**
 * Runs [Preflight] in the background when the page opens, when Golden Card comes back to the front and on
 * request. New findings go to the log. A card that doesn't answer can't hold the page up.
 */
@Composable
internal fun rememberPreflight(state: DashboardUiState, viewModel: MainViewModel): PreflightState {
    val context = LocalContext.current
    val view = LocalView.current
    val volume = state.selectedVolume
    val volumePath = volume?.path?.absolutePath
    var checks by remember { mutableIntStateOf(0) }
    var findings by remember(volumePath) { mutableStateOf<List<Preflight.Finding>?>(null) }
    var logged by remember { mutableStateOf<List<Preflight.Finding>?>(null) }
    DisposableEffect(context) {
        val lifecycle = (context as? LifecycleOwner)?.lifecycle
        var first = true // the resume reported on registering (or on opening) is covered by the first check
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (first) { first = false } else { checks += 1 }
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(volumePath, state.hasAllFilesAccess, checks) {
        val displayId = view.display?.displayId ?: android.view.Display.DEFAULT_DISPLAY
        val appContext = context.applicationContext
        // In its own scope: file calls can't be cancelled, so a stuck card must not be waited for.
        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO).async { Preflight.check(appContext, volume, displayId) }
        val result = withTimeoutOrNull(10_000L) { job.await() }
            ?: listOf(Preflight.Finding(Preflight.Level.WARN, "The checks didn't finish. The card may be slow or faulty: press Check again."))
        findings = result
        if (result != logged) {
            logged = result
            withContext(Dispatchers.IO) {
                if (result.isEmpty()) viewModel.addLog("Checks before Start: nothing to fix")
                result.forEach { viewModel.addLog("Check before Start (${it.level}): ${it.text}", it.level == Preflight.Level.BLOCK) }
            }
        }
    }
    return PreflightState(findings) {
        viewModel.refreshStorageAndPermissions() // a card put in or swapped since
        checks += 1
    }
}

/** One row per finding, worst first, then Check again. [info] = also show what is only worth knowing. */
@Composable
internal fun PreflightRows(preflight: PreflightState, info: Boolean) {
    val found = preflight.findings
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (found == null) Lede("Checking this handheld…")
        else {
            val shown = found.filter { info || it.level != Preflight.Level.INFO }
            shown.forEach { f ->
                val title: String
                val tag: String
                val color: Color
                when (f.level) {
                    Preflight.Level.BLOCK -> { title = "Fix before starting"; tag = "Stop"; color = MaterialTheme.colorScheme.error }
                    Preflight.Level.WARN -> { title = "Check this"; tag = "Check"; color = GoldenTheme.status.warn }
                    Preflight.Level.INFO -> { title = "Good to know"; tag = "Note"; color = MaterialTheme.colorScheme.onSurfaceVariant }
                }
                InfoRow(title, f.text, readable = true) { GoldTag(tag, container = Color.Transparent, content = color) }
            }
            if (shown.isNotEmpty()) GoldTextButton(onClick = preflight.recheck) { Text("Check again") }
        }
    }
}

// ---------------- pages ----------------

/** The first thing seen: what it is, and one big Start. Side by side on a wide screen, stacked on a narrow one. */
@Composable
private fun StartHero(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth > 520.dp
        val words: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("RGF Setup", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Text("Put your card in. Press Start. Come back to a handheld that's ready.", style = MaterialTheme.typography.titleMedium)
                Lede("Have your games, BIOS and keys on the card first. It takes 20 to 40 minutes and needs Wi-Fi.")
            }
        }
        if (wide) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            words(Modifier.weight(1f)); BigStart(state, viewModel)
        } else Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            words(Modifier.fillMaxWidth()); BigStart(state, viewModel)
        }
    }
}

@Composable
private fun BigStart(state: DashboardUiState, viewModel: MainViewModel) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val on = state.selectedVolume != null
    val fill = if (!on) MaterialTheme.colorScheme.surfaceContainerHighest else if (focused) GoldenTheme.status.focus else MaterialTheme.colorScheme.primary
    Box(
        Modifier.padding(bottom = 6.dp, end = 6.dp).size(width = 190.dp, height = 112.dp).ink(fill, radius = 26.dp, shadow = 6.dp, line = 4.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
            .clickable(interactionSource = source, indication = null, enabled = on, role = androidx.compose.ui.semantics.Role.Button) { viewModel.wizardGo(1) },
        contentAlignment = Alignment.Center
    ) {
        Text("Start", style = MaterialTheme.typography.headlineLarge, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomePage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StartHero(state, viewModel)
        InfoRow(
            state.deviceName.ifBlank { "This handheld" },
            "${state.deviceChip} · ${DeviceInfo.TIER_NAMES[state.detectedTier.takeIf { it > 0 } ?: state.tier] ?: ""} power",
            readable = true
        ) { StatusTag(true, "Found", "") }
        if (state.handheldGuess.isNotBlank()) Text(state.handheldGuess, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GoldTextButton(onClick = { viewModel.saveDeviceReport() }, enabled = !state.isRunning) {
            Text("Not right? Save this handheld's details to the card")
        }
        val v = state.selectedVolume
        InfoRow(
            v?.label ?: "No SD card found",
            if (v != null) "${v.formattedFreeSpace} · ${v.path.absolutePath}" else "Put the card in, then press Refresh",
            readable = v != null
        ) {
            if (v != null) StatusTag(state.hasAllFilesAccess, "Ready", "Needs access")
            else GoldTextButton(onClick = { viewModel.refreshStorageAndPermissions() }) { Text("Refresh") }
        }
        if (state.gamesSummary.isNotEmpty()) Text("Games found: " + state.gamesSummary +
            (if (state.gamesSummary.contains("no games yet")) ". An empty games folder is fine: add games there later." else ""),
            style = MaterialTheme.typography.bodySmall)
        if (state.volumes.size > 1) {
            Text("Use a different card or storage:", style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.volumes.forEach { vol ->
                    GoldChip(selected = vol.path.absolutePath == v?.path?.absolutePath, onClick = { viewModel.selectVolume(vol) },
                        label = { Text("${vol.label} · ${vol.formattedFreeSpace}") })
                }
            }
        }
        val ctx = LocalContext.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldTextButton(onClick = { shareLog(ctx, viewModel) }, enabled = !state.isRunning) { Text("Export diagnostics") }
        }
        if (state.interrupted && !state.isRunning) {
            InfoRow("Carry on where you left off?", "Set Up stopped part-way. Yes skips what is already done and keeps your answers; No starts fresh next time.") {
                Row {
                    GoldTextButton(onClick = { viewModel.continueRun() }, enabled = state.canRun) { Text("Yes") }
                    GoldTextButton(onClick = { viewModel.forgetStoppedRun() }) { Text("No") }
                }
            }
        }
    }
}

@Composable
private fun AccessPage(state: DashboardUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val storagePerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshStorageAndPermissions()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede("This is the one fiddly step. Each line turns green once it's done. Come back here after each one.")
        InfoRow("All files access", "Lets RGF Setup read the SD card and write to shared folders") {
            if (state.hasAllFilesAccess) StatusTag(true, "Allowed", "")
            else GoldTextButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) openAllFilesSettings(context)
                else storagePerms.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
            }) { Text("Allow") }
        }
        // Wireless debugging (Android 11+): Golden Card pairs with this handheld itself, so Shizuku isn't needed.
        val adb by AdbWireless.state.collectAsState()
        LaunchedEffect(adb.status) {
            if (adb.status == AdbWireless.Status.CONNECTED) { AdbWireless.stopGuide(); viewModel.refreshStorageAndPermissions() }
        }
        val notifyPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AdbWireless.startGuide(context)
        }
        // Looked at again each time RGF Setup comes back (from Android's notification settings).
        var resumes by remember { mutableIntStateOf(0) }
        DisposableEffect(context) {
            val lifecycle = (context as? LifecycleOwner)?.lifecycle
            val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumes++ }
            lifecycle?.addObserver(observer)
            onDispose { lifecycle?.removeObserver(observer) }
        }
        LaunchedEffect(resumes) { kotlin.concurrent.thread(isDaemon = true) { try { AdbWireless.recheck() } catch (_: Exception) {} } } // 75i: live check at every refresh
        val notesOn = remember(resumes) { androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled() }
        fun openNoteSettings() = try {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        val unpaired = adb.status !in setOf(AdbWireless.Status.CONNECTED, AdbWireless.Status.CONNECTING, AdbWireless.Status.NOT_CONNECTED)
        val shizuku = ShizukuShell.shizukuState()
        // GammaOS fork, phase 1: GammaOS's own root adb (port 5555, no pairing) first, Magisk root second.
        val gamma = com.example.sdcardautoloadforandroidsetup.data.GammaOs
        val root = com.example.sdcardautoloadforandroidsetup.data.RootShell
        var rootAsked by remember { mutableIntStateOf(0) }
        // Owner, 3 Dec: on GammaOS with Magisk, Magisk is the one way shown: the pairing and Shizuku rows only confused (RG DS).
        val gammaMagisk = remember { gamma.isGammaOs && root.present() }
        val gammaReady = gamma.isGammaOs && ((adb.status == AdbWireless.Status.CONNECTED && AdbWireless.viaGammaOs) || remember(rootAsked) { root.isGranted })
        if (gamma.isGammaOs) {
            val rootThere = remember { root.present() }
            // Owner, 3 Dec ("Magisk on the RG DS was really confusing, it needs to be idiot proof"): one button, Allow. Magisk's
            // box comes up over RGF Setup and the row follows the answer by itself. If Magisk remembers an earlier no, the button
            // is Open Magisk (its Superuser list); coming back to RGF Setup asks again by itself, so the row turns Ready.
            val magiskApp = remember { root.magiskInstalled(context) }
            var asking by remember { mutableStateOf(false) }
            var wentToMagisk by remember { mutableStateOf(false) }
            val saidNo = remember(rootAsked) { root.remembersNo }
            fun ask() {
                if (asking) return
                asking = true
                root.requestAsync { rootAsked++; asking = false; viewModel.refreshStorageAndPermissions() }
            }
            // Back from Magisk: ask again by itself (silent if the user switched RGF Setup on; Magisk's box if they didn't decide).
            LaunchedEffect(resumes) {
                if (wentToMagisk && !root.isGranted) { wentToMagisk = false; ask() }
            }
            val viaAdb = adb.status == AdbWireless.Status.CONNECTED && AdbWireless.viaGammaOs
            // GammaOS Core (X55, 3 Dec): it says 5555 but nothing listens there, so a connect attempt sat on "Connecting…" and hid
            // the Magisk steps. Where Magisk is there, the row never waits on that attempt.
            val adbTrying = adb.status == AdbWireless.Status.CONNECTING && !rootThere
            InfoRow(if (viaAdb || !rootThere) "GammaOS root" else "Root access (Magisk)", when {
                viaAdb -> "Connected to GammaOS as root: no pairing needed. RGF Setup never changes the apps GammaOS installed"
                root.isGranted -> "Allowed. RGF Setup never changes the apps GammaOS installed"
                adbTrying -> "Connecting to GammaOS…"
                asking || root.isAsking -> "Magisk is asking now: press GRANT in its box (it closes by itself after about 10 seconds)"
                rootThere && saidNo && magiskApp -> "Magisk said no before and remembers it.\n" +
                    "1. Press Open Magisk.\n2. On its Superuser list, switch RGF Setup on.\n3. Press Back until RGF Setup is back (twice from Superuser): it checks by itself."
                rootThere && saidNo -> "Magisk said no before and remembers it. In Magisk's Superuser list, switch RGF Setup on, then press Allow"
                gamma.openAdb && !gamma.isCore && rootThere -> "Couldn't reach GammaOS's adb. Press Allow, then GRANT in Magisk's box"
                gamma.openAdb -> "Couldn't reach GammaOS's adb. Press Connect"
                rootThere -> "RGF Setup needs root to install and set up apps.\n1. Press Allow.\n2. Magisk's box comes up: press GRANT."
                else -> "No root found: pair Wireless debugging below instead"
            }) {
                when {
                    gammaReady -> StatusTag(true, "Ready", "")
                    adbTrying || asking -> StatusTag(false, "", "Waiting…")
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (gamma.openAdb && !gamma.isCore) GoldTextButton(onClick = { AdbWireless.reconnectAsync(force = true) }) { Text("Connect") }
                        if (rootThere && saidNo && magiskApp) GoldTextButton(onClick = {
                            wentToMagisk = root.openMagiskSuperuser(context)
                        }) { Text("Open Magisk") }
                        else if (rootThere) GoldTextButton(onClick = { ask() }) { Text("Allow") }
                    }
                }
            }
        }
        // Test 74u: Retroid's own root service (found 2 Dec 2026). Where it works, nothing needs pairing: the RP3+ crashes
        // as soon as Wireless debugging pairing starts, so its pairing steps are not shown at all.
        var rootOff by remember { mutableStateOf(ShizukuShell.rootServiceOff) }
        val viaPServer = remember(resumes, adb.status, rootOff) { ShizukuShell.viaPServer }
        // Test 75f (owner): where the root service works, Wireless debugging is shown under it as the fallback (not hidden). Tapping
        // it brings back the normal pairing and Shizuku rows; the choice is kept. Handhelds without the root service: unchanged.
        val pserverHere = remember(resumes, adb.status, rootOff) { ShizukuShell.viaPServer || (rootOff && PServer.available()) }
        val rp3Plus = remember { Build.MODEL.lowercase().replace(Regex("[^a-z0-9]"), "").startsWith("retroidpocket3") }
        val pairWarn = if (rp3Plus) " Warning: pairing crashes this handheld (Retroid Pocket 3+)." else ""
        if (viaPServer) {
            InfoRow("Retroid / AYN root service (Recommended)", "Connected: this Retroid's own firmware lets RGF Setup install apps and write settings. Nothing to pair") {
                StatusTag(true, "Connected", "")
            }
            InfoRow("Wireless debugging (fallback)", "Only if the root service stops working. Brings back the pairing steps and Shizuku.$pairWarn") {
                GoldTextButton(onClick = { ShizukuShell.rootServiceOff = true; rootOff = true }) { Text("Use instead") }
            }
        } else if (pserverHere && rootOff) {
            InfoRow("Retroid / AYN root service (Recommended)", "Switched off: Wireless debugging is the fallback in use.$pairWarn") {
                GoldTextButton(onClick = { ShizukuShell.rootServiceOff = false; rootOff = false }) { Text("Use it") }
            }
        }
        if (AdbWireless.supported && shizuku != ShizukuState.READY && !gammaReady && !viaPServer && !gammaMagisk) {
            InfoRow("Wireless debugging", if (unpaired && !notesOn) "Turn on notifications for RGF Setup first: the pairing code goes in through its notification" else when (adb.status) {
                AdbWireless.Status.CONNECTED -> if (AdbWireless.isConnected) "Connected: installs apps and writes settings without asking each time" else "Wireless debugging has switched off. Turn it on again, or use the root service where this handheld has one"
                AdbWireless.Status.GUIDING, AdbWireless.Status.PAIRING -> adb.message.ifEmpty { "Follow the notification" } +
                    ". Pull down the notification shade to see each step and type the pairing code there."
                AdbWireless.Status.CONNECTING -> "Connecting…"
                AdbWireless.Status.NOT_CONNECTED -> "Paired. Turn on Wireless debugging in Developer options (Wi-Fi on), then Connect"
                else -> when (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AdbWireless.guideStep(context) else 3) {
                    1 -> "Step 1 of 3: Developer options is off. Press About, then tap Build number 7 times (it may be under Software information), then come back"
                    2 -> "Step 2 of 3: turn on Wireless debugging (Wi-Fi on), then Allow. Then press Pair here: a notification takes the 6-digit code"
                    else -> "Step 3 of 3: press Pair, then in Wireless debugging tap Pair device with pairing code and type the code into RGF Setup's notification"
                }
            }) {
                when (adb.status) {
                    AdbWireless.Status.CONNECTED -> StatusTag(true, "Connected", "")
                    AdbWireless.Status.CONNECTING, AdbWireless.Status.PAIRING -> StatusTag(false, "", "Working…")
                    AdbWireless.Status.NOT_CONNECTED -> GoldTextButton(onClick = { AdbWireless.reconnectAsync(force = true) }) { Text("Connect") }
                    else -> if (!notesOn) GoldTextButton(onClick = { openNoteSettings() }) { Text("Turn on notifications") }
                    else if (adb.status != AdbWireless.Status.GUIDING && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && AdbWireless.guideStep(context) == 1)
                        GoldTextButton(onClick = { try { context.startActivity(AdbWireless.settingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS)) } catch (_: Exception) {} }) { Text("About") }
                    else if (adb.status != AdbWireless.Status.GUIDING && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && AdbWireless.guideStep(context) == 2)
                        GoldTextButton(onClick = { try { context.startActivity(AdbWireless.wirelessDebuggingIntent(context)) } catch (_: Exception) { try { context.startActivity(AdbWireless.settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {} } }) { Text("Open") }
                    else GoldTextButton(onClick = {
                        val needAsk = Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (needAsk) notifyPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AdbWireless.startGuide(context)
                    }) { Text(if (adb.status == AdbWireless.Status.GUIDING) "Show steps" else "Pair") }
                }
            }
        }
        val viaAdb = (adb.status == AdbWireless.Status.CONNECTED && AdbWireless.isConnected) || viaPServer // 74u: not needed with Retroid's root service either
        if (!viaPServer && !gammaMagisk) InfoRow(if (AdbWireless.supported) "Shizuku (instead of Wireless debugging)" else "Shizuku", when {
            shizuku == ShizukuState.READY -> "Running: installs apps and writes settings without asking each time"
            viaAdb -> "Not needed: Wireless debugging is connected"
            shizuku == ShizukuState.NEEDS_PERMISSION -> "Running, but RGF Setup needs permission"
            else -> "Not running. Start it in the Shizuku app (needed after every restart)"
        }) {
            when {
                shizuku == ShizukuState.READY -> StatusTag(true, "Running", "")
                viaAdb -> {}
                shizuku == ShizukuState.NEEDS_PERMISSION -> GoldTextButton(onClick = { viewModel.requestShizukuPermission() }) { Text("Allow") }
                else -> GoldTextButton(onClick = { openShizuku(context) }) { Text("Open Shizuku") }
            }
        }
        if (!viaAdb && shizuku == ShizukuState.NOT_RUNNING && !AdbWireless.supported) {
            val installedShizuku = remember(state.shizukuState) { context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api") != null }
            RowCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("This handheld has Android ${Build.VERSION.RELEASE}: use Shizuku", style = MaterialTheme.typography.titleSmall)
                    Text("Pairing on the handheld itself needs Android 11. On Android 10, Shizuku is started once from a computer, and again after every restart.",
                        style = MaterialTheme.typography.bodySmall)
                    listOf(
                        if (installedShizuku) "1. Shizuku is installed." else "1. Press Open Shizuku above, download it and install it.",
                        "2. Settings > About: tap Build number 7 times. Then Settings > System > Developer options: turn on USB debugging.",
                        "3. On a computer, install Google's platform-tools (adb) and connect the handheld with a USB cable. Press Allow on the handheld.",
                        "4. In Shizuku, under \"Start by connecting to a computer\", press View command, and run that command on the computer.",
                        "5. Shizuku now says it is running. Come back here, press Check again, then Allow on the Shizuku line."
                    ).forEach { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().readableRow()) }
                }
            }
        }
        InfoRow("Tap helper", if (state.tapHelperAuto) "Not needed: Set Up presses the buttons inside each emulator through the connection above"
            else "Presses the buttons inside each emulator for you. Not needed once Wireless debugging or Shizuku is connected") {
            if (state.tapHelperOn) StatusTag(true, "On", "")
            else if (state.tapHelperAuto) StatusTag(true, "Not needed", "")
            else GoldTextButton(onClick = {
                try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
            }) { Text("Turn on") }
        }
        if (!state.tapHelperOn && !state.tapHelperAuto && Build.VERSION.SDK_INT >= 33) {
            InfoRow("Blocked by \"Restricted setting\"?", "Android does this to apps installed from a file. 1: press Turn on above and try it once, so Android shows the message, then close it. " +
                "2: press App info here, then ⋮ at the top right, then Allow restricted settings, and confirm. 3: press Turn on again. The ⋮ choice only appears after step 1.") {
                GoldTextButton(onClick = {
                    try { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))) } catch (_: Exception) {}
                }) { Text("App info") }
            }
        }
        InfoRow("Install apps", when {
            shizuku == ShizukuState.READY -> "Not needed while Shizuku is running"
            state.shizukuReady -> "Not needed while Wireless debugging is connected"
            else -> "Lets RGF Setup install the emulators"
        }) {
            if (state.hasInstallPackagesAccess || state.shizukuReady) StatusTag(true, "Allowed", "")
            else GoldTextButton(onClick = { openInstallSettings(context) }) { Text("Allow") }
        }
        GoldTextButton(onClick = { viewModel.refreshStorageAndPermissions() }) { Text("Check again") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HowPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede("What do you want to do?")
        InfoRow("New setup", "Install and set up everything from the card") {
            GoldChip(selected = state.fromScratch, onClick = { viewModel.setFromScratch(true) }, enabled = !state.isRunning,
                label = { Text(if (state.fromScratch) "Chosen" else "Choose") })
        }
        InfoRow("Restore a saved setup", if (state.savedSetups.isEmpty()) "No saved setups on this card yet. Use Capture on a handheld that's set up."
            else "Puts back the apps and settings Capture saved on the card") {
            GoldChip(selected = !state.fromScratch, onClick = { viewModel.setFromScratch(false) },
                enabled = !state.isRunning && state.savedSetups.isNotEmpty(),
                label = { Text(if (!state.fromScratch) "Chosen" else "Choose") })
        }
        if (!state.fromScratch && state.savedSetups.isNotEmpty()) {
            Text("Saved setups on this card:", style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.savedSetups.forEach { name ->
                    GoldChip(selected = name == state.restoreProfile, onClick = { viewModel.setRestoreProfile(name) },
                        label = { Text(name.replace('_', ' ')) })
                }
            }
        }
        InfoRow("Only some apps", "Pick the apps yourself. Nothing else is touched") {
            GoldTextButton(onClick = { viewModel.setFromScratch(true); viewModel.setPickerOnly(true); viewModel.openPicker() }, enabled = !state.isRunning) { Text("Pick apps") }
        }
    }
}

@Composable
private fun TidyPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede("Optional. Sorts loose files into the folders the apps expect. Only files lying loose move; nothing already in a folder is touched.")
        SwitchRow("Sort games into system folders",
            if (state.tidyRomCount > 0) "${state.tidyRomCount} loose game file(s) found in Roms" else "No loose game files found",
            state.tidyRoms, enabled = state.tidyRomCount > 0) { viewModel.setTidy(roms = it) }
        SwitchRow("Move BIOS files out of Roms into BIOS",
            if (state.tidyBiosCount > 0) "${state.tidyBiosCount} loose BIOS file(s) found" else "No loose BIOS files found",
            state.tidyBios, enabled = state.tidyBiosCount > 0) { viewModel.setTidy(bios = it) }
        Lede("RGF Setup keeps a list of every move, so it can be undone.")
        if (state.tidyCanUndo) {
            InfoRow("Undo the last tidy", "Puts every moved file back where it was") {
                GoldTextButton(onClick = { viewModel.undoTidy() }, enabled = !state.isRunning) { Text("Undo") }
            }
        }
    }
}

/** A system as a tile: lit when it is on. Reads and works as a switch for TalkBack and the D-pad. */
@Composable
private fun SystemTile(title: String, pkg: String, detail: String, on: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    Column(
        modifier.heightIn(min = 104.dp).focusRing(androidx.compose.foundation.shape.RoundedCornerShape(16.dp), outset = 3.dp)
            .ink(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, shadow = if (on) 4.dp else 0.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .toggleable(value = on, role = androidx.compose.ui.semantics.Role.Switch) { onToggle() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon(pkg, appName(pkg), 30.dp)
            TileName(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        }
        Text(detail, style = MaterialTheme.typography.bodySmall, color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f, fill = false))
        GlowLine(on)
    }
}

@Composable
private fun SystemsPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val context = LocalContext.current
        val ramGb = remember { DeviceInfo.ramGb(context) }
        Lede("Suggested for this handheld's power (${DeviceInfo.TIER_NAMES[state.detectedTier] ?: "worked out"}) and memory. Change any of them.")
        ChoiceRow("Power level", (1..4).map { (DeviceInfo.TIER_NAMES[it] ?: "$it") to (it == state.tier) }) { i -> viewModel.setTier(i + 1) }
        if (state.tierNote.isNotEmpty()) Text(state.tierNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = (maxWidth / 170.dp).toInt().coerceIn(2, 4)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DeviceInfo.SYSTEMS.chunked(columns).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        line.forEach { g ->
                            SystemTile(g.label, g.packages.first(), when {
                                DeviceInfo.needsMoreMemory(g.key, ramGb) -> "Needs more memory: may close by itself"
                                g.tier > state.tier -> "May run slowly here"
                                else -> appName(g.packages.first())
                            }, g.key in state.systemsOn, Modifier.weight(1f)) { viewModel.toggleSystem(g.key) }
                        }
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        SwitchRow("Add missing games folders", if (state.makeFolders) "Makes a folder in Roms for each main system that has none. Yours are left as they are"
            else "Off: no folders are added. An emulator whose system has no folder may need its folder chosen by hand", state.makeFolders) { viewModel.setMakeFolders(it) }
        GoldTextButton(onClick = { viewModel.setFromScratch(true); viewModel.setPickerOnly(false); viewModel.openPicker(forPlan = true) }) { Text("Choose apps one by one") }
    }
}

@Composable
private fun LookPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Lede("Screen shape and resolution cover RetroArch and the emulators that allow it. Shaders and fast forward are RetroArch only.")
        SwitchRow("Change how games look", if (state.lookApply) "Set Up applies the choices below" else "Off: every app keeps its own look",
            state.lookApply) { viewModel.setLook(apply = it) }
        if (state.lookApply) {
        val shapes = RetroArchSetup.Shape.entries
        ChoiceRow("Screen shape", shapes.map { it.label to (it == state.lookShape) }) { viewModel.setLook(shape = shapes[it]) }
        val sets = RetroArchSetup.ShaderSet.entries
        ChoiceRow("Shaders (CRT on TV consoles, LCD on handhelds)", sets.map { set ->
            (set.label + if (set.minTier > state.tier) " · best on ${DeviceInfo.TIER_NAMES[set.minTier]} power" else "") to (set == state.lookShaderSet)
        }) { viewModel.setLook(shaderSet = sets[it]) }
        SwitchRow("Resolution to suit this chip", "Sharper pictures where the chip and screen have room. Values you changed yourself are kept, and Eden is left alone.",
            state.lookResolution) { viewModel.setLook(resolution = it) }
        ChoiceRow("Fast forward", listOf("Select + R2" to state.lookFastForward, "Off" to !state.lookFastForward)) {
            viewModel.setLook(fastForward = it == 0)
        }
        }
        if (state.gpuDrivers.isNotEmpty()) ChoiceRow("Graphics driver (Eden, Azahar, Dolphin and others that take one)",
            state.gpuDrivers.mapIndexed { i, d -> (d.label + if (i == 0) " · recommended" else "") to (d == state.gpuDriver) }) { viewModel.setGpuDriver(state.gpuDrivers[it]) }
        SwitchRow("Download game covers", "DuckStation and NetherSX2 fetch box art for your games (from GitHub, by game number)",
            state.gameCovers) { viewModel.setGameCovers(it) }
        SwitchRow("Hands-off cover", "A black screen over the apps while RGF Setup sets them up. Hold its corner tab to hide it. Only shown when the Accessibility tap helper is on.",
            state.coverOn) { viewModel.setLook(cover = it) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountsPage(state: DashboardUiState, viewModel: MainViewModel) {
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setMediaFolder(uri)
    }
    var raUser by rememberSaveable { mutableStateOf("") }
    var raPass by remember { mutableStateOf("") }
    // Run 69 (fix 10): the password is kept after a failed try and cleared only once signed in.
    androidx.compose.runtime.LaunchedEffect(state.raUser) { if (state.raUser != null) raPass = "" }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RowCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RetroAchievements", style = MaterialTheme.typography.titleSmall)
                if (state.raUser != null) {
                    Text("Signed in as ${state.raUser}. Set Up signs every emulator that supports it in for you.",
                        style = MaterialTheme.typography.bodySmall)
                    GoldTextButton(onClick = { viewModel.raSignOut() }) { Text("Sign out") }
                } else {
                    Text("Sign in once here and Set Up signs your emulators in. Your password stays in RGF Setup's secure store.",
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = raUser, onValueChange = { raUser = it }, label = { Text("Username") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = raPass, onValueChange = { raPass = it }, label = { Text("Password") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
                    GoldButton(onClick = { viewModel.raSignIn(raUser, raPass) },
                        enabled = !state.raBusy) { Text("Sign in") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldChip(selected = !state.raHardcore, onClick = { viewModel.raSetHardcore(false) }, label = { Text("Softcore") })
                    GoldChip(selected = state.raHardcore, onClick = { viewModel.raSetHardcore(true) }, label = { Text("Hardcore") })
                }
                if (state.raMessage.isNotEmpty()) Text(state.raMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        InfoRow("Scraped media folder", state.mediaFolder.ifEmpty { "ES-DE's downloaded_media on the card" }) {
            GoldTextButton(onClick = { mediaPicker.launch(null) }, enabled = !state.isRunning) { Text("Change") }
        }
        val found = state.firmware.size
        InfoRow("Keys and firmware", if (found > 0) "$found found on the card" else "None found on the card", readable = true) {
            StatusTag(found > 0, "Found", "None")
        }
        InfoRow("Steam (GameNative)", "You sign in yourself after setup", readable = true) { GoldTag("Later") }
    }
}

@Composable
private fun FrontEndPage(state: DashboardUiState, viewModel: MainViewModel) {
    val esdePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> viewModel.setEsdeFile(uri) }
    // Build 72b item 7: Android's own record, not the card's APK list (RP6: installed ES-DE with no APK on the card asked for a file).
    val esdeInstalled = state.apps.any { it.packageName == ESDE_ID && it.isInstalled } || viewModel.esdeInstalled()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede("Which game launcher? You can tick more than one.")
        DeviceInfo.FRONT_ENDS.forEach { (pkg, name) ->
            val detail = when (pkg) {
                ESDE_ID -> if (esdeInstalled) "Installed · uses the card's game lists and artwork" else "Paid app: choose your own ES-DE APK"
                "com.neogamelab.neostation" -> "Imports ES-DE's artwork"
                "rip.moth.cocoonshell" -> "Finds your emulators itself; uses both screens on two-screen handhelds"
                "com.iisulauncher" -> "Finds your consoles and emulators itself"
                "fyi.slot.konkr" -> "Games as cartridges on a shelf, Game Boy to Neo Geo, with its own built-in emulators"
                "com.radikal.gamelauncher" -> "Paid (Play Store). RGF Setup adds a platform for each system with games, with its emulator and folder"
                else -> "Set up with the shared artwork folder"
            }
            SwitchRow(name, detail, pkg in state.frontEndsOn) {
                val turningOn = pkg !in state.frontEndsOn
                viewModel.toggleFrontEnd(pkg)
                // ES-DE is paid: ticking it asks for the user's own APK straight away.
                // Found by itself in Download or on the card first; the picker only if there is none.
                if (turningOn && pkg == ESDE_ID && !esdeInstalled) viewModel.autoFindEsde { esdePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }
            }
            if (pkg == ESDE_ID && !esdeInstalled && pkg in state.frontEndsOn && !viewModel.esdeReady()) {
                GoldTextButton(onClick = {
                    esdePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
                }) { Text("Choose your ES-DE APK") }
            }
            if (pkg == ESDE_ID && pkg in state.frontEndsOn) SwitchRow("Let ES-DE create a folder for every system",
                if (state.esdeFolders) "ES-DE adds empty folders for all the systems it knows, beside the ones you have" else "Off: ES-DE's \"Create system directories\" is skipped",
                state.esdeFolders) { viewModel.setEsdeFolders(it) }
            if (pkg == ESDE_ID && pkg in state.frontEndsOn) SwitchRow("ES-DE theme: Art Book Next",
                if (state.esdeTheme) "Downloaded from its maker's page during Set Up (about 424 MB, needs 500 MB free). A theme you chose yourself is kept"
                else "Off: ES-DE keeps its own theme",
                state.esdeTheme) { viewModel.setEsdeTheme(it) }
        }
    }
}

@Composable
private fun ReadyPage(state: DashboardUiState, viewModel: MainViewModel, preflight: PreflightState?) = ReadyPageBody(state, viewModel, preflight)

/**
 * Build 71 (RUN70 M16): "Your folders". Three rows (Games, BIOS, Keys and firmware), each with what RGF Setup found (storage,
 * path, systems or BIOS found and missing) and Change, one folder picker. A changed folder is used by every lookup after it;
 * the search stays as the fallback, and files inside the folder are still found by content and name.
 */
@Composable
private fun YourFolders(state: DashboardUiState, viewModel: MainViewModel) {
    var pending by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && pending.isNotEmpty()) viewModel.confirmFolder(pending, uri)
    }
    LaunchedEffect(state.selectedVolume?.path) { viewModel.refreshYourFolders() }
    if (state.yourFolders.isEmpty()) return
    Text("Your folders", style = MaterialTheme.typography.titleSmall)
    for (row in state.yourFolders) {
        InfoRow(row.title + if (row.confirmed) " (yours)" else "", row.detail, readable = true) {
            GoldTextButton(onClick = { pending = row.kind; picker.launch(null) }, enabled = !state.isRunning) { Text("Change") }
        }
    }
}

/**
 * 76w (Moto G57, owner 6 Dec): phones and tablets. "How will you play?" when no controller is found (or only a Bluetooth/USB one
 * on a device that isn't a known handheld), then, for a controller, "Connect it now" until one is there.
 */
@Composable
private fun PlayDialogs(state: DashboardUiState, viewModel: MainViewModel) {
    if (state.askPlay) AlertDialog(
        onDismissRequest = {},
        title = { Text("How will you play?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RGF Setup didn't find controls built into this device, so it may be a phone or tablet. Pick how you will play: this sets the touch buttons and controller mapping in every emulator.")
                // 76w3/76w5 (owner 7 Dec): real gold buttons with words, all the same.
                GoldButton(onClick = { viewModel.answerPlay("touch") }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Touch screen only", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                GoldButton(onClick = { viewModel.answerPlay("pad", dpadOnly = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Controller with analogue sticks", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                GoldButton(onClick = { viewModel.answerPlay("pad", dpadOnly = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Controller with a D-pad only", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                // 76w4 (owner 7 Dec): a handheld can be D-pad only too, so its own controls come in both kinds.
                GoldButton(onClick = { viewModel.answerPlay("handheld", dpadOnly = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("This handheld's controls, with sticks", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                GoldButton(onClick = { viewModel.answerPlay("handheld", dpadOnly = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("This handheld's controls, D-pad only", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {}
    )
    else if (state.padMissing) AlertDialog(
        onDismissRequest = {},
        title = { Text("Connect your controller") },
        text = { Text("No controller is connected yet. Connect it by Bluetooth or USB, then press Check again. Touch buttons stay on as well, so you can still use the screen.") },
        confirmButton = { GoldButton(onClick = { viewModel.recheckPad() }) { Text("Check again", fontWeight = FontWeight.Bold) } },
        dismissButton = { GoldOutlinedButton(onClick = { viewModel.answerPlay("touch") }) { Text("Use the touch screen") } }
    )
}

@Composable
private fun ReadyPageBody(state: DashboardUiState, viewModel: MainViewModel, preflight: PreflightState?) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.handheldGuess.isNotBlank()) Text(state.handheldGuess, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) // 76i
        if (preflight != null) PreflightRows(preflight, info = true)
        // Build 71 (RUN70 M6): asked once on a handheld that isn't in the controls table; the Run card's switch changes it later.
        if (state.askSticks && !state.askPlay) RowCard {
            ChoiceRow("Does your handheld have analogue sticks?", listOf("Yes" to false, "No" to false)) { i -> viewModel.answerSticks(i == 0) }
        } else InfoRow("Controls", if (state.dpadOnly) "D-pad only: the D-pad also works as the left stick" else "Analogue sticks", readable = true)
        // 75m (owner, 3 Dec): which button is A. Xbox is the default on the Odin 2 / 3 Portal, Nintendo on every other handheld.
        RowCard {
            ChoiceRow("Button layout", com.example.sdcardautoloadforandroidsetup.data.ButtonLayout.entries.map { it.label to (it.id == state.buttonLayout) }) { i -> viewModel.setButtonLayout(com.example.sdcardautoloadforandroidsetup.data.ButtonLayout.entries[i].id) }
        }
        YourFolders(state, viewModel)
        if (state.fromScratch) {
            InfoRow("New setup", "${state.systemsOn.size} system group(s) · ${state.frontEndsOn.size} front end(s)", readable = true) {
                GoldTextButton(onClick = { viewModel.wizardGo(4) }) { Text("Change") }
            }
            PlanRows(state, viewModel)
            if (state.romInside.isNotEmpty()) InfoRow("Games", "From internal storage: ${state.romInside.joinToString()}. Everything else: the SD card", readable = true) {
                GoldTextButton(onClick = { viewModel.wizardGo(4) }) { Text("Change") }
            }
        } else {
            InfoRow("Restore", state.restoreProfile.replace('_', ' ').ifBlank { "Choose a saved setup" }, readable = true) {
                GoldTextButton(onClick = { viewModel.wizardGo(2) }) { Text("Change") }
            }
        }
        val tidy = listOfNotNull(if (state.tidyRoms) "games" else null, if (state.tidyBios) "BIOS" else null)
        if (!SKIP_TIDY) InfoRow("Tidy the card", if (tidy.isEmpty()) "Off" else "Sort loose " + tidy.joinToString(" and "), readable = true)
        InfoRow("Look and feel",
            if (!state.lookApply) "Left as it is" else listOf(
                if (state.lookShape == RetroArchSetup.Shape.INHERIT) "Screen shape left as it is" else state.lookShape.label,
                state.lookShaderSet.label,
                if (state.lookFastForward) "Select + R2 fast forward" else "No fast forward",
                if (state.lookResolution) "Resolution to suit this chip" else "Resolution left as it is"
            ).joinToString(" · "), readable = true)
        if (state.gpuDrivers.isNotEmpty()) InfoRow("Graphics driver", state.gpuDriver.label, readable = true)
        // test 74q: only on a Retroid Pocket 5 or Flip 2, and only for a new setup; off unless the user switches it on.
        if (state.speakerEqOffered && state.fromScratch) SwitchRow("Better speaker sound (JamesDSP)",
            (if (state.speakerEq) "On: " else "Off. ") + com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.WARNING, state.speakerEq) { viewModel.setSpeakerEq(it) }
        SwitchRow("Skip Google's scan for these installs", if (state.skipScan) "On: Google Play Protect doesn't scan the apps RGF Setup installs during a run, so none waits for your tap. Turned back on straight after the installs, or within 2 hours at the latest"
            else "Off: an app Google flags (e.g. RA Offline Proxy) waits for you to tap More details, then Install anyway", state.skipScan) { viewModel.setSkipScan(it) }
        InfoRow("RetroAchievements", state.raUser?.let { "$it · ${if (state.raHardcore) "Hardcore" else "Softcore"}" } ?: "Not signed in", readable = true)
        if (!state.tapHelperOn && !state.tapHelperAuto) {
            InfoRow("Tap helper is off", "Apps still install, but the steps inside the emulators (game folders, controls, sign-ins) will be skipped") {
                GoldTextButton(onClick = { viewModel.wizardGo(1) }) { Text("Access") }
            }
        }
        // 1.0.1 language support: Android 13+ switches each app to English for the run by itself; older Androids can't.
        if (!com.example.sdcardautoloadforandroidsetup.data.AppLocale.perAppSupported && com.example.sdcardautoloadforandroidsetup.data.AppLocale.handheldNotEnglish())
            InfoRow("Language", com.example.sdcardautoloadforandroidsetup.data.AppLocale.OLD_ANDROID_NOTE, readable = true)
        // Plan F5: apps a cut-off run left in English.
        val stillEnglish = remember(state.isRunning) { com.example.sdcardautoloadforandroidsetup.data.AppLocale.leftOver() }
        if (stillEnglish.isNotEmpty())
            InfoRow("Language", "${stillEnglish.size} app(s) are still in English from the last run. " + com.example.sdcardautoloadforandroidsetup.data.AppLocale.RETRY_NOTE, readable = true)
        if (!state.canRun) {
            InfoRow("Not ready yet", "Finish the Access page first (all files access, and Wireless debugging, Shizuku or the Retroid / AYN root service connected)") {
                GoldTextButton(onClick = { viewModel.wizardGo(1) }) { Text("Access") }
            }
        }
        Lede(if (state.coverOn) "Leave the handheld plugged in and don't touch it until it says Done. A black cover hides the apps while they're set up."
            else "Leave the handheld plugged in and don't touch it until it says Done.")
        GoldButton(
            onClick = { viewModel.wizardStart(if (state.fromScratch) "new" else "restore") },
            enabled = state.canRun && preflight?.canStart == true && (state.fromScratch || state.restoreProfile.isNotBlank()),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text("START SETUP", style = MaterialTheme.typography.titleMedium) }
    }
}

/** The apps a wizard run covers, by name, and the ticked ones it can't install. */
@Composable
private fun PlanRows(state: DashboardUiState, viewModel: MainViewModel) {
    var plan by remember { mutableStateOf<List<String>?>(null) }
    var skipped by remember { mutableStateOf<List<RunResult>>(emptyList()) }
    LaunchedEffect(state.systemsOn, state.frontEndsOn, state.selectedVolume, state.apps, state.pickerSelected, state.pickerOpen) {
        plan = viewModel.wizardPlan()
        skipped = viewModel.wizardSkipped()
    }
    val names = plan
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InfoRow(
            if (names.isNullOrEmpty()) "This run installs and sets up:" else "This run installs and sets up (${names.size}, with Obtainium, which keeps them updated, and the apps already installed here):",
            when {
                names == null -> "Reading the app list…"
                names.isEmpty() -> "No apps could be listed. Press Change to see the app list."
                else -> names.joinToString() + ". Apps you already had are left alone unless you say so. You are asked first about apps you already had. Change opens the list to tick or untick apps."
            }, readable = true
        ) { GoldTextButton(onClick = { viewModel.setPickerOnly(false); viewModel.openPicker(forPlan = true) }) { Text("Change") } }
        skipped.forEach { r ->
            InfoRow("${r.app}: left out", r.note, readable = true) {
                if (r.pkg == ESDE_ID) GoldTextButton(onClick = { viewModel.wizardGo(7) }) { Text("Choose APK") }
                else GoldTag("Check", container = Color.Transparent, content = GoldenTheme.status.warn)
            }
        }
    }
}

/** A script's reason without its search patterns: they mean nothing to the person reading (the log keeps them). */
internal fun plainWords(note: String): String = PATTERN.replace(note) { m ->
    val words = m.groupValues[1].split('|').map { it.replace(Regex("[\\^$\\\\]|\\(\\?i\\)"), "").trim() }.filter { w -> w.isNotEmpty() && w.none { it in "*+[](){}" } }
    val rest = m.groupValues[2]
    if (words.size == 1) "it was waiting for \"${words[0]}\", which $rest" else "the page it was waiting for $rest"
}
private val PATTERN = Regex("\"([^\"]*)\" (didn't appear|didn't close)")

/** One app on the Done page: its name, package and what to say about it. */
internal class DoneRow(val app: String, val pkg: String, val text: String)

/** The last run's results, one row per app in the group that fits it; Skipped also lists left-out parts of apps that were set up. */
internal class DoneGroups(state: DashboardUiState) {
    val checked = mutableListOf<DoneRow>()
    val unchecked = mutableListOf<DoneRow>()
    val leftAlone = mutableListOf<DoneRow>()
    val skipped = mutableListOf<DoneRow>()
    /** Installed and nothing else: from a pasted link, or an app RGF Setup has no steps for. */
    val installedOnly = mutableListOf<DoneRow>()
    val failed = mutableListOf<DoneRow>()

    init {
        fun parts(rows: List<RunResult>) = rows.joinToString("\n") { r ->
            (if (r.part == "app") "" else r.part.replaceFirstChar { it.uppercase() }) + (if (r.part == "app" || r.note.isEmpty()) "" else ": ") + (if (r.status == RunStatus.FAILED) plainWords(r.note) else r.note)
        }
        // By package: the app list and the card's instructions can name the same app differently.
        for (rows in state.results.groupBy { it.pkg.ifEmpty { it.app } }.values) {
            val pkg = rows.first().pkg
            val name = rows.map { it.app }.filter { it != pkg }.minByOrNull { it.length } ?: pkg
            fun of(vararg s: RunStatus) = rows.filter { it.status in s }
            fun row(list: List<RunResult>) = DoneRow(name, pkg, parts(list))
            val bad = of(RunStatus.FAILED)
            if (bad.isNotEmpty()) { failed += row(bad); continue }
            val seen = of(RunStatus.CHECKED)
            val unseen = of(RunStatus.NOT_CHECKED)
            val did = of(RunStatus.CHECKED, RunStatus.NOT_CHECKED, RunStatus.DONE)
            // Build 72o (review H4): "Set up and checked" lists only the parts that were checked (and its install); its other
            // done parts go under "not checked" as "done, not checked".
            if (seen.isNotEmpty() && unseen.isEmpty()) {
                val (installs, rest) = of(RunStatus.DONE).partition { it.part == "install" }
                checked += row(seen + installs)
                if (rest.isNotEmpty()) unchecked += row(rest.map { it.copy(note = listOf("done, not checked", it.note).filter { n -> n.isNotEmpty() }.joinToString("; ")) })
            }
            else if (rows.any { it.part == INSTALL_ONLY }) installedOnly += DoneRow(name, pkg, "Installed, not set up")
            else if (did.isNotEmpty() && state.apps.isNotEmpty() && pkg !in state.knownApps && did.all { it.part == "install" }) installedOnly += DoneRow(name, pkg, "RGF Setup doesn't set this one up")
            else if (did.isNotEmpty()) unchecked += row(did)
            of(RunStatus.LEFT_ALONE).takeIf { it.isNotEmpty() }?.let { leftAlone += row(it) }
            of(RunStatus.SKIPPED).takeIf { it.isNotEmpty() }?.let { skipped += row(it) }
        }
        // Steps with a problem no app above accounts for, and those that had nothing to work with.
        val noAppFailed = failed.isEmpty()
        for (s in state.resultSteps) {
            val own =s.id == "card" || s.id == "bios_check"
            if (s.status == StepStatus.FAILED && (own || noAppFailed || s.details.startsWith("Not finished")) ||
                s.status == StepStatus.SKIPPED && s.details.startsWith("Needs"))
                failed += DoneRow(s.title, "", s.details)
            else if (s.status == StepStatus.PENDING || s.status == StepStatus.IN_PROGRESS) failed += DoneRow(s.title, "", "Not finished")
        }
    }
}

/** Stop, asked twice: a stray button press during a run must not end it. */
@Composable
private fun StopRow(state: DashboardUiState, viewModel: MainViewModel) {
    var sure by remember { mutableStateOf(false) }
    if (state.stopping) InfoRow("Stopping", "It stops after the current step. You can continue it later.", readable = true)
    else if (!sure) GoldOutlinedButton(onClick = { sure = true }) { Text("Stop") }
    else InfoRow("Stop now?", "It stops after the current step. You can continue it later.") {
        Row {
            GoldTextButton(onClick = { sure = false }) { Text("Keep going") }
            GoldTextButton(onClick = { sure = false; viewModel.stopRun() }) { Text("Stop") }
        }
    }
}

/** The apps this run has worked on so far, each lit as it finishes; an app with a problem is marked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunApps(state: DashboardUiState) {
    val rows = state.results.filter { it.pkg.isNotEmpty() && it.status != RunStatus.LEFT_ALONE }.groupBy { it.pkg }
    if (rows.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { (pkg, all) ->
            val name = all.map { it.app }.filter { it != pkg }.minByOrNull { it.length } ?: pkg
            val bad = all.any { it.status == RunStatus.FAILED }
            val ready = all.any { it.part != "install" && it.status != RunStatus.SKIPPED }
            Row(
                Modifier.ink(if (bad) MaterialTheme.colorScheme.errorContainer else if (ready) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, 11.dp, 0.dp, 2.dp)
                    .padding(horizontal = 8.dp, vertical = 5.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppIcon(pkg, name, 22.dp)
                Text(name + if (bad) " · check" else if (ready) " ✓" else "", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun RunPage(state: DashboardUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val done = state.steps.count { it.status != StepStatus.PENDING && it.status != StepStatus.IN_PROGRESS }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.isRunning) {
            val saving = state.runningLabel.startsWith("Saving") || state.runningLabel.startsWith("Captur")
            Text(state.runningLabel.ifBlank { "Setting up" }, style = MaterialTheme.typography.titleLarge)
            Lede(if (saving) "Saving this setup to the card." else "Hands off. RGF Setup is getting your handheld ready.")
            GlowBar(if (state.steps.isEmpty()) 0f else done.toFloat() / state.steps.size)
            Text("$done of ${state.steps.size} steps finished", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!saving) RunApps(state)
            // Build 72o (review H6): the exact taps, and buttons straight to Developer options / Wireless debugging. The run waits.
            if (state.wdOff) {
                InfoRow("Wireless debugging turned off", com.example.sdcardautoloadforandroidsetup.data.Build72cRules.WD_OFF_STEPS, readable = true) {
                    GoldTextButton(onClick = { try { context.startActivity(com.example.sdcardautoloadforandroidsetup.data.AdbWireless.settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {} }) { Text("Open Developer options") }
                }
                InfoRow("Or go straight there", "Opens the Wireless debugging page, where the switch is at the top.", readable = true) {
                    GoldTextButton(onClick = { try { context.startActivity(com.example.sdcardautoloadforandroidsetup.data.AdbWireless.wirelessDebuggingIntent(context)) } catch (_: Exception) {} }) { Text("Open Wireless debugging") }
                }
            }
            StopRow(state, viewModel)
            state.steps.forEach { s ->
                val mark = when (s.status) {
                    StepStatus.COMPLETED -> "✓"; StepStatus.FAILED -> "✗"; StepStatus.IN_PROGRESS -> "▸"
                    StepStatus.SKIPPED -> "–"; StepStatus.PENDING -> "·"
                }
                Text("$mark  ${s.title}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                    modifier = Modifier.fillMaxWidth().readableRow())
            }
            val latest = if (saving) emptyList() else state.results.filter { it.status != RunStatus.LEFT_ALONE }.takeLast(5).reversed()
            if (latest.isNotEmpty()) {
                Text("Latest", style = MaterialTheme.typography.titleSmall)
                latest.forEach { r ->
                    val mark = when (r.status) {
                        RunStatus.DONE, RunStatus.CHECKED, RunStatus.NOT_CHECKED -> "✓"
                        RunStatus.FAILED -> "✗"
                        RunStatus.SKIPPED, RunStatus.LEFT_ALONE -> "–"
                    }
                    Text("$mark  ${r.app}, ${r.part}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                        modifier = Modifier.fillMaxWidth().readableRow())
                }
            }
        } else {
            Lede("Nothing is running.")
            GoldOutlinedButton(onClick = { viewModel.wizardGo(0) }) { Text("Back to the start") }
        }
    }
}

/** Asked before every run: confirm the RetroAchievements login, sign in, or choose to go without. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RaConfirmDialog(state: DashboardUiState, viewModel: MainViewModel) {
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(state.raUser) { if (state.raUser != null) pass = "" }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.raAnswer(false) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("RetroAchievements", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                if (state.raUser != null) {
                    item { Text("Signed in as ${state.raUser} · ${if (state.raHardcore) "Hardcore" else "Softcore"}. Is this right?", style = MaterialTheme.typography.bodyMedium) }
                    item { GoldButton(onClick = { viewModel.raAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text("Yes, start setup") } }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldTextButton(onClick = { viewModel.raSignOut() }) { Text("Use a different login") }
                            GoldTextButton(onClick = { viewModel.raSetHardcore(!state.raHardcore) }) {
                                Text(if (state.raHardcore) "Change to Softcore" else "Change to Hardcore")
                            }
                            GoldTextButton(onClick = { viewModel.raAnswer(false) }) { Text("Cancel") }
                        }
                    }
                } else {
                    item { Text("You're not signed in. Sign in now and Set Up signs every emulator that supports it in for you.", style = MaterialTheme.typography.bodyMedium) }
                    item { OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Password") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
                    }
                    if (state.raMessage.isNotEmpty()) item { Text(state.raMessage, style = MaterialTheme.typography.bodySmall) }
                    item {
                        GoldButton(onClick = { viewModel.raSignIn(user, pass) },
                            enabled = !state.raBusy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.raBusy) "Signing in…" else "Sign in")
                        }
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldTextButton(onClick = { viewModel.raAnswer(true) }, enabled = !state.raBusy) { Text("Set up without RetroAchievements") }
                            GoldTextButton(onClick = { viewModel.raAnswer(false) }) { Text("Cancel") }
                        }
                    }
                }
            }
        }
    }
}

/** Asked before a new setup when there are APKs already on the handheld or card. */
@Composable
fun OwnApkDialog(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.ownApkAnswer(null) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Use APKs you already have?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text("${state.ownApkAsk} APK file(s) were found in Download or on the card. RGF Setup can use one instead of downloading it, " +
                        "but only if it has the same name and size as the newest version and is the right app. Older versions are still downloaded. Your files are never changed or deleted.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                item { GoldButton(onClick = { viewModel.ownApkAnswer(false) }, modifier = Modifier.fillMaxWidth()) { Text("No, download everything") } }
                item { GoldOutlinedButton(onClick = { viewModel.ownApkAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text("Yes, use matching files") } }
                item { GoldTextButton(onClick = { viewModel.ownApkAnswer(null) }) { Text("Cancel") } }
            }
        }
    }
}

/** 76y36 (owner, 12 Dec): paid Play Store apps older than the version RGF Setup tested, before a run. "Update now" opens each one's store page. */
@Composable
fun PlayUpdatesDialog(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.playAnswer(false) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Update your Play Store apps first?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text("These are older than the versions RGF Setup was tested with. Update now opens each one in the Play Store: tap Update " +
                        "there, then come back here and tap it again for the next one.", style = MaterialTheme.typography.bodyMedium)
                }
                state.playAsk.forEach { a ->
                    item { Text("${a.name}: yours is ${a.installed}, tested with ${a.tested}", style = MaterialTheme.typography.bodyMedium) }
                }
                item { GoldButton(onClick = { viewModel.playUpdateNext() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.playAsk.size > 1) "Update now (${state.playAsk.size} apps)" else "Update now") } }
                item { GoldOutlinedButton(onClick = { viewModel.playAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text("Start without updating") } }
                item { GoldTextButton(onClick = { viewModel.playAnswer(false) }) { Text("Back") } }
            }
        }
    }
}

/** Before a run that sets up Eden, Vita3K or a PS3 emulator: the keys and firmware it will use, and a choice. */
@Composable
fun KeysDialog(state: DashboardUiState, viewModel: MainViewModel) {
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pending?.let { viewModel.setFirmwareFile(it, uri) }
        pending = null
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.keysAnswer(false) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            Column {
            LazyColumn(modifier = Modifier.weight(1f, fill = false), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Keys and firmware", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text("These are the files Set Up will use. Tap another one to change it. Your keys should be as new as your firmware. " +
                        "An emulator that already has firmware keeps it.", style = MaterialTheme.typography.bodyMedium)
                }
                if (state.keysMessage.isNotEmpty()) item { Text(state.keysMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                state.keysAsk.forEach { row ->
                    item(key = row.key) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${row.label} · ${row.apps}", style = MaterialTheme.typography.titleSmall)
                            if (row.options.isEmpty()) Text("Not found on the card", style = MaterialTheme.typography.bodySmall)
                            row.options.forEach { path ->
                                val f = java.io.File(path)
                                GoldChip(selected = path == row.path, onClick = { viewModel.keysPick(row.key, path) },
                                    label = { Text("${f.parentFile?.name.orEmpty()}/${f.name}") })
                            }
                            GoldTextButton(onClick = { pending = row.key; picker.launch(arrayOf("*/*")) }) { Text("Choose another file") }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GoldButton(onClick = { viewModel.keysAnswer(true) }, modifier = Modifier.weight(1f)) { Text("Use these and start") }
                GoldTextButton(onClick = { viewModel.keysAnswer(false) }) { Text("Cancel") }
            }
            }
        }
    }
}

/** Asked before a run that sets up Cannoli: it can move some games inside the shared games folder. */
@Composable
fun CannoliDialog(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.cannoliAnswer(null) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Let Cannoli use your Roms folder?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text("Cannoli moves some games into a subfolder beside where they were: multi-disc games, and games made of a loose .cue with .bin files. " +
                        "It doesn't delete games. It can do this again later when you add games like these.", style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    Text("If you have already set up emulators or other front ends, rescan their Roms folders afterwards. Until then those games may not start from them, " +
                        "and may lose their artwork or favourites there.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                item { GoldButton(onClick = { viewModel.cannoliAnswer(false) }, modifier = Modifier.fillMaxWidth()) { Text("Set up Cannoli without my games") } }
                item { GoldOutlinedButton(onClick = { viewModel.cannoliAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text("Allow, I'll rescan") } }
                item { GoldTextButton(onClick = { viewModel.cannoliAnswer(null) }, enabled = !state.isRunning) { Text("Cancel") } }
            }
        }
    }
}

/** Asked before a run when the user already had apps Golden Card would set up. Leaving them alone is the main choice. */
/** Games for a system on internal storage and on the card: which to use (owner, 26 Nov). */
@Composable
fun RomPlacesDialog(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.romAskDone(false) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Game folders on internal storage and the SD card", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item { Text("Which one should each system use? Front ends that take several folders get both.", style = MaterialTheme.typography.bodyMedium) }
                item { ChoiceRow("All of them", listOf("Internal storage" to state.romPlaces.values.all { it }, "SD card" to state.romPlaces.values.none { it })) { i ->
                    viewModel.setAllRomPlaces(i == 0) } }
                state.romAsk.forEach { a ->
                    item {
                        val inside = state.romPlaces[a.system] == true
                        ChoiceRow(a.label, listOf("Internal (${a.internal})" to inside, "SD card (${a.card})" to !inside)) { i -> viewModel.setRomPlace(a.system, i == 0) }
                    }
                }
                item { GoldButton(onClick = { viewModel.romAskDone(true) }, modifier = Modifier.fillMaxWidth()) { Text("Use these") } }
                item { GoldTextButton(onClick = { viewModel.romAskDone(false) }) { Text("Back") } }
            }
        }
    }
}

@Composable
fun OwnedAppsDialog(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.ownedAnswer(false) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("You already have some of these apps", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item { Text("RGF Setup didn't install these, so they are left as they are. Tick one to set it up too, if this run covers it: " +
                    "that can change its settings, controls and folders.", style = MaterialTheme.typography.bodyMedium) }
                state.ownedAsk.forEach { a ->
                    item {
                        val on = a.packageName in state.ownedTicked
                        SwitchRow(a.name, if (on) "Will be set up" else "Left as it is", on) { viewModel.toggleOwned(a.packageName) }
                    }
                }
                item {
                    GoldButton(onClick = { viewModel.ownedAnswer(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.ownedTicked.isEmpty()) "Leave them as they are" else "Set up the ${state.ownedTicked.size} ticked, leave the rest")
                    }
                }
                item { GoldTextButton(onClick = { viewModel.ownedAnswer(false) }) { Text("Cancel") } }
            }
        }
    }
}

/**
 * 72s (S2): before a run of only the picked apps, the games folder it will use ("Games folder: <path> (N games)") with Use
 * this / Change (the same picker as Your folders' Change), and the BIOS folder only when a ticked app needs BIOS. No games
 * folder: said plainly, with Change or "Make <storage>/Roms".
 */
@Composable
fun FolderAskDialog(ask: MainViewModel.FolderAsk, state: DashboardUiState, viewModel: MainViewModel) {
    var pending by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && pending.isNotEmpty()) viewModel.folderAskChanged(pending, uri)
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.folderAskAnswer("cancel") },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Your folders", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                item { Text(ask.gamesLine, style = MaterialTheme.typography.bodyMedium) }
                item {
                    GoldTextButton(onClick = { pending = "games"; picker.launch(null) }, enabled = !state.isRunning) { Text("Change") }
                }
                ask.makeAt?.let { at ->
                    item { GoldTextButton(onClick = { viewModel.folderAskAnswer("make") }) { Text("Make $at") } }
                }
                ask.biosLine?.let { b ->
                    item { Text(b, style = MaterialTheme.typography.bodyMedium) }
                    item { GoldTextButton(onClick = { pending = "bios"; picker.launch(null) }, enabled = !state.isRunning) { Text("Change BIOS folder") } }
                }
                item {
                    GoldButton(onClick = { viewModel.folderAskAnswer("use") }, enabled = ask.games.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Use this") }
                }
                item { GoldTextButton(onClick = { viewModel.folderAskAnswer("cancel") }) { Text("Cancel") } }
            }
        }
    }
}

/** 72u: a games-folder walk running off the main thread (it can take a while on a card with thousands of games). */
@Composable
fun LookingAtGamesDialog() {
    androidx.compose.ui.window.Dialog(onDismissRequest = {}, properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false)) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Text("Looking at your games…", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(24.dp))
        }
    }
}

/** Before Start when an app on the list has first-run terms (owner item 5): may Set Up accept them for the user? */
@Composable
fun TermsDialog(state: DashboardUiState, viewModel: MainViewModel) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.termsAnswer(null) },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
            LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text(if (state.termsApps.isEmpty()) "Before Start" else "Accept these apps' first-run terms for you?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }) }
                if (state.termsPaid.isNotEmpty()) {
                    item { Text("Update to default settings?", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                    item {
                        Text("Retro Game Corps' settings for " + state.termsPaid.joinToString { viewModel.paidName(it) } +
                            ". Saves, RetroAchievements and the licence are never touched.", style = MaterialTheme.typography.bodyMedium)
                    }
                    item {
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (state.termsPaidYes == true) GoldButton(onClick = { viewModel.paidPreAnswer(true) }) { Text("Yes, update them") }
                            else GoldOutlinedButton(onClick = { viewModel.paidPreAnswer(true) }) { Text("Yes, update them") }
                            if (state.termsPaidYes == false) GoldButton(onClick = { viewModel.paidPreAnswer(false) }) { Text("No, keep theirs") }
                            else GoldOutlinedButton(onClick = { viewModel.paidPreAnswer(false) }) { Text("No, keep theirs") }
                        }
                    }
                }
                if (state.termsApps.isNotEmpty()) {
                    item { Text("First-run terms", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                    item {
                        Text(state.termsApps.joinToString() + " " + (if (state.termsApps.size == 1) "opens" else "open") +
                            " on a terms page the first time. RGF Setup can press its Start or Accept button for you. The Info tab says more.",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    item { GoldButton(onClick = { viewModel.termsAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text("Yes, accept them for me") } }
                    item { GoldOutlinedButton(onClick = { viewModel.termsAnswer(false) }, modifier = Modifier.fillMaxWidth()) { Text("No, I'll do it in each app") } }
                }
                item { GoldTextButton(onClick = { viewModel.termsAnswer(null) }) { Text("Cancel") } }
            }
        }
    }
}
