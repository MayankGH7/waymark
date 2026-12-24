package dev.mynk.waymark

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

@Composable
private fun Group(name: String, heading: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Caption(name, heading.padding(start = 6.dp, top = 11.dp))
    val c = MaterialTheme.colorScheme
    val phone = LocalOptions.current.appleUI
    Surface(shape = RoundedCornerShape(if (phone) 16.dp else 24.dp), color = c.surface.copy(.94f),
        border = if (phone) null else BorderStroke(1.dp, c.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = body)
    }
}

@Composable
internal fun Toggle(name: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    val o = LocalOptions.current
    val tick = feedback()
    val phone = o.appleUI
    val offset by animateDpAsState(if (value) { if (phone) 20.dp else 18.dp } else 0.dp,
        if (phone && o.duration > 0) spring(.82f, 900f) else tween(o.duration), label = name)
    val track by animateColorAsState(if (value) { if (phone) Color(0xff34c759) else c.primary } else c.onSurface.copy(.18f),
        tween(o.duration), label = "Switch")
    Row(Modifier.fillMaxWidth().heightIn(min = 45.dp).toggleable(value, role = Role.Switch) {
        tick()
        onChange(it)
    }, verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (phone) Box(Modifier.size(51.dp,31.dp).background(track, CircleShape).padding(2.dp)) {
            Box(Modifier.offset(x = offset).size(27.dp).background(Color.White, CircleShape))
        } else Box(Modifier.size(48.dp, 30.dp).background(track, CircleShape).padding(4.dp)) {
            Box(Modifier.offset(x = offset).size(22.dp).background(if (value) c.onPrimary else c.onSurface, CircleShape))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Rail(value: Int, limits: IntRange, name: String, modifier: Modifier = Modifier, change: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val tick = feedback()
    val phone = LocalOptions.current.appleUI
    val progress = ((value - limits.first).toFloat() / (limits.last - limits.first)).coerceIn(0f, 1f)
    Slider(value.toFloat(), { change(it.roundToInt()) }, modifier.semantics { contentDescription = name },
        valueRange = limits.first.toFloat()..limits.last.toFloat(), onValueChangeFinished = tick,
        thumb = {
            if (phone) Box(Modifier.size(27.dp).background(Color.White, CircleShape)
                .border(1.dp, Color.Black.copy(.12f), CircleShape))
            else Box(Modifier.size(23.dp).background(c.primary.copy(.18f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(16.dp).background(c.primary, CircleShape)
                    .border(3.dp, c.onSurface, CircleShape))
            }
        }, track = {
            Box(Modifier.fillMaxWidth().height(if (phone) 4.dp else 6.dp).clip(CircleShape).background(c.onSurface.copy(.12f))) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(if (phone) c.primary else c.primary.copy(.52f), c.primary))))
            }
        })
}

@Composable
private fun Range(name: String, value: Int, limits: IntRange, label: String, change: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(label, color = MaterialTheme.colorScheme.primary, fontFamily = numberFont, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold)
        }
        Rail(value, limits, name, change = change)
    }
}

