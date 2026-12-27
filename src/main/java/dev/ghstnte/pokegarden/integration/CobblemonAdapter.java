package dev.ghstnte.pokegarden.integration;

import com.cobblemon.mod.common.api.events.CobblemonEvents;
import org.slf4j.Logger;

public final class CobblemonAdapter {
    private CobblemonAdapter() {
    }

    public static void registerCaptureListener(Logger logger) {
        CobblemonEvents.POKEMON_CAPTURED.subscribe(event -> {
            String player = event.getPlayer().getScoreboardName();
            String species = event.getPokemon().getSpecies().getName();
            logger.info("{} captured {}", player, species);
        });
    }
}
