package dev.ghstnte.pokegarden.garden;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GardenScannerTest {
    @Test
    void connectedLogsMakeOneTreeWithTwoShelteredBranches() {
        Set<BlockPos> logs = Set.of(new BlockPos(0, 0, 0), new BlockPos(0, 1, 0),
                new BlockPos(1, 1, 0), new BlockPos(1, 0, 0));
        Set<BlockPos> leaves = Set.of(new BlockPos(0, 2, 0), new BlockPos(1, 2, 0));

        assertEquals(new GardenScanner.Result(6, 1, Set.of(new BlockPos(0, 1, 0), new BlockPos(1, 1, 0)), true),
                GardenScanner.summarize(6, logs, leaves, true));
    }

    @Test
    void oneSideLeafQualifiesTheWholeTrunkButProvidesNoShelter() {
        Set<BlockPos> logs = Set.of(new BlockPos(0, 0, 0), new BlockPos(0, 1, 0),
                new BlockPos(0, 2, 0));
        Set<BlockPos> leaves = Set.of(new BlockPos(-1, 2, 0));

        assertEquals(new GardenScanner.Result(0, 1, Set.of(), true),
                GardenScanner.summarize(0, logs, leaves, true));
    }

    @Test
    void diagonalLogsStaySeparateAndDiagonalLeavesDoNotQualify() {
        Set<BlockPos> logs = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 1),
                new BlockPos(4, 0, 0));
        Set<BlockPos> leaves = Set.of(new BlockPos(1, 0, 0), new BlockPos(5, 1, 0));

        assertEquals(new GardenScanner.Result(2, 2, Set.of(), false),
                GardenScanner.summarize(2, logs, leaves, false));
    }
}
