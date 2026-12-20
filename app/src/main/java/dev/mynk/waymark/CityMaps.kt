package dev.mynk.waymark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.PathParser
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.*
import org.maplibre.android.style.layers.*
import org.maplibre.android.style.layers.PropertyFactory.*

// Original, scalable Waymark pictograms. Each feature uses the same category
// for its badge and its label, so the two still match when labels collide.
internal enum class Landmark(val tags: String, val badge: String, val label: String, val nightLabel: String, val path: String) {
    FOOD("restaurant fast_food food_court ice_cream bakery","FF8124","A5440D","FFB474",
        "M6 5V10Q6 12 9 12T12 10V5M9 5V19M18 19V5Q15 7 15 13H18"),
    CAFE("cafe bar pub biergarten","B66B36","854315","EBB890",
        "M5 7H16V12Q16 16 11 16H10Q5 16 5 12ZM16 8H18Q21 10 18 12H16M5 19H17"),
    RETAIL("shop shopping mall marketplace grocery supermarket clothes convenience department_store books florist","2184DD","12599D","8AC8FF",
        "M6 9H18L19 18H5ZM9 10V8Q9 4 12 4T15 8V10"),
    TRAVEL("rail bus airport ferry_terminal station subway train_station bus_station bus_stop tram_stop","306BE2","164AB4","9AB9FF",
        "M6 8Q6 5 9 5H15Q18 5 18 8V16H6ZM6 12H18M9 16L7 19M15 16L17 19M9 14H9.2M15 14H15.2"),
    HEALTH("hospital clinic doctors dentist pharmacy veterinary health_centre","F04C60","B32043","FF99AD",
        "M10 5H14V10H19V14H14V19H10V14H5V10H10Z"),
    NATURE("park garden forest playground zoo nature_reserve recreation_ground pitch sports_centre stadium","23AA6C","0C7849","82DFAD",
        "M12 4L6 12H9L5 16H19L15 12H18ZM12 16V20"),
    STAY("lodging hotel hostel guest_house motel resort apartment campsite","A553CB","80379D","DCA5FC",
        "M5 6V18M5 15H19V18M5 10H9V14M11 14V10H16Q19 10 19 13V15"),
    CULTURE("attraction museum theatre cinema monument castle historic memorial gallery arts_centre viewpoint place_of_worship","895ACF","6834AC","C9AEFF",
        "M5 9L12 5L19 9ZM7 12V16M12 12V16M17 12V16M5 19H19"),
    STUDY("school library university kindergarten college","5776AB","345385","A6C6F2",
        "M4 10L12 6L20 10L12 14ZM7 12V16Q12 19 17 16V12M20 10V15"),
    MONEY("bank atm post_office","099B99","016E70","67DAD9",
        "M12 4V20M16 7H10Q7 7 7 9.5T10 12H14Q17 12 17 14.5T14 17H8"),
    PARKING("parking parking_entrance","4984B7","2A5686","8EC8F6",
        "M9 19V6H13Q17 6 17 10T13 14H9"),
    OTHER("","718591","435664","C1CEDD",
        "M12 20Q6 14 6 10A6 6 0 1 1 18 10Q18 14 12 20ZM11 10A1 1 0 1 0 13 10A1 1 0 1 0 11 10")
    ;
    val key get() = "wm-${name.lowercase()}"

    fun bitmap(soft: Boolean, night: Boolean): Bitmap {
        val result = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
        result.density = 480
        val canvas = Canvas(result)
        canvas.scale(3f, 3f)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = if (night) Color.rgb(17, 23, 33) else Color.WHITE
        }
        fun shape(inset: Float) {
            if (soft) canvas.drawRoundRect(inset, inset, 24-inset, 24-inset, 7f, 7f, pen)
            else canvas.drawCircle(12f, 12f, 12-inset, pen)
        }
        shape(.25f)
        pen.color = Color.parseColor("#$badge")
        shape(1.5f)
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 2.1f
        pen.color = Color.WHITE
        canvas.scale(.88f, .88f, 12f, 12f)
        canvas.drawPath(PathParser.createPathFromPathData(path), pen)
        return result
    }
}

