package dev.ghstnte.pokegarden.pokemon;

import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.SpeciesRuleLoader;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator.FOOD;
import static dev.ghstnte.pokegarden.pokemon.LifecycleState.*;
import static org.junit.jupiter.api.Assertions.*;

class LifecycleCoordinatorTest {
    private static SpeciesRules rules;
    private static final BlockPos BRANCH = new BlockPos(4, 65, 3);
    private int changes;
    private final LifecycleCoordinator lifecycle = new LifecycleCoordinator(() -> changes++);

    @BeforeAll
    static void loadRules() throws IOException {
        String file = "ecology/" + SpeciesRuleLoader.SPECIES + ".json";
        Resource resource = new Resource(null, () -> LifecycleCoordinatorTest.class
                .getResourceAsStream("/data/pokegarden/" + file));
        var provider = ResourceProvider.fromMap(Map.of(ResourceLocation.fromNamespaceAndPath("pokegarden", file), resource));
        rules = SpeciesRuleLoader.load(provider, SpeciesRuleLoader.SPECIES);
    }

    private GardenSnapshot snapshot(int tiles, int lures, boolean path) {
        var actor = lifecycle.progress();
        var visit = new GardenSnapshot.VisitFacts(lures, actor.meals().size(), actor.branch() != null, path);
        return new GardenSnapshot(1, tiles, 1, true, Optional.of(visit));
    }

    private boolean advance() {
        return lifecycle.advance(rules, snapshot(6, 1, true), true);
    }

    private void enter() {
        assertTrue(advance());
        assertEquals(APPEARING, lifecycle.progress().state());
        assertTrue(advance());
        assertEquals(VISITOR, lifecycle.progress().state());
    }

    private VisitEvents.ItemConsumed eat() {
        var actor = lifecycle.progress();
        var meal = new VisitEvents.ItemConsumed(UUID.randomUUID(), actor.actorId(), actor.visitId(), FOOD);
        lifecycle.events().publish(meal);
        return meal;
    }

    @Test
    void cannotSkipAnAppearanceOrEnterWithoutLureAndPath() {
        assertFalse(lifecycle.advance(rules, snapshot(5, 1, true), true));
        assertFalse(lifecycle.advance(rules, snapshot(6, 1, true), false));
        assertEquals(ABSENT, lifecycle.progress().state());
        assertTrue(advance());
        UUID id = lifecycle.progress().actorId();
        assertFalse(lifecycle.advance(rules, snapshot(6, 0, true), true));
        assertFalse(lifecycle.advance(rules, snapshot(6, 1, false), true));
        assertEquals(APPEARING, lifecycle.progress().state());
        assertTrue(advance());
        assertEquals(id, lifecycle.progress().actorId());
        assertNotNull(lifecycle.progress().visitId());
        assertEquals(VISITOR, lifecycle.progress().state());
    }

    @Test
    void onlyConfirmedHabitatLossWithdrawsAnAppearance() {
        advance();
        UUID original = lifecycle.progress().actorId();
        assertFalse(lifecycle.advance(rules, new GardenSnapshot(1, 0, 0, false, Optional.empty()), false));
        assertEquals(original, lifecycle.progress().actorId());
        assertTrue(lifecycle.advance(rules, snapshot(5, 1, true), true));
        assertEquals(ABSENT, lifecycle.progress().state());
        assertNull(lifecycle.progress().actorId());
        advance();
        assertNotEquals(original, lifecycle.progress().actorId());
    }

    @Test
    void rejectsDuplicateForeignStaleAndWrongItemEvents() {
        enter();
        var meal = eat();
        var bus = lifecycle.events();
        bus.publish(meal);
        bus.publish(new VisitEvents.ItemConsumed(UUID.randomUUID(), UUID.randomUUID(), meal.visitId(), FOOD));
        bus.publish(new VisitEvents.ItemConsumed(UUID.randomUUID(), meal.actorId(), UUID.randomUUID(), FOOD));
        bus.publish(new VisitEvents.ItemConsumed(UUID.randomUUID(), meal.actorId(), meal.visitId(), "minecraft:apple"));
        assertEquals(Set.of(meal.eventId()), lifecycle.progress().meals());
        assertEquals(3, changes);
    }

    @Test
    void threeMealsAndARealClaimCommitResidencyOnce() {
        enter();
        lifecycle.updateClaim(Set.of(BRANCH));
        eat();
        eat();
        assertFalse(advance());
        lifecycle.updateClaim(Set.of());
        eat();
        assertFalse(advance());
        lifecycle.updateClaim(Set.of(BRANCH));
        assertTrue(advance());
        var resident = lifecycle.progress();
        assertEquals(RESIDENT, resident.state());
        int committed = changes;
        eat();
        assertFalse(advance());
        assertEquals(resident, lifecycle.progress());
        assertEquals(committed, changes);
    }

    @Test
    void newVisitResetsOnlyItsOwnMealHistory() {
        UUID actor = UUID.randomUUID();
        UUID visit = UUID.randomUUID();
        CounterService counter = new CounterService(actor, FOOD);
        counter.startVisit(visit);
        var meal = new VisitEvents.ItemConsumed(UUID.randomUUID(), actor, visit, FOOD);
        assertTrue(counter.count(meal));
        counter.startVisit(visit);
        assertEquals(1, counter.total());
        counter.startVisit(UUID.randomUUID());
        assertEquals(0, counter.total());
        assertFalse(counter.count(meal));
    }

    @Test
    void anotherActorMustWaitForRelease() {
        BranchClaims claims = new BranchClaims();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertTrue(claims.claim(BRANCH, first));
        assertFalse(claims.claim(BRANCH, second));
        claims.release(first);
        assertTrue(claims.claim(BRANCH, second));
    }

    @Test
    void snapshotCannotInventMealsOrAClaim() {
        enter();
        var invented = new GardenSnapshot.VisitFacts(0, rules.mealTarget(), true, true);
        var snapshot = new GardenSnapshot(1, 6, 1, true, Optional.of(invented));
        assertFalse(lifecycle.advance(rules, snapshot, true));
        assertEquals(VISITOR, lifecycle.progress().state());
    }
}
