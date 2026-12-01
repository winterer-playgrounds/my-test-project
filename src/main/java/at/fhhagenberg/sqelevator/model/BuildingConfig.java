package at.fhhagenberg.sqelevator.model;

/**
 * Static configuration of the building. Read once when connecting to the elevator system.
 *
 * @param floorCount    number of floors including the ground floor (floors are numbered 0..floorCount-1)
 * @param floorHeightFt height of each floor in feet
 * @param elevatorCount number of elevators (numbered 0..elevatorCount-1)
 */
public record BuildingConfig(int floorCount, int floorHeightFt, int elevatorCount) {

    public BuildingConfig {
        if (floorCount < 1) {
            throw new IllegalArgumentException("floorCount must be >= 1, was " + floorCount);
        }
        if (floorHeightFt < 0) {
            throw new IllegalArgumentException("floorHeightFt must be >= 0, was " + floorHeightFt);
        }
        if (elevatorCount < 0) {
            throw new IllegalArgumentException("elevatorCount must be >= 0, was " + elevatorCount);
        }
    }

    /** @return true if {@code floor} is a valid floor number in this building */
    public boolean isValidFloor(int floor) {
        return floor >= 0 && floor < floorCount;
    }

    /** @return true if {@code elevator} is a valid elevator number in this building */
    public boolean isValidElevator(int elevator) {
        return elevator >= 0 && elevator < elevatorCount;
    }
}
