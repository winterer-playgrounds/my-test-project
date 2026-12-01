package at.fhhagenberg.sqelevator.model;

import java.util.Objects;
import java.util.Set;

/**
 * State of a single elevator at one moment in time. Units follow the remote API (imperial).
 *
 * @param elevatorNumber     elevator number (0-based)
 * @param capacity           maximum number of passengers
 * @param committedDirection committed direction as set by the controller
 * @param doorStatus         current door status
 * @param currentFloor       floor closest to the elevator's current position
 * @param positionFt         position in feet above the ground floor
 * @param speedFtPerSec      current speed in ft/s; positive = up, negative = down
 * @param accelFtPerSec2     current acceleration in ft/s²; positive = accelerating, negative = decelerating
 * @param payloadLbs         weight of the passengers on board in lbs
 * @param targetFloor        current target floor
 * @param pressedButtons     floors whose button inside the elevator is pressed
 * @param servicedFloors     floors this elevator services
 */
public record ElevatorState(
        int elevatorNumber,
        int capacity,
        Direction committedDirection,
        DoorStatus doorStatus,
        int currentFloor,
        int positionFt,
        int speedFtPerSec,
        int accelFtPerSec2,
        int payloadLbs,
        int targetFloor,
        Set<Integer> pressedButtons,
        Set<Integer> servicedFloors) {

    public ElevatorState {
        if (elevatorNumber < 0) {
            throw new IllegalArgumentException("elevatorNumber must be >= 0, was " + elevatorNumber);
        }
        Objects.requireNonNull(committedDirection, "committedDirection");
        Objects.requireNonNull(doorStatus, "doorStatus");
        pressedButtons = Set.copyOf(pressedButtons);
        servicedFloors = Set.copyOf(servicedFloors);
    }

    /** @return true if the elevator is currently moving */
    public boolean isMoving() {
        return speedFtPerSec != 0;
    }

    /** @return true if the button for {@code floor} inside the elevator is pressed */
    public boolean isButtonPressed(int floor) {
        return pressedButtons.contains(floor);
    }

    /** @return true if this elevator services {@code floor} */
    public boolean servicesFloor(int floor) {
        return servicedFloors.contains(floor);
    }
}
