package at.fhhagenberg.sqelevator;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import at.fhhagenberg.sqelevator.model.BuildingConfig;
import at.fhhagenberg.sqelevator.model.BuildingState;
import at.fhhagenberg.sqelevator.model.Direction;
import at.fhhagenberg.sqelevator.model.DoorStatus;
import at.fhhagenberg.sqelevator.model.ElevatorState;
import at.fhhagenberg.sqelevator.model.FloorState;

/**
 * Translates between the low-level {@link IElevator} RMI interface and the immutable data model.
 *
 * <p>This is the only class that talks to {@link IElevator} directly. {@link RemoteException}s
 * are wrapped into {@link ElevatorSystemException}.
 *
 * <p>Static data (floor count, floor height, elevator count, elevator capacities) is read once
 * on first use and cached.
 */
public class ElevatorSystemAdapter {

    /** Default number of attempts to obtain a consistent snapshot. */
    public static final int DEFAULT_MAX_POLL_ATTEMPTS = 5;

    @FunctionalInterface
    private interface RemoteCall<T> {
        T call() throws RemoteException;
    }

    @FunctionalInterface
    private interface RemoteAction {
        void run() throws RemoteException;
    }

    private final IElevator elevator;
    private final int maxPollAttempts;

    private BuildingConfig config;
    private int[] capacities;

    public ElevatorSystemAdapter(IElevator elevator) {
        this(elevator, DEFAULT_MAX_POLL_ATTEMPTS);
    }

    /**
     * @param elevator        the remote elevator system
     * @param maxPollAttempts how often {@link #poll()} retries when the clock tick changes while reading
     */
    public ElevatorSystemAdapter(IElevator elevator, int maxPollAttempts) {
        this.elevator = Objects.requireNonNull(elevator, "elevator");
        if (maxPollAttempts < 1) {
            throw new IllegalArgumentException("maxPollAttempts must be >= 1, was " + maxPollAttempts);
        }
        this.maxPollAttempts = maxPollAttempts;
    }

    /** @return the static building configuration (read from the remote system on first call) */
    public synchronized BuildingConfig config() {
        if (config == null) {
            BuildingConfig c = remote(() -> new BuildingConfig(
                    elevator.getFloorNum(), elevator.getFloorHeight(), elevator.getElevatorNum()));
            int[] caps = new int[c.elevatorCount()];
            for (int e = 0; e < caps.length; e++) {
                final int idx = e;
                caps[e] = remote(() -> elevator.getElevatorCapacity(idx));
            }
            capacities = caps;
            config = c;
        }
        return config;
    }

    /**
     * Reads the complete state of the elevator system.
     *
     * <p>Reading requires many remote calls, during which the simulation may advance. The clock tick
     * is read before and after; if it changed, the snapshot is discarded and reading is retried.
     *
     * @throws ElevatorSystemException if a remote call fails or no consistent snapshot could be read
     *                                 within the configured number of attempts
     */
    public BuildingState poll() {
        BuildingConfig cfg = config();
        for (int attempt = 0; attempt < maxPollAttempts; attempt++) {
            long tickBefore = remote(elevator::getClockTick);
            List<FloorState> floors = readFloors(cfg);
            List<ElevatorState> elevators = readElevators(cfg);
            long tickAfter = remote(elevator::getClockTick);
            if (tickBefore == tickAfter) {
                return new BuildingState(tickBefore, cfg, floors, elevators);
            }
        }
        throw new ElevatorSystemException(
                "Could not read a consistent snapshot within " + maxPollAttempts + " attempts");
    }

    /** Sets the target floor of an elevator. */
    public void setTarget(int elevatorNumber, int floor) {
        BuildingConfig cfg = config();
        checkElevator(cfg, elevatorNumber);
        checkFloor(cfg, floor);
        remote(() -> elevator.setTarget(elevatorNumber, floor));
    }

