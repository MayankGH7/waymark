package dev.mynk.waymark

import org.junit.Assert.*
import org.junit.Test

class AtlasTest {
    private val a = Point(0.0, 0.0)
    private val b = Point(0.0, .01)
    private val c = Point(.01, .01)

    @Test fun retainsExistingStyleIdsAndValidColors() {
        assertEquals(BaseMap.STREETS, BaseMap.resolve(1, true))
        assertEquals(BaseMap.MINIMAL, BaseMap.resolve(2, false))
        assertEquals(BaseMap.NIGHT, BaseMap.resolve(3, false))
        assertEquals(BaseMap.OBSIDIAN, BaseMap.resolve(-100, true))
        assertEquals(6, BaseMap.entries.count { it.colors != null })
        assertTrue(BaseMap.entries.all { it.url.startsWith("https://tiles.openfreemap.org/styles/") })
    }

    @Test fun moveOnlyRequestedStopAndKeepLoopsClosed() {
        val input = listOf(a, b, c)
        assertEquals(listOf(a, c, c), editVertex(input, 1, c))
        assertEquals(listOf(c, b, c, c), editVertex(input + a, 0, c))
        assertEquals(listOf(b, b, c, b), editVertex(input + a, 3, b))
        assertSame(input, editVertex(input, -1, a))
        assertEquals(b, input[1])
    }

    @Test fun radiusSnapsAndStaysWithinSliderRange() {
        assertEquals(25, radiusFromDrag(a, a))
        assertEquals(525, radiusFromDrag(a, a.move(514.0, 1.0)))
        assertEquals(5000, radiusFromDrag(a, a.move(8100.0, 2.0)))
    }

    @Test fun displayFollowsACornerAndResetsOnLoop() {
        val track = Track(listOf(a, b, c))
        val start = track.at(0.0, false)
        val end = track.at(track.length, false)
        assertTrue(displayPoint(track, start, end, .5f).distance(b) < .001)
        assertEquals(a, displayPoint(track, end, start, .2f))
        assertTrue(track.completed(.75f).last().distance(Point(.005, .01)) < .001)
        assertTrue(track.completed(0f).isEmpty())
        assertEquals(track.points, track.completed(1f))
        assertTrue(speedZoom(5) > speedZoom(50) && speedZoom(50) > speedZoom(120))
    }

    @Test fun offlineAreasHaveBoundedWidth() {
        assertNull(offlineBox(Point(81.0, 20.0)))
        assertNull(offlineBox(Point(4.0, -179.999)))
        val centre = Point(28.0, 77.0)
        val region = offlineBox(centre)!!
        assertEquals(3000.0, Point(28.0, region.west).distance(Point(28.0, region.east)), .1)
        assertEquals(3000.0, Point(region.north, 77.0).distance(Point(region.south, 77.0)), .1)
    }

    @Test fun drawnRouteRespectsRoutingLimitAndProfile() {
        val dense = List(5000) { Point(12.0, it * .001) }
        val sparse = dense.sampleStops(25)
        assertEquals(25, sparse.size)
        assertEquals(dense.first(), sparse.first())
        assertEquals(dense.last(), sparse.last())
        assertThrows(IllegalArgumentException::class.java) { routingUrl(dense, Routing.WALK) }
        assertTrue(routingUrl(sparse, Routing.WALK).path.startsWith("/routed-foot/"))
        assertTrue(routingUrl(sparse, Routing.CYCLE).path.startsWith("/routed-bike/"))
        assertFalse("alternatives" in routingUrl(sparse, Routing.CYCLE).query)
        assertTrue("alternatives=true" in routingUrl(listOf(a,b), Routing.DRIVE).query)
    }

    @Test fun alternativesAreDistinctAndUseLongitudeFirst() {
        val json = """{"routes":[{"distance":120,"geometry":{"coordinates":[[77,12],[78,13]]}},
            {"distance":120,"geometry":{"coordinates":[[77,12],[78,13]]}},
            {"distance":180,"geometry":{"coordinates":[[77,12],[76,12],[78,13]]}}]}"""
        val routes = readRoutes(json)
        assertEquals(2, routes.size)
        assertEquals(Point(12.0,77.0), routes.first().line.first())
        assertEquals(180.0, routes.last().length, .0)
        assertThrows(IllegalArgumentException::class.java) { readRoutes("""{"routes":[]}""") }
    }
}
