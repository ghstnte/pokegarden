package dev.ghstnte.pokegarden.pokemon;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BranchClaims {
    private final Map<BlockPos, UUID> owners = new HashMap<>();

    public boolean claim(BlockPos branch, UUID actor) {
        UUID owner = owners.putIfAbsent(branch.immutable(), actor);
        return owner == null || owner.equals(actor);
    }

    public void release(UUID actor) {
        owners.values().removeIf(actor::equals);
    }
}
