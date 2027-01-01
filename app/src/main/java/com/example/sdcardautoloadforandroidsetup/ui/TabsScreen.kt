package com.example.sdcardautoloadforandroidsetup.ui

import com.example.sdcardautoloadforandroidsetup.R
import androidx.compose.ui.res.stringResource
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
                        Text(t.title(), style = MaterialTheme.typography.titleSmall, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.padding(top = 3.dp))
                        GlowLine(on, Modifier.widthIn(max = (t.title().length * 8).dp))
                    }
                }
                }
                BumperMark("R1")
                }
                if (!state.isRunning) GoldTextButton(onClick = { viewModel.openLog(true) }) { Text(stringResource(R.string.ui_log)) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

/** A shoulder button's name in a small rounded box, like the button itself. */
@Composable
private fun BumperMark(name: String) {
    val where = tr(if (name == "L1") "tab to the left" else "tab to the right")
    Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { contentDescription = "$name: $where" }
            .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp))
}

/** RetroAchievements at any time, on its own tab. Set Up still asks about it before a run. */
@Composable
fun RaScreen(state: DashboardUiState, viewModel: MainViewModel) {
    BackHandler { viewModel.setTab(AppTab.SETUP) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("RetroAchievements", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.ui_earn_achievements_in_your_games_sign),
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
                Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
            }
            Text(about, style = MaterialTheme.typography.bodyMedium)
            Text(note, style = MaterialTheme.typography.bodySmall, color = quiet)
            GoldOutlinedButton(onClick = { viewModel.installExtra(url) }, enabled = ready && !state.isRunning) { Text(stringResource(R.string.ui_install_x, name)) }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.ui_fan_translations_hacks_recomps), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.ui_play_your_games_in_english_try),
            style = MaterialTheme.typography.bodyMedium, color = quiet)
        if (!ready) AccessBanner(state, viewModel)
        Extra("Recompa", stringResource(R.string.ui_native_android_versions_recomps_and_ports),
            stringResource(R.string.ui_a_separate_app_by_kalasyan_rgf), "https://github.com/kalasyan/recompa", "recompa")
        // 1.0.1 (owner, 1 Dec): PORTAL, a launcher and library for native Android ports.
        Extra("PORTAL", stringResource(R.string.ui_a_launcher_and_library_for_native),
            stringResource(R.string.ui_a_separate_app_by_montotech_new), "https://github.com/montotech/PORTAL", "games.portallauncher.app")
        Extra("UniPatcher", stringResource(R.string.ui_applies_translation_and_hack_patches_ips),
            stringResource(R.string.ui_save_the_patched_game_as_a), "https://github.com/btimofeev/UniPatcher", "org.emunix.unipatcher")
        if (state.pickerMessage.isNotEmpty()) Text(tr(state.pickerMessage), style = MaterialTheme.typography.bodyMedium, color = GoldenTheme.status.warn)
        Text(stringResource(R.string.ui_coming_next_choose_a_translation_or), style = MaterialTheme.typography.bodySmall, color = quiet)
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
    InfoRow(stringResource(R.string.ui_not_connected), tr(what) + if (more.isEmpty()) "" else " " + tr(more) + ".") {
        GoldTextButton(onClick = { viewModel.setAdvanced(false); viewModel.wizardGo(1); viewModel.setTab(AppTab.SETUP) }) { Text(stringResource(R.string.ui_connect)) }
    }
}