    /** Sets the committed direction of an elevator. */
    public void setCommittedDirection(int elevatorNumber, Direction direction) {
        Objects.requireNonNull(direction, "direction");
        checkElevator(config(), elevatorNumber);
        remote(() -> elevator.setCommittedDirection(elevatorNumber, direction.code()));
    }

    /**
     * Sets whether an elevator services a floor.
     *
     * @throws IllegalArgumentException if trying to disable service of the ground floor,
     *                                  which every elevator must service
     */
    public void setServicesFloor(int elevatorNumber, int floor, boolean service) {
        BuildingConfig cfg = config();
        checkElevator(cfg, elevatorNumber);
        checkFloor(cfg, floor);
        if (floor == 0 && !service) {
            throw new IllegalArgumentException("Every elevator must service the ground floor");
        }
        remote(() -> elevator.setServicesFloors(elevatorNumber, floor, service));
    }

    private List<FloorState> readFloors(BuildingConfig cfg) {
        List<FloorState> floors = new ArrayList<>(cfg.floorCount());
        for (int f = 0; f < cfg.floorCount(); f++) {
            final int floor = f;
            floors.add(new FloorState(floor,
                    remote(() -> elevator.getFloorButtonUp(floor)),
                    remote(() -> elevator.getFloorButtonDown(floor))));
        }
        return floors;
    }

    private List<ElevatorState> readElevators(BuildingConfig cfg) {
        List<ElevatorState> elevators = new ArrayList<>(cfg.elevatorCount());
        for (int e = 0; e < cfg.elevatorCount(); e++) {
            elevators.add(readElevator(cfg, e));
        }
        return elevators;
    }

    private ElevatorState readElevator(BuildingConfig cfg, int e) {
        Set<Integer> pressed = new HashSet<>();
        Set<Integer> serviced = new HashSet<>();
        for (int f = 0; f < cfg.floorCount(); f++) {
            final int floor = f;
            if (remote(() -> elevator.getElevatorButton(e, floor))) {
                pressed.add(floor);
            }
            if (remote(() -> elevator.getServicesFloors(e, floor))) {
                serviced.add(floor);
            }
        }
        return new ElevatorState(
                e,
                capacities[e],
                remoteEnum(() -> Direction.fromCode(elevator.getCommittedDirection(e))),
                remoteEnum(() -> DoorStatus.fromCode(elevator.getElevatorDoorStatus(e))),
                remote(() -> elevator.getElevatorFloor(e)),
                remote(() -> elevator.getElevatorPosition(e)),
                remote(() -> elevator.getElevatorSpeed(e)),
                remote(() -> elevator.getElevatorAccel(e)),
                remote(() -> elevator.getElevatorWeight(e)),
                remote(() -> elevator.getTarget(e)),
                pressed,
                serviced);
    }

    private static void checkElevator(BuildingConfig cfg, int elevatorNumber) {
        if (!cfg.isValidElevator(elevatorNumber)) {
            throw new IllegalArgumentException("Invalid elevator number: " + elevatorNumber);
        }
    }

    private static void checkFloor(BuildingConfig cfg, int floor) {
        if (!cfg.isValidFloor(floor)) {
            throw new IllegalArgumentException("Invalid floor number: " + floor);
        }
    }

    private static <T> T remote(RemoteCall<T> call) {
        try {
            return call.call();
        } catch (RemoteException ex) {
            throw new ElevatorSystemException("Remote call to elevator system failed", ex);
        }
    }

    private static void remote(RemoteAction action) {
        try {
            action.run();
        } catch (RemoteException ex) {
            throw new ElevatorSystemException("Remote call to elevator system failed", ex);
        }
    }

    /** Like {@link #remote(RemoteCall)}, but also maps unknown enum codes to {@link ElevatorSystemException}. */
    private static <T> T remoteEnum(RemoteCall<T> call) {
        try {
            return remote(call);
        } catch (IllegalArgumentException ex) {
            throw new ElevatorSystemException("Elevator system returned an invalid value", ex);
        }
    }
}
