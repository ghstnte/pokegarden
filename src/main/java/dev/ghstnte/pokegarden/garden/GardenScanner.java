package dev.ghstnte.pokegarden.garden;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class GardenScanner {
    private static final TagKey<Block> MEADOW = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("pokegarden", "meadow"));

    private GardenScanner() {
    }

    public record Result(int meadowTiles, int leafyTrees, int shelteredBranches, boolean complete) {
    }

    public static Result scan(ServerLevel level, GardenState garden) {
        BlockPos center = garden.center();
        GardenBounds bounds = garden.bounds();
        int minY = Math.max(center.getY() - bounds.verticalRange(), level.getMinBuildHeight());
        int maxY = Math.min(center.getY() + bounds.verticalRange(), level.getMaxBuildHeight() - 1);
        Set<BlockPos> logs = new HashSet<>();
        Set<BlockPos> leaves = new HashSet<>();
        int meadowTiles = 0;
        boolean complete = true;

        for (int dx = -bounds.radius(); dx <= bounds.radius(); dx++) {
            for (int dz = -bounds.radius(); dz <= bounds.radius(); dz++) {
                if (!bounds.containsOffset(dx, 0, dz)) {
                    continue;
                }
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                LevelChunk chunk = level.getChunkSource().getChunkNow(
                        SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                if (chunk == null) {
                    complete = false;
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState block = chunk.getBlockState(pos);
                    if (block.is(MEADOW)) {
                        meadowTiles++;
                    }
                    if (block.is(BlockTags.LOGS)) {
                        logs.add(pos);
                    }
                    if (block.is(BlockTags.LEAVES)) {
                        leaves.add(pos);
                    }
                }
            }
        }
        return summarize(meadowTiles, logs, leaves, complete);
    }

    // Only positions seen in the scan can connect trees or provide shelter.
    static Result summarize(int meadowTiles, Set<BlockPos> logs, Set<BlockPos> leaves, boolean complete) {
        int trees = 0;
        int branches = 0;
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        Direction[] faces = Direction.values();

        for (BlockPos start : logs) {
            if (!visited.add(start)) {
                continue;
            }
            pending.add(start);
            boolean leafy = false;
            while (!pending.isEmpty()) {
                BlockPos log = pending.remove();
                if (leaves.contains(log.above())) {
                    branches++;
                }
                for (Direction face : faces) {
                    BlockPos neighbor = log.relative(face);
                    if (leaves.contains(neighbor)) {
                        leafy = true;
                    }
                    if (logs.contains(neighbor) && visited.add(neighbor)) {
                        pending.add(neighbor);
                    }
                }
            }
            if (leafy) {
                trees++;
            }
        }
        return new Result(meadowTiles, trees, branches, complete);
    }
}
