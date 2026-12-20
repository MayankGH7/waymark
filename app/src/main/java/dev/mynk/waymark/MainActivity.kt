package dev.mynk.waymark

import android.Manifest.permission.*
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.*
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.delay

internal enum class SettingsSection { PLAYBACK, SIGNAL }

class Planner(app: Application) : AndroidViewModel(app) {
    val options = Options(app)
    val library = Library(app)
    private var currentTab by mutableIntStateOf(0)
    var tab: Int
        get() = currentTab
        set(value) {
            currentTab = value
            if (value != 2) settingsTarget = null
        }
    internal var settingsTarget by mutableStateOf<SettingsSection?>(null)
    internal fun openSettings(section: SettingsSection) {
        settingsTarget = section
        tab = 2
    }

    var mode by mutableIntStateOf(0)
    private var pin by mutableStateOf(LastMock(app).read()
        ?: library.recent.firstOrNull()?.points?.firstOrNull() ?: Point(28.6129, 77.2295))
    private var pinName by mutableStateOf<String?>(null)
    var selected: Point
        get() = pin
        set(value) { pin = value; pinName = null }

    val selectedTitle get() = pinName ?: library.nameAt(selected, options.history)
    internal fun select(point: Point, name: String? = null) {
        selected = point
        pinName = placeTitle(name)
    }

    internal fun choosePlace(place: Place) {
        val name = if (place.origin == Origin.COORDINATES) null else placeTitle(place.name)
        jump(place.point, name)
        if (options.history) library.rememberPin(Entry(selectedTitle ?: UNNAMED_PIN, listOf(place.point)))
    }

    var stops by mutableStateOf<List<Point>>(emptyList())
    var original by mutableStateOf<List<Point>?>(null)
    var focus by mutableIntStateOf(0)
    internal var viewport: Viewport? = null
    var preview by mutableStateOf<Fix?>(null)
    var previewPaused by mutableStateOf(false)
    var dialog by mutableStateOf("")
    var pending: Entry? = null
    var lastRequest = 0L

    fun edit(points: List<Point>) {
        if (points == stops || points.size > 5000) return
        original = stops
        stops = points
    }

    fun jump(point: Point, name: String? = null) {
        select(point, name)
        focus++
    }

    fun load(entry: Entry) {
        mode = if (entry.route) 1 else 0
        stops = if (entry.route) entry.points else emptyList()
        original = null
        jump(entry.points.first(), entry.name.takeUnless { entry.route })
        tab = 0
    }

    fun stopPreview() {
        preview = null
        previewPaused = false
    }
}

class MainActivity : ComponentActivity() {
    private val model by viewModels<Planner>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val o = model.options
            val dark = when (o.theme) { 0 -> isSystemInDarkTheme(); 1 -> false; else -> true }
            SideEffect {
                if (o.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            Studio(o, dark) { Waymark(model) }
        }
    }
}

