package dev.ghstnte.pokegarden.ecology;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

public final class SpeciesRuleLoader {
    public static final String SPECIES = bundledName();

    private static String bundledName() {
        try (var file = SpeciesRuleLoader.class.getResourceAsStream("/pokegarden-species.txt")) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static final TypeAdapter<JsonElement> VALUE = new Gson().getAdapter(JsonElement.class);

    private SpeciesRuleLoader() {
    }

    public static SpeciesRules load(ResourceProvider resources, String name) throws IOException {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath("pokegarden", "ecology/" + name + ".json");
        try (Reader input = resources.openAsReader(file)) {
            return parse(file.toString(), name, input);
        } catch (IOException error) {
            throw new IOException("Cannot read " + file + " (" + error.getMessage() + ")", error);
        }
    }

    static SpeciesRules parse(String file, String name, Reader input) {
        JsonReader reader = new JsonReader(input);
        try {
            JsonElement document = read(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Unexpected trailing content");
            }
            return new ContentValidator(file).validate(document, name);
        } catch (IOException | NumberFormatException error) {
            throw new IllegalArgumentException(file + " " + reader.getPath()
                    + " invalid JSON (" + error.getMessage() + ")", error);
        }
    }

    // Keep JsonReader in strict mode and reject duplicate keys before Gson can overwrite them.
    private static JsonElement read(JsonReader reader, int depth) throws IOException {
        if (depth > 64) {
            throw new IOException("More than 64 levels of nesting");
        }
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                JsonObject object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (object.has(key)) {
                        throw new IOException("Duplicate field " + key);
                    }
                    object.add(key, read(reader, depth + 1));
                }
                reader.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                JsonArray array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) {
                    array.add(read(reader, depth + 1));
                }
                reader.endArray();
                yield array;
            }
            default -> VALUE.read(reader);
        };
    }
}
