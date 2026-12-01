package at.fhhagenberg.sqelevator.model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the most recent {@link BuildingState} and notifies listeners when it changes.
 * Thread-safe: states may be published from a polling thread and read from any other thread.
 */
public class ElevatorModel {

    /** Listener notified whenever a new state is published. */
    @FunctionalInterface
    public interface StateListener {
        /**
         * @param oldState the previous state, or {@code null} if this is the first state
         * @param newState the newly published state
         */
        void stateChanged(BuildingState oldState, BuildingState newState);
    }

    private final AtomicReference<BuildingState> current = new AtomicReference<>();
    private final List<StateListener> listeners = new CopyOnWriteArrayList<>();

    /** @return the most recent state, or empty if no state has been published yet */
    public Optional<BuildingState> currentState() {
        return Optional.ofNullable(current.get());
    }

    /**
     * Publishes a new state. Listeners are notified only if the state differs from the previous one.
     */
    public void update(BuildingState newState) {
        Objects.requireNonNull(newState, "newState");
        BuildingState oldState = current.getAndSet(newState);
        if (!newState.equals(oldState)) {
            for (StateListener l : listeners) {
                l.stateChanged(oldState, newState);
            }
        }
    }

    public void addListener(StateListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeListener(StateListener listener) {
        listeners.remove(listener);
    }
}
