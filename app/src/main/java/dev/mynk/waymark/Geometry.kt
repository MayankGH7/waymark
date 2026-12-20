package dev.mynk.waymark

import java.util.Locale
import kotlin.math.*

private const val EARTH = 6371008.8

data class Point(val lat: Double, val lon: Double) {
    init { require(lat in -90.0..90.0 && lon in -180.0..180.0) }
    fun label() = String.format(Locale.US, "%.5f, %.5f", lat, lon)

    fun distance(other: Point): Double {
        val a = sin(Math.toRadians(other.lat - lat) / 2).pow(2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) *
            sin(Math.toRadians(other.lon - lon) / 2).pow(2)
        return 2 * EARTH * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun heading(other: Point): Double {
        val a = Math.toRadians(lat)
        val b = Math.toRadians(other.lat)
        val d = Math.toRadians(other.lon - lon)
        return atan2(sin(d) * cos(b), cos(a) * sin(b) - sin(a) * cos(b) * cos(d))
    }

    fun move(metres: Double, radians: Double): Point {
        val a = Math.toRadians(lat)
        val d = metres / EARTH
        val b = asin((sin(a) * cos(d) + cos(a) * sin(d) * cos(radians)).coerceIn(-1.0, 1.0))
        val delta = atan2(sin(radians) * sin(d) * cos(a), cos(d) - sin(a) * sin(b))
        return Point(Math.toDegrees(b), (lon + Math.toDegrees(delta) + 540) % 360 - 180)
    }

    fun circle(radius: Int): List<Point> {
        val points = List(96) { move(radius.toDouble(), 2 * PI * it / 96) }
        return points + points.first()
    }

    companion object {
        fun parse(text: String): Point? = runCatching {
            val parts = text.trim().split(Regex("""\s*,\s*|\s+"""))
            require(parts.size == 2)
            Point(parts[0].toDouble(), parts[1].toDouble())
        }.getOrNull()
    }
}

data class Fix(val point: Point, val bearing: Float = 0f, val fraction: Float = 0f)

class Track(val points: List<Point>) {
    init { require(points.isNotEmpty()) }
    private val offsets = points.zipWithNext { a, b -> a.distance(b) }.runningFold(0.0, Double::plus)
    val length = offsets.last()

    fun completed(fraction: Float): List<Point> {
        if (fraction <= 0f || length < 0.01) return emptyList()
        if (fraction >= 1f) return points
        val d = length * fraction
        val i = offsets.binarySearch(d).let { if (it < 0) -it - 2 else it }
        return points.take(i + 1) + at(d, false).point
    }

    // Locate the segment by cumulative distance, independent of vertex density.
    fun at(metres: Double, loop: Boolean): Fix {
        if (length < 0.01) return Fix(points.first())
        val d = if (loop) metres % length else metres.coerceAtMost(length)
        if (d >= length) return Fix(points.last(), fraction = 1f)
        val i = offsets.binarySearch(d).let { if (it < 0) -it - 2 else it }
        val a = points[i]
        val heading = a.heading(points[i + 1])
        return Fix(a.move(d - offsets[i], heading), ((Math.toDegrees(heading) + 360) % 360).toFloat(),
            (d / length).toFloat())
    }
}

fun distanceLabel(m: Double, miles: Boolean): String = when {
    miles && m < 1609.344 -> "${(m * 3.28084).roundToInt()} ft"
    miles -> "%.2f mi".format(m / 1609.344)
    m < 1000 -> "${m.roundToInt()} m"
    else -> "%.2f km".format(m / 1000)
}
