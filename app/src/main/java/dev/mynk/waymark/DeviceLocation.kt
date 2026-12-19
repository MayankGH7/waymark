package dev.mynk.waymark

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
internal fun Location.devicePoint(now: Long): Point? {
    val simulated = if (Build.VERSION.SDK_INT >= 31) isMock else isFromMockProvider
    if (!hasAccuracy() || !accuracy.isFinite() || accuracy < 0) return null
    if (simulated || elapsedRealtimeNanos <= 0 || now - elapsedRealtimeNanos !in 0L..10_000_000_000L)
        return null
    return runCatching { Point(latitude, longitude) }.getOrNull()
}

// Kept outside the planner so looking up a device fix never replaces a pin or a route.
@SuppressLint("MissingPermission")
@Composable
internal fun DeviceLocationButton(renderer: VectorMap) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val permissions = arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
    var watching by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf<Location?>(null) }
    fun close() {
        watching = false
        current = null
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) watching = true
        else context.message("Allow location access in App info to see your position.")
    }
    if (watching) {
        DisposableEffect(owner, renderer) {
            val manager = context.getSystemService(LocationManager::class.java)
            var listening = true
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (!listening || !watching || Playback.session != null) return
                    val point = location.devicePoint(SystemClock.elapsedRealtimeNanos()) ?: return
                    val old = current
                    if (old != null) {
                        val age = location.elapsedRealtimeNanos - old.elapsedRealtimeNanos
                        if (age <= 0 || (age < 8_000_000_000L && location.accuracy > old.accuracy * 2)) return
                    }
                    current = Location(location)
                    renderer.devicePosition(point, centre = old == null)
                }
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
                @Deprecated("Legacy callback")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }
            fun release() {
                if (!listening) return
                listening = false
                runCatching { manager.removeUpdates(listener) }
                renderer.devicePosition(null)
            }
            val observer = object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    if (current != null) renderer.recenter()
                    release()
                    close()
                }
            }
            owner.lifecycle.addObserver(observer)
            val sources = mutableListOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) sources.add(LocationManager.FUSED_PROVIDER)
            var active = false
            for (name in sources) {
                try {
                    if (!manager.isProviderEnabled(name)) continue
                    manager.requestLocationUpdates(name, 1000L, 0f, listener, Looper.getMainLooper())
                    active = true
                } catch (_: SecurityException) {
                    // Coarse permission can still use the network provider.
                } catch (_: IllegalArgumentException) {
                    // Try the next provider if unavailable on this device.
                }
            }
            if (!active) {
                context.message("Turn on device location and check location permissions.")
                close()
            }
            onDispose {
                owner.lifecycle.removeObserver(observer)
                release()
            }
        }
        LaunchedEffect(current?.elapsedRealtimeNanos) {
            delay(30_000)
            if (current != null) renderer.recenter()
            context.message("No fresh device location. Check GPS and try again.")
            close()
        }
    }

    Surface(shape = CircleShape, shadowElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val here = current
            TextButton(onClick = {
                when {
                    here != null -> renderer.devicePosition(Point(here.latitude, here.longitude), centre = true)
                    watching -> close()
                    permissions.any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } -> watching = true
                    else -> ask.launch(permissions)
                }
            }) {
                if (watching && here == null) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Rounded.MyLocation, null, Modifier.size(19.dp),
                    tint = if (here != null) Color(0xff4285f4) else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(when {
                    here != null -> "You · ±${here.accuracy.roundToInt()} m"
                    watching -> "Locating…"
                    else -> "My location"
                })
            }
            if (watching) IconButton(onClick = { close(); renderer.recenter() }) {
                Icon(Icons.Rounded.Close, "Hide my location", Modifier.size(19.dp))
            }
        }
    }
}