/** RetroAchievements at any time: sign in here, then sign the installed emulators in without running Set Up again. */
@Composable
fun RaSignInCard(state: DashboardUiState, viewModel: MainViewModel) {
    var user by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(state.raUser) { if (state.raUser != null) pass = "" }
    Column(Modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceContainer, 14.dp, 0.dp, 2.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("RetroAchievements", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
        if (state.raUser != null) {
            Text(stringResource(R.string.ui_signed_in_as_x_sign_my, state.raUser.orEmpty()), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GoldOutlinedButton(onClick = { viewModel.raSignInEmulators() }, enabled = !state.raBusy && !state.isRunning) { Text(stringResource(R.string.ui_sign_my_emulators_in)) }
                if (state.raBusy) GoldTextButton(onClick = { viewModel.raStop() }) { Text(stringResource(R.string.ui_stop)) }
                else GoldTextButton(onClick = { viewModel.raSignOut() }) { Text(stringResource(R.string.ui_sign_out)) }
            }
        } else {
            Text(stringResource(R.string.ui_skipped_it_during_set_up_sign), style = MaterialTheme.typography.bodyMedium)
            androidx.compose.material3.OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(stringResource(R.string.ui_username)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            androidx.compose.material3.OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text(stringResource(R.string.ui_password)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, autoCorrectEnabled = false))
            GoldOutlinedButton(onClick = { viewModel.raSignIn(user, pass) }, enabled = !state.raBusy) { Text(stringResource(R.string.ui_sign_in)) }
        }
        if (state.raMessage.isNotEmpty()) Text(tr(state.raMessage), style = MaterialTheme.typography.bodySmall)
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
    // 76y61: tools that change the handheld itself stay out of a beginner's way; an installed one is always shown.
    var expertTools by remember { mutableStateOf(false) }
    val expert = { r: PickerRow -> r.pkg in com.example.sdcardautoloadforandroidsetup.data.AppSections.EXPERT && !r.installed }
    val sections = (if (expertTools) state.pickerRows else state.pickerRows.filterNot(expert)).groupBy { it.section }
    // 1.0.0 (owner, 1 Dec): tick as many apps as you like, then one button (always on screen) gets them under way.
    // An app that needs something first (a paid app's APK or the Play Store, Adreno only) opens its box instead.
    // 29 Dec (Odin 3 Portal: a tick was gone half a minute after RGF Setup opened): kept when Android draws the page anew.
    var ticked by androidx.compose.runtime.saveable.rememberSaveable(stateSaver = androidx.compose.runtime.saveable.listSaver<Set<String>, String>({ it.toList() }, { it.toSet() })) { mutableStateOf(setOf<String>()) }
    fun tickable(r: PickerRow) = r.supported && !(r.id == ESDE_ID && !r.installed && !viewModel.esdeReady()) &&
        !(!r.installed && (r.pkg.ifEmpty { r.id }) in viewModel.FROM_PLAY)
    val ready = state.hasAllFilesAccess && state.shizukuReady && state.selectedVolume != null
    Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(columns = GridCells.Adaptive(128.dp), modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (ticked.isEmpty()) 16.dp else 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ui_apps), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.ui_tick_the_apps_you_want_as), style = MaterialTheme.typography.bodyMedium, color = quiet)
                if (!state.hasAllFilesAccess || !state.shizukuReady) AccessBanner(state, viewModel)
                // Owner, 27 Nov: update what is installed, then put the best-practice settings back (nothing new is installed).
                GoldOutlinedButton(onClick = { viewModel.updateHandheld() }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_update_this_handheld)) }
                Text(stringResource(R.string.ui_updates_the_installed_apps_on_this),
                    style = MaterialTheme.typography.bodySmall, color = quiet)
                // 76y95 (owner, 22 Dec: a recommended dual-screen setup): ticks every app that uses the second screen and the two-screen
                // front ends; nothing starts until Get it under way, and every tick can be changed first.
                if (state.dualScreenOffered) {
                    GoldOutlinedButton(onClick = { ticked = ticked + state.pickerRows.filter { tickable(it) && ((it.onGoldenList &&
                        (it.pkg.ifEmpty { it.id }) !in com.example.sdcardautoloadforandroidsetup.data.PickerRules.NEVER_AUTO_TICK) ||
                        (it.pkg.ifEmpty { it.id }) in com.example.sdcardautoloadforandroidsetup.data.Build76y91Rules.DUAL_SCREEN_PICK) }.map { it.id } },
                        enabled = !state.isRunning) { Text(stringResource(R.string.ui_dual_screen_set)) }
                    Text(stringResource(R.string.ui_ticks_the_usual_emulators_retroarch_ppsspp),
                        style = MaterialTheme.typography.bodySmall, color = quiet)
                }
                SwitchRow(stringResource(R.string.ui_skip_google_s_scan_for_these), if (state.skipScan) stringResource(R.string.ui_on_google_play_protect_doesn_t)
                    else stringResource(R.string.ui_off_an_app_google_flags_e), state.skipScan) { viewModel.setSkipScan(it) }
                if (state.pickerMessage.isNotEmpty()) Text(tr(state.pickerMessage), style = MaterialTheme.typography.bodyMedium, color = GoldenTheme.status.warn)
                if (state.pickerRows.isEmpty()) Text(stringResource(R.string.ui_reading_the_app_list), style = MaterialTheme.typography.titleMedium)
            }
        }
        sections.forEach { (title, rows) ->
            item(key = "h-$title", span = { GridItemSpan(maxLineSpan) }) {
                Text(tr(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            }
            items(rows, key = { it.id }) { r ->
                val on = r.id in ticked
                val tickState = tr(if (on) "Ticked" else "Not ticked")
                Column(Modifier.focusRing().ink(if (on) MaterialTheme.colorScheme.primaryContainer else if (r.installed) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, 14.dp, 0.dp, if (on) 4.dp else 2.dp)
                    .clickable(enabled = r.supported, role = Role.Checkbox) { if (tickable(r)) ticked = if (on) ticked - r.id else ticked + r.id else asked = r }
                    .semantics { stateDescription = tickState }
                    .padding(10.dp).heightIn(min = 104.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box {
                        AppIcon(r.pkg.ifEmpty { r.id }, r.name, 44.dp)
                        if (on) Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd))
                    }
                    TileName(r.name.substringBefore(" (paid"), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                        color = if (r.supported) MaterialTheme.colorScheme.onSurface else quiet)
                    if (r.plays.isNotEmpty()) Text(tr(r.plays), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (on) stringResource(R.string.ui_ticked) else if (!r.supported) stringResource(R.string.ui_adreno_only) else if (r.installed) stringResource(R.string.ui_installed) else tr(if (r.installOnly) com.example.sdcardautoloadforandroidsetup.data.AppSections.BY_HAND else com.example.sdcardautoloadforandroidsetup.data.AppSections.SETS_UP), style = MaterialTheme.typography.bodySmall,
                        color = if (r.installed) ok else quiet, textAlign = TextAlign.Center)
                }
            }
        }
        if (state.pickerRows.any(expert)) item(key = "expert-tools", span = { GridItemSpan(maxLineSpan) }) {
            SwitchRow(stringResource(R.string.ui_show_expert_tools), stringResource(R.string.ui_fan_speed_sleep_and_screen_tools), expertTools) { expertTools = it }
        }
    }
    // The bar that follows the screen: what is ticked, and the one button that starts it.
    if (ticked.isNotEmpty()) Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val names = state.pickerRows.filter { it.id in ticked }.map { it.name.substringBefore(" (paid") }
        Text(tr("${ticked.size} ticked: " + names.joinToString()), style = MaterialTheme.typography.bodyMedium, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        // 76x7 (owner 7 Dec, Moto): "Connect first" is a button to the Wireless debugging connect steps, not just a warning.
        if (!ready) { if (state.selectedVolume == null) Text(stringResource(R.string.ui_put_the_card_in_first), style = MaterialTheme.typography.bodySmall, color = GoldenTheme.status.warn)
            else GoldTextButton(onClick = { viewModel.setAdvanced(false); viewModel.wizardGo(1); viewModel.setTab(AppTab.SETUP) }) { Text(stringResource(R.string.ui_connect_first)) } }
        if (ticked.size == 1) GoldTextButton(onClick = { asked = state.pickerRows.firstOrNull { it.id in ticked } }) { Text(stringResource(R.string.ui_details)) }
        GoldTextButton(onClick = { ticked = emptySet() }) { Text(stringResource(R.string.ui_untick_all)) }
        GoldButton(onClick = { viewModel.installApps(ticked) }, enabled = ready && !state.isRunning) { Text(stringResource(R.string.ui_install_and_set_up)) }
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
                            if (r.plays.isNotEmpty()) Text(tr(r.plays), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (r.about.isNotEmpty()) Text(tr(r.about), style = MaterialTheme.typography.bodyMedium, color = quiet)
                    Text(when {
                        needsApk -> stringResource(R.string.ui_it_s_a_paid_app_so)
                        r.installOnly && r.installed -> stringResource(R.string.ui_installed_rgf_setup_doesn_t_set)
                        r.installOnly -> stringResource(R.string.ui_downloads_it_from_its_own_source)
                        r.installed -> stringResource(R.string.ui_installed_setting_it_up_again_repeats)
                        else -> stringResource(R.string.ui_downloads_it_from_its_own_source_2)
                    }, style = MaterialTheme.typography.bodySmall, color = quiet)
                    if (!ready) { if (state.selectedVolume == null) Text(stringResource(R.string.ui_put_the_card_in_first_2), style = MaterialTheme.typography.bodySmall, color = GoldenTheme.status.warn)
                        else GoldTextButton(onClick = { asked = null; viewModel.setAdvanced(false); viewModel.wizardGo(1); viewModel.setTab(AppTab.SETUP) }) { Text(stringResource(R.string.ui_connect_first)) } }
                    if (needsApk) GoldButton(onClick = { asked = null; esdePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_choose_the_apk)) }
                    else if (!r.installed && (r.pkg.ifEmpty { r.id }) in viewModel.FROM_PLAY)
                        GoldButton(onClick = { asked = null; viewModel.openPlayStore(r.pkg.ifEmpty { r.id }) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_open_in_the_play_store)) }
                    else {
                        if (!r.installOnly) GoldButton(onClick = { asked = null; viewModel.installApp(r.id, true) }, enabled = ready, modifier = Modifier.fillMaxWidth()) { Text(if (r.installed) stringResource(R.string.ui_set_it_up_again) else stringResource(R.string.ui_install_and_set_up)) }
                        if (!r.installed) GoldOutlinedButton(onClick = { asked = null; viewModel.installApp(r.id, false) }, enabled = ready, modifier = Modifier.fillMaxWidth()) { Text(if (r.installOnly) stringResource(R.string.ui_install) else stringResource(R.string.ui_install_only)) }
                        if (r.installed && (r.pkg.ifEmpty { r.id }) in viewModel.PAID_DEFAULTS) GoldOutlinedButton(onClick = { asked = null; viewModel.applyPaidDefaults(listOf(r.pkg.ifEmpty { r.id })) },
                            enabled = ready, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_update_to_default_settings)) }
                        if (r.installed) GoldOutlinedButton(onClick = { asked = null; openApp(context, r.pkg.ifEmpty { r.id }) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_open)) }
                    }
                    GoldTextButton(onClick = { asked = null }) { Text(stringResource(R.string.ui_close)) }
                }
            }
        }
    }
}

