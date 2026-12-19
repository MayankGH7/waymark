package dev.mynk.waymark

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.views.CustomZoomButtonsController
import java.io.File

private class Trace(private val density: Float) : Overlay() {
    var select: (Point) -> Unit = {}
    var vertices = emptyList<GeoPoint>()
    var cursor = GeoPoint(0.0, 0.0)
    var ink = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()
    private val pixel = android.graphics.Point()

    override fun onSingleTapConfirmed(e: MotionEvent, view: MapView): Boolean {
        val tap = view.projection.fromPixels(e.x.toInt(), e.y.toInt())
        if (tap.latitude in -90.0..90.0 && tap.longitude in -180.0..180.0)
            select(Point(tap.latitude, tap.longitude))
        return true
    }

    override fun draw(canvas: Canvas, projection: Projection) {
        fun dot(radius: Float, color: Int) {
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawCircle(pixel.x.toFloat(), pixel.y.toFloat(), density * radius, paint)
        }
        path.rewind()
        var lastX = 0
        vertices.forEachIndexed { index, vertex ->
            projection.toPixels(vertex, pixel)
            val x = pixel.x.toFloat()
            val y = pixel.y.toFloat()
            if (index == 0 || kotlin.math.abs(pixel.x - lastX) > canvas.width * 2)
                path.moveTo(x, y) else path.lineTo(x, y)
            lastX = pixel.x
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 7 * density
        paint.color = android.graphics.Color.WHITE
        canvas.drawPath(path, paint)
        paint.strokeWidth = 4 * density
        paint.color = ink
        canvas.drawPath(path, paint)
        vertices.forEachIndexed { i, vertex ->
            if (vertices.size <= 25 || i == 0 || i == vertices.lastIndex) {
                projection.toPixels(vertex, pixel)
                dot(6f, ink)
                dot(3f, -1)
            }
        }
        projection.toPixels(cursor, pixel)
        dot(23f, (ink and 0xffffff) or 0x32000000)
        dot(12f, -1)
        dot(9f, ink)
        dot(3f, -1)
    }
}

private fun Point.geo() = GeoPoint(lat, lon)

@Composable
fun MapPanel(model: Planner, trace: List<Point>, cursor: Point, playing: Boolean,
             onSelect: (Point) -> Unit) {
    val context = LocalContext.current
    val o = model.options
    val line = remember { Trace(context.resources.displayMetrics.density) }
    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = USER_AGENT
            osmdroidBasePath = File(context.cacheDir, "osm").apply { mkdirs() }
            osmdroidTileCache = File(osmdroidBasePath, "tiles").apply { mkdirs() }
            expirationExtendedDuration = 604800000L
        }
        MapView(context).apply {
            setTileSource(XYTileSource("OpenStreetMap", 0, 19, 256, ".png",
                arrayOf("https://tile.openstreetmap.org/")))
            setUseDataConnection(o.online)
            setMultiTouchControls(true)
            setTilesScaledToDpi(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(o.zoom.toDouble())
            controller.setCenter(cursor.geo())
            overlays.add(line)
        }
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f && o.nightMap
    val ink = MaterialTheme.colorScheme.primary.toArgb()
    val points = remember(trace) { trace.map { it.geo() } }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    fun centre(p: Point) {
        if (o.animate) map.controller.animateTo(p.geo()) else map.controller.setCenter(p.geo())
    }
    LaunchedEffect(model.focus) {
        if (model.focus > 0) centre(cursor)
    }
    LaunchedEffect(cursor, playing, o.follow) {
        if (playing && o.follow) {
            if (model.preview != null) map.controller.setCenter(cursor.geo()) else centre(cursor)
        }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize()) {
            line.select = onSelect
            line.ink = if (dark) ink else 0xff00695a.toInt()
            line.vertices = points
            line.cursor = cursor.geo()
            it.mapOverlay.setColorFilter(if (dark) TilesOverlay.INVERT_COLORS else null)
            if (it.useDataConnection() != o.online) it.setUseDataConnection(o.online)
            it.invalidate()
        }
        Surface(Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), CircleShape,
            shadowElevation = 5.dp) {
            Column {
                IconButton(onClick = { map.controller.zoomIn() }) { Icon(Icons.Rounded.Add, "Zoom in") }
                IconButton(onClick = { centre(cursor) }) { Icon(Icons.Rounded.GpsFixed, "Centre on selection") }
                IconButton(onClick = { map.controller.zoomOut() }) { Icon(Icons.Rounded.Remove, "Zoom out") }
            }
        }
        Surface(Modifier.align(Alignment.BottomStart).padding(8.dp).clickable {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright"))) }
        }, CircleShape) {
            Text(if (o.online) "© OpenStreetMap contributors" else "Cached only · © OpenStreetMap contributors",
                Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
        }
    }
}
