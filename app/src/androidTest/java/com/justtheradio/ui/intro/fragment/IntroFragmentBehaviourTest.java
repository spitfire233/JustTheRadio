package com.justtheradio.ui.intro.fragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.openLink;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasData;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.launch;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.net.Uri;

import androidx.fragment.app.testing.FragmentScenario;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.test.espresso.intent.rule.IntentsRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.justtheradio.R;
import com.justtheradio.utils.constant.Constants;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** UI behaviour tests of {@link IntroFragment}. */
@RunWith(AndroidJUnit4.class)
public class IntroFragmentBehaviourTest {
    /**
     * Starts recording the intents sent by the app before each test and releases
     * Espresso Intents after it, so that the tests can verify and stub them.
     */
    @Rule
    public final IntentsRule intents = new IntentsRule();

    /** Prevents the tests from really opening a browser. */
    @Before
    public void stubBrowser() {
        intending(hasAction(Intent.ACTION_VIEW))
                .respondWith(new Instrumentation.ActivityResult(Activity.RESULT_OK, null));
    }

    /** The logo, the link and both buttons are visible. */
    @Test
    public void showsContent() {
        try (FragmentScenario<IntroFragment> scenario = launch(IntroFragment.class)) {
            onView(withId(R.id.imageView)).check(matches(isDisplayed()));
            onView(withId(R.id.hyperlink_textview)).check(matches(isDisplayed()));
            onView(withId(R.id.repositoryButton)).check(matches(isDisplayed()));
            onView(withId(R.id.startConfigButton)).check(matches(isDisplayed()));
        }
    }
    /** The repository button opens the main repository. */
    @Test
    public void repositoryButton_opensRepository() {
        try (FragmentScenario<IntroFragment> scenario = launch(IntroFragment.class)) {
            onView(withId(R.id.repositoryButton)).perform(click());

            intended(allOf(hasAction(Intent.ACTION_VIEW), hasData(Constants.MAIN_REPOSITORY)));
        }
    }

    /** The link in the text can be opened. */
    @Test
    public void hyperlink_opensWebPage() {
        try (FragmentScenario<IntroFragment> scenario = launch(IntroFragment.class)) {
            onView(withId(R.id.hyperlink_textview))
                    .perform(openLink(any(String.class), any(Uri.class)));

            intended(hasAction(Intent.ACTION_VIEW));
        }
    }
    /** The start button goes to the country choice. */
    @Test
    public void startButton_navigatesToCountryChoice() {
        NavController navController = mock(NavController.class);
        try (FragmentScenario<IntroFragment> scenario = launch(IntroFragment.class)) {
            scenario.onFragment(fragment ->
                    Navigation.setViewNavController(fragment.requireView(), navController));

            onView(withId(R.id.startConfigButton)).perform(click());

            verify(navController).navigate(R.id.action_introFragment_to_chooseCountryFragment);
        }
    }
}
