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

private fun Point.latLng() = LatLng(lat.coerceIn(-85.05112878, 85.05112878), lon)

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
    private val route = GeoJsonSource("waymark-route")
    private val stops = GeoJsonSource("waymark-stops")
    private val device = GeoJsonSource("waymark-device")
    private val pin = GeoJsonSource("waymark-pin")
    private var lastPath: List<Point>? = null
    private var lastPoint: Point? = null

    init {
        style.addSource(route)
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

    fun update(path: List<Point>, point: Point) {
        // The planner replaces its immutable path when edited. A GPS tick only changes the pin.
        if (path !== lastPath) {
            lastPath = path
            if (path.size >= 2) {
                route.setGeoJson(MultiLineString.fromLngLats(segments(path)))
                stops.setGeoJson(MultiPoint.fromLngLats(stopsForDisplay(path).map { it.geo() }))
            } else {
                val empty = FeatureCollection.fromFeatures(emptyList())
                route.setGeoJson(empty)
                stops.setGeoJson(empty)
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
        .zoom(saved?.zoom ?: options.zoom.toDouble()).build()
    val view = MapView(context, MapLibreMapOptions.createFromAttributes(context)
        .camera(camera).minZoomPreference(2.0).maxZoomPreference(21.0)
        .textureMode(true).logoEnabled(false).attributionEnabled(false)
        .rotateGesturesEnabled(false).tiltGesturesEnabled(false).compassEnabled(false)
        .foregroundLoadColor(Color.TRANSPARENT))
    private var map: MapLibreMap? = null
    private var edges = IntArray(4)
    private var out = false
    private val pulse = object : Runnable {
        override fun run() {
            if (!active || disposed || options.motion == 0 || !options.pulse ||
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
            applyInsets(ready)
            if (devicePoint != null) {
                ready.moveCamera(CameraUpdateFactory.newLatLngZoom(devicePoint!!.latLng(), 16.0))
            } else if ((following && !pausedFollow) || pendingFocus) {
                ready.moveCamera(CameraUpdateFactory.newLatLng(cursor.latLng()))
            }
            ready.addOnMapClickListener { position ->
                tap(Point(position.latitude, position.wrap().longitude))
                true
            }
            ready.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE && playing) {
                    pausedFollow = true
                }
            }
            ready.addOnCameraIdleListener { rememberCamera() }
            loadStyle()
        }
    }

    fun update(style: BaseMap, color: Int, trace: List<Point>, point: Point, live: Boolean) {
        val ended = playing && !live
        val moved = cursor != point
        val jump = focus != model.focus
        val follow = live && options.follow
        val resume = follow && !following
        path = trace
        cursor = point
        focus = model.focus
        playing = live
        following = follow
        if (resume) pausedFollow = false
        if (base != style || ink != color) {
            base = style
            ink = color
            retry()
        } else layers?.update(path, cursor)

        if (jump || resume || (ended && !pausedFollow && options.follow)) recenter()
        else if (moved && following && !pausedFollow) {
            // Leave the camera still through small updates. Pan before the pin reaches an edge.
            val ready = map ?: return
            val pixel = ready.projection.toScreenLocation(point.latLng())
            val width = view.width - edges[0] - edges[2]
            val height = view.height - edges[1] - edges[3]
            if (pixel.x - edges[0] !in width * .24f..width * .76f ||
                pixel.y - edges[1] !in height * .22f..height * .74f) {
                if (!trackingMove) move(CameraUpdateFactory.newLatLng(point.latLng()))
            }
        }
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
            val bg = if (selected == BaseMap.NIGHT) "#192730" else "#e5eeec"
            Style.Builder().fromJson("""{"version":8,"sources":{},"layers":[{"id":"paper","type":"background","paint":{"background-color":"$bg"}}]}""")
        } else Style.Builder().fromUri(selected.url)
        view.removeCallbacks(fallback)
        if (!failed) view.postDelayed(fallback, if (options.online) 15000L else 2000L)
        ready.setStyle(style) { loaded ->
            if (!disposed && token == generation) {
                if (!failed && selected == BaseMap.NIGHT) loaded.nightPalette()
                layers = RouteLayers(loaded, ink).also {
                    it.update(path, cursor)
                    it.showDevice(devicePoint)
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
        move(CameraUpdateFactory.newLatLng(cursor.latLng()))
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
            model.viewport = Viewport(Point(target.latitude, target.longitude), current.zoom, focus, options.zoom)
    }

    override fun onStart(owner: LifecycleOwner) {
        if (!disposed && !started) { view.onStart(); started = true }
    }
    override fun onResume(owner: LifecycleOwner) {
        if (!disposed && !active) { view.onResume(); active = true; view.post(pulse) }
    }
    override fun onPause(owner: LifecycleOwner) {
        if (active) { view.removeCallbacks(pulse); view.onPause(); active = false }
    }
    override fun onStop(owner: LifecycleOwner) {
        if (started) { view.onStop(); started = false }
    }
    override fun onDestroy(owner: LifecycleOwner) {
        if (disposed) return
        rememberCamera()
        view.removeCallbacks(fallback)
        disposed = true
        onPause(owner)
        onStop(owner)
        layers = null
        map = null
        view.onDestroy()
    }
}
