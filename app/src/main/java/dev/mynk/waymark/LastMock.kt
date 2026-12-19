package dev.mynk.waymark

import android.content.Context

// A single snapshot, independent of saved routes, search results and live device fixes.
internal class LastMock(context: Context) {
    private val prefs = context.getSharedPreferences("last_mock", Context.MODE_PRIVATE)

    fun read(): Point? = prefs.getString("point", null)?.let { Point.parse(it) }

    fun save(point: Point) {
        val value = "${point.lat},${point.lon}"
        if (value != prefs.getString("point", null)) prefs.edit().putString("point", value).apply()
    }
}
