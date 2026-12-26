package dev.ghstnte.pokegarden.garden;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public record GardenState(String id, ResourceKey<Level> dimension, BlockPos center,
                          GardenBounds bounds, int rank) {
    public GardenState {
        center = center.immutable();
        if (rank < 0) {
            throw new IllegalArgumentException("Garden rank cannot be negative");
        }
    }

    public GardenState withRank(int newRank) {
        return new GardenState(id, dimension, center, bounds, newRank);
    }
}
