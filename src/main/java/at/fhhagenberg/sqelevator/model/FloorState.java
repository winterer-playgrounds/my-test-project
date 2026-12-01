package at.fhhagenberg.sqelevator.model;

/**
 * State of the call buttons on a single floor.
 *
 * @param floorNumber   floor number (0 = ground floor)
 * @param upRequested   whether the up button on this floor is active
 * @param downRequested whether the down button on this floor is active
 */
public record FloorState(int floorNumber, boolean upRequested, boolean downRequested) {

    public FloorState {
        if (floorNumber < 0) {
            throw new IllegalArgumentException("floorNumber must be >= 0, was " + floorNumber);
        }
    }

    /** @return true if any call button on this floor is active */
    public boolean hasRequest() {
        return upRequested || downRequested;
    }
}
