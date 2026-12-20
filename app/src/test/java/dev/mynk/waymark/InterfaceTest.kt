package dev.mynk.waymark

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsActions.OnClick
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InterfaceTest {
    @get:Rule(order = 0) val offline = object : org.junit.rules.ExternalResource() {
        override fun before() {
            Options(org.robolectric.RuntimeEnvironment.getApplication()).online = false
        }
    }
    @get:Rule(order = 1) val screen = createAndroidComposeRule<MainActivity>()

    @org.junit.After fun resetTestApp() {
        // Use the Activity's actual application, which can differ from RuntimeEnvironment's.
        val app = ViewModelProvider(screen.activity)[Planner::class.java].getApplication<android.app.Application>()
        for (name in listOf("options", "library")) {
            app.getSharedPreferences(name, android.content.Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun separateAccentsSurviveSwitching() = with(screen) {
        val plan = ViewModelProvider(activity)[Planner::class.java]
        val app = plan.getApplication<android.app.Application>()
        runOnIdle {
            val o = plan.options
            o.appleUI = false
            o.baseMap = 8
            o.opacity = 89
            o.frost = 9
            o.accent = Palette.SOLAR.ordinal
            plan.stops = listOf(Point(28.6,77.2), Point(28.61,77.21))
        }
        onNodeWithText("Settings").performSemanticsAction(OnClick)
        onNodeWithText("Waymark").assertIsSelected()
        onNodeWithText("Apple").performSemanticsAction(OnClick)
        onNodeWithText("Apple").assertIsSelected()
        onNodeWithText("Aurora").performSemanticsAction(OnClick)
        runOnIdle {
            val restored = Options(app)
            assertTrue(restored.appleUI)
            assertEquals(Palette.AURORA, restored.palette)
            assertEquals(8, restored.baseMap)
            assertEquals(89, restored.opacity)
            assertEquals(9, restored.frost)
        }
        onNodeWithText("Waymark").performSemanticsAction(OnClick)
        onNodeWithText("Solar").assertIsSelected()
        runOnIdle {
            assertFalse(Options(app).appleUI)
            assertEquals(2, plan.stops.size)
        }
    }

    @Test fun phoneSearchLayersAndPlayback() = with(screen) {
        val plan = ViewModelProvider(activity)[Planner::class.java]
        runOnIdle { plan.options.appleUI = true }
        onNodeWithText("Search places").performSemanticsAction(OnClick)
        onNodeWithText("Cancel").performSemanticsAction(OnClick)
        onNodeWithContentDescription("Map styles").performSemanticsAction(OnClick)
        onNodeWithText("Google style").performSemanticsAction(OnClick)
        onNodeWithText("Done").performSemanticsAction(OnClick)
        onNodeWithText("Circle").performSemanticsAction(OnClick)
        onNodeWithText("Preview").performSemanticsAction(OnClick)
        onNodeWithText("Pause").performSemanticsAction(OnClick)
        onNodeWithText("Resume").assertIsDisplayed()
        onNodeWithText("Stop").performSemanticsAction(OnClick)
        runOnIdle {
            assertNull(plan.preview)
            assertEquals(8, plan.options.baseMap)
        }
    }

    @Test fun swipeNeedsExplicitConfirmationToDelete() = with(screen) {
        val plan = ViewModelProvider(activity)[Planner::class.java]
        val pin = Entry("Garden", listOf(Point(12.5,74.6)))
        runOnIdle {
            plan.options.appleUI = true
            plan.library.save(listOf(pin))
            plan.tab = 1
        }
        onNodeWithText("Garden").performTouchInput { swipeLeft() }
        onNodeWithText("Delete").performSemanticsAction(OnClick)
        onNodeWithText("Delete saved item?").assertIsDisplayed()
        onNodeWithText("Cancel").performSemanticsAction(OnClick)
        runOnIdle { assertEquals(listOf(pin), plan.library.saved) }
    }
}
