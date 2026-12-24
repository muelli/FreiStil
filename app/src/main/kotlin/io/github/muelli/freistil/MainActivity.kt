// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import io.github.muelli.freistil.demo.Libre3DemoRunner
import io.github.muelli.freistil.export.Libre3CsvExport
import io.github.muelli.freistil.export.Libre3LogExport
import io.github.muelli.freistil.export.Libre3NotesCsvExport
import io.github.muelli.freistil.export.Libre3Share
import io.github.muelli.freistil.keymaterial.ImportScreen
import io.github.muelli.freistil.keymaterial.Libre3ImportFlow
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialFolders
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialImporter
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialInstaller
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialManifest
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialState
import io.github.muelli.freistil.keymaterial.Libre3ProviderCopy
import io.github.muelli.freistil.keymaterial.logName
import io.github.muelli.freistil.log.Libre3AndroidLogSink
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterialCheck
import io.github.muelli.freistil.health.Libre3HealthAvailability
import io.github.muelli.freistil.health.Libre3HealthConnectClient
import io.github.muelli.freistil.health.Libre3HealthMirror
import io.github.muelli.freistil.health.Libre3HealthPrefs
import io.github.muelli.freistil.health.Libre3HealthSwitches
import io.github.muelli.freistil.health.Libre3OtherGlucose
import io.github.muelli.freistil.alarm.Libre3AlarmGraph
import io.github.muelli.freistil.alarm.Libre3AlarmSettings
import io.github.muelli.freistil.alarm.Libre3AlarmTestSound
import io.github.muelli.freistil.alarm.Libre3AlarmTestSounds
import io.github.muelli.freistil.broadcast.Libre3BroadcastChoice
import io.github.muelli.freistil.broadcast.Libre3BroadcastReceivers
import io.github.muelli.freistil.broadcast.Libre3BroadcastSettings
import io.github.muelli.freistil.protocol.nfc.Libre3NfcSession
import io.github.muelli.freistil.reminders.Libre3ReminderGraph
import io.github.muelli.freistil.scan.Libre3ScanFlow
import io.github.muelli.freistil.scan.Libre3ScanState
import io.github.muelli.freistil.scan.ScanScreen
import io.github.muelli.freistil.stats.Libre3StatsModel
import io.github.muelli.freistil.stats.Libre3StatsRange
import io.github.muelli.freistil.stats.StatsScreen
import io.github.muelli.freistil.service.Libre3LiveState
import io.github.muelli.freistil.service.Libre3SensorService
import io.github.muelli.freistil.settings.Libre3HealthUi
import io.github.muelli.freistil.settings.Libre3Settings
import io.github.muelli.freistil.settings.SettingsScreen
import io.github.muelli.freistil.notes.LogbookScreen
import io.github.muelli.freistil.notes.Libre3NoteStateSaver
import io.github.muelli.freistil.notes.NoteEditorScreen
import io.github.muelli.freistil.reminders.Libre3ReminderStateSaver
import io.github.muelli.freistil.reminders.RemindersScreen
import io.github.muelli.freistil.reminders.ReminderEditorScreen
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.reminders.Libre3Reminder
import io.github.muelli.freistil.transport.nfc.Libre3NfcReader
import io.github.muelli.freistil.transport.nfc.Libre3NfcScanGate
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3GraphPoint
import io.github.muelli.freistil.ui.Libre3GraphSpan
import io.github.muelli.freistil.ui.Libre3GraphWindow
import io.github.muelli.freistil.ui.Libre3HomeModel
import io.github.muelli.freistil.ui.Libre3HomeUi
import io.github.muelli.freistil.ui.Libre3SensorInfo
import io.github.muelli.freistil.ui.Libre3SensorLife
import io.github.muelli.freistil.ui.rememberRefreshed
import io.github.muelli.freistil.widget.Libre3WidgetUpdater
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

// Placeholder until the first read of the store.
private val NO_SENSOR = Libre3HomeUi(
    hasSensor = false,
    phase = Phase.IDLE,
    value = null,
    unit = Libre3GlucoseUnit.MGDL,
    trend = null,
    ageMinutes = null,
    stale = true,
    warmupRemainingMinutes = null,
    graph = emptyList(),
    graphFromMs = 0L,
    graphToMs = 0L,
)

// Refresh interval of the home screen. Decided by the lead for WP12.
private const val REFRESH_MS = 15_000L

// Read once a minute.
private const val SENSOR_REFRESH_MS = 60_000L

private enum class Screen { HOME, SCAN, SETTINGS, IMPORT, STATS, SENSOR, LOGBOOK, NOTE, REMINDERS, REMINDER }

// The screens that have a bar item and no back button (D117).
private val TOP_LEVEL_SCREENS = setOf(Screen.HOME, Screen.STATS, Screen.LOGBOOK, Screen.SENSOR, Screen.SETTINGS)

// The item that a screen selects. The import selects the screen it was opened from.
private fun destinationOf(screen: Screen, importFrom: Screen): FreiStilDestination = when (screen) {
    Screen.HOME, Screen.SCAN -> FreiStilDestination.HOME
    Screen.STATS -> FreiStilDestination.STATS
    Screen.LOGBOOK, Screen.NOTE -> FreiStilDestination.LOGBOOK
    Screen.SENSOR -> FreiStilDestination.SENSOR
    Screen.SETTINGS, Screen.REMINDERS, Screen.REMINDER -> FreiStilDestination.SETTINGS
    Screen.IMPORT -> if (importFrom == Screen.SETTINGS) FreiStilDestination.SETTINGS else FreiStilDestination.HOME
}

