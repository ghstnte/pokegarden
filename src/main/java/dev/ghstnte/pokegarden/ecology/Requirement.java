package dev.ghstnte.pokegarden.ecology;

import java.util.List;

public sealed interface Requirement {
    enum Operator { ALL, ANY, NOT }

    record Group(Operator operator, List<Requirement> children) implements Requirement {
        public Group {
            children = List.copyOf(children);
            if (children.isEmpty() || (operator == Operator.NOT && children.size() != 1)) {
                throw new IllegalArgumentException("Invalid child count for " + operator);
            }
        }
    }

    // Each supported kind currently has at most one known content ID.
    enum Kind {
        GARDEN_RANK(null, "Garden rank"),
        TERRAIN_TILE_COUNT("terrain:meadow", "Meadow tiles"),
        PLANT_COUNT("plant:leafy_tree", "Leafy trees"),
        LOOSE_ITEM_COUNT("item:leaf_cluster", "Reachable Leaf Clusters"),
        ITEM_CONSUMED_COUNT("item:leaf_cluster", "Leaf Clusters eaten this visit"),
        STRUCTURE_CLAIMED("structure:sheltered_branch", "Sheltered Branch claimed"),
        PATH_EXISTS(null, "Entry path exists");

        final String id;
        final String label;

        Kind(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    record Leaf(Kind kind, int target) implements Requirement {
    }
}
