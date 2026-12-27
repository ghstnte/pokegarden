package dev.ghstnte.pokegarden.garden;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

public final class GardenManager extends SavedData {
    private static final Factory<GardenManager> FACTORY = new Factory<>(
            GardenManager::new, GardenManager::load, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private GardenState garden;

    private GardenManager() {
    }

    public static GardenManager get(MinecraftServer server) {
        // Always use the same storage, even if the garden is in another dimension.
        return get(server.overworld().getDataStorage());
    }

    static GardenManager get(DimensionDataStorage storage) {
        return storage.computeIfAbsent(FACTORY, "pokegarden");
    }

    /** Returns null until a player defines the shared garden. */
    public GardenState garden() {
        return garden;
    }

    public void define(ResourceKey<Level> dimension, BlockPos center) {
        if (garden == null) {
            garden = new GardenState("pokegarden:shared", dimension, center, GardenBounds.DEFAULT, 1);
        } else {
            garden = new GardenState(garden.id(), dimension, center, GardenBounds.DEFAULT, garden.rank());
        }
        setDirty();
    }

    public void setRank(int rank) {
        if (garden == null) {
            throw new IllegalStateException("No garden defined");
        }
        garden = garden.withRank(rank);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (garden != null) {
            tag.putString("Id", garden.id());
            tag.putString("Dimension", garden.dimension().location().toString());
            tag.putLong("Center", garden.center().asLong());
            tag.putInt("Radius", garden.bounds().radius());
            tag.putInt("VerticalRange", garden.bounds().verticalRange());
            tag.putInt("Rank", garden.rank());
        }
        return tag;
    }

    private static GardenManager load(CompoundTag tag, HolderLookup.Provider registries) {
        GardenManager manager = new GardenManager();
        if (tag.contains("Id")) {
            ResourceKey<Level> dimension = ResourceKey.create(
                    Registries.DIMENSION, ResourceLocation.parse(tag.getString("Dimension")));
            GardenBounds bounds = new GardenBounds(tag.getInt("Radius"), tag.getInt("VerticalRange"));
            manager.garden = new GardenState(tag.getString("Id"), dimension,
                    BlockPos.of(tag.getLong("Center")), bounds, tag.getInt("Rank"));
        }
        return manager;
    }
}
