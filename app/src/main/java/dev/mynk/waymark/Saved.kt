package dev.mynk.waymark

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable
fun Heading(title: String, caption: String) {
    Column(Modifier.padding(top = 13.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!LocalOptions.current.appleUI) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val color = MaterialTheme.colorScheme.primary
            Canvas(Modifier.size(21.dp, 16.dp)) {
                val line = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, size.height * .18f)
                    lineTo(size.width * .24f, size.height * .92f)
                    lineTo(size.width * .50f, size.height * .33f)
                    lineTo(size.width * .76f, size.height * .92f)
                    lineTo(size.width, size.height * .18f)
                }
                drawPath(line, color, style = androidx.compose.ui.graphics.drawscope.Stroke(2.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Caption("Waymark")
        }
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        if (caption.isNotBlank()) Text(caption, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
        val c = MaterialTheme.colorScheme
        val places = library.saved.count { !it.route }
        val routes = library.saved.size - places
        Heading("Saved", if (playing) "Stop playback to load a different location."
            else "$places ${if (places == 1) "place" else "places"}   ·   $routes ${if (routes == 1) "route" else "routes"}")
        Choices(listOf("Places", "Routes", "Recent"), selected) { selected = it }
        if (items.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(112.dp).background(Brush.radialGradient(
                    listOf(c.primary.copy(.23f), c.primary.copy(.02f))), CircleShape)
                    .border(1.dp, c.primary.copy(.18f), CircleShape), contentAlignment = Alignment.Center) {
                    WayIcon(when (selected) {
                        1 -> Icons.Rounded.Route
                        2 -> Icons.Rounded.History
                        else -> Icons.Rounded.Bookmarks
                    }, null, Modifier.size(57.dp).background(c.primaryContainer, CircleShape).padding(13.dp),
                        tint = c.primary)
                }
                Spacer(Modifier.height(12.dp))
                Text(if (selected == 2) "No recent sessions" else "Nothing saved yet", style = MaterialTheme.typography.titleMedium)
                if (selected != 2) Text("Tap the bookmark on the map to save here.",
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                TextButton(onClick = { m.tab = 0 }) { Text("Go to map") }
            }
        } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { item ->
                val title = if (item.route) item.name else placeTitle(if (selected == 2) englishLabel(item.name) else item.name)
                    ?: library.nameAt(item.points.first(), m.options.history) ?: UNNAMED_PIN
                val subtitle = if (item.route) distanceLabel(remember(item) { Track(item.points).length }, m.options.miles)
                    else item.points.first().label()
                if (m.options.appleUI) PhoneSavedRow(item, subtitle, title, !playing,
                    if (selected == 2) null else ({ remove = item })) { m.load(item) }
                else Surface(shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, c.outlineVariant)) {
                    Row(Modifier.clickable(enabled = !playing) { m.load(item) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        WayIcon(if (item.route) Icons.Rounded.Route else Icons.Rounded.Place, null,
                            Modifier.size(44.dp).background(c.primaryContainer, RoundedCornerShape(15.dp)).padding(10.dp), tint = c.primary)
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(subtitle, fontSize = 12.sp, fontFamily = numberFont, color = c.onSurfaceVariant)
                        }
                        if (selected != 2) IconButton(onClick = { remove = item }) {
                            WayIcon(Icons.Rounded.DeleteOutline, "Delete ${item.name}")
                        }
                    }
                }
            }
        }
        if (m.options.appleUI && items.isNotEmpty() && selected != 2)
            Text("Swipe left to delete", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            FilledTonalButton(onClick = { import.launch(arrayOf("application/json", "text/plain")) }) { Text("Import JSON") }
            FilledTonalButton(onClick = { export.launch("Waymark.json") }, enabled = library.saved.isNotEmpty()) { Text("Export JSON") }
        }
    }
    remove?.let { item ->
        WayDialog(onDismissRequest = { remove = null }, title = { Text("Delete saved item?") },
            text = { Text(item.name) }, confirmButton = {
                TextButton(onClick = { library.save(library.saved - item); remove = null }) { Text("Delete") }
            }, dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
    }
}

@Composable
fun SaveEntry(m: Planner, entry: Entry) {
    var name by rememberSaveable { mutableStateOf(if (entry.route) "" else placeTitle(entry.name).orEmpty()) }
    val ctx = LocalContext.current
    WayDialog(onDismissRequest = { m.dialog = "" }, title = { Text(if (entry.route) "Save route" else "Save place") },
        text = { OutlinedTextField(name, { name = it.take(80) }, label = { Text("Name") }, singleLine = true) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = {
            val saved = m.library.save((listOf(entry.copy(name = name.trim())) + m.library.saved).distinct())
            ctx.message(if (saved) "Saved" else "Storage limit reached. Export and remove some items.")
            m.dialog = ""
        }) { Text("Save") } }, dismissButton = {
            TextButton(onClick = { m.dialog = "" }) { Text("Cancel") }
        })
}
