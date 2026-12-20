package dev.mynk.waymark

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.*
import org.maplibre.android.style.layers.*
import org.maplibre.android.style.layers.PropertyFactory.*

internal data class PrintColors(val land: String, val residential: String, val water: String,
    val green: String, val building: String, val lane: String, val avenue: String,
    val motorway: String, val text: String, val tower: String)

internal val BaseMap.colors: PrintColors? get() = when (this) {
    BaseMap.GOOGLE -> PrintColors("#F5F6F8","#EFF2F4","#87D6FA","#B4EAC2","#D8DFE7",
        "#FFFFFF","#C4D4ED","#91ACD3","#334559","#BDD0E1")
    BaseMap.APPLE -> PrintColors("#FBF8F3","#F4F0E9","#78CBF6","#ADE496","#E5DFD6",
        "#FFFFFF","#FFE399","#FFBC4F","#393643","#D5C7BD")
    BaseMap.GOOGLE_NIGHT -> PrintColors("#18212F","#1E2939","#0A3D60","#174437","#303E51",
        "#465872","#6988B5","#8DB5EF","#E0EBFE","#3F526C")
    BaseMap.APPLE_NIGHT -> PrintColors("#191A20","#23232C","#102E48","#1D4436","#373641",
        "#50505F","#B28858","#F1B968","#F4EFF7","#484653")
    BaseMap.OBSIDIAN -> PrintColors("#0c1419","#111d22","#103b4d","#183d32","#203039",
        "#364952","#5a737b","#b9a27f","#d7ecec","#425c66")
    BaseMap.MIDNIGHT -> PrintColors("#0a1229","#101c36","#114984","#104547","#202e50",
        "#3c507a","#668bc1","#d5a673","#eef5ff","#405e96")
    BaseMap.PAPER -> PrintColors("#f8f4e9","#f4efe4","#9cd4e4","#c4dfb7","#e2dbcf",
        "#fffefb","#fffefa","#ffca7d","#384548","#ccbda9")
    BaseMap.MONO -> PrintColors("#f4f4f4","#ededed","#c2c2c2","#dcdcdc","#d5d5d5",
        "#ffffff","#ffffff","#b4b4b4","#282828","#aeaeae")
    else -> null
}

internal fun Style.cartography(base: BaseMap) {
    val colors = base.colors
    if (colors != null) for (layer in layers) with(colors) {
        val id = layer.id.replace('-', '_')
        when (layer) {
            is BackgroundLayer -> layer.setProperties(backgroundColor(land))
            is FillLayer -> {
                val fill = if (base.city) base.cityFill(id, colors) else when {
                    id.startsWith("water") -> water
                    id.startsWith("building") -> building
                    id.contains("park") || id.contains("wood") || id.contains("grass") -> green
                    id.startsWith("landuse") -> residential
                    base == BaseMap.MONO -> land
                    else -> null
                }
                if (fill != null) layer.setProperties(fillColor(fill))
                if (base.city && base.dark && (id == "building_top" || id == "landcover_wood" || id == "highway_area"))
                    layer.setProperties(fillOutlineColor(land))
                if (base.city && id == "park") layer.setProperties(fillOpacity(.72f))
            }
            is LineLayer -> {
                val line = if (base.city) base.cityLine(id, colors) else when {
                    id.startsWith("water") -> water
                    id.endsWith("casing") -> if (base.dark) land else building
                    id.contains("motorway") || id.contains("trunk") -> motorway
                    id.contains("major") || id.contains("primary") || id.contains("secondary") -> avenue
                    id.startsWith("highway") || id.startsWith("bridge") || id.startsWith("tunnel") -> lane
                    base == BaseMap.MONO -> motorway
                    else -> null
                }
                if (line != null) layer.setProperties(lineColor(line))
            }
            is SymbolLayer -> if (!id.startsWith("road_oneway") && !id.contains("shield")) {
                layer.setProperties(textColor(text), textHaloColor(land), textHaloWidth(1.25f))
            }
        }
    }
    if (getSource("openmaptiles") == null) return
    if (base.city) cityLabels(base)
    val volume = FillExtrusionLayer("wm-buildings", "openmaptiles").withSourceLayer("building")
        .withProperties(fillExtrusionColor(colors?.tower ?: if (base.dark) "#3a5164" else "#c4c5c6"),
            fillExtrusionOpacity(.88f),
            fillExtrusionHeight(coalesce(get("render_height"), literal(5))),
            fillExtrusionBase(coalesce(get("render_min_height"), literal(0))))
    volume.minZoom = 14.5f
    // Dark has water labels below the flat buildings. Put towers above
    // the footprints and below the streets' labels in every base style.
    val all = layers
    val above = all.drop(all.indexOfLast { it.id.startsWith("building") } + 1)
        .firstOrNull { it is SymbolLayer }
    if (above == null) addLayer(volume) else addLayerBelow(volume, above.id)
}

internal fun Style.showDetail(detail: Detail) {
    for (layer in layers) {
        val id = layer.id
        val show = when {
            id == "wm-buildings" -> detail.buildings && detail.raised
            id == "wm-address" || id.startsWith("building") -> detail.buildings
            id == "wm-park-name" -> detail.places
            id.startsWith("railway") || id == "poi_transit" || id == "airport" -> detail.transit
            id.startsWith("poi_") -> detail.places
            id.startsWith("highway") || id.startsWith("bridge") || id.startsWith("tunnel") ||
                id.startsWith("road_") -> detail.roads
            else -> continue
        }
        layer.setProperties(visibility(if (show) Property.VISIBLE else Property.NONE))
    }
}
