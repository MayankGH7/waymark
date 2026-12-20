package dev.mynk.waymark

import android.content.Context
import android.graphics.Color
import androidx.compose.runtime.*
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdate
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.layers.*
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.MultiPoint
import java.io.IOException

internal fun Point.latLng() = LatLng(lat.coerceIn(-85.05112878, 85.05112878), lon)

// Enforce cached-only mode even if the device has a working network connection.
private object TileNetwork {
    @Volatile var online = false
    val client = OkHttpClient.Builder().addInterceptor { chain ->
        if (!online) throw IOException("Map downloads disabled")
        chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
    }.build()
}

internal fun createMap(context: Context, model: Planner, initial: Point): VectorMap? {
    try {
        MapLibre.getInstance(context)
        TileNetwork.online = model.options.online
        HttpRequestUtil.setOkHttpClient(TileNetwork.client)
        MapLibre.setConnected(if (TileNetwork.online) null else false)
        return VectorMap(context, model, initial)
    } catch (_: LinkageError) {
        // Hosts without the Android native renderer can still use coordinate entry.
        return null
    }
}

// Improve road and label contrast without inverting artwork or changing daylight styles.
private fun Style.nightPalette() {
    val colors = mapOf(
        "background" to "#101d2b", "landuse_residential" to "#162434",
        "water" to "#114c68", "waterway" to "#24688c",
        "landcover_wood" to "#18433f", "landuse_park" to "#1c4841",
        "building" to "#263a4c", "highway_path" to "#4b706f",
        "highway_minor" to "#405368", "highway_major_casing" to "#162536",
        "highway_major_inner" to "#617b93", "highway_major_subtle" to "#617b93",
        "highway_motorway_inner" to "#d7a368", "highway_motorway_subtle" to "#d7a368"
    )
    for (layer in layers) {
        if (layer is SymbolLayer && !layer.id.startsWith("road_oneway")) {
            layer.setProperties(textColor("#dbeaf7"), textHaloColor("#122230"), textHaloWidth(1.4f))
        }
        val color = colors[layer.id] ?: continue
        when (layer) {
            is BackgroundLayer -> layer.setProperties(backgroundColor(color))
            is LineLayer -> layer.setProperties(lineColor(color))
            is FillLayer -> layer.setProperties(fillColor(color))
        }
    }
}

private class RouteLayers(style: Style, ink: Int) {
    private val halo = CircleLayer("waymark-halo", "waymark-pin")
    private val travelled = GeoJsonSource("waymark-done")
    private val route = GeoJsonSource("waymark-route")
    private val stops = GeoJsonSource("waymark-stops")
    private val device = GeoJsonSource("waymark-device")
    private val pin = GeoJsonSource("waymark-pin")
    private var lastPath: List<Point>? = null
    private var lastPoint: Point? = null

