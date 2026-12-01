package at.fhhagenberg.sqelevator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.rmi.RemoteException;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import at.fhhagenberg.sqelevator.model.BuildingConfig;
import at.fhhagenberg.sqelevator.model.BuildingState;
import at.fhhagenberg.sqelevator.model.Direction;
import at.fhhagenberg.sqelevator.model.DoorStatus;
import at.fhhagenberg.sqelevator.model.ElevatorState;

class ElevatorSystemAdapterTest {

    private FakeElevator fake;
    private ElevatorSystemAdapter adapter;

    @BeforeEach
    void setUp() {
        fake = new FakeElevator(4, 2);
        adapter = new ElevatorSystemAdapter(fake, 3);
    }

    @Test
    void configIsReadFromRemoteSystem() {
        fake.floorHeight = 12;
        BuildingConfig cfg = adapter.config();
        assertEquals(new BuildingConfig(4, 12, 2), cfg);
    }

    @Test
    void configIsReadOnlyOnce() {
        BuildingConfig first = adapter.config();
        adapter.poll();
        adapter.poll();
        assertSame(first, adapter.config());
        assertEquals(1, fake.configReads);
    }

    @Test
    void pollMapsAllValues() {
        fake.clockTick = 4711;
        fake.floorUp[1] = true;
        fake.floorDown[3] = true;
        fake.capacity[1] = 12;
        fake.direction[1] = IElevator.ELEVATOR_DIRECTION_DOWN;
        fake.doorStatus[1] = IElevator.ELEVATOR_DOORS_OPENING;
        fake.floor[1] = 2;
        fake.position[1] = 21;
        fake.speed[1] = -3;
        fake.accel[1] = -1;
        fake.weight[1] = 350;
        fake.target[1] = 0;
        fake.buttons[1][0] = true;
        fake.buttons[1][3] = true;
        fake.services[1][2] = false;

        BuildingState state = adapter.poll();

        assertEquals(4711, state.clockTick());
        assertEquals(4, state.floors().size());
        assertTrue(state.floor(1).upRequested());
        assertFalse(state.floor(1).downRequested());
        assertTrue(state.floor(3).downRequested());
        assertFalse(state.floor(0).hasRequest());

        ElevatorState e = state.elevator(1);
        assertEquals(new ElevatorState(1, 12, Direction.DOWN, DoorStatus.OPENING, 2, 21, -3, -1, 350, 0,
                Set.of(0, 3), Set.of(0, 1, 3)), e);
        assertTrue(e.isMoving());

        ElevatorState e0 = state.elevator(0);
        assertEquals(Direction.UNCOMMITTED, e0.committedDirection());
        assertEquals(DoorStatus.CLOSED, e0.doorStatus());
        assertFalse(e0.isMoving());
        assertEquals(Set.of(0, 1, 2, 3), e0.servicedFloors());
    }

    @Test
    void pollRetriesWhenClockTickChanges() {
        // attempt 1: before=1, after=2 -> inconsistent; attempt 2: before=2, after=2 -> ok
        fake.scriptedTicks.addAll(List.of(1L, 2L, 2L, 2L));
        BuildingState state = adapter.poll();
        assertEquals(2, state.clockTick());
    }

    @Test
    void pollFailsWhenNoConsistentSnapshotWithinAttempts() {
        fake.scriptedTicks.addAll(List.of(1L, 2L, 3L, 4L, 5L, 6L));
        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::poll);
        assertTrue(ex.getMessage().contains("3 attempts"));
    }

    @Test
    void remoteExceptionIsWrapped() {
        fake.failing = true;
        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::poll);
        assertInstanceOf(RemoteException.class, ex.getCause());
    }

    @Test
    void unknownEnumCodeIsReportedAsSystemException() {
        fake.doorStatus[0] = 99;
        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::poll);
        assertInstanceOf(IllegalArgumentException.class, ex.getCause());
    }

    @Test
    void setTargetIsForwarded() {
        adapter.setTarget(1, 3);
        assertEquals(3, fake.target[1]);
    }

    @Test
    void setCommittedDirectionIsForwardedAsCode() {
        adapter.setCommittedDirection(0, Direction.UP);
        assertEquals(IElevator.ELEVATOR_DIRECTION_UP, fake.direction[0]);
    }

    @Test
    void setServicesFloorIsForwarded() {
        adapter.setServicesFloor(1, 2, false);
        assertFalse(fake.services[1][2]);
        adapter.setServicesFloor(1, 2, true);
        assertTrue(fake.services[1][2]);
    }

    @Test
    void groundFloorServiceCannotBeDisabled() {
        assertThrows(IllegalArgumentException.class, () -> adapter.setServicesFloor(0, 0, false));
        assertTrue(fake.services[0][0]);
    }

    @Test
    void commandsRejectInvalidElevatorOrFloor() {
        assertThrows(IllegalArgumentException.class, () -> adapter.setTarget(2, 0));
        assertThrows(IllegalArgumentException.class, () -> adapter.setTarget(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> adapter.setTarget(0, 4));
        assertThrows(IllegalArgumentException.class, () -> adapter.setCommittedDirection(5, Direction.UP));
        assertThrows(IllegalArgumentException.class, () -> adapter.setServicesFloor(0, -1, true));
    }

    @Test
    void invalidMaxPollAttemptsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ElevatorSystemAdapter(fake, 0));
    }
}
