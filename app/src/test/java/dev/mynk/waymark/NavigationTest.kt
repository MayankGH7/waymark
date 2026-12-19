package dev.mynk.waymark

import androidx.compose.ui.test.*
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
        onNodeWithText("Dark").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Iris").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        onNodeWithText("Iris").assertIsDisplayed()
        runOnIdle { org.junit.Assert.assertEquals(1, plan.options.accent) }
        Unit
    }
}
