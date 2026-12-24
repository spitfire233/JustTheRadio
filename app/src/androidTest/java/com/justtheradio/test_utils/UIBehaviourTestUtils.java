package com.justtheradio.test_utils;

import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.testing.FragmentScenario;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.ViewAssertion;


import com.justtheradio.model.radio.BaseRadioStation;
import com.justtheradio.model.radio.FavouriteStation;
import com.justtheradio.model.radio.RadioStation;

import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;

/**
 * Helper class containing utility methods shared by the UI tests
 */
public class UIBehaviourTestUtils {
    private static final long TIMEOUT_MS = 5_000;

    private UIBehaviourTestUtils() { }

    /** Launches a fragment on its own, using the theme of the app. */
    public static <F extends Fragment> FragmentScenario<F> launch(Class<F> fragment) {
        int theme = ApplicationProvider.getApplicationContext().getApplicationInfo().theme;
        return FragmentScenario.launchInContainer(fragment, (Bundle) null, theme);
    }

    /** Retries a check until it passes, since list diffing runs outside Espresso's control. */
    public static void await(Runnable check) {
        long deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
        while (true) {
            try {
                check.run();
                return;
            } catch (AssertionError | RuntimeException e) {
                if (SystemClock.elapsedRealtime() > deadline) throw e;
                SystemClock.sleep(50);
            }
        }
    }

    /** Waits for a condition, evaluated on the main thread, to become true. */
    public static void awaitTrue(BooleanSupplier condition) {
        await(() -> {
            boolean[] result = new boolean[1];
            getInstrumentation().runOnMainSync(() -> result[0] = condition.getAsBoolean());
            if (!result[0]) throw new AssertionError("Condition not met in time");
        });
    }

    /** Checks the number of items in the adapter of a RecyclerView. */
    public static ViewAssertion hasItemCount(int expected) {
        return (view, notFound) -> {
            if (notFound != null) throw notFound;
            RecyclerView.Adapter<?> adapter = ((RecyclerView) view).getAdapter();
            if (adapter == null) throw new AssertionError("No adapter");
            assertEquals(expected, adapter.getItemCount());
        };
    }

    /**
     * Runs an action and waits for a toast with the given text. It listens to accessibility
     * events because Espresso cannot see text toasts from Android 11.
     */
    public static void expectToast(String text, Runnable action) throws TimeoutException {
        getInstrumentation().getUiAutomation().executeAndWaitForEvent(
                action,
                event -> event.getEventType() == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
                        && event.getText().toString().contains(text),
                TIMEOUT_MS);
    }

    /** Creates a mock station of the plain list. */
    public static RadioStation station(String name) {
        RadioStation station = mock(RadioStation.class);
        stub(station, name);
        return station;
    }

    /** Creates a mock favourite station. */
    public static FavouriteStation favourite(String name) {
        FavouriteStation station = mock(FavouriteStation.class);
        stub(station, name);
        return station;
    }

    private static void stub(BaseRadioStation station, String name) {
        when(station.getUUID()).thenReturn(UUID.randomUUID());
        when(station.getName()).thenReturn(name);
        // Unreachable local address, so that no test depends on the network
        when(station.getURL()).thenReturn("http://127.0.0.1:9/stream");
    }
}
