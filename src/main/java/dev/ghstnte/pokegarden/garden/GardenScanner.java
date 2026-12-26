package dev.ghstnte.pokegarden.garden;

import dev.ghstnte.pokegarden.GardenItems;
import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class GardenScanner {
    private static final TagKey<Block> MEADOW = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("pokegarden", "meadow"));

    private GardenScanner() {
    }

    public record Result(int meadowTiles, int leafyTrees, Set<BlockPos> branches, boolean complete) {
    }

    record Scan(Result habitat, GardenPaths paths, List<ItemEntity> lures, Set<BlockPos> clear) {
        GardenSnapshot snapshot(int rank, LifecycleCoordinator.Progress actor) {
            int food = lures.stream().mapToInt(item -> item.getItem().getCount()).sum();
            var visit = new GardenSnapshot.VisitFacts(food, actor.meals().size(),
                    actor.branch() != null && habitat.branches().contains(actor.branch()), paths.entrance() != null);
            return new GardenSnapshot(rank, habitat.meadowTiles(), habitat.leafyTrees(), habitat.complete(),
                    habitat.complete() ? Optional.of(visit) : Optional.empty());
        }
    }

    static Scan scan(ServerLevel level, GardenState garden) {
        BlockPos center = garden.center();
        GardenBounds bounds = garden.bounds();
        int minY = Math.max(center.getY() - bounds.verticalRange(), level.getMinBuildHeight());
        int maxY = Math.min(center.getY() + bounds.verticalRange(), level.getMaxBuildHeight() - 1);
        Set<BlockPos> logs = new HashSet<>();
        Set<BlockPos> leaves = new HashSet<>();
        Set<BlockPos> clear = new HashSet<>();
        int meadowTiles = 0;
        boolean complete = true;
        Set<Long> checkedChunks = new HashSet<>();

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
                BlockPos feet = new BlockPos(x, center.getY(), z);
                long chunkId = ChunkPos.asLong(feet);
                if (checkedChunks.add(chunkId)
                        && (!level.areEntitiesLoaded(chunkId) || !level.isPositionEntityTicking(feet))) {
                    complete = false;
                }
                if (chunk.getBlockState(feet).isAir() && chunk.getBlockState(feet.above()).isAir()
                        && chunk.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) {
                    clear.add(feet);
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
        GardenPaths paths = GardenPaths.find(center, bounds.radius(), clear);
        AABB area = new AABB(center).inflate(bounds.radius(), 0, bounds.radius());
        List<ItemEntity> lures = level.getEntitiesOfClass(ItemEntity.class, area,
                item -> item.isAlive() && item.onGround() && item.getItem().is(GardenItems.LEAF_CLUSTER)
                        && paths.reachable().contains(item.blockPosition()));
        return new Scan(summarize(meadowTiles, logs, leaves, complete), paths, lures, clear);
    }

    // Only positions seen in the scan can connect trees or provide shelter.
    static Result summarize(int meadowTiles, Set<BlockPos> logs, Set<BlockPos> leaves, boolean complete) {
        int trees = 0;
        Set<BlockPos> branches = new HashSet<>();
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
                    branches.add(log);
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
        return new Result(meadowTiles, trees, Set.copyOf(branches), complete);
    }
}
