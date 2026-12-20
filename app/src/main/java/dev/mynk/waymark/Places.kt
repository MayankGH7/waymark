package dev.mynk.waymark

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.round

internal enum class Origin { SAVED, RECENT, PHOTON, DEVICE, COORDINATES }
internal data class Place(val name: String, val address: String, val point: Point,
                          val origin: Origin, val kind: String = "")

internal fun coordinateInput(query: String): Boolean {
    val text = query.trim()
    return text.isNotEmpty() && text.all { it.isDigit() || it.isWhitespace() || it in ".,+-" } &&
        text.any { it.isWhitespace() || it in ".,+-" }
}

private val marks = Regex("\\p{InCombiningDiacriticalMarks}+")
private val spaces = Regex("[^\\p{L}\\p{M}\\p{N}]+")
private fun String.folded() = Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(marks, "").replace(spaces, " ").trim()

internal const val UNNAMED_PIN = "Dropped pin"

private val whitespace = Regex("""\s+""")
internal fun placeTitle(name: String?): String? {
    val clean = name?.trim()?.replace(whitespace, " ") ?: return null
    if (clean.isBlank() || clean == UNNAMED_PIN || (coordinateInput(clean) && Point.parse(clean) != null)) return null
    return clean.take(80).dropLastWhile { it.isHighSurrogate() }
}

// Historical point sessions once stored the coordinate itself as their name.
// Only an exact pin match can supply a missing name, never a nearby landmark.
internal fun pointNames(entries: List<Entry>): Map<Point, String> = buildMap {
    for (entry in entries) {
        if (entry.route) continue
        val name = placeTitle(entry.name) ?: continue
        putIfAbsent(entry.points.first(), name)
    }
}

internal fun localMatches(query: String, saved: List<Entry>, recent: List<Entry>): List<Place> {
    val words = query.folded().split(" ")
    val names = pointNames(saved + recent)
    fun hits(entries: List<Entry>, source: Origin) = entries.asSequence()
        .filterNot { it.route }
        .map {
            val point = it.points.first()
            val title = placeTitle(it.name) ?: names[point] ?: UNNAMED_PIN
            Place(title, point.label(), point, source)
        }
        .filter { item -> query.isBlank() || words.all { word -> word in item.name.folded() } }
        .take(8).toList()
    return hits(saved, Origin.SAVED) + hits(recent, Origin.RECENT)
}

// Keep the server's relevance as a strong signal. Proximity breaks close ties, and
// an exact match across the world can still outrank a partial match down the road.
internal fun rankPlaces(query: String, places: List<Place>, centre: Point?): List<Place> {
    val text = query.folded()
    val tokens = text.split(" ")
    var remote = 0
    val scored = places.take(40).map { item ->
        val name = item.name.folded()
        val local = item.origin == Origin.SAVED || item.origin == Origin.RECENT
        val order = if (local) 0 else remote++
        val score = if (text.isBlank()) 0.0 else {
            val match = when {
                name == text -> 100
                name.startsWith(text) -> 60
                text in name -> 44
                tokens.all { it in name } -> 35
                else -> 0
            }
            val bias = if (centre == null) 0.0 else 15.0 / (1.0 + centre.distance(item.point) / 15000)
            match + bias + (if (local) 22 else 14 - order * 2)
        }
        item to score
    }
    val out = mutableListOf<Place>()
    for ((place, _) in scored.sortedByDescending { it.second }) {
        if (out.none {
                val distance = it.point.distance(place.point)
                if (place.name == UNNAMED_PIN || it.name == UNNAMED_PIN) it.point == place.point
                else distance < 3 || (it.name.folded() == place.name.folded() && distance < 120)
            })
            out.add(place)
        if (out.size == 12) break
    }
    return out
}

