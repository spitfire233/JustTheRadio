package com.justtheradio.ui.main.fragment;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.pressKey;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.RecyclerViewActions.actionOnItemAtPosition;
import static androidx.test.espresso.contrib.RecyclerViewActions.scrollToPosition;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.INVISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.await;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.awaitTrue;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.expectToast;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.hasItemCount;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.launch;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.station;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.view.KeyEvent;

import androidx.fragment.app.testing.FragmentScenario;
import androidx.lifecycle.MutableLiveData;
import androidx.paging.LoadState;
import androidx.paging.LoadStates;
import androidx.paging.PagingData;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.justtheradio.R;
import com.justtheradio.model.radio.RadioStation;
import com.justtheradio.test_utils.ViewModelInjector;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeoutException;

/** UI behaviour tests of {@link SearchFragment}. */
@RunWith(AndroidJUnit4.class)
public class SearchFragmentBehaviourTest {
    /** Replaces the ViewModels of the fragment's host activity with test instances. */
    @Rule
    public final ViewModelInjector viewModels = new ViewModelInjector();
    /** Paged list of stations, posted by the tests. */
    private final MutableLiveData<PagingData<RadioStation>> results = new MutableLiveData<>();
    /**
     * Makes the mock ViewModel return the {@code LiveData} controlled by the tests.
     */
    @Before
    public void setUp() {
        when(viewModels.radio.getRadioStations()).thenReturn(results);
    }

    /** While loading, the progress indicator replaces the list. */
    @Test
    public void loading_showsProgress() {
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            post(Collections.emptyList(), LoadState.Loading.INSTANCE);

            await(() -> onView(withId(R.id.search_fragment_recycler_view))
                    .check(matches(withEffectiveVisibility(GONE))));
            onView(withId(R.id.search_fragment_circular_progress_indicator))
                    .check(matches(isDisplayed()));
        }
    }
    /** The loaded stations are listed and the progress indicator is hidden. */
    @Test
    public void results_areListed() {
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            post(Collections.singletonList(station("Radio Uno")), loaded());

            await(() -> onView(withText("Radio Uno")).check(matches(isDisplayed())));
            onView(withId(R.id.search_fragment_circular_progress_indicator))
                    .check(matches(withEffectiveVisibility(INVISIBLE)));
        }
    }
    /** A loading error is reported with a toast. */
    @Test
    public void loadingError_showsToast() throws TimeoutException {
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            expectToast("Server unreachable", () -> post(Collections.emptyList(),
                    new LoadState.Error(new Exception("Server unreachable"))));
        }
    }
    /** Typing without submitting does not start a search. */
    @Test
    public void typing_doesNotSearch() {
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            onView(withId(R.id.search_edit_text)).perform(typeText("jazz"), closeSoftKeyboard());

            verify(viewModels.radio, never()).setQuery(anyString());
        }
    }
    /** The search key of the keyboard submits the query. */
    @Test
    public void imeSearch_submitsQuery() {
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            onView(withId(R.id.search_edit_text))
                    .perform(typeText("jazz"), pressImeActionButton());

            verify(viewModels.radio).setQuery("jazz");
        }
    }
    /** The enter key submits the query once. */
    @Test
    public void enterKey_submitsQuery() {
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            onView(withId(R.id.search_edit_text))
                    .perform(typeText("jazz"), pressKey(KeyEvent.KEYCODE_ENTER));

            verify(viewModels.radio).setQuery("jazz");
        }
    }
    /** A new search brings the list back to the top. */
    @Test
    public void newSearch_scrollsToTop() {
        List<RadioStation> stations = new ArrayList<>();
        for (int i = 0; i < 50; i++) stations.add(station("Radio " + i));
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            post(stations, loaded());
            await(() -> onView(withId(R.id.search_fragment_recycler_view))
                    .check(hasItemCount(50)));
            onView(withId(R.id.search_fragment_recycler_view)).perform(scrollToPosition(40));

            onView(withId(R.id.search_edit_text))
                    .perform(typeText("radio"),
                            pressImeActionButton(), closeSoftKeyboard());
            // Same items while loading, so that only the fragment can move the list
            post(stations, LoadState.Loading.INSTANCE);
            await(() -> onView(withId(R.id.search_fragment_circular_progress_indicator))
                    .check(matches(isDisplayed())));
            post(stations, loaded());

            RecyclerView[] list = new RecyclerView[1];
            scenario.onFragment(fragment -> list[0] = fragment.requireView()
                    .findViewById(R.id.search_fragment_recycler_view));
            awaitTrue(() -> {
                Assert.assertNotNull(list[0].getLayoutManager());
                return ((LinearLayoutManager) list[0].getLayoutManager())
                        .findFirstVisibleItemPosition() == 0;
            });
        }
    }
    /** Tapping a result selects the station for playback. */
    @Test
    public void resultTapped_selectsStation() {
        RadioStation station = station("Radio Uno");
        try (FragmentScenario<SearchFragment> scenario = launch(SearchFragment.class)) {
            post(Collections.singletonList(station), loaded());
            await(() -> onView(withText("Radio Uno")).check(matches(isDisplayed())));

            onView(withId(R.id.search_fragment_recycler_view))
                    .perform(actionOnItemAtPosition(0, click()));

            assertSame(station, viewModels.player.getSelectedRadioStation().getValue());
        }
    }
    /**
     * Creates the state of a completed loading with more pages still available.
     *
     * @return A new {@link LoadState.NotLoading}
     */
    private static LoadState loaded() {
        return new LoadState.NotLoading(false);
    }
    /**
     * Posts a page of stations with the given refresh state, so that the tests can simulate
     * loading, success and failure. The other load states are always completed.
     *
     * @param stations The stations in the page
     * @param refresh  The state of the refresh
     */
    private void post(List<RadioStation> stations, LoadState refresh) {
        results.postValue(PagingData.from(stations,
                new LoadStates(refresh, loaded(), loaded())));
    }
}
