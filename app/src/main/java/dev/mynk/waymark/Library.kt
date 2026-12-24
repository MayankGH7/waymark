package dev.mynk.waymark

import android.content.Context
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class Entry(val name: String, val points: List<Point>) {
    init { require(name.isNotBlank() && name.length <= 80 && points.size in 1..5000) }
    val route get() = points.size > 1
}

fun encode(items: List<Entry>): String {
    val data = JSONArray()
    for (entry in items) {
        val vertices = JSONArray()
        entry.points.forEach { vertices.put(JSONArray().put(it.lat).put(it.lon)) }
        data.put(JSONObject().put("name", entry.name).put("points", vertices))
    }
    return JSONObject().put("waymark", 1).put("items", data).toString()
}

fun decode(text: String): List<Entry> {
    val root = JSONObject(text)
    require(root.getInt("waymark") == 1)
    val data = root.getJSONArray("items")
    require(data.length() <= 2000)
    var remaining = 30000
    return List(data.length()) { index ->
        val item = data.getJSONObject(index)
        val coords = item.getJSONArray("points")
        remaining -= coords.length()
        require(remaining >= 0 && coords.length() in 1..5000)
        Entry(item.getString("name"), List(coords.length()) {
            val pair = coords.getJSONArray(it)
            Point(pair.getDouble(0), pair.getDouble(1))
        })
    }
}

fun InputStream.boundedText(): String = bufferedReader().use { reader ->
    val text = StringBuilder()
    val buf = CharArray(8192)
    while (true) {
        val n = reader.read(buf)
        if (n < 0) break
        require(text.length + n <= 3_000_000)
        text.append(buf, 0, n)
    }
    text.toString()
}

const val USER_AGENT = "Waymark/2.3 (dev.mynk.waymark; https://gitlab.com/MayankGL7/waymark)"

internal enum class Routing(val label: String, val server: String) {
    DRIVE("Drive", "router.project-osrm.org"),
    WALK("Walk", "routing.openstreetmap.de/routed-foot"),
    CYCLE("Cycle", "routing.openstreetmap.de/routed-bike")
}

internal data class RoadOption(val line: List<Point>, val length: Double)

internal fun routingUrl(stops: List<Point>, mode: Routing): URL {
    require(stops.size in 2..25)
    val args = stops.joinToString(";") { "${it.lon},${it.lat}" }
    val extra = if (stops.size == 2) "&alternatives=true" else ""
    return URL("https://${mode.server}/route/v1/driving/$args?overview=simplified&geometries=geojson$extra")
}

internal fun readRoutes(json: String): List<RoadOption> {
    val routes = JSONObject(json).getJSONArray("routes")
    return (0 until routes.length().coerceAtMost(3)).mapNotNull { index ->
        val item = routes.getJSONObject(index)
        val line = item.getJSONObject("geometry").getJSONArray("coordinates")
        if (line.length() !in 2..5000) return@mapNotNull null
        val points = List(line.length()) {
            val pair = line.getJSONArray(it)
            Point(pair.getDouble(1), pair.getDouble(0))
        }
        val length = item.getDouble("distance")
        if (!length.isFinite() || length <= 0.0) null else RoadOption(points, length)
    }.distinctBy { it.line }.also { require(it.isNotEmpty()) }
}

internal fun roadRoutes(stops: List<Point>, mode: Routing): List<RoadOption> {
    val conn = routingUrl(stops, mode).openConnection() as HttpsURLConnection
    return try {
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.connectTimeout = 8000
        conn.readTimeout = 12000
        conn.instanceFollowRedirects = false
        readRoutes(conn.inputStream.boundedText())
    } finally { conn.disconnect() }
}

class Library(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private fun read(key: String) = runCatching { decode(prefs.getString(key, null)!!) }.getOrDefault(emptyList())
    var saved by mutableStateOf(read("saved"))
        private set
    var recent by mutableStateOf(read("recent"))
        private set

    private var searches by mutableStateOf(read("searches"))
    val hasHistory get() = searches.isNotEmpty() || recent.isNotEmpty()
    internal val recentPins get() = (searches + recent.filterNot { it.route }).distinctBy { it.points.first() }

    fun nameAt(point: Point, history: Boolean): String? {
        val entries = if (history) saved + searches + recent else saved
        return entries.firstNotNullOfOrNull { item ->
            if (!item.route && item.points.first() == point) placeTitle(item.name) else null
        }
    }

    internal fun rememberPin(entry: Entry) {
        if (entry.route) return
        val name = placeTitle(entry.name) ?: nameAt(entry.points.first(), true) ?: UNNAMED_PIN
        searches = (listOf(entry.copy(name = name)) + searches.filter { it.points != entry.points }).take(20)
        prefs.edit().putString("searches", encode(searches)).apply()
    }

    internal fun fillMissingName(point: Point, value: String, previous: String? = null) {
        val name = placeTitle(value) ?: return
        fun update(items: List<Entry>) = items.map {
            val old = placeTitle(it.name)
            val replace = old == null || (old == previous && needsEnglish(old) && !needsEnglish(name))
            if (!it.route && it.points.first() == point && replace) it.copy(name = name) else it
        }
        recent = update(recent)
        searches = update(searches)
        prefs.edit().putString("recent", encode(recent)).putString("searches", encode(searches)).apply()
    }

    fun save(items: List<Entry>): Boolean {
        if (items.size > 2000 || items.sumOf { it.points.size } > 30000) return false
        prefs.edit().putString("saved", encode(items)).apply()
        saved = items
        return true
    }

    fun history(entry: Entry?) {
        if (entry == null) {
            searches = emptyList()
            prefs.edit().remove("searches").apply()
        } else if (!entry.route) rememberPin(entry)
        recent = if (entry == null) emptyList() else (listOf(entry) + recent.filter { it.points != entry.points })
            .take(20).let { entries ->
                var count = 0
                entries.takeWhile { count += it.points.size; count <= 30000 }
            }
        prefs.edit().putString("recent", encode(recent)).apply()
    }
}
