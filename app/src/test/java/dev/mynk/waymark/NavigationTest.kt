package dev.mynk.waymark

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions.OnClick
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationTest {
    @get:Rule(order = 0) val offline = object : org.junit.rules.ExternalResource() {
        override fun before() {
            Options(org.robolectric.RuntimeEnvironment.getApplication()).online = false
        }
    }
    @get:Rule(order = 1) val screen = createAndroidComposeRule<MainActivity>()

    @Test fun mapLibraryAndSettings() = with(screen) {
        onNodeWithText("Start simulation").assertIsDisplayed()
        val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        runOnIdle {
            plan.jump(Point(12.9, 77.5))
            plan.library.save(listOf(Entry("Test place", listOf(plan.selected))))
        }
        onNodeWithContentDescription("Map styles").assertIsDisplayed()
        onNodeWithContentDescription("Expand map").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Start simulation").assertDoesNotExist()
        onNodeWithContentDescription("Show controls").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Start simulation").assertIsDisplayed()
        runOnIdle { org.junit.Assert.assertEquals(Point(12.9, 77.5), plan.selected) }
        onNodeWithText("Saved").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Test place").assertIsDisplayed()
        onNodeWithText("Test place").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        runOnIdle { org.junit.Assert.assertEquals(0, plan.tab) }
        onNodeWithText("Route").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Start route").assertIsNotEnabled()
        onNodeWithText("Add point").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Circle").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Start route").assertIsEnabled()
        onNodeWithText("Preview").assertIsEnabled()
        onNodeWithText("Settings").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNode(hasText("Dark") and hasAnyAncestor(hasContentDescription("Map theme options")).not()).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Nebula").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Nebula").assertIsDisplayed()
        runOnIdle { org.junit.Assert.assertEquals(1, plan.options.accent) }
        Unit
    }

    @Test fun mapThemeFollowsAppearanceUntilOverridden() = with(screen) {
        val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        val o = plan.options
        runOnIdle {
            o.theme = 2
            o.baseMap = 8
            org.junit.Assert.assertEquals(BaseMap.GOOGLE_NIGHT, o.resolveMap(true))
            org.junit.Assert.assertEquals(BaseMap.GOOGLE, o.resolveMap(false))
        }
        onNodeWithText("Settings").performSemanticsAction(OnClick)
        fun option(name: String) = onNode(hasText(name) and hasAnyAncestor(hasContentDescription("Map theme options")))
        option("Follow app").assertIsSelected()
        option("Light").performSemanticsAction(OnClick)
        option("Light").assertIsSelected()
        runOnIdle {
            val restored = Options(plan.getApplication<android.app.Application>())
            org.junit.Assert.assertEquals(2, restored.theme)
            org.junit.Assert.assertEquals(8, restored.baseMap)
            org.junit.Assert.assertEquals(BaseMap.GOOGLE, restored.resolveMap(true))
            org.junit.Assert.assertEquals(BaseMap.APPLE, restored.resolveMap(true, 9))
            org.junit.Assert.assertEquals(BaseMap.PAPER, restored.resolveMap(true, 0))
            org.junit.Assert.assertEquals(BaseMap.MIDNIGHT, restored.resolveMap(true, 5))
        }
        option("Dark").performSemanticsAction(OnClick)
        runOnIdle {
            org.junit.Assert.assertEquals(BaseMap.APPLE_NIGHT, o.resolveMap(false, 9))
            org.junit.Assert.assertEquals(BaseMap.OBSIDIAN, o.resolveMap(false, 0))
            org.junit.Assert.assertEquals(BaseMap.PAPER, o.resolveMap(false, 6))
        }
        option("Follow app").performSemanticsAction(OnClick)
        runOnIdle {
            val restored = Options(plan.getApplication<android.app.Application>())
            org.junit.Assert.assertEquals(BaseMap.GOOGLE, restored.resolveMap(false))
            org.junit.Assert.assertEquals(BaseMap.GOOGLE_NIGHT, restored.resolveMap(true))
        }
    }

    @Test fun appearancePersists() = with(screen) {
        val click = androidx.compose.ui.semantics.SemanticsActions.OnClick
        onNodeWithText("Settings").performSemanticsAction(click)
        onNodeWithText("Aurora").performSemanticsAction(click)
        onNodeWithText("Aurora").assertIsSelected()
        onNodeWithText("AMOLED black in dark mode").performSemanticsAction(click)
        onNodeWithText("Reduced").performSemanticsAction(click)
        onNodeWithText("Pulse the map marker").performSemanticsAction(click)
        onNodeWithContentDescription("Glass blur").performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(0f) }
        runOnIdle {
            val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
            // Robolectric can recreate the Activity application independently of the ViewModel factory.
            val saved = Options(plan.getApplication<android.app.Application>())
            org.junit.Assert.assertEquals(Palette.AURORA, saved.palette)
            org.junit.Assert.assertTrue(saved.oled)
            org.junit.Assert.assertEquals(0, saved.duration)
            org.junit.Assert.assertFalse(saved.pulse)
            org.junit.Assert.assertEquals(0, saved.frost)
        }
    }

    @Test fun collapsedPanelCanRestoreRouteEditor() = with(screen) {
        val click = androidx.compose.ui.semantics.SemanticsActions.OnClick
        onNodeWithText("Route").performSemanticsAction(click)
        onNodeWithText("Add point").performSemanticsAction(click)
        onNodeWithContentDescription("Expand map").performSemanticsAction(click)
        onNodeWithText("Add point").assertDoesNotExist()
        onNodeWithText("Controls").performSemanticsAction(click)
        onNodeWithText("Add point").assertIsDisplayed()
        runOnIdle {
            val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
            org.junit.Assert.assertEquals(1, plan.mode)
            org.junit.Assert.assertEquals(1, plan.stops.size)
        }
    }

    @Test fun swipePanelBothWays() = with(screen) {
        val handle = onNode(SemanticsMatcher("Panel handle") {
            it.config.getOrNull(OnClick)?.label == "Collapse panel"
        })
        handle.performTouchInput { swipe(center, center + Offset(0f, 320f), 320) }
        onNodeWithText("Controls").assertIsDisplayed().performTouchInput {
            swipe(center, center - Offset(0f, 320f), 320)
        }
        onNodeWithText("Start simulation").assertIsDisplayed()
        Unit
    }

    @Test fun stopPreviewWithCollapsedPanel() = with(screen) {
        val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        runOnIdle { plan.mode = 2 }
        onNodeWithText("Preview").performSemanticsAction(OnClick)
        onNodeWithContentDescription("Expand map").performSemanticsAction(OnClick)
        onNodeWithText("Stop").assertIsDisplayed().performSemanticsAction(OnClick)
        mainClock.advanceTimeBy(200)
        onNodeWithText("Controls").assertIsDisplayed()
        runOnIdle { org.junit.Assert.assertNull(plan.preview) }
    }

    @Test fun layersAndCameraOptionsPersist() = with(screen) {
        val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        onNodeWithContentDescription("Map styles").performSemanticsAction(OnClick)
        onNodeWithText("Midnight").performSemanticsAction(OnClick)
        onNodeWithText("3D perspective").performSemanticsAction(OnClick)
        onNodeWithText("Cinematic").performSemanticsAction(OnClick)
        onNodeWithText("Done").performSemanticsAction(OnClick)
        runOnIdle {
            val saved = Options(plan.getApplication<android.app.Application>())
            org.junit.Assert.assertEquals(BaseMap.MIDNIGHT, BaseMap.resolve(saved.baseMap, false))
            org.junit.Assert.assertTrue(saved.follow && saved.cinema && saved.perspective)
        }
    }

    @Test fun drawingAndUndoRestoreOriginalPoints() = with(screen) {
        val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        val initial = listOf(Point(12.0,77.0), Point(13.0,78.0))
        onNodeWithText("Route").performSemanticsAction(OnClick)
        onNodeWithText("Draw").performSemanticsAction(OnClick)
        onNodeWithText("Done").assertExists()
        runOnIdle {
            plan.stops = initial
            plan.edit(initial.reversed())
        }
        onNodeWithContentDescription("Undo").performSemanticsAction(OnClick)
        runOnIdle { org.junit.Assert.assertEquals(initial, plan.stops) }
    }

    @Test fun namedSearchSurvivesAReopenAndClearRemovesIt() = with(screen) {
        val model = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        val app = model.getApplication<android.app.Application>()
        val point = Point(28.6129,77.2295)
        runOnIdle {
            model.options.history = true
            model.library.history(null)
            model.library.save(emptyList())
            model.choosePlace(Place("India Gate", "New Delhi", point, Origin.PHOTON))
            org.junit.Assert.assertEquals("India Gate", model.selectedTitle)
            org.junit.Assert.assertEquals("India Gate", Library(app).recentPins.single().name)
            model.selected = Point(12.0, 13.0)
            org.junit.Assert.assertNull(model.selectedTitle)
            model.dialog = "search"
        }
        onNodeWithText("India Gate").assertIsDisplayed().performSemanticsAction(OnClick)
        runOnIdle {
            org.junit.Assert.assertEquals(point, model.selected)
            org.junit.Assert.assertEquals("India Gate", model.selectedTitle)
            model.library.history(null)
            model.options.history = false
            model.choosePlace(Place("India Gate", "Delhi", point, Origin.PHOTON))
            org.junit.Assert.assertFalse(Library(app).hasHistory)
            model.options.history = true
        }
    }

    @Test fun legacyNameRepairKeepsThePinAndDoesNotRecreateClearedHistory() = with(screen) {
        val model = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        val app = model.getApplication<android.app.Application>()
        val point = Point(18.92,72.83)
        runOnIdle {
            model.library.history(null)
            model.library.history(Entry(point.label(), listOf(point)))
            model.library.fillMissingName(point,"Waterfront")
            val saved = Library(app)
            org.junit.Assert.assertEquals("Waterfront", saved.recent.single().name)
            org.junit.Assert.assertEquals(point, saved.recentPins.single().points.single())
            saved.history(null)
            saved.fillMissingName(point, "Late result")
            org.junit.Assert.assertFalse(Library(app).hasHistory)
            model.library.history(null)
        }
    }

    @Test fun cityStylesCanBeSelectedFromTheMap() = with(screen) {
        val plan = androidx.lifecycle.ViewModelProvider(activity)[Planner::class.java]
        onNodeWithContentDescription("Map styles").performSemanticsAction(OnClick)
        onNodeWithText("Google style").performSemanticsAction(OnClick)
        onNodeWithText("Google style").assertIsSelected()
        onNodeWithText("Apple style").performSemanticsAction(OnClick)
        onNodeWithText("Apple style").assertIsSelected()
        onNodeWithText("Done").performSemanticsAction(OnClick)
        runOnIdle {
            org.junit.Assert.assertEquals(9, Options(plan.getApplication<android.app.Application>()).baseMap)
        }
    }
}
