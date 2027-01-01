package com.example.sdcardautoloadforandroidsetup.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.verticalScroll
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
private val PAGE_TITLES = listOf("Welcome", "Access", "What to set up", "Tidy the card", "Systems", "Look and feel",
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
                Text(stringResource(R.string.ui_rgf_setup), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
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
            if (state.hasResults) GoldOutlinedButton(onClick = { viewModel.openResults(true) }) { Text(stringResource(R.string.ui_results)) }
            Spacer(Modifier.size(8.dp))
            GoldOutlinedButton(onClick = { viewModel.setAdvanced(true) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_advanced)) }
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
                Text(tr(PAGE_TITLES[page]), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            }
            // 1.0.1: a newer RGF Setup is out (checked once a day; Info page switch).
            if (page == 0 && state.updateAvailable.isNotEmpty()) item { UpdateBanner(state.updateAvailable, state.updateUrl) }
            // Owner: Ko-fi, YouTube and Patreon above the fold on short screens (Classic 1080x1240, Konkr 960x720).
            // 23 Dec (owner): the same support card as the results, on every screen size.
            if (page == 0) item { SupportCard() }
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
                if (page > 0) GoldOutlinedButton(onClick = { viewModel.wizardGo(prevPage(page, restore)) }) { Text(stringResource(R.string.ui_back)) }
                Spacer(Modifier.weight(1f))
                if (page in OPTIONAL_PAGES) GoldTextButton(onClick = {
                    if (page == 3) viewModel.setTidy(roms = false, bios = false)
                    if (page == 5) viewModel.setLook(apply = false)
                    viewModel.wizardGo(nextPage(page, restore))
                }) { Text(stringResource(R.string.ui_skip)) }
                when (page) {
                    0 -> {} // its Start button and support card are on the page
                    8 -> GoldButton(onClick = { viewModel.wizardStart(if (state.fromScratch) "new" else "restore") },
                        enabled = state.canRun && preflight?.canStart == true && (state.fromScratch || state.restoreProfile.isNotBlank())) { Text(stringResource(R.string.ui_start_setup)) }
                    4 -> GoldButton(onClick = { viewModel.systemsNext(nextPage(page, restore)) }) { Text(stringResource(R.string.ui_next)) }
                    else -> GoldButton(onClick = { viewModel.wizardGo(nextPage(page, restore)) }) { Text(stringResource(R.string.ui_next)) }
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

/**
 * 23 Dec (owner): "Report a problem". Saves the diagnostics zip (as Export does), then opens either a GitHub issue that is
 * already filled in (free account needed) or RetroGodFox's Discord. Nothing is sent by itself. No email address in the app
 * (owner: keep it hidden); 1.0.5 moves reports to the owner's own website. Titles start "[RGF Setup report]".
 */
internal const val REPORT_ISSUES = "https://github.com/GetFoxed224/RGF-Setup/issues/new"

internal fun reportDetails(context: android.content.Context, failed: List<String>): Pair<String, String> {
    val version = try { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() } catch (_: Exception) { "" }
    val device = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL).filter { it.isNotBlank() }.joinToString(" ")
    val title = "[RGF Setup report] " + version + " - " + device + (if (failed.isEmpty()) "" else " - " + failed.take(3).joinToString(", "))
    val body = buildString {
        appendLine("Sent from the RGF Setup app.")
        appendLine()
        appendLine("RGF Setup: " + version)
        appendLine("Handheld: " + device)
        appendLine("Android: " + android.os.Build.VERSION.RELEASE)
        appendLine("Apps with a problem: " + (if (failed.isEmpty()) "none listed" else failed.joinToString(", ")))
        appendLine()
        appendLine("What happened (please describe):")
        appendLine()
    }
    return title to body
}

internal fun reportProblem(context: android.content.Context, viewModel: MainViewModel, failed: List<String>, onDiscord: Boolean) {
    viewModel.exportDiagnosticsThen { f ->
        val (title, body) = reportDetails(context, failed)
        if (onDiscord) android.widget.Toast.makeText(context, Phrases.translate(context, f.name + " is in your Download folder: add it to your Discord message"), android.widget.Toast.LENGTH_LONG).show()
        try {
            if (onDiscord) {
                // Discord takes a typed message plus the file, which the person adds from Download.
                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(context.getString(com.example.sdcardautoloadforandroidsetup.R.string.support_discord))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                val text = body + "Diagnostics: please attach " + f.name + " from the Download folder (tap \"Paste, drop, or click to add files\" below).\n"
                val url = REPORT_ISSUES + "?title=" + android.net.Uri.encode(title) + "&body=" + android.net.Uri.encode(text)
                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            viewModel.addLog("Report: " + (if (onDiscord) "Discord opened; add " + f.name + " from the Download folder to your message" else "GitHub issue opened; attach " + f.name + " from the Download folder") + ". Nothing is sent until you press send")
        } catch (e: Exception) {
            viewModel.addLog("Couldn't open " + (if (onDiscord) "Discord" else "GitHub") + " (" + e.localizedMessage + "). " + f.name + " is in the Download folder.", true)
        }
    }
}

// ---------------- shared pieces ----------------

@Composable
private fun Lede(text: String) {
    Text(tr(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = if (readable) Modifier.fillMaxWidth().readableRow() else Modifier.fillMaxWidth()
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr(title), style = MaterialTheme.typography.titleSmall)
                if (detail.isNotEmpty()) Text(tr(detail), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
        Text(tr(label), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { i, (text, selected) ->
                GoldChip(selected = selected, onClick = { onPick(i) }, label = { Text(tr(text)) })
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
    "io.github.azaharplus.android" -> "AzaharPlus"
    "io.github.lime3ds.android" -> "Azahar (older) / AzaharPlus (built in)"
    "org.citra.emu" -> "Citra"
    "xyz.aethersx2.android" -> "NetherSX2"
    "xyz.aethersx2.cturnip", "xyz.aethersx2.tturnip" -> "NetherSX2 Turnip"
    "com.armsx2" -> "ARMSX2"
    "com.nanodata.armsx" -> "ARMSX1"
    "com.joeyos.dolphinemu" -> "DolphinCS"
    "org.dolphinemu.mmjr" -> "Dolphin MMJR2"
    "com.armsx2.nightly" -> "ARMSX2 Nightly"
    "dev.eden.eden_emulator.nightly" -> "Eden Nightly"
    "com.seedlessds.app" -> "SeedlessDS"
    "org.dolphinemu.dolphinemu" -> "Dolphin"
    "org.vita3k.emulator" -> "Vita3K"
    "com.rfandango.haku_x" -> "hakuX"
    "com.izzy2lost.x1box" -> "X1 Box"
    "app.gamenative" -> "GameNative"
    "com.droiddeck.launcher" -> "DroidDeck"
    "dev.eden.eden_emulator" -> "Eden"
    "dev.igawa6.edenduo" -> "Eden Duo"
    "dev.lemon.lemon_emulator" -> "Lemon"
    "info.cemu.cemu" -> "Cemu"
    "info.cemu.cemu.watermelonu" -> "WatermelonU"
    "aenu.aps3e" -> "aPS3e"
    "com.armsx3" -> "ARMSX3"
    "xendroid.compose" -> "Xendroid"
    "emu.x360mobile.com" -> "X360 Mobile"
    "app.bones360.emu" -> "360 Bones"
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
        if (found == null) Lede(stringResource(R.string.ui_checking_this_handheld))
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
                InfoRow(title, f.text, readable = true) { GoldTag(tr(tag), container = Color.Transparent, content = color) }
            }
            if (shown.isNotEmpty()) GoldTextButton(onClick = preflight.recheck) { Text(stringResource(R.string.ui_check_again)) }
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
                Text(stringResource(R.string.ui_rgf_setup), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.ui_put_your_card_in_press_start), style = MaterialTheme.typography.titleMedium)
                Lede(stringResource(R.string.ui_have_your_games_bios_and_keys))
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
        Text(stringResource(R.string.ui_start), style = MaterialTheme.typography.headlineLarge, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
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
        ) { StatusTag(true, stringResource(R.string.ui_found), "") }
        if (state.handheldGuess.isNotBlank()) Text(tr(state.handheldGuess), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GoldTextButton(onClick = { viewModel.saveDeviceReport() }, enabled = !state.isRunning) {
            Text(stringResource(R.string.ui_not_right_save_this_handheld_s))
        }
        val v = state.selectedVolume
        InfoRow(
            v?.label ?: "No SD card found",
            if (v != null) tr(v.formattedFreeSpace) else stringResource(R.string.ui_put_the_card_in_then_press),
            readable = v != null
        ) {
            if (v != null) StatusTag(state.hasAllFilesAccess, stringResource(R.string.ui_ready), stringResource(R.string.ui_needs_access))
            else GoldTextButton(onClick = { viewModel.refreshStorageAndPermissions() }) { Text(stringResource(R.string.ui_refresh)) }
        }
        if (state.gamesSummary.isNotEmpty()) Text(tr("Games found: " + state.gamesSummary) +
            (if (state.gamesSummary.contains("no games yet")) ". " + tr("An empty games folder is fine: add games there later.") else ""),
            style = MaterialTheme.typography.bodySmall)
        if (state.volumes.size > 1) {
            Text(stringResource(R.string.ui_use_a_different_card_or_storage), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.volumes.forEach { vol ->
                    GoldChip(selected = vol.path.absolutePath == v?.path?.absolutePath, onClick = { viewModel.selectVolume(vol) },
                        label = { Text("${tr(vol.label)} · ${tr(vol.formattedFreeSpace)}") })
                }
            }
        }
        val ctx = LocalContext.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldTextButton(onClick = { shareLog(ctx, viewModel) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_export_diagnostics)) }
        }
        if (state.interrupted && !state.isRunning) {
            InfoRow(stringResource(R.string.ui_carry_on_where_you_left_off), stringResource(R.string.ui_set_up_stopped_part_way_yes)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldTextButton(onClick = { viewModel.continueRun() }, enabled = state.canRun) { Text(stringResource(R.string.ui_ask_yes)) }
                    GoldTextButton(onClick = { viewModel.forgetStoppedRun() }) { Text(stringResource(R.string.ui_no_start_fresh)) }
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
        Lede(stringResource(R.string.ui_this_is_the_one_fiddly_step))
        InfoRow(stringResource(R.string.ui_all_files_access), stringResource(R.string.ui_lets_rgf_setup_read_the_sd)) {
            if (state.hasAllFilesAccess) StatusTag(true, stringResource(R.string.ui_allowed), "")
            else GoldTextButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) openAllFilesSettings(context)
                else storagePerms.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
            }) { Text(stringResource(R.string.ui_allow)) }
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
            InfoRow(if (viaAdb || !rootThere) stringResource(R.string.ui_gammaos_root) else stringResource(R.string.ui_root_access_magisk), when {
                viaAdb -> stringResource(R.string.ui_connected_to_gammaos_as_root_no)
                root.isGranted -> stringResource(R.string.ui_allowed_rgf_setup_never_changes_the)
                adbTrying -> stringResource(R.string.ui_connecting_to_gammaos)
                asking || root.isAsking -> stringResource(R.string.ui_magisk_is_asking_now_press_grant)
                rootThere && saidNo && magiskApp -> stringResource(R.string.ui_magisk_said_no_before_and_remembers)
                rootThere && saidNo -> stringResource(R.string.ui_magisk_said_no_before_and_remembers_2)
                gamma.openAdb && !gamma.isCore && rootThere -> stringResource(R.string.ui_couldn_t_reach_gammaos_s_adb)
                gamma.openAdb -> stringResource(R.string.ui_couldn_t_reach_gammaos_s_adb_2)
                rootThere -> stringResource(R.string.ui_rgf_setup_needs_root_to_install)
                else -> stringResource(R.string.ui_no_root_found_pair_wireless_debugging)
            }) {
                when {
                    gammaReady -> StatusTag(true, stringResource(R.string.ui_ready), "")
                    adbTrying || asking -> StatusTag(false, "", stringResource(R.string.ui_waiting))
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (gamma.openAdb && !gamma.isCore) GoldTextButton(onClick = { AdbWireless.reconnectAsync(force = true) }) { Text(stringResource(R.string.ui_connect)) }
                        if (rootThere && saidNo && magiskApp) GoldTextButton(onClick = {
                            wentToMagisk = root.openMagiskSuperuser(context)
                        }) { Text(stringResource(R.string.ui_open_magisk)) }
                        else if (rootThere) GoldTextButton(onClick = { ask() }) { Text(stringResource(R.string.ui_allow)) }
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
            InfoRow(stringResource(R.string.ui_retroid_ayn_root_service_recommended), stringResource(R.string.ui_connected_this_retroid_s_own_firmware)) {
                StatusTag(true, stringResource(R.string.ui_connected), "")
            }
            InfoRow(stringResource(R.string.ui_wireless_debugging_fallback), stringResource(R.string.ui_only_if_the_root_service_stops, pairWarn)) {
                GoldTextButton(onClick = { ShizukuShell.rootServiceOff = true; rootOff = true }) { Text(stringResource(R.string.ui_use_instead)) }
            }
        } else if (pserverHere && rootOff) {
            InfoRow(stringResource(R.string.ui_retroid_ayn_root_service_recommended), stringResource(R.string.ui_switched_off_wireless_debugging_is_the, pairWarn)) {
                GoldTextButton(onClick = { ShizukuShell.rootServiceOff = false; rootOff = false }) { Text(stringResource(R.string.ui_use_it)) }
            }
        }
        if (AdbWireless.supported && shizuku != ShizukuState.READY && !gammaReady && !viaPServer && !gammaMagisk) {
            InfoRow(stringResource(R.string.ui_wireless_debugging), if (unpaired && !notesOn) stringResource(R.string.ui_turn_on_notifications_for_rgf_setup) else when (adb.status) {
                AdbWireless.Status.CONNECTED -> if (AdbWireless.isConnected) stringResource(R.string.ui_connected_installs_apps_and_writes_settings) else stringResource(R.string.ui_wireless_debugging_has_switched_off_turn)
                AdbWireless.Status.GUIDING, AdbWireless.Status.PAIRING -> adb.message.ifEmpty { "Follow the notification" } +
                    ". Pull down the notification shade to see each step and type the pairing code there."
                AdbWireless.Status.CONNECTING -> stringResource(R.string.ui_connecting)
                // 76y86 (owner, RG 55G1): say plainly when it is off; the button then opens it instead of a silent retry.
                AdbWireless.Status.NOT_CONNECTED -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !AdbWireless.wirelessDebuggingOn(context))
                    stringResource(R.string.ui_paired_but_wireless_debugging_is_off)
                    else stringResource(R.string.ui_paired_press_connect_wi_fi_on)
                else -> when (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AdbWireless.guideStep(context) else 3) {
                    1 -> stringResource(R.string.ui_step_1_of_3_developer_options)
                    2 -> stringResource(R.string.ui_step_2_of_3_turn_on)
                    else -> stringResource(R.string.ui_step_3_of_3_press_pair)
                }
            }) {
                when (adb.status) {
                    AdbWireless.Status.CONNECTED -> StatusTag(true, stringResource(R.string.ui_connected), "")
                    AdbWireless.Status.CONNECTING, AdbWireless.Status.PAIRING -> StatusTag(false, "", stringResource(R.string.ui_working))
                    AdbWireless.Status.NOT_CONNECTED -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !AdbWireless.wirelessDebuggingOn(context))
                        GoldTextButton(onClick = { try { context.startActivity(AdbWireless.wirelessDebuggingIntent(context)) } catch (_: Exception) { try { context.startActivity(AdbWireless.settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {} } }) { Text(stringResource(R.string.ui_turn_on)) }
                    else GoldTextButton(onClick = { AdbWireless.reconnectAsync(force = true) }) { Text(stringResource(R.string.ui_connect)) }
                    else -> if (!notesOn) GoldTextButton(onClick = { openNoteSettings() }) { Text(stringResource(R.string.ui_turn_on_notifications)) }
                    else if (adb.status != AdbWireless.Status.GUIDING && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && AdbWireless.guideStep(context) == 1)
                        GoldTextButton(onClick = { try { context.startActivity(AdbWireless.settingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS)) } catch (_: Exception) {} }) { Text(stringResource(R.string.ui_about)) }
                    else if (adb.status != AdbWireless.Status.GUIDING && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && AdbWireless.guideStep(context) == 2)
                        GoldTextButton(onClick = { try { context.startActivity(AdbWireless.wirelessDebuggingIntent(context)) } catch (_: Exception) { try { context.startActivity(AdbWireless.settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {} } }) { Text(stringResource(R.string.ui_open)) }
                    else GoldTextButton(onClick = {
                        val needAsk = Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (needAsk) notifyPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AdbWireless.startGuide(context)
                    }) { Text(if (adb.status == AdbWireless.Status.GUIDING) stringResource(R.string.ui_show_steps) else stringResource(R.string.ui_pair)) }
                }
            }
        }
        val viaAdb = (adb.status == AdbWireless.Status.CONNECTED && AdbWireless.isConnected) || viaPServer // 74u: not needed with Retroid's root service either
        if (!viaPServer && !gammaMagisk) InfoRow(if (AdbWireless.supported) stringResource(R.string.ui_shizuku_instead_of_wireless_debugging) else stringResource(R.string.ui_shizuku), when {
            shizuku == ShizukuState.READY -> stringResource(R.string.ui_running_installs_apps_and_writes_settings)
            viaAdb -> stringResource(R.string.ui_not_needed_wireless_debugging_is_connected)
            shizuku == ShizukuState.NEEDS_PERMISSION -> stringResource(R.string.ui_running_but_rgf_setup_needs_permission)
            else -> stringResource(R.string.ui_not_running_start_it_in_the)
        }) {
            when {
                shizuku == ShizukuState.READY -> StatusTag(true, stringResource(R.string.ui_running), "")
                viaAdb -> {}
                shizuku == ShizukuState.NEEDS_PERMISSION -> GoldTextButton(onClick = { viewModel.requestShizukuPermission() }) { Text(stringResource(R.string.ui_allow)) }
                else -> GoldTextButton(onClick = { openShizuku(context) }) { Text(stringResource(R.string.ui_open_shizuku)) }
            }
        }
        if (!viaAdb && shizuku == ShizukuState.NOT_RUNNING && !AdbWireless.supported) {
            val installedShizuku = remember(state.shizukuState) { context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api") != null }
            RowCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.ui_this_handheld_has_android_x_use, Build.VERSION.RELEASE), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.ui_pairing_on_the_handheld_itself_needs),
                        style = MaterialTheme.typography.bodySmall)
                    listOf(
                        if (installedShizuku) "1. Shizuku is installed." else "1. Press Open Shizuku above, download it and install it.",
                        "2. Settings > About: tap Build number 7 times. Then Settings > System > Developer options: turn on USB debugging.",
                        "3. On a computer, install Google's platform-tools (adb) and connect the handheld with a USB cable. Press Allow on the handheld.",
                        "4. In Shizuku, under \"Start by connecting to a computer\", press View command, and run that command on the computer.",
                        "5. Shizuku now says it is running. Come back here, press Check again, then Allow on the Shizuku line."
                    ).forEach { Text(tr(it), style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().readableRow()) }
                }
            }
        }
        InfoRow(stringResource(R.string.ui_tap_helper), if (state.tapHelperAuto) stringResource(R.string.ui_not_needed_set_up_presses_the)
            else stringResource(R.string.ui_presses_the_buttons_inside_each_emulator)) {
            if (state.tapHelperOn) StatusTag(true, stringResource(R.string.ui_on), "")
            else if (state.tapHelperAuto) StatusTag(true, stringResource(R.string.ui_not_needed), "")
            else GoldTextButton(onClick = {
                try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
            }) { Text(stringResource(R.string.ui_turn_on)) }
        }
        if (!state.tapHelperOn && !state.tapHelperAuto && Build.VERSION.SDK_INT >= 33) {
            InfoRow(stringResource(R.string.ui_blocked_by_restricted_setting), stringResource(R.string.ui_android_does_this_to_apps_installed)) {
                GoldTextButton(onClick = {
                    try { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))) } catch (_: Exception) {}
                }) { Text(stringResource(R.string.ui_app_info)) }
            }
        }
        InfoRow(stringResource(R.string.ui_install_apps), when {
            shizuku == ShizukuState.READY -> stringResource(R.string.ui_not_needed_while_shizuku_is_running)
            state.shizukuReady -> stringResource(R.string.ui_not_needed_while_wireless_debugging_is)
            else -> stringResource(R.string.ui_lets_rgf_setup_install_the_emulators)
        }) {
            if (state.hasInstallPackagesAccess || state.shizukuReady) StatusTag(true, stringResource(R.string.ui_allowed), "")
            else GoldTextButton(onClick = { openInstallSettings(context) }) { Text(stringResource(R.string.ui_allow)) }
        }
        GoldTextButton(onClick = { viewModel.refreshStorageAndPermissions() }) { Text(stringResource(R.string.ui_check_again)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HowPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede(stringResource(R.string.ui_what_do_you_want_to_do))
        InfoRow(stringResource(R.string.ui_new_setup), stringResource(R.string.ui_install_and_set_up_everything_from)) {
            GoldChip(selected = state.fromScratch, onClick = { viewModel.setFromScratch(true) }, enabled = !state.isRunning,
                label = { Text(if (state.fromScratch) stringResource(R.string.ui_chosen) else stringResource(R.string.ui_choose)) })
        }
        InfoRow(stringResource(R.string.ui_restore_a_saved_setup), if (state.savedSetups.isEmpty()) stringResource(R.string.ui_no_saved_setups_on_this_card_2)
            else stringResource(R.string.ui_puts_back_the_apps_and_settings)) {
            GoldChip(selected = !state.fromScratch, onClick = { viewModel.setFromScratch(false) },
                enabled = !state.isRunning && state.savedSetups.isNotEmpty(),
                label = { Text(if (!state.fromScratch) stringResource(R.string.ui_chosen) else stringResource(R.string.ui_choose)) })
        }
        if (!state.fromScratch && state.savedSetups.isNotEmpty()) {
            Text(stringResource(R.string.ui_saved_setups_on_this_card), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.savedSetups.forEach { name ->
                    GoldChip(selected = name == state.restoreProfile, onClick = { viewModel.setRestoreProfile(name) },
                        label = { Text(name.replace('_', ' ')) })
                }
            }
        }
        InfoRow(stringResource(R.string.ui_only_some_apps), stringResource(R.string.ui_pick_the_apps_yourself_nothing_else)) {
            GoldTextButton(onClick = { viewModel.setFromScratch(true); viewModel.setPickerOnly(true); viewModel.openPicker() }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_pick_apps)) }
        }
    }
}

