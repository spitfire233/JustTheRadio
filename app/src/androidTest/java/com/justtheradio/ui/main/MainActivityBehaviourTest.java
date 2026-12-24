package com.justtheradio.ui.main;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.await;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.awaitTrue;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.expectToast;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.favourite;
import static com.justtheradio.test_utils.UIBehaviourTestUtils.station;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.view.Menu;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.MutableLiveData;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.ui.PlayerView;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.paging.PagingData;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.justtheradio.R;
import com.justtheradio.model.Result;
import com.justtheradio.model.radio.BaseRadioStation;
import com.justtheradio.model.radio.FavouriteStation;
import com.justtheradio.model.radio.RadioStation;
import com.justtheradio.test_utils.ViewModelInjector;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

/** UI behaviour tests of {@link MainActivity}. */
@RunWith(AndroidJUnit4.class)
public class MainActivityBehaviourTest {
    /** Replaces the ViewModels of the activity with test instances. */
    @Rule
    public final ViewModelInjector viewModels = new ViewModelInjector();
    /** Paged list of stations observed by the app, not filled by these tests. */
    private final MutableLiveData<PagingData<RadioStation>> results = new MutableLiveData<>();
    /** List of the favourite stations, empty at the start of each test. */
    private final MutableLiveData<List<FavouriteStation>> favourites =
            new MutableLiveData<>(Collections.emptyList());
    /** Identifiers of the favourite stations, posted by the tests. */
    private final MutableLiveData<Set<UUID>> favouriteUUIDs =
            new MutableLiveData<>(Collections.emptySet());
    /** Outcome of adding or removing a favourite, posted by the tests. */
    private final MutableLiveData<Result> savingResult = new MutableLiveData<>();
    /** Context of the app, used to build the expected texts of the toasts. */
    private final Context context = ApplicationProvider.getApplicationContext();

    /**
     * Makes the mock ViewModel return the {@code LiveData} controlled by the tests.
     */
    @Before
    public void setUp() {
        when(viewModels.radio.getRadioStations()).thenReturn(results);
        when(viewModels.radio.getFavouriteStations()).thenReturn(favourites);
        when(viewModels.radio.getFavouriteUUIDs()).thenReturn(favouriteUUIDs);
        when(viewModels.radio.getSavingResultLiveData()).thenReturn(savingResult);
    }

