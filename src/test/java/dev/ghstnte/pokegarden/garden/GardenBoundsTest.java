package dev.ghstnte.pokegarden.garden;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GardenBoundsTest {
    private final GardenBounds bounds = GardenBounds.DEFAULT;

    @Test
    void includesTheCenterAndCircularRim() {
        assertTrue(bounds.containsOffset(0, 0, 0));
        assertTrue(bounds.containsOffset(-12, 0, 10));
        assertTrue(bounds.containsOffset(16, 0, 0));
        assertTrue(bounds.containsOffset(0, 0, -16));
        assertFalse(bounds.containsOffset(-17, 0, 0));
        assertFalse(bounds.containsOffset(16, 0, 1));
        assertFalse(bounds.containsOffset(16, 0, 16));
    }

    @Test
    void includesBothEndsOfTheVerticalRange() {
        assertTrue(bounds.containsOffset(16, -16, 0));
        assertTrue(bounds.containsOffset(0, 16, 16));
        assertFalse(bounds.containsOffset(0, 17, 0));
        assertFalse(bounds.containsOffset(0, -17, 0));
    }

    @Test
    void rejectsNegativeDistances() {
        assertThrows(IllegalArgumentException.class, () -> new GardenBounds(-1, 16));
        assertThrows(IllegalArgumentException.class, () -> new GardenBounds(16, -1));
    }
}
