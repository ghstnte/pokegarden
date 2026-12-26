package dev.ghstnte.pokegarden.ecology;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.ghstnte.pokegarden.ecology.Requirement.Group;
import dev.ghstnte.pokegarden.ecology.Requirement.Kind;
import dev.ghstnte.pokegarden.ecology.Requirement.Leaf;
import dev.ghstnte.pokegarden.ecology.Requirement.Operator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ContentValidator {
    private final String file;

    ContentValidator(String file) {
        this.file = file;
    }

    SpeciesRules validate(JsonElement document, String name) {
        JsonObject root = object(document, "$");
        fields(root, "", "species", "appearance", "visit", "resident");
        String species = text(root.get("species"), "species");
        if (!SpeciesRuleLoader.SPECIES.contains(name) || !species.equals("species:" + name)) {
            throw invalid("species", "known species matching the filename", root.get("species"));
        }
        Requirement appearance = node(root.get("appearance"), "appearance", null);
        Requirement visit = node(root.get("visit"), "visit", appearance);
        Requirement resident = node(root.get("resident"), "resident", null);
        return new SpeciesRules(species, appearance, visit, resident);
    }

    private Requirement node(JsonElement value, String path, Requirement appearance) {
        JsonObject node = object(value, path);
        if (node.has("kind") || node.has("target") || node.has("id")) {
            return leaf(node, path);
        }
        fields(node, path + ".", "all", "any", "not", "ref");
        if (node.size() != 1) {
            throw invalid(path, "one of all, any, not, ref or a leaf with kind", node);
        }
        if (node.has("ref")) {
            if (appearance == null || !"appearance".equals(text(node.get("ref"), path + ".ref"))) {
                throw invalid(path + ".ref", "appearance reference inside visit", node.get("ref"));
            }
            return appearance;
        }
        if (node.has("not")) {
            return new Group(Operator.NOT, List.of(node(node.get("not"), path + ".not", appearance)));
        }

        String key = node.has("all") ? "all" : "any";
        JsonElement array = node.get(key);
        String childrenPath = path + "." + key;
        if (!array.isJsonArray() || array.getAsJsonArray().isEmpty()) {
            throw invalid(childrenPath, "nonempty array", array);
        }
        List<Requirement> children = new ArrayList<>();
        for (JsonElement child : array.getAsJsonArray()) {
            children.add(node(child, childrenPath + "[" + children.size() + "]", appearance));
        }
        return new Group(key.equals("all") ? Operator.ALL : Operator.ANY, children);
    }

    private Leaf leaf(JsonObject node, String path) {
        String kindName = text(node.get("kind"), path + ".kind");
        Kind kind = null;
        for (Kind candidate : Kind.values()) {
            if (candidate.name().toLowerCase(Locale.ROOT).equals(kindName)) {
                kind = candidate;
                break;
            }
        }
        if (kind == null) {
            throw invalid(path + ".kind", "known leaf kind", node.get("kind"));
        }
        if (kind.id != null && !kind.id.equals(text(node.get("id"), path + ".id"))) {
            throw invalid(path + ".id", kind.id, node.get("id"));
        }
        switch (kind) {
            case PATH_EXISTS -> fields(node, path + ".", "kind");
            case STRUCTURE_CLAIMED -> fields(node, path + ".", "kind", "id");
            case GARDEN_RANK -> fields(node, path + ".", "kind", "target");
            case TERRAIN_TILE_COUNT, PLANT_COUNT -> fields(node, path + ".", "kind", "id", "target");
            case LOOSE_ITEM_COUNT -> {
                fields(node, path + ".", "kind", "id", "reachable", "target");
                JsonElement reachable = node.get("reachable");
                if (!new JsonPrimitive(true).equals(reachable)) {
                    throw invalid(path + ".reachable", "true", reachable);
                }
            }
            case ITEM_CONSUMED_COUNT -> {
                fields(node, path + ".", "kind", "id", "scope", "target");
                if (!"current_visit".equals(text(node.get("scope"), path + ".scope"))) {
                    throw invalid(path + ".scope", "current_visit", node.get("scope"));
                }
            }
        }
        boolean flag = kind == Kind.PATH_EXISTS || kind == Kind.STRUCTURE_CLAIMED;
        return new Leaf(kind, flag ? 1 : target(node.get("target"), path + ".target"));
    }

    private int target(JsonElement value, String path) {
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                int number = Integer.parseInt(value.getAsString());
                if (number >= 0) {
                    return number;
                }
            } catch (NumberFormatException ignored) {
                // Fractions and values outside the int range get the same field-specific error.
            }
        }
        throw invalid(path, "integer from 0 to " + Integer.MAX_VALUE, value);
    }

    private void fields(JsonObject object, String prefix, String... allowed) {
        List<String> names = List.of(allowed);
        for (String field : object.keySet()) {
            if (!names.contains(field)) {
                throw invalid(prefix + field, "one of " + names, object.get(field));
            }
        }
    }

    private JsonObject object(JsonElement value, String path) {
        if (value == null || !value.isJsonObject()) {
            throw invalid(path, "object", value);
        }
        return value.getAsJsonObject();
    }

    private String text(JsonElement value, String path) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw invalid(path, "string", value);
        }
        return value.getAsString();
    }

    private IllegalArgumentException invalid(String path, String expected, JsonElement actual) {
        return new IllegalArgumentException(file + " " + path + " expected " + expected
                + ", got " + (actual == null ? "<missing>" : actual));
    }
}
