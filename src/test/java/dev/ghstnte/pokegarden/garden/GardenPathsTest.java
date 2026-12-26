package dev.ghstnte.pokegarden.garden;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GardenPathsTest {
    private final BlockPos center = new BlockPos(0, 70, 0);
    private final BlockPos edge = center.offset(-3, 0, 0);

    @Test
    void disconnectedOrDiagonalGroundDoesNotReachTheLure() {
        BlockPos entry = edge.offset(1, 0, 0);
        BlockPos corner = entry.offset(0, 0, 1);
        var paths = GardenPaths.find(center, 3, Set.of(edge, entry, corner, center, center.offset(-1, 0, 2)));
        assertEquals(edge, paths.edge());
        assertEquals(entry, paths.entrance());
        assertEquals(Set.of(edge, entry, corner), paths.reachable());
    }

    @Test
    void anIsolatedRimAllowsAppearanceButNoEntry() {
        var paths = GardenPaths.find(center, 3, Set.of(edge, center));
        assertEquals(edge, paths.edge());
        assertNull(paths.entrance());
        assertTrue(paths.reachable().isEmpty());
        assertNull(GardenPaths.find(center, 3, Set.of(center)).edge());
    }
}