internal fun landmarkExpression(value: (Landmark) -> String): Expression {
    fun match(field: String, fallback: Expression): Expression {
        val args = mutableListOf(Expression.get(field))
        for (kind in Landmark.entries) {
            if (kind.tags.isBlank()) continue
            for (tag in kind.tags.split(' ')) {
                args.add(Expression.literal(tag))
                args.add(Expression.literal(value(kind)))
            }
        }
        args.add(fallback)
        return Expression.match(*args.toTypedArray())
    }
    return match("subclass", match("class", Expression.literal(value(Landmark.OTHER))))
}

internal fun BaseMap.cityFill(id: String, p: PrintColors): String? {
    val soft = apple
    if (dark) return when {
        id.startsWith("water") -> p.water
        id == "building_top" -> if (soft) "#3D3C47" else "#35455B"
        id.startsWith("building") -> p.building
        id == "landuse_commercial" -> if (soft) "#383028" else "#333342"
        id == "landuse_industrial" -> if (soft) "#302C38" else "#2D3042"
        id == "landuse_school" -> if (soft) "#322E4A" else "#2D3552"
        id == "landuse_hospital" -> if (soft) "#482937" else "#432C42"
        id == "landcover_wood" -> if (soft) "#143A30" else "#12392F"
        id == "landcover_sand" -> "#494134"
        id.contains("ice_shelf") || id.contains("glacier") -> "#394D61"
        id == "landuse_cemetery" || id.contains("park") || id.contains("grass") -> p.green
        id == "highway_area" || id.endsWith("pier") -> p.lane
        else -> p.residential
    }
    return when {
        id.startsWith("water") -> p.water
        id == "building_top" -> if (soft) "#F4EFEB" else "#E6E8EC"
        id.startsWith("building") -> p.building
        id == "landuse_commercial" -> if (soft) "#FFF0CF" else "#FFF2CB"
        id == "landuse_industrial" -> if (soft) "#E4E4F1" else "#E5E4EC"
        id == "landuse_school" -> if (soft) "#E1DEFA" else "#ECE4F5"
        id == "landuse_hospital" -> if (soft) "#FFDCE3" else "#FFDFE6"
        id == "landcover_wood" -> if (soft) "#91D790" else "#93D1AC"
        id == "landcover_sand" -> "#FFE7AB"
        id == "landuse_cemetery" || id.contains("park") || id.contains("grass") -> p.green
        id.startsWith("landuse") -> p.residential
        else -> null
    }
}

internal fun BaseMap.cityLine(id: String, p: PrintColors): String? {
    val soft = apple
    if (dark) return when {
        id.startsWith("water") -> p.water
        id.contains("railway") && id.contains("hatching") -> p.land
        id.contains("railway_transit") -> if (soft) "#AC91E2" else "#8B9FE1"
        id.contains("railway") -> "#73809B"
        id.contains("boundary") -> "#887C96"
        id == "ferry" -> "#568BA9"
        id.endsWith("casing") -> p.land
        id.endsWith("path") -> if (soft) "#887966" else "#74859C"
        id.contains("motorway") || id.contains("trunk") -> p.motorway
        id.contains("primary") -> p.avenue
        id.contains("secondary") -> if (soft) "#696677" else "#566C8B"
        else -> p.lane
    }
    return when {
        id.startsWith("water") -> p.water
        id.contains("railway") -> when {
            "hatching" in id -> "#FFFFFF"
            "transit" in id -> if (soft) "#8865D2" else "#6A87DA"
            else -> "#A2AABE"
        }
        id.contains("boundary") -> "#AC9DAD"
        !id.startsWith("highway") && !id.startsWith("bridge") && !id.startsWith("tunnel") -> null
        id.endsWith("casing") -> if (soft) "#D6CCBE" else "#C6D1DC"
        id.endsWith("path") -> if (soft) "#BBA78B" else "#99A9B9"
        id.contains("motorway") || id.contains("trunk") -> p.motorway
        id.contains("primary") -> p.avenue
        id.contains("secondary") -> if (soft) "#FFF9E5" else "#F8FCFF"
        else -> p.lane
    }
}

