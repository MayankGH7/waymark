package dev.mynk.waymark

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServiceTest {
    @Test fun pauseResumeAndStop() {
        val controller = Robolectric.buildService(Simulator::class.java).create()
        val service = controller.get()
        val point = Point(28.6, 77.2)
        Playback.session = Session(Entry("Walk", listOf(point, Point(28.7, 77.2))), Options(service))
        try {
            fun command(action: String) = service.onStartCommand(Intent(action), 0, 1)
            command("start")
            assertNotNull(Playback.fix)
            assertEquals(point.lat, Playback.fix!!.point.lat, 0.0001)
            command("toggle")
            assertTrue(Playback.paused)
            command("toggle")
            assertFalse(Playback.paused)
            command("stop")
            assertNull(Playback.fix)
            assertNull(Playback.session)
        } finally { controller.destroy() }
    }
}
