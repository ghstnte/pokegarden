package dev.ghstnte.pokegarden.pokemon;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Synchronous, local to one garden. Publish only after the item was removed. */
public final class VisitEvents {
    public record ItemConsumed(UUID eventId, UUID actorId, UUID visitId, String itemId) {
    }

    private final List<Consumer<ItemConsumed>> listeners = new ArrayList<>();

    public void subscribe(Consumer<ItemConsumed> listener) {
        listeners.add(listener);
    }

    public void publish(ItemConsumed event) {
        listeners.forEach(listener -> listener.accept(event));
    }
}
