package dev.mynk.waymark

import org.junit.Assert.*
import org.junit.Test

class GeometryTest {
    private val p = Point(0.0, 0.0)
    private val q = Point(0.0, 1.0)
    private val route = Track(listOf(p, q, Point(1.0, 1.0)))
    @Test fun coordinates() {
        assertEquals(Point(-12.5, 179.0), Point.parse(" -12.5, 179 "))
        listOf("NaN 1", "0, 180.1", "91 12", "1 2 3", "London").forEach { assertNull(Point.parse(it)) }
    }
    @Test fun singlePoint() = assertEquals(p, Track(listOf(p)).at(1e6, true).point)
    @Test fun duplicateStops() = assertTrue(Track(listOf(p, p, q)).at(10.0, false).point.lon > 0)
    @Test fun distanceAndBearing() {
        assertEquals(222390.0, route.length, 1.0)
        assertEquals(90f, route.at(5.0, false).bearing, 0.01f)
        assertEquals(0.5, route.at(route.length * 0.75, false).point.lat, 0.000001)
    }
    @Test fun endAndLoop() {
        assertEquals(1f, route.at(route.length * 2, false).fraction, 0f)
        assertEquals(0.5, route.at(route.length * 1.25, true).point.lon, 0.000001)
    }
    @Test fun dateLine() {
        val track = Track(listOf(Point(0.0, 179.9), Point(0.0, -179.9)))
        assertTrue(track.length < 23000)
        assertTrue(kotlin.math.abs(track.at(track.length / 2, false).point.lon) > 179.99)
    }
    @Test fun circle() {
        val c = Point(70.0, -15.0)
        val points = c.circle(500)
        assertEquals(points.first(), points.last())
        points.forEach { assertEquals(500.0, c.distance(it), 0.001) }
    }
    @Test fun backupRoundTrip() {
        val items = listOf(Entry("Café", listOf(p)), Entry("Loop", p.circle(300)))
        assertEquals(items, decode(encode(items)))
    }
    @Test fun invalidImport() {
        assertTrue(runCatching { decode("""{"waymark":1,"items":[{"name":"X","points":[[200,0]]}]}""") }.isFailure)
        assertTrue(runCatching { decode("""{"waymark":2,"items":[]}""") }.isFailure)
    }
}
