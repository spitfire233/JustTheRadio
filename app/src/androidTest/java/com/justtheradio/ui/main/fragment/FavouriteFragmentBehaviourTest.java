package com.justtheradio.ui.main.fragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.RecyclerViewActions.actionOnItemAtPosition;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.await;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.favourite;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.hasItemCount;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.launch;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.when;

import androidx.fragment.app.testing.FragmentScenario;
import androidx.lifecycle.MutableLiveData;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.justtheradio.R;
import com.justtheradio.model.radio.FavouriteStation;
import com.justtheradio.test_utils.ViewModelInjector;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** UI behaviour tests of {@link FavouriteFragment}. */
@RunWith(AndroidJUnit4.class)
public class FavouriteFragmentBehaviourTest {
    /** Replaces the ViewModels of the fragment's host activity with test instances. */
    @Rule
    public final ViewModelInjector viewModels = new ViewModelInjector();
    /** List of the favourite stations, posted by the tests. */
    private final MutableLiveData<List<FavouriteStation>> favourites = new MutableLiveData<>();
    /**
     * Makes the mock ViewModel return the {@code LiveData} controlled by the tests.
     */
    @Before
    public void setUp() {
        when(viewModels.radio.getFavouriteStations()).thenReturn(favourites);
    }

    /** The progress indicator is shown until the favourites arrive. */
    @Test
    public void beforeData_showsProgress() {
        try (FragmentScenario<FavouriteFragment> scenario = launch(FavouriteFragment.class)) {
            onView(withId(R.id.favourites_progress_indicator)).check(matches(isDisplayed()));
        }
    }
    /** Without favourites only the message is shown. */
    @Test
    public void noFavourites_showsMessage() {
        try (FragmentScenario<FavouriteFragment> scenario = launch(FavouriteFragment.class)) {
            favourites.postValue(Collections.emptyList());

            await(() -> onView(withId(R.id.no_favourites_text_view))
                    .check(matches(isDisplayed())));
            onView(withId(R.id.favourites_recycler_view))
                    .check(matches(withEffectiveVisibility(GONE)));
            onView(withId(R.id.favourites_progress_indicator))
                    .check(matches(withEffectiveVisibility(GONE)));
        }
    }
    /** The favourites are listed with their names. */
    @Test
    public void favourites_areListed() {
        try (FragmentScenario<FavouriteFragment> scenario = launch(FavouriteFragment.class)) {
            favourites.postValue(Arrays.asList(favourite("Radio Uno"), favourite("Radio Due")));

            await(() -> onView(withId(R.id.favourites_recycler_view)).check(hasItemCount(2)));
            await(() -> onView(withText("Radio Uno")).check(matches(isDisplayed())));
            onView(withText("Radio Due")).check(matches(isDisplayed()));
            onView(withId(R.id.no_favourites_text_view))
                    .check(matches(withEffectiveVisibility(GONE)));
        }
    }
    /** Removing the last favourite brings back the message. */
    @Test
    public void lastFavouriteRemoved_showsMessage() {
        try (FragmentScenario<FavouriteFragment> scenario = launch(FavouriteFragment.class)) {
            favourites.postValue(Collections.singletonList(favourite("Radio Uno")));
            await(() -> onView(withId(R.id.favourites_recycler_view)).check(hasItemCount(1)));

            favourites.postValue(Collections.emptyList());

            await(() -> onView(withId(R.id.no_favourites_text_view))
                    .check(matches(isDisplayed())));
        }
    }
    /** Tapping a card selects the station for playback. */
    @Test
    public void cardTapped_selectsStation() {
        FavouriteStation station = favourite("Radio Uno");
        try (FragmentScenario<FavouriteFragment> scenario = launch(FavouriteFragment.class)) {
            favourites.postValue(Collections.singletonList(station));
            await(() -> onView(withText("Radio Uno")).check(matches(isDisplayed())));

            onView(withId(R.id.favourites_recycler_view))
                    .perform(actionOnItemAtPosition(0, click()));

            assertSame(station, viewModels.player.getSelectedRadioStation().getValue());
        }
    }
}
