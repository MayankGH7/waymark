package dev.mynk.waymark

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.*
import androidx.compose.runtime.*
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random

data class Session(val entry: Entry, val options: Options, val track: Track = Track(entry.points))

/** The activity and unexported service share one process. Never restart a mock after process death. */
object Playback {
    var session by mutableStateOf<Session?>(null)
    var fix by mutableStateOf<Fix?>(null)
    var paused by mutableStateOf(false)
    var signal by mutableStateOf("")
    internal val relay = FusedRelay({ signal = it }, {
        error = "Google location could not exit mock mode. Check the mock location selection in Developer options."
    })
    var error by mutableStateOf<String?>(null)

    fun launch(context: Context, entry: Entry) {
        if (session != null) return
        session = Session(entry, Options(context))
        try {
            context.startForegroundService(Intent(context, Simulator::class.java))
        } catch (_: RuntimeException) {
            session = null
            error = "Keep Waymark open and check location permissions before starting."
        }
    }
}

class Simulator : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(LocationManager::class.java) }
    private val providers = mutableListOf<String>()
    private val lastMock by lazy { LastMock(this) }
    private var wakeLock: PowerManager.WakeLock? = null
    private var started = 0L
    private var last = 0L
    private var metres = 0.0
    private var active = false

    override fun onBind(intent: Intent?) = null

    private fun notification(): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val show = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        fun action(label: String, command: String) = Notification.Action.Builder(
            null, label, PendingIntent.getService(this, 0,
                Intent(this, Simulator::class.java).setAction(command), flags)
        ).build()
        return Notification.Builder(this, "playback")
            .setSmallIcon(R.drawable.pin).setContentIntent(show).setOngoing(true)
            .setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentTitle(if (Playback.paused) "Mock location paused" else "Mock location active")
            .setContentText(Playback.session?.entry?.name ?: "Waymark")
            .apply {
                if (Playback.session?.entry?.route == true) {
                    addAction(action(if (Playback.paused) "Resume" else "Pause", "toggle"))
                }
            }
            .addAction(action("Stop", "stop")).build()
    }

    @Suppress("DEPRECATION")
    @SuppressLint("WakelockTimeout", "MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val plan = Playback.session
        if (intent?.action == "stop" || plan == null) {
            finishSession()
            return START_NOT_STICKY
        }
        try {
            if (intent?.action == "toggle" && active) {
                Playback.paused = !Playback.paused
                last = SystemClock.elapsedRealtime()
                startForeground(7, notification())
                handler.removeCallbacksAndMessages(null)
                tick()
            } else if (!active) {
                val channel = NotificationChannel("playback", "Location playback", NotificationManager.IMPORTANCE_LOW)
                getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
                startForeground(7, notification())
                val names = mutableListOf(LocationManager.GPS_PROVIDER)
                if (plan.options.network) names.add(LocationManager.NETWORK_PROVIDER)
                for (name in names) {
                    manager.addTestProvider(name, false, name == LocationManager.GPS_PROVIDER,
                        false, false, true, true, true, android.location.Criteria.POWER_LOW, android.location.Criteria.ACCURACY_FINE)
                    providers += name
                    manager.setTestProviderEnabled(name, true)
                }
                wakeLock = getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Waymark:Playback").apply { acquire() }
                if (supportsGoogle && plan.options.google) {
                    Playback.relay.start(runCatching { googleSignal(this) }.getOrNull())
                }
                started = SystemClock.elapsedRealtime()
                last = started
                metres = 0.0
                active = true
                tick()
            }
        } catch (_: RuntimeException) {
            finishSession("Select Waymark as your mock location app and enable location. If needed, turn off the network provider.")
        }
        return START_NOT_STICKY
    }

    private fun tick() {
        val plan = Playback.session ?: return
        val o = plan.options
        val now = SystemClock.elapsedRealtime()
        if (o.stopMinutes > 0 && now - started >= o.stopMinutes * 60000L) {
            finishSession()
            return
        }
        val speed = if (Playback.paused || !plan.entry.route) 0.0 else o.speed / 3.6
        metres += speed * (now - last) / 1000
        last = now
        val fix = plan.track.at(metres, o.loop)
        val done = plan.entry.route && !o.loop && metres >= plan.track.length
        val point = if (o.jitter > 0 && !Playback.paused)
            fix.point.move(o.jitter * sqrt(Random.nextDouble()), 2 * PI * Random.nextDouble())
        else fix.point
        // Take one timestamp and one sample for all outputs, including random offset.
        val sample = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = point.lat
            longitude = point.lon
            altitude = o.altitude.toDouble()
            accuracy = o.accuracy.toFloat()
            this.speed = if (done) 0f else speed.toFloat()
            bearing = fix.bearing
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        try {
            for (name in providers) {
                manager.setTestProviderLocation(name, Location(sample).apply { provider = name })
            }
            Playback.relay.publish(sample)
            lastMock.save(point)
        } catch (_: RuntimeException) {
            finishSession("Android rejected the mock location. Check Developer options.")
            return
        }
        Playback.fix = fix.copy(point = point)
        handler.postDelayed({ if (done) finishSession() else tick() }, o.tickMs)
    }

    private fun clear() {
        Playback.relay.stop()
        handler.removeCallbacksAndMessages(null)
        providers.forEach { runCatching { manager.removeTestProvider(it) } }
        providers.clear()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        active = false
        Playback.fix = null
        Playback.paused = false
        Playback.session = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun finishSession(message: String? = null) {
        clear()
        if (message != null) Playback.error = message
        stopSelf()
    }

    override fun onDestroy() {
        clear()
        super.onDestroy()
    }
}
