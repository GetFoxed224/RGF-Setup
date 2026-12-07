package com.example.sdcardautoloadforandroidsetup.ui

import androidx.compose.runtime.collectAsState
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sdcardautoloadforandroidsetup.ui.theme.AppIcon
import com.example.sdcardautoloadforandroidsetup.ui.theme.GlowLine
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldOutlinedButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldenTheme
import com.example.sdcardautoloadforandroidsetup.ui.theme.NightSky
import com.example.sdcardautoloadforandroidsetup.ui.theme.focusRing
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink

/** A short screen (Konkr Pocket Block 411 dp, RG Rotate 480 dp high: Android counts the status bar in): bars get slimmer so the page keeps its height. */
@Composable
internal fun shortScreen(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp <= 500

/**
 * A tile's name that never breaks inside a word ("DuckSt/ation"): when a line would end mid-word, the text is set a step smaller
 * (down to 70 %); a name still too long ends with "…". Drawn only once its size is settled, so it doesn't flicker.
 */
@Composable
internal fun TileName(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
                      maxLines: Int = 2, textAlign: TextAlign? = null) {
    var scale by remember(text) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    var settled by remember(text) { mutableStateOf(false) }
    val sized = if (scale == 1f) style else style.copy(
        fontSize = if (style.fontSize.isSpecified) style.fontSize * scale else style.fontSize,
        lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight)
    Text(text, modifier.drawWithContent { if (settled) drawContent() }, style = sized, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        textAlign = textAlign, onTextLayout = { r ->
            val midWord = (0 until r.lineCount - 1).any { i ->
                val end = r.getLineEnd(i)
                end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
            }
            if (midWord && scale > 0.75f) scale -= 0.1f else settled = true
        })
}

/** The tabs across the top, there from launch. L1 and R1 step through them (MainActivity.onKeyDown: they work without focus). */
@Composable
fun Tabbed(state: DashboardUiState, viewModel: MainViewModel, shown: Boolean, content: @Composable () -> Unit) {
    if (!shown) { content(); return }
    val short = shortScreen()
    // The row follows the selected tab: each tab's place in the row, the visible width, and the row's scroll.
    val tabScroll = rememberScrollState()
    val places = remember { androidx.compose.runtime.mutableStateMapOf<AppTab, Pair<Int, Int>>() }
    var viewWidth by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var rowFocused by remember { mutableStateOf(false) }
    val focus = remember { AppTab.entries.associateWith { androidx.compose.ui.focus.FocusRequester() } }
    val edge = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.roundToPx() } // a neighbouring tab stays in view either side (Konkr: "Set up" went out of reach after RetroAchievements)
    val place = places[state.tab]
    LaunchedEffect(state.tab, place, viewWidth) {
        if (place != null && viewWidth > 0) {
            val (x, w) = place
            val target = when {
                x - edge < tabScroll.value -> x - edge
                x + w + edge > tabScroll.value + viewWidth -> x + w + edge - viewWidth
                else -> null
            }
            target?.let { tabScroll.animateScrollTo(it.coerceIn(0, tabScroll.maxValue)) }
        }
    }
    // A focus ring in the tab row moves to the selected tab (it stayed on "Set up" after R1).
    LaunchedEffect(state.tab) { if (rowFocused) try { focus[state.tab]?.requestFocus() } catch (_: Exception) {} }
    Box(Modifier.fillMaxSize()) {
        NightSky(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (short) 0.dp else 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("RGF", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, modifier = Modifier.padding(end = 6.dp))
                // The shoulder buttons step through the tabs: shown either side of them. The tabs scroll on a narrow screen.
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BumperMark("L1")
                Row(Modifier.weight(1f, fill = false).onSizeChanged { viewWidth = it.width }.onFocusChanged { rowFocused = it.hasFocus }.horizontalScroll(tabScroll),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                AppTab.entries.forEach { t ->
                    val on = t == state.tab
                    Column(Modifier.onGloballyPositioned { places[t] = it.positionInParent().x.toInt() to it.size.width }
                        .focusRequester(focus.getValue(t)).focusRing().selectable(selected = on, role = Role.Tab) { viewModel.setTab(t) }
                        .padding(horizontal = 6.dp, vertical = if (short) 4.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t.label, style = MaterialTheme.typography.titleSmall, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.padding(top = 3.dp))
                        GlowLine(on, Modifier.widthIn(max = (t.label.length * 8).dp))
                    }
                }
                }
                BumperMark("R1")
                }
                if (!state.isRunning) GoldTextButton(onClick = { viewModel.openLog(true) }) { Text("Log") }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

/** A shoulder button's name in a small rounded box, like the button itself. */
@Composable
private fun BumperMark(name: String) {
    Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { contentDescription = "$name: " + if (name == "L1") "tab to the left" else "tab to the right" }
            .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp))
}