    /** The player is hidden until a station is selected. */
    @Test
    public void noSelection_playerHidden() {
        try (ActivityScenario<MainActivity> scenario = launch()) {
            onView(withId(R.id.player_view)).check(matches(withEffectiveVisibility(GONE)));
        }
    }
    /** Selecting a station shows the player with its name. */
    @Test
    public void selection_showsPlayer() {
        try (ActivityScenario<MainActivity> scenario = launch()) {
            select(station("Radio Uno"));

            onView(withId(R.id.player_view)).check(matches(isDisplayed()));
            onView(withId(R.id.player_station_name_text_view))
                    .check(matches(withText("Radio Uno")));
        }
    }
    /** The selected station is loaded in the player. */
    @Test
    public void selection_loadsStationInPlayer() {
        BaseRadioStation station = station("Radio Uno");
        try (ActivityScenario<MainActivity> scenario = launch()) {
            PlayerView[] view = new PlayerView[1];
            scenario.onActivity(activity -> view[0] =
                    activity.findViewById(R.id.player_view));
            select(station);

            awaitTrue(() -> {
                Player player = view[0].getPlayer();
                MediaItem item = player == null ? null : player.getCurrentMediaItem();
                return item != null && item.mediaId.equals(station.getUUID().toString());
            });
        }
    }
    /** The heart follows the favourites of the selected station. */
    @Test
    public void heart_followsFavourites() {
        BaseRadioStation station = station("Radio Uno");
        try (ActivityScenario<MainActivity> scenario = launch()) {
            select(station);
            onView(withId(R.id.favourite_button)).check(matches(isNotChecked()));

            favouriteUUIDs.postValue(Collections.singleton(station.getUUID()));
            await(() -> onView(withId(R.id.favourite_button)).check(matches(isChecked())));

            favouriteUUIDs.postValue(Collections.emptySet());
            await(() -> onView(withId(R.id.favourite_button)).check(matches(isNotChecked())));
        }
    }
    /** Tapping an empty heart adds the station to the favourites. */
    @Test
    public void heartTapped_addsFavourite() {
        BaseRadioStation station = station("Radio Uno");
        try (ActivityScenario<MainActivity> scenario = launch()) {
            select(station);

            onView(withId(R.id.favourite_button)).perform(click());

            verify(viewModels.radio).setFavourite(station, true);
        }
    }
    /** Tapping a full heart removes the station from the favourites. */
    @Test
    public void heartTapped_removesFavourite() {
        BaseRadioStation station = station("Radio Uno");
        favouriteUUIDs.postValue(Collections.singleton(station.getUUID()));
        try (ActivityScenario<MainActivity> scenario = launch()) {
            select(station);
            await(() -> onView(withId(R.id.favourite_button)).check(matches(isChecked())));

            onView(withId(R.id.favourite_button)).perform(click());

            verify(viewModels.radio).setFavourite(station, false);
        }
    }
    /** Saving a favourite is confirmed by a toast. */
    @Test
    public void saved_showsToast() throws TimeoutException {
        String text = context
                .getString(R.string.successfully_saved_radio_station, "Radio Uno");
        FavouriteStation station = favourite("Radio Uno");
        try (ActivityScenario<MainActivity> scenario = launch()) {
            expectToast(text, () -> savingResult.postValue(new Result.Success<>(station)));
        }
    }
    /** Removing a favourite is confirmed by a toast. */
    @Test
    public void removed_showsToast() throws TimeoutException {
        String text = context.getString(R.string.successfully_removed_radio_station, "Radio Uno");
        RadioStation station = station("Radio Uno");
        try (ActivityScenario<MainActivity> scenario = launch()) {
            expectToast(text, () -> savingResult.postValue(new Result.Success<>(station)));
        }
    }
    /** A failed change of the favourites shows the error in a toast. */
    @Test
    public void savingFailed_showsToast() throws TimeoutException {
        String text = context.getString(R.string.error_while_modifying_station_saved_state)
                + ":disk full";
        try (ActivityScenario<MainActivity> scenario = launch()) {
            expectToast(text, () -> savingResult.postValue(new Result.Failure("disk full")));
        }
    }
    /** Every item of the bottom bar opens its destination. */
    @Test
    public void bottomNavigation_opensDestinations() {
        try (ActivityScenario<MainActivity> scenario = launch()) {
            List<Integer> ids = new ArrayList<>();
            scenario.onActivity(activity -> {
                BottomNavigationView bar =
                        activity.findViewById(R.id.menu_bottom_navigation_view);
                Menu menu = bar.getMenu();
                for (int i = 0; i < menu.size(); i++) ids.add(menu.getItem(i).getItemId());
            });
            // Backwards, so that the start destination is reached from another one
            for (int i = ids.size() - 1; i >= 0; i--) {
                int id = ids.get(i);
                onView(withId(id)).perform(click());
                scenario.onActivity(activity -> {
                    NavController nav = Navigation.findNavController(
                            activity, R.id.main_fragment_container_view);
                    assertEquals(id, nav.getCurrentDestination().getId());
                });
            }
        }
    }
    /** The player is still shown after the activity is recreated. */
    @Test
    public void recreation_keepsPlayer() {
        try (ActivityScenario<MainActivity> scenario = launch()) {
            select(station("Radio Uno"));

            scenario.recreate();

            onView(withId(R.id.player_view)).check(matches(isDisplayed()));
            onView(withId(R.id.player_station_name_text_view))
                    .check(matches(withText("Radio Uno")));
        }
    }
    /** The cache is kept when the activity goes to the background or is recreated. */
    @Test
    public void backgroundAndRecreation_keepCache() {
        try (ActivityScenario<MainActivity> scenario = launch()) {
            scenario.moveToState(Lifecycle.State.CREATED);
            scenario.moveToState(Lifecycle.State.RESUMED);
            scenario.recreate();

            verify(viewModels.radio, never()).clear();
        }
    }
    /** The cache is cleared when the activity is really closed. */
    @Test
    public void closing_clearsCache() {
        try (ActivityScenario<MainActivity> scenario = launch()) {
            scenario.onActivity(MainActivity::finish);

            await(() -> verify(viewModels.radio).clear());
        }
    }
    /**
     * Launches the main activity.
     *
     * @return The scenario of the launched activity, to be closed by the caller
     */
    private static ActivityScenario<MainActivity> launch() {
        return ActivityScenario.launch(MainActivity.class);
    }
    /**
     * Selects a station on the main thread, as a tap on a list item would do, and waits
     * until the app is idle.
     *
     * @param station The station to select
     */
    private void select(BaseRadioStation station) {
        getInstrumentation().runOnMainSync(() -> viewModels.player.setRadioStation(station));
        getInstrumentation().waitForIdleSync();
    }
}
