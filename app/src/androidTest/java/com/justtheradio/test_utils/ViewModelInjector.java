package com.justtheradio.test_utils;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.justtheradio.ui.viewmodel.player.PlayerViewModel;
import com.justtheradio.ui.viewmodel.radio.RadioViewModel;

import org.junit.rules.ExternalResource;
import org.mockito.Mockito;

/**
 * Rule that puts test ViewModels in the store of every activity before its onCreate.
 * The app code later finds them there, so its own factories are never used.
 */
public class ViewModelInjector extends ExternalResource {
    /** Mock used in place of the real radio ViewModel. */
    public final RadioViewModel radio = Mockito.mock(RadioViewModel.class);
    /** Real player ViewModel, kept here so that tests can read and set the selection. */
    public final PlayerViewModel player = new PlayerViewModel();

    /**
     * Puts the test ViewModels in the store of every {@link FragmentActivity} just before its
     * onCreate runs. The app's later calls to {@link ViewModelProvider} then return these
     * instances instead of creating new ones with its own factories.
     * The other lifecycle stages and activities are ignored.
     */
    private final ActivityLifecycleCallback callback = (activity, stage) -> {
        if (stage == Stage.PRE_ON_CREATE && activity instanceof FragmentActivity) {
            put((FragmentActivity) activity, RadioViewModel.class, radio);
            put((FragmentActivity) activity, PlayerViewModel.class, player);
        }
    };
    /**
     * Registers the callback before the test starts, so that it is already in place when the
     * test launches an activity.
     */
    @Override
    protected void before() {
        ActivityLifecycleMonitorRegistry.getInstance().addLifecycleCallback(callback);
    }
    /**
     * Removes the callback after the test, so that it doesn't put these ViewModels in the
     * activities of the following tests.
     */
    @Override
    protected void after() {
        ActivityLifecycleMonitorRegistry.getInstance().removeLifecycleCallback(callback);
    }
    /**
     * Stores the given instance in the {@link ViewModel} store of the owner, by requesting it
     * through a factory that returns that instance instead of creating a new one.
     * If the store already holds a ViewModel of this type, such as after the activity is
     * recreated, it is kept and the factory is not called.
     *
     * @param owner The activity whose store receives the ViewModel
     * @param type  The class under which the ViewModel is later requested
     * @param model The instance to store
     * @param <V>   The type of the ViewModel
     */
    private static <V extends ViewModel> void put(FragmentActivity owner, Class<V> type, V model) {
        new ViewModelProvider(owner, new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return modelClass.cast(model);
            }
        }).get(type);
    }
}
