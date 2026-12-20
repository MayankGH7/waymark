package dev.mynk.waymark

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.unit.dp

// Waymark's own 24-unit symbols. Share semantic names with the classic controls
// so accessibility descriptions and click targets stay identical across layouts.
private const val pin = "M12 22C10 19 4.8 14 4.8 9A7.2 7.2 0 1 1 19.2 9C19.2 14 14 19 12 22ZM12 6.6A2.4 2.4 0 1 0 12 11.4A2.4 2.4 0 1 0 12 6.6"
private const val bookmark = "M6 21V5Q6 3 8 3H16Q18 3 18 5V21L12 16.5Z"
private const val arrow = "M2.8 10.7L21.2 2.8L13.3 21.2L10.9 13.1Z"
private const val globe = "M12 2.5A9.5 9.5 0 1 0 12 21.5A9.5 9.5 0 1 0 12 2.5"
private const val train = "M5 15V6Q5 3 8 3H16Q19 3 19 6V15Q19 18 16 18H8Q5 18 5 15ZM5 11H19M8.5 14.5H9M15 14.5H15.5"
private val paths = mapOf(
    "Explore" to "M2 5L8.6 2.7L15.4 5L22 2.7V19L15.4 21.3L8.6 19L2 21.3ZM8.6 3V19M15.4 5V21",
    "Bookmarks" to "M7 21V7Q7 5 9 5H17Q19 5 19 7V21L13 17ZM4 17V5Q4 2 7 2H15",
    "Tune" to "M10 2H14L14.7 4.7L16.6 5.5L19 4.2L21.6 7.4L20 9.5L20.4 11.6L22 12.6L21 16.4L18.3 16.3L16.8 18L17 20.5L13.3 22L11.8 19.9L9.6 19.6L7.8 21.1L4.5 18.8L5.3 16.3L4.3 14.5L2 14L2.2 10L4.7 9.5L5.7 7.6L4.7 5.5L8 3.3L9.5 4.5ZM12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8",
    "Search" to "M10 3A7 7 0 1 0 10 17A7 7 0 1 0 10 3M15 15L21 21",
    "Layers" to "M2 8L12 2.7L22 8L12 13.3ZM2 12L12 17.3L22 12M2 16L12 21.3L22 16",
    "Fullscreen" to "M9 4H4V9M4 4L10 10M15 20H20V15M20 20L14 14",
    "FullscreenExit" to "M4 10H10V4M4 4L10 10M14 20V14H20M14 14L20 20",
    "CropFree" to "M3 9V5Q3 3 5 3H9M15 3H19Q21 3 21 5V9M21 15V19Q21 21 19 21H15M9 21H5Q3 21 3 19V15",
    "GpsFixed" to "M12 5A7 7 0 1 0 12 19A7 7 0 1 0 12 5M12 2V7M12 17V22M2 12H7M17 12H22M12 11V13",
    "GpsNotFixed" to globe + "M8 12H16M12 8V16",
    "MyLocation" to arrow, "NearMe" to arrow, "Navigation" to "M12 2L20 21L12 17L4 21Z",
    "KeyboardArrowUp" to "M5 15L12 8L19 15", "ChevronRight" to "M9 5L16 12L9 19",
    "ArrowBack" to "M15 4L7 12L15 20", "Check" to "M4 12L10 18L20 6",
    "Place" to pin, "Bookmark" to bookmark, "BookmarkAdd" to bookmark+"M9.5 9H14.5M12 6.5V11.5",
    "Route" to "M6 16A3 3 0 1 0 6 22A3 3 0 1 0 6 16M18 2A3 3 0 1 0 18 8A3 3 0 1 0 18 2M9 19H17A3.5 3.5 0 0 0 17 12H7A3.5 3.5 0 0 1 7 5H15",
    "Radar" to globe+"M12 12L20 6M16 12A4 4 0 1 1 12 8",
    "ContentCopy" to "M8 9Q8 7 10 7H18Q20 7 20 9V19Q20 21 18 21H10Q8 21 8 19ZM5 16Q4 16 4 14V5Q4 3 6 3H14Q16 3 16 4",
    "PlayArrow" to "M6 4Q6 2 8 3L21 11Q22.5 12 21 13L8 21Q6 22 6 20Z",
    "Pause" to "M6 4H10V20H6ZM14 4H18V20H14Z", "Stop" to "M4 6Q4 4 6 4H18Q20 4 20 6V18Q20 20 18 20H6Q4 20 4 18Z",
    "Visibility" to "M1.5 12Q12 -3 22.5 12Q12 27 1.5 12ZM12 8.7A3.3 3.3 0 1 0 12 15.3A3.3 3.3 0 1 0 12 8.7",
    "Sensors" to "M12 10A2 2 0 1 0 12 14A2 2 0 1 0 12 10M8 8Q4 12 8 16M16 8Q20 12 16 16M5 5Q-1 12 5 19M19 5Q25 12 19 19",
    "Add" to "M4 12H20M12 4V20", "Remove" to "M4 12H20",
    "Clear" to "M5 5L19 19M5 19L19 5", "Close" to "M6 6L18 18M6 18L18 6",
    "Gesture" to "M3 21L5 15L17 3Q18 2 19 3L21 5Q22 6 21 7L9 19ZM15 5L19 9M5 15L9 19",
    "AltRoute" to "M12 21V16Q12 10 5 8M4 13V7H10M12 17V14Q12 7 19 5M14 4H20V10",
    "SwapHoriz" to "M3 8H21L17 4M21 16H3L7 20", "Undo" to "M8 4L3 9L8 14M4 9H14Q21 9 21 16V19",
    "DeleteOutline" to "M3 6H21M9 6V3H15V6M5.5 6L6.5 19Q6.5 21 9 21H15Q17.5 21 17.5 19L18.5 6M10 10V17M14 10V17",
    "History" to "M2 5V10H7M3 10A9 9 0 1 1 4 17M12 7V12L16 14",
    "Public" to globe+"M2.5 12H21.5M12 2.5Q4 12 12 21.5Q20 12 12 2.5",
    "SatelliteAlt" to "M3 8Q4 20 16 21ZM9 15L14 10M13 3Q20 4 21 11M13 7Q16 7 17 11M5 17L3 21H10",
    "Flight" to "M11 9V4Q12 0 13 4V9L22 14V16L13 13V18L16 20V22L12 21L8 22V20L11 18V13L2 16V14Z",
    "Train" to train+"M9 18L6 21M15 18L18 21", "DirectionsBus" to train+"M7 18V21M17 18V21M3 8V11M21 8V11",
    "LocalCafe" to "M4 8H17V13Q17 19 11 19H10Q4 19 4 13ZM17 9H19Q23 9 21 13L17 14M3 21H19M8 5V3M12 5V3",
    "Restaurant" to "M4 3V9Q7 13 10 9V3M7 3V21M19 3Q14 6 14 14H19M19 3V21",
    "Park" to "M12 2L6 10H9L4 17H20L15 10H18ZM12 17V22",
    "LocationCity" to "M3 21V9H10V3H20V21ZM7 13V14M7 17V18M14 7H16M14 11H16M14 15H16",
    "LocalHospital" to "M9 3H15V9H21V15H15V21H9V15H3V9H9Z"
)

internal fun phoneSymbol(name: String): ImageVector? {
    val key = name.substringAfterLast('.')
    val path = paths[key] ?: return null
    val solid = key in listOf("PlayArrow","Stop","Pause","MyLocation","NearMe","Bookmark","Navigation")
    val ink = SolidColor(Color.Black)
    return ImageVector.Builder(key, 24.dp, 24.dp, 24f, 24f,
        autoMirror = key in listOf("ArrowBack", "ChevronRight", "Undo")).apply {
        addPath(PathParser().parsePathString(path).toNodes(), fill = if (solid) ink else null,
            stroke = ink, strokeLineWidth = if (solid) .9f else 1.85f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()
}

@Composable
internal fun WayIcon(icon: ImageVector, description: String?, modifier: Modifier = Modifier,
                     tint: Color = LocalContentColor.current) {
    val vector = if (LocalOptions.current.appleUI) remember(icon) { phoneSymbol(icon.name) ?: icon } else icon
    Icon(vector, description, modifier, tint)
}
