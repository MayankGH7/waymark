package dev.mynk.waymark

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*

@Composable
fun Search(m: Planner) {
    val context = LocalContext.current
    val search = remember { PlaceSearch(context.applicationContext) }
    Dialog(onDismissRequest = { m.dialog = "" }, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        PlacePicker(m, search::find)
    }
}

@Composable
internal fun PlacePicker(m: Planner, lookup: suspend (String, Point?) -> List<Place>) {
    val c = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val anchor = remember { m.viewport?.center ?: m.selected }
    var near by rememberSaveable { mutableStateOf(true) }
    var input by rememberSaveable { mutableStateOf("") }
    var submit by remember { mutableIntStateOf(0) }
    val query = input.trim()
    val online = m.options.online
    val coordinate = remember(query) { Point.parse(query) }
    val numeric = coordinateInput(query)
    val centre = if (near) anchor else null
    val local = remember(query, m.library.saved, m.library.recent, m.options.history) {
        localMatches(query, m.library.saved, if (m.options.history) m.library.recent else emptyList())
    }
    val fetch = online && !numeric && coordinate == null && query.isNotEmpty() &&
        (query.length >= 2 || submit > 0)
    var remote by remember(query, near, online, submit) { mutableStateOf(emptyList<Place>()) }
    var busy by remember(query, near, online, submit) { mutableStateOf(fetch) }
    var failed by remember(query, near, online, submit) { mutableStateOf(false) }
    val results = remember(query, local, remote, near) {
        if (coordinate != null) listOf(Place("Go to coordinates", coordinate.label(), coordinate, Origin.COORDINATES))
        else rankPlaces(query, local + remote, centre)
    }
    val scroll = rememberLazyListState()
    fun close() { keyboard?.hide(); m.dialog = "" }
    fun choose(point: Point) { m.jump(point); close() }
    fun searchNow() {
        if (coordinate != null) choose(coordinate)
        else { keyboard?.hide(); submit++ }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query, near, online, submit) {
        scroll.scrollToItem(0)
        if (!fetch) return@LaunchedEffect
        if (submit == 0) delay(425)
        try {
            val response = lookup(query, centre)
            ensureActive()
            remote = response
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            busy = false
        }
    }

    Surface(Modifier.fillMaxSize(), color = c.surface) {
        Column(Modifier.safeDrawingPadding().imePadding().widthIn(max = 760.dp).padding(top = 10.dp)) {
            TextField(input, {
                if (input != it) { submit = 0; input = it.take(180) }
            }, Modifier.padding(horizontal = 12.dp).fillMaxWidth().focusRequester(focus),
                placeholder = { Text(if (online) "Search places or coordinates" else "Saved places or coordinates",
                    maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { IconButton(onClick = ::close) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to map")
                } },
                trailingIcon = { if (input.isNotEmpty()) IconButton(onClick = {
                    input = ""; submit = 0; focus.requestFocus(); keyboard?.show()
                }) { Icon(Icons.Rounded.Close, "Clear search") } },
                shape = RoundedCornerShape(26.dp), singleLine = true,
                colors = TextFieldDefaults.colors(focusedContainerColor = c.surfaceContainer,
                    unfocusedContainerColor = c.surfaceContainer,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { searchNow() }))
            if (online && !numeric && coordinate == null) {
                Row(Modifier.padding(start = 16.dp, top = 4.dp, end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(near, { near = true }, { Text("Near map") },
                        leadingIcon = { Icon(Icons.Rounded.NearMe, null, Modifier.size(17.dp)) })
                    FilterChip(!near, { near = false }, { Text("Worldwide") },
                        leadingIcon = { Icon(Icons.Rounded.Public, null, Modifier.size(17.dp)) })
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
            else Spacer(Modifier.height(2.dp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f), state = scroll) {
                if (query.isEmpty() && results.isNotEmpty()) item {
                    Text("Saved and recent", Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                }
                items(results) { place ->
                    Suggestion(place, anchor, m.options.miles) { choose(place.point) }
                }
                if (failed || (results.isEmpty() && !busy)) item {
                    val hint = when {
                        failed -> "Online search is unavailable. Check your connection or enter coordinates."
                        numeric -> "Enter latitude and longitude, for example 28.6129, 77.2295."
                        !online -> "Offline search matches saved places, recent pins and coordinates."
                        query.isBlank() -> "Find a landmark, street, city or postcode, or paste coordinates."
                        !fetch -> "Keep typing to see suggestions."
                        else -> "No matching places. Try another spelling or add the city."
                    }
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                        Text(hint, color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        if (failed) TextButton(onClick = ::searchNow) { Text("Retry search") }
                    }
                }
            }
            HorizontalDivider()
            Text(when {
                !online -> "Offline · Local results only"
                numeric || coordinate != null -> "Coordinates stay on this device during search."
                near -> "Photon · © OpenStreetMap contributors · Uses approximate map centre"
                else -> "Photon · © OpenStreetMap contributors · Worldwide"
            }, Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                color = c.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Suggestion(place: Place, anchor: Point, miles: Boolean, choose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val icon = when (place.origin) {
        Origin.SAVED -> Icons.Rounded.Bookmark
        Origin.RECENT -> Icons.Rounded.History
        Origin.COORDINATES -> Icons.Rounded.GpsFixed
        else -> when (place.kind) {
            "aerodrome" -> Icons.Rounded.Flight
            "station", "halt" -> Icons.Rounded.Train
            "bus_stop", "bus_station" -> Icons.Rounded.DirectionsBus
            "cafe" -> Icons.Rounded.LocalCafe
            "restaurant", "fast_food" -> Icons.Rounded.Restaurant
            "park", "garden" -> Icons.Rounded.Park
            "city", "town" -> Icons.Rounded.LocationCity
            "hospital", "clinic" -> Icons.Rounded.LocalHospital
            else -> Icons.Rounded.Place
        }
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = choose).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = CircleShape, color = c.primaryContainer) {
            Icon(icon, null, Modifier.padding(10.dp).size(21.dp), tint = c.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(place.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(place.address, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        Text(distanceLabel(anchor.distance(place.point), miles), color = c.primary,
            style = MaterialTheme.typography.labelMedium)
    }
    HorizontalDivider(Modifier.padding(start = 69.dp))
}
