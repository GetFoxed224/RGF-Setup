package com.example.sdcardautoloadforandroidsetup.ui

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
                    Text("Game artwork", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                    Text("Pictures for the games on your card, from libretro's collection. Free to download, no login. Pictures you already have are kept.",
                        style = MaterialTheme.typography.bodyMedium, color = quiet)
                }
                // Build 72c F3 (owner): where the pictures go, and the same "Choose folder" as the Set Up page's Scraped media, before
                // anything is downloaded (one artwork folder for every front end).
                if (!art.running) item {
                    val mediaPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
                    ) { uri -> if (uri != null) viewModel.setMediaFolder(uri) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pictures go to", style = MaterialTheme.typography.titleMedium)
                        Text(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.artFolderShown(state.mediaFolder, art.dest),
                            style = MaterialTheme.typography.bodyMedium, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        GoldTextButton(onClick = { mediaPicker.launch(null) }, enabled = !busy && !art.connecting) { Text("Choose folder") }
                    }
                }
                if (!busy && (!state.hasAllFilesAccess || !state.shizukuReady)) item { AccessBanner(state, viewModel, "Front ends that need buttons pressed (NeoStation, Daijishō, RetroHrai) can't be connected until then") }
                if (art.running) item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${art.done} of ${art.total}", style = MaterialTheme.typography.headlineSmall)
                        GlowBar(if (art.total == 0) 0f else art.done.toFloat() / art.total)
                        val left = if (art.perSecond > 0.5) ((art.total - art.done) / art.perSecond).toLong() else -1
                        Text(listOfNotNull(art.label.takeIf { it.isNotEmpty() }, size(art.bytes), "${art.perSecond.toInt()} a second",
                            if (left >= 0) (if (left >= 90) "about ${(left + 30) / 60} min left" else "about $left s left") else null).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = quiet)
                        Text("You can leave this page open and wait. Stopping loses nothing.", style = MaterialTheme.typography.bodySmall, color = quiet)
                    }
                } else {
                    if (art.ended.isNotEmpty()) item {
                        InfoRow(art.ended, "Pictures are in ${art.dest}. Next: connect your front ends, below. " +
                            "Games with no box art are listed in AutoSetup/artwork-missing.txt on the card.", readable = true)
                    }
                    if (art.problem.isNotEmpty()) item { InfoRow("Can't look for games", art.problem, readable = true) }
                    if (art.scanning.isNotEmpty()) item { Text("Looking through ${art.scanning}…", style = MaterialTheme.typography.titleMedium) }
                    if (art.scanned && art.rows.isEmpty()) item { Text("No games found in the card's Roms folder.", style = MaterialTheme.typography.titleMedium) }
                    if (art.rows.isNotEmpty()) {
                        item {
                            val on = art.rows.filter { it.folder !in art.off }
                            val games = on.sumOf { it.games }
                            val known = on.sumOf { it.found[ArtType.COVER] ?: 0 }
                            Text("$games games · box art found for $known" + if (games > 0) " (${known * 100 / games} %)" else "", style = MaterialTheme.typography.titleMedium, color = status.ok)
                        }
                        if (art.scanned && art.fronts.isNotEmpty()) {
                            item { Text("Connect your front ends", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
                            item { Text("Pictures are in ${art.dest}", style = MaterialTheme.typography.bodySmall, color = quiet) }
                            if (art.rows.none { r -> r.have.values.any { it > 0 } }) item { Text("Get some pictures first, then connect.", style = MaterialTheme.typography.bodySmall, color = status.warn) }
                            items(art.fronts, key = { "front-" + it.pkg }) { f ->
                                InfoRow(f.name, if (!f.installed) "Not on this handheld. Install it first, then come back here" else f.result.ifEmpty { f.how }) {
                                    if (!f.installed) GoldTextButton(onClick = { viewModel.setTab(AppTab.APPS) }) { Text("Install") }
                                    else if (f.byHand) GoldTextButton(onClick = { openApp(context, f.pkg) }) { Text("Open") }
                                    else Switch(checked = f.pkg in art.frontsOn, onCheckedChange = { viewModel.setArtFront(f.pkg, it) }, enabled = !busy)
                                }
                            }
                            if (art.fronts.any { !it.byHand }) item {
                                GoldOutlinedButton(onClick = { viewModel.connectArt() }, enabled = !busy && art.rows.any { r -> r.have.values.any { it > 0 } } && art.fronts.any { it.installed && !it.byHand && it.pkg in art.frontsOn }) {
                                    Text(if (art.connecting) state.runningLabel.ifEmpty { "Connecting" } else "Connect")
                                }
                            }
                        }
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ArtType.entries.forEach { t -> GoldChip(selected = t in art.types, onClick = { viewModel.setArtType(t, t !in art.types) }, enabled = !busy, label = { Text(t.label) }) }
                            }
                        }
                        item {
                            InfoRow("Smaller box art", if (art.small) "Loads faster and saves space: at most 800 pixels" else "Off: full size, as it comes") {
                                Switch(checked = art.small, onCheckedChange = { viewModel.setArtSmall(it) }, enabled = !busy)
                            }
                        }
                        if (art.scanned) item {
                            val full = art.onCard() > art.free && art.free > 0
                            Text("${art.toGet()} pictures to get: about ${size(art.download())} to download, ${size(art.onCard())} on the card (${size(art.free)} free)" +
                                (if (full) ". That may not fit: untick some" else "") + (if (art.metered) ". This connection may cost by the megabyte" else ""),
                                style = MaterialTheme.typography.bodyMedium, color = if (full || art.metered) status.warn else MaterialTheme.colorScheme.onSurface)
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Systems", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
                                GoldTextButton(onClick = { viewModel.setArtAll(true) }, enabled = !busy) { Text("All") }
                                GoldTextButton(onClick = { viewModel.setArtAll(false) }, enabled = !busy) { Text("None") }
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
                                    Text("${r.games} games · " + ArtType.entries.filter { it in art.types }.joinToString(" · ") { t ->
                                        "${t.label.lowercase()} ${r.found[t] ?: 0}" + ((r.have[t] ?: 0).takeIf { it > 0 }?.let { " ($it here)" } ?: "") }, style = MaterialTheme.typography.bodySmall, color = quiet)
                                }
                            }
                        }
                        if (art.uncovered.isNotEmpty()) item {
                            Text("No pictures in this collection for: ${art.uncovered.joinToString()}", style = MaterialTheme.typography.bodySmall, color = quiet)
                        }
                        item { Text("Pictures: libretro-thumbnails on GitHub. Arcade names: libretro-database (CC BY-SA 4.0). RGF Setup stores no pictures itself.", style = MaterialTheme.typography.bodySmall, color = quiet) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (art.running) GoldOutlinedButton(onClick = { viewModel.stopRun() }, enabled = !state.stopping) { Text(if (state.stopping) "Stopping" else "Stop") }
                else {
                    GoldButton(onClick = { viewModel.startArt() }, enabled = art.scanned && !busy && art.toGet() > 0) { Text(if (art.scanned && art.toGet() == 0 && art.rows.isNotEmpty()) "All there" else "Get ${art.toGet()} pictures") }
                    GoldOutlinedButton(onClick = { viewModel.scanArt() }, enabled = !busy) { Text("Look again") }
                }
            }
        }
    }
}
