package dev.ghstnte.pokegarden.garden;

import dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator;
import dev.ghstnte.pokegarden.pokemon.LifecycleState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class GardenManager extends SavedData {
    private static final Factory<GardenManager> FACTORY = new Factory<>(
            GardenManager::new, GardenManager::load, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private static final int FORMAT = 1;
    private GardenState garden;
    private LifecycleCoordinator lifecycle = new LifecycleCoordinator(this::setDirty);
    private CompoundTag pokemon = new CompoundTag();

    public LifecycleCoordinator lifecycle() {
        return lifecycle;
    }

    public CompoundTag pokemon() {
        return pokemon.copy();
    }

    public void rememberPokemon(CompoundTag data) {
        pokemon = data.copy();
        setDirty();
    }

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
            if (!garden.dimension().equals(dimension) || !garden.center().equals(center)) {
                lifecycle.updateClaim(Set.of());
            }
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
        tag.putInt("GardenVersion", FORMAT);
        if (garden != null) {
            tag.putString("Id", garden.id());
            tag.putString("Dimension", garden.dimension().location().toString());
            tag.putLong("Center", garden.center().asLong());
            tag.putInt("Radius", garden.bounds().radius());
            tag.putInt("VerticalRange", garden.bounds().verticalRange());
            tag.putInt("Rank", garden.rank());
        }
        var actor = lifecycle.progress();
        if (actor.state() != LifecycleState.ABSENT) {
            tag.putString("Species", actor.species());
            tag.putUUID("Actor", actor.actorId());
            tag.putString("State", actor.state().name());
            tag.put("Pokemon", pokemon.copy());
            if (actor.visitId() != null) {
                tag.putUUID("Visit", actor.visitId());
                ListTag meals = new ListTag();
                for (UUID event : actor.meals()) {
                    meals.add(NbtUtils.createUUID(event));
                }
                tag.put("Meals", meals);
            }
            if (actor.branch() != null) {
                tag.putLong("Branch", actor.branch().asLong());
            }
        }
        return tag;
    }

    private static GardenManager load(CompoundTag tag, HolderLookup.Provider registries) {
        int version = tag.getInt("GardenVersion"); // Phase 2 files have no version and read as zero.
        if (version > FORMAT) {
            throw new IllegalArgumentException("Unsupported garden version " + version);
        }
        GardenManager manager = new GardenManager();
        if (tag.contains("Id")) {
            ResourceKey<Level> dimension = ResourceKey.create(
                    Registries.DIMENSION, ResourceLocation.parse(tag.getString("Dimension")));
            GardenBounds bounds = new GardenBounds(tag.getInt("Radius"), tag.getInt("VerticalRange"));
            manager.garden = new GardenState(tag.getString("Id"), dimension,
                    BlockPos.of(tag.getLong("Center")), bounds, tag.getInt("Rank"));
        }
        if (version == 1 && tag.hasUUID("Actor")) {
            Set<UUID> ids = new HashSet<>();
            for (Tag event : tag.getList("Meals", Tag.TAG_INT_ARRAY)) {
                ids.add(NbtUtils.loadUUID(event));
            }
            var saved = new LifecycleCoordinator.Progress(tag.getString("Species"), tag.getUUID("Actor"),
                    LifecycleState.valueOf(tag.getString("State")), tag.hasUUID("Visit") ? tag.getUUID("Visit") : null,
                    ids, tag.contains("Branch") ? BlockPos.of(tag.getLong("Branch")) : null);
            manager.lifecycle = new LifecycleCoordinator(manager::setDirty, saved);
            manager.pokemon = tag.getCompound("Pokemon");
        }
        return manager;
    }
}
