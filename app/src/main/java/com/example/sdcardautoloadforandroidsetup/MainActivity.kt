package com.example.sdcardautoloadforandroidsetup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.sdcardautoloadforandroidsetup.ui.MainViewModel
import com.example.sdcardautoloadforandroidsetup.ui.SetupDashboardScreen
import com.example.sdcardautoloadforandroidsetup.ui.theme.SDCardAutoloadForAndroidSetupTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** True while the tabs are on screen (not during a run's Set up page, nor under Results/Log or the picker). */
    @Volatile private var tabsShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // 72u (Thor 72t ANR): disk reads on the main thread are logged in tester/debug builds (never in the release build).
        if (BuildConfig.DEBUG) android.os.StrictMode.setThreadPolicy(android.os.StrictMode.ThreadPolicy.Builder().detectDiskReads().penaltyLog().build())
        super.onCreate(savedInstanceState)
        // GammaOS fork (owner, 30 Nov): RGF Setup belongs on the top screen. On the RG DS Android opens it on the bottom one.
        // GammaOS fork: no screen moves of our own (they fought GammaOS's own screen handling on the Duo Lite, 30 Nov).
        // GammaOS fork (owner, 30 Nov: "they keep going into sleep mode"): the screen stays on while RGF Setup is open.
        if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val dark = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) // light icons: the app is a night sky
        enableEdgeToEdge(dark, dark)
        setContent {
            SDCardAutoloadForAndroidSetupTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val state by viewModel.uiState.collectAsState()
                    val idle = !state.isRunning
                    // Overlays and a running set-up have the whole screen; otherwise the tabs are there from the start.
                    val overlay = idle && (state.logOpen || state.resultsOpen && state.hasResults) || state.pickerOpen
                    val tabs = !overlay && !state.settingUp && (idle || state.tab != com.example.sdcardautoloadforandroidsetup.ui.AppTab.SETUP)
                    androidx.compose.runtime.SideEffect { tabsShown = tabs }
                    com.example.sdcardautoloadforandroidsetup.ui.Tabbed(state, viewModel, tabs) {
                    if (tabs && state.tab == com.example.sdcardautoloadforandroidsetup.ui.AppTab.ARTWORK) com.example.sdcardautoloadforandroidsetup.ui.ArtworkScreen(state, viewModel)
                    else if (tabs && state.tab == com.example.sdcardautoloadforandroidsetup.ui.AppTab.APPS) com.example.sdcardautoloadforandroidsetup.ui.AppsScreen(state, viewModel)
                    else if (tabs && state.tab == com.example.sdcardautoloadforandroidsetup.ui.AppTab.RA) com.example.sdcardautoloadforandroidsetup.ui.RaScreen(state, viewModel)
                    else if (tabs && state.tab == com.example.sdcardautoloadforandroidsetup.ui.AppTab.EXTRAS) com.example.sdcardautoloadforandroidsetup.ui.ExtrasScreen(state, viewModel)
                    else if (tabs && state.tab == com.example.sdcardautoloadforandroidsetup.ui.AppTab.INFO) com.example.sdcardautoloadforandroidsetup.ui.InfoScreen(viewModel)
                    else if (idle && state.logOpen) com.example.sdcardautoloadforandroidsetup.ui.LogScreen(state, viewModel)
                    else if (idle && state.resultsOpen && state.hasResults) com.example.sdcardautoloadforandroidsetup.ui.ResultsScreen(state, viewModel)
                    // A run started from Advanced shows the same progress page; the choice of screen is kept.
                    else if (state.showAdvanced && !state.settingUp && (idle || !state.resultsOpen)) SetupDashboardScreen(viewModel = viewModel) else com.example.sdcardautoloadforandroidsetup.ui.WizardScreen(viewModel = viewModel)
                    }
                    if (state.ownedAsk.isNotEmpty()) com.example.sdcardautoloadforandroidsetup.ui.OwnedAppsDialog(state, viewModel)
                    if (state.lookingAtGames) com.example.sdcardautoloadforandroidsetup.ui.LookingAtGamesDialog()
                    state.folderAsk?.let { com.example.sdcardautoloadforandroidsetup.ui.FolderAskDialog(it, state, viewModel) }
                    if (state.romAsk.isNotEmpty()) com.example.sdcardautoloadforandroidsetup.ui.RomPlacesDialog(state, viewModel)
                    if (state.cannoliAsk) com.example.sdcardautoloadforandroidsetup.ui.CannoliDialog(state, viewModel)
                    if (state.termsAsk) com.example.sdcardautoloadforandroidsetup.ui.TermsDialog(state, viewModel)
                    if (state.ownApkAsk > 0) com.example.sdcardautoloadforandroidsetup.ui.OwnApkDialog(state, viewModel)
                    if (state.playAsk.isNotEmpty()) com.example.sdcardautoloadforandroidsetup.ui.PlayUpdatesDialog(state, viewModel)
                    if (state.keysAsk.isNotEmpty()) com.example.sdcardautoloadforandroidsetup.ui.KeysDialog(state, viewModel)
                    if (state.raAsk) com.example.sdcardautoloadforandroidsetup.ui.RaConfirmDialog(state, viewModel)
                }
            }
        }
        handleTestIntent(intent)
    }

    /**
     * L1 and R1 step through the tabs whenever they are shown. Compose only passed keys to Tabbed when something had focus, so after a
     * touch (nothing focused) the shoulder buttons did nothing until a D-pad press (Konkr test 25). Here they arrive either way: nothing
     * in the app uses L1/R1, so Compose leaves them to the activity. (Overriding dispatchKeyEvent is a RestrictedApi lint error.)
     */
    private fun bumperStep(keyCode: Int): Int = if (!tabsShown) 0 else when (keyCode) {
        android.view.KeyEvent.KEYCODE_BUTTON_L1 -> -1; android.view.KeyEvent.KEYCODE_BUTTON_R1 -> 1; else -> 0
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        val step = bumperStep(keyCode)
        if (step == 0) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) {
            val tabs = com.example.sdcardautoloadforandroidsetup.ui.AppTab.entries
            tabs.getOrNull(viewModel.uiState.value.tab.ordinal + step)?.let { viewModel.setTab(it) }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean = bumperStep(keyCode) != 0 || super.onKeyUp(keyCode, event)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTestIntent(intent)
    }

    /**
     * Debug builds only: lets a PC start a run over adb, so device tests need no tapping:
     *   adb shell am start -n com.retrogodfox.rgfsetup/com.example.sdcardautoloadforandroidsetup.MainActivity --es goldencard_test setup
     * (the class keeps the old namespace, so "/.MainActivity" does NOT work since the package was renamed)
     * ("setup" = Set up from scratch with the remembered ticks, "capture" = Capture).
     */
    private fun handleTestIntent(intent: android.content.Intent?) {
        // 30 Dec: opened by the run's own watcher after Android closed RGF Setup (release builds too).
        if (intent?.getBooleanExtra(com.example.sdcardautoloadforandroidsetup.data.RecoveryRules.RESUME_EXTRA, false) == true) {
            intent.removeExtra(com.example.sdcardautoloadforandroidsetup.data.RecoveryRules.RESUME_EXTRA)
            viewModel.resumeAfterKill()
        }
        val debuggable = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val action = intent?.getStringExtra("goldencard_test") ?: return
        intent.removeExtra("goldencard_test")
        android.util.Log.i("GoldenCard", "Test command received: $action")
        if (debuggable && BuildConfig.TEST_HOOKS) viewModel.runTest(action)
    }

    override fun onResume() {
        super.onResume()
        // GammaOS fork: without GammaOS's 5555 adb, ask Magisk for root by itself once per start (silent when Magisk already allows it).
        // GammaOS Core (Powkiddy X55, 3 Dec): service.adb.tcp.port says 5555 but adbd only listens on USB, so Magisk is its way.
        if (com.example.sdcardautoloadforandroidsetup.data.GammaOs.isGammaOs &&
            (!com.example.sdcardautoloadforandroidsetup.data.GammaOs.openAdb || com.example.sdcardautoloadforandroidsetup.data.GammaOs.isCore) &&
            com.example.sdcardautoloadforandroidsetup.data.RootShell.granted == null) com.example.sdcardautoloadforandroidsetup.data.RootShell.requestAsync { viewModel.refreshStorageAndPermissions() }

        viewModel.refreshStorageAndPermissions()
        handleTestIntent(intent)
    }
}
