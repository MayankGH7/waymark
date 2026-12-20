package dev.mynk.waymark

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
private fun Group(name: String, body: @Composable ColumnScope.() -> Unit) {
    Text(name, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp))
    Surface(shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
    }
}

@Composable
private fun Toggle(name: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(value, onCheckedChange = onChange)
    }
}

@Composable
private fun Range(name: String, value: Int, limits: IntRange, label: String, change: (Int) -> Unit) {
    Column {
        Row {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Slider(value.toFloat(), { change(it.roundToInt()) },
            valueRange = limits.first.toFloat()..limits.last.toFloat())
    }
}

@Composable
fun Preferences(m: Planner) {
    val o = m.options
    val ctx = LocalContext.current
    var clear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading("Settings", "Waymark 1.3  ·  Changes save automatically")
        FilledTonalButton(onClick = { m.dialog = "setup" }, modifier = Modifier.fillMaxWidth()) { Text("Mock location setup") }
        Group("Appearance") {
            Choices(listOf("System", "Light", "Dark"), o.theme) { o.theme = it }
            Choices(listOf("Lagoon", "Iris", "Ember"), o.accent) { o.accent = it }
            Choices(listOf("Kilometres", "Miles"), if (o.miles) 1 else 0) { o.miles = it == 1 }
            Toggle("Haptic feedback", o.haptics) { o.haptics = it }
            Toggle("Keep screen awake", o.keepAwake) { o.keepAwake = it }
        }
        Group("Playback") {
            if (Playback.session != null) Text("Playback changes apply to the next session.")
            Range("Speed", o.speed, 1..180, o.speedText) { o.speed = it }
            Choices(listOf("Walk", "Cycle", "Drive"), listOf(5, 18, 50).indexOf(o.speed)) {
                o.speed = listOf(5, 18, 50)[it]
            }
            Toggle("Loop route", o.loop) { o.loop = it }
            Text("Update interval")
            Choices(listOf("0.5 s", "1 s", "2 s", "5 s"), o.interval) { o.interval = it }
            Range("Stop after", o.timeout, 0..5, if (o.timeout == 0) "Manual" else "${o.stopMinutes} min") { o.timeout = it }
        }
        Group("Location signal") {
            Range("Accuracy", o.accuracy, 1..100, "±${o.accuracy} m") { o.accuracy = it }
            Range("Altitude", o.altitude, -400..9000, "${o.altitude} m") { o.altitude = it }
            Range("Random offset", o.jitter, 0..100, if (o.jitter == 0) "Off" else "${o.jitter} m") { o.jitter = it }
            if (supportsGoogle) Toggle("Google fused location", o.google) { o.google = it }
            Toggle("Simulate network provider too", o.network) { o.network = it }
            Text("GPS is always simulated. Provider changes take effect on the next start.",
                style = MaterialTheme.typography.bodySmall)
        }
        Group("Map") {
            Range("Starting zoom", o.zoom, 2..19, "${o.zoom}×") { o.zoom = it }
            Toggle("Animate map movement", o.animate) { o.animate = it }
            Toggle("Follow playback", o.follow) { o.follow = it }
            MapChoices(o)
        }
        Group("Privacy & storage") {
            Toggle("Online maps and place search", o.online) { o.online = it }
            Text("Online maps use OpenFreeMap. Live searches send text to Photon and may use the device geocoder. Near map includes a rounded map centre. Coordinates and saved places work offline.",
                style = MaterialTheme.typography.bodySmall)
            Toggle("Keep recent sessions", o.history) { o.history = it }
            TextButton(onClick = { clear = true }, enabled = m.library.recent.isNotEmpty()) { Text("Clear history") }
            TextButton(onClick = {
                runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://gitlab.com/MayankGL7/waymark"))) }
            }) { Text("Source code · MIT license") }
        }
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false }, title = { Text("Clear recent sessions?") },
        text = { Text("Your saved places and routes will stay on this device.") },
        confirmButton = { TextButton(onClick = { m.library.history(null); clear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("Cancel") } })
}