/** Info: how RGF Setup works, what it will and won't do, and the terms (text from GoldenCardBuild/INFO_PAGE_DRAFT.md, as is). */
@Composable
fun InfoScreen(viewModel: MainViewModel) {
    BackHandler { viewModel.setTab(AppTab.SETUP) }
    @Composable fun InfoHeading(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 8.dp))
    @Composable fun InfoText(t: String) = Text(t, style = MaterialTheme.typography.bodyMedium)
    @Composable fun InfoBullet(t: String) = Row { Text("•  ", style = MaterialTheme.typography.bodyMedium); Text(t, style = MaterialTheme.typography.bodyMedium) }
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.ui_rgf_setup_version_x, viewModel.appVersion), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // 1.0.1 (owner, 1 Dec): the daily "new version" check, with its off switch.
        val infoState by viewModel.uiState.collectAsState()
        SwitchRow(stringResource(R.string.ui_tell_me_when_a_new_version),
            if (infoState.updateCheck) "On: once a day RGF Setup asks GitHub (github.com/${com.example.sdcardautoloadforandroidsetup.data.UpdateCheck.REPO}) for the newest version. Nothing about you or this handheld is sent."
            else stringResource(R.string.ui_off_rgf_setup_doesn_t_check), infoState.updateCheck) { viewModel.setUpdateCheck(it) }
        if (infoState.updateAvailable.isNotEmpty()) UpdateBanner(infoState.updateAvailable, infoState.updateUrl)
        // 23 Dec (owner): supporters are thanked here, by name.
        SupportersList()
        InfoHeading(stringResource(R.string.ui_how_it_works))
        InfoText(stringResource(R.string.ui_rgf_setup_gets_an_android_handheld))
        InfoBullet(stringResource(R.string.ui_finds_your_games_bios_and_firmware))
        InfoBullet(stringResource(R.string.ui_installs_the_emulators_and_front_ends))
        InfoBullet(stringResource(R.string.ui_sets_each_one_up_with_best))
        InfoText(stringResource(R.string.ui_it_reaches_each_emulator_through_wireless))
        InfoHeading(stringResource(R.string.ui_what_rgf_setup_will_do))
        InfoBullet(stringResource(R.string.ui_install_only_the_apps_you_tick))
        InfoBullet(stringResource(R.string.ui_change_settings_inside_those_apps_only))
        InfoBullet(stringResource(R.string.ui_grant_those_apps_the_access_they))
        InfoBullet(stringResource(R.string.ui_accept_those_apps_first_run_terms))
        InfoBullet(stringResource(R.string.ui_turn_off_google_play_protect_s))

        InfoBullet(stringResource(R.string.ui_keep_a_log_on_your_card))
        InfoHeading(stringResource(R.string.ui_what_rgf_setup_won_t_do))
        InfoBullet(stringResource(R.string.ui_delete_move_or_rename_your_games))
        InfoBullet(stringResource(R.string.ui_sign_in_or_out_of_any))
        InfoBullet(stringResource(R.string.ui_buy_anything_or_install_paid_apps))
        InfoBullet(stringResource(R.string.ui_change_system_settings_beyond_what_this))
        InfoBullet(stringResource(R.string.ui_send_your_data_anywhere_your_logs))
        // Build 72 (BUILD72_SPEC 2.5): the apps set up by hand in this version.
        val byHand = remember { viewModel.byHandNames() }
        if (byHand.isNotEmpty()) {
            InfoHeading(stringResource(R.string.ui_coming_in_an_update))
            InfoText(tr("RGF Setup installs these, but you set them up yourself for now. Their steps are under To do by hand after a run: " + byHand.joinToString() + "."))
        }
        InfoHeading(stringResource(R.string.ui_if_set_up_stops_part_way))
        InfoBullet(stringResource(R.string.ui_if_wireless_debugging_turns_off_during))
        InfoBullet(stringResource(R.string.ui_if_rgf_setup_was_closed_or))
        InfoBullet(stringResource(R.string.ui_if_it_asks_you_to_pair))
        InfoHeading(stringResource(R.string.ui_your_responsibility))
        InfoText(stringResource(R.string.ui_rgf_setup_is_free_unofficial_and))
        InfoBullet(stringResource(R.string.ui_you_are_responsible_for_the_games))
        InfoBullet(stringResource(R.string.ui_the_emulators_and_front_ends_belong))
        InfoBullet(stringResource(R.string.ui_retrogodfox_and_rgf_setup_are_not))
        InfoBullet(stringResource(R.string.ui_back_up_anything_important_before_you))
        InfoText(stringResource(R.string.ui_rgf_setup_is_not_affiliated_with))
    }
}

/** The tab's name in the handheld's language (22 Dec 2026, translations). [AppTab.label] stays English for logs and tests. */
@Composable
private fun AppTab.title(): String = when (this) {
    AppTab.SETUP -> stringResource(R.string.ui_set_up)
    AppTab.APPS -> stringResource(R.string.ui_apps)
    AppTab.ARTWORK -> stringResource(R.string.ui_artwork)
    AppTab.RA -> label
    AppTab.EXTRAS -> stringResource(R.string.ui_fan_translations_hacks_recomps)
    AppTab.INFO -> stringResource(R.string.ui_info)
}
