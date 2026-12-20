package dev.mynk.waymark

import org.junit.Assert.*
import org.junit.Test

class MapDataTest {
    @Test fun autoFollowsThemeAndManualChoiceWins() {
        assertEquals(BaseMap.PAPER, BaseMap.resolve(0, false))
        assertEquals(BaseMap.OBSIDIAN, BaseMap.resolve(0, true))
        assertEquals(BaseMap.MINIMAL, BaseMap.resolve(2, true))
        assertEquals(BaseMap.NIGHT, BaseMap.resolve(3, false))
    }

    @Test fun denseRoutesKeepTheLineAndOnlyMarkEndpoints() {
        val route = List(5000) { Point(28.0, 77.0 + it * .0001) }
        assertEquals(5000, segments(route).single().size)
        assertEquals(listOf(route.first(), route.last()), stopsForDisplay(route))
        assertEquals(listOf(route.first()), stopsForDisplay(route + route.first()))
        assertEquals(route.take(25), stopsForDisplay(route.take(25)))
        assertTrue(stopsForDisplay(route.take(1)).isEmpty())
        assertTrue(segments(route.take(1)).isEmpty())
    }

    @Test fun splitCrossingsAtTheDateLineInBothDirections() {
        val a = Point(10.0, 179.8)
        val b = Point(12.0, -179.8)
        for (path in listOf(listOf(a, b), listOf(b, a))) {
            val lines = segments(path)
            assertEquals(2, lines.size)
            val edge = if (path.first() == a) 180.0 else -180.0
            assertEquals(edge, lines[0].last().longitude(), 1e-6)
            assertEquals(-edge, lines[1].first().longitude(), 1e-6)
            assertEquals(11.0, lines[0].last().latitude(), 1e-6)
            assertEquals(11.0, lines[1].first().latitude(), 1e-6)
        }
    }

    @Test fun projectionClampsPolesOnlyForDisplay() {
        val pole = Point(90.0, 42.0)
        assertEquals(85.05112878, pole.geo().latitude(), 1e-6)
        assertEquals(42.0, pole.geo().longitude(), 1e-6)
        assertEquals(90.0, pole.lat, 0.0)
    }
}
