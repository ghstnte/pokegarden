package dev.ghstnte.pokegarden.garden;

import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.Requirement;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator;
import dev.ghstnte.pokegarden.pokemon.LifecycleState;
import dev.ghstnte.pokegarden.pokemon.VisitEvents;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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

    @Test
    void visitorDedupAndResidentClaimSurviveSeparateDiskReloads() {
        DimensionDataStorage storage = openStorage();
        GardenManager manager = GardenManager.get(storage);
        manager.define(overworld, center);
        var lifecycle = manager.lifecycle();
        var rank = new Requirement.Leaf(Requirement.Kind.GARDEN_RANK, 1);
        var meals = new Requirement.Leaf(Requirement.Kind.ITEM_CONSUMED_COUNT, 3);
        var rules = new SpeciesRules("species:example", rank, rank, meals);
        var garden = new GardenSnapshot(1, 6, 1, true, Optional.empty());
        lifecycle.advance(rules, garden, true);
        lifecycle.advance(rules, garden, true);
        lifecycle.updateClaim(Set.of(center));
        var actor = lifecycle.progress();
        var backup = new CompoundTag();
        backup.putUUID("Individual", actor.actorId());
        manager.rememberPokemon(backup);
        var first = meal(actor);
        lifecycle.events().publish(first);
        lifecycle.events().publish(meal(actor));
        storage.save();

        DimensionDataStorage reopened = openStorage();
        GardenManager loaded = GardenManager.get(reopened);
        var visitor = loaded.lifecycle();
        assertEquals(lifecycle.progress(), visitor.progress());
        assertEquals(backup, loaded.pokemon());
        visitor.events().publish(first);
        assertFalse(loaded.isDirty());
        assertEquals(2, visitor.progress().meals().size());
        visitor.events().publish(meal(actor));
        assertTrue(loaded.isDirty());
        var facts = new GardenSnapshot.VisitFacts(0, visitor.progress().meals().size(), true, true);
        visitor.advance(rules, new GardenSnapshot(1, 6, 1, true, Optional.of(facts)), true);
        reopened.save();
        var resident = GardenManager.get(openStorage()).lifecycle().progress();
        assertEquals(LifecycleState.RESIDENT, resident.state());
        assertEquals(visitor.progress(), resident);
        assertEquals(center, resident.branch());
    }

    private VisitEvents.ItemConsumed meal(LifecycleCoordinator.Progress actor) {
        return new VisitEvents.ItemConsumed(UUID.randomUUID(), actor.actorId(), actor.visitId(), LifecycleCoordinator.FOOD);
    }
}
