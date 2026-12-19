package dev.mynk.waymark

import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable
fun Heading(title: String, caption: String) {
    Column(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(caption, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Saved(m: Planner, playing: Boolean) {
    val library = m.library
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var remove by remember { mutableStateOf<Entry?>(null) }
    val items = when (selected) {
        0 -> library.saved.filterNot { it.route }
        1 -> library.saved.filter { it.route }
        else -> library.recent
    }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val snapshot = library.saved
            val result = withContext(Dispatchers.IO) {
                runCatching { checkNotNull(ctx.contentResolver.openOutputStream(uri, "wt"))
                    .bufferedWriter().use { it.write(encode(snapshot)) } }
            }
            ctx.message(if (result.isSuccess) "Saved to file" else "Could not write this file")
        }
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val incoming = withContext(Dispatchers.IO) {
                runCatching { decode(checkNotNull(ctx.contentResolver.openInputStream(uri)).boundedText()) }.getOrNull()
            }
            val ok = incoming != null && library.save((library.saved + incoming).distinct())
            ctx.message(if (ok) "Merged saved items" else "Invalid or oversized Waymark file")
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Saved", if (playing) "Stop playback to load a different location." else "Places and routes on this device")
        Choices(listOf("Places", "Routes", "Recent"), selected) { selected = it }
        if (items.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Bookmarks, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(if (selected == 2) "No recent sessions" else "Nothing saved yet", fontWeight = FontWeight.Bold)
                if (selected != 2) Text("Use the bookmark on the map to save here.", style = MaterialTheme.typography.bodySmall)
            }
        } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { item ->
                Surface(shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.clickable(enabled = !playing) { m.load(item) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(if (item.route) Icons.Rounded.Route else Icons.Rounded.Place, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (item.route) distanceLabel(remember(item) { Track(item.points).length }, m.options.miles)
                                else item.points.first().label(), style = MaterialTheme.typography.bodySmall)
                        }
                        if (selected != 2) IconButton(onClick = { remove = item }) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete ${item.name}")
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { import.launch(arrayOf("application/json", "text/plain")) }) { Text("Import JSON") }
            TextButton(onClick = { export.launch("Waymark.json") }, enabled = library.saved.isNotEmpty()) { Text("Export JSON") }
        }
    }
    remove?.let { item ->
        AlertDialog(onDismissRequest = { remove = null }, title = { Text("Delete saved item?") },
            text = { Text(item.name) }, confirmButton = {
                TextButton(onClick = { library.save(library.saved - item); remove = null }) { Text("Delete") }
            }, dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
    }
}

@Composable
fun SaveEntry(m: Planner, entry: Entry) {
    var name by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    AlertDialog(onDismissRequest = { m.dialog = "" }, title = { Text(if (entry.route) "Save route" else "Save place") },
        text = { OutlinedTextField(name, { name = it.take(80) }, label = { Text("Name") }, singleLine = true) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = {
            val saved = m.library.save((listOf(entry.copy(name = name.trim())) + m.library.saved).distinct())
            ctx.message(if (saved) "Saved" else "Storage limit reached. Export and remove some items.")
            m.dialog = ""
        }) { Text("Save") } }, dismissButton = {
            TextButton(onClick = { m.dialog = "" }) { Text("Cancel") }
        })
}

@Suppress("DEPRECATION")
@Composable
fun Search(m: Planner) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun choose(point: Point) { m.jump(point); m.dialog = "" }
    fun find() {
        if (busy || query.isBlank()) return
        Point.parse(query)?.let { choose(it); return }
        if (!m.options.online || query.all { it in "0123456789. ,+-" }) {
            error = "Enter latitude (−90 to 90) and longitude (−180 to 180)."
            return
        }
        busy = true
        scope.launch {
            results = withContext(Dispatchers.IO) {
                runCatching {
                    Geocoder(context).getFromLocationName(query.trim(), 6).orEmpty().mapNotNull {
                        if (!it.hasLatitude() || !it.hasLongitude()) return@mapNotNull null
                        val p = Point(it.latitude, it.longitude)
                        Entry((it.getAddressLine(0) ?: p.label()).take(80), listOf(p))
                    }
                }.getOrDefault(emptyList())
            }
            busy = false
            error = if (results.isEmpty()) "No result. Check your connection or enter coordinates." else ""
        }
    }
    AlertDialog(onDismissRequest = { m.dialog = "" }, title = { Text("Find a location") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it.take(180); error = ""; results = emptyList() },
                    enabled = !busy, singleLine = true,
                    label = { Text(if (m.options.online) "Place or coordinates" else "Coordinates") },
                    placeholder = { Text("28.6129, 77.2295") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { find() }))
                if (busy) LinearProgressIndicator()
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                results.forEach { item ->
                    Text(item.name, Modifier.fillMaxWidth().clickable { choose(item.points.first()) }.padding(vertical = 10.dp))
                    HorizontalDivider()
                }
                if (m.options.online) Text("Place names use your device’s geocoder. Coordinates are parsed locally.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }, confirmButton = { TextButton(onClick = { find() }, enabled = !busy && query.isNotBlank()) { Text("Find") } },
        dismissButton = { TextButton(onClick = { m.dialog = "" }) { Text("Cancel") } })
}
