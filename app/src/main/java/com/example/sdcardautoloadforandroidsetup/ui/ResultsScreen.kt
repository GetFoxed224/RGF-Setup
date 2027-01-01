package com.example.sdcardautoloadforandroidsetup.ui

import com.example.sdcardautoloadforandroidsetup.R
import androidx.compose.ui.res.stringResource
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
    var reportOpen by remember { mutableStateOf(false) }
    if (reportOpen) ReportChooser(onDismiss = { reportOpen = false }) { onDiscord ->
        reportOpen = false
        reportProblem(context, viewModel, groups.failed.map { it.app }.distinct(), onDiscord)
    }
    val stopped = state.runStopped.isNotEmpty()
    val todo = state.todo
    val toDo = todo.size + if (state.rescanNote) 1 else 0
    val sets = (groups.checked + groups.unchecked).map { it.pkg.ifEmpty { it.app } }.distinct().size // apps, not rows
    val first = remember { FocusRequester() }
    BackHandler { viewModel.openResults(false) }
    LaunchedEffect(Unit) { try { first.requestFocus() } catch (_: Exception) {} }

    Box(Modifier.fillMaxSize()) {
        NightSky(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            LazyColumn(Modifier.weight(1f).contentColumn(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Owner, 27 Nov: a paid emulator Set Up installed from the owner's APKs: "Use RGF's recommended settings?"
                if (state.paidAsk.isNotEmpty()) item {
                    InfoRow(stringResource(R.string.ui_use_rgf_s_recommended_settings), "Retro Game Corps' settings for " + state.paidAsk.joinToString { viewModel.paidName(it) } +
                        ". Saves, RetroAchievements and your licence stay as they are (game folders are only added to).") {
                        GoldTextButton(onClick = { viewModel.applyPaidDefaults(state.paidAsk) }) { Text(stringResource(R.string.ui_yes_update_them)) }
                        GoldTextButton(onClick = { viewModel.dismissPaidAsk() }) { Text(stringResource(R.string.ui_no_keep_theirs)) }
                    }
                }
                if (state.paidMessage.isNotEmpty()) item { Text(tr(state.paidMessage), style = MaterialTheme.typography.bodySmall) }
                // Owner: the Ko-fi line and Patreon first, where they are seen without scrolling.
                // 23 Dec (owner): one support card, after every run (failures too).
                item { SupportCard() } // owner 23 Dec: soft fill here too (solid was too glaring)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (stopped) Text(stringResource(R.string.ui_stopped_part_way), style = MaterialTheme.typography.headlineMedium, color = status.warn, modifier = Modifier.semantics { heading() })
                            else {
                                Text(stringResource(R.string.ui_you_re_ready), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                                Text(stringResource(R.string.ui_play_on), style = MaterialTheme.typography.headlineMedium, color = status.ok)
                            }
                        }
                        val time = if (state.runSeconds >= 60) "${state.runSeconds / 60} min" else "${state.runSeconds} s"
                        Text(tr(listOfNotNull("$sets set up", groups.installedOnly.size.takeIf { it > 0 }?.let { "$it installed only" }, groups.failed.size.takeIf { it > 0 }?.let { "$it to look at" }, toDo.takeIf { it > 0 }?.let { "$it to do by hand" },
                            time, state.resultsTime).joinToString(" · ")), style = MaterialTheme.typography.titleMedium,
                            color = if (groups.failed.isEmpty()) MaterialTheme.colorScheme.onSurface else status.warn)
                        if (stopped) Text(stringResource(R.string.ui_why_x, tr(state.runStopped)), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (stopped && state.interrupted) item {
                    InfoRow(stringResource(R.string.ui_continue_this_run), if (state.canRun) stringResource(R.string.ui_it_does_what_is_left_finished)
                        else stringResource(R.string.ui_first_check_the_connection_on_the)) {
                        if (state.canRun) GoldTextButton(onClick = { viewModel.continueRun() }) { Text(stringResource(R.string.ui_continue)) }
                        else GoldTextButton(onClick = { viewModel.openResults(false); viewModel.setAdvanced(false); viewModel.wizardGo(1) }) { Text(stringResource(R.string.ui_open_access_page)) }
                    }
                }
                if (groups.failed.isNotEmpty()) {
                    item { GroupTitle(if (groups.failed.all { it.text.startsWith("Not finished") }) stringResource(R.string.ui_not_finished) else if (stopped) stringResource(R.string.ui_failed_or_not_finished) else stringResource(R.string.ui_didn_t_work), groups.failed.size) }
                    items(groups.failed) { r -> ResultRow(r, "Check", bad,
                        onRetry = if (!state.isRunning && r.pkg.isNotBlank() && r.pkg != ACCESSIBILITY_PAGE) { { viewModel.retryApp(r.pkg) } } else null) }
                    // Fix 16C: where to get help, right above the buttons' Export log.
                    item { Text(stringResource(R.string.ui_send_the_diagnostics_if_you_d), style = MaterialTheme.typography.bodyMedium) }
                }
                if (toDo > 0) {
                    item { GroupTitle(stringResource(R.string.ui_to_do_by_hand), toDo) }
                    if (state.rescanNote) item {
                        InfoRow(stringResource(R.string.ui_rescan_your_games_folders), stringResource(R.string.ui_cannoli_now_uses_the_card_s), readable = true) { GoldTag(stringResource(R.string.ui_to_do), container = Color.Transparent, content = status.warn) }
                    }
                    items(todo) { ResultRow(DoneRow(it.app, it.pkg, it.text), "To do", status.warn) }
                }
                if (groups.unchecked.isNotEmpty()) item { Fold(stringResource(R.string.ui_set_up_but_it_can_t), groups.unchecked, stringResource(R.string.ui_try_it), status.warn) }
                if (groups.installedOnly.isNotEmpty()) item { Fold(stringResource(R.string.ui_installed_only_set_these_up_yourself), groups.installedOnly, stringResource(R.string.ui_to_do), status.warn) }
                if (groups.checked.isNotEmpty()) item { Fold(stringResource(R.string.ui_set_up_and_checked), groups.checked, stringResource(R.string.ui_checked), status.ok) }
                if (groups.leftAlone.isNotEmpty()) item { Fold(stringResource(R.string.ui_left_alone), groups.leftAlone, stringResource(R.string.ui_not_changed), quiet) }
                if (groups.skipped.isNotEmpty()) item { Fold(stringResource(R.string.ui_skipped), groups.skipped, stringResource(R.string.ui_skipped), quiet) }
                item {
                    InfoRow(stringResource(R.string.ui_get_game_artwork), stringResource(R.string.ui_box_art_and_screenshots_for_your)) {
                        GoldTextButton(onClick = { viewModel.setTab(AppTab.ARTWORK) }) { Text(stringResource(R.string.ui_open)) }
                    }
                }
                item {
                    InfoRow(stringResource(R.string.ui_save_this_setup), stringResource(R.string.ui_copies_it_to_the_card_so)) {
                        GoldTextButton(onClick = { viewModel.captureSettings() }) { Text(stringResource(R.string.ui_save)) }
                    }
                }
                item { ContactLine() }
                item { Text(stringResource(R.string.ui_the_log_has_this_handheld_s),
                    style = MaterialTheme.typography.bodySmall, color = quiet) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldButton(onClick = { reportOpen = true }, modifier = Modifier.focusRequester(first)) { Text(stringResource(R.string.ui_report_problem)) }
                GoldOutlinedButton(onClick = { shareLog(context, viewModel) }) { Text(stringResource(R.string.ui_export_diagnostics)) }
                GoldOutlinedButton(onClick = { viewModel.openLog(true) }) { Text(stringResource(R.string.ui_see_log)) }
                Spacer(Modifier.weight(1f))
                GoldOutlinedButton(onClick = { viewModel.openResults(false) }) { Text(stringResource(R.string.ui_done)) }
            }
        }
    }
}

@Composable
private fun GroupTitle(title: String, count: Int) {
    Text("${tr(title)} ($count)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@Composable
private fun ResultRow(r: DoneRow, tag: String, color: Color, onRetry: (() -> Unit)? = null) {
    val context = LocalContext.current
    val canOpen = remember(r.pkg) { r.pkg == ACCESSIBILITY_PAGE || r.pkg.isNotEmpty() && context.packageManager.getLaunchIntentForPackage(r.pkg) != null }
    val places = com.example.sdcardautoloadforandroidsetup.data.FolderWords.inText(r.text, stringResource(R.string.rt_internal_storage), stringResource(R.string.ui_sd_card))
    InfoRow(r.app, places, readable = !canOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoldTag(tr(tag), container = Color.Transparent, content = color)
            if (canOpen) GoldTextButton(onClick = {
                if (r.pkg == ACCESSIBILITY_PAGE) try { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
                else openApp(context, r.pkg)
            }) { Text(stringResource(R.string.ui_open)) }
            if (onRetry != null) GoldTextButton(onClick = onRetry) { Text(stringResource(R.string.ui_try_again)) }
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
            Text("${tr(title)} (${rows.size})", style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.weight(1f))
            com.example.sdcardautoloadforandroidsetup.ui.theme.ButtonLook(if (open) stringResource(R.string.ui_hide) else stringResource(R.string.ui_show))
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
        if (runs.isEmpty()) item { Text(stringResource(R.string.ui_no_runs_yet_each_set_up, rules.KEEP), style = MaterialTheme.typography.bodyMedium, color = quiet) }
        runs.forEachIndexed { i, r ->
            item {
                Column(Modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceContainer, shadow = 0.dp, line = 2.dp).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${r.time} · ${tr(r.title)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    Text(tr(rules.summary(r.results, r.todo.size, r.seconds, r.stopped)), style = MaterialTheme.typography.bodySmall,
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
                Fold(stringResource(R.string.ui_apps_set_up_on_x, r.time), apps.map { DoneRow(it.app, it.pkg, it.note.ifBlank { it.part }) }, stringResource(R.string.ui_set_up), status.ok)
            }
        }
    }
}

/** The setup log, newest lines at the bottom, where it opens. Not during a run: Set Up needs the progress page then. */
@Composable
fun LogScreen(state: DashboardUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    var lines by remember { mutableStateOf<List<String>?>(null) }
    val spoken = tr("Log, ${lines?.size ?: 0} lines")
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
        Text(stringResource(R.string.ui_log), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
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
                .semantics { contentDescription = spoken }
                .background(LogBackground, MaterialTheme.shapes.medium).padding(12.dp)
        ) {
            val shown = lines.orEmpty()
            if (shown.isEmpty()) item { Text(stringResource(R.string.ui_nothing_yet), color = LogMuted, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall) }
            items(shown) { l ->
                Text(l, color = if (l.contains(" ERROR ")) LogError else LogText, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall)
            }
        }
      }
      Column(half, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.ui_past_runs), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
        PastRuns(past, Modifier.weight(1f).fillMaxWidth())
      }
       }
      }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton(onClick = { shareLog(context, viewModel) }) { Text(stringResource(R.string.ui_export_diagnostics)) }
            Spacer(Modifier.weight(1f))
            GoldOutlinedButton(onClick = { viewModel.openLog(false) }) { Text(stringResource(R.string.ui_back)) }
        }
    }
}

/** 23 Dec (owner): how to send a problem report. Both ways save the diagnostics file to Download first. */
@Composable
private fun ReportChooser(onDismiss: () -> Unit, onPick: (onDiscord: Boolean) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_report_problem)) },
        text = { Text(stringResource(R.string.ui_report_how)) },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldButton(onClick = { onPick(false) }) { Text(stringResource(R.string.ui_report_github)) }
                GoldOutlinedButton(onClick = { onPick(true) }) { Text(stringResource(R.string.ui_report_discord)) }
                GoldOutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.ui_back)) }
            }
        },
    )
}
