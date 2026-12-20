package dev.mynk.waymark

import android.graphics.PointF
import android.view.MotionEvent
import android.view.ViewConfiguration
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import kotlin.math.hypot

// A touch outside a handle belongs to MapLibre for the whole gesture. A drag
// previews geometry in the renderer and commits one undoable edit on release.
internal class MapEditor(private val view: MapView, private val model: Planner,
                         private val preview: (List<Point>?, Point?) -> Unit) {
    var enabled = false
    var drawing = false
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private val hit = 23f * view.resources.displayMetrics.density
    private val down = PointF()
    private var vertex = -1
    private var editing = false
    private var moved = false
    private var draft = emptyList<Point>()
    private var centre = model.selected
    private var resizing = false
    private val stroke = arrayListOf<Point>()
    private var ink = PointF()
    private var sketch = false
    private var circle = false
    private var radius = 0
    private var cancelled = false

    fun cancel() {
        if (editing) preview(null, null)
        editing = false
        stroke.clear()
    }

    fun touch(map: MapLibreMap, e: MotionEvent): Boolean {
        val pixel = PointF(e.x, e.y)
        fun distance(p: PointF) = hypot(pixel.x - p.x, pixel.y - p.y)
        fun xy(p: Point) = map.projection.toScreenLocation(p.latLng())
        fun location(): Point? {
            val pos = map.projection.fromScreenLocation(pixel).wrap()
            if (pos.latitude !in -85.05112878..85.05112878 || pos.longitude !in -180.0..180.0) return null
            return Point(pos.latitude, pos.longitude)
        }
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            cancel()
            if (!enabled || model.mode == 0) return false
            draft = model.stops
            centre = model.selected
            radius = model.options.radius
            circle = model.mode == 2
            sketch = !circle && drawing
            val point = location() ?: return false
            if (circle) {
                val edge = centre.move(radius.toDouble(), centre.heading(point))
                resizing = distance(xy(edge)) < minOf(hit, distance(xy(centre)) * .66f)
                if (!resizing && distance(xy(centre)) > hit) return false
            } else if (sketch) {
                stroke.add(point)
                ink = pixel
            } else {
                val indices = if (draft.size <= 25) draft.indices.toList() else listOf(0, draft.lastIndex)
                vertex = indices.minByOrNull { distance(xy(draft[it])) } ?: return false
                if (distance(xy(draft[vertex])) > hit) return false
            }
            down.set(pixel)
            cancelled = false
            editing = true
            moved = false
            return true
        }
        if (!editing) return false
        if (!enabled || e.pointerCount != 1 || model.stops !== draft || model.selected != centre ||
            circle != (model.mode == 2) || model.mode == 0 || sketch != (drawing && !circle)) cancelled = true
        val end = e.actionMasked == MotionEvent.ACTION_UP
        val point = location()
        if (cancelled || point == null || e.actionMasked == MotionEvent.ACTION_CANCEL) {
            if (end || e.actionMasked == MotionEvent.ACTION_CANCEL) cancel()
            return true
        }
        if (distance(down) > slop) moved = true
        if (moved) {
            when {
                circle -> {
                    val next = if (resizing) centre else point
                    val size = if (resizing) radiusFromDrag(centre, point) else radius
                    if (end) {
                        if (resizing) model.options.radius = size else model.selected = next
                    } else preview(next.circle(size), next)
                }
                sketch -> {
                    if (end || distance(ink) > hit * .45f) {
                        if (stroke.last() != point && stroke.size < 5000) stroke.add(point)
                        ink = pixel
                        if (end && stroke.size > 1) {
                            model.edit(stroke.toList())
                            model.selected = stroke.last()
                        } else if (!end) preview(stroke.toList(), point)
                    }
                }
                else -> {
                    val next = editVertex(draft, vertex, point)
                    if (end) {
                        model.edit(next)
                        model.selected = point
                    } else preview(next, point)
                }
            }
        } else if (end && !circle && !sketch) model.selected = draft[vertex]
        if (end) cancel()
        return true
    }
}