/** RetroAchievements at any time, on its own tab. Set Up still asks about it before a run. */
@Composable
fun RaScreen(state: DashboardUiState, viewModel: MainViewModel) {
    BackHandler { viewModel.setTab(AppTab.SETUP) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("RetroAchievements", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text("Earn achievements in your games. Sign in once here: RGF Setup signs your installed emulators in for you.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!state.hasAllFilesAccess || !state.shizukuReady) AccessBanner(state, viewModel)
        RaSignInCard(state, viewModel)
    }
}

/** Fan translations, hacks and recomps (research: EXTRAS_RESEARCH.md). First stage: the two apps, each from its own GitHub page. */
@Composable
fun ExtrasScreen(state: DashboardUiState, viewModel: MainViewModel) {
    BackHandler { viewModel.setTab(AppTab.SETUP) }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val ready = state.hasAllFilesAccess && state.shizukuReady
    @Composable
    fun Extra(name: String, about: String, note: String, url: String, icon: String) {
        Column(Modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceContainer, 14.dp, 0.dp, 2.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(icon, name, 44.dp)
                Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
            }
            Text(about, style = MaterialTheme.typography.bodyMedium)
            Text(note, style = MaterialTheme.typography.bodySmall, color = quiet)
            GoldOutlinedButton(onClick = { viewModel.installExtra(url) }, enabled = ready && !state.isRunning) { Text("Install $name") }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Fan Translations, Hacks & Recomps", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text("Play your games in English, try fan-made hacks, or run PC-style rebuilds of classics. You need your own games: nothing here downloads games.",
            style = MaterialTheme.typography.bodyMedium, color = quiet)
        if (!ready) AccessBanner(state, viewModel)
        Extra("Recompa", "Native Android versions (recomps and ports) of games like Ocarina of Time, Super Mario 64 and Star Fox 64. It asks for your own copy of each game.",
            "A separate app by kalasyan. RGF Setup doesn't check what's in its list.", "https://github.com/kalasyan/recompa", "recompa")
        // 1.0.1 (owner, 1 Dec): PORTAL, a launcher and library for native Android ports.
        Extra("PORTAL", "A launcher and library for native Android ports of console and PC games. Browse ports, install and update them, and see how well each runs on other people's handhelds.",
            "A separate app by montotech (new, version 0.1). RGF Setup doesn't check what's in its list, and ports may need your own game files.", "https://github.com/montotech/PORTAL", "games.portallauncher.app")
        Extra("UniPatcher", "Applies translation and hack patches (IPS, BPS, UPS, xdelta) to your own game file.",
            "Save the patched game as a new file and keep your original.", "https://github.com/btimofeev/UniPatcher", "org.emunix.unipatcher")
        if (state.pickerMessage.isNotEmpty()) Text(state.pickerMessage, style = MaterialTheme.typography.bodyMedium, color = GoldenTheme.status.warn)
        Text("Coming next: choose a translation or hack from our checked list, and RGF Setup patches your game for you.", style = MaterialTheme.typography.bodySmall, color = quiet)
    }
}

/** What has to be allowed first, with the way there. Shown by every tab that needs it. */
@Composable
fun AccessBanner(state: DashboardUiState, viewModel: MainViewModel, more: String = "") {
    val what = when {
        !state.hasAllFilesAccess && !state.shizukuReady -> "Allow all files access and connect Wireless debugging first."
        !state.hasAllFilesAccess -> "Allow all files access first."
        else -> "Connect Wireless debugging first (after a restart it has to be turned on again)."
    }
    InfoRow("Not connected", what + if (more.isEmpty()) "" else " $more.") {
        GoldTextButton(onClick = { viewModel.setAdvanced(false); viewModel.wizardGo(1); viewModel.setTab(AppTab.SETUP) }) { Text("Connect") }
    }
}

/** RetroAchievements at any time: sign in here, then sign the installed emulators in without running Set Up again. */
@Composable
fun RaSignInCard(state: DashboardUiState, viewModel: MainViewModel) {
    var user by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(state.raUser) { if (state.raUser != null) pass = "" }
    Column(Modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceContainer, 14.dp, 0.dp, 2.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("RetroAchievements", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        if (state.raUser != null) {
            Text("Signed in as ${state.raUser}. Sign my emulators in signs every installed emulator that supports it (no password is stored in them).", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GoldOutlinedButton(onClick = { viewModel.raSignInEmulators() }, enabled = !state.raBusy && !state.isRunning) { Text("Sign my emulators in") }
                if (state.raBusy) GoldTextButton(onClick = { viewModel.raStop() }) { Text("Stop") }
                else GoldTextButton(onClick = { viewModel.raSignOut() }) { Text("Sign out") }
            }
        } else {
            Text("Skipped it during Set Up? Sign in here, then sign your emulators in.", style = MaterialTheme.typography.bodyMedium)
            androidx.compose.material3.OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            androidx.compose.material3.OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, autoCorrectEnabled = false))
            GoldOutlinedButton(onClick = { viewModel.raSignIn(user, pass) }, enabled = !state.raBusy) { Text("Sign in") }
        }
        if (state.raMessage.isNotEmpty()) Text(state.raMessage, style = MaterialTheme.typography.bodySmall)
    }
}

