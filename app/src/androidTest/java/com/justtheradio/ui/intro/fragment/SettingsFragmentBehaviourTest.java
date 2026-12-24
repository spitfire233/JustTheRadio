package com.justtheradio.ui.intro.fragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.awaitTrue;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.launch;

import android.app.Activity;
import android.app.Instrumentation;

import androidx.fragment.app.testing.FragmentScenario;
import androidx.test.espresso.intent.rule.IntentsRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.justtheradio.R;
import com.justtheradio.ui.intro.IntroActivity;
import com.justtheradio.ui.main.fragment.SettingsFragment;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** UI behavior tests of {@link SettingsFragment}. */
@RunWith(AndroidJUnit4.class)
public class SettingsFragmentBehaviourTest {
    /**
     * Starts recording the intents sent by the app before each test and releases
     * Espresso Intents after it, so that the tests can verify and stub them.
     */
    @Rule
    public final IntentsRule intents = new IntentsRule();

    /** The reconfigure button is visible with its label. */
    @Test
    public void showsReconfigureButton() {
        try (FragmentScenario<SettingsFragment> scenario = launch(SettingsFragment.class)) {
            onView(withId(R.id.reconfiguring_button)).check(matches(isDisplayed()));
            onView(withText(R.string.reconfigure_application_button_string))
                    .check(matches(isDisplayed()));
        }
    }
    /** Reconfiguring opens the intro and closes the current activity. */
    @Test
    public void reconfigure_opensIntroAndCloses() {
        intending(hasComponent(IntroActivity.class.getName()))
                .respondWith(new Instrumentation.ActivityResult(Activity.RESULT_OK, null));
        try (FragmentScenario<SettingsFragment> scenario = launch(SettingsFragment.class)) {
            Activity[] activity = new Activity[1];
            scenario.onFragment(fragment -> activity[0] = fragment.requireActivity());

            onView(withId(R.id.reconfiguring_button)).perform(click());

            intended(hasComponent(IntroActivity.class.getName()));
            awaitTrue(activity[0]::isFinishing);
        }
    }
}
