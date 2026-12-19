package dev.mynk.waymark

import android.content.*
import android.os.SystemClock
import androidx.compose.animation.*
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

@Composable
fun Choices(labels: List<String>, selected: Int, change: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(c.surfaceVariant).padding(4.dp)) {
        labels.forEachIndexed { i, label ->
            val active = selected == i
            val color by animateColorAsState(if (active) c.primary else c.surfaceVariant, label = "Selection")
            Box(Modifier.weight(1f).clip(CircleShape).background(color)
                .clickable { change(i) }.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                Text(label, color = if (active) c.onPrimary else c.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Explore(m: Planner, path: List<Point>, track: Track?, entry: Entry?, start: (Entry) -> Unit) {
    val ctx = LocalContext.current
    val feedback = LocalHapticFeedback.current
    val o = m.options
    val c = MaterialTheme.colorScheme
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
    var roadDialog by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun control(action: String) {
        if (previewing) {
            if (action == "stop") m.stopPreview() else m.previewPaused = !m.previewPaused
        } else ctx.startService(Intent(ctx, Simulator::class.java).setAction(action))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 640.dp && maxWidth > maxHeight
        val maxPanel = if (wide) maxHeight else maxHeight * 0.55f
        @Composable fun atlas(modifier: Modifier) {
            Box(modifier) {
                MapPanel(m, session?.entry?.points ?: path, cursor, playing) { point ->
                    if (!playing && !loading) {
                        m.selected = point
                        if (o.haptics) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                Surface(Modifier.padding(14.dp).fillMaxWidth(), CircleShape, shadowElevation = 5.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 5.dp)) {
                        Row(Modifier.weight(1f).clickable(enabled = !playing && !loading) { m.dialog = "search" }
                            .heightIn(min = 56.dp).padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(if (playing) Icons.Rounded.Sensors else Icons.Rounded.Search, null, tint = c.primary)
                            Text(when {
                                previewing -> "Preview only · 20 s max"
                                playing -> "Mock location active"
                                else -> "Place or coordinates"
                            }, Modifier.weight(1f), color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { layers = true }) {
                            Icon(Icons.Rounded.Layers, "Map styles", tint = c.primary)
                        }
                        IconButton(onClick = { expanded = !expanded }) {
                            Icon(if (expanded) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                if (expanded) "Show controls" else "Expand map")
                        }
                    }
                }
                if (expanded && playing) {
                    Button(onClick = { control("stop") },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.error)) {
                        Icon(Icons.Rounded.Stop, null)
                        Text("Stop")
                    }
                }
            }
        }
        @Composable fun panel(modifier: Modifier) {
            Surface(modifier.heightIn(max = maxPanel), color = c.surface) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!playing) Choices(listOf("Point", "Route", "Circle"), m.mode) {
                        if (!loading) m.mode = it
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(when {
                                paused -> "PAUSED"
                                previewing -> "PREVIEW  /  NO GPS OUTPUT"
                                playing -> "LIVE  /  MOCK GPS"
                                m.mode == 1 -> "${path.size} POINTS  /  ${distanceLabel(track?.length ?: 0.0, o.miles)}"
                                m.mode == 2 -> "CENTRE  /  ${distanceLabel(track?.length ?: 0.0, o.miles)} LOOP"
                                else -> "SELECTED LOCATION"
                            }, style = MaterialTheme.typography.labelSmall, color = c.primary,
                                fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text(cursor.label(), fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = {
                            ctx.getSystemService(android.content.ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("Coordinates", cursor.label()))
                            ctx.message("Coordinates copied")
                        }) { Icon(Icons.Rounded.ContentCopy, "Copy coordinates", Modifier.size(20.dp)) }
                        if (!playing) IconButton(enabled = valid && !loading, onClick = { m.dialog = "save" }) {
                            Icon(Icons.Rounded.BookmarkAdd, "Save", tint = if (valid) c.primary else c.outline)
                        }
                    }
                    if (!playing && m.mode == 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(onClick = {
                                m.stops = m.stops + m.selected
                                m.original = null
                            }, enabled = !loading && m.stops.size < 5000 && m.selected != m.stops.lastOrNull(),
                                modifier = Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                Text("Add point")
                            }
                            IconButton(onClick = {
                                m.stops = m.original ?: m.stops.dropLast(1); m.original = null
                            }, enabled = (path.isNotEmpty() || m.original != null) && !loading) { Icon(Icons.AutoMirrored.Rounded.Undo, "Undo") }
                            IconButton(onClick = { m.stops = m.stops.reversed(); m.original = null },
                                enabled = valid && !loading) { Icon(Icons.Rounded.SwapHoriz, "Reverse route") }
                            IconButton(onClick = { roadDialog = true },
                                enabled = o.online && path.size in 2..25 && !loading) { Icon(Icons.AutoMirrored.Rounded.AltRoute, "Follow roads") }
                            IconButton(onClick = { m.original = m.stops; m.stops = emptyList() },
                                enabled = path.isNotEmpty() && !loading) { Icon(Icons.Rounded.Clear, "Clear route") }
                        }
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else if (!valid) Text("Tap the map, then add each point. Add at least two.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!playing && m.mode == 2) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Radius · ${distanceLabel(o.radius.toDouble(), o.miles)}", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(12.dp))
                            Slider(o.radius.toFloat(), { o.radius = (it / 25).roundToInt() * 25 },
                                valueRange = 25f..5000f, modifier = Modifier.weight(1f))
                        }
                    }
                    if (session != null && Playback.signal.isNotEmpty()) {
                        Text(Playback.signal, style = MaterialTheme.typography.labelMedium,
                            color = if (Playback.signal == "Google location live") c.primary else c.onSurfaceVariant)
                    }
                    if (playing && route) LinearProgressIndicator(progress = { fix?.fraction ?: 0f },
                        modifier = Modifier.fillMaxWidth())
                    if (!playing) {
                        Row(Modifier.fillMaxWidth().clickable { m.tab = 2 }, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tune, null, Modifier.size(17.dp), tint = c.primary)
                            Spacer(Modifier.width(7.dp))
                            Text(if (route) "${o.speedText}   ·   ${if (o.loop) "Loop" else "Once"}   ·   ${o.tickMs} ms"
                                else "±${o.accuracy} m   ·   Altitude ${o.altitude} m   ·   ${o.tickMs} ms",
                                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (playing) {
                            if (route) FilledTonalButton(onClick = { control("toggle") }, Modifier.weight(1f).heightIn(min = 50.dp)) {
                                Text(if (paused) "Resume" else "Pause")
                            }
                            Button(onClick = { control("stop") }, Modifier.weight(1f).heightIn(min = 50.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.error)) {
                                Icon(Icons.Rounded.Stop, null); Text("Stop")
                            }
                        } else {
                            if (route) OutlinedButton(enabled = valid && !loading,
                                onClick = { m.preview = track!!.at(0.0, false) }, modifier = Modifier.heightIn(min = 50.dp)) {
                                Text("Preview")
                            }
                            Button(enabled = valid && !loading, onClick = { entry?.let(start) },
                                modifier = Modifier.weight(1f).heightIn(min = 50.dp), contentPadding = PaddingValues(8.dp)) {
                                Icon(Icons.Rounded.PlayArrow, null)
                                Text(if (route) "Start route" else "Start simulation", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        if (wide) Row { atlas(Modifier.weight(1f).fillMaxHeight()); if (!expanded) panel(Modifier.width(345.dp)) }
        else Column { atlas(Modifier.weight(1f).fillMaxWidth()); if (!expanded) panel(Modifier.fillMaxWidth()) }
    }
    if (layers) AlertDialog(onDismissRequest = { layers = false }, title = { Text("Map style") },
        text = {
            Column {
                val descriptions = listOf("Match app theme", "Colour streets and landmarks", "Simplified streets", "Low-light colours")
                (listOf("Auto") + BaseMap.entries.map { it.title }).forEachIndexed { i, name ->
                    Row(Modifier.fillMaxWidth().clickable { o.baseMap = i; layers = false }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(o.baseMap == i, onClick = null)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text(descriptions[i], style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { layers = false }) { Text("Close") } })
    if (roadDialog) AlertDialog(onDismissRequest = { roadDialog = false },
        title = { Text("Follow roads?") },
        text = { Text("Send these ${path.size} waypoints to the public OSRM demo server to calculate a driving route. The result replaces this draft. Undo restores it.\n\nRouting by OSRM · © OpenStreetMap contributors") },
        confirmButton = { TextButton(onClick = {
            roadDialog = false
            val now = SystemClock.elapsedRealtime()
            if (now - m.lastRequest < 1500) return@TextButton
            m.lastRequest = now
            loading = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { roadRoute(path) }
                    m.original = path
                    m.stops = result
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { ctx.message("No road route available. Your draft is unchanged.") }
                finally { loading = false }
            }
        }) { Text("Get route") } },
        dismissButton = { TextButton(onClick = { roadDialog = false }) { Text("Cancel") } })
}
