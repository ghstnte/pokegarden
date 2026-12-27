package dev.ghstnte.pokegarden.ecology;

public record SpeciesRules(String species, Requirement appearance, Requirement visit, Requirement resident) {
    public int mealTarget() {
        return mealTarget(resident);
    }

    private static int mealTarget(Requirement node) {
        return switch (node) {
            case Requirement.Leaf leaf -> leaf.kind() == Requirement.Kind.ITEM_CONSUMED_COUNT ? leaf.target() : 0;
            case Requirement.Group group -> group.children().stream().mapToInt(SpeciesRules::mealTarget).max().orElse(0);
        };
    }
}
