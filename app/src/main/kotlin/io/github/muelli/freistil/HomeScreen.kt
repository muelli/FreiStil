// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.service.Libre3SensorService
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3GraphGeometry
import io.github.muelli.freistil.ui.Libre3GraphPoint
import io.github.muelli.freistil.ui.Libre3GraphSpan
import io.github.muelli.freistil.ui.Libre3GraphWindow
import io.github.muelli.freistil.ui.Libre3HomeUi
import io.github.muelli.freistil.ui.Libre3TrendGlyph
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

private const val HOUR_MS = 3_600_000L
private const val Y_MIN_MGDL = 40.0
private const val Y_FLOOR_MGDL = 300.0

/** Draws the home screen. The state is computed before this call. */
@Composable
fun HomeScreen(
    ui: Libre3HomeUi,
    modifier: Modifier = Modifier,
    onScan: () -> Unit = {},
    onSettings: () -> Unit = {},
    // D87: opens the statistics screen.
    onStatistics: () -> Unit = {},
    // Opens the sensor details.
    onSensorInfo: () -> Unit = {},
    // Opens the logbook.
    onLogbook: () -> Unit = {},
    onWindow: (Libre3GraphWindow) -> Unit = {},
    // D73: the demo shows a banner and no scan button.
    demo: Boolean = false,
    // Off beside the statistics pane.
    showStatistics: Boolean = true,
    // Off with bar or rail (D117).
    showTopButtons: Boolean = true,
) {
    // Null hides every scan button.
    val scan: (() -> Unit)? = onScan.takeUnless { demo }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            TopRow(onLogbook, onSensorInfo, onStatistics, onSettings, showStatistics, ui.hasSensor, showTopButtons)
            if (demo) DemoBanner()
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (ui.hasSensor) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        if (maxWidth >= 600.dp) {
                            WideLayout(ui, scan, onWindow)
                        } else {
                            NarrowLayout(ui, scan, onWindow)
                        }
                    }
                } else {
                    NoSensorLayout(scan)
                }
            }
        }
    }
}

@Composable
private fun TopRow(
    onLogbook: () -> Unit,
    onSensorInfo: () -> Unit,
    onStatistics: () -> Unit,
    onSettings: () -> Unit,
    showStatistics: Boolean,
    showSensorInfo: Boolean,
    showTopButtons: Boolean,
) {
    val logbook = stringResource(R.string.home_logbook)
    val sensorInfo = stringResource(R.string.home_sensor_info)
    val statistics = stringResource(R.string.home_statistics)
    val settings = stringResource(R.string.home_settings)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        if (showTopButtons) {
            FreiStilIconButton(
                icon = R.drawable.ic_symbol_edit_note,
                label = logbook,
                onClick = onLogbook,
            )
            if (showSensorInfo) {
                FreiStilIconButton(
                    icon = R.drawable.ic_symbol_info,
                    label = sensorInfo,
                    onClick = onSensorInfo,
                )
            }
            if (showStatistics) {
                FreiStilIconButton(
                    icon = R.drawable.ic_symbol_bar_chart,
                    label = statistics,
                    onClick = onStatistics,
                )
            }
            FreiStilIconButton(
                icon = R.drawable.ic_symbol_settings,
                label = settings,
                onClick = onSettings,
            )
        }
    }
}

@Composable
private fun DemoBanner() {
    Text(
        stringResource(R.string.demo_banner),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(12.dp),
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun NoSensorLayout(onScan: (() -> Unit)?) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.no_sensor), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(16.dp))
        if (onScan != null) {
            Button(onClick = onScan) { Text(stringResource(R.string.home_scan_sensor)) }
            Spacer(modifier = Modifier.height(16.dp))
        }
        SafetyNotice()
    }
}

/** Wide window: value and status on the left, graph on the right. */
@Composable
private fun WideLayout(ui: Libre3HomeUi, onScan: (() -> Unit)?, onWindow: (Libre3GraphWindow) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // The value takes its own width, so it fits a narrow pane.
            Column(
                modifier = Modifier.widthIn(max = 320.dp).fillMaxHeight().padding(end = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ValueBlock(ui)
                StatusBlock(ui)
            }
            GraphPanel(ui, onWindow, wide = true, modifier = Modifier.weight(1f).fillMaxHeight())
        }
        if (onScan != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ScanButton(onScan)
        }
        Spacer(modifier = Modifier.height(8.dp))
        SafetyNotice()
    }
}