fun Context.message(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
fun Context.settings(action: String) {
    runCatching { startActivity(Intent(action)) }.onFailure { message("Open Settings manually on this device.") }
}

private fun Context.allowed() = checkSelfPermission(ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
    checkSelfPermission(ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Suppress("DEPRECATION")
private fun Context.mockSelected() = runCatching {
    getSystemService(AppOpsManager::class.java).checkOpNoThrow("android:mock_location",
        android.os.Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
}.getOrDefault(false)

@Composable
private fun Waymark(m: Planner) {
    val ctx = LocalContext.current
    val o = m.options
    val session = Playback.session
    val previewing = m.preview != null
    val playing = previewing || session != null
    fun start(entry: Entry) {
        val lm = ctx.getSystemService(LocationManager::class.java)
        if (Build.VERSION.SDK_INT >= 28 && !lm.isLocationEnabled) {
            ctx.message("Turn on device location, then tap Start again.")
            ctx.settings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        } else if (!ctx.allowed()) {
            ctx.message("Enable location permission for Waymark in App info.")
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + ctx.packageName)))
        } else {
            Playback.launch(ctx, entry)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        m.pending?.let { start(it) }
        m.pending = null
    }
    fun prepare(entry: Entry) {
        if (!ctx.mockSelected()) { m.dialog = "setup"; return }
        val perms = mutableListOf<String>()
        if (!ctx.allowed()) perms.addAll(listOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            perms.add(POST_NOTIFICATIONS)
        if (perms.isEmpty()) start(entry)
        else { m.pending = entry; ask.launch(perms.toTypedArray()) }
    }

    val path = remember(m.mode, m.selected, m.stops, o.radius) {
        when (m.mode) {
            0 -> listOf(m.selected)
            1 -> m.stops
            else -> m.selected.circle(o.radius)
        }
    }
    val track = remember(path) { path.takeIf { it.isNotEmpty() }?.let(::Track) }
    val title = if (path.size == 1 && path.first() == m.selected) m.selectedTitle else null
    val entry = remember(path, title) {
        if (path.isEmpty()) null else Entry(if (path.size == 1) title ?: UNNAMED_PIN
            else "Route · ${path.size} points", path)
    }
    val hasFix = Playback.fix != null
    LaunchedEffect(session, hasFix) {
        if (session != null && hasFix && o.history) m.library.history(session.entry)
    }
    LaunchedEffect(previewing, track) {
        if (previewing && track != null) {
            var travelled = 0.0
            val previewSpeed = maxOf(track.length / 20, o.speed / 3.6)
            while (travelled < track.length) {
                delay(50)
                // Stop can clear the preview before recomposition cancels this effect.
                if (m.preview == null) return@LaunchedEffect
                if (!m.previewPaused) {
                    travelled += previewSpeed * 0.05
                    m.preview = track.at(travelled, false)
                }
            }
            delay(500)
            m.stopPreview()
        }
    }
    BackHandler(m.tab != 0 || previewing) {
        if (m.tab != 0) m.tab = 0 else m.stopPreview()
    }
    val c = MaterialTheme.colorScheme
    Surface(color = c.background) {
        Crossfade(m.tab, animationSpec = androidx.compose.animation.core.tween(o.duration), label = "Section") { page ->
            if (page == 0) Explore(m, path, track, entry, ::prepare)
            else Box(Modifier.fillMaxSize()) {
                Contours()
                Column(Modifier.fillMaxSize().safeDrawingPadding(),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).widthIn(max = 680.dp)) {
                        if (page == 1) Saved(m, playing) else Preferences(m)
                    }
                    Dock(m, playing, Modifier.padding(horizontal = 18.dp, vertical = 9.dp))
                }
            }
        }
    }
    when (m.dialog) {
        "search" -> Search(m)
        "save" -> if (entry != null) SaveEntry(m, entry)
        "setup" -> WayDialog(onDismissRequest = { m.dialog = "" },
            title = { Text("Set up mock location") },
            text = { Text("1. In Settings, open About phone and tap Build number seven times if Developer options is hidden.\n\n2. In Developer options, open Select mock location app and choose Waymark.\n\n3. Turn on location, return here and press Start. Allow location access for the foreground service.\n\nOther apps can receive simulated locations until you stop playback.") },
            confirmButton = { TextButton(onClick = {
                m.dialog = ""; ctx.settings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            }) { Text("Developer options") } },
            dismissButton = { TextButton(onClick = { ctx.settings(Settings.ACTION_DEVICE_INFO_SETTINGS) }) { Text("About phone") } })
    }
    Playback.error?.let { error ->
        WayDialog(onDismissRequest = { Playback.error = null }, title = { Text("Playback stopped") },
            text = { Text(error) }, confirmButton = { TextButton(onClick = {
                Playback.error = null; m.dialog = "setup"
            }) { Text("Setup guide") } }, dismissButton = {
                TextButton(onClick = { Playback.error = null }) { Text("Close") }
            })
    }
}
