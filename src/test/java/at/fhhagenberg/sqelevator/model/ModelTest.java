package at.fhhagenberg.sqelevator.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ModelTest {

    private static final BuildingConfig CONFIG = new BuildingConfig(2, 10, 1);

    private static ElevatorState elevator(int number, int target) {
        return new ElevatorState(number, 8, Direction.UNCOMMITTED, DoorStatus.CLOSED, 0, 0, 0, 0, 0, target,
                Set.of(), Set.of(0, 1));
    }

    private static BuildingState state(long tick, int target) {
        return new BuildingState(tick, CONFIG,
                List.of(new FloorState(0, false, false), new FloorState(1, false, true)),
                List.of(elevator(0, target)));
    }

    // --- enums ---

    @ParameterizedTest
    @EnumSource(Direction.class)
    void directionRoundTrip(Direction d) {
        assertSame(d, Direction.fromCode(d.code()));
    }

    @ParameterizedTest
    @EnumSource(DoorStatus.class)
    void doorStatusRoundTrip(DoorStatus s) {
        assertSame(s, DoorStatus.fromCode(s.code()));
    }

    @Test
    void unknownCodesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Direction.fromCode(3));
        assertThrows(IllegalArgumentException.class, () -> DoorStatus.fromCode(0));
    }

    // --- records ---

    @Test
    void buildingConfigValidation() {
        assertThrows(IllegalArgumentException.class, () -> new BuildingConfig(0, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> new BuildingConfig(1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BuildingConfig(1, 10, -1));
        assertTrue(CONFIG.isValidFloor(1));
        assertFalse(CONFIG.isValidFloor(2));
        assertTrue(CONFIG.isValidElevator(0));
        assertFalse(CONFIG.isValidElevator(1));
    }

    @Test
    void elevatorStateCopiesSetsDefensively() {
        Set<Integer> pressed = new HashSet<>(Set.of(1));
        ElevatorState e = new ElevatorState(0, 8, Direction.UP, DoorStatus.OPEN, 0, 0, 0, 0, 0, 1,
                pressed, Set.of(0, 1));
        pressed.add(0);
        assertEquals(Set.of(1), e.pressedButtons());
        assertTrue(e.isButtonPressed(1));
        assertFalse(e.isButtonPressed(0));
        assertTrue(e.servicesFloor(1));
        assertThrows(UnsupportedOperationException.class, () -> e.pressedButtons().add(2));
    }

    @Test
    void elevatorStateRejectsNullEnums() {
        assertThrows(NullPointerException.class, () -> new ElevatorState(0, 8, null, DoorStatus.OPEN,
                0, 0, 0, 0, 0, 0, Set.of(), Set.of()));
    }

    @Test
    void buildingStateCopiesListsDefensively() {
        List<FloorState> floors = new ArrayList<>(List.of(new FloorState(0, false, false), new FloorState(1, true, false)));
        BuildingState s = new BuildingState(1, CONFIG, floors, List.of(elevator(0, 0)));
        floors.clear();
        assertEquals(2, s.floors().size());
        assertTrue(s.floor(1).upRequested());
    }

    @Test
    void buildingStateChecksSizesAgainstConfig() {
        assertThrows(IllegalArgumentException.class, () -> new BuildingState(1, CONFIG,
                List.of(new FloorState(0, false, false)), List.of(elevator(0, 0))));
        assertThrows(IllegalArgumentException.class, () -> new BuildingState(1, CONFIG,
                List.of(new FloorState(0, false, false), new FloorState(1, false, false)), List.of()));
    }

    @Test
    void buildingStateChecksIndexOrder() {
        assertThrows(IllegalArgumentException.class, () -> new BuildingState(1, CONFIG,
                List.of(new FloorState(1, false, false), new FloorState(0, false, false)), List.of(elevator(0, 0))));
        assertThrows(IllegalArgumentException.class, () -> new BuildingState(1, CONFIG,
                List.of(new FloorState(0, false, false), new FloorState(1, false, false)), List.of(elevator(3, 0))));
    }

    // --- ElevatorModel ---

    @Test
    void modelIsEmptyInitially() {
        assertTrue(new ElevatorModel().currentState().isEmpty());
    }

    @Test
    void modelNotifiesListenersWithOldAndNewState() {
        ElevatorModel model = new ElevatorModel();
        ElevatorModel.StateListener listener = mock(ElevatorModel.StateListener.class);
        model.addListener(listener);

        BuildingState s1 = state(1, 0);
        BuildingState s2 = state(2, 1);
        model.update(s1);
        model.update(s2);

        InOrder inOrder = inOrder(listener);
        inOrder.verify(listener).stateChanged(null, s1);
        inOrder.verify(listener).stateChanged(s1, s2);
        verifyNoMoreInteractions(listener);
        assertSame(s2, model.currentState().orElseThrow());
    }

    @Test
    void modelNotifiesAllListeners() {
        ElevatorModel model = new ElevatorModel();
        ElevatorModel.StateListener l1 = mock(ElevatorModel.StateListener.class);
        ElevatorModel.StateListener l2 = mock(ElevatorModel.StateListener.class);
        model.addListener(l1);
        model.addListener(l2);

        BuildingState s = state(1, 0);
        model.update(s);

        verify(l1).stateChanged(null, s);
        verify(l2).stateChanged(null, s);
    }

    @Test
    void modelDoesNotNotifyForEqualState() {
        ElevatorModel model = new ElevatorModel();
        ElevatorModel.StateListener listener = mock(ElevatorModel.StateListener.class);
        model.addListener(listener);

        model.update(state(1, 0));
        model.update(state(1, 0));

        verify(listener, times(1)).stateChanged(any(), any());
    }

    @Test
    void removedListenerIsNotNotified() {
        ElevatorModel model = new ElevatorModel();
        ElevatorModel.StateListener listener = mock(ElevatorModel.StateListener.class);
        model.addListener(listener);
        model.removeListener(listener);

        model.update(state(1, 0));

        verifyNoInteractions(listener);
    }
}
