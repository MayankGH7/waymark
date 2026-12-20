package dev.mynk.waymark

import org.junit.Assert.*
import org.junit.Test

class CityTest {
    private val pin = Point(12.3, 74.5)

    @Test fun oldPinsUseTheNameAtTheExactCoordinate() {
        val old = Entry(pin.label(), listOf(pin))
        val other = Point(pin.lat + .0001, pin.lon)
        val saved = Entry("Market", listOf(pin))
        val results = localMatches("", listOf(saved), listOf(old, Entry(other.label(), listOf(other))))
        assertEquals("Market", results[1].name)
        assertEquals(UNNAMED_PIN, results[2].name)
        assertEquals(listOf(pin,other), rankPlaces("", results, null).map { it.point })
        assertTrue(results.all { it.name != it.address && it.address == it.point.label() })
    }

    @Test fun keepTwoNearbyUnnamedPinsAndAllowPlaceNamesWithDigits() {
        val other = Point(12.3001,74.5)
        val history = listOf(pin,other).map { Entry(it.label(),listOf(it)) }
        assertEquals(2, rankPlaces("", localMatches("",emptyList(),history), pin).size)
        assertEquals("Sector 14", placeTitle("  Sector  14 "))
        assertEquals("110001", placeTitle("110001"))
        assertNull(placeTitle("-10.13, 72.900"))
        assertEquals(80, placeTitle("a".repeat(120))!!.length)
        assertEquals(79, placeTitle("a".repeat(79) + "🌐")!!.length)
    }

    @Test fun newStyleChoicesLeaveEveryOldIdIntact() {
        val old = listOf(BaseMap.STREETS,BaseMap.MINIMAL,BaseMap.NIGHT,BaseMap.OBSIDIAN,
            BaseMap.MIDNIGHT,BaseMap.PAPER,BaseMap.MONO)
        for ((i, style) in old.withIndex()) assertEquals(style, BaseMap.resolve(i+1,false))
        assertEquals(BaseMap.GOOGLE, BaseMap.resolve(8,false))
        assertEquals(BaseMap.APPLE, BaseMap.resolve(9,false))
        for (base in BaseMap.entries.filter { it.city }) {
            val colors = base.colors!!
            assertTrue(base.url.endsWith("/bright"))
            assertNotEquals(base.cityFill("landuse_hospital", colors),base.cityFill("landuse_school", colors))
            assertNotEquals(base.cityLine("highway_motorway", colors),base.cityLine("highway_minor", colors))
        }
        val tags = Landmark.entries.flatMap { it.tags.split(" ") }.filter { it.isNotBlank() }
        assertEquals(tags.distinct(),tags)
    }

    @Test fun cityNightThemesShareTilesAndKeepTheSelectedStyle() {
        for ((id, variant) in listOf(8 to BaseMap.GOOGLE_NIGHT, 9 to BaseMap.APPLE_NIGHT)) {
            val day = BaseMap.resolve(id, false)
            val night = BaseMap.resolve(id, true)
            assertEquals(variant, night)
            assertTrue(night.dark && !day.dark)
            assertEquals(day.url, night.url)
            assertEquals(day.title, night.title)
            assertEquals(day.apple, night.apple)
            assertFalse(night in BaseMap.choices)
            val colors = night.colors!!
            assertNotEquals(day.colors!!.land, colors.land)
            assertNotEquals(day.colors!!.lane, colors.lane)
            assertNotEquals(day.colors!!.text, colors.text)
            assertEquals(colors.motorway, night.cityLine("highway_motorway", colors))
        }
        assertNotEquals(BaseMap.GOOGLE_NIGHT.colors, BaseMap.APPLE_NIGHT.colors)
    }

    @Test fun labelTapUsesActualPoiButLongPressKeepsFingerCoordinate() {
        val shop = Point(12.30008,74.50002)
        val marker = org.maplibre.geojson.Feature.fromGeometry(shop.geo())
        marker.addStringProperty("name", "Coffee House")
        marker.addStringProperty("subclass", "coffee_shop")
        assertEquals(MapHit(shop, "Coffee House", "Coffee shop"), mapHit(marker, pin, true))
        assertEquals(pin, mapHit(marker, pin, false)?.point)
        assertNull(mapHit(org.maplibre.geojson.Feature.fromGeometry(pin.geo()), pin, true))
    }
}
