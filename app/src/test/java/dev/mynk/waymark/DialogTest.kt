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
