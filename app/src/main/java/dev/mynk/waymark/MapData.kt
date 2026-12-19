package dev.mynk.waymark

import org.maplibre.geojson.Point as GeoPoint
import kotlin.math.abs

enum class BaseMap(val title: String, val slug: String) {
    STREETS("Streets", "bright"), MINIMAL("Minimal", "positron"), NIGHT("Night", "dark");

    val url get() = "https://tiles.openfreemap.org/styles/$slug"

    companion object {
        fun resolve(choice: Int, night: Boolean) =
            entries.getOrNull(choice - 1) ?: if (night) NIGHT else STREETS
    }
}

internal fun Point.geo(): GeoPoint = GeoPoint.fromLngLat(lon, lat.coerceIn(-85.05112878, 85.05112878))

// Split at ±180° so a short crossing never draws across the entire world.
internal fun segments(path: List<Point>): List<List<GeoPoint>> {
    if (path.size < 2) return emptyList()
    val lines = mutableListOf<List<GeoPoint>>()
    var line = arrayListOf(path.first().geo())
    for (i in 1..path.lastIndex) {
        val a = path[i - 1]
        val b = path[i]
        val diff = b.lon - a.lon
        if (abs(diff) > 180) {
            val edge = if (diff < 0) 180.0 else -180.0
            val span = diff + 2 * edge
            val f = if (span == 0.0) 0.0 else (edge - a.lon) / span
            val y = a.lat + (b.lat - a.lat) * f
            line.add(Point(y, edge).geo())
            lines.add(line)
            line = arrayListOf(Point(y, -edge).geo())
        }
        line.add(b.geo())
    }
    lines.add(line)
    return lines
}

internal fun stopsForDisplay(path: List<Point>) = when {
    path.size < 2 -> emptyList()
    path.size <= 25 -> path
    else -> listOf(path.first(), path.last()).distinct()
}

internal data class Viewport(val center: Point, val zoom: Double, val focus: Int, val startZoom: Int)
