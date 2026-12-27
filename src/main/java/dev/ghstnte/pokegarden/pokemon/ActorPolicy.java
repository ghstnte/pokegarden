package dev.ghstnte.pokegarden.pokemon;

import java.util.Set;
import java.util.UUID;

public final class ActorPolicy {
    public static final String TAG = "pokegarden_managed";

    private ActorPolicy() {
    }

    public static boolean blocksCapture(Set<String> tags) {
        return tags.contains(TAG);
    }

    public enum Action { RESTORE, KEEP, REMOVE, WAIT }

    public static Action reconcile(UUID expected, UUID actual, Set<String> tags) {
        if (actual == null) {
            return expected == null ? Action.WAIT : Action.RESTORE;
        }
        if (!tags.contains(TAG)) {
            return Action.WAIT;
        }
        return actual.equals(expected) ? Action.KEEP : Action.REMOVE;
    }
}
