package dev.ghstnte.pokegarden;

import dev.ghstnte.pokegarden.garden.GardenCommands;
import dev.ghstnte.pokegarden.garden.GardenManager;
import dev.ghstnte.pokegarden.garden.GardenSimulation;
import dev.ghstnte.pokegarden.integration.CobblemonAdapter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PokeGardenMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("pokegarden");

    @Override
    public void onInitialize() {
        CobblemonAdapter.register(LOGGER);
        ServerTickEvents.END_SERVER_TICK.register(GardenSimulation::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(GardenManager::get);
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                GardenCommands.register(dispatcher));
        LOGGER.info("PokeGarden loaded");
    }
}
