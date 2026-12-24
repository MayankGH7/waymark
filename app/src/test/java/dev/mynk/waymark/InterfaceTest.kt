package dev.mynk.waymark

import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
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

    @Test fun waymarkRouteShortcut() = verifyShortcut(false, "Route")

    @Test fun appleRouteShortcut() = verifyShortcut(true, "Route")

    @Test fun appleCircleShortcut() = verifyShortcut(true, "Circle")

    private fun verifyShortcut(apple: Boolean, mode: String) = with(screen) {
        val plan = ViewModelProvider(activity)[Planner::class.java]
        runOnIdle { plan.options.appleUI = apple }
        onNodeWithText(mode).performSemanticsAction(OnClick)
        onNodeWithText(plan.options.speedText, substring = true).performSemanticsAction(OnClick)
        val heading = onNodeWithText("PLAYBACK").assertIsDisplayed()
        assertTrue(heading.getUnclippedBoundsInRoot().top in 0.dp..64.dp)
        onNodeWithText("Speed").assertIsDisplayed()
        onNodeWithText("Loop route").assertIsDisplayed()
        onNodeWithText("Update interval").assertIsDisplayed()
        onNodeWithText("Drive").performSemanticsAction(OnClick)
        runOnIdle {
            assertEquals(50, plan.options.speed)
            assertNull(plan.settingsTarget)
        }
        onNodeWithText("INTERFACE").performScrollTo().assertIsDisplayed()
        onNodeWithText("Map").performSemanticsAction(OnClick)
        onNodeWithText(plan.options.speedText, substring = true).performSemanticsAction(OnClick)
        onNodeWithText("Speed").assertIsDisplayed()
        onNodeWithText("Map").performSemanticsAction(OnClick)
        onNodeWithText("Point").performSemanticsAction(OnClick)
        onNodeWithText("Alt ", substring = true).performSemanticsAction(OnClick)
        onNodeWithText("LOCATION SIGNAL").assertIsDisplayed()
        onNodeWithText("Accuracy").assertIsDisplayed()
        onNodeWithText("Map").performSemanticsAction(OnClick)
        onNodeWithText("Settings").performSemanticsAction(OnClick)
        onNodeWithText("INTERFACE").assertIsDisplayed()
        Unit
    }

    @Test fun liveSpeedOpensPlaybackWithoutChangingTheRunningSession() = with(screen) {
        val session = Session(Entry("Test route", listOf(Point(12.0,77.0), Point(12.1,77.1))), Options(activity))
        val speed = session.options.speed
        try {
            runOnIdle { Playback.session = session }
            onNodeWithText(session.options.speedText).performClick()
            onNodeWithText("Playback changes apply to the next session.").assertIsDisplayed()
            onNodeWithText("Speed").assertIsDisplayed()
            onNodeWithText("Walk").performSemanticsAction(OnClick)
            runOnIdle {
                assertSame(session, Playback.session)
                assertEquals(speed, session.options.speed)
            }
        } finally {
            runOnIdle { Playback.session = null }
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

    @Test fun englishRepairPersistsAndPreservesSavedLabels() = with(screen) {
        val app = ViewModelProvider(activity)[Planner::class.java].getApplication<android.app.Application>()
        val pin = Point(35.68,139.76)
        val lib = Library(app)
        val old = Entry("東京駅",listOf(pin))
        lib.history(old)
        lib.save(listOf(old))
        lib.fillMissingName(pin, "Tokyo Station", old.name)
        val restored = Library(app)
        assertEquals("Tokyo Station", restored.recentPins.single().name)
        assertEquals("Tokyo Station", restored.recent.single().name)
        assertEquals(old, restored.saved.single())
        restored.history(null)
        restored.fillMissingName(pin, "Tokyo", old.name)
        assertFalse(Library(app).hasHistory)
    }
}
