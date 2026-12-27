package dev.ghstnte.pokegarden;

import dev.ghstnte.pokegarden.integration.CobblemonAdapter;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PokeGardenMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("pokegarden");

    @Override
    public void onInitialize() {
        CobblemonAdapter.registerCaptureListener(LOGGER);
        LOGGER.info("PokeGarden loaded");
    }
}