    init {
        style.addSource(route)
        style.addSource(travelled)
        style.addSource(stops)
        style.addSource(pin)
        style.addSource(device)
        fun stroke(id: String, size: Float, color: Int) {
            style.addLayer(LineLayer(id, route.id).withProperties(
                lineColor(color), lineWidth(size), lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)))
        }
        stroke("waymark-casing", 7.5f, Color.WHITE)
        stroke("waymark-track", 4.5f, ink)
        style.addLayer(LineLayer("waymark-progress", travelled.id).withProperties(
            lineWidth(4.5f), lineColor("#657382"), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
        style.addLayer(CircleLayer("waymark-waypoints", stops.id).withProperties(
            circleRadius(4f), circleColor(Color.WHITE), circleStrokeColor(ink), circleStrokeWidth(2f)))
        style.addLayer(halo.withProperties(
            circleRadius(20f), circleColor(ink), circleOpacity(.17f),
            circleStrokeColor(ink), circleStrokeWidth(1.3f), circleStrokeOpacity(.64f)))
        style.addLayer(CircleLayer("waymark-center", pin.id).withProperties(
            circleRadius(8f), circleColor(ink), circleStrokeColor(Color.WHITE), circleStrokeWidth(3f)))
        style.addLayer(CircleLayer("waymark-you-halo", device.id).withProperties(
            circleRadius(21f), circleColor("#4285f4"), circleOpacity(.2f)))
        style.addLayer(CircleLayer("waymark-you", device.id).withProperties(
            circleRadius(7f), circleColor("#246bea"), circleStrokeColor(Color.WHITE), circleStrokeWidth(2.5f)))
    }

    fun breathe(out: Boolean, duration: Long) {
        val transition = TransitionOptions(duration, 0L)
        halo.setCircleRadiusTransition(transition)
        halo.setCircleOpacityTransition(transition)
        halo.setCircleStrokeOpacityTransition(transition)
        halo.setProperties(circleRadius(if (out) 26f else 16f),
            circleOpacity(if (out) .08f else .28f), circleStrokeOpacity(if (out) .22f else .74f))
    }

    fun showDevice(point: Point?) {
        if (point == null) device.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        else device.setGeoJson(point.geo())
    }

    private var lastProgress = -1f
    fun progress(track: Track?, fraction: Float) {
        if (lastProgress == fraction) return
        lastProgress = fraction
        val done = track?.completed(fraction).orEmpty()
        if (done.size >= 2) travelled.setGeoJson(MultiLineString.fromLngLats(segments(done)))
        else travelled.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    fun update(path: List<Point>, point: Point) {
        // The planner replaces its immutable path when edited. A GPS tick only changes the pin.
        if (path !== lastPath) {
            lastPath = path
            lastProgress = -1f
            if (path.size >= 2) {
                route.setGeoJson(MultiLineString.fromLngLats(segments(path)))
                stops.setGeoJson(MultiPoint.fromLngLats(stopsForDisplay(path).map { it.geo() }))
            } else {
                val empty = FeatureCollection.fromFeatures(emptyList())
                route.setGeoJson(empty)
                if (path.size == 1) stops.setGeoJson(path.first().geo()) else stops.setGeoJson(empty)
            }
        }
        if (lastPoint != point) {
            lastPoint = point
            pin.setGeoJson(point.geo())
        }
    }
}

internal class VectorMap(context: Context, private val model: Planner, initial: Point) : DefaultLifecycleObserver {
    private val options = model.options
    private val saved = model.viewport?.takeIf { it.focus == model.focus && it.startZoom == options.zoom }
    private val camera = CameraPosition.Builder().target((saved?.center ?: initial).latLng())
        .zoom(saved?.zoom ?: options.zoom.toDouble()).bearing(saved?.bearing ?: 0.0)
        .tilt(if (options.perspective) 47.0 else saved?.tilt ?: 0.0).build()
    val view = MapView(context, MapLibreMapOptions.createFromAttributes(context)
        .camera(camera).minZoomPreference(2.0).maxZoomPreference(21.0)
        .textureMode(true).logoEnabled(false).attributionEnabled(false)
        .rotateGesturesEnabled(true).tiltGesturesEnabled(true).compassEnabled(false)
        .foregroundLoadColor(Color.TRANSPARENT))
    private var map: MapLibreMap? = null
    private var edges = IntArray(4)
    private var out = false
    private val pulse = object : Runnable {
        override fun run() {
            if (!active || disposed || options.lowPower || options.motion == 0 || !options.pulse ||
                !android.animation.ValueAnimator.areAnimatorsEnabled()) return
            val duration = if (options.motion == 2) 950L else 1550L
            out = !out
            layers?.breathe(out, duration)
            view.postDelayed(this, duration + 100)
        }
    }

    fun insets(left: Int, top: Int, right: Int, bottom: Int) {
        edges = intArrayOf(left, top, right, bottom)
        map?.let { applyInsets(it) }
    }

    private fun applyInsets(ready: MapLibreMap) {
        if (view.width <= edges[0] + edges[2] || view.height <= edges[1] + edges[3]) return
        val padded = CameraPosition.Builder(ready.cameraPosition)
            .padding(edges.map { it.toDouble() }.toDoubleArray()).build()
        ready.moveCamera(CameraUpdateFactory.newCameraPosition(padded))
    }

    private var layers: RouteLayers? = null
    private var disposed = false
    private var active = false
    private var started = false
    private var generation = 0
    private val fallback = Runnable {
        if (!disposed && loading && !failed) {
            failed = true
            loadStyle()
        }
    }
    private var path = emptyList<Point>()
    private var devicePoint: Point? = null
    private var cursor = initial
    private var focus = model.focus
    private var pendingFocus = false
    private var playing = false
    private var following = false
    private var base: BaseMap? = null
    private var ink = 0
    private var detail: Detail? = null
    private var tilt = options.perspective
    private var cinematic = false
    private var lastPan = 0L
    private var lastPaint = 0L
    private var motion: android.animation.ValueAnimator? = null
    private var previous: Fix? = null
    private var track: Track? = null
    private var fraction = 0f
    private var editing = false
    val editor = MapEditor(view, model) { draft, pin ->
        editing = draft != null
        layers?.update(draft ?: path, pin ?: cursor)
    }
    var inspect: (Point, String?) -> Unit = { _, _ -> }
    var north by mutableFloatStateOf(0f)
        private set
    var tilted by mutableStateOf(false)
        private set
    var tap: (Point) -> Unit = {}
    var failed by mutableStateOf(false)
        private set
    var loading by mutableStateOf(true)
        private set
    var pausedFollow by mutableStateOf(false)
        private set

    init {
        view.onCreate(null)
        view.addOnDidFailLoadingMapListener {
            if (!disposed && !failed) {
                failed = true
                // Keep the pin and route usable if there is no cached map style.
                view.post { if (!disposed && failed) loadStyle() }
            }
        }
        view.getMapAsync { ready ->
            if (disposed) return@getMapAsync
            map = ready
            ready.setTileCacheEnabled(true)
            ready.setPrefetchZoomDelta(if (options.lowPower) 0 else 3)
            if (options.lowPower) view.setMaximumFps(30)
            @Suppress("ClickableViewAccessibility")
            view.setOnTouchListener { _, event -> !disposed && editor.touch(ready, event) }
            ready.addOnMapLongClickListener { pos ->
                if (pos.latitude !in -90.0..90.0) return@addOnMapLongClickListener false
                val point = Point(pos.latitude, pos.wrap().longitude)
                inspect(point, place(ready, pos))
                true
            }
            applyInsets(ready)
            if (devicePoint != null) {
                ready.moveCamera(CameraUpdateFactory.newLatLngZoom(devicePoint!!.latLng(), 16.0))
            } else if (following && !pausedFollow) {
                followCamera(previous)
            } else if (pendingFocus) {
                ready.moveCamera(CameraUpdateFactory.newLatLng(cursor.latLng()))
            }
            ready.addOnMapClickListener { position ->
                if (position.latitude !in -90.0..90.0) return@addOnMapClickListener false
                val point = Point(position.latitude, position.wrap().longitude)
                if (!playing && model.mode == 0 && base?.slug == "bright") {
                    val poi = place(ready, position, true)
                    if (poi != null) inspect(point, poi) else tap(point)
                } else tap(point)
                true
            }
            ready.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE && following) {
                    pausedFollow = true
                }
            }
            ready.addOnCameraIdleListener {
                if (!disposed) {
                    north = ready.cameraPosition.bearing.toFloat()
                    tilted = ready.cameraPosition.tilt > 1.0
                    rememberCamera()
                }
            }
            loadStyle()
        }
    }

