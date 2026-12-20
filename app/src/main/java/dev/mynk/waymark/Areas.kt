package dev.mynk.waymark

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.*

internal data class TileArea(val north: Double, val east: Double, val south: Double, val west: Double)

internal fun offlineBox(centre: Point): TileArea? {
    if (kotlin.math.abs(centre.lat) > 80) return null
    val left = centre.move(1500.0, -Math.PI / 2).lon
    val right = centre.move(1500.0, Math.PI / 2).lon
    if (left >= right) return null
    return TileArea(centre.move(1500.0, 0.0).lat, right, centre.move(1500.0, Math.PI).lat, left)
}

private class AreaList(val manager: OfflineManager) {
    var regions by mutableStateOf(emptyList<OfflineRegion>())
    val status = mutableStateMapOf<Long, OfflineRegionStatus>()
    var current by mutableStateOf<OfflineRegion?>(null)
    var busy by mutableStateOf(false)
    var message by mutableStateOf("")
    private var closed = false

    fun stop() {
        val region = current ?: return
        current = null
        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
        region.setObserver(null)
    }

    fun close() { closed = true; stop() }

    fun refresh() {
        busy = true
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(items: Array<OfflineRegion>?) {
                if (closed) return
                regions = items.orEmpty().toList()
                busy = false
                for (area in regions) area.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                    override fun onStatus(value: OfflineRegionStatus?) {
                        if (value != null && !closed && current !== area) status[area.id] = value
                    }
                    override fun onError(error: String?) { message = "Could not read area status." }
                })
            }
            override fun onError(error: String) { busy = false; message = "Cannot read offline areas." }
        })
    }

    fun create(def: OfflineTilePyramidRegionDefinition, label: String) {
        busy = true
        manager.createOfflineRegion(def, label.toByteArray(), object : OfflineManager.CreateOfflineRegionCallback {
            override fun onCreate(area: OfflineRegion) {
                if (closed) return
                busy = false
                regions = regions + area
                start(area)
            }
            override fun onError(error: String) { busy = false; message = "Cannot create area." }
        })
    }

    fun start(area: OfflineRegion) {
        if (closed || current != null) return
        current = area
        message = ""
        area.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(value: OfflineRegionStatus) {
                if (current !== area) return
                status[area.id] = value
                if (value.isComplete) { stop(); message = "Download complete." }
            }
            override fun onError(error: OfflineRegionError) {
                if (current === area) { stop(); message = "Download interrupted. Check the connection and resume." }
            }
            override fun mapboxTileCountLimitExceeded(limit: Long) {
                if (current === area) { stop(); message = "Tile limit reached." }
            }
        })
        area.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    fun remove(area: OfflineRegion) {
        busy = true
        area.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
            override fun onDelete() { busy = false; regions = regions - area; status.remove(area.id) }
            override fun onError(error: String) { busy = false; message = "Could not remove area." }
        })
    }
}

@Composable
internal fun AreaDialog(m: Planner, close: () -> Unit) {
    val ctx = LocalContext.current
    val o = m.options
    val base = BaseMap.resolve(o.baseMap, MaterialTheme.colorScheme.background.luminance() < .5f)
    val areas = remember { runCatching { AreaList(OfflineManager.getInstance(ctx.applicationContext)) }.getOrNull() }
    val centre = remember { m.selected }
    val box = remember { offlineBox(centre) }
    val name = base.title + " · " + centre.label()
    var remove by remember { mutableStateOf<OfflineRegion?>(null) }
    DisposableEffect(areas) {
        areas?.refresh()
        onDispose { areas?.close() }
    }
    AlertDialog(onDismissRequest = close, title = { Text("Offline areas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Save a 3 × 3 km area around the selected pin for zoom levels 8–16. Use the same style offline. Closing pauses downloads.")
                Text(name, style = MaterialTheme.typography.labelMedium)
                if (areas == null) Text("Offline maps unavailable on this device.")
                else {
                    val idle = !areas.busy && areas.current == null
                    if (box == null) Text("Move the pin away from the poles or date line.")
                    if (!o.online) Text("Enable online maps in Settings to download.")
                    Button(onClick = {
                        if (box != null) areas.create(OfflineTilePyramidRegionDefinition(base.url,
                            LatLngBounds.from(box.north, box.east, box.south, box.west), 8.0, 16.0,
                            ctx.resources.displayMetrics.density), name)
                    }, enabled = o.online && box != null && idle && areas.regions.none { it.metadata.decodeToString() == name }) {
                        Text("Download area")
                    }
                    if (areas.message.isNotEmpty()) Text(areas.message)
                    for (area in areas.regions.asReversed()) {
                        HorizontalDivider()
                        Text(area.metadata.decodeToString(), style = MaterialTheme.typography.labelLarge)
                        val state = areas.status[area.id]
                        val done = state?.isComplete == true
                        val active = areas.current === area
                        val bytes = (state?.completedResourceSize ?: 0L) / 1048576.0
                        Text((if (done) "Ready" else if (active) "Saving" else "Paused") +
                            " · %.1f MB".format(bytes), style = MaterialTheme.typography.bodySmall)
                        Row {
                            if (active) TextButton(onClick = { areas.stop() }) { Text("Pause") }
                            else if (!done) TextButton(onClick = { areas.start(area) }, enabled = idle && o.online) { Text("Resume") }
                            TextButton(onClick = { remove = area }, enabled = idle) { Text("Remove") }
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = close) { Text("Back") } })
    remove?.let { area ->
        AlertDialog(onDismissRequest = { remove = null }, title = { Text("Remove offline area?") },
            text = { Text(area.metadata.decodeToString()) },
            confirmButton = { TextButton(onClick = { areas?.remove(area); remove = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
    }
}
