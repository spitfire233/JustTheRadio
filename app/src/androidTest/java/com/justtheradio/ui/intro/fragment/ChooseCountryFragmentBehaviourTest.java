package com.justtheradio.ui.intro.fragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.RecyclerViewActions.actionOnItemAtPosition;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.INVISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.await;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.awaitTrue;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.hasItemCount;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.launch;
import static org.junit.Assert.assertFalse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.app.Instrumentation;

import androidx.fragment.app.testing.FragmentScenario;
import androidx.lifecycle.MutableLiveData;
import androidx.test.espresso.intent.rule.IntentsRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.justtheradio.R;
import com.justtheradio.model.Result;
import com.justtheradio.ui.main.MainActivity;
import com.justtheradio.test_utils.ViewModelInjector;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/**
 * UI behavior tests of {@link ChooseCountryFragment}.
 */
@RunWith(AndroidJUnit4.class)
public class ChooseCountryFragmentBehaviourTest {
    /** Replaces the ViewModels of the fragment's host activity with test instances. */
    @Rule
    public final ViewModelInjector viewModels = new ViewModelInjector();
    /**
     * Starts recording the intents sent by the app before each test and releases
     * Espresso Intents after it, so that the tests can verify and stub them.
     */
    @Rule
    public final IntentsRule intents = new IntentsRule();
    /** Result of loading the country codes, posted by the tests. */
    private final MutableLiveData<Result> codes = new MutableLiveData<>();
    /** Result of saving the country preference, posted by the tests. */
    private final MutableLiveData<Result> saving = new MutableLiveData<>();

    /**
     * Makes the mock ViewModel return the {@code LiveData} controlled by the tests, and stubs
     * the launch of {@link MainActivity} so that it is recorded without opening the screen.
     */
    @Before
    public void setUp() {
        when(viewModels.radio.fetchCountryCodes()).thenReturn(codes);
        when(viewModels.radio.saveCountryPreference("IT")).thenReturn(saving);
        intending(hasComponent(MainActivity.class.getName()))
                .respondWith(new Instrumentation.ActivityResult(Activity.RESULT_OK, null));
    }

    /** The progress indicator is shown while the codes are loading. */
    @Test
    public void whileLoading_showsProgress() {
        try (FragmentScenario<ChooseCountryFragment> scenario =
                     launch(ChooseCountryFragment.class)) {
            onView(withId(R.id.country_loading_progress_indicator))
                    .check(matches(isDisplayed()));
            onView(withId(R.id.countries_recycler_view))
                    .check(matches(withEffectiveVisibility(INVISIBLE)));
        }
    }
    /** The loaded codes are listed and the progress indicator is hidden. */
    @Test
    public void codesLoaded_showsList() {
        try (FragmentScenario<ChooseCountryFragment> scenario =
                     launch(ChooseCountryFragment.class)) {
            loadCodes();

            onView(withId(R.id.countries_recycler_view))
                    .check(matches(withEffectiveVisibility(VISIBLE)))
                    .check(hasItemCount(3));
            onView(withId(R.id.country_loading_progress_indicator))
                    .check(matches(withEffectiveVisibility(INVISIBLE)));
        }
    }
    /** A loading error shows a dialog whose button closes the activity. */
    @Test
    public void loadingFails_showsDialogThatCloses() {
        try (FragmentScenario<ChooseCountryFragment> scenario =
                     launch(ChooseCountryFragment.class)) {
            Activity activity = activityOf(scenario);
            codes.postValue(new Result.Failure("boom"));

            await(() -> onView(withText(R.string.error_loading_country_codes_title))
                    .inRoot(isDialog()).check(matches(isDisplayed())));
            onView(withText(R.string.error_material_dialogue_close_application_button_text))
                    .inRoot(isDialog()).perform(click());

            awaitTrue(activity::isFinishing);
        }
    }
    /** Choosing a country saves it, opens the main screen and closes the intro. */
    @Test
    public void countryTapped_savesAndOpensMain() {
        try (FragmentScenario<ChooseCountryFragment> scenario =
                     launch(ChooseCountryFragment.class)) {
            Activity activity = activityOf(scenario);
            loadCodes();
            tapFirstCountry();

            verify(viewModels.radio).saveCountryPreference("IT");
            saving.postValue(new Result.Success<>("IT"));

            awaitTrue(activity::isFinishing);
            intended(hasComponent(MainActivity.class.getName()));
        }
    }
    /** A saving error shows a dialog and keeps the user on this screen until it is closed. */
    @Test
    public void savingFails_showsDialog() {
        try (FragmentScenario<ChooseCountryFragment> scenario =
                     launch(ChooseCountryFragment.class)) {
            Activity activity = activityOf(scenario);
            loadCodes();
            tapFirstCountry();
            saving.postValue(new Result.Failure("boom"));

            await(() -> onView(withText(R.string.error_saving_country_preference_title))
                    .inRoot(isDialog()).check(matches(isDisplayed())));
            assertFalse(activity.isFinishing());
            onView(withText(R.string.error_material_dialogue_close_application_button_text))
                    .inRoot(isDialog()).perform(click());

            awaitTrue(activity::isFinishing);
        }
    }
    /**
     * Posts three country codes as the result of the loading and waits until the list
     * shows them.
     */
    private void loadCodes() {
        codes.postValue(new Result.Success<>(Arrays.asList("IT", "FR", "DE")));
        await(() -> onView(withId(R.id.countries_recycler_view)).check(hasItemCount(3)));
    }
    /**
     * Taps the first country of the list, so the codes must already be loaded.
     */
    private void tapFirstCountry() {
        onView(withId(R.id.countries_recycler_view))
                .perform(actionOnItemAtPosition(0, click()));
    }
    /**
     * Gets the activity that hosts the fragment. Tests keep this reference to check whether
     * the activity is finishing.
     *
     * @param scenario The scenario of the launched fragment
     * @return The host activity of the fragment
     */
    private static Activity activityOf(FragmentScenario<ChooseCountryFragment> scenario) {
        Activity[] activity = new Activity[1];
        scenario.onFragment(fragment -> activity[0] = fragment.requireActivity());
        return activity[0];
    }
}
