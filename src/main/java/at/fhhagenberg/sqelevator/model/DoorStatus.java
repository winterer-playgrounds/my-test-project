package at.fhhagenberg.sqelevator.model;

import at.fhhagenberg.sqelevator.IElevator;

/**
 * Door status of an elevator. Wraps the integer constants of {@link IElevator}.
 *
 * <p>Note: the Javadoc of {@link IElevator#getElevatorDoorStatus(int)} only mentions
 * open (1) and closed (2), but the interface also defines opening (3) and closing (4),
 * so all four are supported here.
 */
public enum DoorStatus {
    OPEN(IElevator.ELEVATOR_DOORS_OPEN),
    CLOSED(IElevator.ELEVATOR_DOORS_CLOSED),
    OPENING(IElevator.ELEVATOR_DOORS_OPENING),
    CLOSING(IElevator.ELEVATOR_DOORS_CLOSING);

    private final int code;

    DoorStatus(int code) {
        this.code = code;
    }

    /** @return the integer code used by {@link IElevator} */
    public int code() {
        return code;
    }

    /**
     * Maps an {@link IElevator} door status code to the corresponding enum value.
     *
     * @throws IllegalArgumentException if the code is unknown
     */
    public static DoorStatus fromCode(int code) {
        for (DoorStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("Unknown door status code: " + code);
    }
}
