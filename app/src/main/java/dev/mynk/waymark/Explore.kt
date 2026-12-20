package dev.mynk.waymark

import android.content.*
import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

@Composable
fun Explore(m: Planner, path: List<Point>, track: Track?, entry: Entry?, start: (Entry) -> Unit) {
    val ctx = LocalContext.current
    val o = m.options
    val c = MaterialTheme.colorScheme
    val phone = o.appleUI
    val session = Playback.session
    val previewing = m.preview != null
    val playing = previewing || session != null
    val fix = m.preview ?: Playback.fix
    val cursor = fix?.point ?: session?.entry?.points?.first() ?: m.selected
    val route = session?.entry?.route ?: (m.mode != 0)
    val valid = entry != null && (!route || (track?.length ?: 0.0) > 0.1)
    val paused = if (previewing) m.previewPaused else Playback.paused
    var layers by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(expanded) { expanded = false }
    var mode by remember { mutableStateOf(Routing.DRIVE) }
    var variants by remember { mutableStateOf(emptyList<RoadOption>()) }
    var roadDialog by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var draw by remember(m.mode, playing) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun control(action: String) {
        if (previewing) {
            if (action == "stop") m.stopPreview() else m.previewPaused = !m.previewPaused
        } else ctx.startService(Intent(ctx, Simulator::class.java).setAction(action))
    }
    val tick = feedback()
    val haze = rememberHazeState(blurEnabled = android.os.Build.VERSION.SDK_INT >= 31 && o.frost > 0)
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val nav = insets.calculateBottomPadding()
    val top = insets.calculateTopPadding()
    val left = insets.calculateLeftPadding(LocalLayoutDirection.current)
    val right = insets.calculateRightPadding(LocalLayoutDirection.current)
    fun togglePanel() { tick(); expanded = !expanded }
    val frosted = !o.lowPower && android.os.Build.VERSION.SDK_INT >= 31 && o.frost > 0 && LocalView.current.isHardwareAccelerated
    CompositionLocalProvider(LocalGlass provides if (frosted) haze else null) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > 660.dp && maxWidth > maxHeight
            val traySearch = phone && !expanded && !playing && !wide && maxHeight > 590.dp
            val side = if (wide && !expanded) 348.dp else 0.dp
            val space = maxHeight - nav - top
            val maxPanel = if (wide) space - 88.dp else (space * .55f).coerceAtMost(space - 216.dp)
            var covered by remember(wide) { mutableStateOf(302.dp) }
            val bottom = nav + if (wide && !expanded) 4.dp else covered
            MapPanel(m, session?.entry?.points ?: path, cursor, playing,
                PaddingValues(start = left, top = top + 74.dp, end = right + side, bottom = bottom),
                !playing && !loading, draw && m.mode == 1, session?.track ?: track) { point, name ->
                if (!playing && !loading) {
                    m.select(point, name)
                    tick()
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                c.background.copy(.72f), Color.Transparent), endY = with(density) { (top + 86.dp).toPx() })))
            Row(Modifier.padding(insets).padding(end = side).padding(horizontal = 14.dp, vertical = 12.dp)
                .align(Alignment.TopCenter).widthIn(max = 620.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                if (traySearch) Spacer(Modifier.weight(1f)) else Glass(Modifier.weight(1f), radius = 28, blur = true) {
                    Row(Modifier.fillMaxWidth().clickable(enabled = !playing && !loading) {
                        tick(); m.dialog = "search"
                    }.height(54.dp).padding(start = 16.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        WayIcon(if (playing) Icons.Rounded.Sensors else Icons.Rounded.Search,
                            if (playing) null else "Place or coordinates", Modifier.size(22.dp), tint = c.primary)
                        Text(when {
                            previewing -> "Preview only"
                            playing -> if (paused) "Playback paused" else "Mock GPS live"
                            else -> "Search places"
                        }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Glass(radius = if (phone) 19 else 28) {
                    Row(Modifier.height(54.dp).padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { tick(); layers = true }) {
                            WayIcon(Icons.Rounded.Layers, "Map styles", Modifier.size(22.dp), if (phone) c.primary else c.onSurface)
                        }
                        VerticalDivider(Modifier.height(19.dp))
                        IconButton(onClick = ::togglePanel) {
                            WayIcon(if (expanded) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                if (expanded) "Show controls" else "Expand map", Modifier.size(23.dp))
                        }
                    }
                }
            }

            var travel by remember { mutableFloatStateOf(0f) }
            val handle = Modifier.pointerInput(expanded) {
                detectVerticalDragGestures(
                    onDragCancel = { travel = 0f },
                    onDragEnd = {
                        if (travel > 34.dp.toPx() || travel < -24.dp.toPx()) togglePanel()
                        travel = 0f
                    }
                ) { event, amount ->
                    event.consume()
                    travel = (travel + amount).coerceIn(if (expanded) -80.dp.toPx() else 0f,
                        if (expanded) 0f else 122.dp.toPx())
                }
            }
            Column(Modifier.align(if (wide && !expanded) Alignment.BottomEnd else Alignment.BottomCenter)
                .padding(insets).widthIn(max = if (wide && !expanded) side else 525.dp).fillMaxWidth()
                .onSizeChanged { covered = with(density) { it.height.toDp() } }
                .padding(horizontal = if (phone) 9.dp else 12.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (expanded) {
                    Glass(Modifier.offset { IntOffset(0, travel.roundToInt()) }.then(handle), radius = 30) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = ::togglePanel) {
                                WayIcon(Icons.Rounded.KeyboardArrowUp, null)
                                Text(if (playing) "Playback" else "Controls")
                            }
                            if (playing) TextButton(onClick = { control("stop") }) {
                                WayIcon(Icons.Rounded.Stop, null, tint = c.error)
                                Text("Stop", color = c.error)
                            }
                        }
                    }
                } else {
                    Glass(Modifier.fillMaxWidth().heightIn(max = maxPanel.coerceAtLeast(100.dp))
                        .offset { IntOffset(0, travel.roundToInt()) }, radius = 30, blur = true) {
                        Column(Modifier.fillMaxWidth().animateContentSize(tween(o.duration))
                            .verticalScroll(rememberScrollState()).padding(horizontal = 15.dp).padding(bottom = 15.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.fillMaxWidth().height(23.dp).then(handle)
                                .clickable(onClickLabel = "Collapse panel", onClick = ::togglePanel),
                                contentAlignment = Alignment.Center) {
                                Box(Modifier.width(38.dp).height(4.dp).background(c.onSurface.copy(.30f), CircleShape))
                            }
                            if (traySearch) PhoneSearch(!loading) { tick(); m.dialog = "search" }
                            if (!playing) Choices(listOf("Point", "Route", "Circle"), m.mode,
                                listOf(Icons.Rounded.Place, Icons.Rounded.Route, Icons.Rounded.Radar)) {
                                if (!loading) m.mode = it
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (phone) {
                                    PhoneBadge(if (route) Icons.Rounded.Route else Icons.Rounded.Place,
                                        if (route) Color(0xff6c58ed) else Color(0xffff4059))
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val pinLabel = when {
                                        paused -> "Paused"
                                        previewing -> "Preview  /  no GPS output"
                                        playing -> "Live  /  mock GPS"
                                        m.mode == 1 -> "${path.size} points  /  ${distanceLabel(track?.length ?: 0.0, o.miles)}"
                                        m.mode == 2 -> "Centre  /  ${distanceLabel(track?.length ?: 0.0, o.miles)} loop"
                                        else -> m.selectedTitle ?: "Selected pin"
                                    }
                                    if (phone) Text(pinLabel, style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis) else Caption(pinLabel)
                                    Text(cursor.label(), fontFamily = numberFont, fontSize = if (phone) 14.sp else 16.sp,
                                        color = if (phone) c.onSurfaceVariant else c.onSurface,
                                        fontWeight = if (phone) FontWeight.Normal else FontWeight.SemiBold,
                                        letterSpacing = if (phone) 0.sp else (-.55).sp,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    ctx.getSystemService(android.content.ClipboardManager::class.java)
                                        .setPrimaryClip(ClipData.newPlainText("Coordinates", cursor.label()))
                                    ctx.message("Coordinates copied")
                                }) { WayIcon(Icons.Rounded.ContentCopy, "Copy coordinates", Modifier.size(19.dp), tint = c.onSurfaceVariant) }
                                if (!playing) IconButton(enabled = valid && !loading, onClick = { tick(); m.dialog = "save" }) {
                                    WayIcon(Icons.Rounded.BookmarkAdd, "Save", tint = if (valid) c.primary else c.outline)
                                }
                            }
                            if (!playing && m.mode == 1) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton(onClick = {
                                        m.edit(m.stops + m.selected)
                                    }, enabled = !loading && m.stops.size < 5000 && m.selected != m.stops.lastOrNull(),
                                        modifier = Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) {
                                        WayIcon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                        Text("Add point")
                                    }
                                    IconButton(onClick = {
                                        m.stops = m.original ?: m.stops.dropLast(1); m.original = null
                                    }, enabled = (path.isNotEmpty() || m.original != null) && !loading) { WayIcon(Icons.AutoMirrored.Rounded.Undo, "Undo") }
                                    IconButton(onClick = { m.edit(m.stops.reversed()) },
                                        enabled = valid && !loading) { WayIcon(Icons.Rounded.SwapHoriz, "Reverse route") }
                                    IconButton(onClick = { roadDialog = true },
                                        enabled = o.online && path.size >= 2 && !loading) { WayIcon(Icons.AutoMirrored.Rounded.AltRoute, "Follow roads") }
                                    IconButton(onClick = { m.edit(emptyList()) },
                                        enabled = path.isNotEmpty() && !loading) { WayIcon(Icons.Rounded.Clear, "Clear route") }
                                }
                                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                else Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { draw = !draw }) {
                                        WayIcon(if (draw) Icons.Rounded.Check else Icons.Rounded.Gesture, null, Modifier.size(19.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (draw) "Done" else "Draw")
                                    }
                                    Text(if (draw) "Draw a new route in one stroke. Undo restores the draft."
                                        else if (!valid) "Tap the map, then add each point."
                                        else if (path.size > 25) "Drag either endpoint to move it."
                                        else "Drag a waypoint to move it.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (!playing && m.mode == 2) {
                                Text("Drag the edge to resize or the centre to move.", style = MaterialTheme.typography.bodySmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Radius · ${distanceLabel(o.radius.toDouble(), o.miles)}", style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.width(12.dp))
                                    Rail(o.radius / 25, 1..200, "Radius", Modifier.weight(1f)) {
                                        o.radius = it * 25
                                    }
                                }
                            }
                            if (session != null && Playback.signal.isNotEmpty()) {
                                Text(Playback.signal, style = MaterialTheme.typography.labelMedium,
                                    color = if (Playback.signal == "Google location live") c.primary else c.onSurfaceVariant)
                            }
                            if (playing && route) {
                                val percent = (fix?.fraction ?: 0f).coerceIn(0f, 1f)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    val speed = (session?.options ?: o).speedText
                                    Text(if (paused) "Paused" else if (previewing) "Preview · 20 s max" else speed,
                                        modifier = if (paused || previewing) Modifier else Modifier.clickable(
                                            onClickLabel = "Open playback settings"
                                        ) { m.openSettings(SettingsSection.PLAYBACK) },
                                        fontFamily = numberFont, fontWeight = FontWeight.SemiBold, color = c.primary)
                                    Text("${(percent * 100).roundToInt()}%", fontFamily = numberFont, fontSize = 13.sp)
                                }
                                LinearProgressIndicator(progress = { percent }, modifier = Modifier.fillMaxWidth(),
                                    trackColor = c.onSurface.copy(.12f))
                            }
                            if (!playing) {
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .clickable(onClickLabel = if (route) "Open playback settings" else "Open location signal settings") {
                                        m.openSettings(if (route) SettingsSection.PLAYBACK else SettingsSection.SIGNAL)
                                    }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    WayIcon(Icons.Rounded.Tune, null, Modifier.size(16.dp), tint = c.primary)
                                    Spacer(Modifier.width(7.dp))
                                    Text(if (route) "${o.speedText}    ·    ${if (o.loop) "Loop" else "Once"}    ·    ${o.tickMs} ms"
                                        else "±${o.accuracy} m    ·    Alt ${o.altitude} m    ·    ${o.tickMs} ms",
                                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (playing) {
                                    if (route) Action(if (paused) "Resume" else "Pause",
                                        if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        Modifier.weight(1f)) { control("toggle") }
                                    Action("Stop", Icons.Rounded.Stop, Modifier.weight(1f), danger = true) { control("stop") }
                                } else {
                                    if (route) Action("Preview", Icons.Rounded.Visibility, Modifier.weight(.88f),
                                        valid && !loading, secondary = true) { m.preview = track!!.at(0.0, false) }
                                    Action(if (route) "Start route" else "Start simulation", Icons.Rounded.PlayArrow,
                                        Modifier.weight(1.15f), valid && !loading) { entry?.let(start) }
                                }
                            }
                        }
                    }
                    Dock(m, playing, if (phone) Modifier.padding(horizontal = 12.dp) else Modifier)
                }
            }
        }
    }
    if (layers) MapSheet(m) { layers = false }
    if (variants.isNotEmpty()) WayDialog(onDismissRequest = { variants = emptyList() },
        title = { Text("Choose a route") }, text = {
            Column {
                for ((index, item) in variants.withIndex()) {
                    TextButton(onClick = {
                        m.edit(item.line)
                        variants = emptyList()
                        draw = false
                    }) { Text("Route ${index+1} · " + distanceLabel(item.length, o.miles)) }
                }
            }
        }, confirmButton = { TextButton(onClick = { variants = emptyList() }) { Text("Cancel") } })
    if (roadDialog) WayDialog(scrolls = true, onDismissRequest = { roadDialog = false },
        title = { Text("Follow roads?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Choices(Routing.entries.map { it.label }, mode.ordinal) { mode = Routing.entries[it] }
                val provider = if (mode == Routing.DRIVE) "the OSRM demo" else "FOSSGIS (routing.openstreetmap.de)"
                val amount = if (path.size > 25) "25 sampled points from this draft" else "${path.size} waypoints"
                Text("Send $amount to $provider? The service may log coordinates. Undo restores the original route.")
                Text("Routing by OSRM · © OpenStreetMap contributors", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.openstreetmap.org/fixthemap"))) }
                }) { Text("Fix the map") }
            }
        },
        confirmButton = { TextButton(onClick = {
            roadDialog = false
            val now = SystemClock.elapsedRealtime()
            if (now - m.lastRequest < 1500) {
                ctx.message("Please wait a moment and try again.")
                return@TextButton
            }
            m.lastRequest = now
            loading = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { roadRoutes(path.sampleStops(25), mode) }
                    if (m.mode == 1 && m.stops === path && o.online) {
                        if (result.size > 1) variants = result
                        else { m.edit(result.single().line); draw = false }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { ctx.message("No road route available. Your draft is unchanged.") }
                finally { loading = false }
            }
        }) { Text("Get route") } },
        dismissButton = { TextButton(onClick = { roadDialog = false }) { Text("Cancel") } })
}
