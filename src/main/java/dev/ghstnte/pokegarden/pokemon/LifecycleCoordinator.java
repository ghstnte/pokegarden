package dev.ghstnte.pokegarden.pokemon;

import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.RequirementResult;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import net.minecraft.core.BlockPos;

import java.util.Set;
import java.util.UUID;

import static dev.ghstnte.pokegarden.ecology.RequirementEvaluator.evaluate;
import static dev.ghstnte.pokegarden.pokemon.LifecycleState.*;

public final class LifecycleCoordinator {
    public static final String FOOD = "pokegarden:leaf_cluster";

    public record Progress(String species, UUID actorId, LifecycleState state, UUID visitId,
                           Set<UUID> meals, BlockPos branch) {
    }

    private final Runnable changed;
    private final BranchClaims claims = new BranchClaims();
    private final VisitEvents events = new VisitEvents();
    private LifecycleState state = ABSENT;
    private String species;
    private UUID actorId;
    private UUID visitId;
    private CounterService meals;
    private BlockPos branch;

    public LifecycleCoordinator(Runnable changed) {
        this.changed = changed;
        events.subscribe(event -> {
            if (state == VISITOR && meals.count(event)) {
                changed.run();
            }
        });
    }

    public LifecycleCoordinator(Runnable changed, Progress saved) {
        this(changed);
        state = saved.state();
        species = saved.species();
        actorId = saved.actorId();
        visitId = saved.visitId();
        if (visitId != null) {
            meals = new CounterService(actorId, FOOD);
            meals.startVisit(visitId);
            for (UUID id : saved.meals()) {
                meals.count(new VisitEvents.ItemConsumed(id, actorId, visitId, FOOD));
            }
        }
        branch = saved.branch();
        if (branch != null) {
            claims.claim(branch, actorId);
        }
    }

    public Progress progress() {
        return new Progress(species, actorId, state, visitId, meals == null ? Set.of() : meals.eventIds(), branch);
    }

    public VisitEvents events() {
        return events;
    }

    // A single switch means even a fully qualifying garden advances at most one stage.
    public boolean advance(SpeciesRules rules, GardenSnapshot snapshot, boolean edgeAvailable) {
        if (!snapshot.complete()) {
            return false;
        }
        LifecycleState before = state;
        switch (state) {
            case ABSENT -> {
                if (edgeAvailable && evaluate(rules.appearance(), snapshot).passed()) {
                    species = rules.species();
                    actorId = UUID.randomUUID();
                    state = APPEARING;
                }
            }
            case APPEARING -> {
                var appearance = evaluate(rules.appearance(), snapshot);
                if (!edgeAvailable || appearance.status() == RequirementResult.Status.FAIL) {
                    claims.release(actorId);
                    actorId = null;
                    species = null;
                    state = ABSENT;
                } else if (appearance.passed() && evaluate(rules.visit(), snapshot).passed()) {
                    visitId = UUID.randomUUID();
                    meals = new CounterService(actorId, FOOD);
                    meals.startVisit(visitId);
                    state = VISITOR;
                }
            }
            case VISITOR -> {
                var visit = snapshot.visit();
                if (visit.isPresent() && visit.get().leafClustersEaten() == meals.total()
                        && visit.get().shelteredBranchClaimed() == (branch != null)
                        && evaluate(rules.resident(), snapshot).passed()) {
                    state = RESIDENT;
                }
            }
            case RESIDENT -> { }
        }
        if (state == before) {
            return false;
        }
        changed.run();
        return true;
    }

    public void updateClaim(Set<BlockPos> candidates) {
        if (state != VISITOR && state != RESIDENT) {
            return;
        }
        if (branch != null && candidates.contains(branch)) {
            return;
        }
        BlockPos previous = branch;
        claims.release(actorId);
        branch = null;
        for (BlockPos candidate : candidates.stream().sorted().toList()) {
            if (claims.claim(candidate, actorId)) {
                branch = candidate;
                break;
            }
        }
        if (previous != null || branch != null) {
            changed.run();
        }
    }
}
