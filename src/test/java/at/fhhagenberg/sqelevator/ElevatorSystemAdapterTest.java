package at.fhhagenberg.sqelevator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.rmi.RemoteException;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import at.fhhagenberg.sqelevator.model.BuildingConfig;
import at.fhhagenberg.sqelevator.model.BuildingState;
import at.fhhagenberg.sqelevator.model.Direction;
import at.fhhagenberg.sqelevator.model.DoorStatus;
import at.fhhagenberg.sqelevator.model.ElevatorState;

@ExtendWith(MockitoExtension.class)
class ElevatorSystemAdapterTest {

    private static final int FLOORS = 4;
    private static final int ELEVATORS = 2;

    @Mock
    private IElevator elevator;

    private ElevatorSystemAdapter adapter;

    /**
     * Stubs a valid building with 4 floors and 2 elevators. Mockito's default return values (0/false)
     * are fine for most getters, but 0 is not a valid door status, so that one needs a baseline.
     * The stubs are lenient because not every test reads every value.
     */
    @BeforeEach
    void setUp() throws RemoteException {
        lenient().when(elevator.getFloorNum()).thenReturn(FLOORS);
        lenient().when(elevator.getFloorHeight()).thenReturn(10);
        lenient().when(elevator.getElevatorNum()).thenReturn(ELEVATORS);
        lenient().when(elevator.getElevatorCapacity(anyInt())).thenReturn(8);
        lenient().when(elevator.getClockTick()).thenReturn(100L);
        lenient().when(elevator.getCommittedDirection(anyInt())).thenReturn(IElevator.ELEVATOR_DIRECTION_UNCOMMITTED);
        lenient().when(elevator.getElevatorDoorStatus(anyInt())).thenReturn(IElevator.ELEVATOR_DOORS_CLOSED);
        lenient().when(elevator.getServicesFloors(anyInt(), anyInt())).thenReturn(true);

        adapter = new ElevatorSystemAdapter(elevator, 3);
    }

    @Test
    void configIsReadFromRemoteSystem() throws RemoteException {
        when(elevator.getFloorHeight()).thenReturn(12);
        assertEquals(new BuildingConfig(FLOORS, 12, ELEVATORS), adapter.config());
    }

    @Test
    void configIsReadOnlyOnce() throws RemoteException {
        BuildingConfig first = adapter.config();
        adapter.poll();
        adapter.poll();
        assertSame(first, adapter.config());
        verify(elevator, times(1)).getFloorNum();
        verify(elevator, times(1)).getFloorHeight();
        verify(elevator, times(1)).getElevatorNum();
        verify(elevator, times(1)).getElevatorCapacity(0);
        verify(elevator, times(1)).getElevatorCapacity(1);
    }

    @Test
    void pollMapsAllValues() throws RemoteException {
        when(elevator.getClockTick()).thenReturn(4711L);
        // The adapter reads every floor/elevator, but only selected indices are stubbed here; the
        // others intentionally fall back to defaults. Strict stubs would report those calls as
        // argument mismatches, hence lenient().
        lenient().when(elevator.getFloorButtonUp(1)).thenReturn(true);
        lenient().when(elevator.getFloorButtonDown(3)).thenReturn(true);
        lenient().when(elevator.getElevatorCapacity(1)).thenReturn(12);
        lenient().when(elevator.getCommittedDirection(1)).thenReturn(IElevator.ELEVATOR_DIRECTION_DOWN);
        lenient().when(elevator.getElevatorDoorStatus(1)).thenReturn(IElevator.ELEVATOR_DOORS_OPENING);
        lenient().when(elevator.getElevatorFloor(1)).thenReturn(2);
        lenient().when(elevator.getElevatorPosition(1)).thenReturn(21);
        lenient().when(elevator.getElevatorSpeed(1)).thenReturn(-3);
        lenient().when(elevator.getElevatorAccel(1)).thenReturn(-1);
        lenient().when(elevator.getElevatorWeight(1)).thenReturn(350);
        lenient().when(elevator.getTarget(1)).thenReturn(0);
        lenient().when(elevator.getElevatorButton(1, 0)).thenReturn(true);
        lenient().when(elevator.getElevatorButton(1, 3)).thenReturn(true);
        lenient().when(elevator.getServicesFloors(1, 2)).thenReturn(false);

        BuildingState state = adapter.poll();

        assertEquals(4711, state.clockTick());
        assertEquals(FLOORS, state.floors().size());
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
    void pollRetriesWhenClockTickChanges() throws RemoteException {
        // attempt 1: before=1, after=2 -> inconsistent; attempt 2: before=2, after=2 -> ok
        when(elevator.getClockTick()).thenReturn(1L, 2L, 2L, 2L);

        BuildingState state = adapter.poll();

        assertEquals(2, state.clockTick());
        verify(elevator, times(4)).getClockTick();
        verify(elevator, times(2)).getElevatorSpeed(0);
    }

    @Test
    void pollFailsWhenNoConsistentSnapshotWithinAttempts() throws RemoteException {
        when(elevator.getClockTick()).thenReturn(1L, 2L, 3L, 4L, 5L, 6L);

        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::poll);

        assertTrue(ex.getMessage().contains("3 attempts"));
        verify(elevator, times(6)).getClockTick();
    }

