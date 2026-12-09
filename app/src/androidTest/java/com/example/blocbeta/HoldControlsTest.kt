package com.example.blocbeta

import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.GeneralClickAction
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Tap
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hamcrest.Matchers.allOf
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HoldControlsTest {
    @Test
    fun filterStillWorksAndLogClimbOpensFromAboveTheDock() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withText("Filter")).perform(click())
            onView(withText("Completed")).perform(click())
            onView(withText("Filter")).check(matches(isSelected()))

            // Eight dp below the top hits the jug above the painted navy strip.
            onView(withText("+ Log climb")).perform(GeneralClickAction(
                Tap.SINGLE,
                { view ->
                    val position = IntArray(2)
                    view.getLocationOnScreen(position)
                    floatArrayOf(
                        position[0] + view.width / 2f,
                        position[1] + 8f * view.resources.displayMetrics.density
                    )
                },
                Press.FINGER,
                InputDevice.SOURCE_TOUCHSCREEN,
                MotionEvent.BUTTON_PRIMARY
            ))
            onView(withText("Log a climb")).check(matches(isDisplayed()))
            onView(withText("Take photo")).perform(scrollTo()).check(matches(isDisplayed()))
        }
    }

    @Test
    fun progressHoldOpensTheGoalDialog() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(allOf(withText("Progress"), isDisplayed())).perform(click())
            onView(withText("Set or change goal")).perform(scrollTo(), click())
            onView(withText("Climbing goal")).check(matches(isDisplayed()))
            onView(withText("Cancel")).perform(click())
            onView(withText("My goal")).check(matches(isDisplayed()))
        }
    }
}
