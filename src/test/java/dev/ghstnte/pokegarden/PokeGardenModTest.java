package dev.ghstnte.pokegarden;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PokeGardenModTest {
    @Test
    void metadataPointsToTheEntrypoint() throws IOException {
        try (InputStream input = PokeGardenMod.class.getResourceAsStream("/fabric.mod.json")) {
            assertNotNull(input);
            InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
            JsonObject mod = JsonParser.parseReader(reader).getAsJsonObject();
            assertEquals("pokegarden", mod.get("id").getAsString());
            String main = mod.getAsJsonObject("entrypoints").getAsJsonArray("main").getAsString();
            assertEquals(PokeGardenMod.class.getName(), main);
        }
    }

    @Test
    void initializesWithCobblemonOnTheClasspath() {
        new PokeGardenMod().onInitialize();
    }
}
