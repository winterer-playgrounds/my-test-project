package at.fhhagenberg.sqelevator.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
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
        List<BuildingState[]> events = new ArrayList<>();
        model.addListener((o, n) -> events.add(new BuildingState[] { o, n }));

        BuildingState s1 = state(1, 0);
        BuildingState s2 = state(2, 1);
        model.update(s1);
        model.update(s2);

        assertEquals(2, events.size());
        assertNull(events.get(0)[0]);
        assertSame(s1, events.get(0)[1]);
        assertSame(s1, events.get(1)[0]);
        assertSame(s2, events.get(1)[1]);
        assertSame(s2, model.currentState().orElseThrow());
    }

    @Test
    void modelDoesNotNotifyForEqualState() {
        ElevatorModel model = new ElevatorModel();
        int[] count = { 0 };
        model.addListener((o, n) -> count[0]++);
        model.update(state(1, 0));
        model.update(state(1, 0));
        assertEquals(1, count[0]);
    }

    @Test
    void removedListenerIsNotNotified() {
        ElevatorModel model = new ElevatorModel();
        int[] count = { 0 };
        ElevatorModel.StateListener l = (o, n) -> count[0]++;
        model.addListener(l);
        model.removeListener(l);
        model.update(state(1, 0));
        assertEquals(0, count[0]);
    }
}
