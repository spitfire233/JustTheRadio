package com.justtheradio.ui.main;

import android.content.ComponentName;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.common.util.concurrent.ListenableFuture;
import com.justtheradio.R;
import com.justtheradio.model.Result;
import com.justtheradio.model.radio.BaseRadioStation;
import com.justtheradio.model.radio.FavouriteStation;
import com.justtheradio.player.PlayerSessionService;
import com.justtheradio.repository.RadioRepository;
import com.justtheradio.ui.viewmodel.player.PlayerViewModel;
import com.justtheradio.ui.viewmodel.player.PlayerViewModelFactory;
import com.justtheradio.ui.viewmodel.radio.RadioViewModel;
import com.justtheradio.ui.viewmodel.radio.RadioViewModelFactory;
import com.justtheradio.utils.source.ServiceLocator;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

/**
 * Main activity of the app, shown after the intro.
 * It hosts the screens reachable from the bottom navigation bar and the media player.
 */
@OptIn(markerClass = UnstableApi.class)
public class MainActivity extends AppCompatActivity {
    /** ViewModel that holds the station selected for playback. */
    private PlayerViewModel playerViewModel;
    /** ViewModel used to read and modify the favourite stations. */
    private RadioViewModel radioViewModel;
    /** Pending or completed connection to the player service; {@code null} when not started. */
    private ListenableFuture<MediaController> future;
    /** Connected controller of the player service; {@code null} until connected and after stop. */
    private MediaController controller;
    /** View with the player controls, shown once a station has been selected. */
    private PlayerView playerView;
    /** Heart of the player, checked when the selected station is a favourite. */
    private MaterialCheckBox favouriteCheckBox;

