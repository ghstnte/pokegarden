package dev.ghstnte.pokegarden.garden;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class GardenManagerTest {
    private final ResourceKey<Level> overworld = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld"));
    private final BlockPos center = new BlockPos(-25, 70, 19);

    @TempDir
    Path directory;

    private DimensionDataStorage openStorage() {
        SharedConstants.tryDetectVersion();
        return new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(),
                HolderLookup.Provider.create(Stream.empty()));
    }

    @Test
    void rankCanBeZeroButNeverNegative() {
        GardenState initial = new GardenState("pokegarden:shared", overworld, center, GardenBounds.DEFAULT, 1);
        assertEquals(0, initial.withRank(0).rank());
        assertThrows(IllegalArgumentException.class, () -> initial.withRank(-1));
        assertEquals(1, initial.rank());
    }

    @Test
    void definingAgainMovesTheSameGardenAndKeepsRank() {
        GardenManager manager = GardenManager.get(openStorage());
        assertNull(manager.garden());
        assertThrows(IllegalStateException.class, () -> manager.setRank(2));
        manager.define(overworld, center);
        GardenState first = manager.garden();
        assertEquals(1, first.rank());
        assertEquals(new GardenBounds(16, 16), first.bounds());

        manager.setRank(5);
        ResourceKey<Level> nether = ResourceKey.create(
                Registries.DIMENSION, ResourceLocation.parse("minecraft:the_nether"));
        BlockPos moved = new BlockPos(4, 65, -7);
        manager.define(nether, moved);
        assertEquals(new GardenState(first.id(), nether, moved, first.bounds(), 5), manager.garden());
    }

    @Test
    void savesAndReloadsDefinitionAndLaterRankChange() {
        DimensionDataStorage storage = openStorage();
        GardenManager original = GardenManager.get(storage);
        original.define(overworld, center);
        assertTrue(original.isDirty());
        storage.save();

        DimensionDataStorage reopened = openStorage();
        GardenManager loaded = GardenManager.get(reopened);
        assertEquals(original.garden(), loaded.garden());
        assertFalse(loaded.isDirty());
        loaded.setRank(0);
        assertTrue(loaded.isDirty());
        reopened.save();

        assertEquals(original.garden().withRank(0), GardenManager.get(openStorage()).garden());
    }
}