/** Every app in the list as an icon: press one to install it, and set it up if RGF Setup can. */
@Composable
fun AppsScreen(state: DashboardUiState, viewModel: MainViewModel) {
    var asked by remember { mutableStateOf<PickerRow?>(null) }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val ok = GoldenTheme.status.ok
    val esdePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> viewModel.setEsdeFile(uri) }
    BackHandler { viewModel.setTab(AppTab.SETUP) }
    LaunchedEffect(state.isRunning) { if (!state.isRunning) viewModel.loadApps() }
    val sections = state.pickerRows.groupBy { it.section }
    // 1.0.0 (owner, 1 Dec): tick as many apps as you like, then one button (always on screen) gets them under way.
    // An app that needs something first (a paid app's APK or the Play Store, Adreno only) opens its box instead.
    var ticked by remember { mutableStateOf(setOf<String>()) }
    fun tickable(r: PickerRow) = r.supported && !(r.id == ESDE_ID && !r.installed && !viewModel.esdeReady()) &&
        !(!r.installed && (r.pkg.ifEmpty { r.id }) in viewModel.PLAY_PAID)
    val ready = state.hasAllFilesAccess && state.shizukuReady && state.selectedVolume != null
    Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(columns = GridCells.Adaptive(128.dp), modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (ticked.isEmpty()) 16.dp else 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Apps", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text("Tick the apps you want, as many as you like, then press Get it under way at the bottom. RGF Setup installs them and sets most of them up too.", style = MaterialTheme.typography.bodyMedium, color = quiet)
                if (!state.hasAllFilesAccess || !state.shizukuReady) AccessBanner(state, viewModel)
                // Owner, 27 Nov: update what is installed, then put the best-practice settings back (nothing new is installed).
                GoldOutlinedButton(onClick = { viewModel.updateHandheld() }, enabled = !state.isRunning) { Text("Update this handheld") }
                Text("Updates the installed apps on this list to their newest release, then puts RGF Setup's settings back on them. Your games and saves aren't touched.",
                    style = MaterialTheme.typography.bodySmall, color = quiet)
                SwitchRow("Skip Google's scan for these installs", if (state.skipScan) "On: Google Play Protect doesn't scan the apps RGF Setup installs during a run, so none waits for your tap. Turned back on straight after the installs, or within 2 hours at the latest"
                    else "Off: an app Google flags (e.g. RA Offline Proxy) waits for you to tap More details, then Install anyway", state.skipScan) { viewModel.setSkipScan(it) }
                if (state.pickerMessage.isNotEmpty()) Text(state.pickerMessage, style = MaterialTheme.typography.bodyMedium, color = GoldenTheme.status.warn)
                if (state.pickerRows.isEmpty()) Text("Reading the app list…", style = MaterialTheme.typography.titleMedium)
            }
        }
        sections.forEach { (title, rows) ->
            item(key = "h-$title", span = { GridItemSpan(maxLineSpan) }) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            }
            items(rows, key = { it.id }) { r ->
                val on = r.id in ticked
                Column(Modifier.focusRing().ink(if (on) MaterialTheme.colorScheme.primaryContainer else if (r.installed) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, 14.dp, 0.dp, if (on) 4.dp else 2.dp)
                    .clickable(enabled = r.supported, role = Role.Checkbox) { if (tickable(r)) ticked = if (on) ticked - r.id else ticked + r.id else asked = r }
                    .semantics { stateDescription = if (on) "Ticked" else "Not ticked" }
                    .padding(10.dp).heightIn(min = 104.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box {
                        AppIcon(r.pkg.ifEmpty { r.id }, r.name, 44.dp)
                        if (on) Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd))
                    }
                    TileName(r.name.substringBefore(" (paid"), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                        color = if (r.supported) MaterialTheme.colorScheme.onSurface else quiet)
                    if (r.plays.isNotEmpty()) Text(r.plays, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary)
                    Text(if (on) "Ticked ✓" else if (!r.supported) "Adreno only" else if (r.installed) "Installed" else if (r.installOnly) "Install only" else "Installs and sets up", style = MaterialTheme.typography.bodySmall,
                        color = if (r.installed) ok else quiet, textAlign = TextAlign.Center)
                }
            }
        }
    }
    // The bar that follows the screen: what is ticked, and the one button that starts it.
    if (ticked.isNotEmpty()) Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val names = state.pickerRows.filter { it.id in ticked }.map { it.name.substringBefore(" (paid") }
        Text("${ticked.size} ticked: " + names.joinToString(), style = MaterialTheme.typography.bodyMedium, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        // 76x7 (owner 7 Dec, Moto): "Connect first" is a button to the Wireless debugging connect steps, not just a warning.
        if (!ready) { if (state.selectedVolume == null) Text("Put the card in first", style = MaterialTheme.typography.bodySmall, color = GoldenTheme.status.warn)
            else GoldTextButton(onClick = { viewModel.setAdvanced(false); viewModel.wizardGo(1); viewModel.setTab(AppTab.SETUP) }) { Text("Connect first") } }
        if (ticked.size == 1) GoldTextButton(onClick = { asked = state.pickerRows.firstOrNull { it.id in ticked } }) { Text("Details") }
        GoldTextButton(onClick = { ticked = emptySet() }) { Text("Clear") }
        GoldButton(onClick = { val go = ticked; ticked = emptySet(); viewModel.installApps(go) }, enabled = ready && !state.isRunning) { Text("Get it under way") }
    }
    }
    asked?.let { r ->
        val context = LocalContext.current
        val esde = r.id == ESDE_ID
        val needsApk = esde && !r.installed && !viewModel.esdeReady()
        val ready = state.hasAllFilesAccess && state.shizukuReady && state.selectedVolume != null
        androidx.compose.ui.window.Dialog(onDismissRequest = { asked = null }) {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
                Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppIcon(r.pkg.ifEmpty { r.id }, r.name, 44.dp)
                        Column {
                            Text(r.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                            if (r.plays.isNotEmpty()) Text(r.plays, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (r.about.isNotEmpty()) Text(r.about, style = MaterialTheme.typography.bodyMedium, color = quiet)
                    Text(when {
                        needsApk -> "It's a paid app, so choose your own APK first."
                        r.installOnly && r.installed -> "Installed. RGF Setup doesn't set this one up."
                        r.installOnly -> "Downloads it from its own source and installs it. RGF Setup doesn't set this one up."
                        r.installed -> "Installed. Setting it up again repeats its steps."
                        else -> "Downloads it from its own source."
                    }, style = MaterialTheme.typography.bodySmall, color = quiet)
                    if (!ready) { if (state.selectedVolume == null) Text("Put the card in first.", style = MaterialTheme.typography.bodySmall, color = GoldenTheme.status.warn)
                        else GoldTextButton(onClick = { asked = null; viewModel.setAdvanced(false); viewModel.wizardGo(1); viewModel.setTab(AppTab.SETUP) }) { Text("Connect first") } }
                    if (needsApk) GoldButton(onClick = { asked = null; esdePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Choose the APK") }
                    else if (!r.installed && (r.pkg.ifEmpty { r.id }) in viewModel.PLAY_PAID)
                        GoldButton(onClick = { asked = null; viewModel.openPlayStore(r.pkg.ifEmpty { r.id }) }, modifier = Modifier.fillMaxWidth()) { Text("Open in the Play Store") }
                    else {
                        if (!r.installOnly) GoldButton(onClick = { asked = null; viewModel.installApp(r.id, true) }, enabled = ready, modifier = Modifier.fillMaxWidth()) { Text(if (r.installed) "Set it up again" else "Install and set up") }
                        if (!r.installed) GoldOutlinedButton(onClick = { asked = null; viewModel.installApp(r.id, false) }, enabled = ready, modifier = Modifier.fillMaxWidth()) { Text(if (r.installOnly) "Install" else "Install only") }
                        if (r.installed && (r.pkg.ifEmpty { r.id }) in viewModel.PAID_DEFAULTS) GoldOutlinedButton(onClick = { asked = null; viewModel.applyPaidDefaults(listOf(r.pkg.ifEmpty { r.id })) },
                            enabled = ready, modifier = Modifier.fillMaxWidth()) { Text("Update to default settings") }
                        if (r.installed) GoldOutlinedButton(onClick = { asked = null; openApp(context, r.pkg.ifEmpty { r.id }) }, modifier = Modifier.fillMaxWidth()) { Text("Open") }
                    }
                    GoldTextButton(onClick = { asked = null }) { Text("Close") }
                }
            }
        }
    }
}

/** Info: how RGF Setup works, what it will and won't do, and the terms (text from GoldenCardBuild/INFO_PAGE_DRAFT.md, as is). */
@Composable
fun InfoScreen(viewModel: MainViewModel) {
    BackHandler { viewModel.setTab(AppTab.SETUP) }
    @Composable fun InfoHeading(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
    @Composable fun InfoText(t: String) = Text(t, style = MaterialTheme.typography.bodyMedium)
    @Composable fun InfoBullet(t: String) = Row { Text("•  ", style = MaterialTheme.typography.bodyMedium); Text(t, style = MaterialTheme.typography.bodyMedium) }
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("RGF Setup version ${viewModel.appVersion}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // 1.0.1 (owner, 1 Dec): the daily "new version" check, with its off switch.
        val infoState by viewModel.uiState.collectAsState()
        SwitchRow("Tell me when a new version is out",
            if (infoState.updateCheck) "On: once a day RGF Setup asks GitHub (github.com/${com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.REPO}) for the newest version. Nothing about you or this handheld is sent."
            else "Off: RGF Setup doesn't check for new versions.", infoState.updateCheck) { viewModel.setUpdateCheck(it) }
        if (infoState.updateAvailable.isNotEmpty()) UpdateBanner(infoState.updateAvailable, infoState.updateUrl)
        InfoHeading("How it works")
        InfoText("RGF Setup gets an Android handheld ready to play. On your SD card or internal storage, it:")
        InfoBullet("finds your games, BIOS and firmware;")
        InfoBullet("installs the emulators and front ends you choose, from their official sources (Obtainium and the developers' own releases). Paid apps come from the Play Store, under your own account;")
        InfoBullet("sets each one up with best-practice settings: games folders, BIOS, controls, graphics, the Turnip GPU driver where it helps, and RetroAchievements when you sign in.")
        InfoText("It reaches each emulator through Wireless debugging (or Shizuku), which you turn on yourself. Through that connection it presses buttons for you, the same way you would.")
        InfoHeading("What RGF Setup will do")
        InfoBullet("Install only the apps you tick.")
        InfoBullet("Change settings inside those apps only, and make a backup of the settings files it changes first.")
        InfoBullet("Grant those apps the access they need, such as storage, so setup runs hands off.")
        InfoBullet("Accept those apps' first-run terms for you, but only if you said yes to that.")
        InfoBullet("Turn off Google Play Protect's install scan while it installs apps, if you chose \"Skip Google's scan\". It is turned back on straight after the installs, or within 2 hours at the latest, even if RGF Setup is closed or the connection drops: for that, RGF Setup gives itself permission to change that one setting and sets a timer.")

        InfoBullet("Keep a log on your card that you can read or share.")
        InfoHeading("What RGF Setup won't do")
        InfoBullet("Delete, move or rename your games, saves, BIOS or firmware. (Cannoli sorts some games into subfolders itself, only if you allow it.)")
        InfoBullet("Sign in or out of any account for you, or ask for your password, except RetroAchievements, which you sign in to yourself on its tab.")
        InfoBullet("Buy anything, or install paid apps from anywhere but the Play Store.")
        InfoBullet("Change system settings beyond what this page lists, or turn on Developer options or Wireless debugging for you.")
        InfoBullet("Send your data anywhere. Your logs stay on your handheld unless you share them.")
        // Build 72 (BUILD72_SPEC 2.5): the apps set up by hand in this version.
        val byHand = remember { viewModel.byHandNames() }
        if (byHand.isNotEmpty()) {
            InfoHeading("Coming in an update")
            InfoText("RGF Setup installs these, but you set them up yourself for now. Their steps are under To do by hand after a run: " + byHand.joinToString() + ".")
        }
        InfoHeading("If Set Up stops part-way")
        InfoBullet("If Wireless debugging turns off during Set Up, switch it back on in Developer options (the notification opens it). Set Up connects again and carries on by itself.")
        InfoBullet("If RGF Setup was closed or the handheld restarted, open RGF Setup and answer Yes to \"Carry on where you left off?\". It skips what is done and keeps your answers.")
        InfoBullet("If it asks you to pair again, follow the Access page, then carry on the same way.")
        InfoHeading("Your responsibility")
        InfoText("RGF Setup is free, unofficial and provided \"as is\", without warranty of any kind. You use it at your own risk.")
        InfoBullet("You are responsible for the games, BIOS, firmware and keys on your handheld, and for owning them legally.")
        InfoBullet("The emulators and front ends belong to their own developers, under their own licences and terms. When you allow RGF Setup to accept their terms on your behalf, you accept them yourself.")
        InfoBullet("RetroGodFox and RGF Setup are not responsible for any loss of data or saves, damage, account issues or other problems that come from using it.")
        InfoBullet("Back up anything important before you start.")
        InfoText("RGF Setup is not affiliated with Google, Retroid, Anbernic, AYANEO, Konkr or any emulator project.")
    }
}
