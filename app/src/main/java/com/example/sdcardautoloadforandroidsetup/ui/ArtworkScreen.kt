package com.example.sdcardautoloadforandroidsetup.ui

import com.example.sdcardautoloadforandroidsetup.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.sdcardautoloadforandroidsetup.data.ArtType
import com.example.sdcardautoloadforandroidsetup.ui.theme.GlowBar
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldChip
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldOutlinedButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldenTheme
import com.example.sdcardautoloadforandroidsetup.ui.theme.NightSky
import com.example.sdcardautoloadforandroidsetup.ui.theme.contentColumn
import com.example.sdcardautoloadforandroidsetup.ui.theme.focusRing
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink

private fun size(b: Long): String = if (b >= 1_000_000_000) String.format(java.util.Locale.US, "%.1f GB", b / 1e9) else "${(b / 1_000_000).coerceAtLeast(1)} MB"

/** Game pictures from libretro's collection. Opened from Results or Welcome; never during Set Up. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtworkScreen(state: DashboardUiState, viewModel: MainViewModel) {
    val art = state.art
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val status = GoldenTheme.status
    val busy = state.isRunning
    val context = androidx.compose.ui.platform.LocalContext.current
    LocalView.current.keepScreenOn = busy
    BackHandler { if (!art.running && !art.connecting) viewModel.setTab(AppTab.SETUP) }
    Box(Modifier.fillMaxSize()) {
        NightSky(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            LazyColumn(Modifier.weight(1f).contentColumn(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(stringResource(R.string.ui_game_artwork), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.ui_pictures_for_the_games_on_your),
                        style = MaterialTheme.typography.bodyMedium, color = quiet)
                }
                // Build 72c F3 (owner): where the pictures go, and the same "Choose folder" as the Set Up page's Scraped media, before
                // anything is downloaded (one artwork folder for every front end).
                if (!art.running) item {
                    val mediaPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
                    ) { uri -> if (uri != null) viewModel.setMediaFolder(uri) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.ui_pictures_go_to), style = MaterialTheme.typography.titleMedium)
                        Text(plainFolder(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.artFolderShown(state.mediaFolder, art.dest)),
                            style = MaterialTheme.typography.bodyMedium)
                        GoldTextButton(onClick = { mediaPicker.launch(null) }, enabled = !busy && !art.connecting) { Text(stringResource(R.string.ui_choose_folder)) }
                    }
                }
                if (!busy && (!state.hasAllFilesAccess || !state.shizukuReady)) item { AccessBanner(state, viewModel, "Front ends that need buttons pressed (NeoStation, Daijishō, RetroHrai) can't be connected until then") }
                if (art.running) item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.ui_x_of_x, art.done, art.total), style = MaterialTheme.typography.headlineSmall)
                        GlowBar(if (art.total == 0) 0f else art.done.toFloat() / art.total)
                        val left = if (art.perSecond > 0.5) ((art.total - art.done) / art.perSecond).toLong() else -1
                        Text(tr(listOfNotNull(art.label.takeIf { it.isNotEmpty() }, size(art.bytes), "${art.perSecond.toInt()} a second",
                            if (left >= 0) (if (left >= 90) "about ${(left + 30) / 60} min left" else "about $left s left") else null).joinToString(" · ")), style = MaterialTheme.typography.bodyMedium, color = quiet)
                        Text(stringResource(R.string.ui_you_can_leave_this_page_open), style = MaterialTheme.typography.bodySmall, color = quiet)
                    }
                } else {
                    if (art.ended.isNotEmpty()) item {
                        InfoRow(art.ended, stringResource(R.string.ui_pictures_are_in_x_next_connect, plainFolder(art.dest)), readable = true)
                    }
                    if (art.problem.isNotEmpty()) item { InfoRow(stringResource(R.string.ui_can_t_look_for_games), art.problem, readable = true) }
                    if (art.scanning.isNotEmpty()) item { Text(stringResource(R.string.ui_looking_through_x, art.scanning), style = MaterialTheme.typography.titleMedium) }
                    if (art.scanned && art.rows.isEmpty()) item { Text(stringResource(R.string.ui_no_games_found_in_the_card), style = MaterialTheme.typography.titleMedium) }
                    if (art.rows.isNotEmpty()) {
                        item {
                            val on = art.rows.filter { it.folder !in art.off }
                            val games = on.sumOf { it.games }
                            val known = on.sumOf { it.found[ArtType.COVER] ?: 0 }
                            Text(tr("$games games · box art found for $known" + if (games > 0) " (${known * 100 / games} %)" else ""), style = MaterialTheme.typography.titleMedium, color = status.ok)
                        }
                        if (art.scanned && art.fronts.isNotEmpty()) {
                            item { Text(stringResource(R.string.ui_connect_your_front_ends), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
                            item { Text(stringResource(R.string.ui_pictures_are_in_x, plainFolder(art.dest)), style = MaterialTheme.typography.bodySmall, color = quiet) }
                            if (art.rows.none { r -> r.have.values.any { it > 0 } }) item { Text(stringResource(R.string.ui_get_some_pictures_first_then_connect), style = MaterialTheme.typography.bodySmall, color = status.warn) }
                            items(art.fronts, key = { "front-" + it.pkg }) { f ->
                                InfoRow(f.name, if (!f.installed) stringResource(R.string.ui_not_on_this_handheld_install_it) else f.result.ifEmpty { f.how }) {
                                    if (!f.installed) GoldTextButton(onClick = { viewModel.setTab(AppTab.APPS) }) { Text(stringResource(R.string.ui_install)) }
                                    else if (f.byHand) GoldTextButton(onClick = { openApp(context, f.pkg) }) { Text(stringResource(R.string.ui_open)) }
                                    else Switch(checked = f.pkg in art.frontsOn, onCheckedChange = { viewModel.setArtFront(f.pkg, it) }, enabled = !busy)
                                }
                            }
                            if (art.fronts.any { !it.byHand }) item {
                                GoldOutlinedButton(onClick = { viewModel.connectArt() }, enabled = !busy && art.rows.any { r -> r.have.values.any { it > 0 } } && art.fronts.any { it.installed && !it.byHand && it.pkg in art.frontsOn }) {
                                    Text(if (art.connecting) tr(state.runningLabel.ifEmpty { "Connecting" }) else stringResource(R.string.ui_connect))
                                }
                            }
                        }
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ArtType.entries.forEach { t -> GoldChip(selected = t in art.types, onClick = { viewModel.setArtType(t, t !in art.types) }, enabled = !busy, label = { Text(tr(t.label)) }) }
                            }
                        }
                        item {
                            InfoRow(stringResource(R.string.ui_smaller_box_art), if (art.small) stringResource(R.string.ui_loads_faster_and_saves_space_at) else stringResource(R.string.ui_off_full_size_as_it_comes)) {
                                Switch(checked = art.small, onCheckedChange = { viewModel.setArtSmall(it) }, enabled = !busy)
                            }
                        }
                        if (art.scanned) item {
                            val full = art.onCard() > art.free && art.free > 0
                            Text(tr("${art.toGet()} pictures to get: about ${size(art.download())} to download, ${size(art.onCard())} on the card (${size(art.free)} free)") +
                                (if (full) ". " + tr("That may not fit: untick some") else "") + (if (art.metered) ". " + tr("This connection may cost by the megabyte") else ""),
                                style = MaterialTheme.typography.bodyMedium, color = if (full || art.metered) status.warn else MaterialTheme.colorScheme.onSurface)
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.ui_systems), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
                                GoldTextButton(onClick = { viewModel.setArtAll(true) }, enabled = !busy) { Text(stringResource(R.string.ui_tick_all)) }
                                GoldTextButton(onClick = { viewModel.setArtAll(false) }, enabled = !busy) { Text(stringResource(R.string.ui_untick_all)) }
                            }
                        }
                        items(art.rows, key = { it.folder }) { r ->
                            val on = r.folder !in art.off
                            Row(Modifier.fillMaxWidth().focusRing().ink(MaterialTheme.colorScheme.surfaceContainer, shadow = 0.dp, line = 2.dp)
                                .toggleable(value = on, enabled = !busy, role = Role.Checkbox) { viewModel.setArtFolder(r.folder, it) }.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(6.dp))
                                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                                    Text(r.folder, style = MaterialTheme.typography.titleSmall)
                                    val kinds = ArtType.entries.filter { it in art.types }.map { t -> t to tr(t.label) }
                                    Text(tr("${r.games} games") + " · " + kinds.map { (t, shown) ->
                                        "$shown ${r.found[t] ?: 0}" + ((r.have[t] ?: 0).takeIf { it > 0 }?.let { " (" + tr("$it here") + ")" } ?: "") }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = quiet)
                                }
                            }
                        }
                        if (art.uncovered.isNotEmpty()) item {
                            Text(stringResource(R.string.ui_no_pictures_in_this_collection_for, art.uncovered.joinToString()), style = MaterialTheme.typography.bodySmall, color = quiet)
                        }
                        item { Text(stringResource(R.string.ui_pictures_libretro_thumbnails_on_github_arcade), style = MaterialTheme.typography.bodySmall, color = quiet) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (art.running) GoldOutlinedButton(onClick = { viewModel.stopRun() }, enabled = !state.stopping) { Text(if (state.stopping) stringResource(R.string.ui_stopping) else stringResource(R.string.ui_stop)) }
                else {
                    GoldButton(onClick = { viewModel.startArt() }, enabled = art.scanned && !busy && art.toGet() > 0) { Text(if (art.scanned && art.toGet() == 0 && art.rows.isNotEmpty()) stringResource(R.string.ui_all_there) else stringResource(R.string.ui_get_x_pictures, art.toGet())) }
                    GoldOutlinedButton(onClick = { viewModel.scanArt() }, enabled = !busy) { Text(stringResource(R.string.ui_look_again)) }
                }
            }
        }
    }
}
