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

class Planner(app: Application) : AndroidViewModel(app) {
    val options = Options(app)
    val library = Library(app)
    var tab by mutableIntStateOf(0)
    var mode by mutableIntStateOf(0)
    var selected by mutableStateOf(LastMock(app).read()
        ?: library.recent.firstOrNull()?.points?.firstOrNull() ?: Point(28.6129, 77.2295))
    var stops by mutableStateOf<List<Point>>(emptyList())
    var original by mutableStateOf<List<Point>?>(null)
    var focus by mutableIntStateOf(0)
    internal var viewport: Viewport? = null
    var preview by mutableStateOf<Fix?>(null)
    var previewPaused by mutableStateOf(false)
    var dialog by mutableStateOf("")
    var pending: Entry? = null
    var lastRequest = 0L

    fun jump(point: Point) {
        selected = point
        focus++
    }

    fun load(entry: Entry) {
        mode = if (entry.route) 1 else 0
        stops = if (entry.route) entry.points else emptyList()
        original = null
        jump(entry.points.first())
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
            val accent = if (dark) listOf(0xff69e5c0, 0xffbdb4ff, 0xffffb47e)
                else listOf(0xff006b58, 0xff5941ba, 0xffa33f0e)
            val tint = if (dark) listOf(0xff13483e, 0xff403572, 0xff66341e)
                else listOf(0xffc6f5e6, 0xffe9e2ff, 0xffffe3d2)
            val base = if (dark) darkColorScheme(background = Color(0xff0e171c), surface = Color(0xff152127),
                onSurface = Color(0xffe5eef0), onBackground = Color(0xffe5eef0),
                onSurfaceVariant = Color(0xffb9caca), surfaceContainer = Color(0xff1b292f),
                surfaceVariant = Color(0xff243339))
            else lightColorScheme(background = Color(0xfff2f6f6), surface = Color.White,
                onSurface = Color(0xff14272b), onBackground = Color(0xff14272b),
                onSurfaceVariant = Color(0xff506368), surfaceContainer = Color(0xffedf3f3),
                surfaceVariant = Color(0xffe7eeee))
            val colors = base.copy(primary = Color(accent[o.accent]), onPrimary = if (dark) Color(0xff101719) else Color.White,
                primaryContainer = Color(tint[o.accent]), onPrimaryContainer = Color(accent[o.accent]),
                secondaryContainer = Color(tint[o.accent]), onSecondaryContainer = Color(accent[o.accent]))
            SideEffect {
                if (o.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = colors) { Waymark(model) }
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
    val entry = remember(path) {
        if (path.isEmpty()) null else Entry(if (path.size == 1) path.first().label()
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
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f)) {
                Crossfade(m.tab, label = "Section") { page ->
                    when (page) {
                        0 -> Explore(m, path, track, entry, ::prepare)
                        1 -> Saved(m, playing)
                        else -> Preferences(m)
                    }
                }
            }
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0),
                modifier = Modifier.height(70.dp)) {
                listOf("Map" to Icons.Rounded.Map, "Saved" to Icons.Rounded.Bookmarks,
                    "Settings" to Icons.Rounded.Tune).forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(selected = m.tab == i, onClick = { m.tab = i },
                        icon = { BadgedBox(badge = { if (i == 0 && playing) Badge() }) { Icon(icon, null) } },
                        label = { Text(name, fontWeight = FontWeight.Medium) })
                }
            }
        }
    }
    when (m.dialog) {
        "search" -> Search(m)
        "save" -> if (entry != null) SaveEntry(m, entry)
        "setup" -> AlertDialog(onDismissRequest = { m.dialog = "" },
            title = { Text("Set up mock location") },
            text = { Text("1. In Settings, open About phone and tap Build number seven times if Developer options is hidden.\n\n2. In Developer options, open Select mock location app and choose Waymark.\n\n3. Turn on location, return here and press Start. Allow location access for the foreground service.\n\nOther apps can receive simulated locations until you stop playback.") },
            confirmButton = { TextButton(onClick = {
                m.dialog = ""; ctx.settings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            }) { Text("Developer options") } },
            dismissButton = { TextButton(onClick = { ctx.settings(Settings.ACTION_DEVICE_INFO_SETTINGS) }) { Text("About phone") } })
    }
    Playback.error?.let { error ->
        AlertDialog(onDismissRequest = { Playback.error = null }, title = { Text("Playback stopped") },
            text = { Text(error) }, confirmButton = { TextButton(onClick = {
                Playback.error = null; m.dialog = "setup"
            }) { Text("Setup guide") } }, dismissButton = {
                TextButton(onClick = { Playback.error = null }) { Text("Close") }
            })
    }
}
