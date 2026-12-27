package dev.ghstnte.pokegarden.pokemon;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static dev.ghstnte.pokegarden.pokemon.ActorPolicy.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class ActorPolicyTest {
    private final Set<String> managed = Set.of(ActorPolicy.TAG);

    @Test
    void restoreOnceAndKeepTheMatchingView() {
        UUID id = UUID.randomUUID();
        assertEquals(RESTORE, ActorPolicy.reconcile(id, null, Set.of()));
        assertEquals(KEEP, ActorPolicy.reconcile(id, id, managed));
        assertEquals(REMOVE, ActorPolicy.reconcile(id, UUID.randomUUID(), managed));
        assertEquals(REMOVE, ActorPolicy.reconcile(null, id, managed));
        assertEquals(WAIT, ActorPolicy.reconcile(id, id, Set.of()));
        assertEquals(WAIT, ActorPolicy.reconcile(null, null, Set.of()));
    }

    @Test
    void onlyGardenActorsBlockTheThrow() {
        assertTrue(ActorPolicy.blocksCapture(managed));
        assertFalse(ActorPolicy.blocksCapture(Set.of()));
        assertFalse(ActorPolicy.blocksCapture(Set.of("another_mod:managed")));
    }
}