internal fun parsePlaces(json: String): List<Place> {
    val features = JSONObject(json).getJSONArray("features")
    return buildList {
        for (i in 0 until minOf(features.length(), 20)) {
            val feature = features.optJSONObject(i) ?: continue
            val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            val point = runCatching { Point(coords.getDouble(1), coords.getDouble(0)) }.getOrNull() ?: continue
            val p = feature.optJSONObject("properties") ?: continue
            fun value(key: String) = if (p.isNull(key)) "" else p.optString(key).trim().take(140)
            val street = listOf(value("housenumber"), value("street")).filter(String::isNotBlank).joinToString(" ")
            val parts = listOf(street, value("locality"), value("district"), value("city"),
                value("state"), value("postcode"), value("country")).filter(String::isNotBlank).distinct()
            val name = value("name").ifBlank { parts.firstOrNull().orEmpty() }
            if (name.isEmpty()) continue
            val address = parts.filterNot { it.equals(name, true) }.joinToString(", ")
            add(Place(name, address.ifEmpty { point.label() }, point, Origin.PHOTON, value("osm_value")))
        }
    }
}

internal fun searchUrl(query: String, centre: Point?): HttpUrl {
    val url = "https://photon.komoot.io/api/".toHttpUrl().newBuilder()
        .addQueryParameter("q", query).addQueryParameter("limit", "12")
    if (centre != null) {
        fun rounded(x: Double) = (round(x * 100) / 100).toString()
        url.addQueryParameter("lat", rounded(centre.lat)).addQueryParameter("lon", rounded(centre.lon))
            .addQueryParameter("zoom", "11").addQueryParameter("location_bias_scale", "0.5")
    }
    return url.build()
}

private val http by lazy {
    OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
}

private suspend fun photon(url: HttpUrl): List<Place> = suspendCancellableCoroutine { result ->
    val call = http.newCall(Request.Builder().url(url).header("User-Agent", USER_AGENT).build())
    result.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) { result.resumeWithException(e) }
        override fun onResponse(call: Call, response: Response) {
            try {
                val places = response.use {
                    if (!it.isSuccessful) throw IOException("Search unavailable")
                    parsePlaces(it.body!!.byteStream().boundedText())
                }
                result.resume(places)
            } catch (e: Exception) { result.resumeWithException(e) }
        }
    })
}

@Suppress("DEPRECATION")
private suspend fun geocode(context: Context, query: String): List<Place> = withContext(Dispatchers.IO) {
    if (!Geocoder.isPresent()) throw IOException("No device geocoder")
    Geocoder(context).getFromLocationName(query, 8).orEmpty().mapNotNull { item ->
        if (!item.hasLatitude() || !item.hasLongitude()) return@mapNotNull null
        val p = runCatching { Point(item.latitude, item.longitude) }.getOrNull() ?: return@mapNotNull null
        val address = item.getAddressLine(0).orEmpty()
        val name = item.featureName ?: item.locality ?: address.substringBefore(',')
        Place(name.ifBlank { query }, address.ifEmpty { p.label() }, p, Origin.DEVICE)
    }
}

internal class PlaceSearch(private val context: Context) {
    // This cache lives only until the search window closes.
    private val cache = object : LinkedHashMap<HttpUrl, List<Place>>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<HttpUrl, List<Place>>?) = size > 32
    }

    suspend fun find(query: String, centre: Point?): List<Place> {
        val url = searchUrl(query, centre)
        cache[url]?.let { return it }
        val matches = try {
            photon(url)
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { null }
        if (!matches.isNullOrEmpty()) return matches.also { cache[url] = it }
        currentCoroutineContext().ensureActive()
        if (query.length < 3) return matches ?: throw IOException("Search unavailable")
        return try {
            geocode(context, query).also { cache[url] = it }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { matches ?: throw IOException("Search unavailable") }
    }
}

// Only called for an explicit, confirmed request. Reverse lookups can suggest
// a nearby feature and cannot recreate a search term discarded by older builds.
internal suspend fun nearbyTitle(point: Point): String? {
    val url = "https://photon.komoot.io/reverse".toHttpUrl().newBuilder()
        .addQueryParameter("lat", point.lat.toString())
        .addQueryParameter("lon", point.lon.toString())
        .addQueryParameter("radius", "0.15")
        .addQueryParameter("limit", "1").build()
    val result = photon(url).firstOrNull() ?: return null
    return placeTitle(result.name)
}