internal fun Style.cityLabels(base: BaseMap) {
    val soft = base.apple
    val night = base.dark
    val halo = if (night) base.colors!!.land else "#FFFFFF"
    val icons = hashMapOf<String, Bitmap>()
    for (kind in Landmark.entries) icons[kind.key] = kind.bitmap(soft, night)
    addImages(icons)
    val glyph = landmarkExpression { it.key }
    val tone = Expression.toColor(landmarkExpression { if (night) "#${it.nightLabel}" else "#${it.label}" })
    val font = arrayOf("Noto Sans Regular")
    for (layer in layers.filterIsInstance<SymbolLayer>()) {
        val id = layer.id
        when {
            id.startsWith("poi_") -> {
                val threshold = when (id) {
                    "poi_r1" -> 13f
                    "poi_r7" -> 14.25f
                    "poi_r20" -> 15.25f
                    else -> 12f
                }
                if (id != "poi_transit") {
                    val rank = get("rank")
                    val band = when (id) {
                        "poi_r1" -> all(gte(rank, 1), lt(rank, 7))
                        "poi_r7" -> all(gte(rank, 7), lt(rank, 20))
                        else -> gte(rank, 20)
                    }
                    // Keep transit in its own layer so its visibility switch works.
                    val kind = get("class")
                    layer.setFilter(all(has("name"), neq(kind, "airport"), neq(kind, "rail"), neq(kind, "bus"),
                        any(eq(geometryType(), "Point"), eq(geometryType(), "MultiPoint")), band))
                }
                layer.minZoom = threshold + if (soft) .35f else 0f
                layer.setProperties(iconImage(glyph), iconSize(if (soft) .91f else .84f),
                    textFont(font), textSize(if (soft) 13f else 12.5f),
                    textColor(tone), textHaloColor(halo), textHaloWidth(1.6f),
                    textHaloBlur(.35f), textMaxWidth(8.5f), textOptional(!soft),
                    textVariableAnchor(arrayOf("top","bottom","left","right")),
                    textOffset(arrayOf(0f,0f)), textRadialOffset(1f), iconPadding(3f), textPadding(2f))
            }
            id.startsWith("water") -> layer.setProperties(textColor(if (night) "#8DD7FF" else "#156397"),
                textHaloColor(if (night) halo else "#DAF6FF"))
            id.startsWith("highway-name") -> layer.setProperties(textFont(font),
                textColor(if (night) "#E2E6EF" else if (soft) "#62616A" else "#46566C"), textHaloColor(halo), textHaloWidth(1.35f))
            id.startsWith("label_") -> layer.setProperties(textHaloColor(halo), textHaloWidth(1.7f))
        }
    }
    val names = Expression.coalesce(Expression.get("name:latin"), Expression.get("name"))
    fun addText(id: String, sourceLayer: String, text: Expression, zoom: Float, ink: String, size: Float) {
        val layer = SymbolLayer(id, "openmaptiles").withSourceLayer(sourceLayer)
            .withProperties(textField(text), textFont(font), textSize(size), textColor(ink),
                textHaloColor(halo), textHaloWidth(1.2f), textPadding(4f), textMaxWidth(9f))
        layer.minZoom = zoom
        // Give road and place names priority over extra labels in crowded areas.
        val anchor = getLayer("poi_r20")
        if (anchor != null) addLayerBelow(layer, anchor.id) else addLayer(layer)
    }
    addText("wm-park-name", "park", names, 12f, if (night) "#85E1B1" else "#20723F", 13f)
    addText("wm-address", "housenumber", Expression.toString(Expression.get("housenumber")),
        17.25f, if (night) "#BBC5D3" else "#737781", 11f)
}
