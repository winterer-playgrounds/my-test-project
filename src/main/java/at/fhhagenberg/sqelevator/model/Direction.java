package at.fhhagenberg.sqelevator.model;

import at.fhhagenberg.sqelevator.IElevator;

/**
 * Committed direction of an elevator. Wraps the integer constants of {@link IElevator}.
 */
public enum Direction {
    UP(IElevator.ELEVATOR_DIRECTION_UP),
    DOWN(IElevator.ELEVATOR_DIRECTION_DOWN),
    UNCOMMITTED(IElevator.ELEVATOR_DIRECTION_UNCOMMITTED);

    private final int code;

    Direction(int code) {
        this.code = code;
    }

    /** @return the integer code used by {@link IElevator} */
    public int code() {
        return code;
    }

    /**
     * Maps an {@link IElevator} direction code to the corresponding enum value.
     *
     * @throws IllegalArgumentException if the code is unknown
     */
    public static Direction fromCode(int code) {
        for (Direction d : values()) {
            if (d.code == code) {
                return d;
            }
        }
        throw new IllegalArgumentException("Unknown direction code: " + code);
    }
}
