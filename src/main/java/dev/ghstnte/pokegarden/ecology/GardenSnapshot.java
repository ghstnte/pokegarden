package dev.ghstnte.pokegarden.ecology;

import java.util.Optional;

public record GardenSnapshot(int rank, int meadowTiles, int leafyTrees, boolean complete,
                             Optional<VisitFacts> visit) {
    // Counts belong to one visitor and its current visit. Only reachable lures count.
    public record VisitFacts(int reachableLeafClusters, int leafClustersEaten,
                             boolean shelteredBranchClaimed, boolean entryPathExists) {
    }
}
