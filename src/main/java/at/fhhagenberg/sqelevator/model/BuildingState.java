package at.fhhagenberg.sqelevator.model;

import java.util.List;
import java.util.Objects;

/**
 * Immutable snapshot of the whole elevator system at one clock tick.
 *
 * @param clockTick clock tick of the elevator system at which this snapshot was taken
 * @param config    static building configuration
 * @param floors    floor states, indexed by floor number
 * @param elevators elevator states, indexed by elevator number
 */
public record BuildingState(
        long clockTick,
        BuildingConfig config,
        List<FloorState> floors,
        List<ElevatorState> elevators) {

    public BuildingState {
        Objects.requireNonNull(config, "config");
        floors = List.copyOf(floors);
        elevators = List.copyOf(elevators);
        if (floors.size() != config.floorCount()) {
            throw new IllegalArgumentException(
                    "Expected " + config.floorCount() + " floors, got " + floors.size());
        }
        if (elevators.size() != config.elevatorCount()) {
            throw new IllegalArgumentException(
                    "Expected " + config.elevatorCount() + " elevators, got " + elevators.size());
        }
        for (int i = 0; i < floors.size(); i++) {
            if (floors.get(i).floorNumber() != i) {
                throw new IllegalArgumentException("Floor at index " + i + " has number " + floors.get(i).floorNumber());
            }
        }
        for (int i = 0; i < elevators.size(); i++) {
            if (elevators.get(i).elevatorNumber() != i) {
                throw new IllegalArgumentException("Elevator at index " + i + " has number " + elevators.get(i).elevatorNumber());
            }
        }
    }

    /** @return the state of the given floor */
    public FloorState floor(int floorNumber) {
        return floors.get(floorNumber);
    }

    /** @return the state of the given elevator */
    public ElevatorState elevator(int elevatorNumber) {
        return elevators.get(elevatorNumber);
    }
}
