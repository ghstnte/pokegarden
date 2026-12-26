package dev.ghstnte.pokegarden.ecology;

import dev.ghstnte.pokegarden.ecology.Requirement.Group;
import dev.ghstnte.pokegarden.ecology.Requirement.Leaf;
import dev.ghstnte.pokegarden.ecology.RequirementResult.Status;

import java.util.List;
import java.util.Optional;

public final class RequirementEvaluator {
    private RequirementEvaluator() {
    }

    public static RequirementResult evaluate(Requirement rule, GardenSnapshot garden) {
        return switch (rule) {
            case Leaf leaf -> check(leaf, garden);
            case Group group -> {
                List<RequirementResult> children = group.children().stream()
                        .map(child -> evaluate(child, garden))
                        .toList();
                yield combine(group.operator(), children);
            }
        };
    }

    private static RequirementResult check(Leaf leaf, GardenSnapshot garden) {
        Optional<GardenSnapshot.VisitFacts> visit = garden.visit();
        Optional<Integer> fact = switch (leaf.kind()) {
            case GARDEN_RANK -> Optional.of(garden.rank());
            case TERRAIN_TILE_COUNT -> garden.complete() ? Optional.of(garden.meadowTiles()) : Optional.empty();
            case PLANT_COUNT -> garden.complete() ? Optional.of(garden.leafyTrees()) : Optional.empty();
            case LOOSE_ITEM_COUNT -> visit.map(facts -> facts.reachableLeafClusters());
            case ITEM_CONSUMED_COUNT -> visit.map(facts -> facts.leafClustersEaten());
            case STRUCTURE_CLAIMED -> visit.map(facts -> facts.shelteredBranchClaimed() ? 1 : 0);
            case PATH_EXISTS -> visit.map(facts -> facts.entryPathExists() ? 1 : 0);
        };
        if (fact.isEmpty()) {
            String reason = switch (leaf.kind()) {
                case TERRAIN_TILE_COUNT, PLANT_COUNT -> "partial scan";
                default -> "visit facts unavailable";
            };
            return new RequirementResult(leaf.kind().label, Status.UNKNOWN, 0, leaf.target(), reason, List.of());
        }

        int current = fact.get();
        boolean passed = current >= leaf.target();
        String reason = passed ? "met" : "need " + (leaf.target() - current) + " more";
        return new RequirementResult(leaf.kind().label, passed ? Status.PASS : Status.FAIL,
                current, leaf.target(), reason, List.of());
    }

    private static RequirementResult combine(Requirement.Operator operator, List<RequirementResult> children) {
        int passed = 0;
        int unknown = 0;
        for (RequirementResult child : children) {
            if (child.passed()) {
                passed++;
            } else if (child.status() == Status.UNKNOWN) {
                unknown++;
            }
        }

        // NOT needs one known failure. An unknown child cannot satisfy it.
        int current = operator == Requirement.Operator.NOT ? 1 - passed - unknown : passed;
        int target = operator == Requirement.Operator.ALL ? children.size() : 1;
        Status status;
        if (current >= target) {
            status = Status.PASS;
        } else if (current + unknown >= target) {
            status = Status.UNKNOWN;
        } else {
            status = Status.FAIL;
        }
        String reason = switch (operator) {
            case ALL -> "all must pass";
            case ANY -> "at least one must pass";
            case NOT -> "child must fail";
        };
        return new RequirementResult(operator.name(), status, current, target, reason, children);
    }
}
