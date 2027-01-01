package com.example.sdcardautoloadforandroidsetup.ui

import com.example.sdcardautoloadforandroidsetup.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldIconButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTag
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.contentColumn
import com.example.sdcardautoloadforandroidsetup.ui.theme.focusRing
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink
import com.example.sdcardautoloadforandroidsetup.ui.theme.AppIcon
import com.example.sdcardautoloadforandroidsetup.ui.theme.GlowLine
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape

/** "Set up from scratch": the Emulation Pack's apps, one row each, to tick before downloading. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(state: DashboardUiState, viewModel: MainViewModel) {
    BackHandler { viewModel.closePicker() }
    val selected = state.pickerSelected
    // The picker starts a run too, so it makes the same checks as the Ready page.
    val preflight = rememberPreflight(state, viewModel)
    val toGet = state.pickerRows.count { it.id in selected && !it.installed }
    var link by rememberSaveable { mutableStateOf("") }
    var expertTools by rememberSaveable { mutableStateOf(false) }
    val esdePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.setEsdeFile(uri)
    }
    // Ticking ES-DE asks for the user's own APK (it's paid, so it can't be downloaded).
    val toggle: (String) -> Unit = { id ->
        if (com.example.sdcardautoloadforandroidsetup.data.Build72bRules.esdeNeedsFile(id == ESDE_ID, id in selected, viewModel.esdeInstalled(), viewModel.esdeReady())) {
            esdePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
        } else viewModel.togglePick(id)
    }

    val short = shortScreen()
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = if (short) 48.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                title = { Text(stringResource(R.string.ui_choose_apps), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    GoldIconButton(onClick = { viewModel.closePicker() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.ui_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
                val note = tr(if (state.pickerForPlan) "Nothing is installed yet: this goes back to the Ready page."
                    else if (short) "Downloads each ticked app from its official source, installs it, deletes the download."
                    else "Downloads the newest version of each ticked app from its official source to this handheld, " +
                    "installs it, then deletes the download.")
                val confirm: @Composable (Modifier) -> Unit = { m ->
                    GoldButton(
                        onClick = { viewModel.confirmPicker() },
                        enabled = !state.pickerLoading && selected.isNotEmpty() && (state.pickerForPlan || preflight.canStart),
                        modifier = m.heightIn(min = if (short) 44.dp else 56.dp)
                    ) {
                        Text(
                            if (state.pickerForPlan) stringResource(R.string.ui_use_this_list_x, selected.size) else if (toGet > 0) tr("DOWNLOAD AND INSTALL $toGet APP${if (toGet == 1) "" else "S"}") else stringResource(R.string.ui_continue_set_up),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
                // Landscape / wide / short screens: note beside the button, so the list keeps more height.
                BoxWithConstraints(Modifier.contentColumn().padding(horizontal = 16.dp, vertical = if (short) 4.dp else 12.dp)) {
                    val wide = maxWidth >= 600.dp
                    if (wide || short) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(if (short) 10.dp else 16.dp))
                            confirm(if (wide) Modifier.widthIn(min = 280.dp) else Modifier)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(note, style = MaterialTheme.typography.bodySmall)
                            confirm(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (state.pickerLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.ui_getting_the_newest_app_list))
                }
            }
            return@Scaffold
        }
        // Tiles as on the Systems page: as many across as fit (two on a 720x720 square screen).
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
        val columns = (maxWidth / 170.dp).toInt().coerceIn(1, 4)
        LazyColumn(Modifier.contentColumn(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = link,
                            onValueChange = { link = it },
                            label = { Text(stringResource(R.string.ui_add_an_app_from_a_github)) },
                            placeholder = { Text("github.com/owner/project") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { viewModel.addLink(link); link = "" }),
                            modifier = Modifier.weight(1f)
                        )
                        GoldButton(onClick = { viewModel.addLink(link); link = "" }, enabled = link.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ui_add)) }
                    }
                    PreflightRows(preflight, info = false)
                    if (state.pickerMessage.isNotEmpty()) Text(tr(state.pickerMessage), style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.ui_x_of_x_ticked, selected.size, state.pickerRows.size), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    GoldTextButton(onClick = { viewModel.pickPreset("golden") }) { Text(stringResource(R.string.ui_tick_recommended)) }
                    GoldTextButton(onClick = { viewModel.pickPreset("all") }) { Text(stringResource(R.string.ui_tick_all)) }
                    GoldTextButton(onClick = { viewModel.pickPreset("none") }) { Text(stringResource(R.string.ui_untick_all)) }
                }
                // 76y91 (owner, 22 Dec): a recommended two-screen set, added to the ticks; every tick can still be changed.
                if (state.dualScreenOffered) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_two_screens_tick_the_usual_emulators),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    GoldTextButton(onClick = { viewModel.pickPreset("dual") }) { Text(stringResource(R.string.ui_tick_these)) }
                }
                if (state.pickerForPlan) Text(stringResource(R.string.ui_front_ends_are_chosen_on_the),
                    Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
                if (!state.pickerForPlan) Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Switch(checked = state.pickerOnly, onCheckedChange = { viewModel.setPickerOnly(it) })
                    Text(
                        if (state.pickerOnly) stringResource(R.string.ui_only_the_ticked_apps_install_or)
                        else stringResource(R.string.ui_set_up_only_the_ticked_apps),
                        Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (!state.pickerForPlan) {
                    PickerSwitch(stringResource(R.string.ui_add_missing_games_folders), stringResource(R.string.ui_makes_a_folder_in_roms_for), state.makeFolders) { viewModel.setMakeFolders(it) }
                    if (ESDE_ID in selected) PickerSwitch(stringResource(R.string.ui_let_es_de_create_a_folder),
                        if (state.esdeFolders) stringResource(R.string.ui_empty_folders_for_all_the_systems) else stringResource(R.string.ui_off_es_de_s_own_question), state.esdeFolders) { viewModel.setEsdeFolders(it) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            // Tools that change the handheld itself stay out of a beginner's way; one that is ticked or installed is always shown.
            val expert = { r: PickerRow -> r.pkg in com.example.sdcardautoloadforandroidsetup.data.AppSections.EXPERT && r.id !in selected && !r.installed }
            val shown = if (expertTools) state.pickerRows else state.pickerRows.filterNot(expert)
            shown.groupBy { it.section }.forEach { (section, rows) ->
                item(key = "h-$section") {
                    Text(tr(section), Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface)
                    if (section == "Front ends") Text(tr(com.example.sdcardautoloadforandroidsetup.data.Build75sRules.ONE_AT_A_TIME_TIP),
                        Modifier.padding(start = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.bodySmall)
                }
                items(rows.chunked(columns), key = { "r-" + it.first().id }) { line ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        line.forEach { row ->
                            PickTile(row, row.supported && row.id in selected, Modifier.weight(1f)) { toggle(row.id) }
                        }
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (state.pickerRows.any(expert)) item(key = "expert-tools") {
                PickerSwitch(stringResource(R.string.ui_show_expert_tools), stringResource(R.string.ui_fan_speed_and_screen_tools_they), expertTools) { expertTools = it }
            }
        }
        }
    }
}

/** One app as a tile: its logo, name, what it plays, a tick. The whole tile is one toggle (one focus stop for a controller). */
@Composable
private fun PickTile(row: PickerRow, ticked: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.heightIn(min = 104.dp).focusRing(RoundedCornerShape(16.dp), outset = 3.dp)
            .ink(if (ticked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, shadow = if (ticked) 4.dp else 0.dp)
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = ticked, enabled = row.supported, role = Role.Checkbox) { onToggle() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(row.pkg.ifEmpty { row.id }, row.name, 30.dp)
            Spacer(Modifier.weight(1f))
            Checkbox(checked = ticked, onCheckedChange = null, enabled = row.supported)
        }
        // Unsupported tiles: dimmed by colour, not transparency, so the text keeps 4.5:1.
        TileName(row.name.substringBefore(" (paid"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall,
            color = if (row.supported) MaterialTheme.colorScheme.onSurface else quiet)
        val link = row.id.startsWith("link:")
        val about = when {
            row.plays.isNotEmpty() -> row.plays
            row.installOnly && !link -> "RGF Setup installs it, the rest is yours"
            else -> row.about
        }
        if (about.isNotEmpty()) Text(tr(about), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (ticked) MaterialTheme.colorScheme.onSecondaryContainer else quiet)
        Text(tr(if (row.installOnly) com.example.sdcardautoloadforandroidsetup.data.AppSections.BY_HAND else com.example.sdcardautoloadforandroidsetup.data.AppSections.SETS_UP),
            style = MaterialTheme.typography.labelMedium, color = if (ticked) MaterialTheme.colorScheme.onSecondaryContainer else if (row.installOnly) quiet else MaterialTheme.colorScheme.primary)
        if (row.installed) GoldTag(stringResource(R.string.ui_installed), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        Spacer(Modifier.weight(1f, fill = false))
        GlowLine(ticked)
    }
}

@Composable
private fun PickerSwitch(title: String, detail: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Switch(checked = on, onCheckedChange = change)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
