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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun MapChoices(options: Options) {
    Choices(listOf("Auto") + BaseMap.entries.map { it.title }, options.baseMap) { options.baseMap = it }
}

@Composable
fun MapPanel(model: Planner, trace: List<Point>, cursor: Point, playing: Boolean,
             onSelect: (Point) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val o = model.options
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val base = BaseMap.resolve(o.baseMap, dark)
    val ink = if (base == BaseMap.NIGHT) listOf(0xff5fe6ca, 0xffc0afff, 0xffffa369)
        else listOf(0xff007360, 0xff6339c2, 0xffb23c0d)
    val color = Color(ink[o.accent]).toArgb()
    val renderer = remember(context, owner, o.online) { createMap(context, model, cursor) }
    var credits by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        if (renderer == null) {
            Text("Map renderer unavailable. Enter coordinates above.", Modifier.align(Alignment.Center).padding(28.dp))
            return@Box
        }
        key(renderer) { AndroidView(factory = { renderer.view }, modifier = Modifier.fillMaxSize()) }
        DisposableEffect(renderer, owner) {
            owner.lifecycle.addObserver(renderer)
            onDispose {
                owner.lifecycle.removeObserver(renderer)
                renderer.onDestroy(owner)
            }
        }
        SideEffect {
            renderer.tap = onSelect
            renderer.update(base, color, trace, cursor, playing)
        }
        if (renderer.loading && !renderer.failed) {
            LinearProgressIndicator(Modifier.align(Alignment.TopCenter).padding(top = 76.dp).width(108.dp))
        }
        if (renderer.failed) {
            Surface(Modifier.align(Alignment.TopCenter).padding(top = 76.dp), shape = CircleShape,
                color = MaterialTheme.colorScheme.surface) {
                TextButton(onClick = { if (o.online) renderer.retry() else model.tab = 2 }) {
                    Text(if (o.online) "Map unavailable · Retry" else "No cached map · Settings")
                }
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (trace.size > 1) Surface(shape = CircleShape, shadowElevation = 3.dp) {
                IconButton(onClick = renderer::fit) { Icon(Icons.Rounded.CropFree, "Fit route") }
            }
            Surface(shape = RoundedCornerShape(25.dp), shadowElevation = 3.dp) {
                Column {
                    IconButton(onClick = { renderer.zoom(1.0) }) { Icon(Icons.Rounded.Add, "Zoom in") }
                    IconButton(onClick = renderer::recenter) {
                        Icon(if (renderer.pausedFollow) Icons.Rounded.GpsNotFixed else Icons.Rounded.GpsFixed,
                            "Centre on selection", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { renderer.zoom(-1.0) }) { Icon(Icons.Rounded.Remove, "Zoom out") }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!playing && model.tab == 0) DeviceLocationButton(renderer)
            if (renderer.pausedFollow && playing && o.follow) {
                FilledTonalButton(onClick = renderer::recenter) { Text("Resume follow") }
            }
            Surface(Modifier.clickable { credits = true }, CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                Text((if (o.online) "" else "Offline · ") + "OpenFreeMap · © OpenMapTiles · © OpenStreetMap",
                    Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall)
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