// The screen that an item opens.
private fun screenOf(destination: FreiStilDestination): Screen = when (destination) {
    FreiStilDestination.HOME -> Screen.HOME
    FreiStilDestination.STATS -> Screen.STATS
    FreiStilDestination.LOGBOOK -> Screen.LOGBOOK
    FreiStilDestination.SENSOR -> Screen.SENSOR
    FreiStilDestination.SETTINGS -> Screen.SETTINGS
}

// One read. A null info means no sensor.
private class SensorInfoLoad(val info: Libre3SensorInfo?)

// A keyboard or launcher shortcut. It runs once, then clears.
private enum class Libre3Shortcut { SETTINGS, SCAN, REFRESH, STATISTICS, LOGBOOK }

// The launcher shortcut that an intent carries. Null for any other intent (D121).
private fun launcherShortcutOf(intent: Intent?): Libre3Shortcut? = when (intent?.action) {
    Libre3LauncherShortcuts.ACTION_SCAN -> Libre3Shortcut.SCAN
    Libre3LauncherShortcuts.ACTION_STATISTICS -> Libre3Shortcut.STATISTICS
    Libre3LauncherShortcuts.ACTION_LOGBOOK -> Libre3Shortcut.LOGBOOK
    else -> null
}

// The system picker shows these types. Some file managers label a ZIP as one of them.
private val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

class MainActivity : ComponentActivity() {

    private val settings by lazy { Libre3Settings(this) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { startServiceIfReady() }

    private val healthPrefs by lazy { Libre3HealthPrefs(applicationContext) }
    private val healthClient by lazy { Libre3HealthConnectClient(applicationContext) }
    private val healthSwitches: Libre3HealthSwitches by lazy {
        Libre3HealthSwitches(
            healthPrefs,
            { healthClient.grantedPermissions() },
            { healthPermissionLauncher.launch(it) },
            { Libre3HealthMirror.forApp(applicationContext).start() },
        )
    }

    // Shows the system request for the Health Connect permissions. The result goes to the switches.
    private val healthPermissionLauncher: ActivityResultLauncher<Set<String>> = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        healthSwitches.onPermissionResult(granted)
        healthUi?.let { refreshHealthUi(it.availability) }
    }

    // The Health Connect part of the settings. Refreshed on each visit and after each change.
    private var healthUi by mutableStateOf<Libre3HealthUi?>(null)

    private var scanFlow = newScanFlow()
    private var scanState by mutableStateOf<Libre3ScanState>(Libre3ScanState.Waiting)

    // Set by a keyboard shortcut. MainContent handles it and clears it.
    private var pendingShortcut by mutableStateOf<Libre3Shortcut?>(null)

    private val importFlow by lazy {
        Libre3ImportFlow(
            importZip = {
                val manifest = Libre3KeyMaterialManifest.load(assets)
                Libre3KeyMaterialImporter(manifest, Libre3KeyMaterialFolders.importFolder(this)).import(it)
            },
            imported = { Libre3KeyMaterialInstaller.state(this) == Libre3KeyMaterialState.IMPORTED },
        )
    }

    // Copies the material from the provider app once. Then the app restarts to load it.
    private val providerCopy = Libre3ProviderCopy(
        copy = {
            Libre3KeyMaterialInstaller.copyFromProvider(this)?.also {
                Libre3Log.i("Key material from the provider app: ${it.logName()}")
            }
        },
        restart = { runOnUiThread { restartApp() } },
    )

