package com.example.sdcardautoloadforandroidsetup.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldOutlinedButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTag
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldenTheme
import com.example.sdcardautoloadforandroidsetup.ui.theme.JetBrainsMono
import com.example.sdcardautoloadforandroidsetup.ui.theme.LogBackground
import com.example.sdcardautoloadforandroidsetup.ui.theme.LogError
import com.example.sdcardautoloadforandroidsetup.ui.theme.LogMuted
import com.example.sdcardautoloadforandroidsetup.ui.theme.LogText
import com.example.sdcardautoloadforandroidsetup.ui.theme.NightSky
import com.example.sdcardautoloadforandroidsetup.ui.theme.contentColumn
import com.example.sdcardautoloadforandroidsetup.ui.theme.focusRing
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * What the last run did, on a page of its own: what needs looking at first, the rest folded away, and Export log
 * always on screen. Opened by itself when a run ends and from "Results" on the wizard and Advanced.
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsScreen(state: DashboardUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val status = GoldenTheme.status
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val bad = MaterialTheme.colorScheme.error
    val groups = remember(state.results, state.resultSteps, state.apps) { DoneGroups(state) }
    val stopped = state.runStopped.isNotEmpty()
    val todo = state.todo
    val toDo = todo.size + if (state.rescanNote) 1 else 0
    val sets = groups.checked.size + groups.unchecked.size
    val first = remember { FocusRequester() }
    BackHandler { viewModel.openResults(false) }
    LaunchedEffect(Unit) { try { first.requestFocus() } catch (_: Exception) {} }

    Box(Modifier.fillMaxSize()) {
        NightSky(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            LazyColumn(Modifier.weight(1f).contentColumn(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Owner, 27 Nov: a paid emulator Set Up installed from the owner's APKs: "Update to default settings?"
                if (state.paidAsk.isNotEmpty()) item {
                    InfoRow("Update to default settings?", "Retro Game Corps' settings for " + state.paidAsk.joinToString { viewModel.paidName(it) } +
                        ". Saves, RetroAchievements and your licence stay as they are (game folders are only added to).") {
                        GoldTextButton(onClick = { viewModel.applyPaidDefaults(state.paidAsk) }) { Text("Yes") }
                        GoldTextButton(onClick = { viewModel.dismissPaidAsk() }) { Text("No") }
                    }
                }
                if (state.paidMessage.isNotEmpty()) item { Text(state.paidMessage, style = MaterialTheme.typography.bodySmall) }
                // Owner: the Ko-fi line and Patreon first, where they are seen without scrolling.
                item {
                    FlowRow(verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                        SupportLine("Free to use.")
                        PatreonLink()
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (stopped) Text("Stopped part-way", style = MaterialTheme.typography.headlineMedium, color = status.warn, modifier = Modifier.semantics { heading() })
                            else {
                                Text("You're ready.", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                                Text("Play on!", style = MaterialTheme.typography.headlineMedium, color = status.ok)
                            }
                        }
                        val time = if (state.runSeconds >= 60) "${state.runSeconds / 60} min" else "${state.runSeconds} s"
                        Text(listOfNotNull("$sets set up", groups.installedOnly.size.takeIf { it > 0 }?.let { "$it installed only" }, groups.failed.size.takeIf { it > 0 }?.let { "$it to look at" }, toDo.takeIf { it > 0 }?.let { "$it to do by hand" },
                            time, state.resultsTime).joinToString(" · "), style = MaterialTheme.typography.titleMedium,
                            color = if (groups.failed.isEmpty()) MaterialTheme.colorScheme.onSurface else status.warn)
                        if (stopped) Text("Why: ${state.runStopped}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (stopped && state.interrupted) item {
                    InfoRow("Continue this run", if (state.canRun) "It does what is left. Finished parts are skipped."
                        else "First check the connection on the Access page, then come back here.") {
                        if (state.canRun) GoldTextButton(onClick = { viewModel.continueRun() }) { Text("Continue") }
                        else GoldTextButton(onClick = { viewModel.openResults(false); viewModel.setAdvanced(false); viewModel.wizardGo(1) }) { Text("Access") }
                    }
                }
                if (groups.failed.isNotEmpty()) {
                    item { GroupTitle(if (groups.failed.all { it.text.startsWith("Not finished") }) "Not finished" else if (stopped) "Failed or not finished" else "Didn't work", groups.failed.size) }
                    items(groups.failed) { r -> ResultRow(r, "Check", bad,
                        onRetry = if (!state.isRunning && r.pkg.isNotBlank() && r.pkg != ACCESSIBILITY_PAGE) { { viewModel.retryApp(r.pkg) } } else null) }
                    // Fix 16C: where to get help, right above the buttons' Export log.
                    item { Text("Send the diagnostics if you'd like help: press Export diagnostics below.", style = MaterialTheme.typography.bodyMedium) }
                }
                if (toDo > 0) {
                    item { GroupTitle("To do by hand", toDo) }
                    if (state.rescanNote) item {
                        InfoRow("Rescan your games folders", "Cannoli now uses the card's Roms folder and may have moved loose multi-disc and .cue games into subfolders. " +
                            "In front ends and emulators you had already set up, rescan or refresh the games list.", readable = true) { GoldTag("To do", container = Color.Transparent, content = status.warn) }
                    }
                    items(todo) { ResultRow(DoneRow(it.app, it.pkg, it.text), "To do", status.warn) }
                }
                if (groups.unchecked.isNotEmpty()) item { Fold("Set up, but it can't be checked: try these", groups.unchecked, "Try it", status.warn) }
                if (groups.installedOnly.isNotEmpty()) item { Fold("Installed only: set these up yourself", groups.installedOnly, "To do", status.warn) }
                if (groups.checked.isNotEmpty()) item { Fold("Set up and checked", groups.checked, "Checked", status.ok) }
                if (groups.leftAlone.isNotEmpty()) item { Fold("Left alone", groups.leftAlone, "Not changed", quiet) }
                if (groups.skipped.isNotEmpty()) item { Fold("Skipped", groups.skipped, "Skipped", quiet) }
                item {
                    InfoRow("Get game artwork", "Box art and screenshots for your games, for ES-DE and the front ends that read its folder. No login") {
                        GoldTextButton(onClick = { viewModel.setTab(AppTab.ARTWORK) }) { Text("Open") }
                    }
                }
                item {
                    InfoRow("Save this setup", "Copies it to the card so the next handheld can Restore it") {
                        GoldTextButton(onClick = { viewModel.captureSettings() }) { Text("Save") }
                    }
                }
                item { ContactLine() }
                item { Text("The log has this handheld's details and what Set Up did. It names the BIOS, keys and firmware files found, and may show game names where a step stopped. No passwords.",
                    style = MaterialTheme.typography.bodySmall, color = quiet) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldButton(onClick = { shareLog(context, viewModel) }, modifier = Modifier.focusRequester(first)) { Text("Export diagnostics") }
                GoldOutlinedButton(onClick = { viewModel.openLog(true) }) { Text("See log") }
                Spacer(Modifier.weight(1f))
                GoldOutlinedButton(onClick = { viewModel.openResults(false) }) { Text("Done") }
            }
        }
    }
}

@Composable
private fun GroupTitle(title: String, count: Int) {
    Text("$title ($count)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@Composable
private fun ResultRow(r: DoneRow, tag: String, color: Color, onRetry: (() -> Unit)? = null) {
    val context = LocalContext.current
    val canOpen = remember(r.pkg) { r.pkg == ACCESSIBILITY_PAGE || r.pkg.isNotEmpty() && context.packageManager.getLaunchIntentForPackage(r.pkg) != null }
    InfoRow(r.app, r.text, readable = !canOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoldTag(tag, container = Color.Transparent, content = color)
            if (canOpen) GoldTextButton(onClick = {
                if (r.pkg == ACCESSIBILITY_PAGE) try { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
                else openApp(context, r.pkg)
            }) { Text("Open") }
            if (onRetry != null) GoldTextButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

/** A group that shows only its count until it is pressed. */
@Composable
private fun Fold(title: String, rows: List<DoneRow>, tag: String, color: Color) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().focusRing().ink(MaterialTheme.colorScheme.surfaceContainer, shadow = 0.dp, line = 2.dp)
                .clickable(role = Role.Button) { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$title (${rows.size})", style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.weight(1f))
            Text(if (open) "Hide" else "Show", style = MaterialTheme.typography.labelLarge)
        }
        if (open) rows.forEach { ResultRow(it, tag, color) }
    }
}

/**
 * 1.0.0 (owner, 1 Dec): the last [com.example.sdcardautoloadforandroidsetup.data.RunHistoryRules.KEEP] runs, newest first. Each shows
 * what it was (full setup or the apps it was for), what didn't work, what to do by hand, and the apps it set up, each with Open.
 */
@Composable
private fun PastRuns(runs: List<MainViewModel.PastRun>?, modifier: Modifier) {
    val status = GoldenTheme.status
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val rules = com.example.sdcardautoloadforandroidsetup.data.RunHistoryRules
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (runs == null) return@LazyColumn
        if (runs.isEmpty()) item { Text("No runs yet. Each Set Up is listed here when it ends (the last ${rules.KEEP}).", style = MaterialTheme.typography.bodyMedium, color = quiet) }
        runs.forEachIndexed { i, r ->
            item {
                Column(Modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceContainer, shadow = 0.dp, line = 2.dp).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${r.time} · ${r.title}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    Text(rules.summary(r.results, r.todo.size, r.seconds, r.stopped), style = MaterialTheme.typography.bodySmall,
                        color = if (rules.failed(r.results).isEmpty() && r.stopped.isBlank()) quiet else status.warn)
                }
            }
            val failed = rules.failed(r.results)
            if (failed.isNotEmpty()) items(failed) { f ->
                ResultRow(DoneRow(f.app, f.pkg, f.note.ifBlank { f.part }), "Check", MaterialTheme.colorScheme.error)
            }
            if (r.todo.isNotEmpty()) items(r.todo) { t ->
                ResultRow(DoneRow(t.app, t.pkg, t.text), "To do", status.warn)
            }
            val apps = rules.apps(r.results)
            if (apps.isNotEmpty()) item {
                Fold("Apps set up on ${r.time}", apps.map { DoneRow(it.app, it.pkg, it.note.ifBlank { it.part }) }, "Set up", status.ok)
            }
        }
    }
}

/** The setup log, newest lines at the bottom, where it opens. Not during a run: Set Up needs the progress page then. */
@Composable
fun LogScreen(state: DashboardUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    var lines by remember { mutableStateOf<List<String>?>(null) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 200.dp.toPx() }
    val first = remember { FocusRequester() }
    BackHandler { viewModel.openLog(false) }
    LaunchedEffect(state.logs.size) {
        val read = withContext(Dispatchers.IO) { viewModel.logTail() }
        val opening = lines == null
        lines = read
        if (opening && read.isNotEmpty()) { list.scrollToItem(read.size - 1); try { first.requestFocus() } catch (_: Exception) {} }
    }
    // 1.0.0 (owner, 1 Dec): the log on one half, the last runs (what they set up, what didn't work, what to do by hand) on the other.
    var past by remember { mutableStateOf<List<MainViewModel.PastRun>?>(null) }
    LaunchedEffect(state.resultsTime) { past = withContext(Dispatchers.IO) { viewModel.runHistory() } }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
       val wide = maxWidth >= 600.dp
       @Composable fun Halves(content: @Composable (Modifier) -> Unit) =
           if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { content(Modifier.weight(1f).fillMaxSize()) }
           else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content(Modifier.weight(1f).fillMaxWidth()) }
       Halves { half ->
      Column(half, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Log", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth()
                // Controller: up and down scroll the log; at either end the press moves on to the buttons.
                .onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (e.key) {
                        Key.DirectionDown -> if (list.canScrollForward) { scope.launch { list.animateScrollBy(step) }; true } else false
                        Key.DirectionUp -> if (list.canScrollBackward) { scope.launch { list.animateScrollBy(-step) }; true } else false
                        else -> false
                    }
                }
                .focusRequester(first).focusRing(shape = MaterialTheme.shapes.medium).focusable()
                .semantics { contentDescription = "Log, ${lines?.size ?: 0} lines" }
                .background(LogBackground, MaterialTheme.shapes.medium).padding(12.dp)
        ) {
            val shown = lines.orEmpty()
            if (shown.isEmpty()) item { Text("Nothing yet.", color = LogMuted, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall) }
            items(shown) { l ->
                Text(l, color = if (l.contains(" ERROR ")) LogError else LogText, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall)
            }
        }
      }
      Column(half, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Past runs", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        PastRuns(past, Modifier.weight(1f).fillMaxWidth())
      }
       }
      }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton(onClick = { shareLog(context, viewModel) }) { Text("Export diagnostics") }
            Spacer(Modifier.weight(1f))
            GoldOutlinedButton(onClick = { viewModel.openLog(false) }) { Text("Back") }
        }
    }
}
