package dev.mynk.waymark

import android.content.Intent
import android.location.Location
import android.os.Looper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocationTest {
    private class FakeSignal : FusedSignal {
        var pending: ((Boolean) -> Unit)? = null
        val modes = mutableListOf<Boolean>()
        val samples = mutableListOf<Location>()
        override fun mode(enabled: Boolean, complete: (Boolean) -> Unit) {
            check(pending == null)
            modes += enabled
            pending = complete
        }
        override fun send(location: Location, complete: (Boolean) -> Unit) {
            check(pending == null)
            samples += location
            pending = complete
        }
        fun finish(ok: Boolean = true) {
            val callback = checkNotNull(pending)
            pending = null
            callback(ok)
        }
    }

    private val signal = FakeSignal()
    private var status = ""
    private val relay = FusedRelay({ status = it }, { fail("cleanup") })
    private fun sample(seq: Long) = Location("gps").apply {
        latitude = 28.6
        longitude = 77.2
        accuracy = 5f
        speed = 12.5f
        bearing = 30f
        time = 1000L * seq
        elapsedRealtimeNanos = 1_000_000_000L * seq
    }

    @Test fun waitForModeAndOnlySendTheLatestOutstandingSample() {
        relay.start(signal)
        relay.publish(sample(1))
        assertTrue(signal.samples.isEmpty())
        signal.finish()
        val fix = signal.samples.single()
        assertEquals("fused", fix.provider)
        assertEquals(12.5f, fix.speed, 0f)
        assertEquals(30f, fix.bearing, 0f)
        assertEquals(1_000_000_000L, fix.elapsedRealtimeNanos)
        relay.publish(sample(2))
        relay.publish(sample(3))
        signal.finish()
        assertEquals(listOf(1000L, 3000L), signal.samples.map { it.time })
        assertEquals("Google location live", status)
        relay.stop()
        signal.finish()
        assertEquals(listOf(true, false), signal.modes)
        signal.finish()
        assertEquals("", status)
    }

    @Test fun stopWhileConnectingAndRestartWaitsForCleanup() {
        relay.start(signal)
        relay.publish(sample(1))
        relay.stop()
        val next = FakeSignal()
        relay.start(next)
        relay.publish(sample(2))
        signal.finish()
        assertTrue(signal.samples.isEmpty())
        assertTrue(next.modes.isEmpty())
        assertEquals(listOf(true, false), signal.modes)
        signal.finish()
        next.finish()
        assertEquals(2000L, next.samples.single().time)
    }

    @Test fun failedSendDisablesMockModeAndReportsFallback() {
        relay.start(signal)
        signal.finish()
        relay.publish(sample(1))
        signal.finish(false)
        assertTrue(status.contains("failed"))
        signal.finish(false)
        signal.finish()
        assertEquals(listOf(true, false, false), signal.modes)
        relay.publish(sample(2))
        assertEquals(1, signal.samples.size)
    }

    @Test fun rejectStaleAndSimulatedLocations() {
        val fix = sample(1)
        assertNull(fix.devicePoint(20_000_000_000L))
        assertEquals(Point(28.6, 77.2), fix.devicePoint(2_000_000_000L))
        fix.isMock = true
        assertNull(fix.devicePoint(2_000_000_000L))
    }

    @Test fun previousVersionFallsBackToMostRecentEntry() {
        val app = RuntimeEnvironment.getApplication()
        val here = Point(-30.1234, 77.0)
        Library(app).history(Entry("Saved test", listOf(here)))
        assertEquals(here, Planner(app).selected)
    }

    private fun drive(path: List<Point>) {
        val controller = Robolectric.buildService(Simulator::class.java).create()
        val service = controller.get()
        Playback.session = Session(Entry("Drive", path), Options(service).apply {
            interval = 1
            speed = 36
            network = true
            google = false
            history = false
        })
        try {
            service.onStartCommand(Intent("start"), 0, 1)
            val start = Playback.fix!!.point
            // Supply a deterministic Google client after the service starts.
            Playback.relay.start(signal)
            signal.finish()
            repeat(10) {
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
                val current = Playback.fix!!.point
                val sent = signal.samples.last()
                assertEquals(current, Point(sent.latitude, sent.longitude))
                assertEquals(10f, sent.speed, .001f)
                assertEquals(current, LastMock(service).read())
                signal.finish()
            }
            assertEquals(10, signal.samples.size)
            assertTrue(signal.samples.zipWithNext().all { (a,b) -> b.elapsedRealtimeNanos > a.elapsedRealtimeNanos })
            val end = Playback.fix!!.point
            assertTrue(start.distance(end) > 95)
            service.onStartCommand(Intent("stop"), 0, 2)
            assertEquals(listOf(true, false), signal.modes)
            signal.finish()
            val restarted = Planner(service.application)
            assertEquals(end, restarted.selected)
            assertNull(Playback.session)
            restarted.jump(Point(0.0, 0.0))
            assertEquals(end, Planner(service.application).selected)
        } finally {
            controller.destroy()
            while (signal.pending != null) signal.finish()
        }
    }
    @Test fun continuousRoute() = drive(listOf(Point(28.6, 77.2), Point(28.7, 77.2)))
    @Test fun continuousCircle() = drive(Point(28.6, 77.2).circle(500))
}
