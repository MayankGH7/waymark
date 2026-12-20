package dev.mynk.waymark

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun MapPanel(model: Planner, trace: List<Point>, cursor: Point, playing: Boolean,
             padding: PaddingValues, editable: Boolean, drawing: Boolean, track: Track?, onSelect: (Point) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val o = model.options
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val base = BaseMap.resolve(o.baseMap, dark)
    val color = (if (base.dark) o.palette.glow else o.palette.paper).toArgb()
    val renderer = remember(context, owner, o.online, o.lowPower) { createMap(context, model, cursor) }
    var inspected by remember(editable) { mutableStateOf<Pair<Point,String?>?>(null) }
    inspected?.let { (point, title) ->
        InspectPoint(point, title, model, { inspected = null }) { onSelect(point) }
    }
    var credits by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val start = with(density) { padding.calculateLeftPadding(direction).roundToPx() }
        val end = with(density) { padding.calculateRightPadding(direction).roundToPx() }
        val top = with(density) { padding.calculateTopPadding().roundToPx() }
        val bottom = with(density) { padding.calculateBottomPadding().roundToPx() }
        val haze = LocalGlass.current
        val source = if (haze == null) Modifier else Modifier.hazeSource(haze)
        if (renderer == null) {
            Box(Modifier.fillMaxSize().then(source).padding(padding), contentAlignment = Alignment.Center) {
                Text("Map renderer unavailable. Enter coordinates above.", Modifier.padding(28.dp))
            }
            return@Box
        }
        key(renderer) { AndroidView(factory = { renderer.view }, modifier = Modifier.fillMaxSize().then(source)) }
        DisposableEffect(renderer, owner) {
            owner.lifecycle.addObserver(renderer)
            onDispose {
                owner.lifecycle.removeObserver(renderer)
                renderer.onDestroy(owner)
            }
        }
        val fix = model.preview ?: Playback.fix
        val paused = if (model.preview != null) model.previewPaused else Playback.paused
        val detail = o.detail(renderer.tilted, playing)
        val perspective = o.perspective
        val follow = o.follow
        val cinema = o.cinema
        SideEffect {
            renderer.tap = onSelect
            renderer.inspect = { p, name -> if (editable) inspected = p to name }
            renderer.editor.enabled = editable
            renderer.editor.drawing = drawing
            renderer.update(base, color, trace, cursor, playing, fix, track, paused, detail, perspective, follow, cinema)
        }
        LaunchedEffect(renderer, start, top, end, bottom) {
            // Wait for a moving tray to settle before re-padding the camera.
            kotlinx.coroutines.delay(65)
            renderer.insets(start, top, end, bottom)
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 3.dp)) {
            if (renderer.loading && !renderer.failed) {
                LinearProgressIndicator(Modifier.align(Alignment.TopCenter).width(108.dp))
            }
            if (renderer.failed) {
                Surface(Modifier.align(Alignment.TopStart), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    TextButton(onClick = { if (o.online) renderer.retry() else model.tab = 2 }) {
                        Text(if (o.online) "Map unavailable · Retry" else "No cached map · Settings")
                    }
                }
            }
            val compact = maxHeight < 255.dp
            if (!renderer.failed && maxHeight > 135.dp) Glass(Modifier.align(Alignment.TopStart), radius = 26) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (renderer.tilted || kotlin.math.abs(renderer.north) > .5f) {
                        IconButton(onClick = renderer::resetNorth) {
                            Icon(Icons.Rounded.Navigation, "Reset north and tilt",
                                Modifier.size(21.dp).rotate(-renderer.north), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (!playing) TextButton(onClick = {
                        if (renderer.tilted || o.perspective) renderer.resetNorth() else o.perspective = true
                    }) { Text(if (renderer.tilted || o.perspective) "2D" else "3D") }
                    else if (!compact) TextButton(onClick = {
                        when {
                            !o.follow -> { o.follow = true; o.cinema = false }
                            !o.cinema -> o.cinema = true
                            else -> { o.follow = false; o.cinema = false }
                        }
                    }) { Text(if (!o.follow) "Free" else if (o.cinema) "Cinematic" else "Follow") }
                }
            }
            Column(Modifier.align(Alignment.CenterEnd).padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (trace.size > 1) Glass(radius = 26) {
                    IconButton(onClick = renderer::fit) { Icon(Icons.Rounded.CropFree, "Fit route", Modifier.size(21.dp)) }
                }
                Glass(radius = 26) {
                    Column {
                        if (!compact) IconButton(onClick = { renderer.zoom(1.0) }) { Icon(Icons.Rounded.Add, "Zoom in") }
                        IconButton(onClick = renderer::recenter) {
                            Icon(if (renderer.pausedFollow) Icons.Rounded.GpsNotFixed else Icons.Rounded.GpsFixed,
                                "Centre on selection", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (!compact) IconButton(onClick = { renderer.zoom(-1.0) }) { Icon(Icons.Rounded.Remove, "Zoom out") }
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomStart), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!playing && model.tab == 0) DeviceLocationButton(renderer)
                if (renderer.pausedFollow && playing && o.follow) {
                    FilledTonalButton(onClick = renderer::recenter) { Text("Resume follow") }
                }
                Surface(Modifier.clickable { credits = true }, CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = .90f)) {
                    Text((if (o.online) "" else "Offline · ") + "OpenFreeMap · © OpenMapTiles · © OpenStreetMap",
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 10.sp,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    if (credits) AlertDialog(onDismissRequest = { credits = false }, title = { Text("Map credits") },
        text = {
            Column {
                listOf("OpenFreeMap" to "https://openfreemap.org/",
                    "© OpenMapTiles" to "https://openmaptiles.org/",
                    "© OpenStreetMap contributors" to "https://www.openstreetmap.org/copyright",
                    "MapLibre Native" to "https://maplibre.org/").forEach { (title, link) ->
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } }) {
                        Text(title)
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { credits = false }) { Text("Done") } })
}