    @Test
    void remoteExceptionDuringPollIsWrapped() throws RemoteException {
        RemoteException cause = new RemoteException("connection lost");
        when(elevator.getElevatorSpeed(0)).thenThrow(cause);

        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::poll);

        assertSame(cause, ex.getCause());
    }

    @Test
    void remoteExceptionDuringConfigIsWrapped() throws RemoteException {
        when(elevator.getFloorNum()).thenThrow(new RemoteException("unreachable"));

        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::config);

        assertInstanceOf(RemoteException.class, ex.getCause());
    }

    @Test
    void remoteExceptionDuringCommandIsWrapped() throws RemoteException {
        doThrow(new RemoteException("unreachable")).when(elevator).setTarget(1, 3);

        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, () -> adapter.setTarget(1, 3));

        assertInstanceOf(RemoteException.class, ex.getCause());
    }

    @Test
    void unknownEnumCodeIsReportedAsSystemException() throws RemoteException {
        when(elevator.getElevatorDoorStatus(0)).thenReturn(99);

        ElevatorSystemException ex = assertThrows(ElevatorSystemException.class, adapter::poll);

        assertInstanceOf(IllegalArgumentException.class, ex.getCause());
    }

    @Test
    void setTargetIsForwarded() throws RemoteException {
        adapter.setTarget(1, 3);
        verify(elevator).setTarget(1, 3);
    }

    @Test
    void setCommittedDirectionIsForwardedAsCode() throws RemoteException {
        adapter.setCommittedDirection(0, Direction.UP);
        verify(elevator).setCommittedDirection(0, IElevator.ELEVATOR_DIRECTION_UP);
    }

    @Test
    void setServicesFloorIsForwarded() throws RemoteException {
        adapter.setServicesFloor(1, 2, false);
        adapter.setServicesFloor(1, 2, true);
        verify(elevator).setServicesFloors(1, 2, false);
        verify(elevator).setServicesFloors(1, 2, true);
    }

    @Test
    void groundFloorServiceCannotBeDisabled() throws RemoteException {
        assertThrows(IllegalArgumentException.class, () -> adapter.setServicesFloor(0, 0, false));
        verify(elevator, never()).setServicesFloors(anyInt(), anyInt(), anyBoolean());
    }

    @Test
    void commandsRejectInvalidElevatorOrFloor() throws RemoteException {
        assertThrows(IllegalArgumentException.class, () -> adapter.setTarget(2, 0));
        assertThrows(IllegalArgumentException.class, () -> adapter.setTarget(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> adapter.setTarget(0, 4));
        assertThrows(IllegalArgumentException.class, () -> adapter.setCommittedDirection(5, Direction.UP));
        assertThrows(IllegalArgumentException.class, () -> adapter.setServicesFloor(0, -1, true));

        verify(elevator, never()).setTarget(anyInt(), anyInt());
        verify(elevator, never()).setCommittedDirection(anyInt(), anyInt());
        verify(elevator, never()).setServicesFloors(anyInt(), anyInt(), anyBoolean());
    }

    @Test
    void invalidMaxPollAttemptsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ElevatorSystemAdapter(elevator, 0));
        verifyNoInteractions(elevator);
    }
}
