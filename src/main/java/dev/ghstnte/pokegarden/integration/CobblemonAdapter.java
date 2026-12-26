package dev.ghstnte.pokegarden.integration;

import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import dev.ghstnte.pokegarden.garden.GardenManager;
import dev.ghstnte.pokegarden.pokemon.ActorPolicy;
import dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator.Progress;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class CobblemonAdapter {
    private CobblemonAdapter() {
    }

    public static void register(Logger logger) {
        CobblemonEvents.POKEMON_CAPTURED.subscribe(event -> {
            String player = event.getPlayer().getScoreboardName();
            String species = event.getPokemon().getSpecies().getName();
            logger.info("{} captured {}", player, species);
        });
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(event -> {
            if (ActorPolicy.blocksCapture(event.getPokemon().getTags())) {
                event.cancel();
                logger.info("Blocked capture of garden actor {}", event.getPokemon().getUUID());
            }
        });

        // Discard stale views after Minecraft finishes adding them to its entity lists.
        List<PokemonEntity> loaded = new ArrayList<>();
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof PokemonEntity pokemon && entity.getTags().contains(ActorPolicy.TAG)) {
                loaded.add(pokemon);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (PokemonEntity entity : loaded) {
                GardenManager manager = GardenManager.get(server);
                UUID expected = manager.garden() != null && manager.garden().dimension().equals(entity.level().dimension())
                        ? manager.lifecycle().progress().actorId() : null;
                if (ActorPolicy.reconcile(expected, entity.getUUID(), entity.getTags()) == ActorPolicy.Action.REMOVE) {
                    entity.discard();
                }
            }
            loaded.clear();
        });
    }

    public static void remove(ServerLevel level, UUID id) {
        if (level.getEntity(id) instanceof PokemonEntity entity && entity.getTags().contains(ActorPolicy.TAG)) {
            entity.discard();
        }
    }

    public static Mob reconcile(ServerLevel level, GardenManager manager, Progress actor, BlockPos spawn) {
        Entity existing = level.getEntity(actor.actorId());
        var decision = ActorPolicy.reconcile(actor.actorId(), existing == null ? null : existing.getUUID(),
                existing == null ? Set.of() : existing.getTags());
        if (decision == ActorPolicy.Action.KEEP && existing instanceof PokemonEntity pokemon) {
            pokemon.setPersistenceRequired();
            return pokemon;
        }
        if (decision != ActorPolicy.Action.RESTORE || spawn == null) {
            return null;
        }

        String name = actor.species().substring("species:".length());
        PokemonEntity entity = PokemonProperties.Companion.parse("species=" + name).createEntity(level);
        CompoundTag backup = manager.pokemon();
        if (!backup.isEmpty()) {
            entity.setPokemon(new Pokemon().loadFromNBT(level.registryAccess(), backup));
        }
        entity.getPokemon().setUuid(actor.actorId());
        entity.setUUID(actor.actorId());
        entity.addTag(ActorPolicy.TAG);
        entity.setPersistenceRequired();
        entity.moveTo(Vec3.atBottomCenterOf(spawn));
        if (!level.addFreshEntity(entity)) {
            return null;
        }
        if (backup.isEmpty()) {
            manager.rememberPokemon(entity.getPokemon().saveToNBT(level.registryAccess(), new CompoundTag()));
        }
        return entity;
    }
}
