package dev.ghstnte.pokegarden.garden;

public record GardenBounds(int radius, int verticalRange) {
    public static final GardenBounds DEFAULT = new GardenBounds(16, 16);

    public GardenBounds {
        if (radius < 0 || verticalRange < 0) {
            throw new IllegalArgumentException("Garden distances cannot be negative");
        }
    }

    // Distances from the center, in blocks. Include the sides, floor and ceiling.
    public boolean containsOffset(int dx, int dy, int dz) {
        return dy >= -verticalRange && dy <= verticalRange
                && (long) dx * dx + (long) dz * dz <= (long) radius * radius;
    }
}
