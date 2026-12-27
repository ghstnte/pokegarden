package dev.ghstnte.pokegarden.garden;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** A flat walking map at the height of the player's feet when defining the garden. */
record GardenPaths(BlockPos edge, BlockPos entrance, Set<BlockPos> reachable) {
    private static final Direction[] STEPS = {Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH};

    static GardenPaths find(BlockPos center, int radius, Set<BlockPos> clear) {
        // Prefer the western rim, then try the other sides if that entrance is blocked.
        var rim = clear.stream().filter(pos -> pos.distSqr(center) > (radius - 1) * (radius - 1))
                .sorted(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ)).toList();
        for (BlockPos edge : rim) {
            for (Direction step : STEPS) {
                BlockPos inside = edge.relative(step);
                if (clear.contains(inside) && inside.distSqr(center) <= (radius - 1) * (radius - 1)) {
                    return new GardenPaths(edge, inside, connected(edge, clear));
                }
            }
        }
        return new GardenPaths(rim.isEmpty() ? null : rim.getFirst(), null, Set.of());
    }

    private static Set<BlockPos> connected(BlockPos start, Set<BlockPos> clear) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        seen.add(start);
        pending.add(start);
        while (!pending.isEmpty()) {
            BlockPos current = pending.remove();
            for (Direction step : STEPS) {
                BlockPos neighbor = current.relative(step);
                if (clear.contains(neighbor) && seen.add(neighbor)) {
                    pending.add(neighbor);
                }
            }
        }
        return Set.copyOf(seen);
    }
}