@Composable
private fun Swatches(o: Options) {
    val c = MaterialTheme.colorScheme
    val tick = feedback()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(Palette.OBSIDIAN, Palette.GLACIER, Palette.NEBULA, Palette.SOLAR, Palette.AURORA).forEach { p ->
            val selected = o.palette == p
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).semantics {
                this.selected = selected
                role = Role.RadioButton
            }.clickable {
                tick()
                if (o.appleUI) o.appleAccent = p.ordinal else o.accent = p.ordinal
            }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(if (o.appleUI) 39.dp else 47.dp).border(2.dp, if (selected) c.primary else c.outlineVariant, CircleShape)
                    .padding(5.dp).then(if (o.appleUI) Modifier.background(p.appleTint(LocalAppDark.current), CircleShape)
                        else Modifier.background(Brush.linearGradient(listOf(p.glow, p.edge, p.paper)), CircleShape)),
                    contentAlignment = Alignment.Center) {
                    if (selected) WayIcon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = Color(0xff091422))
                }
                Text(p.title, fontSize = 11.sp, color = if (selected) c.primary else c.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun Preferences(m: Planner) {
    val o = m.options
    val ctx = LocalContext.current
    var clear by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val target = m.settingsTarget
    // Measure the requested heading inside the scroll content. Its position depends
    // on font scale, interface, and which controls are available on this device.
    var headingY by remember(target) { mutableStateOf<Int?>(null) }
    fun anchor(section: SettingsSection) = if (target != section) Modifier else
        Modifier.onGloballyPositioned { headingY = it.positionInParent().y.roundToInt() }
    LaunchedEffect(target, headingY) {
        val offset = headingY ?: return@LaunchedEffect
        if (target != null && m.settingsTarget == target) {
            scroll.scrollTo(offset)
            m.settingsTarget = null
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading("Settings", if (o.appleUI) "" else "Waymark 2.3.2   /   Changes save automatically")
        Group("Interface") {
            Choices(listOf("Waymark", "Apple"), if (o.appleUI) 1 else 0,
                listOf(Icons.Rounded.Explore, Icons.Rounded.Layers)) { o.appleUI = it == 1 }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (o.appleUI) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer)
            .clickable { m.dialog = "setup" }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (o.appleUI) PhoneBadge(Icons.Rounded.SatelliteAlt, Color(0xff007aff))
            else WayIcon(Icons.Rounded.SatelliteAlt, null, tint = MaterialTheme.colorScheme.primary)
            Text("Mock location setup", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            WayIcon(Icons.Rounded.ChevronRight, null)
        }
        Group("Appearance") {
            Choices(listOf("System", "Light", "Dark"), o.theme) { o.theme = it }
            if (o.appleUI) {
                HorizontalDivider()
                Text("Accent colour", style = MaterialTheme.typography.bodyMedium)
            }
            Swatches(o)
            Toggle("AMOLED black in dark mode", o.oled) { o.oled = it }
            Range("Panel opacity", o.opacity, 60..100, "${o.opacity}%") { o.opacity = it }
            if (android.os.Build.VERSION.SDK_INT >= 31)
                Range("Glass blur", o.frost, 0..30, if (o.frost == 0) "Off" else "${o.frost} dp") { o.frost = it }
            Text("Animation speed", style = MaterialTheme.typography.bodyMedium)
            Choices(listOf("Reduced", "Smooth", "Fast"), o.motion) { o.motion = it }
            Toggle("Pulse the map marker", o.pulse) { o.pulse = it }
        }
        Group("General") {
            Choices(listOf("Kilometres", "Miles"), if (o.miles) 1 else 0) { o.miles = it == 1 }
            Toggle("Haptic feedback", o.haptics) { o.haptics = it }
            Toggle("Keep screen awake", o.keepAwake) { o.keepAwake = it }
        }
        Group("Playback", anchor(SettingsSection.PLAYBACK)) {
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
        Group("Location signal", anchor(SettingsSection.SIGNAL)) {
            Range("Accuracy", o.accuracy, 1..100, "±${o.accuracy} m") { o.accuracy = it }
            Range("Altitude", o.altitude, -400..9000, "${o.altitude} m") { o.altitude = it }
            Range("Random offset", o.jitter, 0..100, if (o.jitter == 0) "Off" else "${o.jitter} m") { o.jitter = it }
            if (supportsGoogle) Toggle("Google fused location", o.google) { o.google = it }
            Toggle("Simulate network provider too", o.network) { o.network = it }
            Text("GPS is always simulated. Provider changes take effect on the next start.",
                style = MaterialTheme.typography.bodySmall)
        }
        Group("Map") {
            Text("Map theme", style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.semantics { contentDescription = "Map theme options" }) {
                Choices(listOf("Follow app", "Light", "Dark"), o.mapTheme) { o.mapTheme = it }
            }
            Text("Applies to Google style, Apple style and Auto. Other styles keep their own colours.",
                style = MaterialTheme.typography.bodySmall)
            Range("Starting zoom", o.zoom, 2..19, "${o.zoom}×") { o.zoom = it }
            Toggle("Animate map movement", o.animate) { o.animate = it }
            Caption("Playback camera")
            CameraModes(o)
            Toggle("Zoom with speed", o.speedZoom) { o.speedZoom = it }
            Toggle("Lightweight map", o.lowPower) { o.lowPower = it }
            Text("Lightweight mode caps rendering at 30 fps and turns off glass blur, marker animation and raised buildings.",
                style = MaterialTheme.typography.bodySmall)
            MapChoices(o)
        }
        Group("Privacy & storage") {
            Toggle("Online maps and place search", o.online) { o.online = it }
            Text("Online maps use OpenFreeMap. Live searches send text to Photon and may use the device geocoder. Near map includes a rounded map centre. Coordinates and saved places work offline.",
                style = MaterialTheme.typography.bodySmall)
            Toggle("Keep recent searches and sessions", o.history) { o.history = it }
            TextButton(onClick = { clear = true }, enabled = m.library.hasHistory) { Text("Clear history") }
            TextButton(onClick = {
                runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://gitlab.com/MayankGL7/waymark"))) }
            }) { Text("Source code · MIT license") }
        }
    }
    if (clear) WayDialog(onDismissRequest = { clear = false }, title = { Text("Clear searches and sessions?") },
        text = { Text("Your saved places and routes will stay on this device.") },
        confirmButton = { TextButton(onClick = { m.library.history(null); clear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("Cancel") } })
}
