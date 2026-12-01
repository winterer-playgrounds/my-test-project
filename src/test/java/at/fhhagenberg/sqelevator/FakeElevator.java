package at.fhhagenberg.sqelevator;

import java.rmi.RemoteException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * In-memory {@link IElevator} for tests. All fields are public so tests can set them directly.
 */
class FakeElevator implements IElevator {

    final int floorCount;
    final int elevatorCount;
    int floorHeight = 10;

    final boolean[] floorUp;
    final boolean[] floorDown;

    final int[] capacity;
    final int[] direction;
    final int[] doorStatus;
    final int[] floor;
    final int[] position;
    final int[] speed;
    final int[] accel;
    final int[] weight;
    final int[] target;
    final boolean[][] buttons;
    final boolean[][] services;

    long clockTick = 100;
    /** If non-empty, each call to {@link #getClockTick()} returns (and removes) the next value. */
    final Deque<Long> scriptedTicks = new ArrayDeque<>();
    /** If true, every remote call throws a {@link RemoteException}. */
    boolean failing;

    int configReads;

    FakeElevator(int floorCount, int elevatorCount) {
        this.floorCount = floorCount;
        this.elevatorCount = elevatorCount;
        floorUp = new boolean[floorCount];
        floorDown = new boolean[floorCount];
        capacity = new int[elevatorCount];
        Arrays.fill(capacity, 8);
        direction = new int[elevatorCount];
        Arrays.fill(direction, ELEVATOR_DIRECTION_UNCOMMITTED);
        doorStatus = new int[elevatorCount];
        Arrays.fill(doorStatus, ELEVATOR_DOORS_CLOSED);
        floor = new int[elevatorCount];
        position = new int[elevatorCount];
        speed = new int[elevatorCount];
        accel = new int[elevatorCount];
        weight = new int[elevatorCount];
        target = new int[elevatorCount];
        buttons = new boolean[elevatorCount][floorCount];
        services = new boolean[elevatorCount][floorCount];
        for (boolean[] s : services) {
            Arrays.fill(s, true);
        }
    }

    private void check() throws RemoteException {
        if (failing) {
            throw new RemoteException("simulated failure");
        }
    }

    @Override public int getCommittedDirection(int e) throws RemoteException { check(); return direction[e]; }
    @Override public int getElevatorAccel(int e) throws RemoteException { check(); return accel[e]; }
    @Override public boolean getElevatorButton(int e, int f) throws RemoteException { check(); return buttons[e][f]; }
    @Override public int getElevatorDoorStatus(int e) throws RemoteException { check(); return doorStatus[e]; }
    @Override public int getElevatorFloor(int e) throws RemoteException { check(); return floor[e]; }
    @Override public int getElevatorNum() throws RemoteException { check(); configReads++; return elevatorCount; }
    @Override public int getElevatorPosition(int e) throws RemoteException { check(); return position[e]; }
    @Override public int getElevatorSpeed(int e) throws RemoteException { check(); return speed[e]; }
    @Override public int getElevatorWeight(int e) throws RemoteException { check(); return weight[e]; }
    @Override public int getElevatorCapacity(int e) throws RemoteException { check(); return capacity[e]; }
    @Override public boolean getFloorButtonDown(int f) throws RemoteException { check(); return floorDown[f]; }
    @Override public boolean getFloorButtonUp(int f) throws RemoteException { check(); return floorUp[f]; }
    @Override public int getFloorHeight() throws RemoteException { check(); return floorHeight; }
    @Override public int getFloorNum() throws RemoteException { check(); return floorCount; }
    @Override public boolean getServicesFloors(int e, int f) throws RemoteException { check(); return services[e][f]; }
    @Override public int getTarget(int e) throws RemoteException { check(); return target[e]; }

    @Override public void setCommittedDirection(int e, int d) throws RemoteException { check(); direction[e] = d; }
    @Override public void setServicesFloors(int e, int f, boolean s) throws RemoteException { check(); services[e][f] = s; }
    @Override public void setTarget(int e, int t) throws RemoteException { check(); target[e] = t; }

    @Override
    public long getClockTick() throws RemoteException {
        check();
        return scriptedTicks.isEmpty() ? clockTick : scriptedTicks.poll();
    }
}
