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

const val USER_AGENT = "Waymark/1.0 (dev.mynk.waymark; https://gitlab.com/MayankGL7/waymark)"

fun roadRoute(stops: List<Point>): List<Point> {
    require(stops.size in 2..25)
    val args = stops.joinToString(";") { "${it.lon},${it.lat}" }
    val url = URL("https://router.project-osrm.org/route/v1/driving/$args?overview=simplified&geometries=geojson")
    val conn = url.openConnection() as HttpsURLConnection
    return try {
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.connectTimeout = 8000
        conn.readTimeout = 12000
        val obj = JSONObject(conn.inputStream.boundedText())
        val line = obj.getJSONArray("routes").getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates")
        require(line.length() in 2..5000)
        List(line.length()) {
            val pair = line.getJSONArray(it)
            Point(pair.getDouble(1), pair.getDouble(0))
        }
    } finally { conn.disconnect() }
}

class Library(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private fun read(key: String) = runCatching { decode(prefs.getString(key, null)!!) }.getOrDefault(emptyList())
    var saved by mutableStateOf(read("saved"))
        private set
    var recent by mutableStateOf(read("recent"))
        private set

    fun save(items: List<Entry>): Boolean {
        if (items.size > 2000 || items.sumOf { it.points.size } > 30000) return false
        prefs.edit().putString("saved", encode(items)).apply()
        saved = items
        return true
    }

    fun history(entry: Entry?) {
        recent = if (entry == null) emptyList() else (listOf(entry) + recent.filter { it.points != entry.points })
            .take(20).let { entries ->
                var count = 0
                entries.takeWhile { count += it.points.size; count <= 30000 }
            }
        prefs.edit().putString("recent", encode(recent)).apply()
    }
}