@Composable
private fun TidyPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede(stringResource(R.string.ui_optional_sorts_loose_files_into_the))
        SwitchRow(stringResource(R.string.ui_sort_games_into_system_folders),
            if (state.tidyRomCount > 0) stringResource(R.string.ui_x_loose_game_file_s_found, state.tidyRomCount) else stringResource(R.string.ui_no_loose_game_files_found),
            state.tidyRoms, enabled = state.tidyRomCount > 0) { viewModel.setTidy(roms = it) }
        SwitchRow(stringResource(R.string.ui_move_bios_files_out_of_roms),
            if (state.tidyBiosCount > 0) stringResource(R.string.ui_x_loose_bios_file_s_found, state.tidyBiosCount) else stringResource(R.string.ui_no_loose_bios_files_found),
            state.tidyBios, enabled = state.tidyBiosCount > 0) { viewModel.setTidy(bios = it) }
        Lede(stringResource(R.string.ui_rgf_setup_keeps_a_list_of))
        if (state.tidyCanUndo) {
            InfoRow(stringResource(R.string.ui_undo_the_last_tidy), stringResource(R.string.ui_puts_every_moved_file_back_where)) {
                GoldTextButton(onClick = { viewModel.undoTidy() }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_undo)) }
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
        Text(tr(detail), style = MaterialTheme.typography.bodySmall, color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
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
        ChoiceRow(stringResource(R.string.ui_power_level), (1..4).map { (DeviceInfo.TIER_NAMES[it] ?: "$it") to (it == state.tier) }) { i -> viewModel.setTier(i + 1) }
        if (state.tierNote.isNotEmpty()) Text(tr(state.tierNote), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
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
        SwitchRow(stringResource(R.string.ui_add_missing_games_folders), if (state.makeFolders) stringResource(R.string.ui_makes_a_folder_in_roms_for_2)
            else stringResource(R.string.ui_off_no_folders_are_added_an), state.makeFolders) { viewModel.setMakeFolders(it) }
        GoldTextButton(onClick = { viewModel.setFromScratch(true); viewModel.setPickerOnly(false); viewModel.openPicker(forPlan = true) }) { Text(stringResource(R.string.ui_choose_apps_one_by_one)) }
    }
}

