package dev.ghstnte.pokegarden.garden;

import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.Requirement;
import dev.ghstnte.pokegarden.ecology.Requirement.Kind;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleInspectionTest {
    @Test
    void reportExplainsShortfallsAndDistinguishesMissingFactsFromZero() {
        Requirement habitat = new Requirement.Group(Requirement.Operator.ALL, List.of(
                new Requirement.Leaf(Kind.GARDEN_RANK, 1),
                new Requirement.Leaf(Kind.TERRAIN_TILE_COUNT, 6)));
        SpeciesRules rules = new SpeciesRules("species:example", habitat,
                new Requirement.Leaf(Kind.PATH_EXISTS, 1), new Requirement.Leaf(Kind.ITEM_CONSUMED_COUNT, 3));

        String report = RuleInspection.describe(rules, new GardenSnapshot(1, 5, 0, true, Optional.empty()));
        assertTrue(report.contains("Appearance ALL: 1 / 2 FAIL"));
        assertTrue(report.contains("Garden rank: 1 / 1 PASS"));
        assertTrue(report.contains("Meadow tiles: 5 / 6 FAIL (need 1 more)"));
        assertTrue(report.contains("Visit Entry path exists: ? / 1 UNKNOWN (visit facts unavailable)"));
        assertTrue(report.contains("Resident Leaf Clusters eaten this visit: ? / 3 UNKNOWN"));

        var facts = new GardenSnapshot.VisitFacts(0, 0, false, false);
        String measured = RuleInspection.describe(rules, new GardenSnapshot(1, 5, 0, true, Optional.of(facts)));
        assertTrue(measured.contains("Entry path exists: 0 / 1 FAIL"));
        assertTrue(measured.contains("Leaf Clusters eaten this visit: 0 / 3 FAIL (need 3 more)"));
    }
}
