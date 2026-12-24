package dev.mynk.waymark

import org.junit.Assert.*
import org.junit.Test

class PlacesTest {
    private val centre = Point(28.6129, 77.2295)
    private fun hit(name: String, at: Point) = Place(name, "India", at, Origin.PHOTON)

    @Test fun parsesGeoJsonAndSkipsBrokenFeatures() {
        val json = """{"features":[{},{"properties":{"name":"Invalid"},"geometry":{"coordinates":[0,123]}},
           {"geometry":{"coordinates":[77.2295,28.6129]},"properties":{"name":"India Gate",
           "street":"Shahjahan Road","city":"New Delhi","country":"India","osm_value":"monument"}}]}"""
        val result = parsePlaces(json).single()
        assertEquals(centre, result.point)
        assertEquals("Shahjahan Road, New Delhi, India", result.address)
        assertEquals("monument", result.kind)
    }

    @Test fun localAndWorldwideRanking() {
        val distant = hit("Central", Point(-34.0, 151.0))
        val nearby = hit("Central", centre)
        val hits = listOf(distant, nearby, nearby.copy(point = Point(28.6128, 77.2295)))
        assertEquals(listOf(nearby, distant), rankPlaces("Central", hits, centre))
        assertEquals(listOf(distant, nearby), rankPlaces("Central", hits, null))
        assertEquals(distant, rankPlaces("Central", listOf(hit("Central Market", centre), distant), centre).first())
    }

    @Test fun offlineSearchMatchesSavedNamesAndAvoidsRoutes() {
        val cafe = Entry("Café Royal", listOf(centre))
        val items = localMatches("cafe roy", listOf(cafe, cafe.copy(points = listOf(centre, centre))), listOf(cafe))
        assertEquals(2, items.size)
        assertEquals(Origin.SAVED, rankPlaces("cafe", items, null).single().origin)
    }

    @Test fun postalCodesAndCoordinateInput() {
        assertFalse(coordinateInput("110001"))
        assertTrue(coordinateInput("28.6, -77.2"))
        assertTrue(coordinateInput("-12.45, "))
        assertTrue(coordinateInput("91 181"))
        assertFalse(coordinateInput("221B Baker Street"))
    }

    @Test fun nearbyHintsUseRoundedCoordinatesAndWorldwideOmitsBoth() {
        val query = "B&B / café"
        val near = searchUrl(query, centre)
        assertEquals("28.61", near.queryParameter("lat"))
        assertEquals("77.23", near.queryParameter("lon"))
        assertEquals(query, near.queryParameter("q"))
        val anywhere = searchUrl(query, null)
        assertNull(anywhere.queryParameter("lat"))
        assertNull(anywhere.queryParameter("lon"))
    }

    @Test fun englishForForwardAndReverseLookups() {
        assertEquals("en", searchUrl("東京", centre).queryParameter("lang"))
        assertEquals("en", searchUrl("Tokyo", null).queryParameter("lang"))
        assertEquals("en", reverseUrl(centre).queryParameter("lang"))
        val json = """{"features":[{"geometry":{"coordinates":[139.76,35.68]},
            "properties":{"name":"東京駅","name:en":"Tokyo Station"}}]}"""
        assertEquals("Tokyo Station", parsePlaces(json).single().name)
        assertEquals("Kyoto", englishTitle("京都市","Kyoto"))
        assertEquals("Osaka", englishLabel("大阪（Osaka）"))
        assertEquals("Tokyo Tower", englishLabel("Tokyo Tower / 東京タワー"))
        assertEquals("Café Central", englishLabel("Café Central"))
    }

    @Test fun oldPinsUseEnglishMatchesWithoutRenamingSavedPlaces() {
        val old = Entry("東京駅", listOf(centre))
        val saved = old.copy(name = "Tokyo Station")
        assertEquals("Tokyo Station", localMatches("", listOf(saved), listOf(old)).last().name)
        assertEquals("東京駅", localMatches("", listOf(old), listOf(saved)).first().name)
        assertEquals("Tokyo Station", translatedMatch(centre, listOf(hit("Tokyo Station", centre))))
        assertNull(translatedMatch(centre, listOf(hit("Cafe", centre.move(35.0,0.0)))))
        assertNull(translatedMatch(centre, listOf(hit("東京駅", centre))))
    }
}
