package dev.ghstnte.pokegarden.garden;

import dev.ghstnte.pokegarden.GardenItems;
import dev.ghstnte.pokegarden.ecology.SpeciesRuleLoader;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import dev.ghstnte.pokegarden.integration.CobblemonAdapter;
import dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator;
import dev.ghstnte.pokegarden.pokemon.VisitEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Comparator;
import java.util.UUID;

import static dev.ghstnte.pokegarden.pokemon.LifecycleState.*;

public final class GardenSimulation {
    private static final Logger LOGGER = LoggerFactory.getLogger("pokegarden");

    private GardenSimulation() {
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 0) {
            return;
        }
        GardenManager manager = GardenManager.get(server);
        GardenState garden = manager.garden();
        if (garden == null) {
            return;
        }
        ServerLevel level = server.getLevel(garden.dimension());
        if (level == null || !level.isPositionEntityTicking(garden.center())) {
            return;
        }
        var scan = GardenScanner.scan(level, garden);
        if (!scan.habitat().complete()) {
            return;
        }
        SpeciesRules rules;
        try {
            rules = SpeciesRuleLoader.load(server.getResourceManager(), SpeciesRuleLoader.SPECIES);
        } catch (IOException | IllegalArgumentException error) {
            if (server.getTickCount() % 1200 == 0) {
                LOGGER.warn("Garden paused: {}", error.getMessage());
            }
            return;
        }
        LifecycleCoordinator lifecycle = manager.lifecycle();
        lifecycle.updateClaim(scan.habitat().branches());
        var before = lifecycle.progress();
        if (lifecycle.advance(rules, scan.snapshot(garden.rank(), before), scan.paths().edge() != null)) {
            LOGGER.info("{} {} -> {}", rules.species(), before.state(), lifecycle.progress().state());
        }
        var actor = lifecycle.progress();
        if (actor.state() == ABSENT) {
            if (before.actorId() != null) {
                CobblemonAdapter.remove(level, before.actorId());
                manager.rememberPokemon(new CompoundTag());
            }
            return;
        }

        BlockPos home = actor.branch() == null ? garden.center() : actor.branch();
        BlockPos rest = scan.clear().stream().min(Comparator.comparingDouble(home::distSqr)).orElse(null);
        BlockPos spawn = switch (actor.state()) {
            case APPEARING -> scan.paths().edge();
            case VISITOR -> scan.paths().entrance() == null ? rest : scan.paths().entrance();
            case RESIDENT -> rest;
            case ABSENT -> null;
        };
        Mob view = CobblemonAdapter.reconcile(level, manager, actor, spawn);
        if (view == null || !view.isAlive() || spawn == null) {
            return;
        }
        boolean entering = before.state() == APPEARING && actor.state() == VISITOR;
        boolean hold = actor.state() != VISITOR;
        view.setNoAi(hold);
        if (entering || !scan.clear().contains(view.blockPosition())
                || (hold && !view.blockPosition().equals(spawn))) {
            view.getNavigation().stop();
            view.teleportTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5);
        }
        if (!hold && actor.meals().size() < rules.mealTarget()) {
            scan.lures().stream().min(Comparator.comparingDouble(view::distanceToSqr))
                    .ifPresent(lure -> approach(view, lure, lifecycle));
        }
    }

    private static void approach(Mob view, ItemEntity lure, LifecycleCoordinator lifecycle) {
        if (view.distanceToSqr(lure) > 1.5 * 1.5) {
            view.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(lure.blockPosition(), 1.0F, 0));
            view.getNavigation().moveTo(lure.getX(), lure.getY(), lure.getZ(), 1.0);
            return;
        }
        if (!lure.isAlive() || lure.getItem().isEmpty() || !lure.getItem().is(GardenItems.LEAF_CLUSTER)) {
            return;
        }
        view.getNavigation().stop();
        view.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        ItemStack remaining = lure.getItem().copy();
        remaining.shrink(1);
        if (remaining.isEmpty()) {
            lure.discard();
        } else {
            lure.setItem(remaining);
        }
        lifecycle.events().publish(new VisitEvents.ItemConsumed(UUID.randomUUID(), view.getUUID(),
                lifecycle.progress().visitId(), LifecycleCoordinator.FOOD));
        LOGGER.info("item_consumed by {} (meals {})", view.getUUID(), lifecycle.progress().meals().size());
    }
}
