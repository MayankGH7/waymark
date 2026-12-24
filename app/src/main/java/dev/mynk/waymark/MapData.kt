package dev.mynk.waymark

import org.maplibre.geojson.Point as GeoPoint
import kotlin.math.abs

enum class BaseMap(val title: String, val slug: String, val dark: Boolean = slug == "dark") {
    STREETS("Streets", "bright"), MINIMAL("Minimal", "positron"), NIGHT("Night", "dark"),
    OBSIDIAN("Obsidian", "dark"), MIDNIGHT("Midnight", "dark"),
    PAPER("Paper", "bright"), MONO("Mono", "positron"),
    GOOGLE("Google style", "bright"), APPLE("Apple style", "bright"),
    // Both appearances share the same detailed layers and offline tiles.
    GOOGLE_NIGHT("Google style", "bright", true), APPLE_NIGHT("Apple style", "bright", true);

    val apple get() = this == APPLE || this == APPLE_NIGHT
    val city get() = apple || this == GOOGLE || this == GOOGLE_NIGHT

    val url get() = "https://tiles.openfreemap.org/styles/$slug"

    companion object {
        // Position + 1 is the persisted style ID. Night variants are never saved as styles.
        val choices = listOf(STREETS, MINIMAL, NIGHT, OBSIDIAN, MIDNIGHT, PAPER, MONO, GOOGLE, APPLE)

        fun resolve(choice: Int, night: Boolean): BaseMap {
            val style = choices.getOrNull(choice - 1) ?: return if (night) OBSIDIAN else PAPER
            return when {
                night && style == GOOGLE -> GOOGLE_NIGHT
                night && style == APPLE -> APPLE_NIGHT
                else -> style
            }
        }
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

internal data class Viewport(val center: Point, val zoom: Double, val focus: Int, val startZoom: Int,
                             val bearing: Double = 0.0, val tilt: Double = 0.0)

internal data class Detail(val buildings: Boolean, val raised: Boolean, val roads: Boolean,
                           val transit: Boolean, val places: Boolean)
internal fun Options.detail(tilted: Boolean, playing: Boolean) = Detail(buildings,
    !lowPower && (tilted || perspective || (playing && follow && cinema)), roads, transit, landmarks)
internal fun speedZoom(kmh: Int) = (18.1 - kotlin.math.ln(kmh.coerceAtLeast(5) / 5.0) / kotlin.math.ln(2.0) * .78)
    .coerceIn(14.0, 18.1)

internal fun radiusFromDrag(centre: Point, edge: Point) =
    ((centre.distance(edge) / 25.0 + .5).toInt().coerceIn(1, 200)) * 25

internal fun editVertex(path: List<Point>, index: Int, to: Point): List<Point> {
    if (index !in path.indices) return path
    return path.toMutableList().apply {
        this[index] = to
        if (size > 2 && path.first() == path.last() && (index == 0 || index == lastIndex)) {
            this[0] = to
            this[lastIndex] = to
        }
    }
}

// Keep drawing and a request to snap to roads independent of screen resolution.
internal fun List<Point>.sampleStops(limit: Int): List<Point> {
    require(limit >= 2)
    if (size <= limit) return this
    return List(limit) { this[it * lastIndex / (limit - 1)] }
}

internal fun displayPoint(track: Track, before: Fix, after: Fix, t: Float): Point {
    if (t >= 1f || after.fraction < before.fraction) return after.point
    if (t <= 0f) return before.point
    val fraction = before.fraction + (after.fraction - before.fraction) * t
    return track.at(track.length * fraction, false).point
}

internal data class MapHit(val point: Point, val name: String?, val category: String? = null)

internal fun mapHit(feature: org.maplibre.geojson.Feature, tapped: Point, useFeatureLocation: Boolean): MapHit? {
    fun field(key: String) = feature.getStringProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
    val title = englishTitle(field("name:en").orEmpty(), field("name_en").orEmpty(),
        field("name").orEmpty(), field("name:latin").orEmpty()).take(100).ifBlank { return null }
    val geometry = feature.geometry() as? GeoPoint
    val pin = if (useFeatureLocation && geometry != null)
        runCatching { Point(geometry.latitude(), geometry.longitude()) }.getOrDefault(tapped)
    else tapped
    val category = (field("subclass") ?: field("class"))?.replace('_', ' ')
        ?.replaceFirstChar { it.uppercase() }?.take(48)
    return MapHit(pin, title, category)
}
