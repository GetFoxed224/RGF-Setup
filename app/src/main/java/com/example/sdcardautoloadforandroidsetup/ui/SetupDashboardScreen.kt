package com.example.sdcardautoloadforandroidsetup.ui

import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.sdcardautoloadforandroidsetup.R
import com.example.sdcardautoloadforandroidsetup.data.ShizukuShell
import com.example.sdcardautoloadforandroidsetup.model.AppRowState
import com.example.sdcardautoloadforandroidsetup.model.BiosStatus
import com.example.sdcardautoloadforandroidsetup.model.ShizukuState
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldChip
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldIconButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldOutlinedButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTag
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldenTheme
import com.example.sdcardautoloadforandroidsetup.ui.theme.JetBrainsMono
import com.example.sdcardautoloadforandroidsetup.ui.theme.contentColumn
import com.example.sdcardautoloadforandroidsetup.ui.theme.readableRow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SetupDashboardScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    // Keep the screen on while Set Up or Capture runs, so the handheld doesn't sleep mid-run.
    androidx.compose.ui.platform.LocalView.current.keepScreenOn = state.isRunning
    val context = LocalContext.current
    val ok = GoldenTheme.status.ok
    val warn = GoldenTheme.status.warn
    val legacyStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshStorageAndPermissions() }

    var pendingFirmwareKey by rememberSaveable { mutableStateOf<String?>(null) }
    val firmwarePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingFirmwareKey?.let { viewModel.setFirmwareFile(it, uri) }
        pendingFirmwareKey = null
    }

    val retroArchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        viewModel.setRetroArchFolder(uri)
    }
    // Set Up asks for RetroArch's folder during a run (the tap helper picks it in the picker).
    // Only for a request made while this screen is up: the count stays above 0 after a run.
    var asked by rememberSaveable { mutableStateOf(state.requestRetroArchFolder) }
    androidx.compose.runtime.LaunchedEffect(state.requestRetroArchFolder) {
        if (state.requestRetroArchFolder > asked) { asked = state.requestRetroArchFolder; try { retroArchPicker.launch(state.retroArchStart?.let { android.net.Uri.parse(it) }) } catch (_: Exception) {} }
    }
    // The button presser sends Back during a run; one that lands here must not close Golden Card.
    BackHandler(enabled = state.isRunning) {}

    if (state.pickerOpen) {
        AppPickerScreen(state, viewModel)
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ui_rgf_setup), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    if (state.hasResults) GoldOutlinedButton(onClick = { viewModel.openResults(true) }, modifier = Modifier.padding(end = 8.dp)) { Text(stringResource(R.string.ui_results)) }
                    GoldOutlinedButton(onClick = { viewModel.openLog(true) }, enabled = !state.isRunning, modifier = Modifier.padding(end = 8.dp)) { Text(stringResource(R.string.ui_log)) }
                    GoldOutlinedButton(onClick = { viewModel.setAdvanced(false) }, enabled = !state.isRunning, modifier = Modifier.padding(end = 8.dp)) { Text(stringResource(R.string.ui_wizard)) }
                    GoldIconButton(onClick = { viewModel.refreshStorageAndPermissions() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.ui_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).contentColumn(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Section(stringResource(R.string.ui_storage)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.volumes.forEach { v ->
                            GoldChip(
                                selected = v.path.absolutePath == state.selectedVolume?.path?.absolutePath,
                                onClick = { viewModel.selectVolume(v) },
                                label = { Text("${tr(v.label)} · ${tr(v.formattedFreeSpace)}") }
                            )
                        }
                    }
                    state.selectedVolume?.let {
                        Text(plainFolder(it.path.absolutePath), style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        tr("Handheld profile: ${state.deviceProfile}") +
                            if (state.manifestSource.isNotEmpty()) stringResource(R.string.ui_instructions_from_x, tr(state.manifestSource)) else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                Section(stringResource(R.string.ui_access)) {
                    // Set Up can run commands through Wireless debugging instead of Shizuku.
                    // Test 75i: which route is in use is told truthfully: a Wireless debugging that switched off is rechecked live (a thread), and the Retroid / AYN root service has its own row.
                    androidx.compose.runtime.LaunchedEffect(Unit) { kotlin.concurrent.thread(isDaemon = true) { try { if (com.example.sdcardautoloadforandroidsetup.data.AdbWireless.supported && !com.example.sdcardautoloadforandroidsetup.data.AdbWireless.recheck()) viewModel.refreshStorageAndPermissions() } catch (_: Exception) {} } }
                    val viaPS = state.shizukuReady && ShizukuShell.viaPServer
                    val viaAdb = state.shizukuReady && !viaPS && ShizukuShell.shizukuState() != ShizukuState.READY && com.example.sdcardautoloadforandroidsetup.data.AdbWireless.isConnected
                    AccessRow(
                        title = "All files access",
                        ok = state.hasAllFilesAccess,
                        detail = "Lets the app read the SD card and write to shared folders",
                        actionLabel = "Allow",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) openAllFilesSettings(context)
                            else legacyStorageLauncher.launch(
                                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            )
                        }
                    )
                    if (viaPS) AccessRow(
                        title = "Retroid / AYN root service (Recommended)",
                        ok = true,
                        detail = "Connected: this handheld's own firmware lets RGF Setup install apps and write settings. Nothing to pair",
                        actionLabel = "Connected",
                        onAction = {}
                    )
                    AccessRow(
                        title = "Install apps",
                        ok = state.hasInstallPackagesAccess,
                        detail = when {
                            viaPS -> "Not needed while the Retroid / AYN root service is connected"
                            viaAdb -> "Not needed while Wireless debugging is connected"
                            state.shizukuReady -> "Not needed while Shizuku is running"
                            else -> "Needed to install APKs without Wireless debugging or Shizuku"
                        },
                        actionLabel = "Allow",
                        onAction = { openInstallSettings(context) }
                    )
                    AccessRow(
                        title = "Tap helper",
                        ok = state.tapHelperOn || state.tapHelperAuto,
                        detail = if (state.tapHelperOn) "On: presses Allow, setup and auto-map buttons in emulators during Set Up"
                            else "Optional: lets Set Up press buttons in emulators for you (controller auto-map and more). Turn on RGF Setup tap helper in Accessibility. Greyed out? Settings > Apps > this app > ⋮ menu > Allow restricted settings, then try again",
                        actionLabel = "Turn on",
                        onAction = {
                            try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
                        }
                    )
                    AccessRow(
                        title = "Shizuku",
                        ok = state.shizukuReady,
                        detail = when (state.shizukuState) {
                            ShizukuState.READY -> if (viaPS) "Not needed: the Retroid / AYN root service is connected" else if (viaAdb) "Not needed: Wireless debugging is connected" else "Running: silent installs and Android/data access on"
                            ShizukuState.NEEDS_PERMISSION -> "Running, but this app needs permission"
                            ShizukuState.NOT_RUNNING -> "Not running. Start it in the Shizuku app (needed after every reboot)"
                        },
                        actionLabel = if (state.shizukuState == ShizukuState.NEEDS_PERMISSION) "Allow" else "Open Shizuku",
                        onAction = {
                            if (state.shizukuState == ShizukuState.NEEDS_PERMISSION) viewModel.requestShizukuPermission()
                            else openShizuku(context)
                        }
                    )
                }
            }

            item {
                Section("RetroAchievements") {
                    var raUser by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
                    var raPass by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                    androidx.compose.runtime.LaunchedEffect(state.raUser) { if (state.raUser != null) raPass = "" }
                    if (state.raUser != null) {
                        Text(stringResource(R.string.ui_signed_in_as_x_set_up_2, state.raUser.orEmpty()),
                            style = MaterialTheme.typography.bodySmall)
                        GoldTextButton(onClick = { viewModel.raSignOut() }) { Text(stringResource(R.string.ui_sign_out)) }
                    } else {
                        Text(stringResource(R.string.ui_sign_in_once_here_and_set_2),
                            style = MaterialTheme.typography.bodySmall)
                        androidx.compose.material3.OutlinedTextField(value = raUser, onValueChange = { raUser = it },
                            label = { Text(stringResource(R.string.ui_username)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        androidx.compose.material3.OutlinedTextField(value = raPass, onValueChange = { raPass = it },
                            label = { Text(stringResource(R.string.ui_password)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, autoCorrectEnabled = false))
                        GoldButton(onClick = { viewModel.raSignIn(raUser, raPass) },
                            enabled = !state.raBusy) { Text(stringResource(R.string.ui_sign_in)) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GoldChip(selected = !state.raHardcore, onClick = { viewModel.raSetHardcore(false) },
                            label = { Text(stringResource(R.string.ui_softcore_save_states_work)) })
                        GoldChip(selected = state.raHardcore, onClick = { viewModel.raSetHardcore(true) },
                            label = { Text(stringResource(R.string.ui_hardcore_no_save_states)) })
                    }
                    if (state.raMessage.isNotEmpty()) Text(tr(state.raMessage), style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                val mediaPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
                ) { uri -> if (uri != null) viewModel.setMediaFolder(uri) }
                Section(stringResource(R.string.ui_scraped_media)) {
                    Text(stringResource(R.string.ui_one_artwork_folder_for_every_front),
                        style = MaterialTheme.typography.bodySmall)
                    Text(plainFolder(state.mediaFolder.ifEmpty { "ES-DE's artwork folder on the card (default)" }),
                        style = MaterialTheme.typography.bodyMedium, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    GoldTextButton(onClick = { mediaPicker.launch(null) }, enabled = !state.isRunning) { Text(stringResource(R.string.ui_choose_folder)) }
                }
            }

            item {
                Section(stringResource(R.string.ui_keys_and_firmware)) {
                    Text(
                        stringResource(R.string.ui_found_on_the_card_automatically_tap),
                        style = MaterialTheme.typography.bodySmall
                    )
                    com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder.LABELS.forEach { (key, label) ->
                        val path = state.firmware[key]
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            StatusIcon(
                                if (path != null) Icons.Filled.CheckCircle else Icons.Filled.RemoveCircleOutline,
                                if (path != null) ok else MaterialTheme.colorScheme.outline,
                                if (path != null) "Found" else "Not found"
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr(label), style = MaterialTheme.typography.titleSmall)
                                Text(path?.let { plainFolder(it) } ?: tr("Not found on the card"), style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            GoldTextButton(
                                onClick = { pendingFirmwareKey = key; firmwarePicker.launch(arrayOf("*/*")) },
                                enabled = !state.isRunning
                            ) { Text(stringResource(R.string.ui_choose)) }
                        }
                    }
                }
            }

            item {
                Section(stringResource(R.string.ui_run), highlight = true) {
                    if (state.interrupted && !state.isRunning) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            StatusIcon(Icons.Filled.Warning, warn, "Warning")
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.ui_set_up_was_stopped_part_way),
                                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)
                            )
                            GoldTextButton(onClick = { viewModel.continueRun() }) {
                                Text(stringResource(R.string.ui_continue))
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GoldChip(
                            selected = state.fromScratch,
                            onClick = { viewModel.setFromScratch(true) },
                            enabled = !state.isRunning,
                            label = { Text(stringResource(R.string.ui_set_up_from_scratch)) }
                        )
                        GoldChip(
                            selected = !state.fromScratch,
                            onClick = { viewModel.setFromScratch(false) },
                            enabled = !state.isRunning,
                            label = { Text(stringResource(R.string.ui_restore_a_saved_setup)) }
                        )
                        GoldChip(
                            selected = state.dpadOnly,
                            onClick = { viewModel.setDpadOnly(!state.dpadOnly) },
                            enabled = !state.isRunning,
                            label = { Text(stringResource(R.string.ui_no_analog_sticks_d_pad_only)) }
                        )
                    }
                    if (!state.fromScratch) {
                        // The setups Capture saved on this card: choose one, then Set Up installs its apps
                        // from the card and puts its settings back.
                        if (state.savedSetups.isEmpty()) {
                            Text(stringResource(R.string.ui_no_saved_setups_on_this_card),
                                style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(stringResource(R.string.ui_saved_setups_on_this_card), style = MaterialTheme.typography.bodyMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.savedSetups.forEach { name ->
                                    GoldChip(
                                        selected = name == state.restoreProfile,
                                        onClick = { viewModel.setRestoreProfile(name) },
                                        enabled = !state.isRunning,
                                        label = { Text(name.replace('_', ' ')) }
                                    )
                                }
                            }
                        }
                    }
                    if (state.fromScratch) {
                        // Its folder can't be picked before it is installed.
                        val retroArchThere = state.apps.any { it.packageName == com.example.sdcardautoloadforandroidsetup.data.RetroArchSetup.PACKAGE && it.isInstalled }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            StatusIcon(
                                if (state.retroArchAccess) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                if (state.retroArchAccess) ok else warn,
                                if (state.retroArchAccess) "Done" else "Needs action"
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.ui_retroarch_cores), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (state.retroArchAccess) stringResource(R.string.ui_set_up_installs_the_cores_for)
                                    else if (!retroArchThere) stringResource(R.string.ui_set_up_installs_retroarch_and_opens)
                                    else stringResource(R.string.ui_allow_once_in_the_picker_open),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!state.retroArchAccess && retroArchThere) GoldTextButton(onClick = { retroArchPicker.launch(null) }) { Text(stringResource(R.string.ui_allow)) }
                        }
                        FlowRow(
                            verticalArrangement = Arrangement.Center,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(stringResource(R.string.ui_saves_and_states), style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.align(Alignment.CenterVertically))
                            GoldChip(
                                selected = state.savesOnCard,
                                onClick = { viewModel.setSavesOnCard(true) },
                                enabled = !state.isRunning,
                                label = { Text(stringResource(R.string.ui_sd_card)) }
                            )
                            GoldChip(
                                selected = !state.savesOnCard,
                                onClick = { viewModel.setSavesOnCard(false) },
                                enabled = !state.isRunning,
                                label = { Text(stringResource(R.string.ui_internal)) }
                            )
                        }
                    }
                    Text(
                        if (state.fromScratch) stringResource(R.string.ui_pick_apps_from_the_emulation_pack)
                        else stringResource(R.string.ui_installs_the_apps_and_settings_saved),
                        style = MaterialTheme.typography.bodySmall
                    )
                    GoldButton(
                        onClick = { if (state.fromScratch) { viewModel.setPickerOnly(false); viewModel.openPicker() } else viewModel.startCascadeSetup() },
                        enabled = state.canRun,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    ) {
                        Text(if (state.fromScratch) stringResource(R.string.ui_choose_apps_and_set_up) else stringResource(R.string.ui_set_up_this_handheld),
                            style = MaterialTheme.typography.titleMedium)
                    }
                    GoldOutlinedButton(
                        onClick = { viewModel.captureSettings() },
                        enabled = !state.isRunning && state.selectedVolume != null && state.hasAllFilesAccess,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.ui_capture_apps_and_settings_from_this)) }
                    Text(
                        stringResource(R.string.ui_capture_saves_every_installed_app_and),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (state.isRunning) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        Text(tr(state.runningLabel), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (state.biosReport.isNotEmpty()) {
                item { Section(stringResource(R.string.ui_bios_on_the_card)) { state.biosReport.forEach { BiosRow(it, ok) } } }
            }

            if (state.apps.isNotEmpty()) {
                item {
                    val installed = state.apps.count { it.isInstalled }
                    Section(stringResource(R.string.ui_apps_x_of_x_installed, installed, state.apps.size)) {
                        state.apps.forEach { AppRow(it, ok) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 4.dp, height = 18.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )
    }
}

@Composable
private fun Section(title: String, highlight: Boolean = false, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun AccessRow(title: String, ok: Boolean, detail: String, actionLabel: String, onAction: () -> Unit) {
    val status = GoldenTheme.status
    // With nothing to press, the row itself takes focus so a controller can still reach and read it.
    val rowModifier = if (ok) Modifier.fillMaxWidth().readableRow() else Modifier.fillMaxWidth()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = rowModifier.padding(vertical = 2.dp)) {
        StatusIcon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            if (ok) status.ok else status.warn,
            if (ok) "Done" else "Needs action"
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleSmall)
            Text(tr(detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!ok) GoldTextButton(onClick = onAction) { Text(tr(actionLabel)) }
    }
}

@Composable
private fun BiosRow(b: BiosStatus, ok: Color) {
    val (icon, tint) = when {
        b.satisfied -> Icons.Filled.CheckCircle to ok
        b.required -> Icons.Filled.Error to MaterialTheme.colorScheme.error
        else -> Icons.Filled.RemoveCircleOutline to MaterialTheme.colorScheme.outline
    }
    val statusText = when {
        b.satisfied -> "Found"
        b.required -> "Missing"
        else -> "Not found"
    }
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().readableRow().padding(vertical = 2.dp)) {
        StatusIcon(icon, tint, statusText)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(b.name + if (!b.required) stringResource(R.string.ui_optional) else "", style = MaterialTheme.typography.titleSmall)
            if (b.found.isNotEmpty()) Text(stringResource(R.string.ui_found_x, b.found.joinToString()), style = MaterialTheme.typography.bodySmall)
            if (b.missing.isNotEmpty()) Text(stringResource(R.string.ui_missing_x, b.missing.joinToString()), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRow(a: AppRowState, ok: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().readableRow().padding(vertical = 2.dp)) {
        StatusIcon(
            if (a.isInstalled) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            if (a.isInstalled) ok else MaterialTheme.colorScheme.outline,
            if (a.isInstalled) "Installed" else "Not installed"
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.titleSmall)
            Text(a.packageName, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!a.isInstalled) GoldTag(if (a.apkFound) stringResource(R.string.ui_apk_ready) else stringResource(R.string.ui_no_apk))
            if (!a.installOnly) GoldTag(if (a.hasSavedSettings) stringResource(R.string.ui_settings_saved) else stringResource(R.string.ui_no_settings))
        }
    }
}

/** [description] is what TalkBack says for the icon (its row is read as one item). */
@Composable
private fun StatusIcon(icon: ImageVector, tint: Color, description: String?) {
    Icon(icon, contentDescription = description?.let { tr(it) }, tint = tint, modifier = Modifier.size(24.dp))
}

@RequiresApi(Build.VERSION_CODES.R)
internal fun openAllFilesSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
        )
    } catch (_: Exception) {
        try { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } catch (_: Exception) {}
    }
}

internal fun openInstallSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        )
    } catch (_: Exception) {
    }
}

/** Opens an installed app (used by the "Still to do by hand" list). */
internal fun openApp(context: Context, packageName: String) {
    val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
    try {
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

internal fun openShizuku(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
    try {
        context.startActivity(launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
    } catch (_: Exception) {
    }
}