    // A cancelled picker gives no Uri. Then nothing changes.
    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch(Dispatchers.IO) { importFlow.import { contentResolver.openInputStream(uri) } }
        }
    }

    // A cancelled save picker gives no Uri. Then nothing is written and no message shows.
    private val csvPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            exportTo(uri, "readings", "rows", R.string.export_readings_done) { out ->
                val rows = Libre3StoreFactory.exportSource(applicationContext).all()
                out.bufferedWriter(Charsets.UTF_8).use { Libre3CsvExport.write(rows, it, TimeZone.getDefault()) }
                rows.size.toLong()
            }
        }
    }

    private val notesPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            exportTo(uri, "notes", "rows", R.string.export_notes_done) { out ->
                val notes = notesStore().all()
                out.bufferedWriter(Charsets.UTF_8).use { Libre3NotesCsvExport.write(notes, it, TimeZone.getDefault()) }
                notes.size.toLong()
            }
        }
    }

    private val logPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            exportTo(uri, "log", "bytes", R.string.export_log_done) { out ->
                val folder = Libre3AndroidLogSink.folder(this)
                // The older file goes first. The lines then stay in order.
                val files = listOf(Libre3AndroidLogSink.OLD_FILE_NAME, Libre3AndroidLogSink.FILE_NAME)
                    .map { File(folder, it) }
                CountingStream(out).use { Libre3LogExport.write(files, it); it.count }
            }
        }
    }

    private val reader by lazy {
        Libre3NfcReader(
            Libre3NfcScanGate(
                Libre3NfcSession(
                    store = { Libre3StoreFactory.sensorStore(applicationContext) },
                    veto = { serial -> scanFlow.veto(serial) },
                ),
            ),
        )
    }

    // The reader is built only after the scan screen was opened once.
    private var readerUsed = false

    // The screen as shown, for the pause and resume callbacks.
    private var shownScreen = Screen.HOME

    // D73: the demo writes made-up readings. Built on first use, in the demo only.
    private val demoRunner by lazy { Libre3DemoRunner.forApp(applicationContext) }

    // D106: target range for stats.
    private val statsModel by lazy {
        Libre3StatsModel(
            rows = { Libre3StoreFactory.mirrorSource(applicationContext).allUsable() },
            limits = {
                val range = settings.targetRange
                range.lowMgdl.toDouble() to range.highMgdl.toDouble()
            },
            nowMs = System::currentTimeMillis,
            zone = ZoneId.systemDefault(),
        )
    }

    private val homeModel by lazy {
        // D73: the demo has a sensor and no other apps' glucose. It builds no Health Connect client.
        val others: (Long, Long, Long) -> List<Libre3GraphPoint> = if (BuildConfig.DEMO) {
            ({ _, _, _ -> emptyList() })
        } else {
            // One cache per model. It skips the other apps' read when the graph did not move.
            Libre3OtherGlucose(
                Libre3HealthConnectClient(applicationContext),
                Libre3HealthPrefs(applicationContext),
                packageName,
            )::between
        }
        Libre3HomeModel(
            reader = Libre3StoreFactory.readingsReader(applicationContext),
            hasSensor = {
                BuildConfig.DEMO || Libre3SensorService.graph.storedSensorAddress(applicationContext) != null
            },
            warmup = { Libre3LiveState.warmup.value },
            unit = { settings.unit },
            locale = { Locale.getDefault() },
            others = others,
            // A Keystore error hides the line. The screen stays up.
            sensorEndsAtMs = {
                runCatching {
                    Libre3StoreFactory.sensorStore(applicationContext).loadIdentity()
                }.getOrNull()?.let { Libre3SensorLife.endsAtMs(it.activatedAtMs, it.wearDurationMinutes) }
            },
            // Read on each refresh (D106).
            target = { settings.targetRange.let { it.lowMgdl..it.highMgdl } },
            // No marks on error.
            notes = { from, to ->
                runCatching { notesStore().between(from, to) }.getOrDefault(emptyList())
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Icons by theme.
        enableEdgeToEdge()
        // The shortcut service call blocks. It runs off the main thread.
        lifecycleScope.launch(Dispatchers.IO) { Libre3LauncherShortcuts.publish(this@MainActivity, BuildConfig.DEMO) }
        // A rotation gets the same intent again. Only a fresh start runs its action.
        if (savedInstanceState == null) launcherShortcutOf(intent)?.let { pendingShortcut = it }
        setContent {
            // The wallpaper switch changes the theme at once (D117).
            var dynamicColor by remember { mutableStateOf(settings.dynamicColor) }
            FreiStilTheme(dynamicColor = dynamicColor) {
                CaptionBarAppearance()
                MainContent(
                    dynamicColor = dynamicColor,
                    onDynamicColor = {
                        settings.dynamicColor = it
                        dynamicColor = it
                    },
                )
            }
        }
        Libre3ReminderGraph.requestRescheduleAll(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launcherShortcutOf(intent)?.let { pendingShortcut = it }
    }

    override fun onStart() {
        super.onStart()
        // D73: the demo has no sensor service and asks for no permission.
        if (BuildConfig.DEMO) return
        val missing = Libre3Permissions.missing(this)
        if (missing.isEmpty()) {
            startServiceIfReady()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    override fun onResume() {
        super.onResume()
        if (readerUsed && shownScreen == Screen.SCAN && scanFlow.state.readerOn) {
            enableReader()
        }
        // The user can install the provider app while FreiStil runs.
        // D73: the demo has no key material to copy.
        if (!BuildConfig.DEMO) lifecycleScope.launch(Dispatchers.IO) { providerCopy.check() }
    }

    override fun onPause() {
        if (readerUsed) reader.disable(this)
        super.onPause()
    }

    override fun onDestroy() {
        if (readerUsed) reader.shutdown()
        super.onDestroy()
    }

    // The system shows these with Meta+/. They match the keys in dispatchKeyEvent.
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        val group = KeyboardShortcutGroup(getString(R.string.shortcut_group))
        group.addItem(KeyboardShortcutInfo(getString(R.string.export_readings), KeyEvent.KEYCODE_E, KeyEvent.META_CTRL_ON))
        group.addItem(KeyboardShortcutInfo(getString(R.string.export_log), KeyEvent.KEYCODE_L, KeyEvent.META_CTRL_ON))
        group.addItem(KeyboardShortcutInfo(getString(R.string.home_settings), KeyEvent.KEYCODE_COMMA, KeyEvent.META_CTRL_ON))
        group.addItem(KeyboardShortcutInfo(getString(R.string.home_scan_sensor), KeyEvent.KEYCODE_N, KeyEvent.META_CTRL_ON))
        group.addItem(KeyboardShortcutInfo(getString(R.string.shortcut_refresh), KeyEvent.KEYCODE_F5, 0))
        group.addItem(KeyboardShortcutInfo(getString(R.string.back), KeyEvent.KEYCODE_ESCAPE, 0))
        group.addItem(KeyboardShortcutInfo(getString(R.string.shortcut_show), KeyEvent.KEYCODE_SLASH, KeyEvent.META_CTRL_ON))
        data.add(group)
    }

    // Android calls these when no view uses the key. Compose fields keep their own keys.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isShortcut(event)) return super.onKeyDown(keyCode, event)
        // A held key sends repeats. Only the first press runs the action.
        if (event.repeatCount == 0) runShortcut(keyCode)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        isShortcut(event) || super.onKeyUp(keyCode, event)

    // Ctrl keys come without Alt, Shift or Meta.
    private fun isShortcut(event: KeyEvent): Boolean {
        val ctrlOnly = event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed && !event.isMetaPressed
        return when (event.keyCode) {
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_COMMA, KeyEvent.KEYCODE_N,
            KeyEvent.KEYCODE_SLASH,
            -> ctrlOnly
            KeyEvent.KEYCODE_F5 -> event.hasNoModifiers()
            // On home, Esc must not close the app.
            KeyEvent.KEYCODE_ESCAPE -> event.hasNoModifiers() && onBackPressedDispatcher.hasEnabledCallbacks()
            else -> false
        }
    }

    private fun runShortcut(keyCode: Int) {
        when (keyCode) {
            KeyEvent.KEYCODE_E -> exportReadings()
            KeyEvent.KEYCODE_L -> exportLog()
            KeyEvent.KEYCODE_COMMA -> pendingShortcut = Libre3Shortcut.SETTINGS
            KeyEvent.KEYCODE_N -> pendingShortcut = Libre3Shortcut.SCAN
            KeyEvent.KEYCODE_F5 -> pendingShortcut = Libre3Shortcut.REFRESH
            KeyEvent.KEYCODE_ESCAPE -> onBackPressedDispatcher.onBackPressed()
            KeyEvent.KEYCODE_SLASH -> requestShowKeyboardShortcuts()
        }
    }

    // Shared by the settings button and the Ctrl+E shortcut.
    private fun exportReadings() {
        csvPicker.launch(Libre3CsvExport.fileName(System.currentTimeMillis(), TimeZone.getDefault()))
    }

    // From settings.
    private fun exportNotes() {
        notesPicker.launch(Libre3NotesCsvExport.fileName(System.currentTimeMillis(), TimeZone.getDefault()))
    }

    // Shared by the settings button and the Ctrl+L shortcut.
    private fun exportLog() {
        logPicker.launch(Libre3LogExport.fileName(System.currentTimeMillis(), TimeZone.getDefault()))
    }

    // Shared by the settings button. The file goes to the share sheet, not to a save picker.
    private fun shareReadings() {
        shareFile(
            "readings",
            Libre3CsvExport.fileName(System.currentTimeMillis(), TimeZone.getDefault()),
            "text/csv",
        ) { out ->
            val rows = Libre3StoreFactory.exportSource(applicationContext).all()
            out.bufferedWriter(Charsets.UTF_8).use { Libre3CsvExport.write(rows, it, TimeZone.getDefault()) }
        }
    }

    // Shared by the settings button. The older log file goes first, as in the export.
    private fun shareLog() {
        shareFile(
            "log",
            Libre3LogExport.fileName(System.currentTimeMillis(), TimeZone.getDefault()),
            "text/plain",
        ) { out ->
            val folder = Libre3AndroidLogSink.folder(this)
            val files = listOf(Libre3AndroidLogSink.OLD_FILE_NAME, Libre3AndroidLogSink.FILE_NAME)
                .map { File(folder, it) }
            Libre3LogExport.write(files, out)
        }
    }

    // Writes one file off the main thread. Then the share sheet opens on the main thread.
    private fun shareFile(label: String, name: String, mimeType: String, write: (OutputStream) -> Unit) {
        lifecycleScope.launch(Dispatchers.IO) {
            val file = try {
                Libre3Share.file(this@MainActivity, name).also { f -> f.outputStream().use(write) }
            } catch (e: Exception) {
                // The message can hold a path or content. Only the class name is logged.
                Libre3Log.i("Share of $label failed: ${e.javaClass.simpleName}")
                return@launch
            }
            withContext(Dispatchers.Main) {
                startActivity(Libre3Share.intent(this@MainActivity, file, mimeType))
            }
        }
    }

    @Composable
    private fun MainContent(dynamicColor: Boolean, onDynamicColor: (Boolean) -> Unit) {
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        // The screen that opened the import. Back from the import returns there.
        var importFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
        // Set by the scan screen link. Cleared when settings close.
        var focusAccount by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(screen) { if (screen != Screen.SETTINGS) focusAccount = false }
        val importState by importFlow.state.collectAsState()
        val openImport: () -> Unit = {
            importFlow.reset()
            screen = Screen.IMPORT
        }
        SideEffect { shownScreen = screen }
        var unit by remember { mutableStateOf(settings.unit) }
        var logLevel by remember { mutableStateOf(settings.logLevel) }
        val warmup by Libre3LiveState.warmup.collectAsState()
        var ui by remember { mutableStateOf(NO_SENSOR) }
        // The chosen graph window. It survives a rotation (D48).
        var span by rememberSaveable { mutableStateOf(Libre3GraphSpan.H12) }
        var endMs by rememberSaveable { mutableStateOf<Long?>(null) }
        // Counts the F5 presses. Each press reads the store again.
        var refreshTick by remember { mutableIntStateOf(0) }
        // The statistics range survives a rotation. The data is loaded again after one (D87).
        var statsRange by rememberSaveable { mutableStateOf(Libre3StatsRange.DAYS_7) }
        // The note in the editor. Null means a new note.
        var editing by rememberSaveable(stateSaver = Libre3NoteStateSaver) {
            mutableStateOf<Libre3Note?>(null)
        }
        // The reminder in the editor. Null means a new reminder.
        var editingReminder by rememberSaveable(stateSaver = Libre3ReminderStateSaver) {
            mutableStateOf<Libre3Reminder?>(null)
        }
        // Counts the writes. The list reads again.
        var reminderRevision by remember { mutableIntStateOf(0) }
        // Counts the note writes. The logbook reads again.
        var noteRevision by remember { mutableIntStateOf(0) }
        // Wide windows show home and statistics side by side (D105).
        val width = Libre3WindowWidth.of(LocalConfiguration.current.screenWidthDp)
        val showPanes = width >= Libre3WindowWidth.EXPANDED &&
            (screen == Screen.HOME || screen == Screen.STATS)
        // From 1600 dp the logbook joins as a third pane (D117).
        val threePanes = width >= Libre3WindowWidth.EXTRA_LARGE &&
            (screen == Screen.HOME || screen == Screen.STATS || screen == Screen.LOGBOOK)
        // The bar or the rail. The sensor item shows when the home screen has its details button.
        val items = FreiStilDestination.entries.filter { it != FreiStilDestination.SENSOR || ui.hasSensor }
        val selected = destinationOf(screen, importFrom)
        val onSelect: (FreiStilDestination) -> Unit = { destination ->
            if (screen == Screen.SCAN) leaveScan()
            screen = screenOf(destination)
        }

        // Shortcuts work on every screen. Each one runs once, then clears.
        LaunchedEffect(pendingShortcut) {
            val shortcut = pendingShortcut ?: return@LaunchedEffect
            when (shortcut) {
                Libre3Shortcut.SETTINGS -> {
                    if (screen == Screen.SCAN) leaveScan()
                    screen = Screen.SETTINGS
                }
                // D73: the demo has no scan. The shortcut does nothing there.
                Libre3Shortcut.SCAN -> if (screen != Screen.SCAN && !BuildConfig.DEMO) {
                    openScan()
                    screen = Screen.SCAN
                }
                Libre3Shortcut.REFRESH -> refreshTick++
                Libre3Shortcut.STATISTICS -> {
                    if (screen == Screen.SCAN) leaveScan()
                    screen = Screen.STATS
                }
                Libre3Shortcut.LOGBOOK -> {
                    if (screen == Screen.SCAN) leaveScan()
                    screen = Screen.LOGBOOK
                }
            }
            pendingShortcut = null
        }

        // Read the store for home and its pane.
        if (screen == Screen.HOME || showPanes || threePanes) {
            LaunchedEffect(warmup, unit, span, endMs, refreshTick) {
                while (true) {
                    val window = Libre3GraphWindow(span, endMs)
                    ui = withContext(Dispatchers.IO) {
                        // D73: the demo writes its readings first. The widget follows when rows came.
                        if (BuildConfig.DEMO && demoRunner.tick(System.currentTimeMillis()) > 0) {
                            Libre3WidgetUpdater.requestUpdate(applicationContext)
                        }
                        homeModel.current(System.currentTimeMillis(), window)
                    }
                    delay(REFRESH_MS)
                }
            }
        }

        val back: () -> Unit = {
            if (screen == Screen.SCAN) leaveScan()
            screen = when (screen) {
                Screen.IMPORT -> importFrom
                Screen.NOTE -> Screen.LOGBOOK
                Screen.REMINDER -> Screen.REMINDERS
                Screen.REMINDERS -> Screen.SETTINGS
                else -> Screen.HOME
            }
        }
        // On the home screen the system handles back.
        BackHandler(enabled = screen != Screen.HOME) { back() }

        // targetSdk 35 draws edge to edge.
        // The padding keeps content off the system bars.
        // The bottom is padded below. The bar fills it (WP51).
        val bottomInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            val home: @Composable (Modifier) -> Unit = { modifier ->
                HomeScreen(
                    ui,
                    modifier,
                    showStatistics = !(showPanes || threePanes),
                    onScan = {
                        openScan()
                        screen = Screen.SCAN
                    },
                    onSettings = { screen = Screen.SETTINGS },
                    onStatistics = { screen = Screen.STATS },
                    onSensorInfo = { screen = Screen.SENSOR },
                    onLogbook = { screen = Screen.LOGBOOK },
                    // Bar or rail (D117).
                    showTopButtons = false,
                    demo = BuildConfig.DEMO,
                    // The copy shows the new window at once. The store answers later.
                    onWindow = {
                        span = it.span
                        endMs = it.endMs
                        val to = it.endMs ?: ui.nowMs
                        ui = ui.copy(
                            graphSpan = it.span,
                            graphLive = it.endMs == null,
                            graphFromMs = to - it.span.ms,
                            graphToMs = to,
                        )
                    },
                )
            }
            val logbook: @Composable (Modifier) -> Unit = { modifier ->
                LogbookPane(
                    revision = noteRevision,
                    onAdd = {
                        editing = null
                        screen = Screen.NOTE
                    },
                    onOpen = {
                        editing = it
                        screen = Screen.NOTE
                    },
                    onBack = back,
                    onWritten = { noteRevision++ },
                    modifier = modifier,
                )
            }
            val statistics: @Composable (Modifier) -> Unit = { modifier ->
                StatisticsPane(
                    range = statsRange,
                    onRange = { statsRange = it },
                    unit = unit,
                    refreshTick = refreshTick,
                    showBack = false,
                    onBack = back,
                    modifier = modifier,
                )
            }
            val page: @Composable () -> Unit = {
                when (screen) {
                    Screen.HOME -> home(Modifier)
                    Screen.SCAN -> {
                        // Read once per visit.
                        val accountMissing = remember {
                            !BuildConfig.DEMO && Libre3StoreFactory.sensorStore(applicationContext).accountId() == null
                        }
                        ScanScreen(
                            scanState,
                            onBack = back,
                            onImport = if (Libre3KeyMaterialInstaller.importAvailable) ({
                                leaveScan()
                                importFrom = Screen.HOME
                                openImport()
                            }) else null,
                            onSetAccount = if (accountMissing) ({
                                leaveScan()
                                focusAccount = true
                                screen = Screen.SETTINGS
                            }) else null,
                        )
                    }
                    Screen.STATS -> StatisticsPane(
                        range = statsRange,
                        onRange = { statsRange = it },
                        unit = unit,
                        refreshTick = refreshTick,
                        showBack = false,
                        onBack = back,
                    )
                    Screen.SENSOR -> {
                        // Read off the main thread.
                        // Null until the first read, so "no sensor" does not flash.
                        val loaded by produceState<SensorInfoLoad?>(null) {
                            while (true) {
                                value = SensorInfoLoad(withContext(Dispatchers.IO) { loadSensorInfo() })
                                delay(SENSOR_REFRESH_MS)
                            }
                        }
                        val nowMs by produceState(System.currentTimeMillis()) {
                            while (true) {
                                delay(SENSOR_REFRESH_MS)
                                value = System.currentTimeMillis()
                            }
                        }
                        loaded?.let { SensorInfoScreen(it.info, nowMs, onBack = back, showBack = false) }
                    }
                    Screen.LOGBOOK -> logbook(Modifier)
                    Screen.NOTE -> {
                        // The clock is read when the editor opens.
                        val now = remember { System.currentTimeMillis() }
                        NoteEditorScreen(
                            note = editing,
                            nowMs = now,
                            onSave = { note ->
                                writeNote(
                                    write = {
                                        if (note.id == 0L) {
                                            notesStore().add(note)
                                        } else {
                                            notesStore().update(note)
                                        }
                                    },
                                    done = { screen = Screen.LOGBOOK },
                                )
                            },
                            onDelete = { id ->
                                writeNote(
                                    write = { notesStore().delete(id) },
                                    done = { screen = Screen.LOGBOOK },
                                )
                            },
                            onBack = back,
                        )
                    }
                    Screen.REMINDERS -> {
                        // Read off the main thread. The list reads again after each write.
                        val reminders by produceState<List<Libre3Reminder>?>(null, reminderRevision) {
                            value = withContext(Dispatchers.IO) { loadReminders() }
                        }
                        reminders?.let { list ->
                            RemindersScreen(
                                reminders = list,
                                onAdd = {
                                    editingReminder = null
                                    screen = Screen.REMINDER
                                },
                                onOpen = {
                                    editingReminder = it
                                    screen = Screen.REMINDER
                                },
                                onEnabled = { reminder, on ->
                                    writeReminder(
                                        write = {
                                            remindersStore().update(reminder.copy(enabled = on))
                                            reminder.id
                                        },
                                        done = { reminderRevision++ },
                                    )
                                },
                                onBack = back,
                                onDelete = { reminder ->
                                    writeReminder(
                                        write = {
                                            remindersStore().delete(reminder.id)
                                            reminder.id
                                        },
                                        done = { reminderRevision++ },
                                    )
                                },
                            )
                        }
                    }
                    Screen.REMINDER -> ReminderEditorScreen(
                        reminder = editingReminder,
                        onSave = { reminder ->
                            writeReminder(
                                write = {
                                    if (reminder.id == 0L) {
                                        remindersStore().add(reminder)
                                    } else {
                                        remindersStore().update(reminder)
                                        reminder.id
                                    }
                                },
                                done = {
                                    screen = Screen.REMINDERS
                                    reminderRevision++
                                },
                            )
                        },
                        onDelete = { id ->
                            writeReminder(
                                write = {
                                    remindersStore().delete(id)
                                    id
                                },
                                done = {
                                    screen = Screen.REMINDERS
                                    reminderRevision++
                                },
                            )
                        },
                        onBack = back,
                    )
                    Screen.IMPORT -> ImportScreen(
                        state = importState,
                        onChoose = { filePicker.launch(ZIP_TYPES) },
                        onRestart = { restartApp() },
                        onBack = back,
                    )
                    Screen.SETTINGS -> {
                        // Read the folder once per visit, not on every redraw.
                        // D73: the demo has no key material and no Health Connect. Neither is read there.
                        val keyMaterial = remember {
                            if (BuildConfig.DEMO) null else Libre3KeyMaterialInstaller.state(this@MainActivity)
                        }
                        // Check Health Connect once per visit, not on every redraw.
                        val healthAvailability = remember {
                            if (BuildConfig.DEMO) {
                                Libre3HealthAvailability.NOT_AVAILABLE
                            } else {
                                Libre3HealthConnectClient.availability(this@MainActivity)
                            }
                        }
                        LaunchedEffect(healthAvailability) { refreshHealthUi(healthAvailability) }
                        // The demo has no sensor store. Its settings hide the account ID section (D73).
                        val accountStore = remember {
                            if (BuildConfig.DEMO) null else Libre3StoreFactory.sensorStore(applicationContext)
                        }
                        // Read the stored account ID once per visit. It is never logged.
                        val accountId = remember { accountStore?.let { it.accountId() ?: "" } }
                        // The demo has no alarms (D73). The stored set is read once per visit.
                        val alarmSettings = remember {
                            if (BuildConfig.DEMO) null else Libre3AlarmSettings(applicationContext)
                        }
                        var alarmConfig by remember { mutableStateOf(alarmSettings?.config) }
                        // Read once per visit. Saved apart from the alarms (D106).
                        var targetRange by remember { mutableStateOf(settings.targetRange) }
                        // The demo plays the alarm sounds on request (D81). The main app has no test.
                        val alarmSounds = remember {
                            if (BuildConfig.DEMO) Libre3AlarmTestSounds.forApp(applicationContext) else null
                        }
                        // A test sound stops when the settings screen leaves. Back does not leave it on.
                        DisposableEffect(alarmSounds) {
                            onDispose { alarmSounds?.play(Libre3AlarmTestSound.STOP) }
                        }
                        // The demo never sends readings to other apps (D73). Its section stays hidden.
                        val broadcastSettings = remember {
                            if (BuildConfig.DEMO) null else Libre3BroadcastSettings(applicationContext)
                        }
                        // The apps are read once per visit. The choice is saved at each change.
                        var broadcast by remember {
                            mutableStateOf(
                                broadcastSettings?.let {
                                    val apps = Libre3BroadcastReceivers.installed(this@MainActivity)
                                    Libre3BroadcastChoice(it.enabled, apps, it.packages)
                                },
                            )
                        }
                        SettingsScreen(
                            broadcast = broadcast,
                            onBroadcast = { next ->
                                broadcastSettings?.let {
                                    it.enabled = next.enabled
                                    it.packages = next.chosen
                                }
                                broadcast = next
                            },
                            alarms = alarmConfig,
                            onAlarms = { next ->
                                val saved = alarmSettings?.save(next) == true
                                if (saved) {
                                    alarmConfig = next
                                    Libre3Log.i("Alarm settings saved")
                                    Libre3AlarmGraph.requestCheck(applicationContext)
                                }
                                saved
                            },
                            targetRange = targetRange,
                            onTargetRange = { next ->
                                val saved = next.isValid
                                if (saved) {
                                    settings.targetRange = next
                                    targetRange = next
                                }
                                saved
                            },
                            unit = unit,
                            logLevel = logLevel,
                            dynamicColor = dynamicColor,
                            onDynamicColor = onDynamicColor,
                            accountId = accountId,
                            focusAccount = focusAccount,
                            onAccountId = { text ->
                                val saved = accountStore?.setAccountId(text) == true
                                if (saved) Libre3Log.i(if (text.isNullOrBlank()) "Account ID cleared" else "Account ID set")
                                saved
                            },
                            onUnit = {
                                settings.unit = it
                                // The widget shows the unit too. Redraw it after the new unit is saved.
                                Libre3WidgetUpdater.requestUpdate(this@MainActivity)
                                unit = it
                            },
                            onLogLevel = {
                                settings.logLevel = it
                                Libre3Log.minLevel = it
                                logLevel = it
                            },
                            onBack = { screen = Screen.HOME },
                            showBack = false,
                            onTestSound = alarmSounds?.let { sounds ->
                                { sound: Libre3AlarmTestSound ->
                                    Libre3Log.i("Alarm sound test ${sound.name}")
                                    sounds.play(sound)
                                }
                            },
                            keyMaterial = keyMaterial,
                            onImport = if (!BuildConfig.DEMO && Libre3KeyMaterialInstaller.importAvailable) ({
                                importFrom = Screen.SETTINGS
                                openImport()
                            }) else null,
                            onExportReadings = { exportReadings() },
                            onExportLog = { exportLog() },
                            onExportNotes = { exportNotes() },
                            onReminders = { screen = Screen.REMINDERS },
                            onShareReadings = { shareReadings() },
                            onShareLog = { shareLog() },
                            health = if (BuildConfig.DEMO) null else healthUi,
                            onHealthWrite = {
                                healthSwitches.onWrite(it)
                                refreshHealthUi(healthAvailability)
                            },
                            onHealthShowOthers = {
                                healthSwitches.onShowOthers(it)
                                refreshHealthUi(healthAvailability)
                            },
                        )
                    }
                }
            }
            // Content without bar or rail. Caller sizes it.
            val content: @Composable (Modifier) -> Unit = { modifier ->
                when {
                    threePanes -> ThreePane(
                        start = { home(it) },
                        middle = statistics,
                        end = { logbook(it) },
                        modifier = modifier,
                    )
                    showPanes -> TwoPane(
                        start = { home(it) },
                        end = statistics,
                        modifier = modifier,
                    )
                    screen == Screen.HOME -> home(modifier)
                    width == Libre3WindowWidth.COMPACT -> Box(modifier) { page() }
                    else -> Box(modifier) { ReadableWidth(page) }
                }
            }
            if (width == Libre3WindowWidth.COMPACT) {
                // Bar on top-level screens.
                val barShown = screen in TOP_LEVEL_SCREENS
                Column(Modifier.fillMaxSize()) {
                    if (barShown) {
                        content(Modifier.weight(1f))
                        FreiStilNavigationBar(items, selected, onSelect, windowInsets = bottomInsets)
                    } else {
                        content(Modifier.weight(1f).windowInsetsPadding(bottomInsets))
                    }
                }
            } else {
                // Rail on every screen.
                Row(Modifier.fillMaxSize().windowInsetsPadding(bottomInsets)) {
                    FreiStilNavigationRail(
                        items = items,
                        selected = selected,
                        onSelect = onSelect,
                        expanded = width >= Libre3WindowWidth.LARGE,
                    )
                    content(Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    private fun LogbookPane(
        revision: Int,
        onAdd: () -> Unit,
        onOpen: (Libre3Note) -> Unit,
        onBack: () -> Unit,
        onWritten: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        // Read off the main thread. Pane and page share this code.
        val notes by produceState<List<Libre3Note>?>(null, revision) {
            value = withContext(Dispatchers.IO) { loadNotes() }
        }
        notes?.let { list ->
            LogbookScreen(
                notes = list,
                onAdd = onAdd,
                onOpen = onOpen,
                onBack = onBack,
                showBack = false,
                onDelete = { note ->
                    writeNote(
                        write = { notesStore().delete(note.id) },
                        done = onWritten,
                    )
                },
                modifier = modifier,
            )
        }
    }

    @Composable
    private fun CaptionBarAppearance() {
        val dark = isSystemInDarkTheme()
        // Caption buttons follow the theme (D117).
        SideEffect { applyCaptionBarAppearance(light = !dark) }
    }

    // API 35 only. The app draws under the bar.
    private fun applyCaptionBarAppearance(light: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val controller = window.insetsController ?: return
        val transparent = WindowInsetsController.APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND
        val lightCaption = WindowInsetsController.APPEARANCE_LIGHT_CAPTION_BARS
        // The mask also clears the light flag on the dark theme.
        val value = if (light) transparent or lightCaption else transparent
        controller.setSystemBarsAppearance(value, transparent or lightCaption)
    }

    // Statistics for the screen or a pane.
    @Composable
    private fun StatisticsPane(
        range: Libre3StatsRange,
        onRange: (Libre3StatsRange) -> Unit,
        unit: Libre3GlucoseUnit,
        refreshTick: Int,
        showBack: Boolean,
        onBack: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        StatsScreen(
            range = range,
            // Reloads each period and on F5 (D94).
            data = rememberRefreshed(range, refreshTick, periodMs = REFRESH_MS) {
                // D73: demo rows first, then the widget.
                if (BuildConfig.DEMO && demoRunner.tick(System.currentTimeMillis()) > 0) {
                    Libre3WidgetUpdater.requestUpdate(applicationContext)
                }
                statsModel.load(range)
            },
            unit = unit,
            onRange = onRange,
            onBack = onBack,
            modifier = modifier,
            showBack = showBack,
        )
    }

    // The demo has no sensor store.
    private fun loadSensorInfo(): Libre3SensorInfo? {
        if (BuildConfig.DEMO) return null
        return runCatching { Libre3StoreFactory.sensorStore(applicationContext).loadIdentity() }
            .getOrNull()?.let { Libre3SensorInfo.from(it) }
    }

    // The notes store is the same in the demo and the main app.
    private fun notesStore() = Libre3StoreFactory.notesStore(applicationContext)

    /** Reads the notes off the main thread. A failure logs the class name and shows no notes. */
    private fun loadNotes(): List<Libre3Note> = try {
        notesStore().all()
    } catch (e: Exception) {
        Libre3Log.i("Notes load failed: ${e.javaClass.simpleName}")
        emptyList()
    }

    // Stops a second save.
    private var noteWriting = false

    /** Runs one note write off the main thread. The screen changes only after the write works. */
    private fun writeNote(write: () -> Unit, done: () -> Unit) {
        if (noteWriting) return
        noteWriting = true
        lifecycleScope.launch(Dispatchers.IO) {
            val ok = try {
                write()
                true
            } catch (e: Exception) {
                Libre3Log.i("Note write failed: ${e.javaClass.simpleName}")
                false
            }
            withContext(Dispatchers.Main) {
                noteWriting = false
                if (ok) {
                    done()
                } else {
                    Toast.makeText(this@MainActivity, R.string.note_write_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Room forbids the main thread. Call it on a background thread only.
    private fun remindersStore() = Libre3StoreFactory.remindersStore(applicationContext)

    /** Reads the reminders off the main thread. A failure logs the class name and shows no reminders. */
    private fun loadReminders(): List<Libre3Reminder> = try {
        remindersStore().all()
    } catch (e: Exception) {
        Libre3Log.i("Reminders load failed: ${e.javaClass.simpleName}")
        emptyList()
    }

    // Stops a second reminder write.
    private var reminderWriting = false

    /**
     * Runs one reminder write on the reminder executor. The write returns the id of the reminder.
     * The reminder is planned again after the write. The screen changes only after both work.
     */
    private fun writeReminder(write: () -> Long, done: () -> Unit) {
        if (reminderWriting) return
        reminderWriting = true
        Libre3ReminderGraph.executor.execute {
            val ok = try {
                val id = write()
                Libre3ReminderGraph.controller(applicationContext).schedule(id, System.currentTimeMillis())
                true
            } catch (e: Exception) {
                Libre3Log.i("Reminder write failed: ${e.javaClass.simpleName}")
                false
            }
            runOnUiThread {
                reminderWriting = false
                if (ok) {
                    done()
                } else {
                    Toast.makeText(this@MainActivity, R.string.reminder_write_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Copies the saved switches and the availability into the settings state.
    private fun refreshHealthUi(availability: Libre3HealthAvailability) {
        healthUi = Libre3HealthUi(availability, healthPrefs.enabled, healthPrefs.showOthers)
    }

    // Runs one export off the main thread. A Toast then shows the result.
    private fun exportTo(uri: Uri, label: String, unit: String, doneText: Int, write: (OutputStream) -> Long) {
        lifecycleScope.launch(Dispatchers.IO) {
            val count = try {
                val out = contentResolver.openOutputStream(uri)
                if (out == null) null else write(out)
            } catch (e: Exception) {
                // The message can hold the Uri. Only the class name is logged.
                Libre3Log.i("Export of $label failed: ${e.javaClass.simpleName}")
                null
            }
            val text = if (count != null) {
                Libre3Log.i("Export of $label finished, $unit=$count")
                doneText
            } else {
                R.string.export_failed
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, text, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Counts the bytes that pass through, for the log line.
    private class CountingStream(out: OutputStream) : FilterOutputStream(out) {
        var count = 0L

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }

    private fun newScanFlow() = Libre3ScanFlow { Libre3KeyMaterialCheck.firstPairAvailable() }

    private fun openScan() {
        scanFlow = newScanFlow()
        scanState = scanFlow.start(nfcOn = true)
        readerUsed = true
        if (scanState.readerOn) enableReader()
    }

    private fun enableReader() {
        if (!scanFlow.state.readerOn) return
        val on = reader.enable(
            this,
            onResult = {
                scanState = scanFlow.onStored()
                startServiceIfReady()
            },
            onError = { failure, code, ended -> scanState = scanFlow.onFailed(failure, code, ended) },
        )
        if (!on) scanState = scanFlow.start(nfcOn = false)
    }

    private fun leaveScan() {
        if (readerUsed) reader.disable(this)
    }

    // D35: the tables are cached per process. A new process loads the imported material.
    private fun restartApp() {
        // Drop the sensor link first. The new process connects again later.
        Libre3SensorService.stop(this)
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        Runtime.getRuntime().exit(0)
    }

    private fun startServiceIfReady() {
        if (Libre3Permissions.missing(this).isEmpty() &&
            Libre3SensorService.graph.storedSensorAddress(this) != null
        ) {
            Libre3SensorService.start(this)
        }
    }
}