    private fun place(ready: MapLibreMap, pos: LatLng, poiOnly: Boolean = false): String? {
        if (loading || failed) return null
        val p = ready.projection.toScreenLocation(pos)
        val hits = if (poiOnly) ready.queryRenderedFeatures(p, "poi_r20","poi_r7","poi_r1","poi_transit")
            else ready.queryRenderedFeatures(p)
        return hits.firstNotNullOfOrNull { feature ->
            listOf("name:en", "name", "name_en").firstNotNullOfOrNull { key ->
                feature.getStringProperty(key)?.takeIf { it.isNotBlank() }?.take(100)
            }
        }
    }

    fun update(style: BaseMap, color: Int, trace: List<Point>, point: Point, live: Boolean,
               current: Fix?, route: Track?, paused: Boolean, details: Detail, perspective: Boolean,
               follow: Boolean, cinema: Boolean) {
        val ended = playing && !live
        val moved = cursor != point
        val jump = focus != model.focus
        val resume = live && follow && (!following || cinematic != (cinema && trace.size > 1))
        val changed = trace !== path
        val prior = previous
        val oldCinema = cinematic
        path = trace
        cursor = point
        focus = model.focus
        playing = live
        following = live && follow
        cinematic = following && cinema && trace.size > 1
        track = route
        fraction = if (live) current?.fraction ?: 0f else 0f
        previous = current
        if (resume) pausedFollow = false
        if (base != style || ink != color) {
            base = style
            ink = color
            detail = details
            retry()
        } else if (detail != details) {
            detail = details
            map?.style?.takeIf { it.isFullyLoaded }?.showDetail(details)
        }
        if (tilt != perspective || oldCinema != cinematic) {
            tilt = perspective
            if (!cinematic) orient(if (tilt) 47.0 else 0.0, 0.0)
        }
        val now = android.os.SystemClock.uptimeMillis()
        if (!editing && (changed || moved || ended || paused || jump || resume)) {
            motion?.cancel()
            val session = Playback.session
            if (!changed && live && active && !paused && options.animate && options.motion != 0 &&
                current != null && prior != null && route != null && current.fraction > prior.fraction &&
                (session == null || session.options.jitter == 0) && !options.lowPower &&
                android.animation.ValueAnimator.areAnimatorsEnabled()) {
                motion = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = if (session == null) 50L else session.options.tickMs.coerceAtMost(850L)
                    interpolator = android.view.animation.LinearInterpolator()
                    addUpdateListener {
                        layers?.update(path, displayPoint(route, prior, current, it.animatedFraction))
                    }
                    start()
                }
            } else {
                layers?.update(path, point)
            }
            if (changed || ended || paused || now - lastPaint >= 150 || fraction == 1f || fraction == 0f) {
                layers?.progress(route, fraction)
                lastPaint = now
            }
        }
        if (jump || (ended && !pausedFollow && options.follow)) recenter()
        else if (following && !pausedFollow && (moved || resume)) {
            if (resume || (!trackingMove && now - lastPan >= 160)) {
                lastPan = now
                followCamera(current)
            }
        }
    }

    private fun orient(angle: Double, direction: Double) {
        val position = map?.cameraPosition ?: return
        move(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(position)
            .tilt(angle).bearing(direction).build()))
    }

    fun resetNorth() {
        if (playing) pausedFollow = true
        options.perspective = false
        orient(0.0, 0.0)
    }

    private fun followCamera(fix: Fix?) {
        val pos = map?.cameraPosition ?: return
        val next = CameraPosition.Builder(pos).target(cursor.latLng())
        if (cinematic) {
            next.tilt(52.0)
            if (fix != null && fix.fraction < 1f) next.bearing(fix.bearing.toDouble())
        }
        if (options.speedZoom && path.size > 1) next.zoom(speedZoom(Playback.session?.options?.speed ?: options.speed))
        move(CameraUpdateFactory.newCameraPosition(next.build()))
    }

    fun retry() {
        failed = false
        loadStyle()
    }

    private fun loadStyle() {
        val ready = map ?: return
        val selected = base ?: return
        val token = ++generation
        layers = null
        loading = true
        val style = if (failed) {
            val bg = if (selected.dark) "#192730" else "#e5eeec"
            Style.Builder().fromJson("""{"version":8,"sources":{},"layers":[{"id":"paper","type":"background","paint":{"background-color":"$bg"}}]}""")
        } else Style.Builder().fromUri(selected.url)
        view.removeCallbacks(fallback)
        if (!failed) view.postDelayed(fallback, if (options.online) 15000L else 2000L)
        ready.setStyle(style) { loaded ->
            if (!disposed && token == generation) {
                if (!failed) {
                    if (selected == BaseMap.NIGHT) loaded.nightPalette()
                    loaded.cartography(selected)
                    detail?.let(loaded::showDetail)
                }
                layers = RouteLayers(loaded, ink).also {
                    it.update(path, cursor)
                    it.showDevice(devicePoint)
                    it.progress(track, fraction)
                }
                loading = false
            }
        }
    }

    private var trackingMove = false
    private fun move(update: CameraUpdate) {
        val ready = map ?: return
        if (!options.animate || options.duration == 0) ready.moveCamera(update)
        else {
            trackingMove = true
            ready.easeCamera(update, options.duration, object : MapLibreMap.CancelableCallback {
                override fun onFinish() { trackingMove = false }
                override fun onCancel() { trackingMove = false }
            })
        }
    }

    fun devicePosition(point: Point?, centre: Boolean = false) {
        if (disposed) return
        devicePoint = point
        layers?.showDevice(point)
        if (point != null && centre) {
            val zoom = maxOf(map?.cameraPosition?.zoom ?: 0.0, 16.0)
            move(CameraUpdateFactory.newLatLngZoom(point.latLng(), zoom))
        }
    }

    fun zoom(delta: Double) = move(CameraUpdateFactory.zoomBy(delta))
    fun recenter() {
        if (disposed) return
        pausedFollow = false
        pendingFocus = map == null
        if (following) followCamera(previous) else move(CameraUpdateFactory.newLatLng(cursor.latLng()))
    }

    fun fit() {
        if (path.size < 2 || view.width == 0 || view.height == 0) return
        val bounds = LatLngBounds.Builder().includes(path.map { it.latLng() }).build()
        val pad = (view.resources.displayMetrics.density * 48).toInt()
            .coerceAtMost(minOf(view.width - edges[0] - edges[2], view.height - edges[1] - edges[3]).coerceAtLeast(0) / 5)
        if (playing) pausedFollow = true
        move(CameraUpdateFactory.newLatLngBounds(bounds, edges[0] + pad, edges[1] + pad, edges[2] + pad, edges[3] + pad))
    }

    private fun rememberCamera() {
        if (disposed || devicePoint != null) return
        val current = map?.cameraPosition ?: return
        val target = current.target?.wrap() ?: return
        if (target.latitude in -90.0..90.0 && target.longitude in -180.0..180.0)
            model.viewport = Viewport(Point(target.latitude, target.longitude), current.zoom, focus, options.zoom, current.bearing, current.tilt)
    }

    override fun onStart(owner: LifecycleOwner) {
        if (!disposed && !started) { view.onStart(); started = true }
    }
    override fun onResume(owner: LifecycleOwner) {
        if (!disposed && !active) { view.onResume(); active = true; view.post(pulse) }
    }
    override fun onPause(owner: LifecycleOwner) {
        if (active) {
            editor.cancel()
            motion?.cancel()
            layers?.update(path, cursor)
            view.removeCallbacks(pulse)
            view.onPause()
            active = false
        }
    }
    override fun onStop(owner: LifecycleOwner) {
        if (started) { view.onStop(); started = false }
    }
    override fun onDestroy(owner: LifecycleOwner) {
        if (disposed) return
        rememberCamera()
        view.removeCallbacks(fallback)
        view.setOnTouchListener(null)
        disposed = true
        onPause(owner)
        onStop(owner)
        layers = null
        map = null
        view.onDestroy()
    }
}
