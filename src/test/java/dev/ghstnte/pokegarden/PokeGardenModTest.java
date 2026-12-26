package dev.ghstnte.pokegarden;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PokeGardenModTest {
    @Test
    void metadataPointsToTheEntrypoint() throws IOException {
        try (InputStream input = PokeGardenMod.class.getResourceAsStream("/fabric.mod.json")) {
            assertNotNull(input);
            InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
            JsonObject mod = JsonParser.parseReader(reader).getAsJsonObject();
            assertEquals("pokegarden", mod.get("id").getAsString());
            String main = mod.getAsJsonObject("entrypoints").getAsJsonArray("main").get(0).getAsString();
            assertEquals(PokeGardenMod.class.getName(), main);
            assertEquals(GardenItems.class.getName(), mod.getAsJsonObject("entrypoints")
                    .getAsJsonArray("main").get(1).getAsString());
        }
    }

    @Test
    void initializesWithCobblemonOnTheClasspath() {
        new PokeGardenMod().onInitialize();
    }

    @Test
    void noSpeciesScriptsOrCobblemonImportsInCore() throws IOException {
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                assertFalse((file.getFileName() + source).toLowerCase(Locale.ROOT).contains("caterpie"), file.toString());
                if (!file.getParent().endsWith("integration")) {
                    assertFalse(source.contains("com.cobblemon."), file.toString());
                }
            }
        }
    }

    @Test
    void itemResourcesUseTheRegisteredIdAndTwoLeaves() throws IOException {
        var recipe = resource("/data/pokegarden/recipe/leaf_cluster.json");
        assertEquals("minecraft:crafting_shapeless", recipe.get("type").getAsString());
        assertEquals("pokegarden:leaf_cluster", recipe.getAsJsonObject("result").get("id").getAsString());
        var ingredients = recipe.getAsJsonArray("ingredients");
        assertEquals(2, ingredients.size());
        for (var ingredient : ingredients) {
            assertEquals("minecraft:leaves", ingredient.getAsJsonObject().get("tag").getAsString());
        }
        var names = resource("/assets/pokegarden/lang/en_us.json");
        assertEquals("Leaf Cluster", names.get("item.pokegarden.leaf_cluster").getAsString());
        var model = resource("/assets/pokegarden/models/item/leaf_cluster.json");
        assertNotNull(model.getAsJsonObject("textures").get("layer0"));
    }

    private JsonObject resource(String path) throws IOException {
        try (InputStream input = getClass().getResourceAsStream(path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
