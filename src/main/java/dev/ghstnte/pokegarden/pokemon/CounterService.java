package dev.ghstnte.pokegarden.pokemon;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One item_consumed counter for one actor, item and current_visit. */
public final class CounterService {
    private final UUID actorId;
    private final String itemId;
    private final Set<UUID> events = new HashSet<>();
    private UUID visitId;

    public CounterService(UUID actorId, String itemId) {
        this.actorId = actorId;
        this.itemId = itemId;
    }

    public void startVisit(UUID visitId) {
        if (!visitId.equals(this.visitId)) {
            this.visitId = visitId;
            events.clear();
        }
    }

    public boolean count(VisitEvents.ItemConsumed event) {
        return actorId.equals(event.actorId()) && visitId != null && visitId.equals(event.visitId())
                && itemId.equals(event.itemId()) && events.add(event.eventId());
    }

    public int total() {
        return events.size();
    }

    Set<UUID> eventIds() {
        return Set.copyOf(events);
    }
}
