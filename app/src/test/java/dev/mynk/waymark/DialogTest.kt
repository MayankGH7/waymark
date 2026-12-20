package dev.mynk.waymark

import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DialogTest {
    @Test fun cleanInstallAndUpgrades() {
        val app: android.app.Application = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("options", android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            val o = Options(app)
            assertFalse(o.appleUI)
            assertEquals(Palette.NEBULA, o.palette)
            assertEquals(60, o.opacity)
            assertEquals(16, o.frost)
            assertEquals(BaseMap.APPLE, o.resolveMap(false))
            assertEquals(BaseMap.APPLE_NIGHT, o.resolveMap(true))
            prefs.edit().putInt("baseMap", 0).putInt("opacity", 82).putInt("accent", 0)
                .putInt("frost", 0).commit()
            val existing = Options(app)
            assertEquals(0, existing.baseMap)
            assertEquals(Palette.OBSIDIAN, existing.palette)
            assertEquals(82, existing.opacity)
            assertEquals(0, existing.frost)
            assertFalse(existing.appleUI)
        } finally {
            prefs.edit().clear().commit()
        }
    }

    @Test fun searchAndSaveOpenAndDismiss() {
        Options(RuntimeEnvironment.getApplication()).online = false
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val plan = ViewModelProvider(controller.get())[Planner::class.java]
        fun advance() = Shadows.shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS)
        try {
            advance()
            for (name in listOf("search", "save", "setup")) {
                plan.dialog = name
                advance()
                val dialog = checkNotNull(ShadowDialog.getLatestDialog())
                assertTrue(dialog.isShowing)
                assertTrue(dialog.window!!.decorView.width > 0)
                plan.dialog = ""
                advance()
                assertFalse(dialog.isShowing)
            }
        } finally { controller.pause().stop().destroy() }
    }
}