@Composable
private fun LookPage(state: DashboardUiState, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Lede(stringResource(R.string.ui_screen_shape_and_resolution_cover_retroarch))
        SwitchRow(stringResource(R.string.ui_change_how_games_look), if (state.lookApply) stringResource(R.string.ui_set_up_applies_the_choices_below) else stringResource(R.string.ui_off_every_app_keeps_its_own),
            state.lookApply) { viewModel.setLook(apply = it) }
        if (state.lookApply) {
        val shapes = RetroArchSetup.Shape.entries
        ChoiceRow(stringResource(R.string.ui_screen_shape), shapes.map { it.label to (it == state.lookShape) }) { viewModel.setLook(shape = shapes[it]) }
        val sets = RetroArchSetup.ShaderSet.entries
        ChoiceRow(stringResource(R.string.ui_shaders_crt_on_tv_consoles_lcd), sets.map { set ->
            (set.label + if (set.minTier > state.tier) " · best on ${DeviceInfo.TIER_NAMES[set.minTier]} power" else "") to (set == state.lookShaderSet)
        }) { viewModel.setLook(shaderSet = sets[it]) }
        SwitchRow(stringResource(R.string.ui_resolution_to_suit_this_chip), stringResource(R.string.ui_sharper_pictures_where_the_chip_and),
            state.lookResolution) { viewModel.setLook(resolution = it) }
        ChoiceRow(stringResource(R.string.ui_fast_forward), listOf("Select + R2" to state.lookFastForward, "Off" to !state.lookFastForward)) {
            viewModel.setLook(fastForward = it == 0)
        }
        }
        if (state.gpuDrivers.isNotEmpty()) ChoiceRow(stringResource(R.string.ui_graphics_driver_eden_azahar_dolphin_and),
            state.gpuDrivers.mapIndexed { i, d -> (d.label + if (i == 0) " · recommended" else "") to (d == state.gpuDriver) }) { viewModel.setGpuDriver(state.gpuDrivers[it]) }
        SwitchRow(stringResource(R.string.ui_download_game_covers), stringResource(R.string.ui_duckstation_and_nethersx2_fetch_box_art),
            state.gameCovers) { viewModel.setGameCovers(it) }
        SwitchRow(stringResource(R.string.ui_hands_off_cover), stringResource(R.string.ui_a_black_screen_over_the_apps),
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
                    Text(stringResource(R.string.ui_signed_in_as_x_set_up, state.raUser.orEmpty()),
                        style = MaterialTheme.typography.bodySmall)
                    GoldTextButton(onClick = { viewModel.raSignOut() }) { Text(stringResource(R.string.ui_sign_out)) }
                } else {
                    Text(stringResource(R.string.ui_sign_in_once_here_and_set),
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = raUser, onValueChange = { raUser = it }, label = { Text(stringResource(R.string.ui_username)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = raPass, onValueChange = { raPass = it }, label = { Text(stringResource(R.string.ui_password)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
                    GoldButton(onClick = { viewModel.raSignIn(raUser, raPass) },
                        enabled = !state.raBusy) { Text(stringResource(R.string.ui_sign_in)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldChip(selected = !state.raHardcore, onClick = { viewModel.raSetHardcore(false) }, label = { Text(stringResource(R.string.ui_softcore_save_states_work)) })
                    GoldChip(selected = state.raHardcore, onClick = { viewModel.raSetHardcore(true) }, label = { Text(stringResource(R.string.ui_hardcore_no_save_states)) })
                }
                if (state.raMessage.isNotEmpty()) Text(tr(state.raMessage), style = MaterialTheme.typography.bodySmall)
            }
        }
        InfoRow(stringResource(R.string.ui_scraped_media_folder), plainFolder(state.mediaFolder.ifEmpty { "ES-DE's artwork folder on the card (default)" })) {
            GoldTextButton(onClick = { mediaPicker.launch(null) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_change)) }
        }
        val losslessPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            viewModel.setFirmwareFile(com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder.LOSSLESS, uri)
        }
        InfoRow(stringResource(R.string.ui_lossless_title), state.firmware[com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder.LOSSLESS]?.let { plainFolder(it) }
            ?: stringResource(R.string.ui_lossless_about), readable = true) {
            GoldTextButton(onClick = { losslessPicker.launch(arrayOf("*/*")) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_choose)) }
        }
        val found = state.firmware.size
        InfoRow(stringResource(R.string.ui_keys_and_firmware), if (found > 0) stringResource(R.string.ui_x_found_on_the_card, found) else stringResource(R.string.ui_none_found_on_the_card), readable = true) {
            StatusTag(found > 0, stringResource(R.string.ui_found), stringResource(R.string.ui_none))
        }
        InfoRow(stringResource(R.string.ui_steam_gamenative), stringResource(R.string.ui_you_sign_in_yourself_after_setup), readable = true) { GoldTag(stringResource(R.string.ui_later)) }
    }
}

@Composable
private fun FrontEndPage(state: DashboardUiState, viewModel: MainViewModel) {
    val esdePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> viewModel.setEsdeFile(uri) }
    // Build 72b item 7: Android's own record, not the card's APK list (RP6: installed ES-DE with no APK on the card asked for a file).
    val esdeInstalled = state.apps.any { it.packageName == ESDE_ID && it.isInstalled } || viewModel.esdeInstalled()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lede(stringResource(R.string.ui_which_game_launcher_you_can_tick))
        DeviceInfo.FRONT_ENDS.forEach { (pkg, name) ->
            val detail = when (pkg) {
                ESDE_ID -> if (esdeInstalled) "Installed · uses the card's game lists and artwork" else "Paid app: choose your own ES-DE APK"
                "com.neogamelab.neostation" -> "Imports ES-DE's artwork"
                "rip.moth.cocoonshell" -> "Finds your emulators itself; uses both screens on two-screen handhelds"
                "com.iisulauncher" -> "Finds your consoles and emulators itself"
                "fyi.slot.konkr" -> "Games as cartridges on a shelf, Game Boy to Neo Geo, with its own built-in emulators"
                com.example.sdcardautoloadforandroidsetup.data.PantasRules.PACKAGE -> "For phones and tablets (free on Google Play). RGF Setup adds the RetroArch cores it uses"
                "com.zneko.launcher" -> "Tiles like a handheld console's menu; finds your systems itself"
                "com.ruby.wavelauncher" -> "A cross-shaped menu like the PlayStation 3's; finds your systems itself"
                "jr.brian.home" -> "Made for two-screen handhelds; also works on one"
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
                }) { Text(stringResource(R.string.ui_choose_your_es_de_apk)) }
            }
            if (pkg == ESDE_ID && pkg in state.frontEndsOn) SwitchRow(stringResource(R.string.ui_let_es_de_create_a_folder),
                if (state.esdeFolders) stringResource(R.string.ui_es_de_adds_empty_folders_for) else stringResource(R.string.ui_off_es_de_s_create_system),
                state.esdeFolders) { viewModel.setEsdeFolders(it) }
            if (pkg == ESDE_ID && pkg in state.frontEndsOn) SwitchRow(stringResource(R.string.ui_es_de_theme_art_book_next),
                if (state.esdeTheme) stringResource(R.string.ui_downloaded_from_its_maker_s_page)
                else stringResource(R.string.ui_off_es_de_keeps_its_own),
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
    Text(stringResource(R.string.ui_your_folders), style = MaterialTheme.typography.titleSmall)
    if (state.folderNote.isNotEmpty()) Text(tr(state.folderNote), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    for (row in state.yourFolders) {
        InfoRow(row.title + if (row.confirmed) stringResource(R.string.ui_yours) else "", row.detail, readable = true) {
            GoldTextButton(onClick = { pending = row.kind; picker.launch(pickerStart(row.path)) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_change)) }
        }
    }
    // 31 Dec (owner): ROMs/Roms moved up to just ROMs, only when the user switches it on; and the way back.
    if (state.liftFrom.isNotEmpty()) SwitchRow(stringResource(R.string.ui_lift_title),
        if (state.liftOn) stringResource(R.string.ui_lift_on, state.liftFrom, state.liftTo) else stringResource(R.string.ui_lift_off, state.liftFrom),
        state.liftOn, enabled = !state.isRunning) { viewModel.setLift(it) }
    else if (state.liftCanUndo) InfoRow(stringResource(R.string.ui_lift_done), stringResource(R.string.ui_lift_undo_note), readable = true) {
        GoldTextButton(onClick = { viewModel.undoLift() }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_lift_put_back)) }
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
        title = { Text(stringResource(R.string.ui_how_will_you_play)) },
        text = {
            // 76y85: scrolls, so all five buttons can be reached on a short landscape screen (RG 55G1, 1920x1080).
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text(stringResource(R.string.ui_rgf_setup_didn_t_find_controls))
                // 76w3/76w5 (owner 7 Dec): real gold buttons with words, all the same.
                GoldButton(onClick = { viewModel.answerPlay("touch") }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_touch_screen_only), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                GoldButton(onClick = { viewModel.answerPlay("pad", dpadOnly = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_controller_with_analogue_sticks), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                GoldButton(onClick = { viewModel.answerPlay("pad", dpadOnly = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_controller_with_a_d_pad_only), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                // 76w4 (owner 7 Dec): a handheld can be D-pad only too, so its own controls come in both kinds.
                GoldButton(onClick = { viewModel.answerPlay("handheld", dpadOnly = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_this_handheld_s_controls_with_sticks), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                GoldButton(onClick = { viewModel.answerPlay("handheld", dpadOnly = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.ui_this_handheld_s_controls_d_pad), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {}
    )
    else if (state.padMissing) AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.ui_connect_your_controller)) },
        text = { Text(stringResource(R.string.ui_no_controller_is_connected_yet_connect)) },
        confirmButton = { GoldButton(onClick = { viewModel.recheckPad() }) { Text(stringResource(R.string.ui_check_again), fontWeight = FontWeight.Bold) } },
        dismissButton = { GoldOutlinedButton(onClick = { viewModel.answerPlay("touch") }) { Text(stringResource(R.string.ui_use_the_touch_screen)) } }
    )
}

@Composable
private fun ReadyPageBody(state: DashboardUiState, viewModel: MainViewModel, preflight: PreflightState?) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.handheldGuess.isNotBlank()) Text(tr(state.handheldGuess), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) // 76i
        if (preflight != null) PreflightRows(preflight, info = true)
        // Build 71 (RUN70 M6): asked once on a handheld that isn't in the controls table; the Run card's switch changes it later.
        if (state.askSticks && !state.askPlay) RowCard {
            ChoiceRow(stringResource(R.string.ui_does_your_handheld_have_analogue_sticks), listOf("Yes" to false, "No" to false)) { i -> viewModel.answerSticks(i == 0) }
        } else InfoRow(stringResource(R.string.ui_controls), if (state.dpadOnly) stringResource(R.string.ui_d_pad_only_the_d_pad) else stringResource(R.string.ui_analogue_sticks), readable = true)
        // 75m (owner, 3 Dec): which button is A. Xbox is the default on the Odin 2 / 3 Portal, Nintendo on every other handheld.
        RowCard {
            ChoiceRow(stringResource(R.string.ui_button_layout), com.example.sdcardautoloadforandroidsetup.data.ButtonLayout.entries.map { it.label to (it.id == state.buttonLayout) }) { i -> viewModel.setButtonLayout(com.example.sdcardautoloadforandroidsetup.data.ButtonLayout.entries[i].id) }
        }
        YourFolders(state, viewModel)
        if (state.fromScratch) {
            InfoRow(stringResource(R.string.ui_new_setup), stringResource(R.string.ui_x_system_group_s_x_front, state.systemsOn.size, state.frontEndsOn.size), readable = true) {
                GoldTextButton(onClick = { viewModel.wizardGo(4) }) { Text(stringResource(R.string.ui_change)) }
            }
            PlanRows(state, viewModel)
            if (state.romInside.isNotEmpty()) InfoRow(stringResource(R.string.ui_games), stringResource(R.string.ui_from_internal_storage_x_everything_else, state.romInside.joinToString()), readable = true) {
                GoldTextButton(onClick = { viewModel.wizardGo(4) }) { Text(stringResource(R.string.ui_change)) }
            }
        } else {
            InfoRow(stringResource(R.string.ui_restore), state.restoreProfile.replace('_', ' ').ifBlank { "Choose a saved setup" }, readable = true) {
                GoldTextButton(onClick = { viewModel.wizardGo(2) }) { Text(stringResource(R.string.ui_change)) }
            }
        }
        val tidy = listOfNotNull(if (state.tidyRoms) "games" else null, if (state.tidyBios) "BIOS" else null)
        if (!SKIP_TIDY) InfoRow(stringResource(R.string.ui_tidy_the_card), if (tidy.isEmpty()) stringResource(R.string.ui_off) else "Sort loose " + tidy.joinToString(" and "), readable = true)
        InfoRow(stringResource(R.string.ui_look_and_feel),
            if (!state.lookApply) stringResource(R.string.ui_left_as_it_is) else listOf(
                if (state.lookShape == RetroArchSetup.Shape.INHERIT) "Screen shape left as it is" else state.lookShape.label,
                state.lookShaderSet.label,
                if (state.lookFastForward) "Select + R2 fast forward" else "No fast forward",
                if (state.lookResolution) "Resolution to suit this chip" else "Resolution left as it is"
            ).joinToString(" · "), readable = true)
        if (state.gpuDrivers.isNotEmpty()) InfoRow(stringResource(R.string.ui_graphics_driver), state.gpuDriver.label, readable = true)
        // test 74q: only on a Retroid Pocket 5 or Flip 2, and only for a new setup; off unless the user switches it on.
        if (state.speakerEqOffered && state.fromScratch) SwitchRow(stringResource(R.string.ui_better_speaker_sound_jamesdsp),
            tr(if (state.speakerEq) "On" else "Off") + ". " + tr(com.example.sdcardautoloadforandroidsetup.data.SpeakerEq.WARNING), state.speakerEq) { viewModel.setSpeakerEq(it) }
        SwitchRow(stringResource(R.string.ui_skip_google_s_scan_for_these), if (state.skipScan) stringResource(R.string.ui_on_google_play_protect_doesn_t)
            else stringResource(R.string.ui_off_an_app_google_flags_e), state.skipScan) { viewModel.setSkipScan(it) }
        InfoRow("RetroAchievements", state.raUser?.let { "$it · ${if (state.raHardcore) "Hardcore" else "Softcore"}" } ?: "Not signed in", readable = true)
        if (!state.tapHelperOn && !state.tapHelperAuto) {
            InfoRow(stringResource(R.string.ui_tap_helper_is_off), stringResource(R.string.ui_apps_still_install_but_the_steps)) {
                GoldTextButton(onClick = { viewModel.wizardGo(1) }) { Text(stringResource(R.string.ui_open_access_page)) }
            }
        }
        // 1.0.1 language support: Android 13+ switches each app to English for the run by itself; older Androids can't.
        if (!com.example.sdcardautoloadforandroidsetup.data.AppLocale.perAppSupported && com.example.sdcardautoloadforandroidsetup.data.AppLocale.handheldNotEnglish())
            InfoRow(stringResource(R.string.ui_language), com.example.sdcardautoloadforandroidsetup.data.AppLocale.OLD_ANDROID_NOTE, readable = true)
        // Plan F5: apps a cut-off run left in English.
        val stillEnglish = remember(state.isRunning) { com.example.sdcardautoloadforandroidsetup.data.AppLocale.leftOver() }
        if (stillEnglish.isNotEmpty())
            InfoRow(stringResource(R.string.ui_language), "${stillEnglish.size} app(s) are still in English from the last run. " + com.example.sdcardautoloadforandroidsetup.data.AppLocale.RETRY_NOTE, readable = true)
        if (!state.canRun) {
            InfoRow(stringResource(R.string.ui_not_ready_yet), stringResource(R.string.ui_finish_the_access_page_first_all)) {
                GoldTextButton(onClick = { viewModel.wizardGo(1) }) { Text(stringResource(R.string.ui_open_access_page)) }
            }
        }
        Lede(if (state.coverOn) stringResource(R.string.ui_leave_the_handheld_plugged_in_and)
            else stringResource(R.string.ui_leave_the_handheld_plugged_in_and_2))
        GoldButton(
            onClick = { viewModel.wizardStart(if (state.fromScratch) "new" else "restore") },
            enabled = state.canRun && preflight?.canStart == true && (state.fromScratch || state.restoreProfile.isNotBlank()),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text(stringResource(R.string.ui_start_setup_2), style = MaterialTheme.typography.titleMedium) }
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
            if (names.isNullOrEmpty()) stringResource(R.string.ui_this_run_installs_and_sets_up) else stringResource(R.string.ui_this_run_installs_and_sets_up_2, names.size),
            when {
                names == null -> stringResource(R.string.ui_reading_the_app_list)
                names.isEmpty() -> stringResource(R.string.ui_no_apps_could_be_listed_press)
                else -> names.joinToString() + ". Apps you already had are left alone unless you say so. You are asked first about apps you already had. Change opens the list to tick or untick apps."
            }, readable = true
        ) { GoldTextButton(onClick = { viewModel.setPickerOnly(false); viewModel.openPicker(forPlan = true) }) { Text(stringResource(R.string.ui_change)) } }
        skipped.forEach { r ->
            InfoRow(stringResource(R.string.ui_x_left_out, r.app), r.note, readable = true) {
                if (r.pkg == ESDE_ID) GoldTextButton(onClick = { viewModel.wizardGo(7) }) { Text(stringResource(R.string.ui_choose_apk)) }
                else GoldTag(stringResource(R.string.ui_check), container = Color.Transparent, content = GoldenTheme.status.warn)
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
                // Opened once and then set up and checked: the first run says nothing more (1 Jan 2027: 360 Bones was listed twice, "2 set up").
                val more = rest.filter { it.part != "first run" }
                if (more.isNotEmpty()) unchecked += row(more.map { it.copy(note = listOf("done, not checked", it.note).filter { n -> n.isNotEmpty() }.joinToString("; ")) })
            }
            else if (rows.any { it.part == INSTALL_ONLY }) installedOnly += DoneRow(name, pkg, "Installed, not set up")
            else if (did.isNotEmpty() && state.apps.isNotEmpty() && pkg !in state.knownApps && did.all { it.part == "install" }) installedOnly += DoneRow(name, pkg, "RGF Setup doesn't set this one up")
            else if (did.isNotEmpty()) unchecked += row(did)
            of(RunStatus.LEFT_ALONE).filter { it.note != "not ticked for this run" }.takeIf { it.isNotEmpty() }?.let { leftAlone += row(it) }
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
    if (state.stopping) InfoRow(stringResource(R.string.ui_stopping), stringResource(R.string.ui_it_stops_after_the_current_step), readable = true)
    else if (!sure) GoldOutlinedButton(onClick = { sure = true }) { Text(stringResource(R.string.ui_stop)) }
    else InfoRow(stringResource(R.string.ui_stop_now), stringResource(R.string.ui_it_stops_after_the_current_step)) {
        Row {
            GoldTextButton(onClick = { sure = false }) { Text(stringResource(R.string.ui_keep_going)) }
            GoldTextButton(onClick = { sure = false; viewModel.stopRun() }) { Text(stringResource(R.string.ui_stop)) }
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
                Text(name + if (bad) stringResource(R.string.ui_check_2) else if (ready) " ✓" else "", style = MaterialTheme.typography.labelMedium)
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
            Text(tr(state.runningLabel.ifBlank { "Setting up" }), style = MaterialTheme.typography.titleLarge)
            Lede(if (saving) stringResource(R.string.ui_saving_this_setup_to_the_card) else stringResource(R.string.ui_hands_off_rgf_setup_is_getting))
            GlowBar(if (state.steps.isEmpty()) 0f else done.toFloat() / state.steps.size)
            Text(stringResource(R.string.ui_x_of_x_steps_finished, done, state.steps.size), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!saving) RunApps(state)
            // Build 72o (review H6): the exact taps, and buttons straight to Developer options / Wireless debugging. The run waits.
            if (state.wdOff) {
                InfoRow(stringResource(R.string.ui_wireless_debugging_turned_off), com.example.sdcardautoloadforandroidsetup.data.Build72cRules.WD_OFF_STEPS, readable = true) {
                    GoldTextButton(onClick = { try { context.startActivity(com.example.sdcardautoloadforandroidsetup.data.AdbWireless.settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {} }) { Text(stringResource(R.string.ui_open_developer_options)) }
                }
                InfoRow(stringResource(R.string.ui_or_go_straight_there), stringResource(R.string.ui_opens_the_wireless_debugging_page_where), readable = true) {
                    GoldTextButton(onClick = { try { context.startActivity(com.example.sdcardautoloadforandroidsetup.data.AdbWireless.wirelessDebuggingIntent(context)) } catch (_: Exception) {} }) { Text(stringResource(R.string.ui_open_wireless_debugging)) }
                }
            }
            StopRow(state, viewModel)
            state.steps.forEach { s ->
                val mark = when (s.status) {
                    StepStatus.COMPLETED -> "✓"; StepStatus.FAILED -> "✗"; StepStatus.IN_PROGRESS -> "▸"
                    StepStatus.SKIPPED -> "–"; StepStatus.PENDING -> "·"
                }
                Text("$mark  ${tr(s.title)}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                    modifier = Modifier.fillMaxWidth().readableRow())
            }
            val latest = if (saving) emptyList() else state.results.filter { it.status != RunStatus.LEFT_ALONE }.takeLast(5).reversed()
            if (latest.isNotEmpty()) {
                Text(stringResource(R.string.ui_latest), style = MaterialTheme.typography.titleSmall)
                latest.forEach { r ->
                    val mark = when (r.status) {
                        RunStatus.DONE, RunStatus.CHECKED, RunStatus.NOT_CHECKED -> "✓"
                        RunStatus.FAILED -> "✗"
                        RunStatus.SKIPPED, RunStatus.LEFT_ALONE -> "–"
                    }
                    Text("$mark  ${r.app}, ${tr(r.part)}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                        modifier = Modifier.fillMaxWidth().readableRow())
                }
            }
        } else {
            Lede(stringResource(R.string.ui_nothing_is_running))
            GoldOutlinedButton(onClick = { viewModel.wizardGo(0) }) { Text(stringResource(R.string.ui_back_to_the_start)) }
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
                item { Text("RetroAchievements", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                if (state.raUser != null) {
                    item { Text(tr("Signed in as ${state.raUser} · ${if (state.raHardcore) "Hardcore" else "Softcore"}. Is this right?"), style = MaterialTheme.typography.bodyMedium) }
                    item { GoldButton(onClick = { viewModel.raAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_yes_start_setup)) } }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldTextButton(onClick = { viewModel.raSignOut() }) { Text(stringResource(R.string.ui_use_a_different_login)) }
                            GoldTextButton(onClick = { viewModel.raSetHardcore(!state.raHardcore) }) {
                                Text(if (state.raHardcore) stringResource(R.string.ui_change_to_softcore) else stringResource(R.string.ui_change_to_hardcore))
                            }
                            GoldTextButton(onClick = { viewModel.raAnswer(false) }) { Text(stringResource(R.string.ui_cancel)) }
                        }
                    }
                } else {
                    item { Text(stringResource(R.string.ui_you_re_not_signed_in_sign), style = MaterialTheme.typography.bodyMedium) }
                    item { OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(stringResource(R.string.ui_username)) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text(stringResource(R.string.ui_password)) }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
                    }
                    if (state.raMessage.isNotEmpty()) item { Text(tr(state.raMessage), style = MaterialTheme.typography.bodySmall) }
                    item {
                        GoldButton(onClick = { viewModel.raSignIn(user, pass) },
                            enabled = !state.raBusy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.raBusy) stringResource(R.string.ui_signing_in) else stringResource(R.string.ui_sign_in))
                        }
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldTextButton(onClick = { viewModel.raAnswer(true) }, enabled = !state.raBusy) { Text(stringResource(R.string.ui_set_up_without_retroachievements)) }
                            GoldTextButton(onClick = { viewModel.raAnswer(false) }) { Text(stringResource(R.string.ui_cancel)) }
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
                item { Text(stringResource(R.string.ui_use_apks_you_already_have), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text(stringResource(R.string.ui_x_apk_file_s_were_found, state.ownApkAsk),
                        style = MaterialTheme.typography.bodyMedium)
                }
                item { GoldButton(onClick = { viewModel.ownApkAnswer(false) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_no_download_everything)) } }
                item { GoldOutlinedButton(onClick = { viewModel.ownApkAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_yes_use_matching_files)) } }
                item { GoldTextButton(onClick = { viewModel.ownApkAnswer(null) }) { Text(stringResource(R.string.ui_cancel)) } }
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
                val missing = state.playAsk.any { it.notInstalled } // 76y99zu: free Play Store apps to install, not updates
                item { Text(stringResource(if (missing) R.string.rt_get_these_from_the_play_store_first else R.string.ui_update_your_play_store_apps_first), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text(stringResource(if (missing) R.string.rt_these_apps_are_free_but_only_the_play else R.string.ui_these_are_older_than_the_versions), style = MaterialTheme.typography.bodyMedium)
                }
                state.playAsk.forEach { a ->
                    item { Text(if (missing) a.name else stringResource(R.string.ui_x_yours_is_x_tested_with, a.name, a.installed, a.tested), style = MaterialTheme.typography.bodyMedium) }
                }
                item { GoldButton(onClick = { viewModel.playUpdateNext() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (missing) stringResource(R.string.ui_open_in_the_play_store) else if (state.playAsk.size > 1) stringResource(R.string.ui_update_now_x_apps, state.playAsk.size) else stringResource(R.string.ui_update_now)) } }
                item { GoldOutlinedButton(onClick = { viewModel.playAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(if (missing) R.string.rt_start_without_them else R.string.ui_start_without_updating)) } }
                item { GoldTextButton(onClick = { viewModel.playAnswer(false) }) { Text(stringResource(R.string.ui_back)) } }
            }
        }
    }
}

/** Before a run that sets up Eden, Vita3K or a PS3 emulator: the keys and firmware it will use, and a choice. */
@Composable
fun KeysDialog(state: DashboardUiState, viewModel: MainViewModel) {
    // 1 Jan 2027 (owner): with only Lossless.dll to choose, the box is about that file, not about keys and firmware.
    val losslessOnly = state.keysAsk.all { it.key == com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder.LOSSLESS }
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
                item { Text(stringResource(if (losslessOnly) R.string.ui_lossless_title else R.string.ui_keys_and_firmware), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text(stringResource(if (losslessOnly) R.string.ui_lossless_about else R.string.ui_these_are_the_files_set_up), style = MaterialTheme.typography.bodyMedium)
                }
                if (state.keysAsk.any { it.key == com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder.LOSSLESS })
                    item { Text(stringResource(R.string.ui_lossless_which), style = MaterialTheme.typography.bodyMedium) }
                if (state.keysMessage.isNotEmpty()) item { Text(tr(state.keysMessage), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                state.keysAsk.forEach { row ->
                    item(key = row.key) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (losslessOnly) row.apps else "${tr(row.label)} · ${row.apps}", style = MaterialTheme.typography.titleSmall)
                            if (row.options.isEmpty()) Text(stringResource(R.string.ui_not_found_on_the_card), style = MaterialTheme.typography.bodySmall)
                            else Text(stringResource(R.string.ui_found_here), style = MaterialTheme.typography.bodySmall)
                            if (row.warn.isNotEmpty()) Text(tr(row.warn), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            row.options.forEach { path ->
                                GoldChip(selected = path == row.path, onClick = { viewModel.keysPick(row.key, path) },
                                    label = { Text(plainFolder(path), modifier = Modifier.padding(vertical = 6.dp)) })
                            }
                            GoldTextButton(onClick = { pending = row.key; picker.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.ui_choose_another_file)) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GoldButton(onClick = { viewModel.keysAnswer(true) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.ui_ask_yes)) }
                GoldTextButton(onClick = { viewModel.keysAnswer(false) }) { Text(stringResource(R.string.ui_cancel)) }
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
                item { Text(stringResource(R.string.ui_let_cannoli_use_your_roms_folder), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                item {
                    Text(stringResource(R.string.ui_cannoli_moves_some_games_into_a), style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    Text(stringResource(R.string.ui_if_you_have_already_set_up), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                item { GoldButton(onClick = { viewModel.cannoliAnswer(false) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_set_up_cannoli_without_my_games)) } }
                item { GoldOutlinedButton(onClick = { viewModel.cannoliAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_allow_i_ll_rescan)) } }
                item { GoldTextButton(onClick = { viewModel.cannoliAnswer(null) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_cancel)) } }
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
                item { Text(stringResource(R.string.ui_game_folders_on_internal_storage_and), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                item { Text(stringResource(R.string.ui_which_one_should_each_system_use), style = MaterialTheme.typography.bodyMedium) }
                item { ChoiceRow(stringResource(R.string.ui_all_of_them), listOf("Internal storage" to state.romPlaces.values.all { it }, "SD card" to state.romPlaces.values.none { it })) { i ->
                    viewModel.setAllRomPlaces(i == 0) } }
                state.romAsk.forEach { a ->
                    item {
                        val inside = state.romPlaces[a.system] == true
                        ChoiceRow(a.label, listOf("Internal storage (games: ${a.internal})" to inside, "SD card (games: ${a.card})" to !inside)) { i -> viewModel.setRomPlace(a.system, i == 0) }
                    }
                }
                item { GoldButton(onClick = { viewModel.romAskDone(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_use_these)) } }
                item { GoldTextButton(onClick = { viewModel.romAskDone(false) }) { Text(stringResource(R.string.ui_back)) } }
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
                item { Text(stringResource(R.string.ui_you_already_have_some_of_these), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                item { Text(stringResource(R.string.ui_rgf_setup_didn_t_install_these), style = MaterialTheme.typography.bodyMedium) }
                state.ownedAsk.forEach { a ->
                    item {
                        val on = a.packageName in state.ownedTicked
                        SwitchRow(a.name, if (on) stringResource(R.string.ui_will_be_set_up) else stringResource(R.string.ui_left_as_it_is), on) { viewModel.toggleOwned(a.packageName) }
                    }
                }
                item {
                    GoldButton(onClick = { viewModel.ownedAnswer(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.ownedTicked.isEmpty()) stringResource(R.string.ui_leave_them_as_they_are) else stringResource(R.string.ui_set_up_the_x_ticked_leave, state.ownedTicked.size))
                    }
                }
                item { GoldTextButton(onClick = { viewModel.ownedAnswer(false) }) { Text(stringResource(R.string.ui_cancel)) } }
            }
        }
    }
}

/**
 * 26 Dec (RG 55G1): the folder picker opens where the folder is now. Left to itself Android opens it on the last folder used
 * (the card's ARMSX2 folder there), one press from the wrong answer.
 */
private fun pickerStart(path: String): android.net.Uri? = com.example.sdcardautoloadforandroidsetup.data.RomFolders.pickerId(path)
    ?.let { android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", it) }

/**
 * 72s (S2): before a run of only the picked apps, the folders it will use, and the BIOS folder only when a ticked app needs BIOS.
 * 1 Jan 2027 (owner, RG 47G1: "a bit confusing"): asked as a question, each folder in its own box as "SD card › ROMs", with the
 * button that changes it inside the box.
 */
@Composable
internal fun plainFolder(path: String): String = if (!path.startsWith("/")) tr(path) else com.example.sdcardautoloadforandroidsetup.data.FolderWords.trail(
    stringResource(if (com.example.sdcardautoloadforandroidsetup.data.RomFolders.isInternal(path)) R.string.rt_internal_storage else R.string.ui_sd_card), path)

@Composable
private fun AskPlace(title: String, path: String, lines: List<String>, button: String? = null, enabled: Boolean = true, onChange: () -> Unit = {}) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (path.isNotEmpty()) Text(plainFolder(path),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (button != null) GoldTextButton(onClick = onChange, enabled = enabled) { Text(button) }
        }
    }
}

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
            // 26 Dec (RG 55G1, 1920x1080): "Use this" was below the edge and "Change" was the first button seen, so the two answers
            // stay in view under the scrolling part, on every screen shape.
            Column {
            LazyColumn(modifier = Modifier.weight(1f, fill = false), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text(stringResource(if (ask.games.isEmpty()) R.string.ui_ask_where_games else R.string.ui_ask_right_folders), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                if (state.folderNote.isNotEmpty()) item { Text(tr(state.folderNote), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                item { AskPlace(stringResource(R.string.ui_ask_all_games), ask.games,
                    (if (ask.games.isEmpty()) listOf(tr(ask.gamesLine), tr("Your games folder holds a folder for each console and is usually called Roms. Don't pick one emulator's folder."))
                    else listOf(stringResource(R.string.ui_ask_games_found, java.text.NumberFormat.getIntegerInstance().format(ask.count)))) +
                        (if (ask.inside.isEmpty()) emptyList() else listOf(tr("from internal storage: ${ask.inside}"))),
                    stringResource(if (ask.games.isEmpty()) R.string.ui_ask_choose_folder else R.string.ui_ask_other_folder), !state.isRunning) { pending = "games"; picker.launch(pickerStart(ask.games)) } }
                ask.makeAt?.let { at ->
                    item { GoldTextButton(onClick = { viewModel.folderAskAnswer("make") }) { Text(stringResource(R.string.ui_make_x, plainFolder(at))) } }
                }
                ask.apps.forEach { a -> item { AskPlace(stringResource(R.string.ui_ask_x_games, a.label), a.path, if (a.empty) listOf(stringResource(R.string.ui_ask_no_games_yet)) else emptyList()) } }
                if (ask.biosLine != null) item { AskPlace(stringResource(R.string.ui_ask_bios), ask.bios, if (ask.bios.isEmpty()) listOf(stringResource(R.string.ui_ask_bios_none)) else emptyList(),
                    stringResource(if (ask.bios.isEmpty()) R.string.ui_ask_choose_folder else R.string.ui_ask_other_folder), !state.isRunning) { pending = "bios"; picker.launch(pickerStart(ask.bios)) } }
                if (ask.games.isNotEmpty()) item { Text(stringResource(R.string.ui_ask_hint), style = MaterialTheme.typography.bodySmall) }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GoldTextButton(onClick = { viewModel.folderAskAnswer("cancel") }) { Text(stringResource(R.string.ui_cancel)) }
                GoldButton(onClick = { viewModel.folderAskAnswer("use") }, enabled = ask.games.isNotEmpty(), modifier = Modifier.weight(1f)) { Text(stringResource(R.string.ui_ask_yes)) }
            }
            }
        }
    }
}

/** 72u: a games-folder walk running off the main thread (it can take a while on a card with thousands of games). */
@Composable
fun LookingAtGamesDialog() {
    androidx.compose.ui.window.Dialog(onDismissRequest = {}, properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false)) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Text(stringResource(R.string.ui_looking_at_your_games), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(24.dp))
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
                item { Text(if (state.termsApps.isEmpty()) stringResource(R.string.ui_before_start) else stringResource(R.string.ui_accept_these_apps_first_run_terms), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }) }
                if (state.termsPaid.isNotEmpty()) {
                    item { Text(stringResource(R.string.ui_use_rgf_s_recommended_settings), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
                    item {
                        Text(tr("Retro Game Corps' settings for " + state.termsPaid.joinToString { viewModel.paidName(it) } +
                            ". Saves, RetroAchievements and the licence are never touched."), style = MaterialTheme.typography.bodyMedium)
                    }
                    item {
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (state.termsPaidYes == true) GoldButton(onClick = { viewModel.paidPreAnswer(true) }) { Text(stringResource(R.string.ui_yes_update_them)) }
                            else GoldOutlinedButton(onClick = { viewModel.paidPreAnswer(true) }) { Text(stringResource(R.string.ui_yes_update_them)) }
                            if (state.termsPaidYes == false) GoldButton(onClick = { viewModel.paidPreAnswer(false) }) { Text(stringResource(R.string.ui_no_keep_theirs)) }
                            else GoldOutlinedButton(onClick = { viewModel.paidPreAnswer(false) }) { Text(stringResource(R.string.ui_no_keep_theirs)) }
                        }
                    }
                }
                if (state.termsApps.isNotEmpty()) {
                    item { Text(stringResource(R.string.ui_first_run_terms), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
                    item {
                        Text(tr(state.termsApps.joinToString() + " " + (if (state.termsApps.size == 1) "opens" else "open") +
                            " on a terms page the first time. RGF Setup can press its Start or Accept button for you. The Info tab says more."),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    item { GoldButton(onClick = { viewModel.termsAnswer(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_yes_accept_them_for_me)) } }
                    item { GoldOutlinedButton(onClick = { viewModel.termsAnswer(false) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_no_i_ll_do_it_in)) } }
                }
                item { GoldTextButton(onClick = { viewModel.termsAnswer(null) }) { Text(stringResource(R.string.ui_cancel)) } }
            }
        }
    }
}