    /**
     * Executed when the activity is created.
     * Initializes the view models, sets up the UI and starts observing the view models.
     *
     * @param savedInstanceState The previously saved state of the activity, if any
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Initialize view models
        playerViewModel = new ViewModelProvider(
                this,
                new PlayerViewModelFactory()
        ).get(PlayerViewModel.class);
        RadioRepository radioRepository = ServiceLocator.getInstance()
                .getRadioRepository(getApplication());
        radioViewModel = new ViewModelProvider(
                this,
                new RadioViewModelFactory(radioRepository)
        ).get(RadioViewModel.class);

        setupUi();
        setupViewModelsObservers();
    }

    /**
     * Executed on the start of the activity.
     * Connects to the {@link PlayerSessionService} when the activity becomes visible.
     */
    @Override
    protected void onStart() {
        super.onStart();
        // Identify the service to connect to
        SessionToken sessionToken = new SessionToken(
                getApplicationContext(),
                new ComponentName(getApplicationContext(), PlayerSessionService.class)
        );

        // Connect asynchronously: the controller is not available immediately
        ListenableFuture<MediaController> connecting = new MediaController.Builder(
                getApplicationContext(), sessionToken
        ).buildAsync();

        future = connecting;
        connecting.addListener(() -> {
            if (future == connecting) {
                try {
                    // If we are connecting, wait for the connection and then set up the controller
                    // with the player view
                    onConnected(connecting.get());
                } catch (ExecutionException | InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
        }, ContextCompat.getMainExecutor(this));
    }

    /**
     * Executed when the activity is stopped.
     * Disconnects from the {@link PlayerSessionService} and releases the controller.
     */
    @Override
    protected void onStop() {
        controller = null;
        if (future != null) {
            MediaController.releaseFuture(future);
            future = null;
        }
        playerView.setPlayer(null);
        super.onStop();
    }

    /**
     * Executed when the activity is destroyed.
     * Clears the cached stations only if the activity is really closing.
     */
    @Override
    protected void onDestroy() {
        if (isFinishing()) radioViewModel.clear();
        super.onDestroy();
    }

    /**
     * Executed when the connection to the {@link PlayerSessionService} is established.
     * Attaches the controller to the player view and starts the selected station, unless
     * the session is already playing (or has paused) that very station.
     *
     * @param connected The controller connected to the player service
     */
    private void onConnected(MediaController connected) {
        controller = connected;
        playerView.setPlayer(controller);

        BaseRadioStation station = playerViewModel.getSelectedRadioStation().getValue();
        if (station == null) return;
        playerView.showController();

        // The session survives the activity: don't restart a station that it already has,
        // so that a paused station stays paused when the user returns to the app
        MediaItem current = controller.getCurrentMediaItem();
        if (current == null || !current.mediaId.equals(station.getUUID().toString())) {
            play(station);
        }
    }

    /**
     * Loads the stream of the station in the player and starts playing it.
     * The id of the media item is the UUID of the station, so that it can be recognized later.
     *
     * @param station The station to play
     */
    private void play(BaseRadioStation station) {
        MediaItem item = new MediaItem.Builder()
                .setMediaId(station.getUUID().toString())
                .setUri(station.getURL())
                .build();
        controller.setMediaItem(item);
        controller.prepare();
        controller.play();
    }

    /**
     * Sets up the views: the window insets, the bottom navigation bar with the navigation graph
     * and the player with its favourite button.
     */
    private void setupUi() {
        // Apply the size of the system bars as padding of the root view
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main),
                (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Get the nav controller through the nav host fragment and set up the bottom navigation
        // view with it
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.main_fragment_container_view);
        assert navHostFragment != null;
        NavController navController = navHostFragment.getNavController();
        BottomNavigationView bottomNavigationView = findViewById(R.id.menu_bottom_navigation_view);
        NavigationUI.setupWithNavController(bottomNavigationView, navController);
        // Selecting the current item again goes back to the first screen of that item
        bottomNavigationView.setOnItemReselectedListener(item ->
                navController.popBackStack(item.getItemId(), false));

        // Clicking the heart adds or removes the selected station from the favourites
        playerView = findViewById(R.id.player_view);
        favouriteCheckBox = playerView.findViewById(R.id.favourite_button);
        favouriteCheckBox.setOnClickListener(v -> {
            BaseRadioStation station = playerViewModel.getSelectedRadioStation().getValue();
            if (station != null)
                radioViewModel.setFavourite(station, favouriteCheckBox.isChecked());
        });
    }

    /**
     * Setup observers for the relevant {@link androidx.lifecycle.LiveData LiveData} provided by
     * the view models.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void setupViewModelsObservers() {
        // Setup observer for the currently selected radio station
        playerViewModel.getSelectedRadioStation().observe(this, station -> {
            // Show the name of the station currently playing
            TextView textView = findViewById(R.id.player_station_name_text_view);
            textView.setText(station.getName());
            // Needed for the marquee effect
            textView.setSelected(true);

            // Load the logo of the station, showing the app logo until it is ready or when
            // an error occurs
            Glide.with(this)
                    .load(station.getFaviconURL())
                    .placeholder(R.drawable.justtheradio_logo)
                    .error(R.drawable.justtheradio_logo)
                    .into((ImageView) findViewById(R.id.player_radio_image_view));

            // Show the media player and the playback controls
            playerView.setVisibility(View.VISIBLE);
            playerView.showController();

            refreshFavouriteHeart();
            if (controller != null) play(station);
        });

        // Setup observer to refresh the favourite icon on the player
        radioViewModel.getFavouriteUUIDs().observe(
                this, favourites -> refreshFavouriteHeart());

        // Setup observer to correctly display the status message when the user updates the favourite
        // status of a radio station
        radioViewModel.getSavingResultLiveData().observe(this, result -> {
            String message;
            if (result.isSuccess()) { // Status change operation was successful
                Result.Success<BaseRadioStation> success = (Result.Success) result;
                BaseRadioStation station = success.getData();
                // If the station returned is a favourite, then it was a saving operation
                int format = station instanceof FavouriteStation
                        ? R.string.successfully_saved_radio_station
                        : R.string.successfully_removed_radio_station;
                message = getString(format, station.getName());
            } else {
                String errorMessage = ((Result.Failure) result).getMessage();
                message = getString(R.string.error_while_modifying_station_saved_state)
                        + ":" + errorMessage;
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    /**
     * Checks the heart if the selected station is one of the favourites.
     */
    private void refreshFavouriteHeart() {
        BaseRadioStation station = playerViewModel.getSelectedRadioStation().getValue();
        Set<UUID> favourites = radioViewModel.getFavouriteUUIDs().getValue();
        if (station != null && favourites != null)
            favouriteCheckBox.setChecked(favourites.contains(station.getUUID()));
    }
}
