package at.fhhagenberg.sqelevator.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FloorStateTest {

    @Test
    void storesComponents() {
        FloorState floor = new FloorState(3, true, false);

        assertEquals(3, floor.floorNumber());
        assertTrue(floor.upRequested());
        assertFalse(floor.downRequested());
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, Integer.MAX_VALUE })
    void acceptsNonNegativeFloorNumbers(int floorNumber) {
        assertDoesNotThrow(() -> new FloorState(floorNumber, false, false));
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, Integer.MIN_VALUE })
    void rejectsNegativeFloorNumbers(int floorNumber) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new FloorState(floorNumber, false, false));
        assertTrue(ex.getMessage().contains(String.valueOf(floorNumber)));
    }

    @ParameterizedTest(name = "up={0}, down={1} -> hasRequest={2}")
    @CsvSource({
            "false, false, false",
            "true,  false, true",
            "false, true,  true",
            "true,  true,  true"
    })
    void hasRequestIfAnyButtonIsActive(boolean up, boolean down, boolean expected) {
        assertEquals(expected, new FloorState(0, up, down).hasRequest());
    }

    @Test
    void equalityIsValueBased() {
        FloorState a = new FloorState(2, true, false);

        assertEquals(a, new FloorState(2, true, false));
        assertEquals(a.hashCode(), new FloorState(2, true, false).hashCode());
        assertNotEquals(a, new FloorState(1, true, false));
        assertNotEquals(a, new FloorState(2, false, false));
        assertNotEquals(a, new FloorState(2, true, true));
    }
}
