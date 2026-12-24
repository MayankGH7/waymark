package dev.mynk.waymark

import android.location.Geocoder
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

@Composable
internal fun MapChoices(o: Options) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalAppDark.current
    val tick = feedback()
    val names = listOf("Auto") + BaseMap.choices.map { it.title }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf(listOf(8, 9), listOf(0, 4), listOf(5, 6), listOf(7, 1), listOf(2, 3)).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in pair) {
                    val base = o.resolveMap(dark, i)
                    val palette = base.colors ?: when (base) {
                        BaseMap.NIGHT -> BaseMap.MIDNIGHT.colors!!
                        BaseMap.MINIMAL -> BaseMap.MONO.colors!!
                        else -> BaseMap.PAPER.colors!!
                    }
                    val chosen = o.baseMap == i
                    val shape = RoundedCornerShape(15.dp)
                    Column(Modifier.weight(1f).clip(shape)
                        .background(if (chosen) colors.primaryContainer else colors.surfaceVariant)
                        .border(if (chosen) 2.dp else 1.dp, if (chosen) colors.primary else colors.outlineVariant, shape)
                        .semantics { selected = chosen; role = Role.RadioButton }
                        .clickable { tick(); o.baseMap = i }) {
                        Canvas(Modifier.fillMaxWidth().height(36.dp).clipToBounds()) {
                            fun color(hex: String) = Color(android.graphics.Color.parseColor(hex))
                            drawRect(color(palette.residential))
                            rotate(-24f) {
                                val w = size.width
                                val h = size.height
                                drawCircle(color(palette.green), h, Offset(.2f*w, -h*.5f))
                                drawLine(color(palette.water), Offset(.72f*w,-h*2), Offset(.45f*w,h*3), .6f*h)
                                for (j in 0..7) {
                                    val x = w * j / 7f
                                    drawLine(color(palette.lane), Offset(x,-h*2), Offset(x,h*3), 1.6.dp.toPx())
                                }
                                drawLine(color(palette.avenue), Offset(-w,h), Offset(2*w,0f), 4.dp.toPx())
                                drawLine(color(palette.motorway), Offset(0f,-h), Offset(.5f*w,h*2), 3.dp.toPx())
                                if (base.city) {
                                    listOf(0.26f to "#F57B1B", 0.55f to "#266FDC", 0.79f to "#9B4FD3")
                                        .forEach { (at, tint) ->
                                            val location = Offset(w * at, h * at)
                                            drawCircle(Color.White, 4.dp.toPx(), location)
                                            drawCircle(color(tint), 3.dp.toPx(), location)
                                        }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(names[i], Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (chosen) WayIcon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = colors.primary)
                        }
                    }
                }
            }
        }
        Text("Inspired by Google Maps and Apple Maps. Both styles use OpenStreetMap data.",
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun CameraModes(o: Options) {
    Choices(listOf("Free", "Follow", "Cinematic"), if (!o.follow) 0 else if (o.cinema) 2 else 1) {
        o.follow = it != 0
        o.cinema = it == 2
    }
}

@Composable
internal fun MapSheet(m: Planner, close: () -> Unit) {
    val o = m.options
    var downloads by remember { mutableStateOf(false) }
    if (downloads) {
        AreaDialog(m) { downloads = false }
        return
    }
    WayDialog(sheet = true, onDismissRequest = close, title = { Text("Map layers") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                MapChoices(o)
                Text("Change the map theme for Auto, Google style and Apple style in Settings → Map.", style = MaterialTheme.typography.bodySmall)
                Toggle("3D perspective", o.perspective) { o.perspective = it }
                Toggle("Buildings", o.buildings) { o.buildings = it }
                Toggle("Roads", o.roads) { o.roads = it }
                Toggle("Rail & transit", o.transit) { o.transit = it }
                Toggle("Points of interest", o.landmarks) { o.landmarks = it }
                Text("Zoom in for local businesses, park names and house numbers. Details depend on map coverage.",
                    style = MaterialTheme.typography.bodySmall)
                Caption("Playback camera")
                CameraModes(o)
                Toggle("Zoom with speed", o.speedZoom) { o.speedZoom = it }
            }
        }, dismissButton = { TextButton(onClick = { downloads = true }) { Text("Offline areas") } },
        confirmButton = { TextButton(onClick = close) { Text("Done") } })
}

@Suppress("DEPRECATION")
@Composable
internal fun InspectPoint(hit: MapHit, m: Planner, close: () -> Unit, select: (String?) -> Unit) {
    val ctx = LocalContext.current
    val (point, title, category) = hit
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    WayDialog(scrolls = true, onDismissRequest = close, title = { Text(title ?: "Map location") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (category != null) Caption(category)
            Text(point.label(), fontFamily = numberFont)
            Text(distanceLabel(point.distance(m.selected), m.options.miles) + " from selected pin")
            if (m.options.online && Geocoder.isPresent()) {
                if (address != null) Text(address!!)
                else {
                    Text("Address lookup sends this point to the device geocoder.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled = !loading, onClick = {
                        loading = true
                        scope.launch {
                            address = withContext(Dispatchers.IO) {
                                runCatching { Geocoder(ctx, java.util.Locale.ENGLISH).getFromLocation(point.lat, point.lon, 1)
                                    ?.firstOrNull()?.getAddressLine(0) }.getOrNull()
                            } ?: "No address available"
                            loading = false
                        }
                    }) { Text(if (loading) "Looking up…" else "Look up address") }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = { select(title ?: address?.takeUnless { it == "No address available" }); close() }) { Text("Use pin") } },
        dismissButton = { TextButton(onClick = close) { Text("Close") } })
}