/** Narrow window: one scrolling column. */
@Composable
private fun NarrowLayout(ui: Libre3HomeUi, onScan: (() -> Unit)?, onWindow: (Libre3GraphWindow) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ValueBlock(ui)
        StatusBlock(ui)
        GraphPanel(ui, onWindow, wide = false, modifier = Modifier.fillMaxWidth())
        if (onScan != null) ScanButton(onScan)
        SafetyNotice()
    }
}

@Composable
private fun ValueBlock(ui: Libre3HomeUi) {
    val value = ui.value
    if (value != null) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                value,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp, lineHeight = 104.sp),
            )
            Text(Libre3GlucoseFormat.label(ui.unit), style = MaterialTheme.typography.titleMedium, softWrap = false)
            ui.trend?.let { TrendGlyph(it) }
        }
    } else {
        Text(
            stringResource(R.string.home_no_value),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TrendGlyph(trend: Libre3Trend) {
    val (glyph, nameRes) = Libre3TrendGlyph.of(trend) ?: return
    val name = stringResource(nameRes)
    Text(
        glyph,
        style = MaterialTheme.typography.headlineLarge,
        modifier = Modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun StatusBlock(ui: Libre3HomeUi) {
    val stateColor = if (ui.phase == Phase.FAILED) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(ageText(ui.ageMinutes), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(Libre3SensorService.textFor(ui.phase)),
            style = MaterialTheme.typography.titleMedium,
            color = stateColor,
        )
        ui.warmupRemainingMinutes?.let {
            Text(stringResource(R.string.warmup_remaining, it), style = MaterialTheme.typography.bodyLarge)
        }
        ui.sensorRemainingMinutes?.let {
            Text(sensorEndText(it), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
// Shows the largest whole unit.
internal fun sensorEndText(minutes: Int): String = when {
    minutes <= 0 -> stringResource(R.string.sensor_ended)
    minutes >= 1440 -> (minutes / 1440).let { pluralStringResource(R.plurals.sensor_ends_days, it, it) }
    minutes >= 60 -> (minutes / 60).let { pluralStringResource(R.plurals.sensor_ends_hours, it, it) }
    else -> pluralStringResource(R.plurals.sensor_ends_minutes, minutes, minutes)
}

@Composable
private fun ageText(minutes: Int?): String = when {
    minutes == null -> stringResource(R.string.reading_none)
    minutes == 0 -> stringResource(R.string.reading_age_now)
    minutes in 1..119 -> stringResource(R.string.reading_age_minutes, minutes)
    else -> stringResource(R.string.reading_age_hours, minutes / 60)
}

@Composable
private fun ScanButton(onScan: () -> Unit) {
    OutlinedButton(onClick = onScan) { Text(stringResource(R.string.home_scan_sensor)) }
}

@Composable
private fun SafetyNotice() {
    Text(
        stringResource(R.string.safety_notice),
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
    )
}

/**
 * The marker line, the graph and the span and scroll controls (D48).
 * One finger selects. Two fingers scroll (D93, D99).
 */
@Composable
private fun GraphPanel(
    ui: Libre3HomeUi,
    onWindow: (Libre3GraphWindow) -> Unit,
    wide: Boolean,
    modifier: Modifier,
) {
    val window = Libre3GraphWindow(ui.graphSpan, if (ui.graphLive) null else ui.graphToMs)
    var selected by remember { mutableStateOf<Libre3GraphPoint?>(null) }
    val marked = selected?.takeIf { it.timestampMs in ui.graphFromMs..ui.graphToMs }
    Column(modifier = modifier) {
        Text(if (marked != null) graphMarker(marked, ui) else "", style = MaterialTheme.typography.labelLarge)
        GlucoseGraph(
            ui = ui,
            window = window,
            selected = selected,
            onSelect = { selected = it },
            onWindow = onWindow,
            modifier = if (wide) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(240.dp),
        )
        // Names the muted line. Shown only when other apps have points in the window.
        if (ui.otherGraph.isNotEmpty()) {
            Text(
                stringResource(R.string.graph_other_apps),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Libre3GraphSpan.H3, Libre3GraphSpan.H6, Libre3GraphSpan.H12, Libre3GraphSpan.H24)
                .forEach { span ->
                    FilterChip(
                        selected = span == ui.graphSpan,
                        onClick = {
                            val next = Libre3GraphGeometry.pan(
                                Libre3GraphWindow(span, window.endMs),
                                0L,
                                ui.nowMs,
                                ui.oldestMs,
                            )
                            if (next != window) onWindow(next)
                        },
                        label = { Text(stringResource(R.string.graph_span_hours, span.ms / HOUR_MS)) },
                    )
                }
        }
        if (!ui.graphLive) {
            TextButton(onClick = { onWindow(Libre3GraphWindow(ui.graphSpan, null)) }) {
                Text(stringResource(R.string.graph_now))
            }
        }
    }
}

@Composable
private fun graphMarker(point: Libre3GraphPoint, ui: Libre3HomeUi): String {
    // The configuration locale is observed. Locale.getDefault() is not.
    val locale = LocalConfiguration.current.locales[0]
    val clock = SimpleDateFormat("HH:mm", locale).apply { timeZone = TimeZone.getDefault() }
    return stringResource(
        R.string.graph_marker,
        clock.format(Date(point.timestampMs)),
        Libre3GlucoseFormat.format(point.glucoseMgdl, ui.unit, locale),
        Libre3GlucoseFormat.label(ui.unit),
    )
}

/** Glucose graph. The axis, grid and labels are drawn on a Canvas. */
@Composable
private fun GlucoseGraph(
    ui: Libre3HomeUi,
    window: Libre3GraphWindow,
    selected: Libre3GraphPoint?,
    onSelect: (Libre3GraphPoint?) -> Unit,
    onWindow: (Libre3GraphWindow) -> Unit,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val dotColor = FreiStilTheme.chartColors.primary
    // A faint band, so the grid and curve stay readable.
    val bandColor = FreiStilTheme.chartColors.primary.copy(alpha = 0.12f)
    // Muted, so the other apps' line stays behind the own points.
    val otherColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val markColor = MaterialTheme.colorScheme.onSurfaceVariant
    val scheme = FreiStilTheme.chartColors
    val description = stringResource(R.string.graph_description)
    val density = LocalDensity.current
    val leftPx = with(density) { 44.dp.toPx() }
    val insetPx = with(density) { 16.dp.toPx() }
    var canvasWidth by remember { mutableFloatStateOf(0f) }
    // Drawn shift during a two-finger drag (D99).
    var shiftPx by remember { mutableFloatStateOf(0f) }

    // Gesture coroutines keep their first values. These states give the latest ones.
    val currentUi by rememberUpdatedState(ui)
    val currentWindow by rememberUpdatedState(window)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnWindow by rememberUpdatedState(onWindow)

    fun timeAtX(x: Float): Long {
        val plotWidth = canvasWidth - leftPx - insetPx
        return Libre3GraphGeometry.timeAt(x - leftPx, plotWidth, currentUi.graphFromMs, currentUi.graphToMs)
    }

    fun pointAt(x: Float): Libre3GraphPoint? = Libre3GraphGeometry.nearest(currentUi.graph, timeAtX(x))

    fun move(forward: Boolean) {
        val u = currentUi
        val current = currentSelected
        val next = Libre3GraphGeometry.step(u.graph, current, forward) ?: return
        if (current != null && next == current) {
            // At an end of the readings. Scroll half a window instead.
            val half = u.graphSpan.ms / 2
            val moved = Libre3GraphGeometry.pan(currentWindow, if (forward) -half else half, u.nowMs, u.oldestMs)
            if (moved != currentWindow) currentOnWindow(moved)
        } else {
            onSelect(next)
        }
    }

    fun zoomAt(zoomIn: Boolean, centreMs: Long) {
        val u = currentUi
        val next = Libre3GraphGeometry.zoom(currentWindow, zoomIn, centreMs, u.nowMs, u.oldestMs)
        if (next != currentWindow) currentOnWindow(next)
    }

    fun zoomByKey(zoomIn: Boolean) {
        // Zoom at the selected point, or at the middle.
        val end = currentWindow.endMs ?: currentUi.nowMs
        zoomAt(zoomIn, currentSelected?.timestampMs ?: (end - currentWindow.span.ms / 2))
    }

    fun panByWheel(dx: Float) {
        val u = currentUi
        // One step is one twelfth of the span. Pan takes back-in-time as positive.
        val back = (-dx.toDouble() * currentWindow.span.ms / 12).toLong()
        val moved = Libre3GraphGeometry.pan(currentWindow, back, u.nowMs, u.oldestMs)
        if (moved != currentWindow) currentOnWindow(moved)
    }

    Canvas(
        modifier
            // The plot width is needed by the gestures. Keep it in state.
            .onSizeChanged { canvasWidth = it.width.toFloat() }
            .semantics { contentDescription = description }
            // Keys go before focusable. The keyboard moves the marker.
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        move(forward = false)
                        true
                    }
                    Key.DirectionRight -> {
                        move(forward = true)
                        true
                    }
                    Key.Minus, Key.NumPadSubtract -> {
                        zoomByKey(zoomIn = false)
                        true
                    }
                    Key.Equals, Key.Plus, Key.NumPadAdd -> {
                        zoomByKey(zoomIn = true)
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            // Runs before drag.
            .pointerInput(Unit) {
                awaitEachGesture {
                    var scale = 1f
                    var panPx = 0f
                    var done = false
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) {
                            scale *= event.calculateZoom()
                            panPx += event.calculatePan().x
                            // One snap per gesture. Later pinch steps do not change the span.
                            val snap = scale >= Libre3GraphGeometry.ZOOM_IN_FACTOR ||
                                scale <= Libre3GraphGeometry.ZOOM_OUT_FACTOR
                            if (!done && snap) {
                                done = true
                                shiftPx = 0f
                                val u = currentUi
                                val plotWidth = canvasWidth - leftPx - insetPx
                                val centreMs = Libre3GraphGeometry.timeAt(
                                    event.calculateCentroid().x - leftPx, plotWidth, u.graphFromMs, u.graphToMs,
                                )
                                val zoomIn = scale > 1f
                                val next = Libre3GraphGeometry.zoom(currentWindow, zoomIn, centreMs, u.nowMs, u.oldestMs)
                                if (next != currentWindow) currentOnWindow(next)
                            }
                            if (!done) {
                                val u = currentUi
                                val current = currentWindow
                                val plotWidth = canvasWidth - leftPx - insetPx
                                fun end(w: Libre3GraphWindow) = w.endMs ?: u.nowMs
                                // Refused pans draw no shift.
                                shiftPx = if (plotWidth > 0f) {
                                    val moved = Libre3GraphGeometry.pan(
                                        current, (panPx / plotWidth * u.graphSpan.ms).toLong(), u.nowMs, u.oldestMs,
                                    )
                                    (end(current) - end(moved)).toFloat() / u.graphSpan.ms * plotWidth
                                } else {
                                    0f
                                }
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    // At lift.
                    shiftPx = 0f
                    // Pan on lift unless a pinch snapped.
                    val plotWidth = canvasWidth - leftPx - insetPx
                    if (!done && plotWidth > 0f) {
                        val u = currentUi
                        val current = currentWindow
                        // Positive pan goes back in time.
                        val moved = Libre3GraphGeometry.pan(
                            current, (panPx / plotWidth * u.graphSpan.ms).toLong(), u.nowMs, u.oldestMs,
                        )
                        if (moved != current) currentOnWindow(moved)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onSelect(pointAt(it.x)) })
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.first()
                        // Only the mouse hovers. Touch moves belong to the drag.
                        val hover = event.type == PointerEventType.Move || event.type == PointerEventType.Enter
                        if (hover && change.type == PointerType.Mouse) onSelect(pointAt(change.position.x))
                    }
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val change = event.changes.first()
                        val delta = change.scrollDelta
                        // Ctrl zooms. Wheel up zooms in.
                        if (event.keyboardModifiers.isCtrlPressed) {
                            if (delta.y != 0f) {
                                zoomAt(delta.y < 0f, timeAtX(change.position.x))
                                event.changes.forEach { it.consume() }
                            }
                        } else if (abs(delta.x) > abs(delta.y)) {
                            // Mostly vertical: the page scrolls.
                            panByWheel(delta.x)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                // One finger selects (D93).
                detectHorizontalDragGestures(
                    onDragStart = { onSelect(pointAt(it.x)) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSelect(pointAt(change.position.x))
                    },
                )
            },
    ) {
        val left = leftPx
        val right = size.width - insetPx
        val top = 8.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        // The scale fits both lines, so other apps' points are not cut off.
        val peak = (ui.graph + ui.otherGraph).maxOfOrNull { it.glucoseMgdl } ?: 0
        val yMax = maxOf(Y_FLOOR_MGDL, peak + 20.0)
        val span = (ui.graphToMs - ui.graphFromMs).coerceAtLeast(1L).toFloat()
        fun x(ms: Long): Float = left + (ms - ui.graphFromMs) / span * (right - left)
        fun y(mgdl: Double): Float =
            top + ((yMax - mgdl) / (yMax - Y_MIN_MGDL)).toFloat() * (bottom - top)

        val gridMgdl = if (ui.unit == Libre3GlucoseUnit.MGDL) {
            listOf(100.0, 200.0, 300.0)
        } else {
            listOf(5.0, 10.0, 15.0).map { it * Libre3GlucoseFormat.MMOLL_TO_MGDL }
        }
        // Drawn under the grid.
        ui.target?.let { band ->
            clipRect(left, top, right, bottom) {
                val bandTop = y(band.last.toDouble())
                drawRect(
                    bandColor,
                    topLeft = Offset(left, bandTop),
                    size = Size(right - left, y(band.first.toDouble()) - bandTop),
                )
            }
        }
        gridMgdl.filter { it <= yMax }.forEach { mgdl ->
            val lineY = y(mgdl)
            drawLine(gridColor, Offset(left, lineY), Offset(right, lineY), strokeWidth = 1.dp.toPx())
            val text = Libre3GlucoseFormat.format(mgdl.roundToInt(), ui.unit, Locale.getDefault())
            val layout = measurer.measure(text, labelStyle)
            drawText(
                layout,
                topLeft = Offset(left - 6.dp.toPx() - layout.size.width, lineY - layout.size.height / 2f),
            )
        }

        // Marks stay under the curve.
        clipRect(left, top, right, bottom) {
            val half = 3.dp.toPx()
            val height = 6.dp.toPx()
            ui.noteMarks.forEach { mark ->
                val cx = x(mark.timestampMs) + shiftPx
                val path = Path().apply {
                    moveTo(cx, bottom - height)
                    lineTo(cx + half, bottom)
                    lineTo(cx - half, bottom)
                    close()
                }
                drawPath(path, noteMarkColor(mark.kind, scheme))
            }
        }

        // Clip the points to the plot.
        clipRect(left, top, right, bottom) {
            // Other apps' points go first, so the own points draw on top.
            ui.otherGraph.forEach { point ->
                drawCircle(
                    otherColor,
                    radius = 1.5.dp.toPx(),
                    center = Offset(x(point.timestampMs) + shiftPx, y(point.glucoseMgdl.toDouble())),
                )
            }
            ui.graph.forEach { point ->
                drawCircle(
                    dotColor,
                    radius = 2.dp.toPx(),
                    center = Offset(x(point.timestampMs) + shiftPx, y(point.glucoseMgdl.toDouble())),
                )
            }
        }

        selected?.takeIf { it.timestampMs in ui.graphFromMs..ui.graphToMs }?.let { point ->
            val lineX = x(point.timestampMs) + shiftPx
            drawLine(markColor, Offset(lineX, top), Offset(lineX, bottom), strokeWidth = 1.dp.toPx())
        }

        if (ui.graphToMs > ui.graphFromMs) {
            val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                timeZone = TimeZone.getDefault()
            }
            threeHourMarks(ui.graphFromMs, ui.graphToMs).forEach { mark ->
                val layout = measurer.measure(clock.format(Date(mark)), labelStyle)
                drawText(
                    layout,
                    topLeft = Offset(x(mark) - layout.size.width / 2f, bottom + 4.dp.toPx()),
                )
            }
        }
    }
}

// Each kind of note has its own theme colour on the graph.
private fun noteMarkColor(kind: Libre3NoteKind, scheme: ColorScheme): Color = when (kind) {
    Libre3NoteKind.FOOD -> scheme.tertiary
    Libre3NoteKind.RAPID_INSULIN, Libre3NoteKind.LONG_INSULIN -> scheme.primary
    Libre3NoteKind.EXERCISE -> scheme.secondary
    Libre3NoteKind.NOTE -> scheme.onSurfaceVariant
}

/** Whole hours in local time, where the local hour is a multiple of 3. */
private fun threeHourMarks(fromMs: Long, toMs: Long): List<Long> {
    val zone = TimeZone.getDefault()
    val marks = mutableListOf<Long>()
    var t = -Math.floorDiv(-fromMs, HOUR_MS) * HOUR_MS
    while (t <= toMs) {
        val localHour = Math.floorMod(t + zone.getOffset(t), 24 * HOUR_MS) / HOUR_MS
        if (localHour % 3 == 0L) marks += t
        t += HOUR_MS
    }
    return marks
}

