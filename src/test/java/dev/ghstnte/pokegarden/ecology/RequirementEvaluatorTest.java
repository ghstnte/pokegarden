package dev.ghstnte.pokegarden.ecology;

import dev.ghstnte.pokegarden.ecology.GardenSnapshot.VisitFacts;
import dev.ghstnte.pokegarden.ecology.RequirementResult.Status;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.StringReader;
import java.util.Map;
import java.util.Optional;

import static dev.ghstnte.pokegarden.ecology.RequirementEvaluator.evaluate;
import static org.junit.jupiter.api.Assertions.*;

class RequirementEvaluatorTest {
    private static SpeciesRules rules;

    @BeforeAll
    static void loadBundledRules() throws IOException {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath("pokegarden", "ecology/caterpie.json");
        Resource resource = new Resource(null, () -> RequirementEvaluatorTest.class
                .getResourceAsStream("/data/pokegarden/ecology/caterpie.json"));
        rules = SpeciesRuleLoader.load(ResourceProvider.fromMap(Map.of(file, resource)), "caterpie");
    }

    private GardenSnapshot garden(int rank, int tiles, int trees) {
        return new GardenSnapshot(rank, tiles, trees, true, Optional.empty());
    }

    @Test
    void fiveTilesExplainsTheShortfallAndSixPasses() {
        RequirementResult result = evaluate(rules.appearance(), garden(1, 5, 1));
        assertFalse(result.passed());
        RequirementResult meadow = result.children().get(1);
        assertEquals(5, meadow.current());
        assertEquals(6, meadow.target());
        assertEquals("need 1 more", meadow.reason());
        assertTrue(evaluate(rules.appearance(), garden(1, 6, 1)).passed());
    }

    @Test
    void bothRankAndTreeAreRequired() {
        assertFalse(evaluate(rules.appearance(), garden(0, 6, 1)).passed());
        assertFalse(evaluate(rules.appearance(), garden(1, 6, 0)).passed());
        RequirementResult result = evaluate(rules.appearance(), garden(0, 4, 0));
        assertEquals(3, result.children().size());
        assertTrue(result.children().stream().noneMatch(RequirementResult::passed));
    }

    @ParameterizedTest
    @CsvSource({"6, 1, true, true", "5, 1, true, false", "6, 0, true, false", "6, 1, false, false"})
    void visitNeedsHabitatReachableLureAndPath(int tiles, int reachable, boolean path, boolean expected) {
        VisitFacts facts = new VisitFacts(reachable, 0, false, path);
        GardenSnapshot snapshot = new GardenSnapshot(1, tiles, 1, true, Optional.of(facts));
        assertEquals(expected, evaluate(rules.visit(), snapshot).passed());
    }

    @ParameterizedTest
    @CsvSource({"2, true, false", "3, false, false", "3, true, true", "4, true, true"})
    void residencyNeedsMealsAndAClaim(int meals, boolean claimed, boolean expected) {
        VisitFacts facts = new VisitFacts(0, meals, claimed, false);
        GardenSnapshot snapshot = new GardenSnapshot(1, 6, 1, true, Optional.of(facts));
        assertEquals(expected, evaluate(rules.resident(), snapshot).passed());
    }

    @Test
    void repeatedChecksNeverChangeFactsOrProgress() {
        GardenSnapshot before = new GardenSnapshot(1, 6, 1, true, Optional.of(new VisitFacts(1, 2, true, true)));
        GardenSnapshot snapshot = new GardenSnapshot(1, 6, 1, true, Optional.of(new VisitFacts(1, 2, true, true)));
        RequirementResult first = evaluate(rules.resident(), snapshot);
        assertEquals(first, evaluate(rules.resident(), snapshot));
        assertEquals(before, snapshot);
        assertEquals(2, first.children().getFirst().current());
        assertThrows(UnsupportedOperationException.class, () -> first.children().clear());
    }

    @Test
    void partialScanAndMissingVisitFactsStayUnknown() {
        GardenSnapshot partial = new GardenSnapshot(1, 6, 1, false, Optional.empty());
        assertEquals(Status.UNKNOWN, evaluate(rules.appearance(), partial).status());
        assertEquals(Status.UNKNOWN, evaluate(rules.visit(), garden(1, 6, 1)).status());
        assertEquals(Status.UNKNOWN, evaluate(rules.resident(), partial).status());
        assertEquals(Status.FAIL, evaluate(rules.visit(), garden(0, 6, 1)).status());
    }

    @Test
    void nestedAnyAndNotUseEveryChildAndPreserveUnknowns() {
        SpeciesRules alternate = SpeciesRuleLoader.parse("alternate.json", "caterpie", new StringReader("""
                {
                  "species": "species:caterpie",
                  "appearance": {"any": [
                    {"kind": "garden_rank", "target": 2},
                    {"not": {"kind": "plant_count", "id": "plant:leafy_tree", "target": 1}}
                  ]},
                  "visit": {"any": [{"ref": "appearance"}, {"kind": "path_exists"}]},
                  "resident": {"not": {"kind": "path_exists"}}
                }
                """));
        assertTrue(evaluate(alternate.appearance(), garden(1, 0, 0)).passed());
        assertFalse(evaluate(alternate.appearance(), garden(1, 0, 1)).passed());
        RequirementResult visit = evaluate(alternate.visit(), garden(2, 0, 1));
        assertTrue(visit.passed());
        assertEquals(2, visit.children().size());
        assertEquals(Status.UNKNOWN, evaluate(alternate.resident(), garden(1, 6, 1)).status());
    }
}
